<?php
declare(strict_types=1);

namespace HubPlayer\PlayBilling;

use Closure;
use Throwable;

/**
 * A read-only, fail-closed verification component. The consuming backend must
 * authenticate the customer and persist the entitlement before acknowledging.
 * No customer token or receipt is logged, returned, consumed, or acknowledged.
 */
final class GooglePlayVerifier
{
    public const PACKAGE = 'br.com.hubplayer.retro64studio';
    public const PRODUCT = 'retro64_premium_lifetime';
    private const API = 'https://androidpublisher.googleapis.com/androidpublisher/v3/applications/';

    /** @param Closure():string $accessToken Obtains a scoped server OAuth token.
     *  @param Closure(string,string):array{status:int,body:string} $get HTTP GET transport. */
    public function __construct(
        private readonly string $publicKey,
        private readonly Closure $accessToken,
        private readonly Closure $get,
        private readonly bool $testEnvironment = false
    ) {}

    /** @return array{state:string,acknowledgement_required:bool,test:bool} */
    private static function decision(string $state, bool $ack = false, bool $test = false): array
    {
        return ['state' => $state, 'acknowledgement_required' => $ack, 'test' => $test];
    }

    /** Verify the signed payload plus authoritative Google status. Result is not a license by itself. */
    public function verify(string $payload, string $signature): array
    {
        if (strlen($payload) > 32768 || strlen($signature) > 8192 || strlen($this->publicKey) > 8192) {
            return self::decision('invalid_receipt');
        }
        $token = $this->signedToken($payload, $signature);
        if ($token === null) {
            return self::decision('invalid_receipt');
        }
        try {
            $oauthToken = ($this->accessToken)();
            if (!is_string($oauthToken) || !preg_match('/\A[A-Za-z0-9._~+\/=-]{1,4096}\z/D', $oauthToken)) {
                return self::decision('unavailable');
            }
            $url = self::API . self::PACKAGE . '/purchases/productsv2/tokens/' . rawurlencode($token);
            $response = ($this->get)($url, $oauthToken);
            if (!is_array($response) || !is_int($response['status'] ?? null)) {
                return self::decision('unavailable');
            }
            $status = $response['status'];
            if (in_array($status, [404, 410], true)) {
                return self::decision('not_owned');
            }
            if ($status !== 200 || !is_string($response['body'] ?? null) || strlen($response['body']) > 65536) {
                return self::decision('unavailable');
            }
            $purchase = json_decode($response['body'], true, 32, JSON_THROW_ON_ERROR);
            if (!is_array($purchase)) {
                return self::decision('unavailable');
            }
            return $this->evaluate($purchase);
        } catch (Throwable) {
            // Never propagate a transport exception that may contain a token or endpoint.
            return self::decision('unavailable');
        }
    }

    private function signedToken(string $payload, string $signature): ?string
    {
        try {
            $keyBytes = base64_decode($this->publicKey, true);
            $sigBytes = base64_decode($signature, true);
            if ($keyBytes === false || $keyBytes === '' || $sigBytes === false || $sigBytes === '') {
                return null;
            }
            $pem = "-----BEGIN PUBLIC KEY-----\n" . chunk_split(base64_encode($keyBytes), 64, "\n") . "-----END PUBLIC KEY-----\n";
            $key = @openssl_pkey_get_public($pem);
            if ($key === false || @openssl_verify($payload, $sigBytes, $key, OPENSSL_ALGO_SHA1) !== 1) {
                return null;
            }
            $data = json_decode($payload, true, 32, JSON_THROW_ON_ERROR);
            if (!is_array($data) || ($data['packageName'] ?? null) !== self::PACKAGE) {
                return null;
            }
            $products = $data['productIds'] ?? (isset($data['productId']) ? [$data['productId']] : []);
            if ($products !== [self::PRODUCT] || (isset($data['productId']) && $data['productId'] !== self::PRODUCT)) {
                return null;
            }
            $token = $data['purchaseToken'] ?? $data['token'] ?? null;
            if (!is_string($token) || !preg_match('/\A[\x21-\x7E]{1,4096}\z/D', $token)) {
                return null;
            }
            if (isset($data['purchaseToken'], $data['token']) && $data['purchaseToken'] !== $data['token']) {
                return null;
            }
            return $token;
        } catch (Throwable) {
            return null;
        }
    }

