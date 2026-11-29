package com.example.gerenciacao

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Define as cores da ficha individual.
// Usa o mesmo fundo das telas internas do aplicativo.
private val FundoFicha = FundoPadraoApp
private val LaranjaFicha = Color(0xFFFFAD43)
private val MarromFicha = Color(0xFF493020)
private val PessegoFicha = Color(0xFFFFDFB8)

// Mostra os dados do animal selecionado na lista.
// Os campos adicionais têm valores padrão até serem incluídos no cadastro.
@Composable
fun TelaFichaAnimal(
    animal: AnimalExemplo,
    aoVoltar: () -> Unit,
    aoInicio: () -> Unit,
    aoAgenda: () -> Unit,
    aoAdicionar: () -> Unit,
    aoEditar: () -> Unit,
    aoAcompanharAdocao: (() -> Unit)? = null,
    corPelagem: String = animal.corPelagem,
    pesoPorte: String = animal.porte,
    comportamento: String = animal.comportamento,
    resumoAdocao: String = "",
    etapasAdocao: List<String> = emptyList(),
    aoArquivar: (() -> Unit)? = null,
    aoRestaurar: (() -> Unit)? = null,
    aoCriarArte: (() -> Unit)? = null,
    aoAlterarSituacao: ((String) -> Unit)? = null
) {
    // Fecha o menu ao trocar de ficha e mantém o estado em rotações de tela.
    var editarSituacao by rememberSaveable(animal.id) { mutableStateOf(false) }

    // Controla os detalhes complementares e o acompanhamento na própria ficha.
    var adocaoAberta by rememberSaveable(animal.id) { mutableStateOf(false) }

    var confirmarArquivamento by rememberSaveable(animal.id) {
        mutableStateOf(false)
    }

    if (confirmarArquivamento) {
        AlertDialog(
            onDismissRequest = { confirmarArquivamento = false },
            title = {
                Text("Arquivar a ficha de ${animal.nome}?")
            },
            text = {
                Text(
                    "Ela ficará em Fichas arquivadas e poderá ser restaurada por até 30 dias. Após esse prazo, será excluída definitivamente."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmarArquivamento = false
                        aoArquivar?.invoke()
                    }
                ) {
                    Text("Arquivar ficha")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmarArquivamento = false }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    val avisos = remember { SnackbarHostState() }
    val escopo = rememberCoroutineScope()

    val avisar: (String) -> Unit = { mensagem ->
        escopo.launch {
            avisos.currentSnackbarData?.dismiss()
            avisos.showSnackbar(mensagem)
        }
    }

    // Carrega a fotografia original, preservando a imagem enviada pelo usuário.
    val estadoFoto = lembrarFotoOriginalFicha(animal.fotoUri)
    val foto = estadoFoto.imagem

    // Reúne os registros para leitura sem gravar textos duplicados no cadastro.
    val historicoExibido = listOfNotNull(
        animal.vacinacoes.takeIf { it.isNotBlank() }?.let { "Vacinações\n" + it },
        animal.condicoesSaude.takeIf { it.isNotBlank() }?.let { "Condições de saúde\n" + it },
        animal.medicamentos.takeIf { it.isNotBlank() }?.let { "Medicamentos em uso\n" + it },
        animal.historicoMedico.takeIf { it.isNotBlank() }
    ).joinToString("\n\n")
    // Usa o mesmo texto e cor da situação que aparecem nos cartões da lista.
    val situacaoAtual = normalizarSituacaoFicha(animal.situacao)
    val corSituacao = when (situacaoAtual) {
        "Disponível" -> Color(0xFFBCEB83)
        "Visita marcada" -> Color(0xFFFFDE83)
        "Em tratamento" -> Color(0xFFFFC48C)
        "Adotado" -> Color(0xFFFFB0B0)
        else -> Color(0xFFE5DFD5)
    }

    // Mostra o símbolo correspondente ao sexo informado.
    val simboloSexo = when (animal.sexo) {
        "Fêmea" -> "♀"
        "Macho" -> "♂"
        else -> ""
    }

    val corSexo = if (animal.sexo == "Fêmea") {
        Color(0xFFFF6587)
    } else {
        Color(0xFF428ACB)
    }

    // Converte a informação de castração em um texto legível.
    val castracao = when (animal.castrado) {
        true -> if (animal.sexo == "Fêmea") "Castrada" else "Castrado"
        false -> if (animal.sexo == "Fêmea") {
            "Não castrada"
        } else {
            "Não castrado"
        }
        null -> "Não informado"
    }

    BackHandler(onBack = aoVoltar)

    // Mantém a estrutura e o menu inferior já usados no projeto.
    MolduraPadraoApp(
        containerColor = FundoFicha,
        // Oculta o botão de mais somente na ficha individual.
        floatingActionButton = {},
        snackbarHost = {
            SnackbarHost(avisos)
        },
        bottomBar = {
            MenuInferiorInicio(
                avisar,
                selecionado = "Animais",
                aoInicio = aoInicio,
                aoAnimais = aoVoltar,
                aoAdicionar = aoAdicionar,
                aoAgenda = aoAgenda
            )
        }
    ) { espacos ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(espacos)
                .background(FundoFicha)
                .verticalScroll(rememberScrollState())
        ) {
            // Deixa o botão de voltar sozinho acima da foto.
            Box(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(top = 22.dp, bottom = 12.dp)
            ) {
                BotaoVoltarPadrao(aoVoltar = aoVoltar)
            }

            // Apresenta a foto original em um recipiente padrão para todas as fichas.
            Surface(
                // Mantém as margens e a altura iguais para todos os animais.
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp)
                    // Usa a mesma proporção do formulário e do editor.
                    .aspectRatio(4f / 3f),
                shape = RoundedCornerShape(20.dp),
                // Mantém um fundo neutro nas áreas não ocupadas pela foto.
                color = Color(0xFF96D7F4),
                // Delimita a imagem de maneira discreta.
                border = BorderStroke(1.dp, Color(0xFFE6DDD3))
            ) {
                Box(
                    // Usa toda a área disponível dentro dos cantos arredondados.
                    modifier = Modifier.fillMaxSize(),
                    // Centraliza a fotografia ou o estado vazio.
                    contentAlignment = Alignment.Center
                ) {
                    val imagem = foto
                    if (imagem != null) {
                        Image(
                            // Mostra a fotografia do animal selecionado, incluindo o cenário original.
                            bitmap = imagem,
                            // Identifica o animal da foto.
                            contentDescription = "Foto de " + animal.nome,
                            // Ocupa a área padrão sem mudar a altura da ficha.
                            modifier = Modifier.fillMaxSize(),
                            // PNG transparente aparece inteiro; foto opaca preenche a área com recorte central.
                            contentScale = if (estadoFoto.transparente) {
                                // Preserva o recorte inteiro sobre o azul.
                                ContentScale.Fit
                            } else {
                                // Preenche o recipiente sem faixas laterais e sem esticar a foto.
                                ContentScale.Crop
                            },
                            // Centraliza fotos verticais, horizontais e PNGs transparentes.
                            alignment = Alignment.Center
                        )
                    } else if (estadoFoto.carregando) {
                        CircularProgressIndicator(
                            // Mantém o indicador proporcional ao recipiente.
                            modifier = Modifier.size(28.dp),
                            // Usa a cor dos controles do aplicativo.
                            color = MarromFicha
                        )
                    } else {
                        Column(
                            // Mantém respiro em torno da indicação de ausência de imagem.
                            modifier = Modifier.padding(24.dp),
                            // Centraliza ícone e mensagem.
                            horizontalAlignment = Alignment.CenterHorizontally,
                            // Separa a patinha da mensagem.
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                // Usa a patinha neutra já existente no projeto.
                                painter = painterResource(R.drawable.inicio_pata),
                                // A mensagem abaixo descreve o estado.
                                contentDescription = null,
                                // Mantém o ícone proporcional ao recipiente.
                                modifier = Modifier.size(40.dp),
                                // Usa um marrom suave.
                                tint = MarromFicha.copy(alpha = 0.45f)
                            )
                            Text(
                                // Diferencia uma imagem ausente de uma falha de leitura.
                                text = if (estadoFoto.erro) "Não foi possível abrir a foto" else "Sem foto cadastrada",
                                // Mantém o aviso legível.
                                fontSize = 14.sp,
                                // Centraliza uma mensagem que ocupe mais de uma linha.
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                // Usa a cor auxiliar da ficha.
                                color = Color(0xFF796B60)
                            )
                        }
                    }
                    // Sobrepõe o lápis no canto da foto e abre a edição completa da ficha.
                    if (!animal.arquivado) {
                        FilledIconButton(
                            onClick = aoEditar,
                            modifier = Modifier.align(Alignment.TopEnd)
                                .padding(8.dp)
                                .semantics { contentDescription = "Editar ficha" },
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MarromFicha,
                                contentColor = Color.White
                            )
                        ) {
                            IconeLapisFicha(Color.White)
                        }
                    }
                }
            }
            // Mantém nome, sexo e situação juntos abaixo da foto.
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(top = 10.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NomeAnimalFicha(
                    titulo = animal.nome,
                    simboloSexo = simboloSexo,
                    corSexo = corSexo,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.widthIn(max = 140.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = corSituacao
                        ) {
                            Text(
                                text = situacaoAtual,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                fontSize = 15.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = MarromFicha
                            )
                        }

                        // O lápis alterna a disponibilidade sem abrir o formulário da ficha.
                        if (aoAlterarSituacao != null && !animal.arquivado) {
                            IconButton(
                                onClick = { editarSituacao = true },
                                modifier = Modifier.semantics {
                                    contentDescription = "Editar situação do animal"
                                }
                            ) {
                                IconeLapisFicha(MarromFicha)
                            }

                            DropdownMenu(
                                expanded = editarSituacao,
                                onDismissRequest = { editarSituacao = false }
                            ) {
                                SituacoesDaFicha.forEach { situacao ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                situacao,
                                                fontWeight = if (situacao == situacaoAtual) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            editarSituacao = false
                                            if (situacao != situacaoAtual) aoAlterarSituacao(situacao)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Separa o nome e a situação do cartão de dados do animal.
            HorizontalDivider(
                // Mantém a linha alinhada ao conteúdo.
                modifier = Modifier.padding(horizontal = 22.dp),
                // Usa um traço discreto.
                thickness = 1.dp,
                // Mantém a cor suave das divisórias do protótipo.
                color = Color(0xFFE6DDD3)
            )
            Column(
                // Mantém margens uniformes sem criar moldura externa.
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp)
                    .padding(top = 22.dp, bottom = 16.dp)
            ) {
                // Agrupa os dados da ficha em um cartão com as informações lado a lado.
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE6DDD3))
                ) {
                    Column(Modifier.padding(14.dp)) {
                        TituloSecaoLeituraFicha("Dados do animal")
                        Spacer(Modifier.height(8.dp))

                        LinhaLeituraFicha(
                            "Espécie",
                            when (animal.especie) {
                                "Cães" -> "Cão"
                                "Gatos" -> "Gato"
                                else -> animal.especie
                            }
                        )
                        LinhaLeituraFicha("Raça", animal.raca)
                        LinhaLeituraFicha("Idade", animal.idade)
                        LinhaLeituraFicha("Sexo", animal.sexo)
                        LinhaLeituraFicha("Status reprodutivo", castracao)

                        // Exibe informações complementares quando estiverem preenchidas.
                        if (corPelagem.isNotBlank()) LinhaLeituraFicha("Cor", corPelagem)
                        if (pesoPorte.isNotBlank()) LinhaLeituraFicha("Porte", pesoPorte)
                        if (comportamento.isNotBlank()) LinhaLeituraFicha("Comportamento", comportamento)
                    }
                }
                // Separa os dados objetivos do texto sobre o animal.
                Spacer(Modifier.height(28.dp))
                TituloSecaoLeituraFicha("Sobre " + animal.nome)
                // Aproxima o parágrafo do seu título.
                Spacer(Modifier.height(12.dp))
                Text(
                    // Exibe a descrição recebida, sem limitar artificialmente as linhas.
                    text = animal.sobre.ifBlank { "Sem descrição cadastrada." },
                    // Mantém a descrição legível como no PDF.
                    fontSize = 17.sp,
                    // Define respiro entre as linhas.
                    lineHeight = 25.sp,
                    // Mantém o marrom principal.
                    color = MarromFicha
                )

                if (animal.observacoes.isNotBlank()) {
                    // Mostra as observações complementares sem criar um bloco vazio.
                    Spacer(Modifier.height(20.dp))
                    TituloSecaoLeituraFicha("Observações")
                    Spacer(Modifier.height(10.dp))
                    Text(
                        // Exibe o texto que foi salvo no formulário.
                        text = animal.observacoes,
                        // Mantém a leitura dos demais parágrafos.
                        fontSize = 16.sp,
                        // Separa as linhas.
                        lineHeight = 23.sp,
                        // Usa o marrom principal.
                        color = MarromFicha
                    )
                }

                // Separa o histórico das informações de rotina.
                Spacer(Modifier.height(28.dp))
                TituloSecaoLeituraFicha("Histórico de saúde")
                // Separa o título da área de registros.
                Spacer(Modifier.height(12.dp))
                Surface(
                    // Mantém a área de registros na largura da ficha.
                    modifier = Modifier.fillMaxWidth(),
                    // Usa o fundo suave do PDF.
                    // Aparece atrás das partes transparentes do PNG.
                    color = Color(0xFFB7E7FC),
                    // Arredonda somente o bloco do histórico.
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        // Define o espaço interno do bloco de registros.
                        modifier = Modifier.padding(16.dp),
                        // Separa o aviso vazio da explicação.
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (historicoExibido.isBlank()) {
                            Text(
                                // Explica a ausência de registros sem inventar tratamentos.
                                text = "Nenhum registro cadastrado",
                                // Destaca o estado vazio.
                                fontSize = 16.sp,
                                // Destaca o título do aviso.
                                fontWeight = FontWeight.SemiBold,
                                // Usa o marrom da ficha.
                                color = MarromFicha
                            )
                            Text(
                                // Explica o conteúdo futuro da seção.
                                text = "Vacinas, consultas e tratamentos aparecerão aqui quando forem registrados.",
                                // Mantém a explicação secundária.
                                fontSize = 14.sp,
                                // Mantém a leitura em mais de uma linha.
                                lineHeight = 20.sp,
                                // Usa a cor auxiliar do protótipo.
                                color = Color(0xFF796B60)
                            )
                        } else {
                            Text(
                                // Exibe somente o histórico do animal selecionado.
                                text = historicoExibido,
                                // Mantém os registros legíveis.
                                fontSize = 16.sp,
                                // Separa as linhas dos registros.
                                lineHeight = 23.sp,
                                // Mantém contraste com o fundo claro.
                                color = MarromFicha
                            )
                        }
                    }
                }

                // Mostra esta ação apenas quando o fluxo de adoção está disponível.
                aoAcompanharAdocao?.let { abrirAdocoes ->
                    // Mostra o resumo da adoção quando houver informações.
                    Spacer(Modifier.height(16.dp))
                    if (resumoAdocao.isNotBlank()) {
                        Text(resumoAdocao, fontSize = 14.sp, color = MarromFicha)
                        Spacer(Modifier.height(8.dp))
                    }

                    // Separa o resumo do botão.
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        // Abre diretamente a tela de acompanhamento deste animal.
                        onClick = abrirAdocoes,
                        enabled = !animal.arquivado,
                        // Mantém o botão na largura do conteúdo.
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        // Mantém o formato aprovado no PDF.
                        shape = RoundedCornerShape(14.dp),
                        // Usa um contorno marrom discreto.
                        border = BorderStroke(1.dp, MarromFicha),
                        // Mantém o texto marrom sobre o fundo da ficha.
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MarromFicha)
                    ) {
                        Text(
                            // Define o título fixo do botão.
                            text = "Acompanhar adoção",
                            // Mantém o tamanho do texto dos botões.
                            fontSize = 16.sp,
                            // Destaca a ação.
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Abre a arte já preenchida com a foto e os dados desta ficha.
                if (!animal.arquivado && aoCriarArte != null) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = aoCriarArte,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        // Usa fundo marrom e texto branco no botão de divulgação.
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MarromFicha,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Criar arte para divulgação")
                    }
                }

                Spacer(Modifier.height(16.dp))

                if (animal.arquivado) {
                    Text(
                        text = "Esta ficha está arquivada. Restaure para voltar a editá-la.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MarromFicha
                    )

                    Button(
                        onClick = { aoRestaurar?.invoke() },
                        enabled = aoRestaurar != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF432818),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Restaurar ficha")
                    }
                } else if (aoArquivar != null) {
                    TextButton(
                        onClick = { confirmarArquivamento = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Arquivar ficha",
                            color = MarromFicha,
                            fontSize = 15.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }


}

// Reaproveita o ícone de lápis nas duas ações de edição.
@Composable
private fun IconeLapisFicha(cor: Color) {
    Canvas(Modifier.size(20.dp)) {
        val lapis = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.84f)
            lineTo(size.width * 0.22f, size.height * 0.60f)
            lineTo(size.width * 0.70f, size.height * 0.12f)
            lineTo(size.width * 0.88f, size.height * 0.30f)
            lineTo(size.width * 0.40f, size.height * 0.78f)
            close()
        }
        drawPath(lapis, color = cor)
    }
}

