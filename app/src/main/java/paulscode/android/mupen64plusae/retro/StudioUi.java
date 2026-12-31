package paulscode.android.mupen64plusae.retro;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import paulscode.android.mupen64plusae.R;

/** Shared surfaces for first-party dialogs. Platform permission and purchase sheets stay native. */
public final class StudioUi {
    private StudioUi() {}
    public static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    public static boolean light(Context c){return c.getSharedPreferences("retro64_ui",0).getBoolean("light",false);}
    public static GradientDrawable surface(Context c,int first,int last,int edge,int radius){
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{first,last});
        bg.setStroke(dp(c,1),edge);
        bg.setCornerRadius(dp(c,radius));
        return bg;
    }
    public static AlertDialog.Builder dialog(Activity a){
        boolean day=light(a);
        return new AlertDialog.Builder(a,day?R.style.StudioPaper:R.style.StudioNight){
            @Override public AlertDialog show(){
                AlertDialog dialog=create();
                dialog.show();
                for(int id:new int[]{-1,-2,-3}){
                    Button button=dialog.getButton(id);
                    if(button==null||button.getVisibility()!=View.VISIBLE)continue;
                    button.setAllCaps(false);
                    button.setMinHeight(dp(a,48));
                    button.setPadding(dp(a,12),dp(a,6),dp(a,12),dp(a,6));
                    button.setTextColor(day?0xff004c38:0xff8effcc);
                }
                return dialog;
            }
        };
    }
    public static void premium(Activity a,Runnable open){
        boolean day=light(a);
        boolean paid=PremiumClient.active(a);
        boolean offline=paulscode.android.mupen64plusae.BuildConfig.RETRO64_CLOSED_OFFLINE;
        LinearLayout body=new LinearLayout(a);
        int p=dp(a,18);
        body.setPadding(p,p,p,p);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView heading=new TextView(a);
        heading.setText(paid?"Premium ativo":"Retro64 Studio Premium");
        heading.setTextSize(21);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setTextColor(day?0xff16281c:Color.WHITE);
        Drawable crown=a.getDrawable(R.drawable.retro64_icon_premium).mutate();
        crown.setTint(day?0xff946000:0xffffd52f);
        heading.setCompoundDrawablesWithIntrinsicBounds(crown,null,null,null);
        heading.setCompoundDrawablePadding(dp(a,10));
        body.addView(heading);
        TextView offer=new TextView(a);
        offer.setTextSize(15);
        offer.setLineSpacing(dp(a,3),1);
        offer.setTextColor(day?0xff12352b:0xffe6fff4);
        offer.setPadding(p,p,p,p);
        offer.setBackground(surface(a,day?0xffedfff6:0xff08372a,day?0xffffffff:0xff001610,0xff1bbc83,16));
        offer.setText(paid?"Sua licença remove os anúncios.":offline?
            "Teste gratuito • Sem anúncios\n\nPlano previsto: R$ 5,00 uma única vez para remover anúncios. Compras indisponíveis nesta edição.":
            "Sem anúncios • Compra única\n\nSem mensalidade. Confira o valor na loja antes de confirmar. Você também pode restaurar sua compra.");
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=p;
        body.addView(offer,lp);
        ScrollView scroll=new ScrollView(a);scroll.addView(body);
        AlertDialog.Builder sheet=dialog(a).setView(scroll).setNegativeButton("Fechar",null);
        if(!offline)sheet.setPositiveButton(paid?"Gerenciar licença":"Opções de pagamento",(d,w)->open.run());
        AlertDialog shown=sheet.show();
        if(!offline){
            Button action=shown.getButton(-1);
            action.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x44231200),
                surface(a,0xffffe25b,0xffffc21a,0xffffda49,24),null));
            action.setTextColor(0xff251600);
        }
    }
    public static void guide(Activity a,Runnable done){
        String[] titles={"Sua primeira partida","Personalize a coleção","Troque pelas configurações","Jogue e grave","Teste novos jogos"};
        String[] copy={"Toque em Importar ROM e selecione um arquivo que você tenha direito de usar. Abra Jogos para ver a coleção. Nenhum jogo comercial acompanha o app.",
            "Se uma ROM não tiver capa, o jacaré será exibido. Toque no pequeno botão + com borda verde, no canto da capa do jogo, e escolha uma imagem da galeria do celular. A capa será guardada apenas neste dispositivo, sem modificar a ROM.",
            "Toque na capa do jogo para abrir as opções. Selecione Configurações e depois Trocar capa. Você também pode usar Menu (três linhas) > Trocar capa da galeria ou Banner da galeria. Para voltar à capa disponível ou ao jacaré, abra as configurações do jogo e use Limpar capa.",
            "Use Continuar para retomar a partida. Na vertical, use Vídeo ou Foto durante o jogo e abra Studio para editar. Em Desempenho, escolha um perfil ou mantenha a otimização automática.",
            "O link Teste Jogos por aqui abre o HubTesters no navegador quando a publicidade estiver disponível. Conheça campanhas de testes de apps e jogos; não é um download de ROMs. Use apenas jogos autorizados."};
        class Step {
            void show(int i){
                AlertDialog.Builder b=dialog(a).setTitle(titles[i]).setMessage(copy[i])
                    .setPositiveButton(i==titles.length-1?"Começar":"Próximo",(d,w)->{if(i==titles.length-1)done.run();else show(i+1);})
                    .setNegativeButton("Pular",(d,w)->done.run()).setCancelable(false);
                if(i>0)b.setNeutralButton("Voltar",(d,w)->show(i-1));
                b.show();
            }
        }
        new Step().show(0);
    }
}
