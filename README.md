<p align="center"><img src="assets/logo.svg" width="120" alt="Retro64 Studio"></p>
<h1 align="center">🎮 Retro64 Studio</h1>
<p align="center"><strong>Emulador Nintendo 64 para Android • Fitowaylabs / HubPlayer</strong><br>Reviva os clássicos. Personalize sua experiência. Explore novas possibilidades.</p>
<p align="center">
<img src="https://img.shields.io/badge/Android-9%2B-3DDC84?logo=android&logoColor=white" alt="Android 9+">
<img src="https://img.shields.io/badge/QA-3.0.411-orange" alt="Version 411 QA">
<img src="https://img.shields.io/badge/Core-Mupen64Plus-purple" alt="Mupen64Plus">
<img src="https://img.shields.io/badge/Play%20Store-em%20testes-blue" alt="Em testes">
</p>
<p align="center"><a href="https://hubplayer.com.br">HubPlayer</a> • <a href="https://github.com/alemaodacapa/retro64-studio/actions">Compilações</a> • <a href="https://github.com/alemaodacapa/retro64-studio/issues">Reportar problema</a> • <a href="https://github.com/alemaodacapa/retro64-studio/releases">Releases</a></p>

---

## Sobre o projeto

Retro64 Studio é um emulador Android independente baseado no Mupen64Plus-AE, com biblioteca personalizável, controles virtuais e ferramentas multimídia. Não é afiliado à Nintendo, não inclui ROMs comerciais e não fornece licenças para jogos de terceiros. Utilize apenas arquivos que você tenha autorização para usar.

## Estado atual (2 de janeiro de 2027)

O desenvolvimento evoluiu além da antiga versão 1.4 Beta. A branch `main` preserva o histórico inicial; o código mais recente de homologação está em branches específicas. **A versão QA mais recente identificada no código é 3.0.411 (Studio QA), versionCode 411.** Isso não significa que o app esteja publicado em produção.

| Canal / versão | Código e estado |
| --- | --- |
| 407 — candidato fechado offline | [Branch de homologação](https://github.com/alemaodacapa/retro64-studio/tree/play-closed-checkpoint-v407-20261230); sem publicidade comercial nem cobrança. |
| 410 — interface e anúncios de demonstração | [Branch QA](https://github.com/alemaodacapa/retro64-studio/tree/qa-studio410-testads-aab-20261231); anúncios de teste, não monetização real. |
| 411 — Studio QA | [Código candidato](https://github.com/alemaodacapa/retro64-studio/tree/qa-v411-play-demo-arm64-20270101); candidato de teste interno, não lançamento definitivo. |
| Produção | Pendente de homologação e dos requisitos do Google Play. |

A validação automatizada da versão 407 incluiu importação de homebrew, captura MP4/AAC, checkpoints, rotação e exportação SAF em Android virtual. Os testes virtuais da revisão 411 incluíram gameplay e captura de áudio/vídeo. O desempenho, a compatibilidade de cada ROM e a monetização real exigem verificação específica. Os jogos homebrew avançados do HubPlayer são projetos independentes e ainda passam por homologação.

## Funcionalidades em desenvolvimento e homologação

- Biblioteca de ROMs locais, carrossel e capas personalizadas.
- Tema claro/escuro, interface adaptativa, perfis de desempenho e controles ajustáveis.
- Checkpoints e saves locais; integrações e multiplayer dependem de compatibilidade.
- Captura de gameplay e áudio interno com autorização do Android; Mini Studio para mídia.
- Consentimento de publicidade e separação entre modos de teste e produção.
- Premium sem anúncios planejado com compra única. Anúncios e pagamentos de produção exigem aprovação e validação de ponta a ponta.
- Acesso à comunidade e suporte conforme a edição instalada.

## Requisitos e instalação

O [código 411](https://github.com/alemaodacapa/retro64-studio/blob/qa-v411-play-demo-arm64-20270101/build_common/version_common.gradle) define Android 9 (API 28) como mínimo, compile/target SDK 36 e NDK 30.0.16248370. Consulte a ABI do artefato que vai instalar; o candidato QA ARM64 não é um APK universal.

| Edição | Identificador Android |
| --- | --- |
| Oficial HubPlayer / Play | `br.com.hubplayer.retro64studio` |
| Preview de desenvolvimento | O sufixo varia por branch e configuração, por exemplo `.classicpreview`. |
| Legada | `br.com.fitowaylabs.retro64studio` |

Instale exclusivamente APK de origem autorizada e confira SHA-256/assinatura. Um AAB é um pacote de publicação, não um instalador direto. Não desinstale a edição antiga antes de verificar saves e direitos adquiridos. Mantenha o Play Protect ativo.

## Desenvolvimento

A base do projeto é [Mupen64Plus-AE](https://github.com/mupen64plus-ae/mupen64plus-ae). Para inspecionar a revisão 411:

```bash
git clone --recurse-submodules -b qa-v411-play-demo-arm64-20270101 https://github.com/alemaodacapa/retro64-studio.git
cd retro64-studio
./gradlew tasks
```

Use os workflows e as opções da branch escolhida; os parâmetros de distribuição Play, anúncios de teste, modo offline e assinatura não são intercambiáveis. Um build de QA não equivale a lançamento assinado. Consulte também [GitHub Actions](https://github.com/alemaodacapa/retro64-studio/actions) para artefatos e resultados disponíveis. Não inclua segredos de assinatura ou credenciais no repositório.

A estrutura da branch candidata inclui `app/`, `build_common/`, `docs/`, componentes nativos e `.github/workflows/`. A branch main continua como índice histórico enquanto os candidatos são homologados.

## Privacidade, segurança e licenças

- A gravação usa as autorizações do sistema; o áudio interno não deve ser confundido com gravação pelo microfone.
- O conteúdo dos jogos importados é independente da classificação indicativa do emulador.
- A publicidade depende da configuração de distribuição e do consentimento aplicável.
- A versão da Play Store deve respeitar as políticas de pagamentos e distribuição do Google Play; não trate uma integração de testes como cobrança real.
- O projeto-base Mupen64Plus-AE usa GPL. Preserve os avisos, licenças e código-fonte correspondente de todos os componentes distribuídos.
- Nunca anexe ROMs comerciais, credenciais, dados pessoais ou chaves privadas a issues e logs públicos.

## Contribuições e teste

Em [Issues](https://github.com/alemaodacapa/retro64-studio/issues), informe versão/build, aparelho, versão Android, perfil gráfico, passos de reprodução e, se possível, log sem dados pessoais. Prefira homebrew autorizado para reproduzir bugs.

**Fitowaylabs / HubPlayer — Alemaodacapa** · [Site oficial](https://hubplayer.com.br) · [Fitowaylabs](https://fitowaylabs.com.br)

<p align="center">Retro64 Studio — Reviva os clássicos.</p>