// Mostra o nome com o símbolo do sexo no mesmo texto, mesmo quando quebra linha.
@Composable
private fun NomeAnimalFicha(
    titulo: String,
    simboloSexo: String,
    corSexo: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = androidx.compose.ui.text.buildAnnotatedString {
            append(titulo)
            if (simboloSexo.isNotEmpty()) {
                append(" ")
                pushStyle(androidx.compose.ui.text.SpanStyle(color = corSexo, fontSize = 26.sp))
                append(simboloSexo)
                pop()
            }
        },
        modifier = modifier,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        color = MarromFicha
    )
}

// Identifica uma seção sem criar caixas ou títulos gigantes.
@Composable
private fun TituloSecaoLeituraFicha(
    // Recebe o título da seção.
    titulo: String
) {
    Text(
        // Mostra o título.
        text = titulo,
        // Mantém a hierarquia aprovada no PDF.
        fontSize = 20.sp,
        // Define a altura das linhas do título.
        lineHeight = 26.sp,
        // Dá destaque à seção.
        fontWeight = FontWeight.Bold,
        // Mantém o marrom principal.
        color = MarromFicha
    )
}

// Alinha o rótulo à esquerda e o dado à direita, com uma divisória abaixo.
@Composable
private fun LinhaLeituraFicha(
    // Identifica a informação.
    titulo: String,
    // Recebe o valor cadastrado.
    valor: String
) {
    // Padroniza a apresentação de dados ausentes.
    val semDado = valor.isBlank() || valor.trim().equals("Não informado", ignoreCase = true)
    Column {
        Row(
            // Deixa a altura crescer quando há textos longos ou fonte ampliada.
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 12.dp),
            // Separa o rótulo do valor.
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            // Alinha pelo topo para manter a leitura em múltiplas linhas.
            verticalAlignment = Alignment.Top
        ) {
            Text(
                // Mostra o nome do campo de forma discreta.
                text = titulo,
                // Reserva parte da linha para o rótulo.
                modifier = Modifier.weight(0.46f),
                // Mantém o rótulo menor que o dado.
                fontSize = 15.sp,
                // Define a distância entre linhas do rótulo.
                lineHeight = 22.sp,
                // Usa a cor auxiliar do PDF.
                color = Color(0xFF796B60)
            )
            Text(
                // Usa dois hífens quando não há informação.
                text = if (semDado) "--" else valor.trim(),
                // Reserva o restante da linha e informa o significado dos hífens.
                modifier = Modifier.weight(0.54f).semantics {
                    if (semDado) contentDescription = titulo + ": não informado"
                },
                // Destaca o valor do campo.
                fontSize = 18.sp,
                // Mantém a leitura confortável em mais de uma linha.
                lineHeight = 24.sp,
                // Destaca o dado sem usar títulos grandes.
                fontWeight = FontWeight.SemiBold,
                // Alinha os valores pela mesma margem direita.
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                // Suaviza o indicador de ausência de dados.
                color = if (semDado) Color(0xFF796B60) else MarromFicha
            )
        }
        HorizontalDivider(
            // Usa um traço fino entre as informações.
            thickness = 1.dp,
            // Mantém a cor discreta das divisórias do PDF.
            color = Color(0xFFE6DDD3)
        )
    }
}
// Guarda o resultado da leitura sem misturar fotos de animais diferentes.
internal data class EstadoFotoOriginalFicha(
    // Identifica a fotografia à qual o resultado pertence.
    val origem: String? = null,
    // Guarda a imagem pronta para exibição.
    val imagem: ImageBitmap? = null,
    // Identifica transparência real nos pixels, sem depender da extensão do arquivo.
    val transparente: Boolean = false,
    // Indica que a leitura ainda está em andamento.
    val carregando: Boolean = false,
    // Indica que a fotografia cadastrada não pôde ser lida.
    val erro: Boolean = false
)

