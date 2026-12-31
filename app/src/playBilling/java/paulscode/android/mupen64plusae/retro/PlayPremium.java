package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import paulscode.android.mupen64plusae.BuildConfig;

/** Non-consumable, one-time Google Play entitlement. No external payment flow. */
final class PlayPremium {
    static final String PRODUCT = "retro64_premium_lifetime";
    private static final String PUBLIC_KEY = BuildConfig.RETRO64_PLAY_BILLING_PUBLIC_KEY;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static PlayPremium instance;
    private static volatile long knownFreeUntil;
    private final Context app;
    private final BillingClient client;
    private final List<Runnable> onReady = new ArrayList<>();
    private final List<Runnable> onFailure = new ArrayList<>();
    private boolean connecting;
    private long queryEpoch;
    private long nextAutomaticQuery;
    private WeakReference<Activity> flowActivity = new WeakReference<>(null);
    private Runnable flowChanged;
    private final Runnable flowTimeout = this::clearFlow;

    private PlayPremium(Context context) {
        app = context.getApplicationContext();
        client = BillingClient.newBuilder(app)
                .setListener((result, purchases) -> MAIN.post(() -> purchaseUpdated(result, purchases)))
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection()
                .build();
    }

    private static PlayPremium get(Activity activity) {
        if (instance == null) instance = new PlayPremium(activity);
        return instance;
    }

    private static SharedPreferences receipt(Context context) {
        // Game UI runs in a separate process; commit before notifying UI.
        return context.getSharedPreferences("retro64_play_receipt", Context.MODE_PRIVATE | Context.MODE_MULTI_PROCESS);
    }

    private static boolean valid(Context context, Purchase purchase) {
        return purchase != null && PlayEntitlementPolicy.verified(context.getPackageName(),purchase.getPackageName(),PRODUCT,
                purchase.getProducts(),purchase.getPurchaseState()==Purchase.PurchaseState.PURCHASED,
                purchase.getPurchaseToken(),PUBLIC_KEY,purchase.getOriginalJson(),purchase.getSignature());
    }

    static boolean available() { return true; }

    static boolean active(Context context) {
        if (PUBLIC_KEY.isEmpty()) return false;
        SharedPreferences saved = receipt(context);
        try {
            return valid(context, new Purchase(saved.getString("payload", ""), saved.getString("signature", "")));
        } catch (Exception invalid) {
            return false;
        }
    }

    /** Ads need an affirmative current ownership query with no Premium product.
     * The no-key QA sample-ad fixture is explicitly synthetic, never a live sale. */
    static boolean freeForAds(Context context){
        if(active(context))return false;
        String pkg=context.getPackageName();
        boolean sampleOnly=BuildConfig.RETRO64_MONETIZATION_QA&&BuildConfig.RETRO64_TEST_ADS
            &&!BuildConfig.RETRO64_PRODUCTION_ADS_ENABLED&&PUBLIC_KEY.isEmpty()
            &&((!BuildConfig.DEBUG&&pkg.equals("br.com.hubplayer.retro64studio"))
               ||(BuildConfig.DEBUG&&(pkg.endsWith(".monetization409preview")||pkg.endsWith(".consent409demoqa"))))
            &&!receipt(context).contains("payload")&&!receipt(context).contains("signature");
        return sampleOnly||knownFreeUntil>android.os.SystemClock.elapsedRealtime();
    }
    private static void invalidateFree(Context context){
        if(knownFreeUntil!=0){knownFreeUntil=0;PremiumClient.entitlementChanged(context);}
    }
    private static boolean hasProduct(List<Purchase> purchases){
        if(purchases==null)return true; // unknown is not verified free
        for(Purchase purchase:purchases)if(purchase!=null&&purchase.getProducts().contains(PRODUCT))return true;
        return false;
    }
    private static boolean alive(Activity activity) {
        return activity != null && !activity.isFinishing() && !activity.isDestroyed();
    }

    private static void notify(Activity activity, String text) {
        if (alive(activity)) Toast.makeText(activity, text, Toast.LENGTH_LONG).show();
    }

