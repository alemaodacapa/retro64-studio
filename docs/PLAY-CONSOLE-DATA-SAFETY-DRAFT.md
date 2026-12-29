# Retro64 Studio — preparação da ficha e declarações Google Play

**Rascunho interno (28/12/2026).** Não é uma declaração já submetida, não é aconselhamento jurídico e não autoriza publicação. Revalidar o manifesto mesclado, o AAB de release e os fluxos reais antes de preencher o Console. Referência do código Android: `play-release-preflight` @ `4d8c3d05cdd1a964570a0e566165aaa72f2d8792`; atualização opcional de Analytics em `firebase-analytics-consent` @ `cf3bdb074b6de7ed33f3a546888edfd5de3d4bdd`, validada em 29/12/2026. A variante QA tem pacote separado e não deve ser enviada como app final.

## Dados da ficha que podemos preparar antes de criar o app

| Campo | Proposta para revisão |
|---|---|
| Nome | Retro64 Studio |
| ID Android | `br.com.hubplayer.retro64studio` |
| Tipo | Aplicativo (emulador e biblioteca de jogos; não é um jogo incluído) |
| Preço | Gratuito com opção de compra única Premium sem anúncios |
| Produto Play Billing | `retro64_premium_lifetime` (não consumível); preço/regiões a definir no Console |
| Idioma inicial | Português (Brasil) |
| Site do desenvolvedor | https://hubplayer.com.br (verificar acesso e contatos públicos) |
| Anúncios | Sim, na distribuição que inclui anúncios reais; mesmo havendo Premium |
| Política de privacidade | URL pública HTTPS, específica para o app, sem login; validar conteúdo e URL exatos antes de enviar |
| Conteúdo | ROMs adicionadas localmente pelo usuário, não anunciar acesso a cópias não autorizadas nem incluir jogos comerciais no instalador |
| Marca | Design original, sem alegar vínculo, endosso ou produto oficial da Nintendo |

Descrição curta proposta (80 caracteres no máximo): **Emule seus jogos compatíveis, organize sua biblioteca e grave clipes.**

Descrição de apoio (validar recursos no AAB final): Retro64 Studio organiza arquivos de jogos compatíveis fornecidos pelo próprio usuário, oferece perfis de desempenho, controles personalizáveis e salvamento local. A versão gratuita pode exibir anúncios na biblioteca; Premium remove anúncios mediante compra única pelo Google Play. Recursos de gravação utilizam autorização do Android e salvam os arquivos no dispositivo. O app não acompanha ROMs. A disponibilidade e o desempenho dependem do aparelho e da compatibilidade.

## Segurança dos dados: inventário preliminar

Não marcar “não coleta dados”. Não usar o comportamento do QA sem anúncios reais como único fundamento para declarar o AAB comercial.

