# Retro64 Studio v1.6 — referência visual aprovada

## Biblioteca
Fundo verde muito escuro, contornos verdes, destaque dourado Premium, cabeçalho compacto, destaque com capa real da ROM selecionada e navegação horizontal por toque. Coleção em três colunas no retrato e cinco na paisagem; carrossel de jogos e lista clássica disponíveis. Navegação inferior: Início, Jogos, Studio, Mídia e Premium. Contagem real de jogos; não incluir ROMs ou capas fictícias. Tema claro alternativo. Premium apenas demonstração informativa enquanto a cobrança estiver desabilitada.

## Mini Studio
Player local com playlist persistente, navegação de faixas, ordem aleatória, repetição, recorte de vídeo e áudio e conversão de imagem; área planejada para gravação e screenshot sinalizada como em breve. Nenhuma cobrança ou publicidade comercial ativada.

## Jogo — próxima implementação e critérios de aceite
- Retrato: barra superior fora do viewport de renderização, quatro ações de gravação de vídeo, áudio, fotografia e recorte; contador pequeno quando gravando.
- Viewport com proporção correta, sem controles, anúncios ou ações sobrepostos.
- Região inferior separada para controles: Z à esquerda, L abaixo, Start e Editar adjacentes no centro, R à direita, analógico inferior esquerdo, C direcionais central-direita, A e B à direita. Editor de arrastar e salvar com limites da região de controles.
- Espaço reservado de banner na extremidade inferior somente em retrato; anúncios de produção permanecem desabilitados.
- Paisagem: esconder cabeçalho e anúncio, preservar área de renderização e controles; perfis de posicionamento independentes por orientação. Validar em aparelhos reais antes de publicar.
- Captura de tela com áudio interno sujeita à autorização Android e capacidade de codificação do aparelho; até 1080p/60 FPS conforme suporte. Sem gravação fictícia.
- A nova interface de jogo ainda não foi implementada nesta entrega: exige integração com a superfície de renderização nativa e testes de entrada.

## Validação
A interface da biblioteca e Mini Studio foi atualizada. XML e referências de IDs foram verificados localmente; build completo ARM64, inspeção visual e testes físicos pendentes.
