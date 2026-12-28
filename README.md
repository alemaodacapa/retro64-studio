<p align="center"><img src="https://raw.githubusercontent.com/alemaodacapa/retro64-studio/main/assets/logo.svg" width="120" alt="Retro64 Studio"></p>
<h1 align="center">🎮 Retro64 Studio</h1>
<p align="center"><strong>Emulador Nintendo 64 para Android • HubPlayer</strong><br>Reviva os clássicos. Personalize sua experiência. Explore novas possibilidades.</p>
<p align="center">
<img src="https://img.shields.io/badge/Android-Preview-3DDC84?logo=android&logoColor=white" alt="Android">
<img src="https://img.shields.io/badge/ARM64-v8a-blue" alt="ARM64">
<img src="https://img.shields.io/badge/JDK-21-orange" alt="Java">
<img src="https://img.shields.io/badge/Core-Mupen64Plus-purple" alt="Core">
<img src="https://img.shields.io/badge/Versão-1.6%20Preview-orange" alt="Versão">
<img src="https://img.shields.io/badge/Licença-base%20GPL-blue" alt="GPL">
</p>
<p align="center"><a href="https://github.com/alemaodacapa/retro64-studio/releases">Versões</a> • <a href="https://github.com/alemaodacapa/retro64-studio/actions">Compilação</a> • <a href="https://github.com/alemaodacapa/retro64-studio/issues">Suporte</a> • <a href="https://hubplayer.com.br">HubPlayer</a></p>

<p align="center"><a href="https://github.com/alemaodacapa/retro64-studio/actions/workflows/retro64-hardening-checks.yml?query=branch%3Ahubplayer-edition+is%3Asuccess"><img src="https://img.shields.io/badge/BAIXAR%20APP-%C3%9Altimo%20APK%20ARM64-2EA44F?style=for-the-badge&logo=android&logoColor=white" alt="Baixar último APK ARM64"></a></p>
<p align="center"><sub>Versão de homologação • Abra a execução bem-sucedida mais recente e baixe o APK em Artifacts (login GitHub necessário). Se não houver execução bem-sucedida, o novo APK ainda não está disponível.</sub></p>

---

<h3 align="center">Versão 1.6 Preview • HubPlayer Edition</h3>

## 🎮 Sobre o projeto

Retro64 Studio é um emulador Android independente baseado no Mupen64Plus-AE, com interface personalizada, biblioteca de jogos, ferramentas multimídia e otimização adaptativa. Não é afiliado à Nintendo e não inclui ROMs comerciais.

## 📦 Estado da publicação

A edição HubPlayer está em homologação na branch `hubplayer-edition`. A versão legada permanece preservada. O novo APK de teste utiliza assinatura de depuração; a publicação comercial depende de validação em aparelhos físicos e assinatura definitiva.

