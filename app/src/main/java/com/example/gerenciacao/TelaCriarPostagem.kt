package com.example.gerenciacao

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as CorAndroid
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas as CanvasCompose
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// Define os modelos de conteúdo e as opções de enquadramento da arte.
private const val MODELO_LAR = "Procura um lar"
private const val MODELO_ADOTADO = "Foi adotado!"
private const val MODELO_CONHECA = "Conheça o bichinho"
private const val LAYOUT_AUTO = "Automático"
private const val LAYOUT_TOPO = "Foto no topo"
private const val LAYOUT_LATERAL = "Foto ao lado"
private const val LAYOUT_MODELO_3 = "Modelo 3 · Coração"

// Monta a arte quadrada usando a mesma paleta do GerenciaCão.
private fun gerarArtePostagemAbrigo(
    titulo: String,
    texto: String,
    abrigo: String,
    modelo: String,
    fundo: Bitmap,
    foto: Bitmap?,
    lateral: Boolean,
    enquadramento: EnquadramentoPublicacao
): Bitmap {
    val arte = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(arte)
    val marrom = CorAndroid.rgb(67, 40, 24)
    val laranja = CorAndroid.rgb(255, 178, 28)
    val verde = CorAndroid.rgb(218, 241, 225)
    val tinta = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    // O fundo é uma imagem sem foto ou texto. As posições são medidas em uma arte de 1080 px.
    canvas.drawBitmap(fundo, null, Rect(0, 0, 1080, 1080), tinta)

    // Desenha a foto sem deformar. A ficha sem foto recebe a patinha do modelo.
    val moldura = molduraFotoPublicacao(lateral, coracao = false)
    val contorno = Path().apply { addRoundRect(moldura, 43f, 43f, Path.Direction.CW) }
    canvas.save()
    canvas.clipPath(contorno)
    tinta.color = CorAndroid.rgb(255, 233, 186)
    canvas.drawRect(moldura, tinta)
    if (foto != null) {
        desenharFotoPublicacao(canvas, foto, moldura, tinta, enquadramento)
    } else {
        tinta.color = laranja
        val cx = moldura.centerX()
        val cy = moldura.centerY()
        canvas.drawOval(cx - 65f, cy - 5f, cx + 65f, cy + 88f, tinta)
        listOf(-87f to -28f, -31f to -76f, 31f to -76f, 87f to -28f).forEach { (x, y) ->
            canvas.drawCircle(cx + x, cy + y, 27f, tinta)
        }
    }
    canvas.restore()

    val xTexto = if (lateral) 606f else 56f
    val larguraTexto = if (lateral) 418 else 968
    val ySelo = if (lateral) 224f else 608f
    val selo = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = marrom
        textSize = 28f
        typeface = Typeface.DEFAULT_BOLD
    }
    tinta.color = if (modelo == MODELO_ADOTADO) verde else laranja
    canvas.drawRoundRect(xTexto, ySelo, xTexto + selo.measureText(modelo) + 44f, ySelo + 57f, 28f, 28f, tinta)
    canvas.drawText(modelo, xTexto + 22f, ySelo + 38f, selo)

    // Limita as linhas para nomes e descrições longas caberem na arte.
    desenharTextoPostagem(canvas, titulo, xTexto, if (lateral) 310f else 688f, larguraTexto, 62f, if (lateral) 3 else 2, marrom, true)
    desenharTextoPostagem(canvas, texto, xTexto, if (lateral) 538f else 838f, larguraTexto, 32f, if (lateral) 6 else 3, marrom)
    desenharTextoPostagem(canvas, abrigo, 56f, 995f, 968, 33f, 1, marrom, true)
    return arte
}

