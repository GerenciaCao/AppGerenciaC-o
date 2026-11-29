package com.example.gerenciacao

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.BorderStroke

import androidx.compose.foundation.Canvas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.verticalScroll

import androidx.compose.material3.*

import androidx.compose.runtime.*

import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.geometry.Offset

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.graphics.Path

import androidx.compose.ui.graphics.drawscope.Stroke

import androidx.compose.ui.res.painterResource

import androidx.compose.ui.semantics.contentDescription

import androidx.compose.ui.semantics.semantics

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

import androidx.compose.ui.unit.dp

import androidx.compose.ui.unit.sp

import androidx.compose.ui.tooling.preview.Preview

import java.text.NumberFormat

import java.util.Locale

// Compartilha somente a acao de abrir Financas com o menu das telas existentes.

// O destino e definido na MainActivity, sem guardar estado global de navegacao.

internal val LocalAbrirFinancas = staticCompositionLocalOf<() -> Unit> { {} }

// Mantem a paleta harmonizada com o inicio do GerenciaCao.

private val FundoFin = Color(0xFFFFFCF7)

private val TextoFin = Color(0xFF38291F)

private val MarromFin = Color(0xFF6B3919)

private val LaranjaFin = Color(0xFFFFB21C)

private val CremeFin = Color(0xFFFFF0C9)

private val VerdeClaroFin = Color(0xFFE1F3E8)

private val VerdeFin = Color(0xFF2F7051)

private val PessegoFin = Color(0xFFFFE8DA)

private val DespesaFin = Color(0xFF9A4F2B)

private val BordaFin = Color(0xFFE8DFD4)

private val SecundarioFin = Color(0xFF8B7B6C)

// Representa um lancamento demonstrativo; produtos nao possuem valor monetario.

private data class MovimentoFin(

    val titulo: String,

    val detalhe: String,

    val tipo: String,

    val centavos: Long? = null,

    val quantidade: String? = null

)

// Formata centavos como reais, evitando usar ponto flutuante para valores financeiros.

private fun reaisFin(centavos: Long): String =

    NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"))

        .format(java.math.BigDecimal.valueOf(centavos, 2))

// Exibe o resumo financeiro com valores ficticios e controles locais funcionais.

internal val MesesFinancas = listOf(
    "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
    "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
)

// Mostra o resumo do mês atual e o acesso ao histórico.
@Composable
fun TelaFinancas(
    aoInicio: () -> Unit,
    aoAnimais: () -> Unit,
    aoAdicionar: () -> Unit,
    aoAgenda: () -> Unit,
    aoNotificacoes: (() -> Unit)? = null,
    aoPerfil: (() -> Unit)? = null,
    aoRegistrarDoacao: (() -> Unit)? = null,
    aoRegistrarDespesa: (() -> Unit)? = null,
    aoRelatorios: (() -> Unit)? = null,
    lancamentos: List<LancamentoAbrigo> = emptyList(),
    // Recebe o destino já definido no SplashScreen.
    historico: Boolean = false,
    aoAbrirHistorico: () -> Unit = {},
    // Compartilha a visibilidade dos valores entre o resumo e o histórico.
    ocultar: Boolean = false,
    aoAlternarVisibilidade: () -> Unit = {},
    aoVoltar: () -> Unit = aoInicio
) {
    // Encaminha a rota existente para a tela que tem os seletores de período.
    if (historico) {
        TelaFinancasHistorico(
            lancamentos = lancamentos,
            aoVoltar = aoVoltar,
            aoInicio = aoInicio,
            aoAnimais = aoAnimais,
            aoAgenda = aoAgenda,
            ocultar = ocultar,
            aoAlternarVisibilidade = aoAlternarVisibilidade
        )
        return
    }

    // Usa o mês e o ano atuais do aparelho.
    val hoje = java.util.Calendar.getInstance()

    ConteudoPeriodoFinanceiro(
        lancamentos = lancamentos,
        mes = hoje.get(java.util.Calendar.MONTH),
        ano = hoje.get(java.util.Calendar.YEAR),
        aoVoltar = aoVoltar,
        aoInicio = aoInicio,
        aoAnimais = aoAnimais,
        aoAdicionar = aoAdicionar,
        aoAgenda = aoAgenda,
        ocultar = ocultar,
        aoAlternarVisibilidade = aoAlternarVisibilidade,
        aoAbrirHistorico = aoAbrirHistorico,
        limiteMovimentacoes = 5
    ) {
        // Mantém o botão Registrar ao lado do título.
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Finanças",
                modifier = Modifier.weight(1f),
                fontSize = 30.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                color = TextoPadraoApp
            )

            BotaoAcaoTitulo(
                texto = "Registrar",
                aoClicar = aoAdicionar,
                usarMarrom = true
            )
        }
    }
}

