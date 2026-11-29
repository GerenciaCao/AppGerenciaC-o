package com.example.gerenciacao

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.util.Locale

// Configura os lembretes locais enviados pelo Android.
@Composable
fun TelaNotificacoes(ctx: ContextoAbrigo) {
    val contexto = LocalContext.current
    val previa = LocalInspectionMode.current
    var preferencias by remember(contexto, previa) {
        mutableStateOf(if (previa) PreferenciasLembretes() else LembretesAgenda.preferencias(contexto))
    }
    var permitido by remember(contexto, previa) {
        mutableStateOf(previa || LembretesAgenda.podeNotificar(contexto))
    }
    var horarioExato by remember(contexto, previa) {
        mutableStateOf(previa || LembretesAgenda.horarioExatoPermitido(contexto))
    }
    var aviso by remember { mutableStateOf<String?>(null) }

    fun atualizarPermissoes() {
        if (previa) return
        permitido = LembretesAgenda.podeNotificar(contexto)
        horarioExato = LembretesAgenda.horarioExatoPermitido(contexto)
        runCatching { LembretesAgenda.reagendar(contexto) }
            .onFailure { aviso = "Não foi possível atualizar os lembretes da agenda." }
    }

    val solicitarNotificacoes = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { atualizarPermissoes() }

    val abrirConfiguracoes = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { atualizarPermissoes() }

    fun salvar(novas: PreferenciasLembretes) {
        preferencias = novas
        if (!previa) {
            runCatching { LembretesAgenda.salvarPreferencias(contexto, novas) }
                .onFailure { aviso = "Não foi possível atualizar os lembretes da agenda." }
        }
    }

    // Usa seletores de hora para manter o formato de 24 horas e validar o intervalo.
    fun escolherHorario(inicio: Boolean) {
        val atual = if (inicio) preferencias.inicioDescanso else preferencias.fimDescanso
        TimePickerDialog(contexto, { _, horas, minutos ->
            val escolhido = horas * 60 + minutos
            val outro = if (inicio) preferencias.fimDescanso else preferencias.inicioDescanso
            if (escolhido == outro) {
                aviso = "Escolha horários diferentes para começar e terminar o descanso."
            } else {
                salvar(if (inicio) preferencias.copy(inicioDescanso = escolhido) else preferencias.copy(fimDescanso = escolhido))
            }
        }, atual / 60, atual % 60, true).show()
    }

    BaseRestante(ctx, "Notificações") {
        Text("Receba lembretes dos compromissos da Agenda neste aparelho.", color = MarromRestante)

        if (!permitido) {
            CartaoRestante(CremeRestante) {
                Text("Permita as notificações do Android para receber lembretes.", color = TextoRestante)
                if (Build.VERSION.SDK_INT >= 33 &&
                    contexto.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    BotaoRestante("Permitir notificações", usarMarrom = true) {
                        solicitarNotificacoes.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                TextButton(onClick = {
                    runCatching { abrirConfiguracoes.launch(LembretesAgenda.telaPermissaoNotificacao(contexto)) }
                        .onFailure { aviso = "Não foi possível abrir as configurações do Android." }
                }) { Text("Abrir configurações", color = MarromRestante) }
            }
        }

        CartaoRestante(CremeRestante) {
            ChaveLembrete("Pausar todas as notificações", preferencias.pausado) {
                salvar(preferencias.copy(pausado = it))
            }
        }

        Text("Lembretes da agenda", fontWeight = FontWeight.Bold, color = TextoRestante)

        CartaoRestante {
            val opcoes = listOf(
                0 to "Na hora do compromisso",
                5 to "5 minutos antes",
                10 to "10 minutos antes",
                15 to "15 minutos antes",
                30 to "30 minutos antes",
                60 to "1 hora antes"
            )
            SeletorRestante(
                rotulo = "Quando avisar",
                valor = opcoes.first { it.first == preferencias.minutosAntes }.second,
                opcoes = opcoes.map { (minutos, rotulo) -> minutos.toString() to rotulo },
                selecionar = { salvar(preferencias.copy(minutosAntes = it.toInt())) }
            )
        }

        CartaoRestante {
            ChaveLembrete("Modo descanso", preferencias.descanso) {
                salvar(preferencias.copy(descanso = it))
            }
            if (preferencias.descanso) {
                Text("Os avisos ficam em silêncio durante esse horário.", color = MarromRestante)
                TextButton(onClick = { if (!previa) escolherHorario(inicio = true) }) {
                    Text("Começa às ${horaDescanso(preferencias.inicioDescanso)}", color = MarromRestante)
                }
                TextButton(onClick = { if (!previa) escolherHorario(inicio = false) }) {
                    Text("Termina às ${horaDescanso(preferencias.fimDescanso)}", color = MarromRestante)
                }
            }
        }

        if (!horarioExato) {
            CartaoRestante {
                Text("Horário preciso", fontWeight = FontWeight.Bold, color = TextoRestante)
                Text("Permita alarmes e lembretes no Android para reduzir atrasos na entrega.", color = MarromRestante)
                BotaoRestante("Permitir horário preciso", usarMarrom = true) {
                    runCatching { abrirConfiguracoes.launch(LembretesAgenda.telaPermissaoHorario(contexto)) }
                        .onFailure { aviso = "Não foi possível abrir a permissão de horário preciso." }
                }
            }
        }
    }
    aviso?.let { MensagemRestante(it) { aviso = null } }
}

@Composable
private fun ChaveLembrete(titulo: String, ligado: Boolean, aoMudar: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(titulo, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = TextoRestante)
        Switch(checked = ligado, onCheckedChange = aoMudar)
    }
}

private fun horaDescanso(minutos: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", minutos / 60, minutos % 60)

// Exibe os controles atuais sem solicitar permissões no editor.
@Preview(name = "Notificações", showBackground = true, widthDp = 412, heightDp = 917)
@Composable
private fun PreviewTelaNotificacoes() {
    MaterialTheme { TelaNotificacoes(contextoPreviewRestante()) }
}