| Versão | Compilação | Download |
| --- | --- | --- |
| HubPlayer ARM64 Preview | [![Build](https://github.com/alemaodacapa/retro64-studio/actions/workflows/retro64-hardening-checks.yml/badge.svg?branch=hubplayer-edition)](https://github.com/alemaodacapa/retro64-studio/actions/workflows/retro64-hardening-checks.yml?query=branch%3Ahubplayer-edition) | [![APK](https://img.shields.io/badge/APK-Artefatos-blue)](https://github.com/alemaodacapa/retro64-studio/actions/workflows/retro64-hardening-checks.yml?query=branch%3Ahubplayer-edition) |

## 📆 Funcionalidades

Recursos implementados no código candidato, sujeitos a homologação:

- [x] Importação de ROMs locais e biblioteca de jogos.
- [x] Galeria com carrossel, capas e banners personalizados.
- [x] Tema claro e escuro persistente.
- [x] Controles virtuais ajustáveis e suporte a controles físicos.
- [x] Checkpoints automáticos com verificação SHA-256.
- [x] Controle remoto Bluetooth e netplay Wi-Fi experimental.
- [x] Otimização gráfica adaptativa com proteção térmica.
- [x] Mini Studio: playlists, recorte MP4, extração e recorte WAV, edição de imagens.
- [x] Captura adaptável de tela e áudio interno.
- [x] Integração Premium e checkout Mercado Pago via HubPlayer.
- [x] Ferramentas privadas de backup SQLite, staging e rollback.
- [ ] Homologação completa em aparelhos físicos.
- [ ] Migração de saves e recuperação de licenças entre edições.
- [ ] Assinatura definitiva e publicação comercial.

## 🎛️ Perfis gráficos

| Perfil | Resolução-alvo de referência |
| --- | --- |
| Leve | 320×240 |
| Equilibrado | 640×480 |
| Alta | 960×720 |
| Máxima | 1440×1080 |

Referências do guia original, não garantia de presets atuais. O ajuste adaptativo considera FPS, hardware e temperatura; desempenho depende do jogo e aparelho.

## 📱 Instalação

Baixe os artefatos de uma execução bem-sucedida em [GitHub Actions](https://github.com/alemaodacapa/retro64-studio/actions/workflows/retro64-hardening-checks.yml?query=branch%3Ahubplayer-edition). Confira assinatura e SHA-256. Mantenha o Play Protect ativo e utilize somente ROMs autorizadas.

| Edição | Identificador Android |
| --- | --- |
| HubPlayer | `br.com.hubplayer.retro64studio` |
| Preview CI | `br.com.hubplayer.retro64studio.hardeningpreview` |
| Legada | `br.com.fitowaylabs.retro64studio` |

As edições são independentes. Não desinstale a antiga antes de verificar a recuperação de saves e licenças.

## 🖥️ Compilação

Base: [Mupen64Plus-AE](https://github.com/mupen64plus-ae/mupen64plus-ae).

Ambiente CI: JDK 21, SDK 36, Build Tools 36.0.0, NDK 30.0.16248370 e CMake 3.22.1.

```bash
git clone --recurse-submodules -b hubplayer-edition https://github.com/alemaodacapa/retro64-studio.git
cd retro64-studio
./gradlew :app:assembleDebug -Pretro64PreviewSuffix=.hardeningpreview -Pretro64PremiumHost=hubplayer.com.br
```

O workflow ARM64 verifica assinatura de teste, alinhamento, ABI, identificador e SHA-256. Não equivale a uma release de produção.

## 📂 Estrutura do projeto

```text
retro64-studio/
├── app/
├── build_common/
├── docs/
├── ops/
├── server/premium/
├── .github/workflows/
└── README.md
```

## 📚 Documentação

- [Roadmap e testes](docs/RETRO64-ROADMAP.md)
- [Migração HubPlayer](docs/HUBPLAYER-MIGRATION.md)
- [Sistema Premium](docs/RETRO64-PREMIUM.md)
- [Interface](docs/RETRO64-UI.md)

## 🔐 Privacidade e segurança

A captura depende das permissões oficiais do Android. Bluetooth é destinado à conexão local. O checkout usa Mercado Pago; dados de cartão não passam pelo emulador. Publicidade comercial permanece desativada na revisão candidata. Não publique credenciais, chaves, ROMs ou dados pessoais.

## ⚖️ Licenças

O projeto-base Mupen64Plus-AE utiliza GPL. As licenças dos componentes e o código-fonte correspondente devem acompanhar a distribuição conforme suas respectivas condições. A documentação não substitui os avisos de licença originais.

## 🤝 Contribuições

Reporte erros em [Issues](https://github.com/alemaodacapa/retro64-studio/issues), informando aparelho, Android, plugin gráfico e passos para reproduzir. Não anexe ROMs comerciais.

## 👨‍💻 Desenvolvedor

**HubPlayer — Alemaodacapa**

[![GitHub](https://img.shields.io/badge/GitHub-alemaodacapa-181717?logo=github)](https://github.com/alemaodacapa)
[![Website](https://img.shields.io/badge/Website-HubPlayer-2563EB)](https://hubplayer.com.br)

---

<p align="center">Desenvolvido por <a href="https://hubplayer.com.br">HubPlayer</a> • Brasil 🇧🇷</p>
<p align="center">Retro64 Studio — Reviva os clássicos.</p>