// Compartilha o cartão, os cálculos e a lista entre Finanças e Histórico.
@Composable
internal fun ConteudoPeriodoFinanceiro(
    lancamentos: List<LancamentoAbrigo>,
    mes: Int,
    ano: Int,
    aoVoltar: () -> Unit,
    aoInicio: () -> Unit,
    aoAnimais: () -> Unit,
    aoAdicionar: () -> Unit,
    aoAgenda: () -> Unit,
    ocultar: Boolean,
    aoAlternarVisibilidade: () -> Unit,
    aoAbrirHistorico: (() -> Unit)? = null,
    limiteMovimentacoes: Int? = null,
    cabecalho: @Composable () -> Unit
) {
    // Reinicia o filtro quando muda o mês ou o ano consultado.
    var filtro by rememberSaveable(mes, ano) { mutableStateOf("Tudo") }
    // Guarda a mensagem a exibir ao abrir uma movimentação.
    var mensagem by rememberSaveable { mutableStateOf<String?>(null) }

    var tituloDialogo by rememberSaveable { mutableStateOf("Finanças") }

    // A mesma fonte alimenta os formularios, o resumo e o relatorio.
    val periodo = lancamentos.filter { doPeriodoAbrigo(it.data, mes + 1, ano) }
    // Ordena as movimentações da mais recente para a mais antiga, por dia e horário.
    val movimentos = periodo.sortedWith(
        compareByDescending<LancamentoAbrigo> { chaveDataAbrigo(it.data) }
            .thenByDescending { it.horario }
    ).map {
        MovimentoFin(
            it.descricao,
            listOfNotNull(
                it.data,
                it.horario.takeIf { hora -> hora.isNotBlank() },
                it.categoria.ifBlank { it.natureza.name.lowercase() }
            ).joinToString(" · "),
            if (it.natureza == NaturezaAbrigo.DESPESA) "Despesas" else "Doações",
            centavos = if (it.natureza == NaturezaAbrigo.DINHEIRO || it.natureza == NaturezaAbrigo.DESPESA) it.centavos else null,
            quantidade = if (it.natureza == NaturezaAbrigo.PRODUTOS || it.natureza == NaturezaAbrigo.BICHINHO) it.quantidade else null)
    }
    val entradas = periodo.filter { it.natureza == NaturezaAbrigo.DINHEIRO }.sumOf { it.centavos }
    val saidas = periodo.filter { it.natureza == NaturezaAbrigo.DESPESA }.sumOf { it.centavos }
    val resultado = entradas - saidas
    // A cor comunica se há sobra, falta ou equilíbrio no mês.
    val corSaldo = when {
        ocultar || resultado == 0L -> TextoFin
        resultado < 0L -> Color(0xFFAB3636)
        else -> VerdeFin
    }
    // Aplica o filtro selecionado e limita o resumo a cinco movimentações.
    val filtradas = movimentos.filter { filtro == "Tudo" || it.tipo == filtro }
    val visiveis = limiteMovimentacoes?.let { filtradas.take(it) } ?: filtradas

    // Mostra um retorno claro enquanto as telas de registro nao forem implementadas.

    val informar: (String, String) -> Unit = { titulo, texto ->

        tituloDialogo = titulo

        mensagem = texto

    }

    val valor: (Long) -> String = { if (ocultar) "••••" else reaisFin(it) }

    BackHandler(onBack = aoVoltar)

    Column(Modifier.fillMaxSize().background(FundoFin)) {

        // Repete a faixa laranja do restante do aplicativo.

        // A cor laranja pertence ao cabecalho compartilhado.

        MolduraPadraoApp(

            modifier = Modifier.weight(1f),

            containerColor = FundoFin,

            bottomBar = {

                MenuInferiorInicio(

                    avisar = { informar("Finanças", it) },

                    selecionado = "Finanças", aoInicio = aoInicio,

                    aoAnimais = aoAnimais, aoAdicionar = aoAdicionar, aoAgenda = aoAgenda

                )

            }

        ) { espacos ->

            Column(Modifier.fillMaxSize().padding(espacos)

                .verticalScroll(rememberScrollState())

                .padding(horizontal = 22.dp).padding(top = 22.dp, bottom = 28.dp)) {


                // Cada tela fornece seu próprio título e controles de período.
                cabecalho()
                // Deixa um espaço curto entre o cabeçalho e o cartão.
                Spacer(Modifier.height(12.dp))

                Surface(
                    // O cartão da tela principal abre o histórico ao ser tocado.
                    modifier = if (aoAbrirHistorico == null) Modifier else Modifier.clickable(
                        onClickLabel = "Ver histórico financeiro",
                        onClick = aoAbrirHistorico
                    ),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,

                    border = BorderStroke(1.dp, BordaFin)) {

                    Column(Modifier.fillMaxWidth().padding(18.dp)) {

                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {

                            Text(
                                // Monta o título com o mês do período exibido.
                                text = "Saldo de ${MesesFinancas[mes].lowercase()}",
                                modifier = Modifier.weight(1f),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextoFin
                            )
                            // O olho tem uma ação própria para mostrar ou ocultar valores.
                            IconButton(onClick = aoAlternarVisibilidade) {

                                OlhoFin(ocultar)

                            }

                        }

                        ValorEmLinhaFin(
                            valor = if (ocultar) "••••" else "${if (resultado > 0) "+ " else ""}${reaisFin(resultado)}",
                            cor = corSaldo,
                            maiorFonte = 32.sp,
                            menorFonte = 14.sp,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = if (!ocultar && resultado < 0L) "As saídas superaram as entradas neste mês."
                            else "Entradas menos saídas do mês",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = SecundarioFin
                        )
                        HorizontalDivider(Modifier.padding(vertical = 14.dp), color = BordaFin)

                        // Separa as origens do saldo em linhas próprias para acomodar valores longos.
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ResumoFin("Entradas", "Doações em dinheiro", valor(entradas), VerdeFin)
                            ResumoFin("Saídas", "Despesas", valor(saidas), DespesaFin)
                        }

                        // Indica que o cartão leva à consulta completa.
                        if (aoAbrirHistorico != null) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Ver histórico ›",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MarromFin
                            )
                        }

                    }

                }

                // Separa o resumo financeiro da lista de movimentações.
                Spacer(Modifier.height(24.dp))

                // O historico abaixo e um recorte do periodo, nao a soma de todos os lancamentos do mes.

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {

                    Text("Movimentações", Modifier.weight(1f), fontSize = 20.sp,

                        fontWeight = FontWeight.Bold, color = TextoFin)

                    // Oferece outro acesso ao histórico junto à lista resumida.
                    if (aoAbrirHistorico != null) {
                        TextButton(onClick = aoAbrirHistorico) {
                            Text("Ver todas", fontSize = 12.sp, color = MarromFin)
                        }
                    }

                }

                if (limiteMovimentacoes != null) {
                    Text(
                        text = "Até $limiteMovimentacoes lançamentos mais recentes do mês",
                        fontSize = 12.sp,
                        color = SecundarioFin
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {

                    listOf("Tudo", "Doações", "Despesas").forEach { opcao ->

                        FilterChip(selected = filtro == opcao, onClick = { filtro = opcao },

                            label = { Text(opcao, fontSize = 12.sp) }, shape = CircleShape,

                            border = null, colors = FilterChipDefaults.filterChipColors(

                                selectedContainerColor = CremeFin, selectedLabelColor = MarromFin,

                                containerColor = Color.White, labelColor = SecundarioFin))

                    }

                }

                Spacer(Modifier.height(10.dp))

                Surface(shape = RoundedCornerShape(20.dp), color = Color.White,

                    border = BorderStroke(1.dp, BordaFin)) {

                    Column(Modifier.fillMaxWidth()) {

                        if (visiveis.isEmpty()) {

                            Text("Nenhuma movimentação neste período.", Modifier.padding(20.dp),

                                fontSize = 14.sp, color = SecundarioFin)

                        }

                        visiveis.forEachIndexed { indice, movimento ->

                            val entrada = movimento.tipo == "Doações"

                            val quantia = if (ocultar) "••••" else movimento.quantidade

                                ?: "${if (entrada) "+ " else "− "}${reaisFin(movimento.centavos ?: 0L)}"

                            Surface(onClick = { informar(movimento.titulo, "${movimento.detalhe}\n$quantia\n\nRegistro local; pode ser um exemplo inicial.") }, color = Color.Transparent) {

                                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {

                                    Box(Modifier.size(40.dp).background(if (entrada) VerdeClaroFin else PessegoFin, RoundedCornerShape(12.dp)),

                                        contentAlignment = Alignment.Center) {

                                        IconFin(if (entrada) R.drawable.adicionar_doacao else R.drawable.inicio_recibo,

                                            null, if (entrada) VerdeFin else DespesaFin)

                                    }

                                    Spacer(Modifier.width(10.dp))

                                    Column(Modifier.weight(1f)) {

                                        Text(movimento.titulo, fontSize = 14.sp, lineHeight = 18.sp,

                                            fontWeight = FontWeight.SemiBold, color = TextoFin)

                                        Text(movimento.detalhe, fontSize = 11.sp, lineHeight = 16.sp, color = SecundarioFin)

                                    }

                                    Spacer(Modifier.width(8.dp))

                                    if (movimento.quantidade != null && !ocultar) {
                                        Text(
                                            quantia, modifier = Modifier.weight(0.9f),
                                            fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                            color = TextoFin, textAlign = TextAlign.End
                                        )
                                    } else {
                                        ValorEmLinhaFin(
                                            valor = quantia,
                                            cor = if (ocultar) TextoFin else if (entrada) VerdeFin else DespesaFin,
                                            maiorFonte = 13.sp,
                                            menorFonte = 10.sp,
                                            modifier = Modifier.weight(0.9f),
                                            alinhamento = TextAlign.End
                                        )
                                    }

                                }

                            }

                            if (indice < visiveis.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = BordaFin)

                        }

                    }

                }

            }

        }

    }

    // Mostra detalhes e avisos sem simular registros que ainda nao foram implementados.

    mensagem?.let { texto ->

        AlertDialog(onDismissRequest = { mensagem = null }, title = { Text(tituloDialogo) },

            text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(texto) } },

            confirmButton = { TextButton(onClick = { mensagem = null }) { Text("Fechar", color = MarromFin) } },

            containerColor = FundoFin)

    }

}

