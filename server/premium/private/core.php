<?php
declare(strict_types=1);
const PRICE_CENTS = 500;
function db(array $cfg): PDO {
    // Sandbox uses a separate physical database; production cannot inherit test rows.
    $database=$cfg['database'];
    if(($cfg['live_mode']??false)!==true&&$database!==':memory:')$database.='.sandbox';
    $p = new PDO('sqlite:' . $database, null, null, [PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION,PDO::ATTR_DEFAULT_FETCH_MODE=>PDO::FETCH_ASSOC]);
    $p->exec('PRAGMA busy_timeout=5000; PRAGMA journal_mode=WAL; PRAGMA foreign_keys=ON');
    $p->exec('CREATE TABLE IF NOT EXISTS premium_accounts (id TEXT PRIMARY KEY, secret_hash TEXT UNIQUE NOT NULL, created INTEGER NOT NULL);
      CREATE TABLE IF NOT EXISTS premium_orders (id TEXT PRIMARY KEY, account TEXT NOT NULL REFERENCES premium_accounts(id), created INTEGER NOT NULL, expires INTEGER NOT NULL, checkout TEXT, state TEXT NOT NULL);
      CREATE TABLE IF NOT EXISTS premium_payments (id TEXT PRIMARY KEY, order_id TEXT NOT NULL REFERENCES premium_orders(id), state TEXT NOT NULL, updated INTEGER NOT NULL, live_mode INTEGER);
      CREATE INDEX IF NOT EXISTS premium_orders_account ON premium_orders(account);
      CREATE INDEX IF NOT EXISTS premium_payments_order ON premium_payments(order_id);
      CREATE TABLE IF NOT EXISTS premium_pix (txid TEXT PRIMARY KEY, account TEXT NOT NULL REFERENCES premium_accounts(id), created INTEGER NOT NULL, amount_cents INTEGER NOT NULL, state TEXT NOT NULL, end_to_end TEXT UNIQUE, verified_at INTEGER, key_used TEXT NOT NULL);
      CREATE INDEX IF NOT EXISTS premium_pix_account ON premium_pix(account);
      CREATE TABLE IF NOT EXISTS premium_limits (key TEXT PRIMARY KEY, window INTEGER NOT NULL, hits INTEGER NOT NULL)');
    // Older databases lack environment evidence. Reverify their payments before granting.
    $p->exec('BEGIN IMMEDIATE');
    try {
        $cols=$p->query('PRAGMA table_info(premium_payments)')->fetchAll();
        if(!in_array('live_mode',array_column($cols,'name'),true))$p->exec('ALTER TABLE premium_payments ADD COLUMN live_mode INTEGER');
        $p->exec('COMMIT');
    }catch(Throwable $e){$p->exec('ROLLBACK');throw $e;}
    return $p;
}
function query(PDO $db,string $sql,array $args=[]): PDOStatement {$s=$db->prepare($sql);$s->execute($args);return $s;}
function active(PDO $db,string $account): bool {
    if(pixActive($db,$account))return true;
    return (bool)query($db,"SELECT 1 FROM premium_payments p JOIN premium_orders o ON o.id=p.order_id WHERE o.account=? AND p.state='approved' AND p.live_mode=1 LIMIT 1",[$account])->fetchColumn();
}
function account(PDO $db,string $code,bool $create=false): ?string {
    if(!preg_match('/^[0-9a-f]{64}$/D',$code))return null;
    $hash=hash('sha256',$code);
    if($create)query($db,'INSERT OR IGNORE INTO premium_accounts VALUES(?,?,?)',[bin2hex(random_bytes(16)),$hash,time()]);
    $id=query($db,'SELECT id FROM premium_accounts WHERE secret_hash=?',[$hash])->fetchColumn();
    return $id===false?null:$id;
}
function allowed(PDO $db,string $key,int $max,int $seconds=60): bool {
    $window=intdiv(time(),$seconds);
    query($db,'INSERT INTO premium_limits VALUES(?,?,1) ON CONFLICT(key) DO UPDATE SET hits=CASE WHEN window=excluded.window THEN hits+1 ELSE 1 END, window=excluded.window',[$key,$window]);
    return (int)query($db,'SELECT hits FROM premium_limits WHERE key=?',[$key])->fetchColumn()<=$max;
}
function verifiedPayment(PDO $db,array $cfg,array $p): bool {
    $id=(string)($p['id']??'');$order=(string)($p['external_reference']??'');
    if(!preg_match('/^[0-9]+$/D',$id)||!preg_match('/^[0-9a-f]{32}$/D',$order))return false;
    if((string)($p['collector_id']??'')!==(string)$cfg['collector_id']||($p['currency_id']??'')!=='BRL'||(int)round((float)($p['transaction_amount']??0)*100)!==PRICE_CENTS||!isset($p['live_mode'])||$p['live_mode']!==(bool)$cfg['live_mode'])return false;
    if(!query($db,'SELECT 1 FROM premium_orders WHERE id=?',[$order])->fetchColumn())return false;
    $state=(string)($p['status']??'unknown');
    if((float)($p['transaction_amount_refunded']??0)>0)$state='refunded';
    if(!in_array($state,['approved','pending','in_process','rejected','cancelled','refunded','charged_back','authorized','in_mediation'],true))$state='unknown';
    $updated=strtotime((string)($p['date_last_updated']??''));if($updated===false)return false;
    $live=$p['live_mode']?1:0;
    $stmt=query($db,"INSERT INTO premium_payments(id,order_id,state,updated,live_mode) VALUES(?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET state=excluded.state,updated=excluded.updated,live_mode=excluded.live_mode WHERE order_id=excluded.order_id AND (live_mode IS NULL OR live_mode=excluded.live_mode) AND (live_mode IS NULL OR excluded.updated>updated OR (excluded.updated=updated AND excluded.state<>'approved'))",[$id,$order,$state,$updated,$live]);
    if($stmt->rowCount()>0&&$state==='approved')query($db,'UPDATE premium_orders SET state=? WHERE id=?',['paid',$order]);
    return true;
}
function mp(array $cfg,string $method,string $path,?array $body=null): array {
    $c=curl_init('https://api.mercadopago.com'.$path);
    $h=['Authorization: Bearer '.$cfg['mercadopago_access_token'],'Accept: application/json','Content-Type: application/json'];
    curl_setopt_array($c,[CURLOPT_CUSTOMREQUEST=>$method,CURLOPT_HTTPHEADER=>$h,CURLOPT_RETURNTRANSFER=>true,CURLOPT_TIMEOUT=>15,CURLOPT_CONNECTTIMEOUT=>5,CURLOPT_FOLLOWLOCATION=>false]);
    if($body!==null)curl_setopt($c,CURLOPT_POSTFIELDS,json_encode($body,JSON_THROW_ON_ERROR));
    $raw=curl_exec($c);$http=curl_getinfo($c,CURLINFO_RESPONSE_CODE);curl_close($c);
    if(!is_string($raw)||$http<200||$http>=300)throw new RuntimeException('provider_unavailable');
    $result=json_decode($raw,true,64,JSON_THROW_ON_ERROR);if(!is_array($result))throw new RuntimeException('provider_bad_response');return $result;
}
function checkoutUrl(string $url): bool {
    $u=parse_url($url);$host=strtolower($u['host']??'');
    return ($u['scheme']??'')==='https'&&!isset($u['user'])&&!isset($u['pass'])&&!isset($u['port'])&&($host==='mercadopago.com.br'||str_ends_with($host,'.mercadopago.com.br')||$host==='mercadopago.com'||str_ends_with($host,'.mercadopago.com'));
}
function validWebhook(array $cfg,string $id,string $signature,string $request): bool {
    if(!preg_match('/^[0-9]+$/D',$id)||!preg_match('/^[a-zA-Z0-9-]{1,150}$/D',$request))return false;
    $v=[];foreach(explode(',',$signature) as $part){$a=explode('=',trim($part),2);if(count($a)===2)$v[$a[0]]=$a[1];}
    $ts=$v['ts']??'';$sig=$v['v1']??'';if(!preg_match('/^\d{10,13}$/D',$ts)||!preg_match('/^[a-f0-9]{64}$/D',$sig))return false;
    $sec=strlen($ts)>10?(int)floor((int)$ts/1000):(int)$ts;if(abs(time()-$sec)>600)return false;
    $manifest="id:$id;request-id:$request;ts:$ts;";
    return hash_equals(hash_hmac('sha256',$manifest,$cfg['mercadopago_webhook_secret']),$sig);
}

// Static BR Code: initiation only. It is never evidence of a credit.
function pixReady(array $cfg): bool {
    return ($cfg['pix_enabled']??false)===true&&($cfg['live_mode']??false)===true&&
        ($cfg['pix_key']??'')==='atendimento@monetizabrasil.com.br'&&
        preg_match('/^[A-Z0-9 .-]{1,25}$/D',(string)($cfg['pix_merchant_name']??''))&&
        preg_match('/^[A-Z0-9 .-]{1,15}$/D',(string)($cfg['pix_merchant_city']??''));
}
function pixActive(PDO $db,string $account): bool {
    return (bool)query($db,"SELECT 1 FROM premium_pix WHERE account=? AND state='confirmed' LIMIT 1",[$account])->fetchColumn();
}
function pixTlv(string $id,string $v): string {
    if(strlen($v)>99)throw new InvalidArgumentException('pix_field_length');
    return $id.sprintf('%02d',strlen($v)).$v;
}
function pixCrc(string $data): string {
    $crc=0xffff;
    for($i=0;$i<strlen($data);$i++){ $crc^=ord($data[$i])<<8;for($b=0;$b<8;$b++)$crc=(($crc&0x8000)?(($crc<<1)^0x1021):($crc<<1))&0xffff;}
    return strtoupper(sprintf('%04x',$crc));
}
function pixCode(array $cfg,string $txid): string {
    if(!pixReady($cfg)||!preg_match('/^[A-Z0-9]{1,25}$/D',$txid))throw new InvalidArgumentException('pix_configuration');
    $payload=pixTlv('00','01').pixTlv('26',pixTlv('00','br.gov.bcb.pix').pixTlv('01',$cfg['pix_key'])).
      pixTlv('52','0000').pixTlv('53','986').pixTlv('54','5.00').pixTlv('58','BR').
      pixTlv('59',$cfg['pix_merchant_name']).pixTlv('60',$cfg['pix_merchant_city']).
      pixTlv('62',pixTlv('05',$txid)).'6304';
    return $payload.pixCrc($payload);
}
function hasUnsettledPayment(PDO $db,string $acct): bool {
    return (bool)query($db,"SELECT 1 FROM premium_payments p JOIN premium_orders o ON o.id=p.order_id WHERE o.account=? AND p.state IN ('pending','in_process','authorized','in_mediation','unknown') LIMIT 1",[$acct])->fetchColumn();
}
function pixPending(PDO $db,string $acct): ?array {
    $row=query($db,"SELECT * FROM premium_pix WHERE account=? AND state='pending' ORDER BY created DESC LIMIT 1",[$acct])->fetch();
    return $row===false?null:$row;
}
function pixOrder(PDO $db,array $cfg,string $acct): array {
    if(!pixReady($cfg))throw new RuntimeException('pix_not_configured');
    $db->exec('BEGIN IMMEDIATE');
    try {
        if(active($db,$acct)){$db->exec('COMMIT');return ['premium'=>true,'live_mode'=>true];}
        // Do not offer an alternative while a previously issued checkout can still be paid.
        if(hasUnsettledPayment($db,$acct)||query($db,"SELECT 1 FROM premium_orders WHERE account=? AND state IN ('creating','pending') AND expires>? LIMIT 1",[$acct,time()])->fetchColumn())throw new RuntimeException('checkout_pending');
        $row=pixPending($db,$acct);
        if(!$row){
            $txid='R64'.strtoupper(bin2hex(random_bytes(11)));
            query($db,"INSERT INTO premium_pix(txid,account,created,amount_cents,state,key_used) VALUES(?,?,?,?,?,?)",[$txid,$acct,time(),PRICE_CENTS,'pending',$cfg['pix_key']]);
        }else{$txid=$row['txid'];if($row['key_used']!==$cfg['pix_key'])throw new RuntimeException('pix_key_changed');}
        $code=pixCode($cfg,$txid);$db->exec('COMMIT');
        return ['pix_payload'=>$code,'pix_txid'=>$txid,'price_cents'=>PRICE_CENTS,'pix_key'=>$cfg['pix_key'],'state'=>'pending','live_mode'=>true];
    }catch(Throwable $e){$db->exec('ROLLBACK');throw $e;}
}
function confirmPix(PDO $db,array $cfg,string $txid,string $endToEnd,int $cents,string $creditedKey): bool {
    if(!pixReady($cfg)||$cents!==PRICE_CENTS||$creditedKey!==$cfg['pix_key']||!preg_match('/^E[A-Za-z0-9]{31}$/D',$endToEnd))return false;
    // Only the private CLI / a future authenticated bank integration may call this function.
    $db->exec('BEGIN IMMEDIATE');
    try {
        $row=query($db,'SELECT * FROM premium_pix WHERE txid=?',[$txid])->fetch();
        if(!$row||$row['key_used']!==$creditedKey||(int)$row['amount_cents']!==$cents||$row['state']!=='pending'){$db->exec('ROLLBACK');return false;}
        if(query($db,'SELECT 1 FROM premium_pix WHERE end_to_end=?',[$endToEnd])->fetchColumn()){$db->exec('ROLLBACK');return false;}
        query($db,"UPDATE premium_pix SET state='confirmed',end_to_end=?,verified_at=? WHERE txid=?",[$endToEnd,time(),$txid]);$db->exec('COMMIT');return true;
    }catch(Throwable $e){$db->exec('ROLLBACK');throw $e;}
}
