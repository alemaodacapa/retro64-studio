package paulscode.android.mupen64plusae.retro;

import java.text.Normalizer;
import java.util.*;
/** Tiny offline multinomial naive Bayes intent model. Questions never leave memory. */
public final class LocalGuide {
    private LocalGuide(){}
    private static final String[][] DATA={
        {"capa imagem foto galeria capa trocar banner arte personalizar adicionar capa biblioteca",
            "Toque no + verde da capa e escolha uma imagem da galeria. Também é possível abrir o jogo > Configurações > Trocar capa, ou usar o menu > Trocar capa da galeria. Sem capa, aparece o jacaré. A imagem fica no aparelho."},
        {"importar jogar rom roms arquivo jogos adicionar jogo abrir carregar pasta biblioteca",
            "Use Importar ROM, escolha a pasta e permita a leitura no seletor do Android. Use jogos autorizados. Quando a busca terminar, abra Jogos e toque na capa."},
        {"lento travando engasga desempenho fps perfil resolução aquecendo tela preta velocidade melhorar travou",
            "Em Desempenho, ative a otimização e mantenha a resolução do jogo em Automática no GLideN64. Se o jogo continuar lento, escolha um perfil mais leve e reinicie a partida."},
        {"gravar captura tela vídeo audio som microfone screenshot gravacao studio editar recortar converter",
            "Com o jogo na vertical, toque em Vídeo, Áudio ou Foto. Confirme a captura quando o Android pedir. Pare a gravação antes de abrir Studio e adicionar a mídia."},
        {"controle controles botoes botão mover posicao ajustar editar controle joystick toque",
            "Na partida, toque em Editar, arraste cada controle e salve. Para mudar o perfil, abra Editar controles no menu da biblioteca."},
        {"pagamento compra comprar premium restaurar anuncio anuncios preço licença pagar pro",
            "Abra Premium para ver a disponibilidade. A licença é de pagamento único. A edição gratuita de teste sem faturamento não aceita compras."},
        {"privacidade idade dados menores autorização pais consentimento revogar responsável",
            "Veja Privacidade no menu. Se a proteção familiar estiver ativa, o responsável pode revogar a autorização local. Não informe senhas na conversa."},
        {"salvar continuar progresso voltar retomar partida save estado último",
            "Encerre a partida pelo menu do emulador para concluir o salvamento. Na biblioteca, use Continuar com o mesmo arquivo do jogo."}
    };
    private static final List<Map<String,Integer>> counts=new ArrayList<>();
    private static final Set<String> vocab=new HashSet<>();
    private static final int[] totals=new int[DATA.length];
    static {
        for(int i=0;i<DATA.length;i++){
            Map<String,Integer> words=new HashMap<>();
            counts.add(words);
            for(String token:tokens(DATA[i][0])){
                words.merge(token,1,Integer::sum); vocab.add(token);totals[i]++;
            }
        }
    }
    private static String[] tokens(String s){
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD)
            .replaceAll("\\p{M}","").split("[^a-z0-9]+");
    }
    public static String answer(String question){
        String[] words=tokens(question);
        double best=Double.NEGATIVE_INFINITY;int intent=-1;
        for(int i=0;i<DATA.length;i++){
            double score=0;boolean known=false;
            for(String w:words)if(vocab.contains(w)){
                int frequency=counts.get(i).getOrDefault(w,0);
                known|=frequency>0;
                score+=Math.log((frequency+0.25)/(totals[i]+vocab.size()*0.25));
            }
            if(known&&score>best){best=score;intent=i;}
        }
        return intent<0?"Não reconheci o assunto. Pergunte sobre ROMs, capas, controles, desempenho, gravação, progresso, Premium ou privacidade.":DATA[intent][1];
    }
}