    private function evaluate(array $purchase): array
    {
        $test = array_key_exists('testPurchaseContext', $purchase);
        if ($test && !$this->testEnvironment) {
            return self::decision('test_purchase_not_allowed', false, true);
        }
        $context = $purchase['purchaseStateContext'] ?? null;
        $state = is_array($context) ? ($context['purchaseState'] ?? null) : null;
        if ($state === 'PENDING') return self::decision('pending', false, $test);
        if ($state === 'CANCELLED') return self::decision('not_owned', false, $test);
        if ($state !== 'PURCHASED') return self::decision('unavailable', false, $test);
        $items = $purchase['productLineItem'] ?? null;
        if (!is_array($items) || !array_is_list($items) || count($items) !== 1 || !is_array($items[0])) {
            return self::decision('unavailable', false, $test);
        }
        $item = $items[0];
        if (($item['productId'] ?? null) !== self::PRODUCT) {
            return self::decision('not_owned', false, $test);
        }
        $offer = $item['productOfferDetails'] ?? null;
        if (!is_array($offer)) return self::decision('unavailable', false, $test);
        if (array_key_exists('rentOfferDetails', $offer) || array_key_exists('preorderOfferDetails', $offer)) {
            return self::decision('not_owned', false, $test);
        }
        if (($offer['consumptionState'] ?? null) === 'CONSUMPTION_STATE_CONSUMED' || ($offer['refundableQuantity'] ?? null) === 0) {
            return self::decision('not_owned', false, $test);
        }
        if (($offer['quantity'] ?? null) !== 1 || ($offer['refundableQuantity'] ?? null) !== 1
            || ($offer['consumptionState'] ?? null) !== 'CONSUMPTION_STATE_YET_TO_BE_CONSUMED') {
            // No grant for an incomplete, unknown, or multi-quantity response.
            return self::decision('unavailable', false, $test);
        }
        if (!is_string($purchase['purchaseCompletionTime'] ?? null) || $purchase['purchaseCompletionTime'] === '') {
            return self::decision('unavailable', false, $test);
        }
        return match ($purchase['acknowledgementState'] ?? null) {
            'ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED' => self::decision('verified', false, $test),
            'ACKNOWLEDGEMENT_STATE_PENDING' => self::decision('verified', true, $test),
            default => self::decision('unavailable', false, $test)
        };
    }

    /** Transport can be passed to the constructor as GooglePlayVerifier::httpsGet(...). */
    public static function httpsGet(string $url, string $accessToken): array
    {
        // The caller constructs a fixed, URL-encoded path; never accept arbitrary origins.
        $expected = self::API . self::PACKAGE . '/purchases/productsv2/tokens/';
        if (!str_starts_with($url, $expected) || !preg_match('/\A[A-Za-z0-9._~+\/=-]{1,4096}\z/D', $accessToken)) {
            return ['status' => 0, 'body' => ''];
        }
        $curl = curl_init($url);
        if ($curl === false) return ['status' => 0, 'body' => ''];
        $body = '';
        try {
            curl_setopt_array($curl, [
                CURLOPT_HTTPGET => true,
                CURLOPT_FOLLOWLOCATION => false,
                CURLOPT_PROTOCOLS => CURLPROTO_HTTPS,
                CURLOPT_SSL_VERIFYPEER => true,
                CURLOPT_SSL_VERIFYHOST => 2,
                CURLOPT_CONNECTTIMEOUT => 5,
                CURLOPT_TIMEOUT => 12,
                CURLOPT_HTTPHEADER => ['Authorization: Bearer ' . $accessToken, 'Accept: application/json'],
                CURLOPT_WRITEFUNCTION => static function ($handle, string $chunk) use (&$body): int {
                    if (strlen($body) + strlen($chunk) > 65536) return 0;
                    $body .= $chunk;
                    return strlen($chunk);
                },
            ]);
            if (curl_exec($curl) === false) return ['status' => 0, 'body' => ''];
            return ['status' => (int)curl_getinfo($curl, CURLINFO_HTTP_CODE), 'body' => $body];
        } finally {
            curl_close($curl);
        }
    }
}
