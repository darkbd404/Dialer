<?php
declare(strict_types=1);

/**
 * Salam Caller • Live SIP Account Balance API
 *
 * Supported Browser / App URL formats:
 *   1) Colon format:
 *      https://www.salam.whf.bz/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}
 *   2) Standard query format:
 *      https://www.salam.whf.bz/sip_api/api.php?domain={domain}&user={user}&port={port}&pass={pass}
 *   3) Add :format:html (or &format=html) to view a styled browser card instead of raw JSON.
 */

header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: GET, POST, OPTIONS');
header('Access-Control-Allow-Headers: Content-Type, Authorization');
header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') === 'OPTIONS') {
    http_response_code(204);
    exit;
}

/**
 * Parses colon-separated query strings like:
 * ?domain:{domain}:user:{user}:port:{port}:pass:{pass}
 * while safely preserving special characters (@, !, #, +, :) inside passwords.
 */
function get_developer_info(): array
{
    return [
        'name'     => '👤ABDUS•SALAM',
        'phone'    => '✆ 09696590864',
        'telegram' => '🛡️ https://t.me/Salam230864',
        'email'    => '📧 ict.division@salam.whf.bz',
        'gmail'    => '📧 salam230864@gmail.com',
    ];
}

function parse_sip_request_params(): array
{
    $params = [
        'domain' => '',
        'user'   => '',
        'port'   => 5060,
        'pass'   => '',
        'format' => 'json',
    ];

    $rawQuery = (string)($_SERVER['QUERY_STRING'] ?? '');
    if ($rawQuery !== '') {
        $decoded = rawurldecode($rawQuery);
        $pattern = '/(?:^|:)(domain|host|server|user|username|port|pass|password|format):(.*?)(?=:(?:domain|host|server|user|username|port|pass|password|format):|$)/i';
        if (preg_match_all($pattern, $decoded, $matches, PREG_SET_ORDER)) {
            foreach ($matches as $m) {
                $key = strtolower($m[1]);
                $val = $m[2];
                if ($key === 'domain' || $key === 'host' || $key === 'server') {
                    $params['domain'] = trim($val);
                } elseif ($key === 'user' || $key === 'username') {
                    $params['user'] = trim($val);
                } elseif ($key === 'port') {
                    $p = (int)$val;
                    if ($p >= 1 && $p <= 65535) {
                        $params['port'] = $p;
                    }
                } elseif ($key === 'pass' || $key === 'password') {
                    $params['pass'] = $val;
                } elseif ($key === 'format') {
                    $params['format'] = strtolower(trim($val)) === 'html' ? 'html' : 'json';
                }
            }
        }
    }

    // Standard GET query fallback (?domain=...&user=...&port=...&pass=...)
    foreach (['domain', 'host', 'server'] as $k) {
        if ($params['domain'] === '' && isset($_GET[$k])) {
            $params['domain'] = trim((string)$_GET[$k]);
        }
    }
    foreach (['user', 'username'] as $k) {
        if ($params['user'] === '' && isset($_GET[$k])) {
            $params['user'] = trim((string)$_GET[$k]);
        }
    }
    if (isset($_GET['port'])) {
        $p = (int)$_GET['port'];
        if ($p >= 1 && $p <= 65535) {
            $params['port'] = $p;
        }
    }
    foreach (['pass', 'password'] as $k) {
        if ($params['pass'] === '' && isset($_GET[$k])) {
            $params['pass'] = (string)$_GET[$k];
        }
    }
    if (isset($_GET['format']) && strtolower(trim((string)$_GET['format'])) === 'html') {
        $params['format'] = 'html';
    }

    // POST JSON / form fallback
    if (($_SERVER['REQUEST_METHOD'] ?? 'GET') === 'POST') {
        $rawBody = file_get_contents('php://input');
        $postData = [];
        if (is_string($rawBody) && trim($rawBody) !== '') {
            $json = json_decode($rawBody, true);
            if (is_array($json)) {
                $postData = $json;
            }
        }
        if (empty($postData)) {
            $postData = $_POST;
        }
        if ($params['domain'] === '' && !empty($postData['domain'])) {
            $params['domain'] = trim((string)$postData['domain']);
        }
        if ($params['user'] === '' && !empty($postData['user'])) {
            $params['user'] = trim((string)$postData['user']);
        }
        if ($params['user'] === '' && !empty($postData['username'])) {
            $params['user'] = trim((string)$postData['username']);
        }
        if (!empty($postData['port'])) {
            $p = (int)$postData['port'];
            if ($p >= 1 && $p <= 65535) {
                $params['port'] = $p;
            }
        }
        if ($params['pass'] === '' && isset($postData['pass'])) {
            $params['pass'] = (string)$postData['pass'];
        }
        if ($params['pass'] === '' && isset($postData['password'])) {
            $params['pass'] = (string)$postData['password'];
        }
    }

    return $params;
}

