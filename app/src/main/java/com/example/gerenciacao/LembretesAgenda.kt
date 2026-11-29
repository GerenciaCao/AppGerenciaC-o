package com.example.gerenciacao

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// Salva as preferências locais da Agenda para que o Android use as mesmas regras com o app fechado.
internal data class PreferenciasLembretes(
    val pausado: Boolean = false,
    val minutosAntes: Int = 10,
    val descanso: Boolean = false,
    val inicioDescanso: Int = 22 * 60,
    val fimDescanso: Int = 8 * 60
)

internal object LembretesAgenda {
    private const val CANAL = "agenda_compromissos"
    internal const val ACAO_LEMBRETE = "com.example.gerenciacao.LEMBRETE_AGENDA"
    private const val COMPROMISSOS = "compromissos"
    private const val ENTREGUES = "lembretes_entregues"
    private const val MINUTO_MS = 60_000L

    private fun armazenamento(contexto: Context): SharedPreferences =
        contexto.getSharedPreferences("gerenciacao_agenda_v1", Context.MODE_PRIVATE)

    internal fun preferencias(contexto: Context): PreferenciasLembretes {
        val dados = armazenamento(contexto)
        return PreferenciasLembretes(
            pausado = dados.getBoolean("pausado", false),
            minutosAntes = dados.getInt("antecedencia", 10),
            descanso = dados.getBoolean("descanso", false),
            inicioDescanso = dados.getInt("inicio_descanso", 22 * 60),
            fimDescanso = dados.getInt("fim_descanso", 8 * 60)
        )
    }

    @Synchronized
    internal fun salvarPreferencias(contexto: Context, preferencias: PreferenciasLembretes) {
        armazenamento(contexto).edit()
            .putBoolean("pausado", preferencias.pausado)
            .putInt("antecedencia", preferencias.minutosAntes)
            .putBoolean("descanso", preferencias.descanso)
            .putInt("inicio_descanso", preferencias.inicioDescanso)
            .putInt("fim_descanso", preferencias.fimDescanso)
            .apply()
        reagendar(contexto)
    }

    // Uma lista vazia salva é diferente de uma agenda ainda sem arquivo.
    internal fun carregarCompromissos(contexto: Context): List<CompromissoAbrigo>? {
        val texto = armazenamento(contexto).getString(COMPROMISSOS, null) ?: return null
        val itens = JSONArray(texto)
        return List(itens.length()) { indice ->
            val item = itens.getJSONObject(indice)
            CompromissoAbrigo(
                id = item.getString("id"),
                titulo = item.getString("titulo"),
                tipo = item.getString("tipo"),
                data = item.getString("data"),
                horario = item.getString("horario"),
                animalId = item.optString("animalId").ifBlank { null },
                local = item.optString("local"),
                observacoes = item.optString("observacoes")
            )
        }
    }

    @Synchronized
    internal fun salvarCompromissos(contexto: Context, compromissos: List<CompromissoAbrigo>) {
        val anteriores = carregarCompromissos(contexto).orEmpty().associateBy { it.id }
        val atuais = compromissos.associateBy { it.id }
        val dados = armazenamento(contexto)
        val itens = JSONArray()
        compromissos.forEach { item ->
            itens.put(JSONObject().apply {
                put("id", item.id)
                put("titulo", item.titulo)
                put("tipo", item.tipo)
                put("data", item.data)
                put("horario", item.horario)
                put("animalId", item.animalId.orEmpty())
                put("local", item.local)
                put("observacoes", item.observacoes)
            })
        }
        val chavesAtuais = compromissos.mapTo(mutableSetOf(), ::chaveEntrega)
        val entregues = dados.getStringSet(ENTREGUES, emptySet()).orEmpty().intersect(chavesAtuais)
        check(dados.edit().putString(COMPROMISSOS, itens.toString()).putStringSet(ENTREGUES, entregues).commit())

        // Cancela avisos antigos quando um compromisso é excluído ou reagendado.
        anteriores.values.filter { atual -> atuais[atual.id]?.let(::chaveEntrega) != chaveEntrega(atual) }
            .forEach { item ->
                cancelar(contexto, item.id)
                contexto.getSystemService(NotificationManager::class.java).cancel(item.id, 1)
            }
        reagendar(contexto)
    }

