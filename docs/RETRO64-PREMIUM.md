# Retro64 Premium — R$ 5,00 (pagamento único)

A versão direta do APK permite abrir o checkout externo Mercado Pago; o build com
-Pretro64PlayDistribution=true não abre esse checkout. Google Play exige
adequação do faturamento digital antes da publicação comercial nessa loja.

O app autentica a licença com um código aleatório privado de 256 bits, restaurável
após reinstalação. Não pede dados de cartão nem armazena token Mercado Pago.
O checkout é de R$ 5,00 BRL e uma parcela. A licença só ativa quando o servidor
consulta o pagamento e confirma valor, moeda, referência, conta recebedora,
ambiente live e status aprovado. Reembolso e chargeback revogam a licença após
nova verificação. O app preserva a última confirmação enquanto offline.

## Homologação e instalação no Hostinger
Não substituir a API privada existente nem o banco original. Esta versão usa
um banco separado, premium-v2.sqlite; nenhum pagamento antigo foi migrado.
A configuração real fica fora do webroot. Use a interface SSH de administração
já autorizada (não o gateway restrito de upload).

1. Após CI verde, extrair o pacote usando ops/release.py em staging.
2. Fazer backup da configuração privada existente e revisar o pacote.
3. Instalar server/premium/private/core.php como
   ~/retro64-private/premium-v2-core.php (600).
4. Copiar config.example.php para ~/retro64-private/premium-v2-config.php (600)
   e preencher localmente a credencial, ID da conta recebedora e segredo de
   webhook (não colar no chat, GitHub ou APK). Manter live_mode=false durante
   homologação, enabled=true apenas com credenciais de teste.
5. Instalar public/index.php em
   public_html/retro64/api/premium/index.php (ajustar o document root real).
   O URL esperado é https://fitowaylabs.com.br/retro64/api/premium/index.php.
6. Configurar o tópico payment no painel Mercado Pago, URL:
   https://fitowaylabs.com.br/retro64/api/premium/index.php?action=webhook.
   Confirmar HTTPS, validação de assinatura e entrega do webhook.
7. Consultar ?action=health. Testar checkout sandbox, aprovação, rejeição,
   repetição de webhook, restauração e estorno. O APK não ativa licença real
   para transações sandbox.
8. Com testes aprovados, configurar credenciais de produção, live_mode=true
   e enabled=true. Não iniciar cobrança real sem concluir homologação.
   Não publicar banco ou credenciais, proteger diretórios com permissão 0700.

O gateway SSH atual apenas recebe uploads; não tem capacidade de extração,
instalação ou alteração de config. O workflow de upload não ativa cobrança.

## Publicidade
Cinco banners locais rotativos (14 s), sem rastreamento próprio, abrem os
sites explicitamente quando tocados. Na biblioteca, release tenta AdMob
somente após UMP permitir; fallback local até carregar. Em debug usa apenas
campanhas próprias. Em retrato no jogo, banner próprio fora do viewport;
paisagem oculta. Premium confirmada oculta ambos. Revisar consentimento e
política de anúncios para o público efetivo antes da Play Store.

## Otimização e mídia
O motor adaptativo local usa RAM, CPU disponível, tela, temperatura e falha na
inicialização anterior para escolher resolução GLideN64 quando o usuário
não escolheu manualmente. FPS persistentemente baixo limita próxima abertura.
A barra indeterminada de início desaparece quando a conexão com core é pronta.
Não reescreve plugins e não promete correção de todos os crashes em tempo real;
não envia telemetria nem mudanças ao GitHub. Controle de ativação por toque
longo na engrenagem do jogo. Captura de áudio e vídeo exige autorização
Android, suporte ao codec e captura de reprodução interna pelo dispositivo.
O botão Foto salva PNG; Recorte salva o original e abre o editor de imagem.
Editor de controle abre o gerenciador de perfis existente; gesto de arrastar
diretamente durante a partida ainda em desenvolvimento.
