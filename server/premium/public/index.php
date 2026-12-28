<?php
declare(strict_types=1);
ini_set('display_errors','0');umask(0077);
header('Content-Type: application/json; charset=utf-8');header('Cache-Control: no-store');header('X-Content-Type-Options: nosniff');
function reply(int $http,array $data): never {http_response_code($http);echo json_encode($data,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES);exit;}
try {
    // Hostinger: private files remain outside public_html. Override via server env if needed.
    $private=getenv('RETRO64_PREMIUM_PRIVATE')?:'/home/u714995013/retro64-private';
    $cfg=require $private.'/premium-v2-config.php';require $private.'/premium-v2-core.php';
    $action=(string)($_GET['action']??'status');
    $ready=($cfg['enabled']??false)===true&&!empty($cfg['mercadopago_access_token'])&&!empty($cfg['mercadopago_webhook_secret'])&&preg_match('/^[0-9]+$/D',(string)($cfg['collector_id']??''))&&str_starts_with($cfg['base_url']??'','https://');
    if($action==='health')reply(200,['ok'=>true,'checkout_available'=>(bool)$ready,'pix_available'=>pixReady($cfg),'price_cents'=>PRICE_CENTS,'live_mode'=>(bool)($cfg['live_mode']??false)]);
    if($action==='return'){header('Content-Type: text/html; charset=utf-8');echo '<!doctype html><meta name="viewport" content="width=device-width"><h2>Retro64 Studio</h2><p>Volte ao aplicativo e toque em verificar pagamento. A licença só é ativada após confirmação do Mercado Pago.</p>';exit;}
    if($action!=='status'&&!$ready&&!pixReady($cfg))reply(503,['error'=>'checkout_not_configured']);
    if(($_SERVER['REQUEST_METHOD']??'')!=='POST')reply(405,['error'=>'method']);
    $db=db($cfg);
    $ip=hash('sha256',(string)($_SERVER['REMOTE_ADDR']??'unknown'));
    if(!allowed($db,'ip:'.$ip,90))reply(429,['error'=>'rate_limit']);
    if($action==='webhook'){
        if(!$ready)reply(503,['error'=>'provider_unavailable']);
        $id=(string)($_GET['data_id']??'');
        if(!validWebhook($cfg,$id,$_SERVER['HTTP_X_SIGNATURE']??'',$_SERVER['HTTP_X_REQUEST_ID']??''))reply(401,['error'=>'signature']);
        $p=mp($cfg,'GET','/v1/payments/'.rawurlencode($id));verifiedPayment($db,$cfg,$p);reply(200,['ok'=>true]);
    }
    $bearer=$_SERVER['HTTP_AUTHORIZATION']??'';if(!preg_match('/^Bearer ([a-f0-9]{64})$/D',$bearer,$m))reply(401,['error'=>'auth']);
    $acct=account($db,$m[1],in_array($action,['checkout','pix'],true));if(!$acct)reply(200,['premium'=>false,'known'=>false]);
    if(!allowed($db,'acct:'.$acct,20))reply(429,['error'=>'rate_limit']);
    if($action==='status'){
        if(pixActive($db,$acct))reply(200,['premium'=>true,'known'=>true,'live_mode'=>true,'payment_method'=>'pix']);
        if(!$ready){
            if(query($db,"SELECT 1 FROM premium_orders WHERE account=? AND state<>'failed' LIMIT 1",[$acct])->fetchColumn())reply(503,['error'=>'provider_unavailable']);
            reply(200,['premium'=>false,'known'=>true,'live_mode'=>(bool)$cfg['live_mode'],'pix_pending'=>pixPending($db,$acct)!==null]);
        }
        // Refresh known payments (includes refunds), plus pending purchases via external_reference.
        $rows=query($db,'SELECT id FROM premium_orders WHERE account=? ORDER BY created DESC LIMIT 20',[$acct])->fetchAll();
        foreach($rows as $row){
            $payments=query($db,'SELECT id FROM premium_payments WHERE order_id=? LIMIT 10',[$row['id']])->fetchAll();
            if($payments){foreach($payments as $p)verifiedPayment($db,$cfg,mp($cfg,'GET','/v1/payments/'.rawurlencode($p['id'])));}
            {$r=mp($cfg,'GET','/v1/payments/search?external_reference='.rawurlencode($row['id']).'&limit=10');foreach($r['results']??[] as $p){if(isset($p['id'])&&!in_array((string)$p['id'],array_column($payments,'id'),true))verifiedPayment($db,$cfg,mp($cfg,'GET','/v1/payments/'.rawurlencode((string)$p['id'])));}}
        }
        reply(200,['premium'=>active($db,$acct),'known'=>true,'live_mode'=>(bool)$cfg['live_mode']]);
    }
    if($action==='pix'){if(!pixReady($cfg))reply(503,['error'=>'pix_not_configured']);try{reply(200,pixOrder($db,$cfg,$acct));}catch(RuntimeException $e){reply(409,['error'=>'pix_unavailable_or_checkout_pending']);}}
    if($action!=='checkout')reply(404,['error'=>'action']);
    if(pixPending($db,$acct)!==null&&pixReady($cfg))reply(200,pixOrder($db,$cfg,$acct));
    if(!$ready){if(pixReady($cfg))reply(200,pixOrder($db,$cfg,$acct));reply(503,['error'=>'checkout_not_configured']);}
    $db->exec('BEGIN IMMEDIATE');
    try {
        if(active($db,$acct)){$db->exec('COMMIT');reply(200,['premium'=>true,'live_mode'=>(bool)$cfg['live_mode']]);}
        if(pixPending($db,$acct)!==null){$db->exec('COMMIT');reply(200,pixOrder($db,$cfg,$acct));}
        $existing=query($db,"SELECT * FROM premium_orders WHERE account=? AND expires>? AND state IN ('creating','pending') ORDER BY created DESC LIMIT 1",[$acct,time()])->fetch();
        if($existing){$db->exec('COMMIT');if($existing['checkout']&&checkoutUrl($existing['checkout']))reply(200,['checkout_url'=>$existing['checkout'],'live_mode'=>(bool)$cfg['live_mode']]);reply(409,['error'=>'checkout_is_being_created']);}
        if(hasUnsettledPayment($db,$acct)){$db->exec('COMMIT');reply(409,['error'=>'payment_pending']);}
        $id=bin2hex(random_bytes(16));$now=time();$expires=$now+1800;
        query($db,'INSERT INTO premium_orders VALUES(?,?,?,?,?,?)',[$id,$acct,$now,$expires,null,'creating']);$db->exec('COMMIT');
    }catch(Throwable $e){$db->exec('ROLLBACK');throw $e;}
    $base=$cfg['base_url'];
    try {$pref=mp($cfg,'POST','/checkout/preferences',[
        'items'=>[['id'=>'retro64-premium-lifetime','title'=>'Retro64 Studio Premium - licença vitalícia sem anúncios','quantity'=>1,'currency_id'=>'BRL','unit_price'=>5.00]],
        'external_reference'=>$id,'notification_url'=>$base.'?action=webhook',
        'back_urls'=>['success'=>$base.'?action=return','pending'=>$base.'?action=return','failure'=>$base.'?action=return'],
        'expires'=>true,'expiration_date_from'=>gmdate('Y-m-d\\TH:i:s.000\\Z',$now),'expiration_date_to'=>gmdate('Y-m-d\\TH:i:s.000\\Z',$expires),
        'payment_methods'=>['installments'=>1],'auto_return'=>'approved',
    ]);
    $url=(string)($pref[$cfg['live_mode']?'init_point':'sandbox_init_point']??'');if(!checkoutUrl($url))throw new RuntimeException('checkout_url');
    query($db,"UPDATE premium_orders SET checkout=?,state='pending' WHERE id=? AND state='creating'",[$url,$id]);
    reply(200,['checkout_url'=>$url,'live_mode'=>(bool)$cfg['live_mode']]);
    } catch(Throwable $providerError){query($db,"UPDATE premium_orders SET state='failed' WHERE id=? AND checkout IS NULL",[$id]);if(pixReady($cfg))reply(200,pixOrder($db,$cfg,$acct));throw $providerError;}
}catch(Throwable $e){error_log('Retro64 Premium request failed: '.get_class($e));reply(503,['error'=>'service_unavailable']);}