| Fluxo observado / SDK | Evidência | Candidato à declaração | Ação obrigatória antes do envio |
|---|---|---|---|
| Google Mobile Ads e UMP | `app/build.gradle`, `GalleryActivity.java`, `NativeAdCard.java` | Localização aproximada (IP), interações, diagnóstico, identificadores de dispositivo/conta; finalidade anúncios, análise e prevenção de fraude; coleta/compartilhamento conforme SDK e configurações | Validar a versão exata do SDK e suas práticas, configurações de consentimento, opt-out, retenção e tratamento de publicidade sem personalização. |
| Google Play Billing | `app/src/play/.../PlayPremium.java`, produto não consumível | Histórico/estado da compra e token de compra: avaliar tratamento e finalidade de funcionalidade/prevenção de fraude; SDK/Google conforme definições do formulário | Compra de teste, prêmio/restauração e cancelamento/reembolso, verificar se o token sai do dispositivo em algum fluxo ativo. O servidor de verificação PHP isolado ainda não está implantado. |
| Licença legada HubPlayer | `PremiumClient.java`: status HTTPS com código privado de recuperação previamente salvo; checkout e e-mail exclusivos da distribuição direta | Se o AAB final mantiver consulta da licença legada, avaliar identificador e estado da compra, com finalidade de restauração/verificação | Verificar a versão Play de ponta a ponta, sem rota de pagamento externo; auditar logs e retenção no servidor. Não registrar código privado em diagnóstico. |
| ROMs, saves, imagens e áudio de mídia escolhidos pelo usuário | SAF e arquivos locais; sobreposição Play remove MANAGE_EXTERNAL_STORAGE | Não declarar coleta apenas por processamento estritamente local. Se houver upload, armazenamento remoto, pesquisa de capas por identificadores, rede ou coleta de hashes, avaliar cada fluxo separadamente | Confirmar ausência de envio de ROM/saves, analisar seleção de arquivos, capas e RetroAchievements (recurso herdado). |
| Gravação de clipes/áudio | `GameCaptureService.java`, `AudioCaptureService.java`: MediaProjection + AudioPlaybackCapture restrito ao UID; grava em MediaStore | Vídeo/áudio ficam localmente conforme o código observado; verificar compartilhamento iniciado pelo usuário e quaisquer rotas de envio. Não afirmar que o app não solicita RECORD_AUDIO | Teste em aparelho Android, incluindo cancelamento da autorização, parada e revogação; confirmar que não usa microfone nem câmera e não grava outros apps indevidamente. |
| Multijogador/controlador, metadados e serviços de rede | `NetplayService`, componentes herdados do emulador, `BLUETOOTH_CONNECT`, Wi-Fi/internet, dependências de rede | Avaliar tráfego peer-to-peer, endereços de rede, credenciais/identificadores, telemetria e endpoints externos | Verificar se o recurso atual segue a preferência por Bluetooth; se houver Wi-Fi/internet, desabilitar ou declarar conforme comportamento e aprovação. |
| Firebase Analytics (opcional) | `firebase-analytics-consent` @ `cf3bdb074b6de7ed33f3a546888edfd5de3d4bdd`: build ARM64 sem assinatura validado com configuração oficial do cliente em 29/12; SDK Analytics apenas no release configurado; QA permanece sem SDK | Após consentimento, avaliar eventos automáticos e propriedades do app/dispositivo (interações, diagnóstico/eventos do SDK, identificadores de instalação, localização aproximada ou compras automáticas se coletadas); finalidade análise. Sem identificador publicitário, consentimento de anúncios, eventos personalizados ou envio de ROMs pelo código Analytics; coleta opcional, desligada por padrão. | Revisar SDK e dependências transitivas, comportamento real antes/depois de consentimento/revogação, dados automáticos e retenção/exclusão, política pública e declaração exata de coleta/compartilhamento. Não houve eventos reais nem instalação dessa build; Crashlytics não foi integrado. |

Confirmar no AAB final as dependências transitivas, permissões mescladas e tráfego real. Não inferir criptografia de todos os fluxos só porque o SDK de anúncios e a API HubPlayer usam HTTPS; testar todos os endpoints. Definir com o responsável a política de retenção, solicitação de exclusão, suporte e tratamento de dados. Caso exista conta criada pelo app, avaliar também requisitos de exclusão de conta. A política precisa refletir a versão distribuída, não apenas o QA.

## Declaração de serviços em primeiro plano (FGS)

O AndroidManifest.xml principal declara:

- `mediaProjection`: GameCaptureService e AudioCaptureService. Rascunho: gravação local solicitada pelo usuário, com consentimento do Android, indicador/notificação e opção de interrupção. `RECORD_AUDIO` é solicitado para a API de captura de áudio interno; nunca usar fonte de microfone. Gravar demonstração real do início/consentimento, áudio, parada e arquivo salvo.
- `dataSync`: CacheRomInfoService, ExtractTexturesService, DeleteFilesService, CopyToSdService, CopyFromSdService. Justificar cada operação real, ação do usuário, necessidade de execução contínua e notificação; retirar ou migrar qualquer serviço que não cumpra o tipo.
- `connectedDevice`: CoreService e NetplayService. Validar se cada uso de foreground realmente exige conexão com dispositivo externo. Não declarar adequação de CoreService apenas por ser o núcleo de emulação; revisar o tipo/arquitetura para operação local sem dispositivo conectado.
- `shortService`: SyncProgramsJobService. Auditar finalidade, duração e comportamento em Android 14+; retirar se não necessário.