// Exibe os dois totais com a mesma hierarquia e sem misturar suas naturezas.

@Composable

private fun ResumoFin(titulo: String, detalhe: String, valor: String, cor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextoFin)
            Text(detalhe, fontSize = 11.sp, lineHeight = 15.sp, color = SecundarioFin)
        }
        ValorEmLinhaFin(
            valor = valor,
            cor = cor,
            maiorFonte = 18.sp,
            menorFonte = 11.sp,
            modifier = Modifier.weight(1.25f),
            alinhamento = TextAlign.End
        )
    }
}

// Mantém os centavos na mesma linha e ajusta a fonte à largura disponível.
@Composable
private fun ValorEmLinhaFin(
    valor: String,
    cor: Color,
    maiorFonte: TextUnit,
    menorFonte: TextUnit,
    modifier: Modifier,
    alinhamento: TextAlign = TextAlign.Start
) {
    Text(
        text = valor,
        modifier = modifier,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        autoSize = TextAutoSize.StepBased(minFontSize = menorFonte, maxFontSize = maiorFonte, stepSize = 1.sp),
        fontWeight = FontWeight.Bold,
        color = cor,
        textAlign = alinhamento
    )
}

// Reutiliza os icones ja presentes no projeto, sem novas dependencias.

@Composable

