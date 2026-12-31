# Retro64 Studio • 3.0.410 • preparação para o Google Play

Rascunho técnico para a Fitowaylabs. A v410 é uma revisão de teste. A consulta à [Play Console](https://play.google.com/console/u/0/developers/7420494047315027393/app/4973193724004973008/app-content) mostrou Alpha 407, público a partir de 13 anos, classificação brasileira de 14 anos, uma avaliação IARC incompleta e declarações vigentes sem anúncios, coleta ou compartilhamento. Não houve envio desta revisão. A autorização local de um adulto não muda a classificação indicativa.

## Permissões e finalidade

Conferir o manifesto final de cada AAB, inclusive permissões inseridas por dependências. A permissão indica capacidade de acesso. Para Segurança dos dados, verificar separadamente o que sai do aparelho, inclusive por SDKs.

| Permissão ou acesso | Uso e dados envolvidos | Destino previsto |
|---|---|---|
| BLUETOOTH_CONNECT e BLUETOOTH legado | Controles pareados, identificação do acessório e comandos | Local, durante o uso do controle |
| INTERNET e ACCESS_NETWORK_STATE | Conectividade e consulta de faixa pelo Play. Na variante monetizada também consentimento, publicidade e compras | Serviços Google. Links externos abrem o navegador e o destino recebe a conexão |
| RECORD_AUDIO | Áudio interno do próprio app na captura iniciada pelo jogador | Arquivo local, sem gravação de microfone nesse fluxo |
| FOREGROUND_SERVICE e FOREGROUND_SERVICE_MEDIA_PROJECTION | Manter a captura escolhida pelo usuário após autorização do sistema. Pode incluir conteúdo visível na tela | Gravação local até o usuário excluir. Compartilhar requer ação separada |
| FOREGROUND_SERVICE_DATA_SYNC | Busca, importação, cópia, manutenção e exportação de arquivos e texturas | Armazenamento escolhido pelo usuário e cache local |
| POST_NOTIFICATIONS | Avisos de operação, andamento e controles de serviço | Android local |
| VIBRATE | Retorno tátil do controle | Local |
| READ_EXTERNAL_STORAGE e WRITE_EXTERNAL_STORAGE até API 29 | Compatibilidade de leitura e escrita de arquivos no Android antigo | Local |
| Seletor de fotos e seletor de documentos | Imagem escolhida para capa ou banner, pasta de jogos e mídia selecionada | Cópia local da arte ou URI autorizada. Sem pedir acesso geral à galeria |
| RECEIVE_BOOT_COMPLETED e READ_EPG_DATA / WRITE_EPG_DATA do provedor de TV | Atualizar a biblioteca na tela do Android TV | Provedor de TV do dispositivo, revisar visibilidade dos títulos em aparelhos compartilhados |
| BILLING na variante monetizada | Consultar catálogo, estado da compra, recibo e restauração da licença | Google Play e validação de direito. Não solicitar cartão diretamente |

As variantes Play removem acesso total ao armazenamento, serviço de dispositivo conectado, estado Wi-Fi e multicast do modo de rede legado. Conferir AD_ID e permissões de AdServices no manifesto mesclado. A variante fechada exclui Billing, AdMob e Analytics. O nome interno closedOffline ainda permite a consulta ao Google Play.

## Fluxos para revisar antes de publicar

- Faixa declarada, autorização e preferências ficam no dispositivo. Até 10 anos ou sem declaração, bloquear a abertura de jogos até confirmação do responsável com a credencial do aparelho. A credencial é tratada pelo Android. Quem conhece o desbloqueio pode confirmar. A autodeclaração pode estar incorreta. Não há verificação de parentesco, idade civil nem login Play Games.
- Play Age Signals 0.0.6 consulta o limite inferior quando compartilhado e retém indicadores de proteção. A ausência de sinal adulto bloqueia compras e publicidade na edição Play. A resposta indisponível não comprova idade. Nunca usar o sinal para segmentação. Avaliar as regras de Famílias antes de incluir crianças no público.
- Perguntas da ajuda são classificadas em memória. A resolução automática depende do perfil compatível e usa sinais locais de desempenho. Nenhum modelo remoto recebe perguntas ou ROMs.
- Na edição monetizada, verificar IP e localização aproximada, identificadores, interações e diagnósticos do Google Mobile Ads, consentimento UMP e histórico de compras do Billing. Auditar finalidades, obrigatoriedade, compartilhamento, retenção, exclusão e criptografia por SDK. Atualizar política, anúncios e Segurança dos dados antes de distribuir. Conferir também promoções próprias como Spotify.
- Premium previsto como compra única de R$ 5,00. Confirmar o preço exibido pela loja, produto, chave, compra pendente, restauração, revogação, reembolso e bloqueio de publicidade com conta de licença. A prévia de QA usa IDs de teste. Não habilitar cobrança por uma resposta simulada.
- Revisar o IARC, o público real e os vídeos de justificativa dos dois serviços em primeiro plano já declarados. Validar o pacote assinado, integridade, dispositivo e elegibilidade dos testadores antes de solicitar produção.

## Verificação reproduzível

Executar `bash ops/tests/studio410.sh` e conferir as duas compilações Java em `.github/workflows/studio410.yml`. Esses testes não executam o núcleo no celular.

1. Instalar em aparelho pequeno e em tela com recorte, girar, aumentar a fonte, alternar temas e abrir o teclado. Conferir barras, carrossel, coleção vazia, rolagem e área de toque.
2. Verificar tutorial, recusa, cancelamento de credencial, falta de bloqueio seguro, reinício e revogação. Testar abertura externa durante consulta de idade e comprovar ausência de publicidade infantil.
3. Importar jogo autorizado, trocar capa, cancelar seleção, reabrir e alternar perfil manual e automático. Conferir o perfil aplicado após reiniciar a partida.
4. Gravar, interromper, abrir no Studio e revogar acesso à mídia. Testar retorno à biblioteca sem anúncio durante o jogo ou a captura. Conferir o destino da promoção antes da ativação.
5. Registrar tráfego real de cada variante, inclusive antes do consentimento e após recusa. Não copiar respostas de Segurança dos dados entre variantes sem conferência.

[Segurança dos dados](https://support.google.com/googleplay/android-developer/answer/10787469?hl=pt-BR) · [Famílias](https://support.google.com/googleplay/android-developer/answer/9893335?hl=pt-BR) · [Divulgação do SDK de anúncios](https://developers.google.com/admob/android/privacy/play-data-disclosure)