/**
 * Validates domain/IP and blocks private/loopback targets (SSRF guard).
 */
function sanitize_public_host(string $raw): string
{
    $host = trim($raw);
    $host = preg_replace('#^(https?|sip|sips)://#i', '', $host);
    $host = explode('/', $host)[0];
    $host = explode(':', $host)[0];
    $host = trim($host);

    if ($host === '' || strlen($host) > 253) {
        return '';
    }

    $isIp = filter_var($host, FILTER_VALIDATE_IP) !== false;
    $isDomain = preg_match('/^(?:[a-zA-Z0-9-]{1,63}\.)+[a-zA-Z]{2,63}$/', $host) === 1;
    if (!$isIp && !$isDomain) {
        return '';
    }

    $resolvedIp = $isIp ? $host : gethostbyname($host);
    if (filter_var($resolvedIp, FILTER_VALIDATE_IP, FILTER_FLAG_NO_PRIV_RANGE | FILTER_FLAG_NO_RES_RANGE) === false) {
        return '';
    }

    return strtolower($host);
}

/**
 * HTTP request helper using cURL.
 */
function http_request(string $method, string $url, ?array $jsonBody = null, array $extraHeaders = []): array
{
    if (!function_exists('curl_init')) {
        return ['ok' => false, 'code' => 0, 'body' => '', 'error' => 'cURL extension missing on server'];
    }

    $headers = array_merge([
        'Accept: application/json, text/plain, */*',
        'User-Agent: SalamCaller-BalanceAPI/2.0',
    ], $extraHeaders);

    $ch = curl_init($url);
    $opts = [
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_CONNECTTIMEOUT => 8,
        CURLOPT_TIMEOUT        => 12,
        CURLOPT_FOLLOWLOCATION => false,
        CURLOPT_SSL_VERIFYPEER => true,
        CURLOPT_SSL_VERIFYHOST => 2,
    ];

    if (strtoupper($method) === 'POST') {
        $opts[CURLOPT_POST] = true;
        $payload = json_encode($jsonBody ?? [], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
        $opts[CURLOPT_POSTFIELDS] = $payload ?: '{}';
        $headers[] = 'Content-Type: application/json';
    }

    $opts[CURLOPT_HTTPHEADER] = $headers;
    curl_setopt_array($ch, $opts);

    $body = curl_exec($ch);
    $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
    $err  = curl_error($ch);
    curl_close($ch);

    return [
        'ok'    => is_string($body) && $code >= 200 && $code < 300,
        'code'  => $code,
        'body'  => is_string($body) ? $body : '',
        'error' => $err,
    ];
}

/**
 * Recursively extracts balance, currency, and auth token from VoIP JSON responses.
 */
function extract_balance_info($node, int $depth = 0): array
{
    if (!is_array($node) || $depth > 5) {
        return ['balance' => null, 'currency' => '', 'token' => null, 'message' => null];
    }

    $balanceKeys  = ['balance_text', 'balance', 'credit', 'remaining_credit', 'user_balance', 'amount', 'points', 'money', 'wallet', 'cash'];
    $currencyKeys = ['currency', 'currency_code', 'unit', 'symbol'];
    $tokenKeys    = ['token', 'access_token', 'jwt', 'auth_token'];
    $messageKeys  = ['message', 'error', 'msg', 'detail'];

    $balance  = null;
    $currency = '';
    $token    = null;
    $message  = null;

    foreach ($balanceKeys as $k) {
        if (array_key_exists($k, $node) && $node[$k] !== null && !is_array($node[$k])) {
            $val = trim((string)$node[$k]);
            if ($val !== '') {
                $balance = $val;
                break;
            }
        }
    }
    foreach ($currencyKeys as $k) {
        if (array_key_exists($k, $node) && $node[$k] !== null && !is_array($node[$k])) {
            $val = trim((string)$node[$k]);
            if ($val !== '') {
                $currency = $val;
                break;
            }
        }
    }
    foreach ($tokenKeys as $k) {
        if (array_key_exists($k, $node) && is_string($node[$k]) && trim($node[$k]) !== '') {
            $token = trim($node[$k]);
            break;
        }
    }
    foreach ($messageKeys as $k) {
        if (array_key_exists($k, $node) && is_string($node[$k]) && trim($node[$k]) !== '') {
            $message = trim($node[$k]);
            break;
        }
    }

    if ($balance === null || $currency === '' || $token === null) {
        foreach (['data', 'client', 'user', 'account', 'wallet', 'result', 'info'] as $subKey) {
            if (!empty($node[$subKey]) && is_array($node[$subKey])) {
                $sub = extract_balance_info($node[$subKey], $depth + 1);
                if ($balance === null && $sub['balance'] !== null) {
                    $balance = $sub['balance'];
                }
                if ($currency === '' && $sub['currency'] !== '') {
                    $currency = $sub['currency'];
                }
                if ($token === null && $sub['token'] !== null) {
                    $token = $sub['token'];
                }
                if ($message === null && $sub['message'] !== null) {
                    $message = $sub['message'];
                }
            }
        }
    }

    return [
        'balance'  => $balance,
        'currency' => $currency,
        'token'    => $token,
        'message'  => $message,
    ];
}

/**
 * Optional RFC 3261 SIP REGISTER Digest probe (Expires: 0 so active registration is not overwritten).
 */
function probe_sip_register(string $domain, int $port, string $user, string $pass): array
{
    $sock = @stream_socket_client("udp://{$domain}:{$port}", $errno, $errstr, 3);
    if (!$sock) {
        return ['reachable' => false, 'status_code' => 0, 'message' => "UDP {$domain}:{$port} unreachable ({$errstr})"];
    }
    stream_set_timeout($sock, 3);

    $localIp = '127.0.0.1';
    $branch1 = 'z9hG4bK-' . substr(md5(uniqid('', true)), 0, 12);
    $callId  = substr(md5(uniqid((string)mt_rand(), true)), 0, 16) . '@' . $domain;
    $tag     = substr(md5(uniqid('', true)), 0, 8);

    $buildRegister = static function (int $cseq, string $branch, string $authHeader = '') use ($domain, $port, $user, $localIp, $callId, $tag): string {
        $msg  = "REGISTER sip:{$domain}:{$port} SIP/2.0\r\n";
        $msg .= "Via: SIP/2.0/UDP {$localIp}:5060;branch={$branch};rport\r\n";
        $msg .= "Max-Forwards: 70\r\n";
        $msg .= "From: <sip:{$user}@{$domain}>;tag={$tag}\r\n";
        $msg .= "To: <sip:{$user}@{$domain}>\r\n";
        $msg .= "Call-ID: {$callId}\r\n";
        $msg .= "CSeq: {$cseq} REGISTER\r\n";
        $msg .= "User-Agent: SalamCaller-API/2.0\r\n";
        if ($authHeader !== '') {
            $msg .= $authHeader . "\r\n";
        }
        $msg .= "Expires: 0\r\n";
        $msg .= "Content-Length: 0\r\n\r\n";
        return $msg;
    };

    fwrite($sock, $buildRegister(1, $branch1));
    $resp1 = fread($sock, 4096);
    if (!is_string($resp1) || $resp1 === '') {
        fclose($sock);
        return ['reachable' => false, 'status_code' => 0, 'message' => 'No SIP UDP response'];
    }

    preg_match('/^SIP\/2\.0\s+(\d{3})\s+([^\r\n]*)/i', $resp1, $statusMatch);
    $code1 = isset($statusMatch[1]) ? (int)$statusMatch[1] : 0;

    if ($code1 === 401 || $code1 === 407) {
        $headerName = ($code1 === 407) ? 'Proxy-Authorization' : 'Authorization';
        if (preg_match('/(?:WWW|Proxy)-Authenticate:\s*Digest\s+([^\r\n]+)/i', $resp1, $authMatch)) {
            $chal = $authMatch[1];
            preg_match('/realm="([^"]*)"/i', $chal, $mRealm);
            preg_match('/nonce="([^"]*)"/i', $chal, $mNonce);
            preg_match('/opaque="([^"]*)"/i', $chal, $mOpaque);
            preg_match('/qop="([^"]*)"/i', $chal, $mQop);

            $realm  = $mRealm[1] ?? $domain;
            $nonce  = $mNonce[1] ?? '';
            $uri    = "sip:{$domain}:{$port}";

            $ha1 = md5("{$user}:{$realm}:{$pass}");
            $ha2 = md5("REGISTER:{$uri}");

            $qopList = isset($mQop[1]) ? array_map('trim', explode(',', $mQop[1])) : [];
            if (in_array('auth', $qopList, true)) {
                $nc     = '00000001';
                $cnonce = substr(md5(uniqid('', true)), 0, 8);
                $respHash = md5("{$ha1}:{$nonce}:{$nc}:{$cnonce}:auth:{$ha2}");
                $authLine = "{$headerName}: Digest username=\"{$user}\", realm=\"{$realm}\", nonce=\"{$nonce}\", uri=\"{$uri}\", qop=auth, nc={$nc}, cnonce=\"{$cnonce}\", response=\"{$respHash}\", algorithm=MD5";
            } else {
                $respHash = md5("{$ha1}:{$nonce}:{$ha2}");
                $authLine = "{$headerName}: Digest username=\"{$user}\", realm=\"{$realm}\", nonce=\"{$nonce}\", uri=\"{$uri}\", response=\"{$respHash}\", algorithm=MD5";
            }
            if (!empty($mOpaque[1])) {
                $authLine .= ', opaque="' . $mOpaque[1] . '"';
            }

            $branch2 = 'z9hG4bK-' . substr(md5(uniqid('', true)), 0, 12);
            fwrite($sock, $buildRegister(2, $branch2, $authLine));
            $resp2 = fread($sock, 4096);
            fclose($sock);

            if (is_string($resp2) && preg_match('/^SIP\/2\.0\s+(\d{3})\s+([^\r\n]*)/i', $resp2, $st2)) {
                $code2 = (int)$st2[1];
                return [
                    'reachable'   => true,
                    'status_code' => $code2,
                    'auth_valid'  => ($code2 >= 200 && $code2 < 300),
                    'message'     => "SIP {$code2} " . trim($st2[2]),
                ];
            }
        }
    }

    fclose($sock);
    return [
        'reachable'   => $code1 > 0,
        'status_code' => $code1,
        'auth_valid'  => ($code1 >= 200 && $code1 < 300),
        'message'     => isset($statusMatch[0]) ? trim($statusMatch[0]) : 'Unknown SIP response',
    ];
}

function build_candidate_hosts(string $domain): array
{
    $hosts = [];
    if (strpos($domain, 'webvoice') !== false || $domain === '103.129.202.202') {
        $hosts[] = 'https://billing.webvoice.net';
    }
    $hosts[] = 'https://' . $domain;

    $parts = explode('.', $domain);
    if (count($parts) >= 3 && in_array($parts[0], ['sip', 'voip', 'pbx', 'voice', 'sbc'], true)) {
        $root = implode('.', array_slice($parts, 1));
        $hosts[] = 'https://billing.' . $root;
        $hosts[] = 'https://portal.' . $root;
        $hosts[] = 'https://' . $root;
    }

    return array_values(array_unique($hosts));
}

function fetch_live_sip_balance(string $domain, string $user, int $port, string $pass): array
{
    $hosts     = build_candidate_hosts($domain);
    $endpoints = ['/api/mobile/login', '/api/login', '/api/mobile/balance'];
    $lastError = 'No billing API returned balance';

    foreach ($hosts as $baseUrl) {
        foreach ($endpoints as $path) {
            $url = $baseUrl . $path;
            $res = http_request('POST', $url, [
                'username' => $user,
                'password' => $pass,
                'domain'   => $domain,
                'port'     => $port,
            ]);

            if ($res['code'] === 401 || $res['code'] === 403) {
                $decodedErr = json_decode($res['body'], true);
                $msg = is_array($decodedErr) ? (string)($decodedErr['message'] ?? $decodedErr['error'] ?? 'Invalid SIP username or password') : 'Invalid SIP username or password';
                return [
                    'ok'           => false,
                    'status'       => 'auth_failed',
                    'domain'       => $domain,
                    'user'         => $user,
                    'port'         => $port,
                    'balance'      => null,
                    'balance_text' => '',
                    'currency'     => '',
                    'error'        => $msg,
                    'checked_at'   => date('Y-m-d H:i:s'),
                    'developer'    => get_developer_info(),
                ];
            }

            if (!$res['ok'] || trim($res['body']) === '') {
                if ($res['error'] !== '') {
                    $lastError = $res['error'];
                } elseif ($res['code'] > 0) {
                    $lastError = "HTTP {$res['code']} from SIP server";
                }
                continue;
            }

            $json = json_decode($res['body'], true);
            if (is_array($json)) {
                $parsed = extract_balance_info($json);

                // Explicit false login status from API
                if (isset($json['success']) && $json['success'] === false && $parsed['balance'] === null) {
                    return [
                        'ok'           => false,
                        'status'       => 'auth_failed',
                        'domain'       => $domain,
                        'user'         => $user,
                        'port'         => $port,
                        'balance'      => null,
                        'balance_text' => '',
                        'currency'     => '',
                        'error'        => $parsed['message'] ?: 'Login rejected by SIP server',
                        'checked_at'   => date('Y-m-d H:i:s'),
                        'developer'    => get_developer_info(),
                    ];
                }

                // If login gave a Bearer token without inline balance, query profile/balance
                if ($parsed['balance'] === null && $parsed['token'] !== null) {
                    foreach (['/api/mobile/balance', '/api/mobile/profile', '/api/user'] as $followPath) {
                        $follow = http_request('GET', $baseUrl . $followPath, null, [
                            'Authorization: Bearer ' . $parsed['token'],
                        ]);
                        if ($follow['ok']) {
                            $fJson = json_decode($follow['body'], true);
                            if (is_array($fJson)) {
                                $fParsed = extract_balance_info($fJson);
                                if ($fParsed['balance'] !== null) {
                                    $parsed['balance'] = $fParsed['balance'];
                                    if ($fParsed['currency'] !== '') {
                                        $parsed['currency'] = $fParsed['currency'];
                                    }
                                    break;
                                }
                            }
                        }
                    }
                }

                if ($parsed['balance'] !== null) {
                    $bal = $parsed['balance'];
                    $cur = $parsed['currency'];
                    $balText = ($cur !== '' && stripos($bal, $cur) === false)
                        ? trim($bal . ' ' . $cur)
                        : $bal;

                    return [
                        'ok'           => true,
                        'status'       => 'success',
                        'domain'       => $domain,
                        'user'         => $user,
                        'port'         => $port,
                        'balance'      => $bal,
                        'balance_text' => $balText,
                        'currency'     => $cur,
                        'checked_at'   => date('Y-m-d H:i:s'),
                        'developer'    => get_developer_info(),
                    ];
                }
            }
        }
    }

    // Fallback: verify SIP account reachability directly on UDP port
    $sipProbe = probe_sip_register($domain, $port, $user, $pass);

    return [
        'ok'             => false,
        'status'         => !empty($sipProbe['auth_valid']) ? 'balance_api_unavailable' : 'error',
        'domain'         => $domain,
        'user'           => $user,
        'port'           => $port,
        'balance'        => null,
        'balance_text'   => '',
        'currency'       => '',
        'sip_reachable'  => $sipProbe['reachable'],
        'sip_auth_valid' => $sipProbe['auth_valid'] ?? null,
        'sip_status'     => $sipProbe['message'],
        'error'          => $lastError,
        'checked_at'     => date('Y-m-d H:i:s'),
        'developer'      => get_developer_info(),
    ];
}

function render_html_response(?array $result, array $input): void
{
    header('Content-Type: text/html; charset=utf-8');
    $d = htmlspecialchars((string)($input['domain'] ?? ''), ENT_QUOTES, 'UTF-8');
    $u = htmlspecialchars((string)($input['user'] ?? ''), ENT_QUOTES, 'UTF-8');
    $p = (int)($input['port'] ?? 5060);
    ?>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Salam Caller • Live SIP Balance API</title>
    <style>
        body { font-family: system-ui, -apple-system, sans-serif; background: #0f172a; color: #f8fafc; margin: 0; padding: 24px; display: flex; justify-content: center; }
        .card { width: 100%; max-width: 520px; background: #1e293b; border: 1px solid #334155; border-radius: 18px; padding: 24px; box-shadow: 0 20px 45px rgba(0,0,0,0.4); }
        h1 { margin: 0 0 6px; font-size: 20px; color: #38bdf8; }
        .sub { font-size: 13px; color: #94a3b8; margin-bottom: 18px; }
        .bal-box { background: #0f172a; border: 1px solid #334155; border-radius: 14px; padding: 18px; text-align: center; margin-bottom: 18px; }
        .bal-num { font-size: 32px; font-weight: 800; color: #34d399; }
        .err-txt { color: #f87171; font-weight: 600; font-size: 14px; }
        .row { display: flex; justify-content: space-between; font-size: 13px; padding: 6px 0; border-bottom: 1px solid #334155; }
        label { display: block; font-size: 12px; color: #94a3b8; margin: 10px 0 4px; }
        input { width: 100%; box-sizing: border-box; padding: 10px 12px; border-radius: 10px; border: 1px solid #475569; background: #0f172a; color: #fff; font-size: 14px; }
        button { width: 100%; margin-top: 14px; padding: 12px; border: 0; border-radius: 10px; background: #0284c7; color: #fff; font-weight: 700; cursor: pointer; }
        code { display: block; background: #0f172a; padding: 10px; border-radius: 8px; font-size: 11px; color: #7dd3fc; word-break: break-all; margin-top: 12px; }
    </style>
</head>
<body>
<div class="card">
    <h1>SIP Live Balance API</h1>
    <div class="sub">Real-time SIP account balance checker</div>

    <?php if ($result !== null): ?>
        <div class="bal-box">
            <?php if (!empty($result['ok'])): ?>
                <div style="font-size:12px; color:#94a3b8; margin-bottom:4px;">LIVE BALANCE</div>
                <div class="bal-num"><?= htmlspecialchars((string)$result['balance_text'], ENT_QUOTES, 'UTF-8') ?></div>
            <?php else: ?>
                <div class="err-txt"><?= htmlspecialchars((string)($result['error'] ?? 'Unable to fetch balance'), ENT_QUOTES, 'UTF-8') ?></div>
            <?php endif; ?>
        </div>
        <div class="row"><span>SIP Domain</span><strong><?= $d ?></strong></div>
        <div class="row"><span>Username</span><strong><?= $u ?></strong></div>
        <div class="row"><span>Port</span><strong><?= $p ?></strong></div>
        <div class="row"><span>Checked At</span><strong><?= htmlspecialchars((string)($result['checked_at'] ?? ''), ENT_QUOTES, 'UTF-8') ?></strong></div>
    <?php endif; ?>

    <form method="get" onsubmit="event.preventDefault(); const f=this; location.href='?domain:'+encodeURIComponent(f.domain.value)+':user:'+encodeURIComponent(f.user.value)+':port:'+encodeURIComponent(f.port.value)+':pass:'+encodeURIComponent(f.pass.value)+':format:html';">
        <label>SIP Domain</label>
        <input name="domain" required placeholder="SIP Domain" value="<?= $d ?>">
        <label>SIP User</label>
        <input name="user" required placeholder="SIP Username" value="<?= $u ?>">
        <label>SIP Port</label>
        <input name="port" type="number" required value="<?= $p ?: 5060 ?>">
        <label>SIP Password</label>
        <input name="pass" type="password" required placeholder="SIP Password">
        <button type="submit">Check Live Balance</button>
    </form>

    <code>API URL Format:<br>https://www.salam.whf.bz/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}</code>

    <?php $dev = get_developer_info(); ?>
    <div style="margin-top:16px; padding-top:12px; border-top:1px solid #334155; font-size:12px; color:#94a3b8; line-height:1.7;">
        <div style="color:#38bdf8; font-weight:700; margin-bottom:4px;">Developer</div>
        <div><?= htmlspecialchars($dev['name'], ENT_QUOTES, 'UTF-8') ?></div>
        <div><?= htmlspecialchars($dev['phone'], ENT_QUOTES, 'UTF-8') ?></div>
        <div><?= htmlspecialchars($dev['telegram'], ENT_QUOTES, 'UTF-8') ?></div>
        <div><?= htmlspecialchars($dev['email'], ENT_QUOTES, 'UTF-8') ?></div>
        <div><?= htmlspecialchars($dev['gmail'], ENT_QUOTES, 'UTF-8') ?></div>
    </div>
</div>
</body>
</html>
    <?php
}

$params = parse_sip_request_params();

if ($params['domain'] === '' && $params['user'] === '' && $params['pass'] === '') {
    render_html_response(null, $params);
    exit;
}

$safeDomain = sanitize_public_host($params['domain']);
if ($safeDomain === '' || $params['user'] === '' || $params['pass'] === '') {
    $errPayload = [
        'ok'           => false,
        'status'       => 'invalid_parameters',
        'error'        => 'Required format: https://www.salam.whf.bz/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}',
        'checked_at'   => date('Y-m-d H:i:s'),
        'developer'    => get_developer_info(),
    ];
    if ($params['format'] === 'html') {
        render_html_response($errPayload, $params);
    } else {
        header('Content-Type: application/json; charset=utf-8');
        http_response_code(400);
        echo json_encode($errPayload, JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    }
    exit;
}

$result = fetch_live_sip_balance($safeDomain, $params['user'], (int)$params['port'], $params['pass']);

if ($params['format'] === 'html') {
    render_html_response($result, $params);
} else {
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode($result, JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
}