    private static void changed(Activity activity, Runnable callback) {
        if (alive(activity) && callback != null) callback.run();
    }

    private static void onMain(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) action.run();
        else MAIN.post(action);
    }

    private void ready(Runnable success, Runnable failure) {
        if (client.isReady()) {
            success.run();
            return;
        }
        onReady.add(success);
        onFailure.add(failure);
        if (connecting) return;
        connecting = true;
        // Prevent retained UI callbacks if the Play service never replies.
        MAIN.postDelayed(connectionTimeout, 20000);
        try {
            client.startConnection(new BillingClientStateListener() {
                @Override public void onBillingSetupFinished(BillingResult result) {
                    MAIN.post(() -> finishConnection(result.getResponseCode() == BillingClient.BillingResponseCode.OK));
                }
                @Override public void onBillingServiceDisconnected() {
                    MAIN.post(() -> finishConnection(false));
                }
            });
        } catch (RuntimeException unavailable) {
            finishConnection(false);
        }
    }

    private final Runnable connectionTimeout = () -> finishConnection(false);

    private void finishConnection(boolean success) {
        MAIN.removeCallbacks(connectionTimeout);
        connecting = false;
        List<Runnable> callbacks = new ArrayList<>(success ? onReady : onFailure);
        onReady.clear();
        onFailure.clear();
        for (Runnable callback : callbacks) callback.run();
    }

    static void refresh(Activity activity, Runnable changed) {
        if (BuildConfig.RETRO64_CLOSED_OFFLINE) return; // No Billing service query during this free closed test.
        if (PUBLIC_KEY.isEmpty()) return; // Unsigned preflight deliberately cannot sell.
        if (!PrivacyGate.canAccessPurchases(activity) || activity instanceof paulscode.android.mupen64plusae.game.GameActivity) return;
        onMain(() -> {
            if (!alive(activity)||!PrivacyGate.canAccessPurchases(activity)) return;
            PlayPremium billing = get(activity);
            long now=android.os.SystemClock.elapsedRealtime();
            if(now<billing.nextAutomaticQuery)return;
            billing.nextAutomaticQuery=now+60000L;
            invalidateFree(activity);
            billing.ready(() -> {if(PrivacyGate.canAccessPurchases(activity))billing.queryOwned(activity, changed, false);}, () -> {});
        });
    }

    static void show(Activity activity, Runnable changed) {
        onMain(() -> {
            if (!alive(activity)) return;
            if (BuildConfig.RETRO64_CLOSED_OFFLINE) {
                StudioUi.dialog(activity).setTitle("Retro64 Studio Premium")
                    .setMessage("Esta edição de teste é gratuita e sem anúncios. A compra Premium e a restauração estão temporariamente indisponíveis. Todos os recursos do emulador continuam acessíveis.")
                    .setPositiveButton("Fechar", null).show();return;
            }
            if (PUBLIC_KEY.isEmpty()) {
                StudioUi.dialog(activity).setTitle("Retro64 Studio Premium")
                        .setMessage("O pagamento pela Google Play estará disponível na versão oficial assinada.")
                        .setPositiveButton("Fechar", null).show();
                return;
            }
            if(!PrivacyGate.canAccessPurchases(activity)){
                StudioUi.dialog(activity).setTitle("Retro64 Studio Premium")
                    .setMessage(PremiumClient.active(activity)?"Premium ativo. Publicidade desativada.":"Compras e restauração exigem faixa etária adulta confirmada pela Google Play. O modo gratuito continua acessível.")
                    .setPositiveButton("Fechar",null).show();return;
            }
            PlayPremium billing = get(activity);
            boolean premium = PremiumClient.active(activity);
            StudioUi.dialog(activity).setTitle("Retro64 Studio Premium")
                    .setMessage(premium ? "Premium ativo. Publicidade desativada."
                            : "Desbloqueie a versão sem anúncios com um pagamento único pela Google Play. Sem assinatura mensal.")
                    .setNegativeButton("Fechar", null)
                    .setNeutralButton("Restaurar compra", (dialog, which) -> billing.ready(
                            () -> billing.queryOwned(activity, changed, true),
                            () -> notify(activity, "Google Play indisponível. Tente novamente.")))
                    .setPositiveButton(premium ? "OK" : "Ver preço e comprar", premium ? null :
                            (dialog, which) -> billing.ready(
                                    () -> billing.loadOffer(activity, changed),
                                    () -> notify(activity, "Google Play indisponível. Tente novamente.")))
                    .show();
        });
    }

    private void queryOwned(Activity activity, Runnable callback, boolean manual) {
        if(!PrivacyGate.canAccessPurchases(activity))return;
        invalidateFree(app);
        long epoch = ++queryEpoch;
        try {
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder()
                    .setProductType(BillingClient.ProductType.INAPP).build(), (result, purchases) ->
                    MAIN.post(() -> {
                        if (epoch != queryEpoch) return; // Do not overwrite a later purchase notification.
                        if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                            if (manual) notify(activity, "Não foi possível verificar a compra. Tente novamente.");
                            return; // Keep the last signed receipt while offline.
                        }
                        boolean before = active(app);
                        Purchase owned = firstValid(purchases);
                        boolean pending = hasPending(purchases);
                        boolean verifiedFree=false;
                        if (owned != null) {
                            if (grant(owned)) acknowledge(owned);
                        } else if(!hasProduct(purchases)){
                            // Only an authoritative OK response without the product can revoke
                            // a signed receipt and confirm free. Invalid/pending/null stays closed.
                            verifiedFree=receipt(app).edit().clear().commit()&&!active(app)&&PrivacyGate.canAccessPurchases(app);
                        }
                        if(verifiedFree)knownFreeUntil=android.os.SystemClock.elapsedRealtime()+60000L;
                        boolean after = active(app);
                        if(before != after||verifiedFree) PremiumClient.entitlementChanged(app);
                        if (before != after || manual||verifiedFree) changed(activity, callback);
                        if (manual) notify(activity, after ? "Premium restaurado — sem anúncios."
                                : pending ? "Pagamento pendente. Aguarde a confirmação."
                                : verifiedFree ? "Nenhuma compra Premium ativa nesta conta Google Play."
                                : "Não foi possível verificar a licença. Tente novamente.");
                    }));
        } catch (RuntimeException unavailable) {
            if (manual) notify(activity, "Google Play indisponível.");
        }
    }

    private Purchase firstValid(List<Purchase> purchases) {
        if (purchases != null) {
            for (Purchase purchase : purchases) if (valid(app, purchase)) return purchase;
        }
        return null;
    }

    private boolean hasPending(List<Purchase> purchases) {
        if (purchases == null) return false;
        for (Purchase p : purchases) {
            if (p!=null&&p.getProducts().contains(PRODUCT) && p.getPurchaseState() == Purchase.PurchaseState.PENDING) return true;
        }
        return false;
    }

    private boolean grant(Purchase purchase) {
        // Never consume: this is a lifetime entitlement. Save the signed receipt before acknowledgement.
        return valid(app, purchase) && receipt(app).edit()
                .putString("payload", purchase.getOriginalJson())
                .putString("signature", purchase.getSignature()).commit();
    }

    private void acknowledge(Purchase purchase) {
        if (purchase.isAcknowledged()) return;
        try {
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.getPurchaseToken()).build(), result -> {
                // On failure, the next foreground query retries the acknowledgement.
                // No token, user details or signed payload are logged.
            });
        } catch (RuntimeException unavailable) {
            // The next query will retry.
        }
    }

    private void loadOffer(Activity activity, Runnable changed) {
        if (!alive(activity)||!PrivacyGate.canAccessPurchases(activity)) return;
        if (PremiumClient.active(activity)) {
            notify(activity, "Premium já está ativo.");
            return;
        }
        try {
            QueryProductDetailsParams.Product product = QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(PRODUCT).setProductType(BillingClient.ProductType.INAPP).build();
            client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder()
                    .setProductList(Collections.singletonList(product)).build(), (result, details) ->
                    MAIN.post(() -> {
                        if (!alive(activity)||!PrivacyGate.canAccessPurchases(activity)) return;
                        if (result.getResponseCode() != BillingClient.BillingResponseCode.OK || details == null) {
                            notify(activity, "Não foi possível consultar o preço na Google Play.");
                            return;
                        }
                        ProductDetails selected = null;
                        for (ProductDetails candidate : details.getProductDetailsList()) {
                            if (PRODUCT.equals(candidate.getProductId())) { selected = candidate; break; }
                        }
                        if (selected == null) {
                            notify(activity, "Produto Premium ainda não está disponível na Google Play.");
                            return;
                        }
                        // Configure one backward-compatible BUY option (not rental) in Play Console.
                        ProductDetails.OneTimePurchaseOfferDetails offer = selected.getOneTimePurchaseOfferDetails();
                        if (offer == null) {
                            notify(activity, "Nenhuma oferta de compra única disponível.");
                            return;
                        }
                        ProductDetails chosen = selected;
                        StudioUi.dialog(activity).setTitle("Confirmar Premium")
                                .setMessage("Pagamento único: " + offer.getFormattedPrice()
                                        + "\nRemoção de anúncios. A confirmação e o pagamento são feitos pela Google Play."
                                        + (BuildConfig.RETRO64_MONETIZATION_QA?"\nQA privado: use somente conta de testador de licença. Na folha da Google Play, confirme que o pagamento é de teste; cancele se não for.":""))
                                .setNegativeButton("Cancelar", null)
                                .setPositiveButton("Continuar", (dialog, which) -> launch(activity, changed, chosen, offer))
                                .show();
                    }));
        } catch (RuntimeException unavailable) {
            notify(activity, "Google Play indisponível.");
        }
    }

    private void launch(Activity activity, Runnable changed, ProductDetails product,
                        ProductDetails.OneTimePurchaseOfferDetails offer) {
        if (!alive(activity) || !PrivacyGate.canAccessPurchases(activity) || PremiumClient.active(activity)) return;
        if (flowChanged != null) {
            notify(activity, "Uma compra já está em andamento.");
            return;
        }
        invalidateFree(app);
        flowActivity = new WeakReference<>(activity);
        flowChanged = changed;
        MAIN.postDelayed(flowTimeout, 120000);
        try {
            BillingFlowParams.ProductDetailsParams.Builder params = BillingFlowParams.ProductDetailsParams.newBuilder()
                    .setProductDetails(product);
            if (offer.getOfferToken() != null && !offer.getOfferToken().isEmpty()) params.setOfferToken(offer.getOfferToken());
            BillingResult result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(Collections.singletonList(params.build())).build());
            if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) purchaseUpdated(result, null);
        } catch (RuntimeException unavailable) {
            clearFlow();
            notify(activity, "Não foi possível abrir a confirmação da Google Play.");
        }
    }

    private void clearFlow() {
        MAIN.removeCallbacks(flowTimeout);
        flowActivity.clear();
        flowChanged = null;
    }

    private void purchaseUpdated(BillingResult result, List<Purchase> purchases) {
        invalidateFree(app);
        Activity activity = flowActivity.get();
        Runnable callback = flowChanged;
        clearFlow();
        int status = result.getResponseCode();
        if (status == BillingClient.BillingResponseCode.OK) {
            Purchase purchased = firstValid(purchases);
            if (purchased != null) {
                ++queryEpoch;
                if (grant(purchased)) {
                    acknowledge(purchased);
                    PremiumClient.entitlementChanged(app);
                    changed(activity, callback);
                    notify(activity, "Premium ativo — sem anúncios.");
                } else notify(activity, "Compra identificada, mas não foi possível salvar. Restaure a compra.");
            } else if (hasPending(purchases)) {
                notify(activity, "Pagamento pendente. O Premium será liberado após a confirmação.");
            } else notify(activity, "Não foi possível validar a compra. Use Restaurar compra.");
        } else if (status == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
            if (alive(activity)) ready(() -> queryOwned(activity, callback, true),
                    () -> notify(activity, "Não foi possível restaurar a compra."));
        } else if (status != BillingClient.BillingResponseCode.USER_CANCELED) {
            notify(activity, "Compra não concluída. Nenhuma licença foi alterada.");
        }
    }
}
