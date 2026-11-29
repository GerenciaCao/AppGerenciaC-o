package com.example.gerenciacao

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import java.util.Calendar
import java.util.Locale
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

// Registra uma despesa local; nao solicita conta bancaria nem efetua pagamentos.
@Composable
fun TelaRegistrarDespesa(ctx: ContextoAbrigo) {
    var descricao by rememberSaveable { mutableStateOf("") }
    var valor by rememberSaveable { mutableStateOf("") }
    var categoria by rememberSaveable { mutableStateOf("Alimentação") }
    var data by rememberSaveable { mutableStateOf(hojeAbrigo()) }
    // Preenche com a hora atual e mantém o horário digitado durante a edição.
    val horarioInicial = rememberSaveable {
        val agora = Calendar.getInstance()
        String.format(
            Locale.ROOT, "%02d:%02d",
            agora.get(Calendar.HOUR_OF_DAY), agora.get(Calendar.MINUTE)
        )
    }
    var horario by rememberSaveable { mutableStateOf(horarioInicial) }
    var animalId by rememberSaveable { mutableStateOf("") }
    var observacoes by rememberSaveable { mutableStateOf("") }
    var erro by rememberSaveable { mutableStateOf<String?>(null) }
    var tentouSalvar by rememberSaveable { mutableStateOf(false) }
    var salvando by remember { mutableStateOf(false) }
    // Prepara a data para validar, salvar e abrir o calendário no dia digitado.
    val contexto = LocalContext.current
    val dataFormatada = normalizarDataDoacao(data)
    // Prepara o horário no formato HH:mm para validar e salvar.
    val horarioFormatado = normalizarHorarioDoacao(horario)
    val centavos = centavosAbrigo(valor)
    val erroNome = if (descricao.trim().length < 3) "Informe um nome com pelo menos 3 caracteres." else null
    val erroValor = if (centavos == null) "Informe um valor maior que zero." else null
    val erroData = if (!dataValidaAbrigo(dataFormatada)) "Informe uma data válida no formato DD/MM/AAAA." else null
    val erroHorario = if (!horarioValidoDoacao(horarioFormatado)) "Informe um horário válido, como 14:30." else null

    BaseRestante(ctx, "Registrar despesa", "Finanças", descricao.isNotBlank() || valor.isNotBlank() || observacoes.isNotBlank() ||
            animalId.isNotEmpty() || categoria != "Alimentação" || dataFormatada != hojeAbrigo() || horarioFormatado != horarioInicial) {
        // Usa o nome da despesa como título na lista de movimentações.
        CampoDoacao(
            rotulo = "Nome da despesa",
            valor = descricao,
            aoAlterar = { descricao = it },
            exemplo = "Ex.: Compra de ração",
            erro = if (tentouSalvar) erroNome else null
        )
        // Reaproveita o campo de valor da doação para apresentar a validação abaixo da entrada.
        CampoValorFinanceiro(valor = valor, aoAlterar = { valor = it }, erro = if (tentouSalvar) erroValor else null)

        SeletorRestante("Categoria", categoria, listOf("Alimentação", "Saúde", "Higiene", "Transporte", "Estrutura", "Outros").map { it to it }) { categoria = it }
        // Insere as barras automaticamente e abre o calendário pelo ícone.
        CampoDoacao(
            rotulo = "Data",
            valor = data,
            aoAlterar = { data = it },
            exemplo = "DD/MM/AAAA",
            teclado = KeyboardType.Number,
            calendario = true,
            erro = if (tentouSalvar) erroData else null,
            aoAbrirSeletor = {
                val calendario = Calendar.getInstance()
                if (dataValidaAbrigo(dataFormatada)) {
                    val (dia, mes, ano) = dataFormatada.split("/").map { it.toInt() }
                    calendario.set(ano, mes - 1, dia)
                }

                DatePickerDialog(
                    contexto,
                    { _, ano, mes, dia ->
                        data = String.format(Locale.ROOT, "%02d/%02d/%04d", dia, mes + 1, ano)
                    },
                    calendario.get(Calendar.YEAR),
                    calendario.get(Calendar.MONTH),
                    calendario.get(Calendar.DAY_OF_MONTH)
                ).show()
            }
        )
        // Insere os dois-pontos ao digitar e abre o relógio pelo ícone.
        CampoDoacao(
            rotulo = "Horário",
            valor = horario,
            aoAlterar = { horario = it },
            exemplo = "14:30",
            teclado = KeyboardType.Number,
            relogio = true,
            erro = if (tentouSalvar) erroHorario else null,
            aoAbrirSeletor = {
                // Abre na hora digitada, ou na hora inicial se o campo estiver incompleto.
                val base = horarioFormatado.takeIf { horarioValidoDoacao(it) }
                    ?: horarioInicial

                TimePickerDialog(
                    contexto,
                    { _, hora, minuto ->
                        horario = String.format(Locale.ROOT, "%02d:%02d", hora, minuto)
                    },
                    base.substringBefore(':').toInt(),
                    base.substringAfter(':').toInt(),
                    true
                ).show()
            }
        )

        SeletorRestante("Bichinho relacionado · opcional", ctx.animais.firstOrNull { it.id == animalId }?.nome ?: "Não vinculado",
            listOf("" to "Não vinculado") + ctx.animais.filterNot { it.arquivado }.map { it.id to it.nome }) { animalId = it }


        // Mostra o campo opcional de observações.
        CampoRestante("Observações · opcional", observacoes, { observacoes = it }, longo = true)
        BotaoRestante("Salvar despesa", ativo = !salvando, usarMarrom = true) {
            if (salvando) return@BotaoRestante
            tentouSalvar = true
            if (erroNome != null || centavos == null || erroData != null || erroHorario != null) return@BotaoRestante
            if (animalId.isNotEmpty() && ctx.animais.none { it.id == animalId && !it.arquivado }) {
                erro = "Escolha um bichinho disponível."
                return@BotaoRestante
            }

            // Grava uma vez e volta ao destino anterior, como no registro de doação.
            salvando = true
            val despesa = LancamentoAbrigo(
                descricao = descricao.trim(),
                natureza = NaturezaAbrigo.DESPESA,
                data = dataFormatada,
                centavos = centavos,
                horario = horarioFormatado,
                categoria = categoria,
                animalId = animalId.ifEmpty { null },
                observacoes = observacoes.trim()
            )
            ctx.atualizar(ctx.dados.copy(lancamentos = ctx.dados.lancamentos + despesa))
            Toast.makeText(contexto, "Despesa registrada", Toast.LENGTH_SHORT).show()
            ctx.voltar()
        }
    }
    erro?.let { MensagemRestante(it) { erro = null } }
}

// Exibe esta tela no editor sem executar a Activity ou conectar banco de dados.
@androidx.compose.ui.tooling.preview.Preview(showBackground = true, showSystemUi = true)
@Composable
private fun PreviewTelaRegistrarDespesa() {
    androidx.compose.material3.MaterialTheme { TelaRegistrarDespesa(contextoPreviewRestante()) }
}