No manifesto Play, `MANAGE_EXTERNAL_STORAGE` é removida e READ/WRITE_EXTERNAL_STORAGE limitadas a API 29. Conferir que o AAB mesclado não reintroduz acesso amplo via dependências. Verificar permissões de Bluetooth, microfone/câmera, notificações e AD_ID de SDKs. Não solicitar permissões extras para preencher o formulário.

## Sequência de lançamento sem atalhos indevidos

1. Google precisa concluir verificação da identidade, telefone e requisitos de conta. Confirmar publicamente que a conta está habilitada; não usar a conta antiga para contornar restrições.
2. Preparar política pública, ficha pt-BR, ícone, imagem de destaque e capturas reais. Responder a classificação etária/objetivo de público com base na funcionalidade e anúncios; não inventar faixa etária, conteúdo de jogos ou direitos.
3. Criar app somente após o Console habilitar essa ação. Configurar Play App Signing e chave de upload dedicada em armazenamento privado. AAB preflight é deliberadamente sem assinatura.
4. Configurar produto Premium, perfil de pagamento legítimo do responsável, preço, licença para testes e chave pública do app. Verificar a associação e aprovação do AdMob, e app-ads.txt no site.
5. Enviar apenas AAB correto para teste interno, preparar vídeos FGS e validar formulários; manter checkout externo e tráfego de anúncios reais desativados durante testes.
6. Conta pessoal recente: teste fechado Google Play com ao menos 12 testadores reais participando continuamente por 14 dias. Recrutar pessoas que possam testar e fornecer feedback, com autorização; teste Robo/Firebase não substitui essa etapa. Após cumprir os critérios, solicitar acesso à produção.
7. Revalidar o commit atual, todos os resultados de testes, ficha, privacidade, app-ads.txt, direitos e políticas antes da aprovação de lançamento.

## Vídeo promocional de pré-lançamento

- Retro64 Studio | Prévia do projeto HubPlayer (canal Seo Summerside): https://youtube.com/shorts/0B2SWeoptD4
- Vídeo de 33 segundos, não listado, incorporação ativada, sem restrição etária; verificações de direitos autorais concluídas sem problemas no YouTube em 28/12/2026.
- Inclui Pixel (mascote animado) e gravação real do app de teste no Android virtual, com coleção vazia, navegação Jogos e Mini Studio. Sem ROM, gameplay, compra ou tráfego de anúncio real. A captura não demonstra a funcionalidade de gravação de jogos: vídeos específicos de permissões FGS continuam pendentes.
- Quando a criação do app estiver liberada, testar o link no campo de vídeo promocional da ficha. Se o Console exigir formato `watch?v=`, usar o mesmo ID de vídeo `0B2SWeoptD4` e validar a prévia no próprio formulário. Não publicar a ficha antes da auditoria.

## Referências oficiais

- Verificação: https://support.google.com/googleplay/android-developer/answer/10841920
- Teste fechado: https://support.google.com/googleplay/android-developer/answer/14151465
- Segurança dos dados: https://support.google.com/googleplay/android-developer/answer/10787469
- Dados Firebase: https://firebase.google.com/docs/android/play-data-disclosure?hl=pt-BR
- Controles Analytics: https://firebase.google.com/docs/analytics/android/configure-data-collection
- SDK de anúncios: https://developers.google.com/admob/android/privacy/play-data-disclosure
- Serviços em primeiro plano: https://support.google.com/googleplay/android-developer/answer/16559646
- Pagamentos: https://developer.android.com/google/play/billing/security
- Perfil de pagamentos: https://support.google.com/googleplay/android-developer/answer/3092739
