<?php
declare(strict_types=1);

/**
 * Salam Caller • Universal Live SIP Account Balance API
 *
 * Supported Browser / App URL formats:
 *   1) Colon format:
 *      https://www.salam.whf.bz/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}
 *   2) Standard query format:
 *      https://www.salam.whf.bz/sip_api/api.php?domain={domain}&user={user}&port={port}&pass={pass}
 *   3) Add :format:html (or &format=html) to view a styled browser card instead of raw JSON.
 */

@set_time_limit(35);

header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: GET, POST, OPTIONS');
header('Access-Control-Allow-Headers: Content-Type, Authorization');
header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') === 'OPTIONS') {
    http_response_code(204);
    exit;
}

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
 * Fast cached TCP reachability check so dead candidate hosts/ports skip instantly.
 */
function is_host_port_reachable(string $baseUrl): bool
{
    static $cache = [];
    $parts = @parse_url($baseUrl);
    if (!is_array($parts) || empty($parts['host'])) {
        return false;
    }
    $host = strtolower((string)$parts['host']);
    if (sanitize_public_host($host) === '') {
        return false;
    }
    $scheme = strtolower((string)($parts['scheme'] ?? 'https'));
    $port = (int)($parts['port'] ?? ($scheme === 'http' ? 80 : 443));
    $key = "{$host}:{$port}";
    if (array_key_exists($key, $cache)) {
        return $cache[$key];
    }
    $sock = @fsockopen($host, $port, $errno, $errstr, 1.5);
    if ($sock) {
        fclose($sock);
        $cache[$key] = true;
    } else {
        $cache[$key] = false;
    }
    return $cache[$key];
}

/**
 * HTTP request helper using cURL with SSL fallback, safe redirect handling, and cookie capture.
 */
