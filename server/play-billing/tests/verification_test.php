<?php
declare(strict_types=1);
require dirname(__DIR__) . '/GooglePlayVerifier.php';
use HubPlayer\PlayBilling\GooglePlayVerifier;

function check(bool $ok, string $name): void {
    if (!$ok) throw new RuntimeException('Failed: ' . $name);
    echo "PASS $name\n";
}
$key = openssl_pkey_new(['private_key_bits' => 2048, 'private_key_type' => OPENSSL_KEYTYPE_RSA]);
if ($key === false) throw new RuntimeException('test key generation');
$details = openssl_pkey_get_details($key);
$public = preg_replace('/-----[^-]+-----|\s+/', '', $details['key']);
$token = 'fake-token.abc/encoded';
$receipt = json_encode(['packageName'=>GooglePlayVerifier::PACKAGE, 'productId'=>GooglePlayVerifier::PRODUCT, 'purchaseToken'=>$token], JSON_THROW_ON_ERROR);
openssl_sign($receipt, $rawSignature, $key, OPENSSL_ALGO_SHA1);
$signature = base64_encode($rawSignature);
$good = [
    'purchaseStateContext'=>['purchaseState'=>'PURCHASED'],
    'purchaseCompletionTime'=>'2026-12-28T00:00:00Z',
    'acknowledgementState'=>'ACKNOWLEDGEMENT_STATE_PENDING',
    'productLineItem'=>[['productId'=>GooglePlayVerifier::PRODUCT, 'productOfferDetails'=>[
        'quantity'=>1,'refundableQuantity'=>1,'consumptionState'=>'CONSUMPTION_STATE_YET_TO_BE_CONSUMED'
    ]]]
];
$calls=0;
$result = $good;
$status=200;
$transport = function(string $url, string $oauth) use (&$calls,&$result,&$status,$token): array {
    ++$calls;
    if ($url !== 'https://androidpublisher.googleapis.com/androidpublisher/v3/applications/' . GooglePlayVerifier::PACKAGE . '/purchases/productsv2/tokens/' . rawurlencode($token)
        || $oauth !== 'fake.oauth-test') {
        throw new RuntimeException('unexpected endpoint or bearer');
    }
    return ['status'=>$status,'body'=>json_encode($result, JSON_THROW_ON_ERROR)];
};
$verifier = new GooglePlayVerifier($public, fn()=> 'fake.oauth-test', $transport);
check($verifier->verify($receipt,$signature) === ['state'=>'verified','acknowledgement_required'=>true,'test'=>false], 'valid purchase awaiting acknowledgement');
$result['acknowledgementState']='ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED';
check($verifier->verify($receipt,$signature)['acknowledgement_required']===false,'already acknowledged');
$before=$calls;
check($verifier->verify(str_replace('fake-token.abc','another-token',$receipt),$signature)['state']==='invalid_receipt' && $calls===$before,'altered token rejected without API lookup');
check($verifier->verify($receipt,'invalid')['state']==='invalid_receipt','malformed signature rejected');
$wrong=json_encode(['packageName'=>'br.com.other.app','productId'=>GooglePlayVerifier::PRODUCT,'purchaseToken'=>$token],JSON_THROW_ON_ERROR);
openssl_sign($wrong,$rawWrong,$key,OPENSSL_ALGO_SHA1);
check($verifier->verify($wrong,base64_encode($rawWrong))['state']==='invalid_receipt','wrong package rejected even with valid signature');
$wrong=json_encode(['packageName'=>GooglePlayVerifier::PACKAGE,'productId'=>'other','purchaseToken'=>$token],JSON_THROW_ON_ERROR);
openssl_sign($wrong,$rawWrong,$key,OPENSSL_ALGO_SHA1);
check($verifier->verify($wrong,base64_encode($rawWrong))['state']==='invalid_receipt','wrong product rejected even with valid signature');
$result=$good; $result['purchaseStateContext']['purchaseState']='PENDING';
check($verifier->verify($receipt,$signature)['state']==='pending','pending not granted');
$result=$good; $result['purchaseStateContext']['purchaseState']='CANCELLED';
check($verifier->verify($receipt,$signature)['state']==='not_owned','cancelled not granted');
$result=$good; $result['productLineItem'][0]['productOfferDetails']['refundableQuantity']=0;
check($verifier->verify($receipt,$signature)['state']==='not_owned','fully refunded not granted');
$result=$good; $result['productLineItem'][0]['productOfferDetails']['consumptionState']='CONSUMPTION_STATE_CONSUMED';
check($verifier->verify($receipt,$signature)['state']==='not_owned','consumed purchase not granted');
$result=$good; $result['productLineItem'][0]['productOfferDetails']['rentOfferDetails']=[];
check($verifier->verify($receipt,$signature)['state']==='not_owned','rental never grants lifetime premium');
$result=$good; $result['productLineItem'][0]['productOfferDetails']['quantity']=2;
check($verifier->verify($receipt,$signature)['state']==='unavailable','unexpected multi-quantity fails closed');
$result=$good; unset($result['productLineItem'][0]['productOfferDetails']['refundableQuantity']);
check($verifier->verify($receipt,$signature)['state']==='unavailable','incomplete response fails closed');
$result=$good; $result['testPurchaseContext']=['fopType'=>'TEST'];
check($verifier->verify($receipt,$signature)['state']==='test_purchase_not_allowed','test purchase not admitted into production');
$staging=new GooglePlayVerifier($public,fn()=> 'fake.oauth-test',$transport,true);
check($staging->verify($receipt,$signature)['state']==='verified' && $staging->verify($receipt,$signature)['test'],'explicit staging distinguishes test purchase');
$result=$good; $status=403;
check($verifier->verify($receipt,$signature)['state']==='unavailable','permission errors not interpreted as revocation');
$status=500;
check($verifier->verify($receipt,$signature)['state']==='unavailable','temporary backend failure does not grant');
$status=404;
check($verifier->verify($receipt,$signature)['state']==='not_owned','unknown purchase not granted');
$status=200;
$offline=new GooglePlayVerifier($public,fn()=>throw new RuntimeException('credentials unavailable'),$transport);
check($offline->verify($receipt,$signature)['state']==='unavailable','credential failure safe');
echo "All verifier tests passed; no actual Google request or payment.\n";