// Preenche as áreas do cartaz vertical com a foto e os dados da ficha.
private fun gerarArtePostagemModelo3(
    fundo: Bitmap,
    foto: Bitmap?,
    nome: String,
    titulo: String,
    descricao: String,
    abrigo: String,
    telefone: String,
    enquadramento: EnquadramentoPublicacao
): Bitmap {
    val arte = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(arte)
    val tinta = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val preto = CorAndroid.rgb(25, 24, 23)
    val azul = CorAndroid.rgb(0, 157, 213)
    val branco = CorAndroid.WHITE
    canvas.drawBitmap(fundo, null, Rect(0, 0, 1080, 1920), tinta)

    // Recorta a foto dentro do coração, sem esticar a imagem.
    val coracao = caminhoCoracaoPublicacao()
    val moldura = molduraFotoPublicacao(lateral = false, coracao = true)
    canvas.save()
    canvas.clipPath(coracao)
    tinta.color = azul
    canvas.drawRect(moldura, tinta)
    if (foto != null) {
        desenharFotoPublicacao(canvas, foto, moldura, tinta, enquadramento)
    } else {
        desenharTextoPostagem(canvas, nome.take(1).uppercase(), 140f, 292f, 800, 210f, 1, branco, true, Layout.Alignment.ALIGN_CENTER)
    }
    canvas.restore()

    // Usa caixas fixas e reaproveita o ajuste de fonte do modelo quadrado.
    val centro = Layout.Alignment.ALIGN_CENTER
    desenharTextoPostagem(canvas, titulo, 132f, 813f, 816, 84f, 2, preto, true, centro)
    tinta.color = azul
    canvas.drawRoundRect(226f, 1038f, 854f, 1150f, 56f, 56f, tinta)
    desenharTextoPostagem(canvas, nome, 250f, 1063f, 580, 52f, 1, branco, true, centro)
    desenharTextoPostagem(canvas, descricao, 150f, 1212f, 780, 41f, 6, preto, false, centro)

    // Usa apenas o contato que já foi informado nos dados do abrigo.
    val rodape = RectF(170f, 1600f, 910f, 1814f)
    tinta.color = branco
    canvas.drawRoundRect(rodape, 46f, 46f, tinta)
    tinta.color = preto
    tinta.style = Paint.Style.STROKE
    tinta.strokeWidth = 5f
    canvas.drawRoundRect(rodape, 46f, 46f, tinta)
    tinta.style = Paint.Style.FILL
    if (telefone.isBlank()) {
        desenharTextoPostagem(canvas, abrigo, 198f, 1683f, 684, 42f, 1, preto, true, centro)
    } else {
        desenharTextoPostagem(canvas, abrigo, 198f, 1640f, 684, 35f, 1, preto, true, centro)
        desenharTextoPostagem(canvas, telefone, 198f, 1704f, 684, 42f, 1, preto, false, centro)
    }

    return arte
}

// Guarda o zoom e a posição como frações da área da foto.
private data class EnquadramentoPublicacao(val zoom: Float = 1f, val x: Float = 0f, val y: Float = 0f)

// Compartilha as medidas do espaço da foto entre o editor e o PNG.
private fun molduraFotoPublicacao(lateral: Boolean, coracao: Boolean): RectF = when {
    coracao -> RectF(118f, 45f, 962f, 812f)
    lateral -> RectF(56f, 104f, 550f, 925f)
    else -> RectF(56f, 58f, 1024f, 580f)
}

private fun caminhoCoracaoPublicacao() = Path().apply {
    moveTo(540f, 227f)
    cubicTo(332f, -27f, 118f, 83f, 144f, 365f)
    cubicTo(173f, 530f, 368f, 681f, 540f, 812f)
    cubicTo(712f, 681f, 907f, 530f, 936f, 365f)
    cubicTo(962f, 83f, 748f, -27f, 540f, 227f)
    close()
}

private fun escalaFotoPublicacao(foto: Bitmap, moldura: RectF, zoom: Float): Float =
    minOf(moldura.width() / foto.width, moldura.height() / foto.height) * zoom

// Define quanto da área da foto pode ser deslocado em cada eixo.
private fun limitesFotoPublicacao(foto: Bitmap, moldura: RectF, zoom: Float): Pair<Float, Float> {
    val escala = escalaFotoPublicacao(foto, moldura, zoom)
    return maxOf((foto.width * escala / moldura.width() - 1f) / 2f, 0.20f) to
            maxOf((foto.height * escala / moldura.height() - 1f) / 2f, 0.20f)
}

// Calcula o encaixe proporcional e mantém parte da foto visível ao arrastar.
private fun posicionarFotoPublicacao(
    foto: Bitmap,
    moldura: RectF,
    ajuste: EnquadramentoPublicacao
): RectF {
    val escala = escalaFotoPublicacao(foto, moldura, ajuste.zoom)
    val largura = foto.width * escala
    val altura = foto.height * escala
    val (limiteX, limiteY) = limitesFotoPublicacao(foto, moldura, ajuste.zoom)
    val esquerda = moldura.centerX() - largura / 2f +
            ajuste.x.coerceIn(-limiteX, limiteX) * moldura.width()
    val topo = moldura.centerY() - altura / 2f +
            ajuste.y.coerceIn(-limiteY, limiteY) * moldura.height()

    return RectF(esquerda, topo, esquerda + largura, topo + altura)
}

