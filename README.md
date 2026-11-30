# GerenciaCão

O **GerenciaCão** é um aplicativo Android para equipes de abrigos de animais. Ele reúne fichas dos bichinhos, compromissos e movimentações financeiras em um só lugar, além de ajudar a preparar artes de divulgação para adoção.

## Telas do aplicativo

| Login | Tela inicial |
| :---: | :---: |
| <img src="appscreens/mainscreen.png" alt="Tela de login com os botões Entrar e Demonstração" width="260"> | <img src="appscreens/loginscreen.png" alt="Tela inicial com ações rápidas, agenda e nível de ocupação do abrigo" width="260"> |

A barra inferior dá acesso a **Início**, **Loja**, **Animais**, **Finanças** e **Agenda**.

<img src="appscreens/navbar.png" alt="Barra de navegação do GerenciaCão com cinco abas" width="480">

## Funcionalidades

- **Início** — ações rápidas, resumo da agenda e nível de ocupação do abrigo.
- **Animais** — cadastro e edição de fichas com foto, dados do bichinho e status de disponibilidade, além de arquivamento e restauração.
- **Finanças** — registro de doações e despesas, resumo mensal e histórico de movimentações.
- **Agenda** — calendário de visitas, cuidados e serviços, com detalhes de cada compromisso.
- **Loja e parcerias** — catálogo de produtos por categoria, além de vitrines de banho e tosa e clínicas veterinárias.
- **Divulgação** — criação de artes a partir da foto e dos dados de um bichinho cadastrado, com opções de modelo, edição de texto e ajuste de enquadramento.

## Como executar

1. Clone este repositório e abra no Android Studio a pasta que contém o `settings.gradle.kts`.
2. Configure o **JDK 17** para o Gradle e instale o **Android SDK 36**. Veja o [guia de configuração do projeto](COMO-ABRIR-NO-CURSO.md) para mais detalhes.
3. Sincronize o Gradle, selecione a configuração **app** e clique em **Run** com um emulador ou celular Android conectado.
4. Na tela de login, toque em **Demonstração** para explorar o aplicativo com dados de exemplo.

## Tecnologias

Kotlin, Jetpack Compose, Material 3 e Gradle. O aplicativo requer **Android 7.0 (API 24)** ou superior.
