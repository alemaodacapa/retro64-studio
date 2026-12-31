# Retro64 Studio — revisão de permissões e critérios de liberação

**Revisão em QA, não publicar.** O pacote de testes é separado da produção e usa identificadores de anúncio de demonstração. O projeto compila para API 36 e tem suporte mínimo API 28. A lista abaixo é o contrato planejado; verificar o manifesto mesclado e o tráfego do AAB assinado de produção.

## Primeiro acesso

O painel explica cada recurso antes do primeiro uso. “Configurar agora” solicita permissões de execução compatíveis com o aparelho. “Continuar sem permissões” mantém a biblioteca e o jogo offline. O menu **Permissões e acessos** reabre o painel e oferece Ajustes do Android para permissões definitivamente recusadas. Nunca iniciar captura, acesso à mídia ou conexão automaticamente.

| Acesso | Finalidade e declaração | Momento/escopo |
| --- | --- | --- |
| RECORD_AUDIO (API 29+) | Capturar exclusivamente o som interno do próprio UID do emulador para WAV e MP4. Não usa o microfone físico. | Opcional, na configuração inicial ou quando gravação for escolhida. |
| FOREGROUND_SERVICE / FOREGROUND_SERVICE_MEDIA_PROJECTION | Gravação de tela e som iniciada pelo jogador; notificação e ação Parar; encerra ao cancelar ou finalizar. | Normal no manifesto; MediaProjection sempre exige autorização específica do Android para cada sessão. |
| POST_NOTIFICATIONS (API 33+) | Indicar operações e permitir parar a gravação pela notificação. | Opcional, sem impedir jogo offline. |
| BLUETOOTH_CONNECT (API 31+) | Escolher aparelho já pareado e receber comandos do controle remoto jogador 2. Nomes e identificadores permanecem locais. | Opcional; não existe busca ativa de dispositivos dentro do app. O pareamento é feito no Android. |
| BLUETOOTH (até API 30) | Compatibilidade com Bluetooth anterior ao Android 12. | Permissão normal; sem novo diálogo. |
| INTERNET / ACCESS_NETWORK_STATE | Conectividade dos serviços habilitados. Verificar separadamente SDKs de anúncios, consentimento, idade e Billing. | Permissões normais, sem diálogo. |
| Photo Picker / SAF | Capa, banner, ROM, pasta e arquivo escolhido no seletor oficial; importações limitadas à URI concedida. | Cada seleção concede acesso específico; cancelar mantém a capa anterior. |
| MediaStore | Criar e abrir arquivos próprios de vídeo, áudio e imagem. | Android 10+ não exige acesso geral à galeria para arquivos próprios. |
| READ_EXTERNAL_STORAGE / WRITE_EXTERNAL_STORAGE (até API 29) | Compatibilidade com armazenamento anterior ao scoped storage. Android 9 e edição direta Android 10 podem precisar solicitar. | Opcional; versão Play sem acesso total ao armazenamento. |
| FOREGROUND_SERVICE_DATA_SYNC | Importar, copiar, extrair texturas, remover e exportar arquivos sob ação do jogador; identificar operação na notificação. | Verificar todos os serviços declarados e gravação dos vídeos de justificativa. |
| VIBRATE | Retorno tátil local. | Normal. |
| RECEIVE_BOOT_COMPLETED / READ_EPG_DATA / WRITE_EPG_DATA | Integração com biblioteca do Android TV; revisar metadados que ficam visíveis em TV compartilhada. | Normal/TV. |
| BILLING (variante monetizada) | Compra e restauração Premium pelo Google Play. | Sem permissão runtime; validar licença e fluxo reais separadamente. |

Não solicitar READ_MEDIA_IMAGES/VIDEO/AUDIO, MANAGE_EXTERNAL_STORAGE, localização, BLUETOOTH_SCAN/ADVERTISE, NEARBY_WIFI_DEVICES nem FOREGROUND_SERVICE_CONNECTED_DEVICE na variante Play sem uso concreto que justifique. O transporte Bluetooth atual usa RFCOMM seguro entre dispositivos pareados e não faz descoberta. As salas IP legadas sem autenticação continuam excluídas da edição Play. Multiplayer Wi-Fi só deve ser reativado após autenticação, proteção do protocolo, validação de entrada e testes entre dois dispositivos; não declarar recurso inexistente.

## Segurança dos dados e FGS na Play Console — rascunho, não submeter automaticamente

- Captura local de vídeo/áudio, arte e arquivo: registrar finalidade acima; não declarar coleta remota apenas porque há permissão. Verificar se existe envio por SDK, logs ou compartilhamento. Compartilhamento do usuário é ação separada.
- Para `mediaProjection`: demonstrar em vídeo clicar Gravar, autorizar o diálogo Android, indicador de gravação, parar e abrir o arquivo local.
- Para `dataSync`: demonstrar importação de ROM/cópia iniciada pelo usuário, aviso de andamento, conclusão e encerramento. Android 15+ limita o tempo de FGS dataSync; verificar cancelamento e conclusão sob esses limites.
- A declaração de segurança de dados da edição monetizada deve considerar AdMob, UMP, Billing, Age Signals e qualquer Analytics realmente presente no AAB e o tráfego de produção. Revisar política de privacidade, anúncios, público, IARC, integridade e dados de SDK junto ao pacote assinado.

## Gate de liberação

1. Testes estáticos do manifesto, de privacidade, design, armazenamento restrito e isolamento do pacote.
2. Em emuladores Android 14 (API 34) e 16 (API 36): primeira abertura, recusa de permissões, biblioteca funcionando, nova autorização no menu; importação de ROM pública, escolha real de foto, cancelamento preservando hash da capa, menu individual em pt-BR e Mini Studio.
3. Partida de teste com fixture pública SaveTest: autorização específica de captura, recusa sem serviço, captura real MP4 com trilhas de vídeo/áudio e WAV, parada e arquivos finalizados verificados por ffprobe. Fixture silenciosa; não prova nível de áudio audível, qualidade em ARM64 nem sincronização física.
4. Testar em Samsung A17 e Poco/Xiaomi ou equivalentes, dois celulares Bluetooth, rede Wi-Fi, permissões revogadas no sistema, captura com som real, parada do serviço, mídia compartilhada somente sob gesto explícito.
5. Verificar pacote ARM64/16 KB, assinar o AAB real, conferir manifesto final/SDKs e preencher declarações verdadeiras da Play Console. Somente publicar depois que todos os gates necessários estiverem comprovados.

Fontes oficiais: [permissões Bluetooth](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions), [MediaProjection](https://developer.android.com/media/grow/media-projection), [permissões sensíveis Google Play](https://support.google.com/googleplay/android-developer/answer/16558241), [Segurança dos dados](https://support.google.com/googleplay/android-developer/answer/10787469).