// Desenha a mesma posição no editor e na arte exportada.
private fun desenharFotoPublicacao(
    canvas: Canvas,
    foto: Bitmap,
    moldura: RectF,
    tinta: Paint,
    ajuste: EnquadramentoPublicacao
) {
    canvas.drawBitmap(foto, null, posicionarFotoPublicacao(foto, moldura, ajuste), tinta)
}

@Composable
private fun DialogoEnquadrarFotoPublicacao(
    foto: Bitmap,
    lateral: Boolean,
    coracao: Boolean,
    inicial: EnquadramentoPublicacao,
    aoFechar: () -> Unit,
    aoAplicar: (EnquadramentoPublicacao) -> Unit
) {
    var zoom by rememberSaveable { mutableFloatStateOf(inicial.zoom) }
    var x by rememberSaveable { mutableFloatStateOf(inicial.x) }
    var y by rememberSaveable { mutableFloatStateOf(inicial.y) }
    val moldura = remember(lateral, coracao) { molduraFotoPublicacao(lateral, coracao) }
    val caminho = remember(coracao) { if (coracao) caminhoCoracaoPublicacao() else null }
    val tinta = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val proporcao = moldura.width() / moldura.height()

    // Limita o deslocamento também no gesto, para responder na hora ao voltar na direção oposta.
    fun moverFoto(novoZoom: Float, dx: Float = 0f, dy: Float = 0f) {
        zoom = novoZoom.coerceIn(0.75f, 4f)
        val (limiteX, limiteY) = limitesFotoPublicacao(foto, moldura, zoom)
        x = (x + dx).coerceIn(-limiteX, limiteX)
        y = (y + dy).coerceIn(-limiteY, limiteY)
    }

    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Enquadrar foto") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Arraste a foto para centralizar. Use a barra ou dois dedos para ajustar o zoom.")
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val largura = minOf(maxWidth, 228.dp * proporcao)
                    CanvasCompose(
                        modifier = Modifier.width(largura)
                            .aspectRatio(proporcao)
                            .clip(RoundedCornerShape(12.dp))
                            .pointerInput(foto, lateral, coracao) {
                                detectTransformGestures { _, movimento, fatorZoom, _ ->
                                    moverFoto(zoom * fatorZoom, movimento.x / size.width, movimento.y / size.height)
                                }
                            }
                    ) {
                        val tela = drawContext.canvas.nativeCanvas
                        tela.save()
                        tela.scale(size.width / moldura.width(), size.height / moldura.height())
                        tela.translate(-moldura.left, -moldura.top)
                        if (caminho != null) tela.clipPath(caminho) else tela.clipRect(moldura)
                        tinta.color = if (coracao) CorAndroid.rgb(0, 157, 213) else CorAndroid.rgb(255, 233, 186)
                        tela.drawRect(moldura, tinta)
                        desenharFotoPublicacao(tela, foto, moldura, tinta, EnquadramentoPublicacao(zoom, x, y))
                        tela.restore()
                    }
                }
                Text("Aproximar ou afastar")
                Slider(value = zoom, onValueChange = { moverFoto(it) }, valueRange = 0.75f..4f)
                TextButton(onClick = {
                    zoom = 1f
                    x = 0f
                    y = 0f
                }) { Text("Redefinir enquadramento", color = MarromRestante) }
            }
        },
        confirmButton = {
            Button(
                onClick = { aoAplicar(EnquadramentoPublicacao(zoom, x, y)) },
                colors = ButtonDefaults.buttonColors(containerColor = MarromPadraoApp, contentColor = Color.White)
            ) { Text("Aplicar") }
        },
        dismissButton = {
            TextButton(onClick = aoFechar) { Text("Cancelar", color = MarromRestante) }
        }
    )
}


// Mede e desenha uma área de texto com quebra de linha e reticências.
private fun desenharTextoPostagem(
    canvas: Canvas, texto: String, x: Float, y: Float, largura: Int,
    tamanho: Float, linhas: Int, cor: Int, negrito: Boolean = false,
    alinhamento: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
) {
    val tinta = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cor
        textSize = tamanho
        typeface = if (negrito) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
    // Reduz a fonte até o texto caber. No limite mínimo, usa reticências.
    val menorTamanho = tamanho * 0.75f
    fun medir() = StaticLayout.Builder.obtain(texto, 0, texto.length, tinta, largura)
        .setAlignment(alinhamento)
        .setMaxLines(linhas)
        .setEllipsize(TextUtils.TruncateAt.END)
        .setIncludePad(false)
        .build()

    var bloco = medir()
    while ((0 until bloco.lineCount).any { bloco.getEllipsisCount(it) > 0 } && tinta.textSize > menorTamanho) {
        tinta.textSize = (tinta.textSize - 2f).coerceAtLeast(menorTamanho)
        bloco = medir()
    }

    canvas.save()
    canvas.translate(x, y)
    bloco.draw(canvas)
    canvas.restore()
}