function http_request(
    string $method,
    string $url,
    $bodyData = null,
    string $bodyType = 'json',
    array $extraHeaders = [],
    string $cookies = '',
    int $redirDepth = 0
): array {
    if (!function_exists('curl_init')) {
        return ['ok' => false, 'code' => 0, 'body' => '', 'cookies' => $cookies, 'error' => 'cURL extension missing on server'];
    }

    $urlParts = @parse_url($url);
    $urlHost = (string)($urlParts['host'] ?? '');
    if ($urlHost === '' || sanitize_public_host($urlHost) === '') {
        return ['ok' => false, 'code' => 0, 'body' => '', 'cookies' => $cookies, 'error' => 'Blocked non-public target host'];
    }

    $execCurl = static function (bool $verifySsl) use ($method, $url, $bodyData, $bodyType, $extraHeaders, $cookies): array {
        $headers = array_merge([
            'Accept: application/json, text/plain, application/xml, text/html, */*',
            'User-Agent: SalamCaller-BalanceAPI/3.0',
        ], $extraHeaders);

        $respHeaders = [];
        $ch = curl_init($url);
        $opts = [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_CONNECTTIMEOUT => 3,
            CURLOPT_TIMEOUT        => 6,
            CURLOPT_FOLLOWLOCATION => false,
            CURLOPT_SSL_VERIFYPEER => $verifySsl,
            CURLOPT_SSL_VERIFYHOST => $verifySsl ? 2 : 0,
            CURLOPT_HEADERFUNCTION => static function ($curl, string $headerLine) use (&$respHeaders): int {
                $respHeaders[] = $headerLine;
                return strlen($headerLine);
            },
        ];

        if ($cookies !== '') {
            $opts[CURLOPT_COOKIE] = $cookies;
        }

        $upper = strtoupper($method);
        if ($upper === 'POST') {
            $opts[CURLOPT_POST] = true;
            if ($bodyType === 'form') {
                $payload = is_array($bodyData) ? http_build_query($bodyData) : (string)$bodyData;
                $opts[CURLOPT_POSTFIELDS] = $payload;
                $headers[] = 'Content-Type: application/x-www-form-urlencoded';
            } else {
                $payload = is_array($bodyData)
                    ? (json_encode($bodyData, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES) ?: '{}')
                    : (string)($bodyData ?? '{}');
                $opts[CURLOPT_POSTFIELDS] = $payload;
                $headers[] = 'Content-Type: application/json';
            }
        }

        $opts[CURLOPT_HTTPHEADER] = $headers;
        curl_setopt_array($ch, $opts);

        $body = curl_exec($ch);
        $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
        $errno = curl_errno($ch);
        $err  = curl_error($ch);
        curl_close($ch);

        return [
            'ok'          => is_string($body) && $code >= 200 && $code < 300,
            'code'        => $code,
            'body'        => is_string($body) ? $body : '',
            'respHeaders' => $respHeaders,
            'errno'       => $errno,
            'error'       => $err,
        ];
    };

    $res = $execCurl(true);
    // Fallback without strict peer check for raw-IP HTTPS or self-signed VoIP portals
    if ($res['code'] === 0 && in_array($res['errno'], [35, 51, 60, 77], true)) {
        $res = $execCurl(false);
    }

    $cookieMap = [];
    if ($cookies !== '') {
        foreach (explode(';', $cookies) as $pair) {
            $kv = explode('=', trim($pair), 2);
            if (count($kv) === 2 && $kv[0] !== '') {
                $cookieMap[$kv[0]] = $kv[1];
            }
        }
    }
    $location = '';
    foreach ($res['respHeaders'] as $hl) {
        if (stripos($hl, 'Set-Cookie:') === 0) {
            $cVal = trim(substr($hl, 11));
            $firstPart = explode(';', $cVal, 2)[0];
            $kv = explode('=', trim($firstPart), 2);
            if (count($kv) === 2 && $kv[0] !== '') {
                $cookieMap[$kv[0]] = $kv[1];
            }
        } elseif (stripos($hl, 'Location:') === 0) {
            $location = trim(substr($hl, 9));
        }
    }
    $mergedCookies = '';
    if (!empty($cookieMap)) {
        $pairs = [];
        foreach ($cookieMap as $ck => $cv) {
            $pairs[] = "{$ck}={$cv}";
        }
        $mergedCookies = implode('; ', $pairs);
    }

    if (in_array($res['code'], [301, 302, 303, 307, 308], true) && $location !== '' && $redirDepth < 2) {
        if (strpos($location, '/') === 0) {
            $scheme = (string)($urlParts['scheme'] ?? 'https');
            $portStr = isset($urlParts['port']) ? ':' . $urlParts['port'] : '';
            $location = "{$scheme}://{$urlHost}{$portStr}{$location}";
        }
        $nextMethod = in_array($res['code'], [301, 302, 303], true) ? 'GET' : $method;
        $nextBody = $nextMethod === 'GET' ? null : $bodyData;
        return http_request($nextMethod, $location, $nextBody, $bodyType, $extraHeaders, $mergedCookies, $redirDepth + 1);
    }

    return [
        'ok'      => $res['ok'],
        'code'    => $res['code'],
        'body'    => $res['body'],
        'cookies' => $mergedCookies,
        'error'   => $res['error'],
    ];
}

function split_amount_currency(string $raw, string $fallbackCurrency = ''): ?array
{
    $s = trim($raw);
    if ($s === '') {
        return null;
    }
    if (!preg_match('/(-?\d+(?:,\d{3})*(?:\.\d+)?)/', $s, $m, PREG_OFFSET_CAPTURE)) {
        return null;
    }
    $num = str_replace(',', '', $m[1][0]);
    $pos = (int)$m[1][1];
    $len = strlen($m[1][0]);
    $rem = trim(substr($s, 0, $pos) . ' ' . substr($s, $pos + $len));
    $cur = trim($fallbackCurrency);
    if (preg_match('/(BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\$|৳|€|£|₹)/i', $rem, $cm)) {
        $cur = strtoupper($cm[1]);
    }
    return ['balance' => $num, 'currency' => $cur];
}

/**
 * Recursively extracts balance, currency, and auth token from VoIP JSON responses.
 */
