package com.example.gerenciacao

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Locale

private val VermelhoExcluirCompromisso = Color(0xFFA23A32)

// Mostra o compromisso numa única área rolável, com a navegação da Agenda.
@Composable
fun TelaDetalhesCompromisso(ctx: ContextoAbrigo) {
    val compromisso = ctx.dados.compromissos.firstOrNull { it.id == ctx.dados.compromissoId }
    var confirmarExclusao by rememberSaveable(ctx.dados.compromissoId) { mutableStateOf(false) }

    BaseRestante(ctx, "Compromisso", "Agenda") {
        if (compromisso == null) {
            Text("Este compromisso não está disponível.", color = MarromRestante)
        } else {
            val dataFormatada = remember(compromisso.data) { dataLegivelCompromisso(compromisso.data) }
            val animal = ctx.animais.firstOrNull { it.id == compromisso.animalId }

            // Destaca o compromisso e reúne data, horário e local na mesma seção.
            CartaoRestante {
                Text(
                    text = compromisso.titulo,
                    fontSize = 24.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextoRestante
                )

                if (compromisso.tipo.isNotBlank()) {
                    Surface(color = CremeRestante, shape = CircleShape) {
                        Text(
                            text = compromisso.tipo,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MarromRestante
                        )
                    }
                }

                HorizontalDivider(color = BordaRestante)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    DadoDetalhesCompromisso("Data", dataFormatada, Modifier.weight(1f))
                    DadoDetalhesCompromisso("Horário", compromisso.horario.ifBlank { "Sem horário" })
                }

                if (compromisso.local.isNotBlank()) {
                    HorizontalDivider(color = BordaRestante)
                    DadoDetalhesCompromisso("Local", compromisso.local)
                }
            }

            // A ficha do animal só recebe um atalho quando ainda está acessível.
            if (animal != null && !animal.arquivado) {
                AtalhoRestante(animal.nome, "Abrir ficha do bichinho") {
                    ctx.verAnimal(animal.id)
                }
            } else if (compromisso.animalId != null) {
                Text("A ficha do bichinho vinculado está indisponível.", color = MarromRestante, fontSize = 13.sp)
            }

            // Reserva uma seção de observações somente quando há algo para ler.
            if (compromisso.observacoes.isNotBlank()) {
                CartaoRestante {
                    Text(
                        text = "Observações",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextoRestante
                    )
                    Text(
                        text = compromisso.observacoes,
                        fontSize = 15.sp,
                        lineHeight = 23.sp,
                        color = TextoRestante
                    )
                }
            }

            // Reabre o formulário com o ID do compromisso para editar o registro existente.
            BotaoRestante("Reagendar", usarMarrom = true) {
                ctx.atualizar(ctx.dados.copy(editarCompromissoId = compromisso.id))
                ctx.abrir("novo_compromisso")
            }
            TextButton(
                onClick = { confirmarExclusao = true },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Excluir compromisso", color = VermelhoExcluirCompromisso)
            }
        }
    }

    // A exclusão continua protegida por confirmação.
    if (confirmarExclusao && compromisso != null) {
        AlertDialog(
            onDismissRequest = { confirmarExclusao = false },
            title = { Text("Excluir compromisso?") },
            text = { Text("“${compromisso.titulo}” será removido da Agenda.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarExclusao = false
                    ctx.atualizar(ctx.dados.copy(
                        compromissos = ctx.dados.compromissos.filterNot { it.id == compromisso.id },
                        compromissoId = null
                    ))
                    ctx.voltar()
                }) { Text("Excluir", color = VermelhoExcluirCompromisso) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarExclusao = false }) { Text("Cancelar") }
            }
        )
    }
}

// Separa o rótulo do valor para facilitar a leitura.
@Composable
private fun DadoDetalhesCompromisso(rotulo: String, valor: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(rotulo, fontSize = 12.sp, lineHeight = 16.sp, color = MarromRestante)
        Text(valor, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = TextoRestante)
    }
}

// Exibe o mês por extenso sem alterar a data salva no cadastro.
private fun dataLegivelCompromisso(valor: String): String {
    val entrada = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply { isLenient = false }
    val saida = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR"))
    return runCatching { entrada.parse(valor)?.let(saida::format) }.getOrNull() ?: valor
}

@Preview(name = "Detalhes do compromisso", showBackground = true, showSystemUi = true, widthDp = 360, heightDp = 800)
@Composable
private fun PreviewTelaDetalhesCompromisso() {
    MaterialTheme { TelaDetalhesCompromisso(contextoPreviewRestante()) }
}