private fun IconFin(recurso: Int, descricao: String?, cor: Color = MarromFin) {

    Icon(painterResource(recurso), descricao, Modifier.size(22.dp), tint = cor)

}

// Organiza os tres atalhos em uma linha, com cores suaves e areas de toque completas.

@Composable

private fun AtalhoFin(titulo: String, icone: Int, fundo: Color, modifier: Modifier, aoClicar: () -> Unit) {

    Surface(onClick = aoClicar, modifier = modifier, color = Color.Transparent,

        shape = RoundedCornerShape(16.dp)) {

        Column(Modifier.heightIn(min = 100.dp).padding(vertical = 8.dp),

            horizontalAlignment = Alignment.CenterHorizontally) {

            Box(Modifier.size(50.dp).background(fundo, RoundedCornerShape(16.dp)),

                contentAlignment = Alignment.Center) { IconFin(icone, null) }

            Spacer(Modifier.height(8.dp))

            Text(titulo, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,

                color = TextoFin, textAlign = androidx.compose.ui.text.style.TextAlign.Center)

        }

    }

}

// Desenha o olho de visibilidade sem baixar uma biblioteca de icones.

@Composable

private fun OlhoFin(oculto: Boolean) {

    val descricao = if (oculto) "Mostrar valores" else "Ocultar valores"

    Canvas(Modifier.size(24.dp).then(Modifier.semanticsDescricaoFin(descricao))) {

        val forma = Path().apply {

            moveTo(0f, size.height / 2)

            quadraticBezierTo(size.width / 2, 0f, size.width, size.height / 2)

            quadraticBezierTo(size.width / 2, size.height, 0f, size.height / 2)

        }

        drawPath(forma, MarromFin, style = Stroke(width = 1.6.dp.toPx()))

        drawCircle(MarromFin, radius = size.width * 0.13f, center = center, style = Stroke(width = 1.6.dp.toPx()))

        if (oculto) drawLine(MarromFin, Offset(0f, size.height), Offset(size.width, 0f), strokeWidth = 1.6.dp.toPx())

    }

}

// Informa ao leitor de tela a funcao do controle de visibilidade.

private fun Modifier.semanticsDescricaoFin(descricao: String): Modifier =

    this.then(Modifier.semantics { contentDescription = descricao })

// Mostra o financeiro sem saudação, como nas demais abas internas.
@Preview(
    // Identifica a prévia no painel.
    name = "Finanças — alinhamento padrão",
    // Mostra o fundo da tela.
    showBackground = true,
    // Define a largura de referência.
    widthDp = 412,
    // Define a altura de referência.
    heightDp = 917
)
@Composable
private fun PreviewTelaFinancas() {
    MaterialTheme {
        CompositionLocalProvider(
            // Oculta a saudação apenas nesta prévia de tela interna.
            LocalCabecalhoApp provides DadosCabecalhoApp(mostrarSaudacao = false)
        ) {
            TelaFinancas(
                // Ações vazias permitem visualizar sem navegar.
                aoInicio = {},
                aoAnimais = {},
                aoAdicionar = {},
                aoAgenda = {}
            )
        }
    }
}