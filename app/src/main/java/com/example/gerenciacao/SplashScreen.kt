package com.example.gerenciacao

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect

// GERENCIACÃO — NOVO PROJETO
// Splash Screen reaproveitada do projeto original.

// Permite reativar as telas de adoção quando o acompanhamento voltar ao app.
private const val FLUXO_ADOCAO_ATIVO = false

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme()
            ) {

                /* Inicialização original do perfil desativada temporariamente.
                // Mantenha este bloco comentado enquanto usar criarPerfilDemonstracao.
                // Na integração com a API, substitua os dados demonstrativos pelo perfil real.
                // Estado demonstrativo compartilhado entre home e perfil.
                var dadosMeuPerfil by rememberSaveable { mutableStateOf(DadosMeuPerfil()) }*/

                // Obtém o contexto para localizar a foto de demonstração.
                val contextoPerfil = LocalContext.current

                // Inicia o perfil com a foto demonstrativa e permite editar depois.
                var dadosMeuPerfil by rememberSaveable {
                    mutableStateOf(criarPerfilDemonstracao(contextoPerfil))
                }
                val fotoDaPessoa = lembrarFotoMeuPerfil(dadosMeuPerfil.fotoUri)
                var origemPerfil by rememberSaveable { mutableStateOf("inicio") }

                var telaAtual by rememberSaveable {
                    mutableStateOf("abertura")
                }

                // Guarda as fichas da demonstracao durante a sessao e a rotacao da tela.
                // O Tico ja inicia adotado para combinar com seu processo demonstrativo em acompanhamento.

                // Código antigo desativado: substituído pelos animais com fotos de DadosDemonstracao.kt.
                // Mantenha este bloco comentado para não declarar a variável animais duas vezes.
                /*var animais by rememberSaveable {
                    mutableStateOf(ArrayList(AnimaisExemplo.map { if (it.nome == "Tico") it.copy(situacao = "Adotado") else it }))
                }*/

                // Obtém o contexto para localizar as fotos do drawable deste aplicativo.
                val contextoDemonstracao = androidx.compose.ui.platform.LocalContext.current

                // Consulta o arquivo local antes de iniciar os exemplos.
                val cargaFichas = remember(contextoDemonstracao) {
                    runCatching { carregarFichasLocais(contextoDemonstracao) }
                }

                var animais by rememberSaveable {
                    mutableStateOf(
                        prepararArquivosAnimais(
                            cargaFichas.getOrNull()
                                ?: criarAnimaisDemonstracao(contextoDemonstracao)
                        )
                    )
                }

// Compartilha o horário usado na lista de arquivadas.
                var agoraArquivos by remember {
                    mutableStateOf(System.currentTimeMillis())
                }

                var avisoArquivo by remember {
                    mutableStateOf<String?>(null)
                }

// Reavalia o prazo ao abrir e a cada minuto enquanto o app estiver aberto.
                LaunchedEffect(Unit) {
                    while (true) {
                        agoraArquivos = System.currentTimeMillis()
                        val atualizados = prepararArquivosAnimais(animais, agoraArquivos)

                        if (atualizados != animais) {
                            animais = atualizados
                        }

                        delay(60_000L)
                    }
                }

// Grava as mudanças em sequência, fora da interface.
                LaunchedEffect(Unit) {
                    if (cargaFichas.isFailure) {
                        // Evita sobrescrever um arquivo existente que não pôde ser lido.
                        avisoArquivo = "Não foi possível carregar as fichas salvas. Nesta sessão, as alterações não serão gravadas no aparelho."
                    } else {
                        snapshotFlow { animais.toList() }.collect { lista ->
                            val resultado = withContext(Dispatchers.IO) {
                                runCatching {
                                    salvarFichasLocais(contextoDemonstracao, lista)
                                }
                            }

                            if (resultado.isFailure) {
                                avisoArquivo = "Não foi possível salvar as fichas no aparelho. Verifique o espaço disponível."
                            }
                        }
                    }
                }

                avisoArquivo?.let { mensagem ->
                    MensagemRestante(mensagem) {
                        avisoArquivo = null
                    }
                }

                // Cria os exemplos uma vez e mantem seus vinculos por ID durante a sessao.
                var processosAdocao by rememberSaveable {
                    mutableStateOf(criarProcessosAdocaoExemplo(animais))
                }
                var origemNovaFicha by rememberSaveable { mutableStateOf("animais") }

                // Lembra de onde o usuario abriu o painel de acoes rapidas.
                var origemAdicionar by rememberSaveable { mutableStateOf("inicio") }

                // Identifica a ficha por ID para separar ate animais com o mesmo nome.
                var animalSelecionadoId by rememberSaveable { mutableStateOf<String?>(null) }
                var animalEmEdicaoId by rememberSaveable { mutableStateOf<String?>(null) }
                // Lembra o processo e as origens para os botoes Voltar.
                var processoSelecionadoId by rememberSaveable { mutableStateOf<String?>(null) }
                var origemAcompanhamento by rememberSaveable { mutableStateOf("adocoes") }
                // Permite voltar à ficha quando Adoções for aberta por ela.
                var origemAdocoes by rememberSaveable { mutableStateOf("animais") }
                // Guarda de onde a ficha do animal foi aberta, para a seta voltar
                var origemFicha by rememberSaveable { mutableStateOf("animais") }
                // Guarda o estado de cada tela ao navegar pelo aplicativo.
                val estadoLista = rememberSaveableStateHolder()
                // Compartilha a visibilidade dos valores entre Finanças e Histórico.
                var ocultarValoresFin by rememberSaveable { mutableStateOf(false) }
                // A rede de conexoes e separada da equipe e das permissoes do proprio abrigo.
                var abrigoRedeSelecionadoId by rememberSaveable { mutableStateOf<String?>(null) }
                var conexoesRede by rememberSaveable { mutableStateOf(arrayListOf("cantinho-focinhos")) }

                /* Dados adicionais ficam apenas no estado local salvo pelo Android.
                var dadosRestantes by rememberSaveable { mutableStateOf(dadosRestantesExemplo(animais)) }*/

                // Reabre a Agenda salva no aparelho, inclusive depois de reiniciar.
                val agendaSalva = remember(contextoDemonstracao) {
                    runCatching { LembretesAgenda.carregarCompromissos(contextoDemonstracao) }
                }
                var avisoAgenda by remember { mutableStateOf<String?>(null) }
                var dadosRestantes by rememberSaveable {
                    val base = dadosRestantesExemplo(animais)
                    val compromissosSalvos = agendaSalva.getOrNull()
                    mutableStateOf(
                        if (compromissosSalvos != null) base.copy(compromissos = compromissosSalvos)
                        else adicionarCompromissoApresentacao(dados = base, animais = animais)
                    )
                }

                // Criar, reagendar ou excluir um compromisso atualiza o armazenamento e os alarmes.
                LaunchedEffect(contextoDemonstracao) {
                    if (agendaSalva.isFailure) {
                        avisoAgenda = "Não foi possível ler a agenda salva. Os dados existentes foram preservados."
                    } else {
                        snapshotFlow { dadosRestantes.compromissos }.collect { compromissos ->
                            val resultado = withContext(Dispatchers.IO) {
                                runCatching { LembretesAgenda.salvarCompromissos(contextoDemonstracao, compromissos) }
                            }
                            if (resultado.isFailure) {
                                avisoAgenda = "Não foi possível salvar a agenda ou atualizar seus lembretes."
                            }
                        }
                    }
                }
                avisoAgenda?.let { mensagem -> MensagemRestante(mensagem) { avisoAgenda = null } }

                // Atualiza somente os títulos antigos dos lançamentos demonstrativos.
                LaunchedEffect(Unit) {
                    dadosRestantes = dadosRestantes.copy(
                        lancamentos = dadosRestantes.lancamentos.map { registro ->
                            when {
                                registro.natureza == NaturezaAbrigo.DINHEIRO &&
                                        Regex("Doação de exemplo [0-9]+")
                                            .matches(registro.descricao) ->
                                    registro.copy(descricao = "Doação")

                                registro.natureza == NaturezaAbrigo.DESPESA &&
                                        Regex("Despesa de exemplo [0-9]+")
                                            .matches(registro.descricao) ->
                                    registro.copy(descricao = "Despesa de ração")

                                else -> registro
                            }
                        }
                    )
                }


                var pilhaRestante by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
                // Atualiza a foto de demonstração sem repor compromissos excluídos.
                LaunchedEffect(MODO_DEMONSTRACAO) {
                    // Carrega a foto do abrigo definida nos dados de demonstração.
                    dadosRestantes = adicionarFotoAbrigoDemonstracao(
                        // Usa o contexto já existente.
                        contexto = contextoDemonstracao,
                        // Mantém os dados atuais do aplicativo.
                        dados = dadosRestantes
                    )
                }
                val abrirRestante: (String) -> Unit = { destino ->
                    if (destino != telaAtual) {
                        pilhaRestante = ArrayList(pilhaRestante + telaAtual)
                        telaAtual = destino
                    }
                }
                val contextoRestante = ContextoAbrigo(
                    dados = dadosRestantes,
                    animais = animais,
                    atualizar = { dadosRestantes = it },
                    abrir = abrirRestante,
                    voltar = {
                        estadoLista.removeState(telaAtual)
                        val anterior = pilhaRestante.lastOrNull() ?: "inicio"
                        pilhaRestante = ArrayList(pilhaRestante.dropLast(1))
                        telaAtual = anterior
                    },
                    principal = { destino ->
                        estadoLista.removeState(telaAtual)
                        if (destino == "adicionar") origemAdicionar = telaAtual
                        pilhaRestante = arrayListOf()
                        telaAtual = destino
                    },
                    verAnimal = { id ->
                        origemFicha = telaAtual
                        animalSelecionadoId = id
                        telaAtual = "ficha_animal"
                    }
                )

                // Disponibiliza o destino Financas ao menu de todas as telas.
                CompositionLocalProvider(
                    // Liga o botão + das telas à página de Ações rápidas.
                    LocalAdicionarFlutuanteApp provides {
                        if (telaAtual != "adicionar") {
                            // Guarda a tela atual para retornar ao apertar Voltar.
                            origemAdicionar = telaAtual

                            // Abre a página de Ações rápidas.
                            telaAtual = "adicionar"
                        }
                    },
                    LocalAbrirFinancas provides { telaAtual = "financas" },
                    LocalAbrirLoja provides { pilhaRestante = arrayListOf(); telaAtual = "loja" },
                    LocalCabecalhoApp provides DadosCabecalhoApp(
                        nome = dadosMeuPerfil.nome,
                        // Mantém a saudação apenas no Início e nas Ações rápidas.
                        mostrarSaudacao = telaAtual == "inicio" || telaAtual == "adicionar",
                        categoria = "${dadosRestantes.membros.firstOrNull { it.id == dadosRestantes.usuarioLocalId }?.funcao?.titulo ?: dadosMeuPerfil.funcao} · ${dadosRestantes.abrigo.nome}",
                        foto = fotoDaPessoa,
                        aoPerfil = {
                            if (telaAtual != "perfil") { origemPerfil = telaAtual; telaAtual = "perfil" }
                        },
                        // Direciona o acesso compartilhado para a Loja atual.
                        aoParcerias = { telaAtual = "loja" },
                        aoSair = { pilhaRestante = arrayListOf(); telaAtual = "login" },
                        aoDescartarRascunho = { estadoLista.removeState(telaAtual) }
                    )
                ) {
                    when (telaAtual) {
                        // A vitrine conserva busca e categorias quando o usuario abre uma oferta.
                        "loja" -> estadoLista.SaveableStateProvider("loja") {
                            TelaLoja(contextoRestante)
                        }
                        // Conserva busca, filtros, aba e posicao de rolagem ao abrir e fechar uma ficha.
                        "redes_conexoes" -> estadoLista.SaveableStateProvider("redes_conexoes") {
                            TelaRedesConexoes(
                                ctx = contextoRestante,
                                abrigos = AbrigosRedeExemplo,
                                conexoes = conexoesRede.toSet(),
                                aoAbrirAbrigo = { id ->
                                    abrigoRedeSelecionadoId = id
                                    abrirRestante("informacoes_abrigo")
                                }
                            )
                        }
                        // A mesma ficha de informacoes atende qualquer abrigo escolhido pelo ID.
                        "informacoes_abrigo" -> estadoLista.SaveableStateProvider("informacoes_abrigo") {
                            val abrigo = AbrigosRedeExemplo.firstOrNull { it.id == abrigoRedeSelecionadoId }
                            TelaInformacoesAbrigo(
                                ctx = contextoRestante,
                                abrigo = abrigo,
                                conectado = abrigo?.id in conexoesRede,
                                aoDefinirConexao = { conectar ->
                                    if (abrigo != null) {
                                        conexoesRede = ArrayList(if (conectar) (conexoesRede + abrigo.id).distinct()
                                        else conexoesRede.filterNot { it == abrigo.id })
                                    }
                                }
                            )
                        }
                        // Os formularios compartilham estado, mas cada rota conserva seu rascunho.
                        in DestinosRestantes -> estadoLista.SaveableStateProvider(telaAtual) {
                            RotasRestantes(telaAtual, contextoRestante)
                        }

                        // SPLASH SCREEN
                        "abertura" -> TelaAbertura(
                            aoTerminar = {
                                telaAtual = "login"
                            }
                        )

                        // LOGIN
                        "login" -> TelaLogin(
                            // Abre o inicio do prototipo depois de validar os campos de acesso.
                            aoAcessar = {
                                telaAtual = "inicio"
                            },
                            // Abre o cadastro quando o usuario toca em criar conta.
                            aoAbrirCadastro = {
                                telaAtual = "cadastro"
                            },
                            // Abre a recuperacao de senha pelo link da tela de login.
                            aoRecuperarSenha = {
                                telaAtual = "recuperar_senha"
                            }
                        )

                        // CADASTRO
                        "cadastro" -> TelaCadastro(
                            aoVoltarLogin = {
                                telaAtual = "login"
                            },
                            // Retorna ao login apos validar o cadastro, sem criar conta real.
                            aoConcluirCadastro = {
                                telaAtual = "login"
                            }
                        )
                        // Mantem a tela inicial separada dos formularios de acesso.
                        "inicio" -> TelaInicio(
                            // Liga o cartao Encontre cuidadores perto de voce ao novo fluxo.
                            aoEncontrarCuidadores = { abrirRestante("redes_conexoes") },
                            // O banner abre a lista de parcerias pela navegacao que ja existe.
                            imagemParceria = R.drawable.pedigree,
                            // Abre a Loja atual pelo banner do Início.
                            aoAbrirParcerias = { telaAtual = "loja" },
                            compromissos = dadosRestantes.compromissos,
                            // Compartilha as fichas e fotos com a agenda do Início.
                            animais = animais,
                            // Abre um novo compromisso a partir das ações rápidas do Início.
                            aoNovoCompromisso = {
                                dadosRestantes = dadosRestantes.copy(editarCompromissoId = null)
                                abrirRestante("novo_compromisso")
                            },
                            // Abre os mesmos detalhes utilizados na agenda completa.
                            aoAbrirCompromisso = { id ->
                                // Identifica o compromisso escolhido.
                                dadosRestantes = dadosRestantes.copy(
                                    compromissoId = id
                                )
                                // Abre a tela de detalhes existente.
                                abrirRestante("detalhes_compromisso")
                            },
                            // Seleciona o dia do aviso antes de abrir a agenda.
                            aoAbrirAgendaNaData = { data ->
                                // A agenda já lê agendaDataAlvo e seleciona dia, mês e ano.
                                dadosRestantes = dadosRestantes.copy(agendaDataAlvo = data)
                                // Abre o calendário com a data enviada pelo Início.
                                telaAtual = "agenda"
                            },
                            aoRegistrarDoacao = { abrirRestante("registrar_doacao") },
                            aoRegistrarDespesa = { abrirRestante("registrar_despesa") },
                            // Reflete os dados editados no perfil, sem fixar nome ou foto.
                            nomePessoa = dadosMeuPerfil.nome,
                            categoriaPessoa = "${dadosRestantes.membros.firstOrNull { it.id == dadosRestantes.usuarioLocalId }?.funcao?.titulo ?: dadosMeuPerfil.funcao} · ${dadosRestantes.abrigo.nome}",
                            fotoPerfil = fotoDaPessoa,
                            aoAbrirPerfil = {
                                origemPerfil = "inicio"
                                telaAtual = "perfil"
                            },
                            // Liga o item Agenda ao calendario.
                            aoAgenda = { telaAtual = "agenda" },
                            aoSair = {
                                telaAtual = "login"
                            },
                            // Abre a lista tanto pelo menu quanto pelo atalho de bichinhos.
                            aoAbrirAnimais = { telaAtual = "animais" },
                            // O botao central abre as acoes; o atalho de cadastro permanece direto.
                            aoAdicionar = {
                                origemAdicionar = "inicio"
                                telaAtual = "adicionar"
                            },
                            aoNovaFicha = {
                                animalEmEdicaoId = null
                                origemNovaFicha = "inicio"
                                telaAtual = "nova_ficha"
                            },
                            // Conta apenas os animais ativos que ainda estão no abrigo.
                            totalAnimaisNoAbrigo = animais.count {
                                !it.arquivado && it.situacao != "Adotado"
                            },
                            // Usa a capacidade cadastrada em Meu abrigo.
                            capacidadeAbrigo = dadosRestantes.abrigo.capacidade,
                            // Conta as fichas marcadas como Adotado, inclusive arquivadas.
                            totalAnimaisAdotados = animais.count {
                                it.situacao.equals("Adotado", ignoreCase = true)
                            },
                            // Abre a tela que contém os dados do abrigo.
                            aoVerDadosAbrigo = {
                                abrirRestante("meu_abrigo")
                            },
                        )
                        // Retorna ao inicio pelo menu inferior ou pelo botao Voltar do Android.
                        "animais" -> estadoLista.SaveableStateProvider("lista_animais") { TelaAnimais(
                            // Liga o item Agenda ao calendario.
                            aoAgenda = { telaAtual = "agenda" },
                            aoVoltarInicio = { telaAtual = "inicio" },
                            aoAdocoes = {
                                if (FLUXO_ADOCAO_ATIVO) {
                                    origemAdocoes = "animais"
                                    telaAtual = "adocoes"
                                }
                            },
                            aoArquivadas = { telaAtual = "fichas_arquivadas" },
                            aoCadastrarAnimal = {
                                animalEmEdicaoId = null
                                origemNovaFicha = "animais"
                                telaAtual = "nova_ficha"
                            },
                            aoCriarPostagem = {
                                abrirRestante("criar_postagem")
                            },
                            animais = animais,
                            aoAdicionar = {
                                origemAdicionar = "animais"
                                telaAtual = "adicionar"
                            },
                            aoAbrirFicha = { id ->
                                origemFicha = "animais"
                                animalSelecionadoId = id
                                telaAtual = "ficha_animal"
                            }
                        ) }

                        "fichas_arquivadas" -> TelaFichasArquivadas(
                            animais = animais,
                            agora = agoraArquivos,
                            aoVoltar = { telaAtual = "animais" },
                            aoInicio = { telaAtual = "inicio" },
                            aoAgenda = { telaAtual = "agenda" },
                            aoAbrirFicha = { id ->
                                origemFicha = "fichas_arquivadas"
                                animalSelecionadoId = id
                                telaAtual = "ficha_animal"
                            },
                            aoRestaurar = { id ->
                                val agora = System.currentTimeMillis()

                                // Não restaura uma ficha cujo prazo já terminou.
                                animais = ArrayList(
                                    animais.filterNot {
                                        arquivoAnimalVencido(it, agora)
                                    }.map {
                                        if (it.id == id && it.arquivado) {
                                            it.copy(
                                                arquivado = false,
                                                arquivadoEm = null
                                            )
                                        } else it
                                    }
                                )
                            }
                        )

                        // Mantem a busca e os filtros do painel ao alternar entre destinos.
                        "adocoes" -> if (FLUXO_ADOCAO_ATIVO) estadoLista.SaveableStateProvider("adocoes") {
                            TelaAdocoes(
                                animais = animais,
                                processos = processosAdocao,
                                // Retorna à ficha ou à lista de animais, conforme a origem.
                                aoVoltar = { telaAtual = origemAdocoes },
                                aoInicio = { telaAtual = "inicio" },
                                aoAnimais = { telaAtual = "animais" },
                                aoAgenda = { telaAtual = "agenda" },
                                aoAdicionar = {
                                    origemAdicionar = "adocoes"
                                    telaAtual = "adicionar"
                                },
                                aoAbrirProcesso = { id ->
                                    processoSelecionadoId = id
                                    origemAcompanhamento = "adocoes"
                                    telaAtual = "acompanhar_adocao"
                                }
                            )
                        } else {
                            LaunchedEffect(Unit) { telaAtual = "animais" }
                        }
                        // Resolve sempre o processo e o animal atuais pelo ID.
                        "acompanhar_adocao" -> if (FLUXO_ADOCAO_ATIVO) {
                            // Ao vir da ficha, usa o animal selecionado, mesmo sem processo.
                            val processoPeloId = processosAdocao.firstOrNull {
                                it.id == processoSelecionadoId
                            }
                            val idAnimal = if (origemAcompanhamento == "ficha_animal") {
                                animalSelecionadoId
                            } else {
                                processoPeloId?.animalId
                            }
                            val animal = animais.firstOrNull {
                                it.id == idAnimal && !it.arquivado
                            }
                            // Mantém o processo vinculado ao mesmo animal exibido.
                            val processo = if (origemAcompanhamento == "ficha_animal") {
                                processosAdocao.firstOrNull { it.animalId == idAnimal }
                            } else {
                                processoPeloId?.takeIf { it.animalId == idAnimal }
                            }

                            if (animal != null) {
                                TelaAcompanharAdocao(
                                    // Exibe os dados da ficha escolhida.
                                    animal = animal,
                                    // Aceita ausência de processo sem bloquear a tela.
                                    processo = processo,
                                    // Retorna ao lugar de onde o acompanhamento foi aberto.
                                    aoVoltar = { telaAtual = origemAcompanhamento },
                                    aoInicio = { telaAtual = "inicio" },
                                    aoAnimais = { telaAtual = "animais" },
                                    aoAgenda = { telaAtual = "agenda" },
                                    aoAdicionar = {
                                        origemAdicionar = "acompanhar_adocao"
                                        telaAtual = "adicionar"
                                    },
                                    aoVerFicha = {
                                        animalSelecionadoId = animal.id
                                        origemFicha = "acompanhar_adocao"
                                        telaAtual = "ficha_animal"
                                    },
                                    aoAlterarEtapa = { etapa ->
                                        // Atualiza somente um processo realmente cadastrado.
                                        if (processo != null) {
                                            processosAdocao = ArrayList(processosAdocao.map {
                                                if (it.id == processo.id) {
                                                    it.copy(
                                                        etapa = etapa,
                                                        proximaAcao = proximaAcaoAdocao(etapa)
                                                    )
                                                } else it
                                            })
                                        }
                                    },
                                    aoConfirmarAdocao = {
                                        // Mantém a ficha e o processo sincronizados.
                                        if (processo != null) {
                                            animais = ArrayList(animais.map {
                                                if (it.id == animal.id) it.copy(situacao = "Adotado") else it
                                            })
                                            processosAdocao = ArrayList(processosAdocao.map {
                                                if (it.id == processo.id) {
                                                    it.copy(
                                                        etapa = EtapaAdocao.ACOMPANHAMENTO,
                                                        proximaAcao = proximaAcaoAdocao(EtapaAdocao.ACOMPANHAMENTO)
                                                    )
                                                } else it
                                            })
                                        }
                                    }
                                )
                            } else {
                                // Volta à lista se a ficha foi removida ou arquivada.
                                LaunchedEffect(idAnimal) { telaAtual = "animais" }
                            }
                        } else {
                            LaunchedEffect(Unit) { telaAtual = "animais" }
                        }
                        // Usa uma unica tela para qualquer animal escolhido, inclusive novas fichas.
                        "ficha_animal" -> {
                            // Permite consultar uma arquivada enquanto o prazo não venceu.
                            val animal = animais.firstOrNull {
                                it.id == animalSelecionadoId &&
                                        !arquivoAnimalVencido(it)
                            }
                            if (animal != null) {
                                TelaFichaAnimal(
                                    // Liga o item Agenda ao calendario.
                                    aoAgenda = { telaAtual = "agenda" },
                                    animal = animal,
                                    aoArquivar = {
                                        val agora = System.currentTimeMillis()

                                        animais = ArrayList(animais.map {
                                            if (it.id == animal.id) {
                                                it.copy(
                                                    arquivado = true,
                                                    arquivadoEm = agora
                                                )
                                            } else it
                                        })

                                        animalSelecionadoId = null
                                        animalEmEdicaoId = null
                                        telaAtual = "animais"
                                    },
                                    aoRestaurar = {
                                        val agora = System.currentTimeMillis()
                                        val vencida = arquivoAnimalVencido(animal, agora)

                                        animais = ArrayList(
                                            animais.filterNot {
                                                arquivoAnimalVencido(it, agora)
                                            }.map {
                                                if (it.id == animal.id) {
                                                    it.copy(
                                                        arquivado = false,
                                                        arquivadoEm = null
                                                    )
                                                } else it
                                            }
                                        )

                                        if (vencida) {
                                            animalSelecionadoId = null
                                            telaAtual = "fichas_arquivadas"
                                        } else {
                                            // A ficha restaurada passa a pertencer à lista ativa.
                                            origemFicha = "animais"
                                        }
                                    },
                                    aoVoltar = { telaAtual = origemFicha },
                                    aoInicio = { telaAtual = "inicio" },
                                    aoAdicionar = {
                                        origemAdicionar = "ficha_animal"
                                        telaAtual = "adicionar"
                                    },
                                    aoAcompanharAdocao = if (FLUXO_ADOCAO_ATIVO) {
                                        {
                                            origemAdocoes = "ficha_animal"
                                            telaAtual = "adocoes"
                                        }
                                    } else null,
                                    aoEditar = {
                                        animalEmEdicaoId = animal.id
                                        telaAtual = "editar_ficha"
                                    },
                                    // Mantém a ficha na pilha de navegação ao abrir a arte.
                                    aoCriarArte = { abrirRestante("criar_postagem_ficha") },
                                    // Atualiza a ficha compartilhada e dispara o salvamento local já existente.
                                    aoAlterarSituacao = { situacao ->
                                        if (situacao in SituacoesDaFicha) {
                                            animais = ArrayList(animais.map { ficha ->
                                                if (ficha.id == animal.id && !ficha.arquivado) {
                                                    ficha.copy(situacao = situacao)
                                                } else {
                                                    ficha
                                                }
                                            })
                                        }
                                    }
                                )
                            } else {
                                LaunchedEffect(animalSelecionadoId) { telaAtual = "animais" }
                            }
                        }
                        // Carrega na primeira prévia o animal da ficha que abriu a tela.
                        "criar_postagem_ficha" -> estadoLista.SaveableStateProvider("criar_postagem_ficha") {
                            TelaCriarPostagem(contextoRestante, animalInicialId = animalSelecionadoId)
                        }

                        // Edita o registro escolhido e devolve a ficha atualizada ao detalhe.
                        "editar_ficha" -> {
                            val animal = animais.firstOrNull { it.id == animalEmEdicaoId && !it.arquivado }
                            if (animal != null) {
                                TelaEditarFicha(
                                    animal = animal,
                                    aoVoltar = { telaAtual = "ficha_animal" },
                                    aoInicio = { telaAtual = "inicio" },
                                    aoAnimais = { telaAtual = "animais" },
                                    aoAgenda = { telaAtual = "agenda" },
                                    aoAdicionar = {
                                        origemAdicionar = "editar_ficha"
                                        telaAtual = "adicionar"
                                    },
                                    aoSalvar = { atualizado ->
                                        // Substitui pelo ID, sem criar uma segunda ficha.
                                        animais = ArrayList(animais.map { if (it.id == atualizado.id) atualizado else it })
                                        animalSelecionadoId = atualizado.id
                                        animalEmEdicaoId = null
                                        telaAtual = "ficha_animal"
                                    },
                                    aoArquivar = { id ->
                                        // Oculta a ficha da lista ativa e conserva os dados na sessao.
                                        animais = ArrayList(animais.map { if (it.id == id) it.copy(arquivado = true) else it })
                                        animalSelecionadoId = null
                                        animalEmEdicaoId = null
                                        telaAtual = "animais"
                                    }
                                )
                            } else {
                                LaunchedEffect(animalEmEdicaoId) { telaAtual = "animais" }
                            }
                        }
                        // Valida a nova ficha e adiciona apenas a lista local, sem banco de dados.
                        "nova_ficha" -> TelaNovaFicha(
                            // Liga o item Agenda ao calendario.
                            aoAgenda = { telaAtual = "agenda" },
                            animalInicial = animais.firstOrNull { it.id == animalEmEdicaoId },
                            aoVoltar = { telaAtual = origemNovaFicha },
                            aoInicio = { telaAtual = "inicio" },
                            aoAnimais = { telaAtual = "animais" },
                            aoAdicionar = {
                                // Preserva a origem quando o formulario foi aberto pelo atalho direto.
                                if (origemNovaFicha != "adicionar") origemAdicionar = origemNovaFicha
                                telaAtual = "adicionar"
                            },
                            aoSalvar = { animal ->
                                // Atualiza a ficha existente ou inclui uma nova sem duplicar a edicao.
                                animais = if (animalEmEdicaoId != null) {
                                    ArrayList(animais.map { if (it.id == animalEmEdicaoId) animal else it })
                                } else ArrayList(animais + animal)
                                animalEmEdicaoId = null
                                telaAtual = "animais"
                            }
                        )
                        // Centraliza os atalhos do botao mais e liga o cadastro ja existente.
                        "adicionar" -> TelaAdicionar(
                            // Relaciona a tela de origem à sua aba principal.
                            abaOrigem = when (origemAdicionar) {
                                // Fichas e divulgação pertencem a Animais.
                                "animais",
                                "ficha_animal",
                                "nova_ficha",
                                "editar_ficha",
                                "adocoes",
                                "acompanhar_adocao",
                                "criar_postagem",
                                "divulgacao" -> "Animais"

                                // Cadastros financeiros pertencem a Finanças.
                                "financas",
                                "registrar_doacao",
                                "registrar_despesa",
                                "relatorios" -> "Finanças"

                                // Compromissos pertencem à Agenda.
                                "agenda",
                                "novo_compromisso",
                                "detalhes_compromisso" -> "Agenda"

                                // Mantém a identificação da Loja.
                                "loja",
                                "oferta_parceiro",
                                "criar_anuncio" -> "Loja"

                                // O Início apresenta todas as ações.
                                else -> "Início"
                            },
                            aoRegistrarDoacao = { abrirRestante("registrar_doacao") },
                            aoRegistrarDespesa = { abrirRestante("registrar_despesa") },
                            aoAgendarCuidado = {
                                dadosRestantes = dadosRestantes.copy(editarCompromissoId = null)
                                abrirRestante("novo_compromisso")
                            },
                            aoCriarPostagem = { abrirRestante("criar_postagem") },
                            // Abre a Loja atual pelo atalho das Ações rápidas.
                            aoParcerias = { telaAtual = "loja" },
                            aoDivulgacao = { abrirRestante("divulgacao") },
                            // Liga o item Agenda ao calendario.
                            aoAgenda = { telaAtual = "agenda" },
                            aoVoltar = { telaAtual = origemAdicionar },
                            aoInicio = { telaAtual = "inicio" },
                            aoAnimais = { telaAtual = "animais" },
                            aoCadastrarBichinho = {
                                animalEmEdicaoId = null
                                origemNovaFicha = "adicionar"
                                telaAtual = "nova_ficha"
                            }
                        )
                        // Conserva o mes e o dia selecionados ao alternar entre as telas.
                        "agenda" -> estadoLista.SaveableStateProvider("agenda") {
                            TelaAgendaIntegrada(contextoRestante)
                        }
                        // Preserva o periodo e o filtro quando o usuario troca de tela.
                        "financas", "historico_financeiro" -> estadoLista.SaveableStateProvider(telaAtual) {
                            val noHistorico = telaAtual == "historico_financeiro"

                            TelaFinancas(
                                lancamentos = dadosRestantes.lancamentos,
                                historico = noHistorico,
                                aoAbrirHistorico = { telaAtual = "historico_financeiro" },
                                aoVoltar = {
                                    telaAtual = if (noHistorico) "financas" else "inicio"
                                },
                                ocultar = ocultarValoresFin,
                                aoAlternarVisibilidade = {
                                    ocultarValoresFin = !ocultarValoresFin
                                },
                                aoRegistrarDoacao = { abrirRestante("registrar_doacao") },
                                aoRegistrarDespesa = { abrirRestante("registrar_despesa") },
                                aoRelatorios = { abrirRestante("relatorios") },
                                aoPerfil = {
                                    origemPerfil = "financas"
                                    telaAtual = "perfil"
                                },
                                aoInicio = { telaAtual = "inicio" },
                                aoAnimais = { telaAtual = "animais" },
                                aoAgenda = { telaAtual = "agenda" },
                                aoAdicionar = {
                                    origemAdicionar = "financas"
                                    telaAtual = "adicionar"
                                }
                            )
                        }
                        // Perfil usa uma unica fonte de dados compartilhada com a home.
                        "perfil" -> TelaMeuPerfil(
                            dados = dadosMeuPerfil.copy(abrigo = dadosRestantes.abrigo.nome,
                                funcao = dadosRestantes.membros.firstOrNull { it.id == dadosRestantes.usuarioLocalId }?.funcao?.titulo ?: dadosMeuPerfil.funcao),
                            aoAbrirAbrigo = { abrirRestante("meu_abrigo") },
                            // Abre a mesma tela de equipe acessada pelo Meu abrigo.
                            aoAbrirEquipe = { abrirRestante("equipe_abrigo") },
                            // Abre Segurança e privacidade ao tocar em Segurança e acesso.
                            aoSeguranca = { abrirRestante("seguranca_privacidade") },
                            // Abre as preferências ao tocar em Notificações no Meu perfil.
                            aoNotificacoes = { abrirRestante("preferencias_notificacoes") },
                            // Compartilha o nome pessoal com o membro correspondente na equipe.
                            // Abre esta página pelo botão Aparência e acessibilidade do Meu perfil.
                            aoAparencia = { abrirRestante("aparencia_acessibilidade") },
                            aoAtualizarPerfil = { atualizados ->
                                dadosMeuPerfil = atualizados
                                dadosRestantes = dadosRestantes.copy(membros = dadosRestantes.membros.map {
                                    if (it.id == dadosRestantes.usuarioLocalId) it.copy(nome = atualizados.nome) else it
                                })
                            },
                            aoVoltar = { telaAtual = origemPerfil },
                            aoInicio = { telaAtual = "inicio" },
                            aoAnimais = { telaAtual = "animais" },
                            aoAgenda = { telaAtual = "agenda" },
                            aoAdicionar = {
                                origemAdicionar = "perfil"
                                telaAtual = "adicionar"
                            },
                            aoSair = {
                                dadosMeuPerfil = DadosMeuPerfil()
                                telaAtual = "login"
                            }
                        )
                        "recuperar_senha" -> TelaEsqueciSenha(
                            aoVoltarLogin = {
                                telaAtual = "login"
                            }
                        )
                    }
                }
            }
        }
    }
}

