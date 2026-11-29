package com.example.gerenciacao

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Calendar

// Mostra o resultado e todas as movimentações do mês e do ano escolhidos.
@Composable
fun TelaFinancasHistorico(
    lancamentos: List<LancamentoAbrigo>,
    aoVoltar: () -> Unit,
    aoInicio: () -> Unit,
    aoAnimais: () -> Unit,
    aoAgenda: () -> Unit,
    ocultar: Boolean,
    aoAlternarVisibilidade: () -> Unit
) {
    // Abre no mês atual e conserva a escolha ao recriar a tela.
    val hoje = Calendar.getInstance()
    val anoAtual = hoje.get(Calendar.YEAR)
    var mesSelecionado by rememberSaveable {
        mutableIntStateOf(hoje.get(Calendar.MONTH))
    }
    var anoSelecionado by rememberSaveable {
        mutableIntStateOf(anoAtual)
    }

    // Disponibiliza o ano atual e os anos com lançamentos registrados.
    val anosDisponiveis = (
            lancamentos.mapNotNull { lancamento ->
                lancamento.data.takeIf(::dataValidaAbrigo)?.takeLast(4)?.toIntOrNull()
            } + anoAtual + anoSelecionado
            ).distinct().sortedDescending()

    // Reutiliza o cartão e a lista de Finanças com o período escolhido aqui.
    ConteudoPeriodoFinanceiro(
        lancamentos = lancamentos,
        mes = mesSelecionado,
        ano = anoSelecionado,
        aoVoltar = aoVoltar,
        aoInicio = aoInicio,
        aoAnimais = aoAnimais,
        aoAdicionar = {},
        aoAgenda = aoAgenda,
        ocultar = ocultar,
        aoAlternarVisibilidade = aoAlternarVisibilidade
    ) {
        // A seta retorna ao resumo financeiro.
        TituloPaginaPadrao(
            titulo = "Histórico financeiro",
            aoVoltar = aoVoltar
        )

        // A seleção do mês atualiza o cartão e as movimentações.
        SeletorRestante(
            rotulo = "Mês",
            valor = MesesFinancas[mesSelecionado],
            opcoes = MesesFinancas.mapIndexed { indice, nome ->
                indice.toString() to nome
            },
            selecionar = { mesSelecionado = it.toInt() }
        )

        // Separa visualmente os controles de mês e ano.
        Spacer(Modifier.height(8.dp))

        // A seleção do ano mantém o mês escolhido.
        SeletorRestante(
            rotulo = "Ano",
            valor = anoSelecionado.toString(),
            opcoes = anosDisponiveis.map { ano ->
                ano.toString() to ano.toString()
            },
            selecionar = { anoSelecionado = it.toInt() }
        )
    }
}
