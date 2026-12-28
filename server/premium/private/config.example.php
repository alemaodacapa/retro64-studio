<?php
// Copy into ~/retro64-private/premium-v2-config.php, outside public_html (chmod 600).
// Do not commit the real values. In production, use the existing private MP credentials.
return [
    'enabled' => false,
    'live_mode' => false,
    'base_url' => 'https://fitowaylabs.com.br/retro64/api/premium/index.php',
    'mercadopago_access_token' => '',
    'mercadopago_webhook_secret' => '',
    'collector_id' => '',
    'database' => __DIR__ . '/premium-v2.sqlite',
];
