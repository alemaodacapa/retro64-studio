<p align="center"><img src="assets/logo.svg" width="120" alt="Retro64 Studio"></p>
<h1 align="center">🎮 Retro64 Studio</h1>
<p align="center"><strong>Emulador Nintendo 64 para Android • Fitowaylabs</strong><br>Reviva os clássicos. Personalize sua experiência. Explore novas possibilidades.</p>
<p align="center">
<img src="https://img.shields.io/badge/Android-9%2B-3DDC84?logo=android&logoColor=white" alt="Android">
<img src="https://img.shields.io/badge/ARM64-v8a-blue" alt="ARM64">
<img src="https://img.shields.io/badge/JDK-21-orange" alt="Java">
<img src="https://img.shields.io/badge/Core-Mupen64Plus-purple" alt="Core">
<img src="https://img.shields.io/badge/Versão-1.4%20Beta-orange" alt="Versão">
<img src="https://img.shields.io/badge/Licença-base%20GPL-blue" alt="GPL">
</p>
<p align="center"><a href="https://github.com/alemaodacapa/retro64-studio/releases">Versões</a> • <a href="https://github.com/alemaodacapa/retro64-studio/actions">Compilação</a> • <a href="https://github.com/alemaodacapa/retro64-studio/issues">Suporte</a> • <a href="https://fitowaylabs.com.br">Fitowaylabs</a></p>

---

<h3 align="center">Versão 1.4 Beta • Recuperação do código-fonte</h3>

## 🎮 Sobre o projeto

Retro64 Studio é um aplicativo Android independente baseado no Mupen64Plus-AE, com interface personalizada, biblioteca de jogos e perfis de desempenho. Não é afiliado à Nintendo. Não inclui ROMs comerciais.

## 📦 Estado da publicação

Este repositório começa pela documentação. O APK 1.4 Beta existe, mas o código-fonte personalizado completo ainda precisa ser recuperado. Nenhum APK, AAB ou build automatizado foi publicado aqui até esta etapa. A distribuição deverá preservar as licenças e disponibilizar o código-fonte correspondente conforme a GPL.

## 📆 Funcionalidades

Recursos documentados no guia original, sujeitos a validação na versão 1.4:
- [x] Importação de ROMs locais Z64, N64, V64 e ZIP compatível.
- [x] Biblioteca de jogos com capas e pesquisa.
- [x] Perfis gráficos para diferentes capacidades de hardware.
- [x] Controles virtuais e suporte a controles físicos.
- [x] Save states e acessórios virtuais compatíveis.
- [x] Multiplayer local por Bluetooth (experimental).
- [x] Captura de vídeo e áudio interno mediante autorização.
- [x] Player de mídia e recorte de MP4.
- [ ] Recuperação integral do código-fonte 1.4.
- [ ] Compilação reproduzível no GitHub Actions.
- [ ] Diagnóstico de travamentos e perfil Remastered 1.5.
- [ ] Validação completa em aparelhos físicos.

## 🎛️ Perfis gráficos

| Perfil | Resolução-alvo |
| --- | --- |
| Leve | 320×240 |
| Equilibrado | 640×480 |
| Alta | 960×720 |
| Máxima | 1440×1080 |

Resoluções documentadas no guia original; desempenho depende do jogo, GPU e temperatura. Não representam aumento automático dos detalhes dos modelos originais.

## 📱 Instalação

Quando uma versão estiver disponível em [Releases](https://github.com/alemaodacapa/retro64-studio/releases), baixe o APK ARM64 correspondente, confira sua assinatura e instale pela origem autorizada. Mantenha o Play Protect ativo. Importe apenas ROMs que tenha autorização para utilizar. Faça backup dos saves antes de reinstalar. AAB não é diretamente instalável.

## 🖥️ Compilação

Base documentada: [Mupen64Plus-AE](https://github.com/mupen64plus-ae/mupen64plus-ae), revisão `297a984e3848570c2d407a006cbdb29bac6fbec4`.

Ambiente registrado: JDK 21, SDK Platform 37, Build Tools 36.0.0, NDK 30.0.16248370, CMake 3.22.1 e Gradle Wrapper 9.9.4. A disponibilidade e compatibilidade dessas versões devem ser verificadas na recuperação.

Após restaurar o projeto completo, o comando documentado é:

```bash
./gradlew :app:assembleRelease
```

O comando ainda não pode ser executado neste repositório inicial. Não há workflow de build validado.

## 📂 Estrutura inicial

```text
retro64-studio/
├── assets/logo.svg
├── .gitignore
└── README.md
```

## 🔐 Privacidade e segurança

A captura depende das autorizações oficiais do Android. O guia original descreve captura de áudio interno sem selecionar o microfone. Bluetooth é destinado ao multiplayer local. A implementação e as permissões da versão recuperada deverão ser auditadas antes da distribuição. Não publique chaves de assinatura, credenciais, ROMs comerciais ou dados pessoais.

## ⚖️ Licenças

O projeto-base Mupen64Plus-AE utiliza GPL. As licenças dos componentes e o código-fonte correspondente devem acompanhar a distribuição conforme suas respectivas condições. A documentação não substitui os avisos de licença originais.

## 🤝 Contribuições

Reporte erros em [Issues](https://github.com/alemaodacapa/retro64-studio/issues), informando aparelho, Android, plugin gráfico e passos para reproduzir. Não anexe ROMs comerciais.

## 👨‍💻 Desenvolvedor

**Fitowaylabs — Alemaodacapa**

[![GitHub](https://img.shields.io/badge/GitHub-alemaodacapa-181717?logo=github)](https://github.com/alemaodacapa)
[![Website](https://img.shields.io/badge/Website-Fitowaylabs-2563EB)](https://fitowaylabs.com.br)

---

<p align="center">Desenvolvido por <a href="https://fitowaylabs.com.br">Fitowaylabs</a> • Brasil 🇧🇷</p>
<p align="center">Retro64 Studio — Reviva os clássicos.</p>