    internal fun podeNotificar(contexto: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            contexto.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false

        val gerenciador = contexto.getSystemService(NotificationManager::class.java)
        return gerenciador.areNotificationsEnabled() && (
                Build.VERSION.SDK_INT < 26 || gerenciador.getNotificationChannel(CANAL)?.importance != NotificationManager.IMPORTANCE_NONE
                )
    }

    internal fun horarioExatoPermitido(contexto: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || contexto.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    internal fun telaPermissaoHorario(contexto: Context): Intent =
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", contexto.packageName, null))

    internal fun telaPermissaoNotificacao(contexto: Context): Intent =
        if (Build.VERSION.SDK_INT >= 26) {
            criarCanal(contexto)
            val gerenciador = contexto.getSystemService(NotificationManager::class.java)
            if (gerenciador.areNotificationsEnabled()) {
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, contexto.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, CANAL)
            } else {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, contexto.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null))
        }

    // Reaplica o plano após preferências, reinicialização ou alteração do relógio.
    @Synchronized
    internal fun reagendar(contexto: Context) {
        val compromissos = carregarCompromissos(contexto).orEmpty()
        val preferencias = preferencias(contexto)
        val entregues = armazenamento(contexto).getStringSet(ENTREGUES, emptySet()).orEmpty()
        val agora = System.currentTimeMillis()
        val autorizado = podeNotificar(contexto)
        compromissos.forEach { compromisso ->
            val horario = horarioDoCompromisso(compromisso)
            val alvo = if (!autorizado || preferencias.pausado || chaveEntrega(compromisso) in entregues) {
                null
            } else horario?.let { horarioLembreteAgenda(it, agora, preferencias) }

            if (alvo == null) cancelar(contexto, compromisso.id)
            else agendar(contexto, compromisso, alvo)
        }
    }

    private fun chaveEntrega(item: CompromissoAbrigo): String = "${item.id}|${item.data}|${item.horario}"

    private fun intentAlarme(contexto: Context, id: String): Intent =
        Intent(contexto, ReceptorLembretesAgenda::class.java)
            .setAction(ACAO_LEMBRETE)
            .setData(Uri.Builder().scheme("gerenciacao").authority("agenda").appendPath(id).build())

    private fun agendar(contexto: Context, item: CompromissoAbrigo, instante: Long) {
        val intent = intentAlarme(contexto, item.id).putExtra("chave", chaveEntrega(item))
        val pendente = PendingIntent.getBroadcast(contexto, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarmes = contexto.getSystemService(AlarmManager::class.java)
        if (horarioExatoPermitido(contexto)) {
            try {
                alarmes.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, instante, pendente)
                return
            } catch (_: SecurityException) {
                // A permissão pode ter sido retirada entre a consulta e o agendamento.
            }
        }
        alarmes.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, instante, pendente)
    }

    private fun cancelar(contexto: Context, id: String) {
        val pendente = PendingIntent.getBroadcast(
            contexto, 0, intentAlarme(contexto, id), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        contexto.getSystemService(AlarmManager::class.java).cancel(pendente)
        pendente.cancel()
    }

    private fun criarCanal(contexto: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            contexto.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CANAL, "Compromissos da Agenda", NotificationManager.IMPORTANCE_HIGH))
        }
    }

    @Synchronized
    internal fun entregar(contexto: Context, id: String, chave: String) {
        val item = carregarCompromissos(contexto).orEmpty().firstOrNull { it.id == id } ?: return
        if (chave != chaveEntrega(item)) return

        val preferencia = preferencias(contexto)
        if (preferencia.pausado || !podeNotificar(contexto)) return
        val dados = armazenamento(contexto)
        val entregues = dados.getStringSet(ENTREGUES, emptySet()).orEmpty()
        if (chave in entregues) return

        val agora = System.currentTimeMillis()
        val horario = horarioDoCompromisso(item) ?: return
        // Ignora avisos muito atrasados e respeita o descanso mesmo se o Android atrasar o alarme.
        if (agora >= horario + 30 * MINUTO_MS) return
        val aposDescanso = fimDoDescansoAgenda(agora, preferencia)
        if (aposDescanso != null) {
            if (aposDescanso <= horario) agendar(contexto, item, aposDescanso)
            return
        }

        criarCanal(contexto)
        val abrirApp = PendingIntent.getActivity(
            contexto, 0, Intent(contexto, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val titulo = if (agora < horario) "Compromisso chegando" else "Compromisso da agenda"
        val texto = listOf("${item.titulo} · ${item.data} às ${item.horario}", item.local)
            .filter { it.isNotBlank() }.joinToString("\n")
        val notificacao = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(contexto, CANAL)
        else Notification.Builder(contexto).setPriority(Notification.PRIORITY_HIGH)
        notificacao
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(titulo)
            .setContentText(texto.replace('\n', ' '))
            .setStyle(Notification.BigTextStyle().bigText(texto))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(abrirApp)
            .setAutoCancel(true)

        try {
            contexto.getSystemService(NotificationManager::class.java).notify(id, 1, notificacao.build())
            dados.edit().putStringSet(ENTREGUES, entregues + chave).apply()
        } catch (_: SecurityException) {
            // A permissão pode ter sido retirada enquanto o Android entregava o aviso.
        }
    }
}

// Converte o dia e horário digitados na Agenda utilizando o fuso local do aparelho.
internal fun horarioDoCompromisso(compromisso: CompromissoAbrigo): Long? {
    val valor = "${compromisso.data} ${compromisso.horario}"
    val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).apply { isLenient = false }
    val posicao = ParsePosition(0)
    return formato.parse(valor, posicao)?.time?.takeIf { posicao.index == valor.length }
}

