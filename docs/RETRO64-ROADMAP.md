# Retro64 Studio — etapa de estabilização v1.6

Esta branch é candidata a testes, não uma publicação comercial. Não inclui ROMs,
texturas proprietárias, credenciais, bancos de produção nem chaves de assinatura.

## Entregas nesta etapa
- Gateway: o workflow 52190082574 confirmou conexão, capacidades e upload com SHA-256.
- Administrador de releases privado: staging por SHA-256, extração restrita, limites,
  diretórios versionados, troca atômica do ponteiro current, rollback de código,
  backup SQLite online com verificação e restauração para arquivo candidato.
- Galeria: tema claro/escuro persistente, seleção, retirada da coleção com confirmação
  sem apagar ROM ou saves, lista clássica, carrossel adaptável e espaço de rodapé
  ajustável. Anúncios comerciais bloqueados; debug usa identificador de teste.
- Mini Studio: playlist local e acesso persistente aos documentos selecionados,
  reprodução, compartilhamento, recorte de MP4 compatível por remux, extração e
  recorte WAV PCM 16 bits estéreo 48 kHz, editor de imagens JPG/PNG/WebP,
  dimensões e compressão. Exportação requer Android 10+. O recorte MP4 começa
  no quadro-chave anterior; codecs e provedores de documentos variam por aparelho.

## Operação privada — primeiro em ambiente de homologação
O gateway remoto existente só expõe health, capabilities e upload.
Não ampliar suas permissões antes de instalar e auditar o script fora do webroot.
Não usar dados ou credenciais reais na homologação.

```sh
python3 ops/release.py stage --root "$HOME/retro64-stage" --package pacote.tar.gz --sha256 HASH_VERIFICADO --release v1-6-test
python3 ops/release.py activate --root "$HOME/retro64-stage" --release v1-6-test --database "$HOME/test/db.sqlite" --backup-dir "$HOME/test/backups"
python3 ops/release.py rollback --root "$HOME/retro64-stage" --database "$HOME/test/db.sqlite" --backup-dir "$HOME/test/backups"
python3 ops/release.py backup --database "$HOME/test/db.sqlite" --backup-dir "$HOME/test/backups"
python3 ops/release.py restore-candidate --backup "$HOME/test/backups/ARQUIVO.sqlite" --output "$HOME/test/restore-candidate.sqlite"
```

A restauração nunca substitui o banco ativo; validar o candidato antes de qualquer
troca. Armazenar pacotes e backups fora do diretório público, com permissão 0700.
A API de produção não foi publicada por esta branch.

## Pendências e critérios de aceite
- Infraestrutura: instalação do gerenciador no Hostinger, deploy com health check,
  agenda de backup, retenção e homologação do rollback; validar novos uploads.
- Galeria: validar capas, importação e layout em celulares físicos.
- Emulação: controles no jogo, Bluetooth, recuperação/saves, captura e
  compatibilidade, medir fps/temperatura e estabilidade.
- Mini Studio: validar mídia real, permissões e codecs; gravação de tela/áudio interno,
  contador de gravação, screenshot e recorte de tela ainda pendentes.
- AdMob: verificar app-ads.txt e consentimento; testar apenas anúncios de teste;
  implementar supressão para Premium quando houver licenças válidas.
- Premium: autenticação, checkout, confirmação idempotente, licenças e restauração,
  reembolso, segurança, homologação. Nenhuma cobrança ativada. Verificar regras
  da Google Play para recursos digitais antes de escolher o fluxo de pagamento.
- Segurança: rotação de credenciais compartilhadas, limites da API, auditoria,
  LGPD, termos e licenças GPL, manual.
- Gráficos: melhorias genéricas do renderizador e suporte a texturas externas
  fornecidas pelo usuário, sem distribuir ROM ou recriar ativos de jogos protegidos.
- Distribuição: assinatura definitiva fora do GitHub público, teste de instalação e
  atualização, APK/AAB release, materiais e página de download.
- Otimização adaptativa futura: perfis por jogo/aparelho, progresso de diagnóstico,
  fallback limitado, prevenção de loops, métricas de desempenho e temperatura,
  relatório opcional sanitizado. Nunca enviar ROM, save, token ou dados pessoais.
  Não dar ao APK credencial de escrita no GitHub: correções de código por CI/PR
  depois de revisão e testes.

## Testes
```sh
python3 -m unittest discover -s ops/tests -v
```
O workflow de hardening também compila os componentes de mídia com Android 35,
testa o reamostrador WAV e valida o XML. Não substitui o build completo com NDK
ou testes em telefone real.

## Atualização visual e editor em partida
- Início: carrossel de destaque com gesto horizontal e indicadores; grade horizontal
  adaptável de até duas linhas, telas Jogos/Clássicos e rodapé separado do banner.
- A arte de capa vem da biblioteca existente; pela ficha do jogo, o usuário pode
  importar uma capa ou um banner panorâmico próprio. Arquivos ficam privados no
  aparelho, identificados pelo MD5 da ROM. Nenhuma arte/licença de terceiros é
  adicionada ao APK. Se não houver capa local, permanece um marcador genérico.
- Editor retrato: pausa a partida local, arrasta apenas os controles existentes,
  limita a posição à área do controle e salva em percentuais, por perfil e
  orientação. Cancelar, voltar ou sair sem salvar restaura as posições anteriores.
  A/B e C ficam separados no perfil padrão em retrato; skins e perfis personalizados mantêm seus agrupamentos. Não muda mapeamento, escala,
  sensibilidade ou ações. A edição em rede fica desabilitada.
- Publicidade comercial e provisória desativada nesta revisão; espaços próprios
  preservados para ativação futura. Não houve alteração de conta AdMob.
- Continuar usa a última ROM aberta quando ela ainda pertence à biblioteca.
- Mini Studio: navegação inferior fixa e ícones vetoriais próprios.

Aceite em aparelho: importar ROMs próprias, conferir capa/cache e banner local,
rolar coleção com 1/6/20 ROMs, alternar tema e orientação, editar A/Z/analógico,
cancelar e salvar, reiniciar e verificar posições, confirmar pausa/retomada,
gravar e recuperar saves. Testar em telas pequenas e com fonte ampliada.
