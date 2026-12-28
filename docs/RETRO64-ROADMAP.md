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

## Estabilidade, progresso e conexão local
- Checkpoints automáticos a cada dois minutos durante emulação local ativa, ao
  sair para segundo plano e ao encerrar. Não são feitos durante netplay.
- Operações nativas de salvamento serializadas; intervalo de 20 s para uma
  conclusão. Falha ou interrupção não cria confirmação de integridade. Uma
  falha de timeout bloqueia novos writes até reiniciar o núcleo, evitando
  associar o callback atrasado a um arquivo diferente.
- Novos checkpoints têm nomes exclusivos, marcador com tamanho e SHA-256;
  a retomada seleciona o último arquivo completo e íntegro. Compatibilidade
  com estados antigos não implica que seja possível verificar seu conteúdo.
  A retenção não remove checkpoints válidos quando a opção está desativada.
  A cópia externa via SAF não apaga mais as cópias anteriores ou a fonte local;
  a retenção de cópias externas e a restauração integral ainda precisam ser
  homologadas. Isso pode temporariamente consumir mais espaço no armazenamento.
- Controle remoto Bluetooth: ambos os Android precisam da mesma revisão.
  Parear no sistema, escolher "Bluetooth · conectar jogador 2" no menu do jogo
  no primeiro aparelho, escolher "Usar celular como controle Bluetooth" no
  menu da biblioteca do segundo, selecionar o aparelho. RFCOMM seguro limitado
  ao peer selecionado; somente estados de botões/eixos. Ao desconectar ou ficar
  sem pacotes a entrada é neutralizada e a configuração anterior é restaurada.
  Requer Nearby devices no Android 12+; não usa descoberta ativa, localização,
  arquivos ou conexão de internet. Não funciona junto com netplay/raphnet.
- Netplay Wi-Fi: criar/entrar em sala pelo menu de cada ROM; use mesma rede
  local (ou hotspot) e ROM de mesma revisão/MD5. Núcleo existente, sem prova
  de jogabilidade com dois aparelhos ainda.
- Paisagem: área de vídeo à esquerda e controles em painel separado à direita;
  sem cabeçalho de captura ou publicidade. Retrato conserva o editor.
- Teste de aceitação físico: T1 salvar, sair, retornar; T2 interromper durante
  checkpoint (recuperar anterior); T3 desligar Bluetooth durante botão
  pressionado; T4 testar conexão com dois aparelhos pareados e jogo de 2+
  jogadores; T5 sala Wi-Fi, T6 orientação, T7 gravar vídeo/áudio.

## Otimizador adaptativo — aprendizado limitado
A inicialização automática GLideN64 só é marcada estável após três amostras
positivas de FPS, não apenas após abrir o serviço. Uma inicialização interrompida
seleciona 240p e mantém esse limite aprendido. Sessões locais estáveis com pelo
menos dois minutos a 27 FPS ou mais podem experimentar um único degrau superior
na próxima abertura, limitado por RAM/CPU/tela/temperatura. A redução por FPS ou
calor tem prioridade. Não modifica configurações manuais, não tenta recuperar
automaticamente ROM protegida, não altera o núcleo gráfico durante a partida e
não envia dados nem faz commits sem revisão. Jogos de cadência nativa inferior
podem não se qualificar para uma subida automática.

## Mini Studio — persistência da mídia
A playlist mantém permissões SAF de leitura e a faixa atual passa a ser restaurada
pelo URI em vez da posição da lista. Se uma autorização for revogada, a posição
temporal antiga não será aplicada a outra faixa. Preparação assíncrona não inicia
automaticamente reprodução após a Activity sair de primeiro plano.
Testar em aparelho com mídia própria: importar várias faixas, trocar, girar tela,
voltar à biblioteca/reabrir e revogar autorização de uma faixa; confirmar que
a faixa correta e o ponto de reprodução retornam.

## Backup periódico privado
O comando backup-cycle cria snapshot consistente de SQLite, testa a restauração
em diretório privado descartável e conserva os 14 snapshots gerenciados mais
recentes por padrão. A retenção só ocorre após novo snapshot restaurável, e não
apaga arquivos alheios ou arquivos com hash divergente. Não restaura em cima do
banco ativo. Instalar o utilitário por SSH administrativo e cadastrar no cron
da Hostinger (ajustar paths e confirmar Python 3; não executar como root):
```cron
15 3 * * * /usr/bin/timeout 300 /usr/bin/python3 "$HOME/retro64-private/release.py" backup-cycle --database "$HOME/retro64-private/premium-v2.sqlite" --backup-dir "$HOME/retro64-private/daily-backups" --keep 14
```
Usar diretório dedicado 0700 fora do webroot. Agendamento ainda não instalado;
verificar restauração e manter cópia externa independente antes de usar em produção.

## Captura adaptável
O gravador escolhe tamanho alinhado ao encoder, conserva a proporção dentro do
limite Full HD, sem aumentar a resolução da tela, e solicita 60/30/24 FPS
conforme as capacidades anunciadas pelo codec. Se Full HD não é aceito, tenta
720p, 540p e 360p máximos. Ajusta bitrate ao tamanho e limites do encoder e
mostra o perfil selecionado. FPS efetivo depende do Android e da emulação.
Teste físico deve confirmar arquivos MP4, trilha interna, duração e fluidez;
não é promessa de 60 FPS constantes.
