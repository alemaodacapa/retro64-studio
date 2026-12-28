# Verificação de compras Google Play (preparação independente)

Componente PHP 8.1+ para consulta **somente leitura** do produto de compra única retro64_premium_lifetime, pacote br.com.hubplayer.retro64studio. Não é um endpoint publicado, não altera checkout Pix/Mercado Pago e não realiza cobrança, cancelamento, consumo nem confirmação automática.

Valida assinatura do recibo Google, pacote, produto e token antes da consulta. Consulta exclusivamente purchases.productsv2.getproductpurchasev2. Rejeita compras pendentes, canceladas, consumidas, completamente reembolsadas, alugadas, produtos incorretos, respostas incompletas e transações de teste no ambiente real. Erros de rede ou autenticação produzem estado unavailable sem simular confirmação ou revogação.

## Integração futura (só após conta e app liberados)

- Criar identidade de serviço dedicada com permissão mínima de leitura de pedidos/compras para este pacote; usar a biblioteca oficial google/auth para OAuth com escopo https://www.googleapis.com/auth/androidpublisher. Guardar credenciais apenas em diretório privado fora de public_html ou mecanismo de segredos. Nunca colocar a chave privada no APK, GitHub ou resposta HTTP.
- Instanciar GooglePlayVerifier com chave RSA **pública** do app e um provedor de token OAuth; usar GooglePlayVerifier::httpsGet como transporte. O token é transmitido somente ao Google por TLS; desativar logs de corpo, URL de upstream e credenciais. Nunca aceitar URL ou pacote enviados pelo cliente.
- A futura rota de verificação deve exigir autenticação própria do cliente, proteção contra abuso (rate limits, limite de corpo), armazenamento idempotente e vinculante do identificador de compra e integração com restaurar compras. O resultado verified é apenas uma decisão de verificação: ainda é necessário persistir licença antes de reconhecer a compra, verificar RTDN/estornos e separar dados de teste e produção. Não liberar a classe como um endpoint público isolado.
- No app, só aceitar resultado verificado depois de autenticar a resposta e conferir o recibo da compra; preservar recibo validado durante falhas temporárias, revogar quando resposta válida confirmar que não há compra. O cliente atual ainda usa validação local de recibo; esta branch não altera fluxo Android.
- Atualizar Privacy/Data Safety e informar a finalidade da verificação antes de enviar recibos de usuários ao backend. Observar minimização, retenção e proteção LGPD.

Testes: php server/play-billing/tests/verification_test.php. Usam recibos sintéticos assinados por chaves geradas em memória e transporte falso, sem chamadas a Google ou compras reais.

Docs oficiais: https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.productsv2/getproductpurchasev2 ; https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.productsv2 ; https://developer.android.com/google/play/billing/security ; https://developers.google.com/identity/protocols/oauth2/service-account .
