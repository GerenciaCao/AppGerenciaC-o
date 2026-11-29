package com.example.gerenciacao

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import java.util.Calendar
import java.util.Locale

// O mesmo formulario cria um compromisso ou reagenda o registro recebido pelo ID.
@Composable
fun TelaNovoCompromisso(ctx: ContextoAbrigo) {
    val original = ctx.dados.compromissos.firstOrNull { it.id == ctx.dados.editarCompromissoId }
    val chave = original?.id ?: "novo"
    var titulo by rememberSaveable(chave) { mutableStateOf(original?.titulo ?: "") }
    var tipo by rememberSaveable(chave) { mutableStateOf(original?.tipo ?: "Cuidados") }
    // Guarda os valores iniciais para detectar alterações ao sair do formulário.
    val dataInicial = rememberSaveable(chave) { original?.data ?: hojeAbrigo() }
    val horarioInicial = original?.horario.orEmpty().take(5)

    var data by rememberSaveable(chave) { mutableStateOf(dataInicial) }
    var horario by rememberSaveable(chave) { mutableStateOf(horarioInicial) }
    var animalId by rememberSaveable(chave) { mutableStateOf(original?.animalId.orEmpty()) }
// Carrega o local já salvo quando você abre um compromisso para reagendar.
    var local by rememberSaveable(chave) { mutableStateOf(original?.local.orEmpty()) }
    var observacoes by rememberSaveable(chave) { mutableStateOf(original?.observacoes.orEmpty()) }
    var erro by rememberSaveable(chave) { mutableStateOf<String?>(null) }

    val contexto = LocalContext.current

// Converte os números digitados para os formatos que a Agenda usa.
    val dataFormatada = normalizarDataDoacao(data)
    val horarioFormatado = normalizarHorarioDoacao(horario)
    val alterado = titulo != original?.titulo.orEmpty() ||
            tipo != (original?.tipo ?: "Cuidados") ||
            dataFormatada != dataInicial ||
            horarioFormatado != horarioInicial ||
            animalId != original?.animalId.orEmpty() ||
            // Detecta se o local foi alterado antes de sair.
            local != original?.local.orEmpty() ||
            observacoes != original?.observacoes.orEmpty()

    BaseRestante(ctx, if (original == null) "Novo compromisso" else "Reagendar", "Agenda", alterado) {
        // Começa pelo nome do compromisso.
        CampoRestante("Nome do compromisso", titulo, { titulo = it })

// Aplica as barras e abre o calendário ao tocar no ícone.
        CampoDoacao(
            rotulo = "Data",
            valor = data,
            aoAlterar = { data = it },
            exemplo = "DD/MM/AAAA",
            teclado = KeyboardType.Number,
            calendario = true,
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

// Aplica os dois-pontos e abre o relógio em formato de 24 horas.
        CampoDoacao(
            rotulo = "Horário",
            valor = horario,
            aoAlterar = { horario = it },
            exemplo = "HH:mm",
            teclado = KeyboardType.Number,
            relogio = true,
            aoAbrirSeletor = {
                val agora = Calendar.getInstance()
                val hora = horarioFormatado.substringBefore(':').toIntOrNull()
                    ?.takeIf { horarioValidoDoacao(horarioFormatado) }
                    ?: agora.get(Calendar.HOUR_OF_DAY)
                val minuto = horarioFormatado.substringAfter(':', "").toIntOrNull()
                    ?.takeIf { horarioValidoDoacao(horarioFormatado) }
                    ?: agora.get(Calendar.MINUTE)

                TimePickerDialog(
                    contexto,
                    { _, h, m -> horario = String.format(Locale.ROOT, "%02d:%02d", h, m) },
                    hora,
                    minuto,
                    true
                ).show()
            }
        )

// Permite vincular um bichinho antes de escolher o tipo.
        SeletorRestante(
            rotulo = "Bichinho relacionado · opcional",
            valor = ctx.animais.firstOrNull { it.id == animalId }?.nome ?: "Não vinculado",
            opcoes = listOf("" to "Não vinculado") +
                    ctx.animais.filterNot { it.arquivado }.map { it.id to it.nome },
            selecionar = { animalId = it }
        )

        // Controla a abertura das opções do campo Tipo.
        var menuTipoAberto by remember { mutableStateOf(false) }

// Usa as mesmas cores dos cartões e da legenda da agenda.
        val coresTipos = mapOf(
            "Cuidados" to Color(0xFFA6CF72),
            // Define o amarelo de Visitas no formulário de novo compromisso.
            "Visitas" to Color(0xFFF2C94C),
            "Serviços" to Color(0xFF80CDF8)
        )

// Identifica o campo do formulário.
        Text(
            text = "Tipo",
            color = MarromRestante
        )

        Box(
            // Faz o campo ocupar a largura disponível.
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                // Abre as opções ao tocar no campo.
                onClick = { menuTipoAberto = true },

                // Mantém uma área confortável para tocar.
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                Box(
                    modifier = Modifier
                        // Define o tamanho do indicador.
                        .size(10.dp)
                        // Mostra a cor correspondente ao tipo selecionado.
                        .background(
                            coresTipos[tipo] ?: Color.Gray,
                            CircleShape
                        )
                )

                // Separa o indicador do nome.
                Spacer(Modifier.width(8.dp))

                Text(
                    // Mostra o tipo selecionado.
                    text = tipo,

                    // Reserva o restante do campo para o texto.
                    modifier = Modifier.weight(1f),

                    // Mantém a cor padrão da escrita.
                    color = TextoRestante
                )

                // Indica que o campo possui opções.
                Text("⌄", color = MarromRestante)
            }

            DropdownMenu(
                // Exibe as opções quando o campo estiver aberto.
                expanded = menuTipoAberto,

                // Fecha ao tocar fora do menu.
                onDismissRequest = { menuTipoAberto = false }
            ) {
                coresTipos.forEach { (nome, cor) ->
                    DropdownMenuItem(
                        text = {
                            Row(
                                // Alinha o indicador com o nome da categoria.
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        // Define o tamanho do ponto.
                                        .size(10.dp)
                                        // Aplica a cor da categoria.
                                        .background(cor, CircleShape)
                                )

                                // Separa o ponto do nome.
                                Spacer(Modifier.width(8.dp))

                                Text(
                                    // Identifica a opção.
                                    text = nome,
                                    color = TextoRestante
                                )
                            }
                        },
                        onClick = {
                            // Atualiza o mesmo campo que já é salvo no compromisso.
                            tipo = nome

                            // Fecha o menu após a escolha.
                            menuTipoAberto = false
                        }
                    )
                }
            }
        }
// Mostra o local entre o tipo e as observações.
        CampoRestante("Local · opcional", local, { local = it }, dica = "Ex.: Clínica veterinária")

// Deixa as observações logo abaixo do tipo de compromisso.
        CampoRestante("Observações · opcional", observacoes, { observacoes = it }, longo = true)

        // Valida e salva a data e o horário já formatados.
        BotaoRestante("Salvar compromisso") {
            when {
                titulo.trim().length < 3 ->
                    erro = "Informe um título com pelo menos 3 caracteres."

                !dataValidaAbrigo(dataFormatada) ->
                    erro = "Informe uma data válida no formato DD/MM/AAAA."

                !horarioValidoDoacao(horarioFormatado) ->
                    erro = "Informe um horário válido, como 14:30."

                animalId.isNotEmpty() && ctx.animais.none { it.id == animalId && !it.arquivado } ->
                    erro = "Escolha um bichinho disponível ou Não vinculado."

                else -> {
                    // Ao reagendar, preserva o ID e o local que já estava salvo.
                    val salvo = CompromissoAbrigo(
                        id = original?.id ?: java.util.UUID.randomUUID().toString(),
                        titulo = titulo.trim(),
                        tipo = tipo,
                        data = dataFormatada,
                        horario = horarioFormatado,
                        animalId = animalId.ifEmpty { null },
                        // Salva o local informado no formulário.
                        local = local.trim(),
                        observacoes = observacoes.trim()
                    )

                    // Retorna à Agenda com o dia do compromisso selecionado.
                    ctx.atualizar(
                        ctx.dados.copy(
                            compromissos = ctx.dados.compromissos.filterNot { it.id == salvo.id } + salvo,
                            compromissoId = salvo.id,
                            editarCompromissoId = null,
                            agendaDataAlvo = salvo.data
                        )
                    )
                    ctx.voltar()
                }
            }
        }
    } // Fecha o BaseRestante.
}

// Exibe esta tela no editor sem executar a Activity ou conectar banco de dados.
@androidx.compose.ui.tooling.preview.Preview(showBackground = true, showSystemUi = true)
@Composable
private fun PreviewTelaNovoCompromisso() {
    androidx.compose.material3.MaterialTheme { TelaNovoCompromisso(contextoPreviewRestante()) }
}