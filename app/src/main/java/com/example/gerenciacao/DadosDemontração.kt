package com.example.gerenciacao

// Reúne os dados que os cartões e os detalhes usam na demonstração.
internal data class ServicoDemonstracaoLoja(
    val id: String,
    val nome: String,
    val titulo: String,
    val endereco: String,
    val foto: Int
)

internal val ServicosDemonstracaoLoja = listOf(
    ServicoDemonstracaoLoja(
        "vitrine-demo-banho",
        "Canto das Patas",
        "Banho e tosa",
        "Rua das Amoreiras, 42 · Vila Esperança",
        R.drawable.banhoetosa
    ),
    ServicoDemonstracaoLoja(
        "vitrine-demo-spa",
        "Banho de Nuvem",
        "Banho e tosa",
        "Rua dos Ipês, 85 · Jardim Aurora",
        R.drawable.banhoetosa1
    ),
    ServicoDemonstracaoLoja(
        "vitrine-demo-clinica-esperanca",
        "Clínica Vila Esperança",
        "Consulta veterinária",
        "Rua das Acácias, 112 · Vila Esperança",
        R.drawable.clinicaveterinaria
    ),
    ServicoDemonstracaoLoja(
        "vitrine-demo-clinica-aurora",
        "Clínica Aurora Animal",
        "Consulta veterinária",
        "Avenida das Mangueiras, 230 · Jardim Aurora",
        R.drawable.veterinario
    )
).associateBy { it.id }

// Inclui os estabelecimentos no mesmo catálogo que abre os detalhes da Loja.
internal val OfertasServicosDemonstracaoLoja = ServicosDemonstracaoLoja.values.map { servico ->
    OfertaAbrigo(
        id = servico.id,
        titulo = servico.titulo,
        categoria = "Serviços",
        parceiro = servico.nome,
        descricao = "Estabelecimento fictício para demonstração.",
        tipo = "Serviço"
    )
}

// Identifica os cadastros antigos de demonstração que ainda podem estar salvos.
internal fun OfertaAbrigo.ehServicoDemonstrativoAntigo(): Boolean =
    tipo == "Serviço" && link.isBlank() && imagemUri.isNullOrBlank() && (
            (titulo == "Banho e tosa" && parceiro == "Atendimento local" &&
                    descricao == "Consulte a disponibilidade e as condições do serviço.") ||
                    (titulo == "Consulta veterinária" && parceiro == "Clínica parceira" &&
                            descricao == "Consulte a região atendida e as condições do serviço.")
            )
