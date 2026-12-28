<?php
declare(strict_types=1);
if(PHP_SAPI!=='cli'){http_response_code(404);exit;}
umask(0077);
$dir=__DIR__;
$cfg=require $dir.'/premium-v2-config.php';
require $dir.'/premium-v2-core.php';
$db=db($cfg);
$action=$argv[1]??'';
if($action==='pending'){
    foreach(query($db,"SELECT txid,created,amount_cents,key_used FROM premium_pix WHERE state='pending' ORDER BY created")->fetchAll() as $row)echo json_encode($row,JSON_UNESCAPED_SLASHES).PHP_EOL;
    exit;
}
if($action==='confirm'&&count($argv)===7&&$argv[6]==='BANK_CREDIT_VERIFIED'){
    // Check the REAL deposit and txid in the receiving bank before using this command.
    if(!ctype_digit($argv[4])||!confirmPix($db,$cfg,$argv[2],$argv[3],(int)$argv[4],$argv[5])){fwrite(STDERR,"Confirmation refused. Check transaction, amount, recipient and duplicate status.\n");exit(1);}
    echo "Confirmed after bank credit reconciliation.\n";exit;
}
if($action==='revoke'&&count($argv)===5&&$argv[4]==='BANK_REFUND_VERIFIED'){
    $n=query($db,"UPDATE premium_pix SET state='refunded' WHERE txid=? AND end_to_end=? AND state='confirmed'",[$argv[2],$argv[3]])->rowCount();
    echo $n===1?"Revoked.\n":"No confirmed match.\n";exit($n===1?0:1);
}
fwrite(STDERR,"Usage: pending | confirm TXID E2E CENTS KEY BANK_CREDIT_VERIFIED | revoke TXID E2E BANK_REFUND_VERIFIED\n");exit(1);
