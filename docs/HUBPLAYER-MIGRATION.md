# Migração Retro64 Studio → hubplayer.com.br

O domínio novo abrigará o site HubPlayer e o endpoint do Retro64:
`https://hubplayer.com.br/retro64/api/premium/index.php`.

A versão existente permanece em fitowaylabs.com.br até a homologação, para não
invalidar licenças, interromper checkout, perder dados ou deixar webhooks sem destino.
Não copiar credenciais para GitHub, APK, webroot ou chat. A edição HubPlayer usa applicationId br.com.hubplayer.retro64studio. A edição legada permanece independente; saves, preferências e licenças locais não migram automaticamente.

## Ordem de transição
1. Identificar document roots reais de ambos os domínios, certificar HTTPS e
   inventariar somente arquivos relativos a Retro64. Não tocar outros projetos.
2. Verificar presença do código e configuração atual de Premium, banco SQLite,
   backups e arquivos de anúncios. Fazer snapshot online e restauração de teste
   usando ops/release.py. Guardar cópia privada fora de ambos os webroots.
3. Copiar código público da API para o novo prefixo. Usar o mesmo diretório privado
   autorizado e a mesma base de licenças inicialmente (se os domínios compartilham
   conta/usuário SSH). Se servidores diferentes, preparar migração de banco
   mediante janela de manutenção e garantir um único writer, nunca duplicar
   banco ativo. O novo config de base_url só deve ser ativado em cutover.
4. Conferir GET ?action=health no novo domínio, teste de sandbox em banco isolado,
   recuperação de licença e webhooks assinados. Nenhuma cobrança de produção
   até configuração/homologação do proprietário. Novo webhook:
   https://hubplayer.com.br/retro64/api/premium/index.php?action=webhook
5. Compilar/testar o novo app ID em uma instalação independente com:
   `./gradlew :app:assembleDebug -Pretro64PreviewSuffix=.hardeningpreview -Pretro64PremiumHost=hubplayer.com.br`.
   Nesta revisão candidata, o build usa HubPlayer por padrão; o host permitido
   está limitado aos dois domínios. Não redirecionar credenciais Bearer
   entre hosts. Aplicativos antigos continuam usando endpoint anterior.
6. Depois de confirmar pagamentos, licenças restauradas, instalação independente e clientes
   antigos, remover dependência em próxima versão. Manter compatibilidade do
   endpoint antigo controlada pelo proprietário enquanto existirem instalações
   antigas; nunca responder a POST autenticado com redirecionamento externo.
7. Só arquivar e retirar arquivos públicos antigos após inventário, backup,
   cutover e confirmação. Não apagar outras pastas de fitowaylabs.com.br.

O HubPlayer tem banco próprio para contas e vendas do catálogo. Não mesclar
esses registros com o banco Premium do emulador sem migração explícita.

## Integração Orders (revisão candidata)
O HubPlayer processa checkout de R$ 5,00 com as credenciais configuradas pelo administrador. A API solicita o e-mail do comprador somente para criar checkout. A recuperação de licença deve ser validada para o novo applicationId antes da distribuição. A opção Pix estático fica disponível apenas no host legado explícito; no novo endereço, as opções de pagamento são as apresentadas pelo Mercado Pago. Não distribuir esta revisão antes de instalar, verificar e autorizar o cutover no HubPlayer. Nenhuma cobrança real é executada pelo CI.

### Checkout corrigido
O APK direto acessa `https://hubplayer.com.br/?p=retro64_api&action=checkout`; o endereço anterior continua como alias. O Mercado Pago apresenta Pix com QR Code/Copia e Cola e os cartões elegíveis. Nenhum dado de cartão passa pelo Retro64. Após pagamento, o comprador volta ao aplicativo e verifica a licença. Habilite a base Premium e o controle de pagamentos no HubPlayer. O APK isolado do CI não é lançamento assinado de produção.

## Identidade HubPlayer Edition
Preservar o namespace Java existente para compatibilidade JNI. Validar autoridades do Manifest, workflows, assinatura de produção, exportação/importação de saves e recuperação de licenças antes de publicar. Não remover a instalação legada nem seus dados.
