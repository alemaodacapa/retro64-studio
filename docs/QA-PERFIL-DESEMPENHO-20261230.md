# QA: escolha direta dos perfis de desempenho
Base: Play v407 (3263c12ee17ee5762ec3343327ea561543f00e0d).

Os perfis existentes em emulation.cfg são configurações reais de renderização, não rótulos por GB de RAM. A tela anterior era de gerenciamento e oferecia apenas copiar/editar/renomear/excluir. A ação "Usar como padrão" agora grava o nome real no mesmo GlobalPrefs.KEY_EMULATION_PROFILE_DEFAULT usado por GamePrefs, atualiza a lista e informa o usuário. A ação Gerenciar perfis continua abrindo o menu de gerenciamento original. As preferências explícitas de cada ROM não são alteradas.

## Teste no emulador/telefone antes de liberar
- Em Perfis > Perfis de emulação, tocar em GlideN64-Fast e aplicar como padrão.
- Voltar à lista e verificar o indicador de padrão; sair do app e reabrir, conferir persistência.
- Selecionar um jogo que usa Padrão global; iniciar e conferir no log GamePrefs qual perfil foi carregado. Repetir com GlideN64-Medium.
- Um jogo com perfil individual deve manter esse perfil. Conferir também o caso de fallback por compatibilidade.
- Gerenciar, copiar, editar, cancelar e renomear devem manter o comportamento anterior; cancelar escolher não muda o padrão.
- Testar em português e inglês. Não confundir a indicação de perfil selecionado com FPS de emulação nem prometer qualidade só por GB de RAM.
- Nenhum AAB/APK é publicado por esta alteração. O candidato v407 original fica intacto.