// Carrega a fotografia original com redução de memória e correção de orientação.
@Composable
internal fun lembrarFotoOriginalFicha(
    // Recebe o endereço da imagem cadastrada.
    endereco: String?
): EstadoFotoOriginalFicha {
    // Obtém o leitor de imagens do Android.
    val contexto = LocalContext.current
    val resultado by produceState(
        // Inicia sem reaproveitar a foto de outro animal.
        initialValue = EstadoFotoOriginalFicha(
            origem = endereco,
            carregando = !endereco.isNullOrBlank()
        ),
        // Refaz a leitura quando o endereço da foto muda.
        key1 = endereco,
        // Refaz a leitura quando o contexto muda.
        key2 = contexto
    ) {
        if (endereco.isNullOrBlank()) {
            value = EstadoFotoOriginalFicha(origem = endereco)
        } else {
            value = EstadoFotoOriginalFicha(origem = endereco, carregando = true)
            try {
                val imagem = withContext(Dispatchers.IO) {
                    val uri = Uri.parse(endereco)
                    val resolver = contexto.contentResolver
                    val limites = BitmapFactory.Options().apply {
                        // Consulta as dimensões sem carregar toda a foto.
                        inJustDecodeBounds = true
                    }
                    resolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, limites)
                    }
                    if (limites.outWidth <= 0 || limites.outHeight <= 0) {
                        throw java.io.IOException("Imagem inválida.")
                    }
                    val opcoes = BitmapFactory.Options().apply {
                        // Limita a resolução para não carregar uma foto gigante na memória.
                        inSampleSize = 1
                        while (maxOf(limites.outWidth, limites.outHeight) / inSampleSize > 1600) {
                            inSampleSize *= 2
                        }
                        // Preserva as partes transparentes quando a foto já é PNG.
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val original = resolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opcoes)
                    } ?: throw java.io.IOException("Não foi possível ler a imagem.")

                    // Lê a rotação da câmera usando a API que já existe no Android 7 ou superior.
                    val orientacao = runCatching {
                        resolver.openInputStream(uri)?.use {
                            android.media.ExifInterface(it).getAttributeInt(
                                android.media.ExifInterface.TAG_ORIENTATION,
                                android.media.ExifInterface.ORIENTATION_NORMAL
                            )
                        } ?: android.media.ExifInterface.ORIENTATION_NORMAL
                    }.getOrDefault(android.media.ExifInterface.ORIENTATION_NORMAL)

                    val matriz = android.graphics.Matrix()
                    when (orientacao) {
                        android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matriz.setScale(-1f, 1f)
                        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matriz.setRotate(180f)
                        android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                            matriz.setRotate(180f)
                            matriz.postScale(-1f, 1f)
                        }
                        android.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
                            matriz.setRotate(90f)
                            matriz.postScale(-1f, 1f)
                        }
                        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matriz.setRotate(90f)
                        android.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
                            matriz.setRotate(-90f)
                            matriz.postScale(-1f, 1f)
                        }
                        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matriz.setRotate(-90f)
                    }
                    val corrigida = if (matriz.isIdentity) original else {
                        // Gira apenas a cópia em memória, preservando o arquivo enviado.
                        Bitmap.createBitmap(
                            original, 0, 0, original.width, original.height, matriz, true
                        )
                    }
                    // Analisa os pixels; hasAlpha sozinho também pode ser verdadeiro em uma foto opaca.
                    val preparacao = prepararTransparenciaFicha(corrigida)
                    preparacao.first.asImageBitmap() to preparacao.second
                }
                value = EstadoFotoOriginalFicha(
                    // Associa o resultado ao animal correto.
                    origem = endereco,
                    // Exibe a foto ou o recorte transparente preparado.
                    imagem = imagem.first,
                    // Escolhe automaticamente o fundo e o enquadramento.
                    transparente = imagem.second
                )
            } catch (cancelado: kotlinx.coroutines.CancellationException) {
                // Cancela a leitura quando a ficha é fechada.
                throw cancelado
            } catch (_: Exception) {
                // Mantém uma indicação neutra quando a foto não está acessível.
                value = EstadoFotoOriginalFicha(origem = endereco, erro = true)
            }
        }
    }
    // Impede mostrar a foto anterior durante a troca de animal.
    return if (resultado.origem == endereco) resultado else {
        EstadoFotoOriginalFicha(origem = endereco, carregando = !endereco.isNullOrBlank())
    }
}
// Reconhece transparência real e remove apenas margens externas vazias do PNG.
// Detecta transparência sem desfazer o enquadramento escolhido.
private fun prepararTransparenciaFicha(
    // Recebe a imagem com a orientação já corrigida.
    bitmap: Bitmap
): Pair<Bitmap, Boolean> {
    // Imagens sem canal de transparência permanecem intactas.
    if (!bitmap.hasAlpha()) return bitmap to false

    // Lê uma linha por vez para limitar o uso de memória.
    val linha = IntArray(bitmap.width)
    var temTransparencia = false
    var temConteudo = false

    for (y in 0 until bitmap.height) {
        bitmap.getPixels(
            linha, 0, bitmap.width,
            0, y, bitmap.width, 1
        )

        for (pixel in linha) {
            // Consulta a transparência real de cada pixel.
            val alpha = pixel ushr 24
            if (alpha < 250) temTransparencia = true
            if (alpha >= 16) temConteudo = true
        }
    }

    // Impede cadastrar uma imagem completamente invisível.
    if (!temConteudo) {
        throw java.io.IOException("A imagem está completamente transparente.")
    }

    // Preserva o espaço e a posição definidos pelo usuário.
    return bitmap to temTransparencia
}

// Mostra a ficha no painel de prévia do Android Studio.
@Preview(
    name = "Ficha do animal",
    showBackground = true,
    widthDp = 412,
    heightDp = 917
)
@Composable
private fun PreviaTelaFichaAnimal() {
    MaterialTheme {
        val contexto = LocalContext.current
        // Permite testar a troca em modo interativo sem gravar na lista do app.
        var animal by remember {
            mutableStateOf(
                (criarAnimaisDemonstracao(contexto).firstOrNull() ?: AnimaisExemplo.first())
                    .copy(situacao = "Disponível")
            )
        }
        TelaFichaAnimal(
            animal = animal,
            aoAlterarSituacao = { animal = animal.copy(situacao = it) },
            aoVoltar = {},
            aoInicio = {},
            aoAgenda = {},
            aoAdicionar = {},
            aoEditar = {}
        )
    }
}
