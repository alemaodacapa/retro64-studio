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

$cfg+=['pix_enabled'=>true,'pix_key'=>'atendimento@monetizabrasil.com.br','pix_merchant_name'=>'TESTE','pix_merchant_city'=>'SAO PAULO'];
$acct=account($d,str_repeat('c',64),true);
$pix=pixOrder($d,$cfg,$acct);check($pix['price_cents']===500);check(!$pix['state']||$pix['state']==='pending');
check(!active($d,$acct));
check(pixOrder($d,$cfg,$acct)['pix_txid']===$pix['pix_txid']);
check(pixCrc('123456789')==='29B1');
check(substr($pix['pix_payload'],-4)===pixCrc(substr($pix['pix_payload'],0,-4)));
check(str_contains($pix['pix_payload'],'54045.00'));
$ref='E'.str_repeat('1',31);
check(!confirmPix($d,$cfg,$pix['pix_txid'],$ref,499,$cfg['pix_key']));
check(!confirmPix($d,$cfg,$pix['pix_txid'],$ref,500,'wrong@example.com'));
check(!active($d,$acct));
check(confirmPix($d,$cfg,$pix['pix_txid'],$ref,500,$cfg['pix_key']));
check(active($d,$acct));
$b=account($d,str_repeat('e',64),true);
$second=pixOrder($d,$cfg,$b);check(!confirmPix($d,$cfg,$second['pix_txid'],$ref,500,$cfg['pix_key']));
check(!active($d,$b));
query($d,"UPDATE premium_pix SET state='refunded' WHERE txid=?",[$pix['pix_txid']]);check(!active($d,$acct));
check(!pixReady(array_replace($cfg,['live_mode'=>false])));
echo "PASS: Pix BR Code, CRC, pending, verified credit, duplicate, refund
";
