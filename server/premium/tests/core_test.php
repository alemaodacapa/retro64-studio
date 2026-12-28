<?php
require __DIR__.'/../private/core.php';
$cfg=['database'=>':memory:','collector_id'=>'123','live_mode'=>true,'mercadopago_webhook_secret'=>'fake-key'];
$d=db($cfg);$a=account($d,str_repeat('a',64),true);$o=str_repeat('b',32);
query($d,'INSERT INTO premium_orders VALUES(?,?,?,?,?,?)',[$o,$a,time(),time()+60,null,'pending']);
function check($x){if(!$x)throw new RuntimeException('assert failed');}
$p=['id'=>'12','external_reference'=>$o,'collector_id'=>'123','currency_id'=>'BRL','transaction_amount'=>5.00,'status'=>'approved','live_mode'=>true,'date_last_updated'=>'2026-12-27T20:00:00Z'];
check(!verifiedPayment($d,$cfg,array_replace($p,['transaction_amount'=>0.01])));
check(!verifiedPayment($d,$cfg,array_replace($p,['collector_id'=>'99'])));
check(!verifiedPayment($d,$cfg,array_replace($p,['live_mode'=>false])));
check(verifiedPayment($d,$cfg,$p));check(active($d,$a));
check(verifiedPayment($d,$cfg,array_replace($p,['status'=>'refunded','date_last_updated'=>'2026-12-27T21:00:00Z'])));check(!active($d,$a));
verifiedPayment($d,$cfg,$p);check(!active($d,$a));
check(account($d,str_repeat('a',64))===$a);
check(!checkoutUrl('https://mercadopago.com.br.evil.test/pay'));check(checkoutUrl('https://www.mercadopago.com.br/checkout/v1'));
$ts=(string)time();$sig=hash_hmac('sha256',"id:12;request-id:abc;ts:$ts;",'fake-key');check(validWebhook($cfg,'12',"ts=$ts,v1=$sig",'abc'));check(!validWebhook($cfg,'13',"ts=$ts,v1=$sig",'abc'));
echo "PASS: amount, collector, environment, refund, replay, restore, URL, webhook\n";
