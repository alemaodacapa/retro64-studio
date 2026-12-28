<?php
declare(strict_types=1);
const PRICE_CENTS = 500;
function db(array $cfg): PDO {
    $p = new PDO('sqlite:' . $cfg['database'], null, null, [PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION,PDO::ATTR_DEFAULT_FETCH_MODE=>PDO::FETCH_ASSOC]);
    $p->exec('PRAGMA busy_timeout=5000; PRAGMA journal_mode=WAL; PRAGMA foreign_keys=ON');
    $p->exec('CREATE TABLE IF NOT EXISTS premium_accounts (id TEXT PRIMARY KEY, secret_hash TEXT UNIQUE NOT NULL, created INTEGER NOT NULL);
      CREATE TABLE IF NOT EXISTS premium_orders (id TEXT PRIMARY KEY, account TEXT NOT NULL REFERENCES premium_accounts(id), created INTEGER NOT NULL, expires INTEGER NOT NULL, checkout TEXT, state TEXT NOT NULL);
      CREATE TABLE IF NOT EXISTS premium_payments (id TEXT PRIMARY KEY, order_id TEXT NOT NULL REFERENCES premium_orders(id), state TEXT NOT NULL, updated INTEGER NOT NULL);
      CREATE INDEX IF NOT EXISTS premium_orders_account ON premium_orders(account);
      CREATE INDEX IF NOT EXISTS premium_payments_order ON premium_payments(order_id);
      CREATE TABLE IF NOT EXISTS premium_limits (key TEXT PRIMARY KEY, window INTEGER NOT NULL, hits INTEGER NOT NULL)');
    return $p;
}
function query(PDO $db,string $sql,array $args=[]): PDOStatement {$s=$db->prepare($sql);$s->execute($args);return $s;}
function active(PDO $db,string $account): bool {
    return (bool)query($db,"SELECT 1 FROM premium_payments p JOIN premium_orders o ON o.id=p.order_id WHERE o.account=? AND p.state='approved' LIMIT 1",[$account])->fetchColumn();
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
    query($db,'INSERT INTO premium_payments VALUES(?,?,?,?) ON CONFLICT(id) DO UPDATE SET state=excluded.state,updated=excluded.updated WHERE order_id=excluded.order_id AND (excluded.updated>updated OR (excluded.updated=updated AND excluded.state<>\'approved\'))',[$id,$order,$state,$updated]);
    if($state==='approved')query($db,'UPDATE premium_orders SET state=? WHERE id=?',['paid',$order]);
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
