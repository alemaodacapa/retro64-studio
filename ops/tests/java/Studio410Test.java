package paulscode.android.mupen64plusae.retro;

public final class Studio410Test {
    public static void main(String[] args){
        for(int band=0;band<=5;band++){
            for(boolean guardian:new boolean[]{false,true}){
                for(boolean restricted:new boolean[]{false,true}){
                    boolean expected=band!=0 && (guardian || (!restricted && (band==1 || band==5)));
                    if(FamilyPolicy.allowed(band,guardian,restricted)!=expected)throw new AssertionError(band);
                }
            }
            if(band!=1&&PrivacyPolicy.allowOptional(band,true))throw new AssertionError();
        }
        String[][] samples={{"Trocar a capa","galeria"},{"meu jogo está lento e travando","GLideN64"},
            {"como gravar vídeo","Vídeo"},{"posso importar uma ROM?","pasta"},{"pagamento premium","licença"},
            {"ajustar botões","arraste"},{"como revogar autorização?","responsável"},{"continuar partida","salvamento"},
            {"xyz","Não reconheci"}};
        for(String[] test:samples){
            String answer=LocalGuide.answer(test[0]);
            if(!answer.contains(test[1]))throw new AssertionError(test[0]+" -> "+answer);
        }
        System.out.println("24 family states and 9 local help questions passed");
    }
}