internal fun horarioLembreteAgenda(evento: Long, agora: Long, preferencias: PreferenciasLembretes): Long? {
    if (evento <= agora || preferencias.pausado) return null
    val antecedencia = evento - preferencias.minutosAntes * 60_000L
    // Se foi salvo já dentro da antecedência, programa o aviso para a hora do compromisso.
    val alvo = if (antecedencia > agora) antecedencia else evento
    return (fimDoDescansoAgenda(alvo, preferencias) ?: alvo).takeIf { it <= evento }
}

internal fun fimDoDescansoAgenda(instante: Long, preferencias: PreferenciasLembretes): Long? {
    if (!preferencias.descanso || preferencias.inicioDescanso == preferencias.fimDescanso) return null
    val calendario = Calendar.getInstance().apply { timeInMillis = instante }
    val minuto = calendario.get(Calendar.HOUR_OF_DAY) * 60 + calendario.get(Calendar.MINUTE)
    val inicio = preferencias.inicioDescanso
    val fim = preferencias.fimDescanso
    val cruzaMeiaNoite = inicio > fim
    val emDescanso = if (cruzaMeiaNoite) minuto >= inicio || minuto < fim else minuto in inicio until fim
    if (!emDescanso) return null

    if (cruzaMeiaNoite && minuto >= inicio) calendario.add(Calendar.DAY_OF_MONTH, 1)
    calendario.set(Calendar.HOUR_OF_DAY, fim / 60)
    calendario.set(Calendar.MINUTE, fim % 60)
    calendario.set(Calendar.SECOND, 0)
    calendario.set(Calendar.MILLISECOND, 0)
    return calendario.timeInMillis
}

// Recebe alarmes e restaura lembretes futuros quando o sistema reinicia.
class ReceptorLembretesAgenda : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intent: Intent) {
        when (intent.action) {
            LembretesAgenda.ACAO_LEMBRETE -> {
                val id = intent.data?.lastPathSegment ?: return
                val chave = intent.getStringExtra("chave") ?: return
                runCatching { LembretesAgenda.entregar(contexto, id, chave) }
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                runCatching { LembretesAgenda.reagendar(contexto) }
        }
    }
}