// Usa o nome da ficha no primeiro preenchimento do título.
fun tituloPostagemAbrigo(nome: String, modelo: String): String = when (modelo) {
    MODELO_ADOTADO -> "$nome foi adotado!"
    MODELO_CONHECA -> "Conheça $nome"
    else -> "$nome procura um lar"
}

// Abre com a ficha escolhida ou com o primeiro animal quando acessada pelas ações rápidas.
@Composable
fun TelaCriarPostagem(ctx: ContextoAbrigo, animalInicialId: String? = null, layoutInicial: String = LAYOUT_AUTO) {
    val disponiveis = ctx.animais.filterNot { it.arquivado }
    var animalId by rememberSaveable(animalInicialId) {
        mutableStateOf(disponiveis.firstOrNull { it.id == animalInicialId }?.id ?: disponiveis.firstOrNull()?.id.orEmpty())
    }
    val animal = disponiveis.firstOrNull { it.id == animalId }
    val modeloInicial = when {
        animal?.situacao == "Adotado" -> MODELO_ADOTADO
        animal?.situacao == "Disponível" -> MODELO_LAR
        else -> MODELO_CONHECA
    }
    var modelo by rememberSaveable(animalId) { mutableStateOf(modeloInicial) }
    var layoutEscolhido by rememberSaveable(animalId, layoutInicial) { mutableStateOf(layoutInicial) }
    val tituloInicial = tituloPostagemAbrigo(animal?.nome ?: "Bichinho", modelo)
    val textoInicial = animal?.let { ficha ->
        listOf(
            listOf(ficha.idade, ficha.raca).filter { it.isNotBlank() && it != "Não informada" }.joinToString(" · "),
            ficha.sobre.trim()
        ).filter { it.isNotBlank() }.joinToString("\n")
    }.orEmpty()
    var titulo by rememberSaveable(animalId, modelo) { mutableStateOf(tituloInicial.take(120)) }
    var texto by rememberSaveable(animalId, modelo) { mutableStateOf(textoInicial.take(420)) }
    var editar by rememberSaveable { mutableStateOf(false) }
    var trocarPor by rememberSaveable { mutableStateOf<String?>(null) }
    var aviso by rememberSaveable { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    var arquivoPendente by rememberSaveable { mutableStateOf<String?>(null) }
    val textoAlterado = titulo != tituloInicial.take(120) || texto != textoInicial.take(420)
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()

    // Usa a mesma foto já corrigida e carregada na ficha, inclusive quando ela veio da câmera.
    val estadoFoto = key(animal?.fotoUri) { lembrarFotoOriginalFicha(animal?.fotoUri) }
    val foto = estadoFoto.imagem
    val lateral = when (layoutEscolhido) {
        LAYOUT_LATERAL -> true
        LAYOUT_TOPO -> false
        else -> foto != null && foto.height > foto.width
    }
    val abrigo = ctx.dados.abrigo.nome
    val telefone = ctx.dados.abrigo.telefone.trim()
    val modo3 = layoutEscolhido == LAYOUT_MODELO_3

    // Cada formato guarda um ajuste próprio para o animal e a foto selecionados.
    var ajustesFoto by rememberSaveable(animalId, animal?.fotoUri) {
        mutableStateOf(floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f))
    }
    var ajustarFoto by rememberSaveable(animalId, animal?.fotoUri) { mutableStateOf(false) }
    val inicioAjuste = when {
        modo3 -> 6
        lateral -> 3
        else -> 0
    }
    val enquadramento = EnquadramentoPublicacao(
        ajustesFoto[inicioAjuste], ajustesFoto[inicioAjuste + 1], ajustesFoto[inicioAjuste + 2]
    )
    val alterado = textoAlterado || ajustesFoto.indices.any { indice ->
        ajustesFoto[indice] != if (indice % 3 == 0) 1f else 0f
    }
    val recursos = contexto.resources
    val fundo = remember(recursos, modo3) {
        // O terceiro modelo tem um fundo e uma proporção próprios.
        BitmapFactory.decodeResource(
            recursos,
            if (modo3) R.drawable.modelo_arte_adocao_3 else R.drawable.modelo_arte_adocao
        )
    }
    var arte by remember(animalId, titulo, texto, abrigo, telefone, modelo, foto, lateral, fundo, modo3, enquadramento) {
        mutableStateOf<Bitmap?>(null)
    }
    LaunchedEffect(animalId, titulo, texto, abrigo, telefone, modelo, foto, lateral, fundo, modo3, enquadramento, estadoFoto.carregando) {
        if (animal != null && fundo != null && !estadoFoto.carregando) {
            arte = withContext(Dispatchers.Default) {
                val fotoBitmap = foto?.asAndroidBitmap()
                if (modo3) {
                    val chamada = if (titulo == tituloInicial && modelo == MODELO_LAR) "Adote!" else titulo
                    gerarArtePostagemModelo3(fundo, fotoBitmap, animal.nome, chamada, texto, abrigo, telefone, enquadramento)
                } else {
                    gerarArtePostagemAbrigo(titulo, texto, abrigo, modelo, fundo, fotoBitmap, lateral, enquadramento)
                }
            }
        }
    }
    val previa = remember(arte) { arte?.asImageBitmap() }

    // Copia para o destino o mesmo PNG que a pessoa aprovou na prévia.
    val salvar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val nomeArquivo = arquivoPendente
        arquivoPendente = null
        if (nomeArquivo != null) escopo.launch {
            ocupado = true
            val resultado = withContext(Dispatchers.IO) {
                val temporario = File(contexto.cacheDir, nomeArquivo)
                try {
                    runCatching {
                        if (uri != null) {
                            val saida = contexto.contentResolver.openOutputStream(uri)
                                ?: error("Destino indisponível")
                            saida.use { destino ->
                                temporario.inputStream().use { origem -> origem.copyTo(destino) }
                            }
                        }
                    }
                } finally {
                    temporario.delete()
                }
            }
            ocupado = false
            when {
                resultado.isFailure -> aviso = "Não foi possível salvar a arte. Tente outro local."
                uri != null -> runCatching {
                    val compartilhar = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newRawUri("Arte GerenciaCão", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    contexto.startActivity(Intent.createChooser(compartilhar, "Compartilhar arte"))
                }.onFailure { aviso = "A imagem foi salva. O menu de compartilhamento está indisponível." }
                else -> Unit
            }
        }
    }

    BaseRestante(ctx, "Criar arte para divulgação", aba = "Animais", alterado = alterado) {
        if (disponiveis.isEmpty()) {
            Text("Cadastre um bichinho antes de criar uma arte.")
        } else {
            SeletorRestante("Bichinho", animal?.nome ?: "Selecione", disponiveis.map { it.id to it.nome }) {
                if (it != animalId) {
                    if (alterado) trocarPor = "animal:$it" else animalId = it
                }
            }

            val modelos = if (animal?.situacao == "Adotado") {
                listOf(MODELO_ADOTADO, MODELO_CONHECA)
            } else if (animal?.situacao == "Disponível") {
                listOf(MODELO_LAR, MODELO_CONHECA)
            } else {
                listOf(MODELO_CONHECA)
            }
            SeletorRestante("Modelo", modelo, modelos.map { it to it }) {
                if (it != modelo) {
                    if (textoAlterado) trocarPor = "modelo:$it" else modelo = it
                }
            }
            // Seleciona o formato da arte sem mudar a ficha nem o modelo de texto.
            val formatos = listOf(LAYOUT_AUTO, LAYOUT_TOPO, LAYOUT_LATERAL, LAYOUT_MODELO_3)
            SeletorRestante("Formato da arte", layoutEscolhido, formatos.map { it to it }) {
                layoutEscolhido = it
            }

            Text("Prévia da arte", color = MarromRestante)
            if (previa != null) {
                Image(previa, "Prévia: $titulo. $texto", Modifier.fillMaxWidth().aspectRatio(if (modo3) 9f / 16f else 1f), contentScale = ContentScale.Fit)
            } else if (fundo == null) {
                Text("O fundo do modelo não pôde ser carregado.")
            } else {
                Text("Preparando a prévia…")
            }

            // Mostra a entrada para a edição enquanto os campos estão recolhidos.
            if (!editar) {
                Button(
                    onClick = { editar = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MarromPadraoApp, contentColor = Color.White)
                ) {
                    Text("Editar publicação")
                }
            }
            if (editar) {
                CampoRestante("Título da publicação", titulo, { titulo = it.take(120) })
                CampoRestante("Descrição da publicação", texto, { texto = it.take(420) }, longo = true)
                if (foto != null) {
                    OutlinedButton(
                        onClick = { ajustarFoto = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MarromPadraoApp)
                    ) { Text("Ajustar enquadramento da foto") }
                }
            }

            BotaoRestante(
                if (ocupado) "Criando imagem…" else "Criar e compartilhar",
                !ocupado && arquivoPendente == null && arte != null
            ) {
                val pronta = arte
                if (titulo.isBlank()) {
                    aviso = "Informe um título para a publicação."
                } else if (pronta != null) {
                    ocupado = true
                    escopo.launch {
                        // Congela a prévia em um arquivo temporário antes de abrir o seletor.
                        val resultado = withContext(Dispatchers.IO) {
                            runCatching {
                                val arquivo = File.createTempFile("arte-gerenciacao-", ".png", contexto.cacheDir)
                                try {
                                    arquivo.outputStream().use { check(pronta.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                                    arquivo.name
                                } catch (falha: Exception) {
                                    arquivo.delete()
                                    throw falha
                                }
                            }
                        }
                        ocupado = false
                        resultado.onSuccess { nome ->
                            arquivoPendente = nome
                            runCatching { salvar.launch("GerenciaCao-${animalId.take(8)}.png") }
                                .onFailure {
                                    arquivoPendente = null
                                    withContext(Dispatchers.IO) { File(contexto.cacheDir, nome).delete() }
                                    aviso = "Não foi possível abrir o seletor para salvar a arte."
                                }
                        }.onFailure { aviso = "Não foi possível preparar a imagem." }
                    }
                }
            }

            // Recolhe os campos depois da ação principal e preserva as alterações da prévia.
            if (editar) {
                OutlinedButton(
                    onClick = { editar = false },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MarromPadraoApp)
                ) {
                    Text("Fechar edição")
                }
            }
        }
    }

    // Confirma o enquadramento na publicação sem gravar alterações na ficha.
    if (ajustarFoto && foto != null) {
        DialogoEnquadrarFotoPublicacao(
            foto = remember(foto) { foto.asAndroidBitmap() },
            lateral = lateral,
            coracao = modo3,
            inicial = enquadramento,
            aoFechar = { ajustarFoto = false },
            aoAplicar = { ajuste ->
                ajustesFoto = ajustesFoto.copyOf().also {
                    it[inicioAjuste] = ajuste.zoom
                    it[inicioAjuste + 1] = ajuste.x
                    it[inicioAjuste + 2] = ajuste.y
                }
                ajustarFoto = false
            }
        )
    }

    // Pede confirmação quando a troca descartaria alterações da publicação.
    trocarPor?.let { alvo ->
        AlertDialog(
            onDismissRequest = { trocarPor = null },
            title = { Text("Descartar as alterações?") },
            text = { Text("A troca vai preencher a publicação com os dados da ficha selecionada.") },
            confirmButton = {
                TextButton(onClick = {
                    if (alvo.startsWith("animal:")) animalId = alvo.removePrefix("animal:")
                    else modelo = alvo.removePrefix("modelo:")
                    trocarPor = null
                    editar = false
                }) { Text("Descartar e trocar") }
            },
            dismissButton = { TextButton(onClick = { trocarPor = null }) { Text("Continuar editando") } }
        )
    }
    aviso?.let { MensagemRestante(it) { aviso = null } }
}

// Usa uma foto de demonstração que já existe nos recursos do aplicativo.
@Preview(name = "Arte da Lua", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun PreviewTelaCriarPostagem() {
    PreviaArtePostagem(LAYOUT_AUTO)
}

// Abre o cartaz vertical na prévia do Android Studio.
@Preview(name = "Modelo 3 · Coração", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun PreviewModelo3Postagem() {
    PreviaArtePostagem(LAYOUT_MODELO_3)
}

@Composable
private fun PreviaArtePostagem(layout: String) {
    val contexto = LocalContext.current
    val ctx = contextoPreviewRestante()
    val animais = remember(contexto) { criarAnimaisDemonstracao(contexto) }
    MaterialTheme {
        TelaCriarPostagem(
            ContextoAbrigo(ctx.dados, animais.ifEmpty { ctx.animais }, ctx.atualizar, ctx.abrir, ctx.voltar, ctx.principal, ctx.verAnimal),
            animalInicialId = "demo-lua",
            layoutInicial = layout
        )
    }
}