function extract_balance_info($node, int $depth = 0): array
{
    if (!is_array($node) || $depth > 6) {
        return ['balance' => null, 'currency' => '', 'token' => null, 'message' => null];
    }

    // Handle indexed arrays like [{"credit":"10.50"}]
    if (!empty($node) && array_keys($node) === range(0, count($node) - 1)) {
        foreach ($node as $item) {
            if (is_array($item)) {
                $sub = extract_balance_info($item, $depth + 1);
                if ($sub['balance'] !== null || $sub['token'] !== null) {
                    return $sub;
                }
            }
        }
        return ['balance' => null, 'currency' => '', 'token' => null, 'message' => null];
    }

    $balanceKeys  = [
        'balance_text', 'balance', 'credit', 'remaining_credit', 'user_balance',
        'account_balance', 'available_balance', 'current_balance', 'call_balance',
        'user_credit', 'bal', 'remain', 'talktime', 'amount', 'points', 'money', 'wallet', 'cash',
    ];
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
                $split = split_amount_currency($val, $currency);
                if ($split !== null) {
                    $balance = $split['balance'];
                    if ($split['currency'] !== '') {
                        $currency = $split['currency'];
                    }
                    break;
                }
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
        foreach (['data', 'client', 'user', 'account', 'wallet', 'result', 'info', 'rows', 'record', 'response'] as $subKey) {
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
 * Parses JSON, XML, key=value, or plain-text BD VoIP balance responses safely.
 */
function parse_any_balance_body(string $body): array
{
    $trimmed = trim($body);
    if ($trimmed === '') {
        return ['balance' => null, 'currency' => '', 'token' => null, 'message' => null, 'auth_failed' => false];
    }

    // 1) JSON (object or array)
    $firstChar = $trimmed[0];
    if ($firstChar === '{' || $firstChar === '[') {
        $json = json_decode($trimmed, true);
        if (is_array($json)) {
            $parsed = extract_balance_info($json);
            $authFailed = (
                (isset($json['success']) && $json['success'] === false) ||
                (isset($json['ok']) && $json['ok'] === false) ||
                (isset($json['status']) && in_array(strtolower((string)$json['status']), ['error', 'fail', 'failed'], true))
            ) && $parsed['balance'] === null;
            $parsed['auth_failed'] = $authFailed;
            return $parsed;
        }
    }

    // Reject full HTML web pages (unless tiny billing snippet with explicit balance label)
    $lower = strtolower($trimmed);
    if ((strpos($lower, '<html') !== false || strpos($lower, '<!doctype') !== false) && strlen($trimmed) > 600) {
        return ['balance' => null, 'currency' => '', 'token' => null, 'message' => null, 'auth_failed' => false];
    }

    if (preg_match('/\b(invalid\s+(?:user|username|password|login|pin|credentials)|wrong\s+password|unauthorized|authentication\s+failed|access\s+denied)\b/i', $trimmed)) {
        return ['balance' => null, 'currency' => '', 'token' => null, 'message' => substr($trimmed, 0, 140), 'auth_failed' => true];
    }

    // 2) XML response (<balance>125.50</balance>, <Credit>10.00</Credit>, <currency>BDT</currency>)
    $xmlCur = '';
    if (preg_match('/<(?:currency|unit|currency_code)[^>]*>\s*([^<]{1,16})\s*<\//is', $trimmed, $cm)) {
        $xmlCur = trim($cm[1]);
    }
    if (preg_match('/<(?:balance|credit|amount|user_balance|account_balance|remaining_credit|bal)[^>]*>\s*([^<]{1,40})\s*<\//is', $trimmed, $xm)) {
        $split = split_amount_currency($xm[1], $xmlCur);
        if ($split !== null) {
            return ['balance' => $split['balance'], 'currency' => $split['currency'], 'token' => null, 'message' => null, 'auth_failed' => false];
        }
    }

    // 3) Key=Value query/INI response (balance=125.50&currency=BDT or bal=45.0)
    $kvCur = '';
    if (preg_match('/(?:^|[&\r\n\s])(?:currency|unit)\s*=\s*([A-Za-z$৳€£₹]{1,8})/i', $trimmed, $kcm)) {
        $kvCur = trim($kcm[1]);
    }
    if (preg_match('/(?:^|[&\r\n\s])(?:balance|credit|bal|user_balance|account_balance|amount)\s*=\s*([^\r\n&]{1,32})/i', $trimmed, $kvm)) {
        $split = split_amount_currency($kvm[1], $kvCur);
        if ($split !== null) {
            return ['balance' => $split['balance'], 'currency' => $split['currency'], 'token' => null, 'message' => null, 'auth_failed' => false];
        }
    }

    // 4) Plain text labeled balance ("Balance: 125.50 BDT", "Credit: $10.00", "Your balance is 45.20 Tk")
    $plain = trim(strip_tags($trimmed));
    if (preg_match('/(?:current\s+balance|account\s+balance|your\s+balance(?:\s+is)?|remaining\s+balance|available\s+balance|balance|credit|talktime|bal)\s*(?:is|[:=\-])\s*([$৳€£₹]?\s*-?\d+(?:,\d{3})*(?:\.\d+)?\s*(?:BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\$|৳)?)/i', $plain, $pm)) {
        $split = split_amount_currency($pm[1]);
        if ($split !== null) {
            return ['balance' => $split['balance'], 'currency' => $split['currency'], 'token' => null, 'message' => null, 'auth_failed' => false];
        }
    }

    // 5) Pure scalar response returned by simple PHP getbalance.php scripts (e.g. "125.50" or "125.50 BDT" or "$12.50")
    if (strlen($plain) <= 32 && preg_match('/^[$৳€£₹]?\s*-?\d+(?:,\d{3})*(?:\.\d+)?\s*(?:BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\$|৳)?$/i', $plain)) {
        $split = split_amount_currency($plain);
        if ($split !== null) {
            return ['balance' => $split['balance'], 'currency' => $split['currency'], 'token' => null, 'message' => null, 'auth_failed' => false];
        }
    }

    return ['balance' => null, 'currency' => '', 'token' => null, 'message' => null, 'auth_failed' => false];
}

function extract_sip_packet_balance(string $packet): ?array
{
    if (trim($packet) === '') {
        return null;
    }
    $cur = '';
    if (preg_match('/^(?:X-Balance-Currency|X-Currency|Currency|X-Unit|X-Account-Currency)\s*:\s*([^\r\n]+)/im', $packet, $cm)) {
        $cur = trim($cm[1]);
    }
    if (preg_match('/^(?:X-Balance|X-User-Balance|X-Account-Balance|X-Remaining-Balance|X-Available-Balance|X-Call-Balance|X-Credit|P-Balance|Balance|User-Balance|Account-Balance|Credit)\s*:\s*([^\r\n]+)/im', $packet, $bm)) {
        $split = split_amount_currency($bm[1], $cur);
        if ($split !== null) {
            return $split;
        }
    }
    if (preg_match('/^(?:Contact|Call-Info|P-Charge-Info)\s*:[^\r\n]*\b(?:balance|credit|bal|amount)\s*[=:]\s*"?(-?\d+(?:\.\d+)?(?:\s*[A-Za-z$৳€£₹]{1,5})?)"?/im', $packet, $pm)) {
        $split = split_amount_currency($pm[1], $cur);
        if ($split !== null) {
            return $split;
        }
    }
    $bodyPos = strpos($packet, "\r\n\r\n");
    if ($bodyPos !== false) {
        $body = trim(substr($packet, $bodyPos + 4));
        if ($body !== '') {
            $parsed = parse_any_balance_body($body);
            if ($parsed['balance'] !== null) {
                return [
                    'balance'  => $parsed['balance'],
                    'currency' => $parsed['currency'] !== '' ? $parsed['currency'] : $cur,
                ];
            }
        }
    }
    return null;
}

/**
 * RFC 3261 SIP REGISTER Digest probe (Expires: 0) that also extracts in-protocol SIP balance
 * from 200 OK headers or immediate NOTIFY / MESSAGE / SUBSCRIBE responses.
 */
function probe_sip_register(string $domain, int $port, string $user, string $pass): array
{
    $sock = @stream_socket_client("udp://{$domain}:{$port}", $errno, $errstr, 3);
    if (!$sock) {
        return ['reachable' => false, 'status_code' => 0, 'balance' => null, 'currency' => '', 'message' => "UDP {$domain}:{$port} unreachable ({$errstr})"];
    }
    stream_set_timeout($sock, 2);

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
        $msg .= "User-Agent: SalamCaller-API/3.0\r\n";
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
        return ['reachable' => false, 'status_code' => 0, 'balance' => null, 'currency' => '', 'message' => 'No SIP UDP response'];
    }

    $sipBal = extract_sip_packet_balance($resp1);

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

            if (is_string($resp2) && preg_match('/^SIP\/2\.0\s+(\d{3})\s+([^\r\n]*)/i', $resp2, $st2)) {
                $code2 = (int)$st2[1];
                if ($sipBal === null) {
                    $sipBal = extract_sip_packet_balance($resp2);
                }

                // If authenticated OK and no header balance yet, send brief SUBSCRIBE (Event: balance)
                if ($code2 >= 200 && $code2 < 300 && $sipBal === null) {
                    stream_set_timeout($sock, 0, 700000);
                    $subBranch = 'z9hG4bK-' . substr(md5(uniqid('', true)), 0, 12);
                    $subCallId = substr(md5(uniqid((string)mt_rand(), true)), 0, 16) . '@' . $domain;
                    $subMsg  = "SUBSCRIBE sip:{$user}@{$domain} SIP/2.0\r\n";
                    $subMsg .= "Via: SIP/2.0/UDP {$localIp}:5060;branch={$subBranch};rport\r\n";
                    $subMsg .= "Max-Forwards: 70\r\n";
                    $subMsg .= "From: <sip:{$user}@{$domain}>;tag={$tag}\r\n";
                    $subMsg .= "To: <sip:{$user}@{$domain}>\r\n";
                    $subMsg .= "Call-ID: {$subCallId}\r\n";
                    $subMsg .= "CSeq: 3 SUBSCRIBE\r\n";
                    $subMsg .= "Event: balance\r\n";
                    $subMsg .= "Expires: 0\r\n";
                    $subMsg .= "User-Agent: SalamCaller-API/3.0\r\n";
                    $subMsg .= "Content-Length: 0\r\n\r\n";
                    fwrite($sock, $subMsg);
                    for ($i = 0; $i < 2; $i++) {
                        $extraPkt = @fread($sock, 4096);
                        if (!is_string($extraPkt) || $extraPkt === '') {
                            break;
                        }
                        $sipBal = extract_sip_packet_balance($extraPkt);
                        if ($sipBal !== null) {
                            break;
                        }
                    }
                }

                fclose($sock);
                return [
                    'reachable'   => true,
                    'status_code' => $code2,
                    'auth_valid'  => ($code2 >= 200 && $code2 < 300),
                    'balance'     => $sipBal['balance'] ?? null,
                    'currency'    => $sipBal['currency'] ?? '',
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
        'balance'     => $sipBal['balance'] ?? null,
        'currency'    => $sipBal['currency'] ?? '',
        'message'     => isset($statusMatch[0]) ? trim($statusMatch[0]) : 'Unknown SIP response',
    ];
}

function build_candidate_hosts(string $domain): array
{
    $hosts = [];
    if (strpos($domain, 'webvoice') !== false || $domain === '103.129.202.202') {
        $hosts[] = 'https://billing.webvoice.net';
        $hosts[] = 'http://billing.webvoice.net';
    }

    $hosts[] = 'https://' . $domain;
    $hosts[] = 'http://' . $domain;

    $isIp = filter_var($domain, FILTER_VALIDATE_IP) !== false;
    if (!$isIp) {
        $parts = explode('.', $domain);
        $prefixes = ['sip', 'voip', 'pbx', 'voice', 'sbc', 'switch', 'proxy', 'server', 'sip1', 'sip2', 'gw', 'dialer', 's1', 's2'];
        if (count($parts) >= 3 && in_array($parts[0], $prefixes, true)) {
            $root = implode('.', array_slice($parts, 1));
            foreach (['billing', 'portal', 'my', 'user', 'client', 'app', 'panel', 'voip', 'account', 'cp', 'reseller'] as $sub) {
                $hosts[] = "https://{$sub}.{$root}";
                $hosts[] = "http://{$sub}.{$root}";
            }
            $hosts[] = "https://{$root}";
            $hosts[] = "http://{$root}";
        } else {
            foreach (['billing', 'portal', 'my', 'panel', 'user'] as $sub) {
                $hosts[] = "https://{$sub}.{$domain}";
                $hosts[] = "http://{$sub}.{$domain}";
            }
        }
    }

    // Fallback alternate billing ports on main host
    $hosts[] = 'http://' . $domain . ':8080';
    $hosts[] = 'https://' . $domain . ':8443';
    $hosts[] = 'http://' . $domain . ':8000';
    $hosts[] = 'http://' . $domain . ':8888';

    return array_values(array_unique($hosts));
}

function make_success_response(string $domain, string $user, int $port, string $bal, string $cur, string $source = 'billing_api'): array
{
    $balText = ($cur !== '' && stripos($bal, $cur) === false)
        ? trim($bal . ' ' . $cur)
        : $bal;

    return [
        'ok'           => true,
        'status'       => 'success',
        'source'       => $source,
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

function fetch_live_sip_balance(string $domain, string $user, int $port, string $pass): array
{
    $allHosts = build_candidate_hosts($domain);
    $reachableHosts = [];
    foreach ($allHosts as $candidate) {
        if (is_host_port_reachable($candidate)) {
            $reachableHosts[] = $candidate;
        }
    }

    $lastError = 'No billing API returned balance';
    $authFailedMsg = '';

    $jsonEndpoints = [
        '/api/mobile/login',
        '/api/mobile/balance',
        '/api/login',
        '/api/auth/login',
        '/api/v1/login',
        '/api/v1/mobile/login',
        '/api/v1/balance',
        '/api/balance',
        '/api/user/balance',
        '/api/client/balance',
        '/api/account/balance',
        '/api/sip/balance',
        '/mobile/login',
        '/mobile/balance',
    ];

    $queryPaths = [
        '/getbalance.php',
        '/balance.php',
        '/get_balance.php',
        '/checkbalance.php',
        '/check_balance.php',
        '/api/getbalance.php',
        '/api/balance.php',
        '/api/get_balance.php',
        '/api/balance',
        '/api/getbalance',
        '/getbalance',
        '/balance',
        '/mobile/getbalance',
        '/mobile/balance',
        '/itelbilling/getbalance.php',
        '/billing/getbalance.php',
        '/billing/balance.php',
        '/vsservices/rest/balance',
        '/vsservices/getbalance',
        '/sip/balance',
        '/user/balance',
    ];

    $formEndpoints = [
        '/getbalance.php',
        '/balance.php',
        '/api/balance.php',
        '/api/getbalance.php',
        '/api/mobile/login',
        '/api/login',
        '/index.php/authentication/login',
        '/mbilling/index.php/authentication/login',
        '/user/login',
    ];

    $uEnc = rawurlencode($user);
    $pEnc = rawurlencode($pass);

    foreach ($reachableHosts as $baseUrl) {
        // 1) JSON POST APIs (AmarIP, Webvoice, Laravel/Node dialers)
        foreach ($jsonEndpoints as $path) {
            $res = http_request('POST', $baseUrl . $path, [
                'username' => $user,
                'user'     => $user,
                'password' => $pass,
                'pass'     => $pass,
                'domain'   => $domain,
                'port'     => $port,
            ], 'json');

            if ($res['code'] === 401 || $res['code'] === 403) {
                $p = parse_any_balance_body($res['body']);
                $authFailedMsg = $p['message'] ?: 'Invalid SIP username or password';
                continue;
            }
            if (!$res['ok'] || trim($res['body']) === '') {
                if ($res['error'] !== '') {
                    $lastError = $res['error'];
                } elseif ($res['code'] > 0) {
                    $lastError = "HTTP {$res['code']} from SIP server";
                }
                continue;
            }

            $parsed = parse_any_balance_body($res['body']);
            if ($parsed['auth_failed']) {
                $authFailedMsg = $parsed['message'] ?: 'Login rejected by SIP server';
                continue;
            }

            if ($parsed['balance'] === null && $parsed['token'] !== null) {
                foreach (['/api/mobile/balance', '/api/mobile/profile', '/api/balance', '/api/user/balance', '/api/user', '/api/v1/balance', '/api/v1/profile'] as $followPath) {
                    $follow = http_request('GET', $baseUrl . $followPath, null, 'json', [
                        'Authorization: Bearer ' . $parsed['token'],
                    ], $res['cookies']);
                    if ($follow['ok']) {
                        $fParsed = parse_any_balance_body($follow['body']);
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

            if ($parsed['balance'] !== null) {
                return make_success_response($domain, $user, $port, $parsed['balance'], $parsed['currency'], 'http_json');
            }
        }

        // 2) GET Query APIs (iTelSwitch, VoipSwitch, BD PHP Billing Scripts)
        foreach ($queryPaths as $qPath) {
            foreach (["?user={$uEnc}&pass={$pEnc}", "?username={$uEnc}&password={$pEnc}"] as $qs) {
                $res = http_request('GET', $baseUrl . $qPath . $qs, null, 'json');
                if ($res['code'] === 404 || $res['code'] === 405 || $res['code'] === 0) {
                    break; // path doesn't exist on this host, skip alt query style
                }
                if ($res['ok'] && trim($res['body']) !== '') {
                    $parsed = parse_any_balance_body($res['body']);
                    if ($parsed['auth_failed']) {
                        $authFailedMsg = $parsed['message'] ?: $authFailedMsg;
                    } elseif ($parsed['balance'] !== null) {
                        return make_success_response($domain, $user, $port, $parsed['balance'], $parsed['currency'], 'http_get');
                    }
                }
            }
        }

        // 3) Form POST + Cookie Session APIs (MagnusBilling, ASTPP, PHP portals)
        foreach ($formEndpoints as $fPath) {
            $res = http_request('POST', $baseUrl . $fPath, [
                'user'     => $user,
                'username' => $user,
                'pass'     => $pass,
                'password' => $pass,
            ], 'form');
            if ($res['code'] === 404 || $res['code'] === 405 || $res['code'] === 0) {
                continue;
            }
            if ($res['ok'] && trim($res['body']) !== '') {
                $parsed = parse_any_balance_body($res['body']);
                if ($parsed['balance'] !== null) {
                    return make_success_response($domain, $user, $port, $parsed['balance'], $parsed['currency'], 'http_form');
                }
                // Follow session cookies (e.g., MagnusBilling returns {"success":true} + PHPSESSID)
                if ($res['cookies'] !== '') {
                    $followPaths = ['/index.php/user/read', '/mbilling/index.php/user/read', '/user/getBalance', '/user/balance', '/api/balance'];
                    foreach ($followPaths as $fp) {
                        $fRes = http_request('GET', $baseUrl . $fp, null, 'json', [], $res['cookies']);
                        if ($fRes['ok']) {
                            $fParsed = parse_any_balance_body($fRes['body']);
                            if ($fParsed['balance'] !== null) {
                                return make_success_response($domain, $user, $port, $fParsed['balance'], $fParsed['currency'], 'http_session');
                            }
                        }
                    }
                }
            }
        }

        // 4) HTTP Basic Auth GET
        $basicHeader = 'Authorization: Basic ' . base64_encode($user . ':' . $pass);
        foreach (['/api/balance', '/api/v1/balance', '/user/balance'] as $bPath) {
            $res = http_request('GET', $baseUrl . $bPath, null, 'json', [$basicHeader]);
            if ($res['ok'] && trim($res['body']) !== '') {
                $parsed = parse_any_balance_body($res['body']);
                if ($parsed['balance'] !== null) {
                    return make_success_response($domain, $user, $port, $parsed['balance'], $parsed['currency'], 'http_basic');
                }
            }
        }
    }

    // 5) Fallback: Direct RFC 3261 SIP REGISTER + SUBSCRIBE balance extraction
    $sipProbe = probe_sip_register($domain, $port, $user, $pass);
    if ($sipProbe['balance'] !== null) {
        return make_success_response($domain, $user, $port, (string)$sipProbe['balance'], (string)($sipProbe['currency'] ?? ''), 'sip_protocol');
    }

    if ($authFailedMsg !== '' && empty($sipProbe['auth_valid'])) {
        return [
            'ok'             => false,
            'status'         => 'auth_failed',
            'domain'         => $domain,
            'user'           => $user,
            'port'           => $port,
            'balance'        => null,
            'balance_text'   => '',
            'currency'       => '',
            'sip_reachable'  => $sipProbe['reachable'],
            'sip_auth_valid' => $sipProbe['auth_valid'] ?? null,
            'sip_status'     => $sipProbe['message'],
            'error'          => $authFailedMsg,
            'checked_at'     => date('Y-m-d H:i:s'),
            'developer'      => get_developer_info(),
        ];
    }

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