// Guarda as posições das letras do logotipo.
private data class LetraSplash(
    val imagem: Int,
    val x: Float,
    val y: Float,
    val largura: Float,
    val altura: Float
)

// SPLASH SCREEN ORIGINAL
@Composable
fun TelaAbertura(
    aoTerminar: () -> Unit = {}
) {

    var letrasVisiveis by remember {
        mutableIntStateOf(0)
    }

    // Posições retiradas do frame original 412 × 917.
    val letras = remember {
        listOf(
            // GERENCIA
            LetraSplash(R.drawable.g, 100f, 537f, 44f, 51f),
            LetraSplash(R.drawable.e, 145f, 559f, 22f, 26f),
            LetraSplash(R.drawable.r, 168f, 562f, 19f, 23f),
            LetraSplash(R.drawable.e, 188f, 559f, 22f, 26f),
            LetraSplash(R.drawable.n, 211f, 559f, 26f, 26f),
            LetraSplash(R.drawable.c, 238f, 560f, 21f, 24f),
            LetraSplash(R.drawable.i, 256f, 557f, 15f, 34f),
            LetraSplash(R.drawable.a, 269f, 559f, 25f, 23f),

            // CÃO
            LetraSplash(R.drawable.c, 243f, 582f, 41f, 44f),
            LetraSplash(R.drawable.acifrao, 285f, 588f, 26f, 31f),
            LetraSplash(R.drawable.o, 306f, 582f, 35.06f, 37.77f)
        )
    }

    // Animação: uma letra de cada vez.
    LaunchedEffect(Unit) {
        delay(500L)

        repeat(letras.size) {
            letrasVisiveis++
            delay(200L)
        }

        // Mantém o nome completo na tela.
        delay(1000L)

        // Abre a próxima tela.
        aoTerminar()
    }

    var tamanhoTela by remember {
        mutableStateOf(IntSize.Zero)
    }

    val densidade = LocalDensity.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFFF8EF))
            .onSizeChanged {
                tamanhoTela = it
            },
        contentAlignment = Alignment.Center
    ) {

        // Ajusta o frame original ao tamanho do celular.
        val escala = with(densidade) {
            if (tamanhoTela == IntSize.Zero) {
                1f
            } else {
                minOf(
                    tamanhoTela.width.toDp().value / 412f,
                    tamanhoTela.height.toDp().value / 917f
                )
            }
        }

        Box(
            modifier = Modifier.size(
                width = (412f * escala).dp,
                height = (917f * escala).dp
            )
        ) {

            // Logotipo original.
            Image(
                painter = painterResource(
                    id = R.drawable.logolaranja
                ),
                contentDescription = "Logotipo GerenciaCÃO",
                modifier = Modifier
                    .offset(
                        x = (86.25f * escala).dp,
                        y = (310f * escala).dp
                    )
                    .size(
                        width = (239.5f * escala).dp,
                        height = (222.35f * escala).dp
                    ),
                contentScale = ContentScale.Fit
            )

            // Ampliação proporcional das letras.
            val tamanhoNome = 1.10f

            letras.forEachIndexed { indice, letra ->

                val posicaoX =
                    220.5f + (letra.x - 220.5f) * tamanhoNome

                val posicaoY =
                    525f + (letra.y - 537f) * tamanhoNome

                Image(
                    bitmap = carregarImagemSemMargem(
                        letra.imagem
                    ),
                    contentDescription = null,
                    modifier = Modifier
                        .offset(
                            x = (posicaoX * escala).dp,
                            y = (posicaoY * escala).dp
                        )
                        .size(
                            width = (
                                    letra.largura *
                                            tamanhoNome *
                                            escala
                                    ).dp,
                            height = (
                                    letra.altura *
                                            tamanhoNome *
                                            escala
                                    ).dp
                        )
                        .alpha(
                            if (indice < letrasVisiveis) {
                                1f
                            } else {
                                0f
                            }
                        ),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}

// Remove margens transparentes das letras.
@Composable
fun carregarImagemSemMargem(
    recurso: Int
): ImageBitmap {

    val recursos = LocalContext.current.resources

    return remember(recurso, recursos) {

        val imagem = BitmapFactory.decodeResource(
            recursos,
            recurso
        )

        val largura = imagem.width
        val altura = imagem.height

        val pixels = IntArray(largura * altura)

        imagem.getPixels(
            pixels,
            0,
            largura,
            0,
            0,
            largura,
            altura
        )

        var esquerda = largura
        var topo = altura
        var direita = -1
        var base = -1

        for (y in 0 until altura) {
            for (x in 0 until largura) {

                val pixel = pixels[y * largura + x]

                if ((pixel ushr 24) != 0) {
                    esquerda = minOf(esquerda, x)
                    topo = minOf(topo, y)
                    direita = maxOf(direita, x)
                    base = maxOf(base, y)
                }
            }
        }

        if (direita >= esquerda && base >= topo) {

            Bitmap.createBitmap(
                imagem,
                esquerda,
                topo,
                direita - esquerda + 1,
                base - topo + 1
            ).asImageBitmap()

        } else {
            imagem.asImageBitmap()
        }
    }
}

// Reúne aqui os dados da demonstração usados na abertura do aplicativo.
// Habilita os animais fictícios usados na apresentação do protótipo.
// Quando houver integração real, substitua a origem dos dados pela API.
const val MODO_DEMONSTRACAO = true

// Cria os animais com fotos locais, sem consultar banco ou rede.
// Os IDs fixos preservam os vínculos entre animal, ficha e compromissos.
fun criarAnimaisDemonstracao(contexto: Context): ArrayList<AnimalExemplo> {
    // Permite desativar a carga de exemplos sem excluir telas.
    if (!MODO_DEMONSTRACAO) return arrayListOf()

    // Monta um endereço de imagem que os carregadores atuais já conseguem abrir.
    fun fotoDrawable(nome: String): String =
        "android.resource://" + contexto.packageName + "/drawable/" + nome

    return arrayListOf(
        AnimalExemplo(
            // Identificador estável deste animal fictício.
            id = "demo-lua",
            // Nome exibido na lista e na ficha.
            nome = "Lua",
            // Idade usada na demonstração.
            idade = "2 anos",
            // Situação apresentada na etiqueta.
            situacao = "Disponível",
            // Categoria utilizada pelo filtro de espécies.
            especie = "Gatos",
            // Raça informada na ficha.
            raca = "SRD",
            // Sexo apresentado na ficha.
            sexo = "Fêmea",
            // Situação reprodutiva usada na demonstração.
            castrado = true,
            // Imagem já existente no drawable; troque iconcat pela foto desejada.
            fotoUri = fotoDrawable("gato1"),
            // Descrição fictícia exibida na ficha individual.
            sobre = "Lua é uma gatinha carinhosa, curiosa e tranquila. Gosta de companhia e de brincar.",
            // Não inventa registros clínicos para a demonstração.
            historicoMedico = "",
            // Mantém a ficha visível na lista de animais.
            arquivado = false
        ),
        AnimalExemplo(
            // Identificador estável do segundo animal fictício.
            id = "demo-bento",
            // Nome apresentado nas telas.
            nome = "Bento",
            // Idade usada no exemplo.
            idade = "5 anos",
            // Situação apresentada na etiqueta.
            situacao = "Disponível",
            // Categoria do filtro de espécies.
            especie = "Cães",
            // Raça apresentada na ficha.
            raca = "SRD",
            // Sexo apresentado na ficha.
            sexo = "Macho",
            // Situação reprodutiva do exemplo.
            castrado = true,
            // Imagem local já existente; troque icondog pela foto do Bento.
            fotoUri = fotoDrawable("dog1"),
            // Descrição ilustrativa do animal.
            sobre = "Bento é um cão companheiro e sociável. Gosta de passear e receber carinho.",
            // Mantém o histórico vazio até haver informação.
            historicoMedico = "",
            // Mantém a ficha ativa na lista.
            arquivado = false
        ),
        AnimalExemplo(
            // Preserva Mel como exemplo para o protótipo atual.
            id = "demo-mel",
            // Nome apresentado na lista.
            nome = "Mel",
            // Idade ilustrativa.
            idade = "1 ano",
            // Demonstra outra situação da ficha.
            situacao = "Visita marcada",
            // Permite filtrar por cães.
            especie = "Cães",
            // Raça utilizada no exemplo.
            raca = "SRD",
            // Sexo utilizado no exemplo.
            sexo = "Fêmea",
            // Castração não informada neste exemplo.
            castrado = null,
            // Mel permanece sem imagem até você fornecer uma foto específica.
            fotoUri = null,
            // Descrição fictícia da ficha.
            sobre = "Mel é brincalhona e gosta de companhia.",
            // Mantém o histórico sem dados fictícios de atendimento.
            historicoMedico = "",
            // Mantém a ficha visível.
            arquivado = false
        ),
        AnimalExemplo(
            // Mantém o animal utilizado no processo demonstrativo de adoção.
            id = "demo-tico",
            // Nome utilizado pelo protótipo.
            nome = "Tico",
            // Idade ilustrativa.
            idade = "3 anos",
            // Preserva a situação adotado já usada no aplicativo.
            situacao = "Adotado",
            // Categoria ilustrativa.
            especie = "Cães",
            // Raça ilustrativa.
            raca = "SRD",
            // Sexo ilustrativo.
            sexo = "Macho",
            // Castração não informada.
            castrado = null,
            // Aguarda uma foto específica para este animal.
            fotoUri = null,
            // Descrição do registro demonstrativo.
            sobre = "Tico é um animal fictício usado para demonstrar o acompanhamento da adoção.",
            // Mantém o histórico vazio.
            historicoMedico = "",
            // Ficha continua visível para demonstrar o filtro Adotado.
            arquivado = false
        )
    )
}

// Cria o perfil com uma foto inicial apenas para a demonstração.
fun criarPerfilDemonstracao(contexto: Context): DadosMeuPerfil {
    return DadosMeuPerfil(
        // Usa a imagem emy.jpeg que já existe no drawable.
        // Troque "emy" pelo nome de outra foto, sem a extensão.
        fotoUri = if (MODO_DEMONSTRACAO) {
            "android.resource://" + contexto.packageName + "/drawable/persona"
        } else {
            null
        }
    )
}

// Cadastra a vacinação fictícia usada na apresentação do protótipo.
fun adicionarCompromissoApresentacao(
    // Recebe os registros atuais para preservar os demais compromissos.
    dados: DadosRestantes,
    // Permite relacionar o compromisso à ficha e à foto da Lua.
    animais: List<AnimalExemplo>
): DadosRestantes {
    // Ativa este cadastro automático somente no modo de demonstração.
    if (!MODO_DEMONSTRACAO) return dados

    // Usa um identificador fixo para evitar compromissos duplicados.
    val idExemplo = "demo-vacinacao-lua-04122026"

    // Preserva o compromisso existente e as alterações feitas nele.
    if (dados.compromissos.any { it.id == idExemplo }) return dados

    val compromisso = CompromissoAbrigo(
        // Identifica este compromisso de demonstração.
        id = idExemplo,
        // Define o nome que aparece na agenda e no aviso da tela inicial.
        titulo = "Vacinação da Lua",
        // Aplica a categoria Cuidados e sua identificação verde.
        tipo = "Cuidados",
        // Marca o compromisso para 4 de dezembro de 2026.
        data = "04/12/2026",
        // Define o horário ilustrativo da vacinação.
        horario = "14:00",
        // Vincula a Lua cadastrada para exibir sua foto no compromisso.
        animalId = animais.firstOrNull {
            it.id == "demo-lua" || it.nome.equals("Lua", ignoreCase = true)
        }?.id,
        // Define um local ilustrativo para a demonstração.
        local = "Abrigo Esperança",
        // Identifica o registro como fictício.
        observacoes = "Vacinação fictícia para demonstração do aplicativo."
    )

    // Acrescenta o compromisso sem apagar os outros dados.
    return dados.copy(compromissos = dados.compromissos + compromisso)

}

// Acrescenta a foto fictícia do abrigo somente na demonstração.
fun adicionarFotoAbrigoDemonstracao(
    // Identifica os recursos de imagem do aplicativo.
    contexto: Context,
    // Recebe os dados atuais para preservar os cadastros.
    dados: DadosRestantes
): DadosRestantes {
    // Preserva uma foto já cadastrada e não interfere fora da demonstração.
    if (!MODO_DEMONSTRACAO || !dados.abrigo.fotoUri.isNullOrBlank()) {
        return dados
    }

    return dados.copy(
        // Mantém as informações existentes do abrigo.
        abrigo = dados.abrigo.copy(
            // Usa a imagem fictícia salva no drawable.
            fotoUri = "android.resource://" +
                    contexto.packageName +
                    "/" + R.drawable.abrigopersona
        )
    )
}
