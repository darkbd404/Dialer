<?php
declare(strict_types=1);
/**
 * Salam Caller • Universal Live SIP Account Balance JSON API
 *
 * Supported Browser / App JSON API URL formats:
 *   1) Colon format:
 *      https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}
 *   2) Standard query format:
 *      https://salam864.shop/sip_api/api.php?domain={domain}&user={user}&port={port}&pass={pass}
 */

if (!defined('SALAM_SIP_API_LIB_ONLY')) {
    @set_time_limit(35);
    @ini_set('display_errors', '0');
    if (function_exists('ob_start')) {
        @ob_start();
    }

    header('Access-Control-Allow-Origin: *');
    header('Access-Control-Allow-Methods: GET, POST, OPTIONS');
    header('Access-Control-Allow-Headers: Content-Type, Authorization, X-Api-Key');
    header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
    header('X-Robots-Tag: noindex, nofollow');
    header('X-Content-Type-Options: nosniff');

    $__reqMethod = strtoupper((string)($_SERVER['REQUEST_METHOD'] ?? 'GET'));
    if ($__reqMethod === 'OPTIONS' || $__reqMethod === 'HEAD') {
        http_response_code(204);
        exit;
    }

    $__secPurpose = strtolower((string)($_SERVER['HTTP_SEC_PURPOSE'] ?? $_SERVER['HTTP_PURPOSE'] ?? $_SERVER['HTTP_X_PURPOSE'] ?? ''));
    $__isPrefetch = (
        strpos($__secPurpose, 'prefetch') !== false ||
        strpos($__secPurpose, 'preview') !== false ||
        strpos($__secPurpose, 'prerender') !== false
    );

    $GLOBALS['__salam_api_emitted'] = false;
    register_shutdown_function(static function (): void {
        if (!empty($GLOBALS['__salam_api_emitted'])) {
            return;
        }
        $err = error_get_last();
        if (is_array($err) && in_array((int)($err['type'] ?? 0), [E_ERROR, E_PARSE, E_CORE_ERROR, E_COMPILE_ERROR, E_USER_ERROR], true)) {
            while (function_exists('ob_get_level') && ob_get_level() > 0) {
                @ob_end_clean();
            }
            if (!headers_sent()) {
                http_response_code(500);
                header('Content-Type: application/json; charset=utf-8');
                header('Access-Control-Allow-Origin: *');
            }
            echo json_encode([
                'ok'         => false,
                'status'     => 'server_error',
                'domain'     => 'salam864.shop',
                'error'      => 'Temporary server error while checking SIP balance.',
                'checked_at' => date('Y-m-d H:i:s'),
                'developer'  => function_exists('get_developer_info') ? get_developer_info() : [
                    'name'   => '👤ABDUS•SALAM',
                    'domain' => 'https://salam864.shop/',
                ],
            ], JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
        }
    });
}

function get_developer_info(): array
{
    return [
        'name'     => '👤ABDUS•SALAM',
        'domain'   => 'https://salam864.shop/',
        'phone'    => '✆ 09696590864',
        'telegram' => '🛡️ https://t.me/Salam230864',
        'email'    => '📧 info@salam864.shop',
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
        'key'    => '',
        'format' => 'json',
    ];

    $rawQuery = (string)($_SERVER['QUERY_STRING'] ?? '');
    if ($rawQuery !== '') {
        // Parse colon-delimited query BEFORE rawurldecode so %26 (&) or %3A (:) inside passwords are preserved intact.
        $pattern = '/(?:^|[&:])(domain|host|server|user|username|port|pass|password|key|api_key|token|format):([^&]*?)(?=:(?:domain|host|server|user|username|port|pass|password|key|api_key|token|format):|&|$)/i';
        $sourceStr = (stripos($rawQuery, '%3a') !== false && strpos($rawQuery, ':') === false)
            ? rawurldecode($rawQuery)
            : $rawQuery;
        $needsDecode = ($sourceStr === $rawQuery);
        if (preg_match_all($pattern, $sourceStr, $matches, PREG_SET_ORDER)) {
            foreach ($matches as $m) {
                $k = strtolower($m[1]);
                $val = $needsDecode ? rawurldecode($m[2]) : $m[2];
                if ($k === 'domain' || $k === 'host' || $k === 'server') {
                    $params['domain'] = trim($val);
                } elseif ($k === 'user' || $k === 'username') {
                    $params['user'] = trim($val);
                } elseif ($k === 'port') {
                    $p = (int)$val;
                    if ($p >= 1 && $p <= 65535) {
                        $params['port'] = $p;
                    }
                } elseif ($k === 'pass' || $k === 'password') {
                    $params['pass'] = $val;
                } elseif ($k === 'key' || $k === 'api_key' || $k === 'token') {
                    $params['key'] = trim($val);
                } elseif ($k === 'format') {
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
    foreach (['key', 'api_key', 'token'] as $k) {
        if ($params['key'] === '' && isset($_GET[$k])) {
            $params['key'] = trim((string)$_GET[$k]);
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
        foreach (['key', 'api_key', 'token'] as $k) {
            if ($params['key'] === '' && !empty($postData[$k])) {
                $params['key'] = trim((string)$postData[$k]);
            }
        }
    }

    foreach (['HTTP_X_API_KEY', 'REDIRECT_HTTP_X_API_KEY'] as $hdrKey) {
        if ($params['key'] === '' && !empty($_SERVER[$hdrKey])) {
            $params['key'] = trim((string)$_SERVER[$hdrKey]);
        }
    }
    foreach (['HTTP_AUTHORIZATION', 'REDIRECT_HTTP_AUTHORIZATION'] as $authKey) {
        if ($params['key'] === '' && !empty($_SERVER[$authKey])) {
            $authHdr = trim((string)$_SERVER[$authKey]);
            if (stripos($authHdr, 'Bearer ') === 0) {
                $params['key'] = trim(substr($authHdr, 7));
            }
        }
    }
    if ($params['key'] === '' && function_exists('getallheaders')) {
        $allHdrs = @getallheaders();
        if (is_array($allHdrs)) {
            foreach ($allHdrs as $hk => $hv) {
                $hLower = strtolower(trim((string)$hk));
                $hVal = trim((string)$hv);
                if ($hLower === 'x-api-key' && $hVal !== '') {
                    $params['key'] = $hVal;
                    break;
                }
                if ($hLower === 'authorization' && stripos($hVal, 'Bearer ') === 0) {
                    $params['key'] = trim(substr($hVal, 7));
                    break;
                }
            }
        }
    }
    if ($params['key'] !== '') {
        $params['key'] = rtrim(trim($params['key']), '/');
    }

    if (strpos($params['user'], '@') !== false) {
        [$uPart, $dPart] = explode('@', $params['user'], 2);
        $params['user'] = trim($uPart);
        if ($params['domain'] === '' && trim($dPart) !== '') {
            $params['domain'] = trim($dPart);
        }
    }

    return $params;
}

function find_salam_sqlite_pdo(): ?PDO
{
    if (!class_exists('PDO')) {
        return null;
    }
    $docRoot = rtrim((string)($_SERVER['DOCUMENT_ROOT'] ?? ''), '/\\');
    $dbCandidates = [
        dirname(__DIR__) . '/Salam_Caller/data/salam_admin.sqlite',
        dirname(__DIR__) . '/salam_caller/data/salam_admin.sqlite',
        dirname(__DIR__) . '/admin-panel/data/salam_admin.sqlite',
        dirname(__DIR__) . '/admin/data/salam_admin.sqlite',
        dirname(__DIR__) . '/data/salam_admin.sqlite',
        __DIR__ . '/data/salam_admin.sqlite',
    ];
    if ($docRoot !== '') {
        $dbCandidates[] = $docRoot . '/Salam_Caller/data/salam_admin.sqlite';
        $dbCandidates[] = $docRoot . '/salam_caller/data/salam_admin.sqlite';
        $dbCandidates[] = $docRoot . '/admin-panel/data/salam_admin.sqlite';
        $dbCandidates[] = $docRoot . '/admin/data/salam_admin.sqlite';
        $dbCandidates[] = $docRoot . '/data/salam_admin.sqlite';
    }
    $dbCandidates = array_values(array_unique($dbCandidates));
    foreach ($dbCandidates as $cand) {
        if (is_file($cand) && is_readable($cand)) {
            try {
                $pdo = new PDO('sqlite:' . $cand, null, null, [
                    PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
                    PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
                ]);
                @$pdo->exec('PRAGMA busy_timeout = 3000;');
                return $pdo;
            } catch (Throwable $ignored) {
            }
        }
    }
    return null;
}

function get_sip_api_client_ip(): string
{
    foreach (['HTTP_CF_CONNECTING_IP', 'HTTP_X_FORWARDED_FOR', 'REMOTE_ADDR'] as $k) {
        if (!empty($_SERVER[$k])) {
            $first = trim(explode(',', (string)$_SERVER[$k])[0]);
            if ($first !== '') {
                return substr($first, 0, 64);
            }
        }
    }
    return 'unknown';
}

function enforce_sip_api_access_and_quota(string $providedKey, bool $consumeQuota = true, string $dedupFingerprint = ''): array
{
    $pdo = find_salam_sqlite_pdo();
    if ($pdo === null) {
        return [
            'allowed'     => false,
            'http_code'   => 403,
            'status'      => 'authorities_unavailable',
            'access_mode' => 'locked',
            'error'       => 'Authorities Unavailable — Admin authorization database unavailable.',
        ];
    }

    $readSetting = static function (PDO $db, string $k, string $default = ''): string {
        try {
            $st = $db->prepare('SELECT value FROM settings WHERE key = ? LIMIT 1');
            $st->execute([$k]);
            $v = $st->fetchColumn();
            return $v === false ? $default : (string)$v;
        } catch (Throwable $e) {
            return $default;
        }
    };

    try {
        $apiEnabled = $readSetting($pdo, 'sip_api_enabled', '1');
        $apiMaint = $readSetting($pdo, 'sip_api_maintenance', '0') === '1';
        $apiMaintMsg = trim($readSetting($pdo, 'sip_api_maintenance_msg', 'Balance API is temporarily under maintenance. Please try again later.'));
        if ($apiMaintMsg === '') {
            $apiMaintMsg = 'Balance API is temporarily under maintenance. Please try again later.';
        }
        $rawMode = strtolower(trim($readSetting($pdo, 'sip_api_access_mode', '')));
        if (!in_array($rawMode, ['private_key', 'public_limit', 'public_free', 'maintenance', 'locked'], true)) {
            // Secure-by-default: require key & limit unless Admin explicitly switches to public mode
            $rawMode = 'private_key';
        }
        $isPublicMode = ($rawMode === 'public_free' || $rawMode === 'public_limit');
        $requireKey = ($rawMode === 'private_key');
        $globalLimit = max(0, min(1000000, (int)$readSetting($pdo, 'sip_api_global_limit', '0')));
        $globalUsed = max(0, (int)$readSetting($pdo, 'sip_api_global_used', '0'));
        $masterAppKey = trim($readSetting($pdo, 'sip_api_app_key', ''));
    } catch (Throwable $e) {
        return [
            'allowed'     => false,
            'http_code'   => 403,
            'status'      => 'authorities_unavailable',
            'access_mode' => 'locked',
            'error'       => 'Authorities Unavailable — Unable to verify API authorization.',
        ];
    }

    if ($apiEnabled === '0' || $rawMode === 'locked') {
        return [
            'allowed'     => false,
            'http_code'   => 403,
            'status'      => 'authorities_unavailable',
            'access_mode' => 'locked',
            'error'       => 'Authorities Unavailable — API access is disabled by Administrator.',
        ];
    }

    if ($apiMaint || $rawMode === 'maintenance') {
        return [
            'allowed'     => false,
            'http_code'   => 503,
            'status'      => 'maintenance',
            'access_mode' => 'maintenance',
            'maintenance' => true,
            'error'       => $apiMaintMsg,
        ];
    }

    $providedKey = rtrim(trim($providedKey), '/');

    if (!$consumeQuota) {
        $keyValidForPing = false;
        if ($providedKey !== '') {
            try {
                $ks = $pdo->prepare('SELECT api_key, is_enabled FROM sip_api_keys WHERE api_key = ? LIMIT 1');
                $ks->execute([$providedKey]);
                $kr = $ks->fetch();
                if (is_array($kr) && (int)($kr['is_enabled'] ?? 0) === 1 && hash_equals((string)$kr['api_key'], $providedKey)) {
                    $keyValidForPing = true;
                } elseif ($masterAppKey !== '' && hash_equals($masterAppKey, $providedKey)) {
                    $keyValidForPing = true;
                }
            } catch (Throwable $ignored) {
            }
        }
        $pingQuota = null;
        if ($rawMode === 'public_free') {
            $pingQuota = ['scope' => 'unlimited', 'limit' => 0, 'used' => $globalUsed, 'remaining' => null];
        } elseif ($globalLimit > 0) {
            $pingQuota = [
                'scope'     => 'global',
                'limit'     => $globalLimit,
                'used'      => $globalUsed,
                'remaining' => max(0, $globalLimit - $globalUsed),
            ];
        }
        return [
            'allowed'      => true,
            'access_mode'  => $rawMode,
            'is_public'    => $isPublicMode,
            'require_key'  => $requireKey,
            'key_valid'    => $keyValidForPing,
            'deduplicated' => false,
            'quota'        => $pingQuota,
        ];
    }

    if ($requireKey && $providedKey === '') {
        return [
            'allowed'     => false,
            'http_code'   => 403,
            'status'      => 'authorities_unavailable',
            'access_mode' => $rawMode,
            'error'       => 'Authorities Unavailable — API access requires a valid API Key assigned by Administrator.',
        ];
    }

    // Ensure dedup & keys tables exist safely
    try {
        $pdo->exec('CREATE TABLE IF NOT EXISTS sip_api_dedup (fingerprint TEXT PRIMARY KEY, created_at INTEGER NOT NULL)');
        $pdo->exec('CREATE TABLE IF NOT EXISTS sip_api_keys (id INTEGER PRIMARY KEY AUTOINCREMENT, label TEXT NOT NULL DEFAULT "", api_key TEXT NOT NULL UNIQUE, is_enabled INTEGER NOT NULL DEFAULT 1, request_limit INTEGER NOT NULL DEFAULT 0, used_count INTEGER NOT NULL DEFAULT 0, last_used_at INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL DEFAULT 0)');
    } catch (Throwable $ignored) {
    }

    $now = time();
    $quotaInfo = null;
    $deduplicated = false;
    $inTx = false;
    try {
        $pdo->exec('BEGIN IMMEDIATE');
        $inTx = true;
    } catch (Throwable $e) {
        $inTx = false;
    }

    try {
        // Resolve provided API key (supports sip_api_keys rows + auto-syncs master sip_api_app_key via hash_equals)
        $matchedKeyRow = null;
        if ($providedKey !== '') {
            $keyStmt = $pdo->prepare('SELECT id, api_key, is_enabled, request_limit, used_count FROM sip_api_keys WHERE api_key = ? LIMIT 1');
            $keyStmt->execute([$providedKey]);
            $row = $keyStmt->fetch();
            if (is_array($row) && hash_equals((string)$row['api_key'], $providedKey)) {
                $matchedKeyRow = $row;
            } elseif ($masterAppKey !== '' && hash_equals($masterAppKey, $providedKey)) {
                // Admin saved a Live App Master Key in settings without creating a separate row in sip_api_keys
                try {
                    $pdo->prepare('INSERT OR IGNORE INTO sip_api_keys (label, api_key, is_enabled, request_limit, used_count, last_used_at, created_at) VALUES (?, ?, 1, 0, 0, 0, ?)')
                        ->execute(['Live App Master Key', $masterAppKey, $now]);
                    $keyStmt->execute([$masterAppKey]);
                    $reFetched = $keyStmt->fetch();
                    if (is_array($reFetched)) {
                        $matchedKeyRow = $reFetched;
                    }
                } catch (Throwable $ignored) {
                    $matchedKeyRow = ['id' => 0, 'api_key' => $masterAppKey, 'is_enabled' => 1, 'request_limit' => 0, 'used_count' => 0];
                }
            }

            if ($matchedKeyRow === null) {
                if ($requireKey) {
                    if ($inTx) @$pdo->exec('ROLLBACK');
                    return [
                        'allowed'     => false,
                        'http_code'   => 403,
                        'status'      => 'authorities_unavailable',
                        'access_mode' => $rawMode,
                        'error'       => 'Authorities Unavailable — Invalid or revoked API Key.',
                    ];
                }
                // Public Free mode: ignore unrecognized key and allow access
            } elseif ((int)($matchedKeyRow['is_enabled'] ?? 1) !== 1) {
                if ($requireKey) {
                    if ($inTx) @$pdo->exec('ROLLBACK');
                    return [
                        'allowed'     => false,
                        'http_code'   => 403,
                        'status'      => 'authorities_unavailable',
                        'access_mode' => $rawMode,
                        'error'       => 'Authorities Unavailable — This API Key is disabled by Administrator.',
                    ];
                }
                $matchedKeyRow = null;
            }
        }

        // 1-second server-side duplicate-hit guard (stops simultaneous browser double-hit from charging 2 limits,
        // while intentional refreshes 1+ second later accurately deduct 1 limit each time)
        if ($dedupFingerprint !== '') {
            try {
                $dpStmt = $pdo->prepare('SELECT created_at FROM sip_api_dedup WHERE fingerprint = ? LIMIT 1');
                $dpStmt->execute([$dedupFingerprint]);
                $prevTs = $dpStmt->fetchColumn();
                if ($prevTs !== false && ($now - (int)$prevTs) < 1) {
                    $deduplicated = true;
                } else {
                    $pdo->prepare('INSERT OR REPLACE INTO sip_api_dedup(fingerprint, created_at) VALUES(?, ?)')
                        ->execute([$dedupFingerprint, $now]);
                    if (($now % 10) === 0) {
                        $pdo->prepare('DELETE FROM sip_api_dedup WHERE created_at < ?')->execute([$now - 60]);
                    }
                }
            } catch (Throwable $ignored) {
                $deduplicated = false;
            }
        }

        $curGlobalUsed = max(0, (int)$readSetting($pdo, 'sip_api_global_used', '0'));

        if ($deduplicated) {
            if ($rawMode === 'public_free') {
                $quotaInfo = [
                    'scope'        => 'unlimited',
                    'limit'        => 0,
                    'used'         => $curGlobalUsed,
                    'remaining'    => null,
                    'deduplicated' => true,
                ];
            } elseif ($matchedKeyRow !== null && !$isPublicMode) {
                $kLim = max(0, min(1000000, (int)($matchedKeyRow['request_limit'] ?? 0)));
                $kUsed = max(0, (int)($matchedKeyRow['used_count'] ?? 0));
                if ($kLim > 0) {
                    $quotaInfo = [
                        'scope'        => 'key',
                        'limit'        => $kLim,
                        'used'         => $kUsed,
                        'remaining'    => max(0, $kLim - $kUsed),
                        'deduplicated' => true,
                    ];
                } elseif ($globalLimit > 0) {
                    $quotaInfo = [
                        'scope'        => 'global',
                        'limit'        => $globalLimit,
                        'used'         => $curGlobalUsed,
                        'remaining'    => max(0, $globalLimit - $curGlobalUsed),
                        'deduplicated' => true,
                    ];
                } else {
                    $quotaInfo = ['scope' => 'key', 'limit' => 0, 'used' => $kUsed, 'remaining' => null, 'deduplicated' => true];
                }
            } elseif ($globalLimit > 0) {
                $quotaInfo = [
                    'scope'        => 'global',
                    'limit'        => $globalLimit,
                    'used'         => $curGlobalUsed,
                    'remaining'    => max(0, $globalLimit - $curGlobalUsed),
                    'deduplicated' => true,
                ];
            }
            if ($inTx) {
                $pdo->exec('COMMIT');
            }
            return [
                'allowed'      => true,
                'access_mode'  => $rawMode,
                'is_public'    => $isPublicMode,
                'require_key'  => $requireKey,
                'deduplicated' => true,
                'quota'        => $quotaInfo,
            ];
        }

        // Enforce global cap BEFORE incrementing per-key counter so a rejected global cap doesn't waste a key count
        if ($globalLimit > 0 && $rawMode !== 'public_free' && $curGlobalUsed >= $globalLimit) {
            if ($inTx) @$pdo->exec('ROLLBACK');
            return [
                'allowed'     => false,
                'http_code'   => 429,
                'status'      => 'limit_exceeded',
                'access_mode' => $rawMode,
                'error'       => 'Global API request limit reached (' . $curGlobalUsed . '/' . $globalLimit . '). Contact Admin to increase limit.',
                'quota'       => [
                    'scope'     => 'global',
                    'limit'     => $globalLimit,
                    'used'      => $curGlobalUsed,
                    'remaining' => 0,
                ],
            ];
        }

        $keyLimit = 0;
        $newKeyUsed = 0;
        if ($matchedKeyRow !== null && !$isPublicMode) {
            $keyId = (int)($matchedKeyRow['id'] ?? 0);
            $keyLimit = max(0, min(1000000, (int)($matchedKeyRow['request_limit'] ?? 0)));
            if ($keyId > 0) {
                $updKey = $pdo->prepare('UPDATE sip_api_keys SET used_count = used_count + 1, last_used_at = ? WHERE id = ? AND (request_limit <= 0 OR used_count < request_limit)');
                $updKey->execute([$now, $keyId]);
                if ($updKey->rowCount() === 0) {
                    if ($inTx) @$pdo->exec('ROLLBACK');
                    return [
                        'allowed'     => false,
                        'http_code'   => 429,
                        'status'      => 'limit_exceeded',
                        'access_mode' => $rawMode,
                        'error'       => 'API key request limit reached (' . $keyLimit . '). Contact Admin to increase limit.',
                        'quota'       => [
                            'scope'     => 'key',
                            'limit'     => $keyLimit,
                            'used'      => $keyLimit,
                            'remaining' => 0,
                        ],
                    ];
                }
            }
            $newKeyUsed = (int)($matchedKeyRow['used_count'] ?? 0) + 1;
            if ($keyLimit > 0) {
                $quotaInfo = [
                    'scope'     => 'key',
                    'limit'     => $keyLimit,
                    'used'      => $newKeyUsed,
                    'remaining' => max(0, $keyLimit - $newKeyUsed),
                ];
            }
        }

        $nextGlobalUsed = $curGlobalUsed + 1;
        // Use INSERT OR REPLACE for universal compatibility across all SQLite 3.x versions (including CentOS/CloudLinux cPanel)
        $setStmt = $pdo->prepare("INSERT OR REPLACE INTO settings(key, value) VALUES('sip_api_global_used', ?)");
        $setStmt->execute([(string)$nextGlobalUsed]);

        if ($rawMode === 'public_free') {
            $quotaInfo = [
                'scope'     => 'unlimited',
                'limit'     => 0,
                'used'      => $nextGlobalUsed,
                'remaining' => null,
            ];
        } elseif ($quotaInfo === null && $globalLimit > 0) {
            $quotaInfo = [
                'scope'     => 'global',
                'limit'     => $globalLimit,
                'used'      => $nextGlobalUsed,
                'remaining' => max(0, $globalLimit - $nextGlobalUsed),
            ];
        } elseif ($quotaInfo === null && $matchedKeyRow !== null && !$isPublicMode) {
            $quotaInfo = [
                'scope'     => 'key',
                'limit'     => 0,
                'used'      => $newKeyUsed,
                'remaining' => null,
            ];
        } elseif ($quotaInfo === null) {
            $quotaInfo = [
                'scope'     => 'global',
                'limit'     => 0,
                'used'      => $nextGlobalUsed,
                'remaining' => null,
            ];
        }

        if ($inTx) {
            $pdo->exec('COMMIT');
        }
    } catch (Throwable $e) {
        if ($inTx) {
            @$pdo->exec('ROLLBACK');
        }
    }

    return [
        'allowed'      => true,
        'access_mode'  => $rawMode,
        'is_public'    => $isPublicMode,
        'require_key'  => $requireKey,
        'deduplicated' => false,
        'quota'        => $quotaInfo,
    ];
}

/**
 * Resolves and caches a public IPv4 address for SSRF validation and fast socket reuse.
 */
function resolve_public_ip(string $host): string
{
    static $ipCache = [];
    $h = strtolower(trim($host));
    if ($h === '') {
        return '';
    }
    if (isset($ipCache[$h])) {
        return $ipCache[$h];
    }

    if (filter_var($h, FILTER_VALIDATE_IP) !== false) {
        $ok = filter_var($h, FILTER_VALIDATE_IP, FILTER_FLAG_NO_PRIV_RANGE | FILTER_FLAG_NO_RES_RANGE) !== false;
        $ipCache[$h] = $ok ? $h : '';
        return $ipCache[$h];
    }

    $resolved = '';
    if (function_exists('dns_get_record')) {
        $recs = @dns_get_record($h, DNS_A);
        if (is_array($recs) && !empty($recs[0]['ip'])) {
            $resolved = (string)$recs[0]['ip'];
        }
    }
    if ($resolved === '') {
        $gh = @gethostbyname($h);
        if (is_string($gh) && $gh !== $h && filter_var($gh, FILTER_VALIDATE_IP) !== false) {
            $resolved = $gh;
        }
    }

    if ($resolved === '' || filter_var($resolved, FILTER_VALIDATE_IP, FILTER_FLAG_NO_PRIV_RANGE | FILTER_FLAG_NO_RES_RANGE) === false) {
        $ipCache[$h] = '';
        return '';
    }

    $ipCache[$h] = $resolved;
    return $resolved;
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

    if (resolve_public_ip($host) === '') {
        return '';
    }

    return strtolower($host);
}

/**
 * Resolves a relative href/action URL against a base URL safely.
 */
function resolve_url(string $baseUrl, string $rel): string
{
    $rel = trim(html_entity_decode($rel, ENT_QUOTES | ENT_HTML5, 'UTF-8'));
    if ($rel === '' || $rel === '#') {
        return $baseUrl;
    }
    if (stripos($rel, 'http://') === 0 || stripos($rel, 'https://') === 0) {
        return $rel;
    }
    $parts = @parse_url($baseUrl);
    if (!is_array($parts) || empty($parts['host'])) {
        return $baseUrl;
    }
    $scheme = (string)($parts['scheme'] ?? 'https');
    $host   = (string)$parts['host'];
    $port   = isset($parts['port']) ? ':' . $parts['port'] : '';
    $origin = "{$scheme}://{$host}{$port}";

    if (strpos($rel, '//') === 0) {
        return $scheme . ':' . $rel;
    }
    if (strpos($rel, '/') === 0) {
        return $origin . $rel;
    }
    $basePath = (string)($parts['path'] ?? '/');
    $dir = preg_replace('#/[^/]*$#', '/', $basePath);
    if ($dir === '') {
        $dir = '/';
    }
    return $origin . $dir . $rel;
}

/**
 * Concurrently tests TCP reachability for all candidate base URLs using non-blocking sockets (~1.5s total).
 */
function filter_reachable_hosts_parallel(array $candidates, float $timeoutSec = 1.1): array
{
    $entries = [];
    $sockets = [];
    $dnsBudgetEnd = microtime(true) + 1.8;

    foreach ($candidates as $idx => $baseUrl) {
        if ($idx >= 4 && microtime(true) > $dnsBudgetEnd) {
            break;
        }
        $parts = @parse_url($baseUrl);
        if (!is_array($parts) || empty($parts['host'])) {
            continue;
        }
        $host = strtolower((string)$parts['host']);
        $ip = resolve_public_ip($host);
        if ($ip === '') {
            continue;
        }
        $scheme = strtolower((string)($parts['scheme'] ?? 'https'));
        $port = (int)($parts['port'] ?? ($scheme === 'http' ? 80 : 443));

        $sock = @stream_socket_client(
            "tcp://{$ip}:{$port}",
            $errno,
            $errstr,
            $timeoutSec,
            STREAM_CLIENT_ASYNC_CONNECT | STREAM_CLIENT_CONNECT
        );
        if ($sock) {
            stream_set_blocking($sock, false);
            $key = (int)$sock;
            $sockets[$key] = $sock;
            $entries[$key] = [
                'idx' => $idx,
                'url' => $baseUrl,
            ];
        }
    }

    if (empty($sockets)) {
        return [];
    }

    $liveByIdx = [];
    $end = microtime(true) + $timeoutSec;

    while (!empty($sockets) && microtime(true) < $end) {
        $remaining = max(0.05, $end - microtime(true));
        $sec = (int)floor($remaining);
        $usec = (int)(($remaining - $sec) * 1000000);

        $read = null;
        $write = array_values($sockets);
        $except = array_values($sockets);

        $changed = @stream_select($read, $write, $except, $sec, $usec);
        if ($changed === false) {
            break;
        }
        if ($changed === 0) {
            continue;
        }

        if (is_array($write)) {
            foreach ($write as $wSock) {
                $k = (int)$wSock;
                // Check if TCP handshake actually succeeded using getpeername
                $peer = @stream_socket_get_name($wSock, true);
                if (is_string($peer) && $peer !== '' && isset($entries[$k])) {
                    $liveByIdx[$entries[$k]['idx']] = $entries[$k]['url'];
                }
                @fclose($wSock);
                unset($sockets[$k]);
            }
        }
        if (is_array($except)) {
            foreach ($except as $eSock) {
                $k = (int)$eSock;
                @fclose($eSock);
                unset($sockets[$k]);
            }
        }
    }

    foreach ($sockets as $leftSock) {
        @fclose($leftSock);
    }

    ksort($liveByIdx);
    return array_values($liveByIdx);
}

function merge_cookie_string(string $existing, array $respHeaders): array
{
    $cookieMap = [];
    if ($existing !== '') {
        foreach (explode(';', $existing) as $pair) {
            $kv = explode('=', trim($pair), 2);
            if (count($kv) === 2 && $kv[0] !== '') {
                $cookieMap[$kv[0]] = $kv[1];
            }
        }
    }
    $location = '';
    foreach ($respHeaders as $hl) {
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
    $pairs = [];
    foreach ($cookieMap as $ck => $cv) {
        $pairs[] = "{$ck}={$cv}";
    }
    return [implode('; ', $pairs), $location];
}

function build_curl_handle(array $req, bool $verifySsl, &$respHeaders)
{
    $url = (string)($req['url'] ?? '');
    $method = strtoupper((string)($req['method'] ?? 'GET'));
    $bodyData = $req['body'] ?? null;
    $bodyType = (string)($req['body_type'] ?? 'json');
    $extraHeaders = is_array($req['headers'] ?? null) ? $req['headers'] : [];
    $cookies = (string)($req['cookies'] ?? '');
    $timeout = (int)($req['timeout'] ?? 3);

    $headers = array_merge([
        'Accept: application/json, text/plain, application/xml, text/html, */*',
        'User-Agent: Mozilla/5.0 (Linux; Android 13) SalamCaller-BalanceAPI/4.0',
    ], $extraHeaders);

    $ch = curl_init($url);
    $opts = [
        CURLOPT_RETURNTRANSFER    => true,
        CURLOPT_NOSIGNAL          => true,
        CURLOPT_CONNECTTIMEOUT    => 2,
        CURLOPT_TIMEOUT           => max(2, $timeout),
        CURLOPT_FOLLOWLOCATION    => true,
        CURLOPT_MAXREDIRS         => 3,
        CURLOPT_IPRESOLVE         => CURL_IPRESOLVE_V4,
        CURLOPT_SSL_VERIFYPEER    => $verifySsl,
        CURLOPT_SSL_VERIFYHOST => $verifySsl ? 2 : 0,
        CURLOPT_HEADERFUNCTION => static function ($curl, string $headerLine) use (&$respHeaders): int {
            $respHeaders[] = $headerLine;
            return strlen($headerLine);
        },
    ];

    if ($cookies !== '') {
        $opts[CURLOPT_COOKIE] = $cookies;
    }

    if ($method === 'POST') {
        $opts[CURLOPT_POST] = true;
        if ($bodyType === 'form') {
            $payload = is_array($bodyData) ? http_build_query($bodyData) : (string)($bodyData ?? '');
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
    return $ch;
}

/**
 * Single HTTP request using cURL with SSL fallback, safe redirect handling, and cookie capture.
 */
function http_request(
    string $method,
    string $url,
    $bodyData = null,
    string $bodyType = 'json',
    array $extraHeaders = [],
    string $cookies = '',
    int $redirDepth = 0,
    int $timeout = 4
): array {
    if (!function_exists('curl_init')) {
        return ['ok' => false, 'code' => 0, 'url' => $url, 'body' => '', 'cookies' => $cookies, 'error' => 'cURL extension missing'];
    }

    $urlParts = @parse_url($url);
    $urlHost = (string)($urlParts['host'] ?? '');
    if ($urlHost === '' || sanitize_public_host($urlHost) === '') {
        return ['ok' => false, 'code' => 0, 'url' => $url, 'body' => '', 'cookies' => $cookies, 'error' => 'Blocked non-public target host'];
    }

    $execOne = static function (bool $verifySsl) use ($method, $url, $bodyData, $bodyType, $extraHeaders, $cookies, $timeout): array {
        $respHeaders = [];
        $ch = build_curl_handle([
            'url'       => $url,
            'method'    => $method,
            'body'      => $bodyData,
            'body_type' => $bodyType,
            'headers'   => $extraHeaders,
            'cookies'   => $cookies,
            'timeout'   => $timeout,
        ], $verifySsl, $respHeaders);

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

    $res = $execOne(true);
    if ($res['code'] === 0 && in_array($res['errno'], [35, 51, 60, 77, 83], true)) {
        $res = $execOne(false);
    }

    list($mergedCookies, $location) = merge_cookie_string($cookies, $res['respHeaders']);

    if (in_array($res['code'], [301, 302, 303, 307, 308], true) && $location !== '' && $redirDepth < 4) {
        $nextUrl = resolve_url($url, $location);
        $nextParts = @parse_url($nextUrl);
        $nextHost = (string)($nextParts['host'] ?? '');
        if ($nextHost !== '' && sanitize_public_host($nextHost) !== '') {
            $nextMethod = in_array($res['code'], [301, 302, 303], true) ? 'GET' : $method;
            $nextBody = $nextMethod === 'GET' ? null : $bodyData;
            return http_request($nextMethod, $nextUrl, $nextBody, $bodyType, $extraHeaders, $mergedCookies, $redirDepth + 1, $timeout);
        }
    }

    return [
        'ok'      => $res['ok'],
        'code'    => $res['code'],
        'url'     => $url,
        'body'    => $res['body'],
        'cookies' => $mergedCookies,
        'error'   => $res['error'],
    ];
}

/**
 * Executes a batch of HTTP requests concurrently using curl_multi (~2-3s per batch).
 */
function http_multi_batch(array $requests, int $maxConcurrency = 12, bool $followRedirect = true): array
{
    if (empty($requests)) {
        return [];
    }
    if (!function_exists('curl_multi_init')) {
        $out = [];
        foreach ($requests as $key => $req) {
            $out[$key] = http_request(
                (string)($req['method'] ?? 'GET'),
                (string)$req['url'],
                $req['body'] ?? null,
                (string)($req['body_type'] ?? 'json'),
                is_array($req['headers'] ?? null) ? $req['headers'] : [],
                (string)($req['cookies'] ?? ''),
                0,
                (int)($req['timeout'] ?? 3)
            );
        }
        return $out;
    }

    $results = [];
    $sslRetry = [];
    $chunks = array_chunk($requests, $maxConcurrency, true);

    foreach ($chunks as $chunk) {
        $mh = curl_multi_init();
        $handles = [];
        $headersMap = [];

        foreach ($chunk as $key => $req) {
            $urlParts = @parse_url((string)($req['url'] ?? ''));
            $urlHost = (string)($urlParts['host'] ?? '');
            if ($urlHost === '' || sanitize_public_host($urlHost) === '') {
                $results[$key] = [
                    'ok' => false, 'code' => 0, 'url' => (string)($req['url'] ?? ''),
                    'body' => '', 'cookies' => (string)($req['cookies'] ?? ''), 'error' => 'Blocked host',
                ];
                continue;
            }
            $headersMap[$key] = [];
            $verifySsl = !isset($req['verify_ssl']) || (bool)$req['verify_ssl'];
            $ch = build_curl_handle($req, $verifySsl, $headersMap[$key]);
            $handles[$key] = $ch;
            curl_multi_add_handle($mh, $ch);
        }

        if (!empty($handles)) {
            $running = null;
            do {
                $status = curl_multi_exec($mh, $running);
                if ($running) {
                    curl_multi_select($mh, 0.2);
                }
            } while ($running > 0 && $status === CURLM_OK);

            foreach ($handles as $key => $ch) {
                $req = $chunk[$key];
                $body = curl_multi_getcontent($ch);
                $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
                $errno = curl_errno($ch);
                $err = curl_error($ch);

                curl_multi_remove_handle($mh, $ch);
                curl_close($ch);

                if ($code === 0 && in_array($errno, [35, 51, 60, 77, 83], true) && !isset($req['verify_ssl'])) {
                    $req['verify_ssl'] = false;
                    $sslRetry[$key] = $req;
                    continue;
                }

                list($mergedCookies, $location) = merge_cookie_string((string)($req['cookies'] ?? ''), $headersMap[$key]);
                $results[$key] = [
                    'ok'       => is_string($body) && $code >= 200 && $code < 300,
                    'code'     => $code,
                    'url'      => (string)$req['url'],
                    'body'     => is_string($body) ? $body : '',
                    'cookies'  => $mergedCookies,
                    'location' => $location,
                    'error'    => $err,
                ];
            }
        }
        curl_multi_close($mh);
    }

    // Retry only SSL-failed handles with verify_ssl = false
    if (!empty($sslRetry)) {
        $retryRes = http_multi_batch($sslRetry, $maxConcurrency, $followRedirect);
        foreach ($retryRes as $k => $v) {
            $results[$k] = $v;
        }
    }

    // Follow 1-hop redirects if requested (keeps GET redirects fast)
    if ($followRedirect) {
        $redirBatch = [];
        foreach ($results as $key => $res) {
            if (in_array($res['code'], [301, 302, 303, 307, 308], true) && !empty($res['location'])) {
                $origReq = $requests[$key] ?? [];
                $depth = (int)($origReq['redir_depth'] ?? 0);
                if ($depth < 2) {
                    $nextUrl = resolve_url($res['url'], (string)$res['location']);
                    $nextMethod = in_array($res['code'], [301, 302, 303], true) ? 'GET' : (string)($origReq['method'] ?? 'GET');
                    $redirBatch[$key] = [
                        'url'         => $nextUrl,
                        'method'      => $nextMethod,
                        'body'        => $nextMethod === 'GET' ? null : ($origReq['body'] ?? null),
                        'body_type'   => $origReq['body_type'] ?? 'json',
                        'headers'     => $origReq['headers'] ?? [],
                        'cookies'     => $res['cookies'],
                        'timeout'     => $origReq['timeout'] ?? 3,
                        'redir_depth' => $depth + 1,
                    ];
                }
            }
        }
        if (!empty($redirBatch)) {
            $followed = http_multi_batch($redirBatch, $maxConcurrency, true);
            foreach ($followed as $k => $v) {
                $results[$k] = $v;
            }
        }
    }

    return $results;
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
        'creditlimit', 'main_balance',
    ];
    $currencyKeys = ['currency', 'currency_code', 'unit', 'symbol'];
    $tokenKeys    = ['token', 'access_token', 'jwt', 'auth_token', 'session_id'];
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
        foreach (['data', 'client', 'user', 'account', 'wallet', 'result', 'info', 'rows', 'record', 'response', 'customer'] as $subKey) {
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

function detect_auth_failure_text(string $text): ?string
{
    if (preg_match('/\b(invalid\s+(?:user|username|password|login|pin|credentials|sip)|wrong\s+(?:password|username|pin)|incorrect\s+(?:password|username|credentials)|unauthorized|authentication\s+failed|login\s+failed|access\s+denied)\b/i', $text, $m)) {
        return trim($m[0]);
    }
    return null;
}

/**
 * Extracts balance safely from an authenticated VoIP web portal HTML page (never from unauthenticated login forms).
 */
function extract_authenticated_html_balance(string $html): array
{
    $trimmed = trim($html);
    if ($trimmed === '') {
        return ['balance' => null, 'currency' => '', 'auth_failed' => false, 'message' => null];
    }

    $authFail = detect_auth_failure_text(strip_tags($trimmed));
    // If the page still shows a login password input, it is NOT an authenticated dashboard
    if (preg_match('/<input\b[^>]*type\s*=\s*["\']?password["\']?/i', $trimmed)) {
        return [
            'balance'     => null,
            'currency'    => '',
            'auth_failed' => $authFail !== null,
            'message'     => $authFail,
        ];
    }

    // 1) Check inline JSON / JS props / data-balance attributes
    if (preg_match('/data-(?:balance|credit)\s*=\s*["\']([^"\']{1,40})["\']/i', $trimmed, $dm)) {
        $split = split_amount_currency($dm[1]);
        if ($split !== null) {
            return ['balance' => $split['balance'], 'currency' => $split['currency'], 'auth_failed' => false, 'message' => null];
        }
    }
    if (preg_match('/["\']?(?:current_balance|account_balance|available_balance|user_balance|remaining_credit|balance|credit|wallet)["\']?\s*[:=]\s*["\']?(-?\d+(?:\.\d{1,4})?)["\']?(?:\s*,\s*["\']?currency["\']?\s*[:=]\s*["\']([A-Za-z$৳€£₹]{1,6})["\'])?/i', $trimmed, $jm)) {
        return [
            'balance'     => $jm[1],
            'currency'    => isset($jm[2]) ? strtoupper(trim($jm[2])) : '',
            'auth_failed' => false,
            'message'     => null,
        ];
    }

    // 2) Convert HTML block/cell boundaries to spaces/newlines so tables like <td>Balance</td><td>120.50 BDT</td> match cleanly
    $noScripts = preg_replace('/<(script|style|noscript)\b[^>]*>.*?<\/\1>/is', ' ', $trimmed);
    $spaced = preg_replace('/<\/(?:td|th|div|span|p|li|dd|dt|h[1-6]|label|strong|b|tr)>/i', "\n", (string)$noScripts);
    $plain = html_entity_decode(strip_tags((string)$spaced), ENT_QUOTES | ENT_HTML5, 'UTF-8');
    $plain = preg_replace('/[ \t]+/', ' ', $plain);
    $plain = preg_replace('/\R+/', "\n", (string)$plain);

    $patterns = [
        '/(?:current\s+balance|available\s+balance|account\s+balance|remaining\s+balance|main\s+balance|wallet\s+balance|your\s+balance(?:\s+is)?|remaining\s+credit|sip\s+balance|user\s+balance|talktime)\s*[:=\-\|\s\n]{1,6}([$৳€£₹]?\s*-?\d+(?:,\d{3})*(?:\.\d{1,4})?\s*(?:BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\$|৳|€|£|₹)?)/i',
        '/(?:^|\n)\s*(?:balance|credit|wallet|bal)\s*[:=\-\|\s\n]{1,4}([$৳€£₹]?\s*-?\d+(?:,\d{3})*(?:\.\d{1,4})?\s*(?:BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\$|৳|€|£|₹)?)/im',
    ];
    foreach ($patterns as $pat) {
        if (preg_match($pat, (string)$plain, $pm)) {
            $split = split_amount_currency($pm[1]);
            if ($split !== null) {
                return ['balance' => $split['balance'], 'currency' => $split['currency'], 'auth_failed' => false, 'message' => null];
            }
        }
    }

    return ['balance' => null, 'currency' => '', 'auth_failed' => $authFail !== null, 'message' => $authFail];
}

/**
 * Parses JSON, XML, key=value, authenticated HTML, or plain-text BD VoIP balance responses.
 */
function parse_any_balance_body(string $body, bool $allowHtmlDashboard = false): array
{
    $trimmed = trim($body);
    if ($trimmed === '') {
        return ['balance' => null, 'currency' => '', 'token' => null, 'message' => null, 'auth_failed' => false];
    }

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

    $lower = strtolower($trimmed);
    $isHtmlDoc = (strpos($lower, '<html') !== false || strpos($lower, '<!doctype') !== false);
    if ($isHtmlDoc) {
        if (!$allowHtmlDashboard && strlen($trimmed) > 600) {
            return ['balance' => null, 'currency' => '', 'token' => null, 'message' => null, 'auth_failed' => false];
        }
        if ($allowHtmlDashboard) {
            $htmlRes = extract_authenticated_html_balance($trimmed);
            return [
                'balance'     => $htmlRes['balance'],
                'currency'    => $htmlRes['currency'],
                'token'       => null,
                'message'     => $htmlRes['message'],
                'auth_failed' => $htmlRes['auth_failed'],
            ];
        }
    }

    if (detect_auth_failure_text($trimmed) !== null) {
        return ['balance' => null, 'currency' => '', 'token' => null, 'message' => substr(strip_tags($trimmed), 0, 140), 'auth_failed' => true];
    }

    // 2) XML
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

    // 3) Key=Value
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

    // 4) Plain text labeled balance
    $plain = trim(strip_tags($trimmed));
    if (preg_match('/(?:current\s+balance|account\s+balance|your\s+balance(?:\s+is)?|remaining\s+balance|available\s+balance|balance|credit|talktime|bal)\s*(?:is|[:=\-])\s*([$৳€£₹]?\s*-?\d+(?:,\d{3})*(?:\.\d+)?\s*(?:BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\$|৳)?)/i', $plain, $pm)) {
        $split = split_amount_currency($pm[1]);
        if ($split !== null) {
            return ['balance' => $split['balance'], 'currency' => $split['currency'], 'token' => null, 'message' => null, 'auth_failed' => false];
        }
    }

    // 5) Pure scalar response ("125.50" / "125.50 BDT")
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
            $parsed = parse_any_balance_body($body, false);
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
 * RFC 3261 SIP REGISTER Digest probe over UDP with TCP fallback, real bound local IP/port,
 * proper Contact header, and immediate SUBSCRIBE (Event: balance).
 */
function probe_sip_register_transport(string $transport, string $resolvedIp, string $domain, int $port, string $user, string $pass): array
{
    $protoLower = strtolower($transport) === 'tcp' ? 'tcp' : 'udp';
    $protoUpper = strtoupper($protoLower);

    $sock = @stream_socket_client("{$protoLower}://{$resolvedIp}:{$port}", $errno, $errstr, 0.85);
    if (!$sock) {
        return [
            'reachable'   => false,
            'status_code' => 0,
            'auth_valid'  => null,
            'balance'     => null,
            'currency'    => '',
            'message'     => "SIP {$protoUpper} unreachable ({$errstr})",
        ];
    }

    stream_set_timeout($sock, 0, 850000);

    $localAddr = @stream_socket_get_name($sock, false);
    $localIp = '127.0.0.1';
    $localPort = 5060;
    if (is_string($localAddr) && strpos($localAddr, ':') !== false) {
        $lastColon = strrpos($localAddr, ':');
        if ($lastColon !== false) {
            $candIp = trim(substr($localAddr, 0, $lastColon), '[]');
            $candPort = (int)substr($localAddr, $lastColon + 1);
            if ($candIp !== '' && $candIp !== '0.0.0.0') {
                $localIp = $candIp;
            }
            if ($candPort > 0) {
                $localPort = $candPort;
            }
        }
    }

    $branch1 = 'z9hG4bK-' . substr(md5(uniqid('', true)), 0, 12);
    $callId  = substr(md5(uniqid((string)mt_rand(), true)), 0, 16) . '@' . $domain;
    $tag     = substr(md5(uniqid('', true)), 0, 8);

    $buildRegister = static function (int $cseq, string $branch, int $expiresSec = 60, string $authHeader = '') use ($protoUpper, $protoLower, $domain, $port, $user, $localIp, $localPort, $callId, $tag): string {
        $msg  = "REGISTER sip:{$domain}:{$port} SIP/2.0\r\n";
        $msg .= "Via: SIP/2.0/{$protoUpper} {$localIp}:{$localPort};branch={$branch};rport\r\n";
        $msg .= "Max-Forwards: 70\r\n";
        $msg .= "From: <sip:{$user}@{$domain}>;tag={$tag}\r\n";
        $msg .= "To: <sip:{$user}@{$domain}>\r\n";
        $msg .= "Call-ID: {$callId}\r\n";
        $msg .= "CSeq: {$cseq} REGISTER\r\n";
        $msg .= "Contact: <sip:{$user}@{$localIp}:{$localPort};transport={$protoLower}>\r\n";
        $msg .= "Allow: INVITE, ACK, CANCEL, OPTIONS, BYE, REGISTER, SUBSCRIBE, NOTIFY\r\n";
        $msg .= "User-Agent: SalamCaller-API/4.0\r\n";
        if ($authHeader !== '') {
            $msg .= $authHeader . "\r\n";
        }
        $msg .= "Expires: {$expiresSec}\r\n";
        $msg .= "Content-Length: 0\r\n\r\n";
        return $msg;
    };

    $buildDigestLine = static function (string $method, string $uri, string $chalHeader, string $headerName) use ($domain, $user, $pass): string {
        preg_match('/realm="([^"]*)"/i', $chalHeader, $mRealm);
        preg_match('/nonce="([^"]*)"/i', $chalHeader, $mNonce);
        preg_match('/opaque="([^"]*)"/i', $chalHeader, $mOpaque);
        preg_match('/qop="([^"]*)"/i', $chalHeader, $mQop);

        $realm = $mRealm[1] ?? $domain;
        $nonce = $mNonce[1] ?? '';
        $ha1 = md5("{$user}:{$realm}:{$pass}");
        $ha2 = md5("{$method}:{$uri}");
        $qopList = isset($mQop[1]) ? array_map('trim', explode(',', $mQop[1])) : [];
        if (in_array('auth', $qopList, true)) {
            $nc = '00000001';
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
        return $authLine;
    };

    fwrite($sock, $buildRegister(1, $branch1, 60));
    $resp1 = @fread($sock, 4096);
    if (!is_string($resp1) || $resp1 === '') {
        fclose($sock);
        return [
            'reachable'   => false,
            'status_code' => 0,
            'auth_valid'  => null,
            'balance'     => null,
            'currency'    => '',
            'message'     => "No SIP {$protoUpper} response",
        ];
    }

    $sipBal = extract_sip_packet_balance($resp1);

    preg_match('/^SIP\/2\.0\s+(\d{3})\s+([^\r\n]*)/i', $resp1, $statusMatch);
    $code1 = isset($statusMatch[1]) ? (int)$statusMatch[1] : 0;

    if ($code1 === 401 || $code1 === 407) {
        $headerName = ($code1 === 407) ? 'Proxy-Authorization' : 'Authorization';
        if (preg_match('/(?:WWW|Proxy)-Authenticate:\s*Digest\s+([^\r\n]+)/i', $resp1, $authMatch)) {
            $chal = $authMatch[1];
            $uri = "sip:{$domain}:{$port}";
            $authLine = $buildDigestLine('REGISTER', $uri, $chal, $headerName);

            $branch2 = 'z9hG4bK-' . substr(md5(uniqid('', true)), 0, 12);
            fwrite($sock, $buildRegister(2, $branch2, 60, $authLine));
            $resp2 = @fread($sock, 4096);

            if (is_string($resp2) && preg_match('/^SIP\/2\.0\s+(\d{3})\s+([^\r\n]*)/i', $resp2, $st2)) {
                $code2 = (int)$st2[1];
                if ($sipBal === null) {
                    $sipBal = extract_sip_packet_balance($resp2);
                }

                if ($code2 >= 200 && $code2 < 300 && $sipBal === null) {
                    stream_set_timeout($sock, 0, 750000);
                    $subTarget = "sip:{$user}@{$domain}";
                    $subCallId = substr(md5(uniqid((string)mt_rand(), true)), 0, 16) . '@' . $domain;
                    $buildSubscribe = static function (int $scseq, string $subAuth = '') use ($protoUpper, $protoLower, $domain, $user, $localIp, $localPort, $tag, $subTarget, $subCallId): string {
                        $sBranch = 'z9hG4bK-' . substr(md5(uniqid('', true)), 0, 12);
                        $sMsg  = "SUBSCRIBE {$subTarget} SIP/2.0\r\n";
                        $sMsg .= "Via: SIP/2.0/{$protoUpper} {$localIp}:{$localPort};branch={$sBranch};rport\r\n";
                        $sMsg .= "Max-Forwards: 70\r\n";
                        $sMsg .= "From: <sip:{$user}@{$domain}>;tag={$tag}\r\n";
                        $sMsg .= "To: <{$subTarget}>\r\n";
                        $sMsg .= "Call-ID: {$subCallId}\r\n";
                        $sMsg .= "CSeq: {$scseq} SUBSCRIBE\r\n";
                        $sMsg .= "Contact: <sip:{$user}@{$localIp}:{$localPort};transport={$protoLower}>\r\n";
                        $sMsg .= "Event: balance\r\n";
                        $sMsg .= "Expires: 0\r\n";
                        $sMsg .= "Accept: application/json, text/plain, application/xml\r\n";
                        $sMsg .= "User-Agent: SalamCaller-API/4.0\r\n";
                        if ($subAuth !== '') {
                            $sMsg .= $subAuth . "\r\n";
                        }
                        $sMsg .= "Content-Length: 0\r\n\r\n";
                        return $sMsg;
                    };

                    fwrite($sock, $buildSubscribe(3));
                    for ($i = 0; $i < 3; $i++) {
                        $extraPkt = @fread($sock, 4096);
                        if (!is_string($extraPkt) || $extraPkt === '') {
                            break;
                        }
                        $sipBal = extract_sip_packet_balance($extraPkt);
                        if ($sipBal !== null) {
                            break;
                        }
                        if (preg_match('/^SIP\/2\.0\s+(401|407)\s+/i', $extraPkt, $subSt) &&
                            preg_match('/(?:WWW|Proxy)-Authenticate:\s*Digest\s+([^\r\n]+)/i', $extraPkt, $subChal)) {
                            $sHdrName = ((int)$subSt[1] === 407) ? 'Proxy-Authorization' : 'Authorization';
                            $sAuthLine = $buildDigestLine('SUBSCRIBE', $subTarget, $subChal[1], $sHdrName);
                            fwrite($sock, $buildSubscribe(4, $sAuthLine));
                        }
                    }

                    // Clean unregister after probe
                    $branchUnreg = 'z9hG4bK-' . substr(md5(uniqid('', true)), 0, 12);
                    @fwrite($sock, $buildRegister(5, $branchUnreg, 0, $authLine));
                }

                fclose($sock);
                return [
                    'reachable'   => true,
                    'status_code' => $code2,
                    'auth_valid'  => ($code2 >= 200 && $code2 < 300),
                    'balance'     => $sipBal['balance'] ?? null,
                    'currency'    => $sipBal['currency'] ?? '',
                    'message'     => "SIP {$protoUpper} {$code2} " . trim($st2[2]),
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
        'message'     => isset($statusMatch[0]) ? "SIP {$protoUpper}: " . trim($statusMatch[0]) : "Unknown SIP {$protoUpper} response",
    ];
}

function probe_sip_register(string $domain, int $port, string $user, string $pass): array
{
    $resolvedIp = resolve_public_ip($domain);
    if ($resolvedIp === '') {
        return [
            'reachable'   => false,
            'status_code' => 0,
            'auth_valid'  => null,
            'balance'     => null,
            'currency'    => '',
            'message'     => "DNS failed for {$domain}",
            'udp_detail'  => 'DNS resolution failed',
            'tcp_detail'  => 'Skipped',
        ];
    }

    $udp = probe_sip_register_transport('udp', $resolvedIp, $domain, $port, $user, $pass);
    if ($udp['reachable']) {
        $udp['udp_detail'] = $udp['message'];
        $udp['tcp_detail'] = 'Not needed';
        return $udp;
    }

    $tcp = probe_sip_register_transport('tcp', $resolvedIp, $domain, $port, $user, $pass);
    $tcp['udp_detail'] = $udp['message'];
    $tcp['tcp_detail'] = $tcp['message'];

    if (!$tcp['reachable']) {
        $tcp['message'] = "No SIP UDP/TCP response on {$domain}:{$port} (cPanel hosting firewall likely blocks outbound port {$port})";
    }
    return $tcp;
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
    $root = '';
    if (!$isIp) {
        $parts = explode('.', $domain);
        $prefixes = ['sip', 'voip', 'pbx', 'voice', 'sbc', 'switch', 'proxy', 'server', 'sip1', 'sip2', 'gw', 'dialer', 's1', 's2'];
        if (count($parts) >= 3 && in_array($parts[0], $prefixes, true)) {
            $root = implode('.', array_slice($parts, 1));
            // Check root domain right away (e.g. sip.amarip.net -> amarip.net)
            $hosts[] = "https://{$root}";
            $hosts[] = "http://{$root}";
            foreach (['billing', 'portal', 'my', 'panel', 'user', 'client', 'app', 'voip', 'account', 'cp', 'reseller'] as $sub) {
                $hosts[] = "https://{$sub}.{$root}";
                $hosts[] = "http://{$sub}.{$root}";
            }
        } else {
            foreach (['billing', 'portal', 'my', 'panel', 'user', 'client'] as $sub) {
                $hosts[] = "https://{$sub}.{$domain}";
                $hosts[] = "http://{$sub}.{$domain}";
            }
        }
    }

    // Alternate VoIP billing/portal ports (Semux, VOS3000, Web panels)
    $hosts[] = 'https://' . $domain . ':8443';
    $hosts[] = 'http://' . $domain . ':8080';
    $hosts[] = 'https://' . $domain . ':8887';
    $hosts[] = 'http://' . $domain . ':8887';
    $hosts[] = 'http://' . $domain . ':8000';
    $hosts[] = 'http://' . $domain . ':8888';
    $hosts[] = 'https://' . $domain . ':6454';
    if ($root !== '') {
        $hosts[] = 'http://' . $root . ':8080';
        $hosts[] = 'https://' . $root . ':8443';
    }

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

/**
 * Parses an HTML page's <form> containing a password field, submits credentials with CSRF + cookies,
 * and checks both the POST result and dashboard links for account balance.
 */
function attempt_portal_form_login(string $pageUrl, string $html, string $cookies, string $user, string $pass, string $domain): array
{
    $out = ['found' => false, 'balance' => null, 'currency' => '', 'auth_failed' => false, 'message' => null, 'api_hints' => [], 'protection' => ''];

    // Detect Cloudflare / Bot protection / Captcha
    $lowerHtml = strtolower($html);
    if (strpos($lowerHtml, 'cf-browser-verification') !== false || strpos($lowerHtml, 'just a moment') !== false || strpos($lowerHtml, 'cf_chl_') !== false) {
        $out['protection'] = 'Cloudflare anti-bot challenge detected on portal';
    } elseif (strpos($lowerHtml, 'g-recaptcha') !== false || strpos($lowerHtml, 'h-captcha') !== false || strpos($lowerHtml, 'turnstile') !== false) {
        $out['protection'] = 'CAPTCHA required by web portal login';
    }

    // Discover API path hints embedded in page HTML/scripts
    if (preg_match_all('/["\'](\/[a-zA-Z0-9_\/-]*(?:api|mobile|user|auth|client|balance|account)[a-zA-Z0-9_\/-]{1,60})["\']/', $html, $hm)) {
        foreach ($hm[1] as $hint) {
            if (stripos($hint, 'login') !== false || stripos($hint, 'balance') !== false || stripos($hint, 'profile') !== false) {
                $out['api_hints'][] = $hint;
            }
        }
        $out['api_hints'] = array_values(array_unique(array_slice($out['api_hints'], 0, 6)));
    }

    // Extract <meta name="csrf-token" content="...">
    $metaCsrf = '';
    if (preg_match('/<meta\b[^>]*name\s*=\s*["\']csrf-token["\'][^>]*content\s*=\s*["\']([^"\']+)["\']/i', $html, $mm) ||
        preg_match('/<meta\b[^>]*content\s*=\s*["\']([^"\']+)["\'][^>]*name\s*=\s*["\']csrf-token["\']/i', $html, $mm)) {
        $metaCsrf = html_entity_decode($mm[1], ENT_QUOTES | ENT_HTML5, 'UTF-8');
    }

    // Locate login <form> containing a password input
    if (!preg_match_all('/<form\b([^>]*)>(.*?)<\/form>/is', $html, $forms, PREG_SET_ORDER)) {
        return $out;
    }

    $targetFormAttrs = '';
    $targetFormBody = '';
    foreach ($forms as $f) {
        if (preg_match('/type\s*=\s*["\']?password["\']?/i', $f[2])) {
            $targetFormAttrs = $f[1];
            $targetFormBody = $f[2];
            break;
        }
    }
    if ($targetFormBody === '') {
        return $out;
    }

    $action = '';
    if (preg_match('/action\s*=\s*["\']([^"\']*)["\']/i', $targetFormAttrs, $am)) {
        $action = $am[1];
    }
    $formUrl = resolve_url($pageUrl, $action);

    $method = 'POST';
    if (preg_match('/method\s*=\s*["\']([^"\']*)["\']/i', $targetFormAttrs, $mtm)) {
        if (strtoupper(trim($mtm[1])) === 'GET') {
            $method = 'GET';
        }
    }

    $fields = [];
    $userField = '';
    $passField = '';
    $domainField = '';

    if (preg_match_all('/<input\b([^>]+)>/is', $targetFormBody, $inputs)) {
        foreach ($inputs[1] as $inAttrs) {
            if (!preg_match('/\bname\s*=\s*["\']([^"\']+)["\']/i', $inAttrs, $nm)) {
                continue;
            }
            $name = html_entity_decode($nm[1], ENT_QUOTES | ENT_HTML5, 'UTF-8');
            $type = 'text';
            if (preg_match('/\btype\s*=\s*["\']?([a-zA-Z0-9_-]+)["\']?/i', $inAttrs, $tm)) {
                $type = strtolower($tm[1]);
            }
            $val = '';
            if (preg_match('/\bvalue\s*=\s*["\']([^"\']*)["\']/i', $inAttrs, $vm)) {
                $val = html_entity_decode($vm[1], ENT_QUOTES | ENT_HTML5, 'UTF-8');
            }

            if ($type === 'hidden') {
                $fields[$name] = $val;
            } elseif ($type === 'password' && $passField === '') {
                $passField = $name;
            } elseif ($type === 'submit' || $type === 'button') {
                $fields[$name] = $val !== '' ? $val : 'Login';
            } elseif (in_array($type, ['text', 'email', 'tel', 'number'], true)) {
                $lName = strtolower($name);
                if (strpos($lName, 'domain') !== false || strpos($lName, 'server') !== false || strpos($lName, 'host') !== false) {
                    $domainField = $name;
                } elseif (strpos($lName, 'pass') !== false || strpos($lName, 'pwd') !== false) {
                    if ($passField === '') {
                        $passField = $name;
                    }
                } elseif ($userField === '') {
                    $userField = $name;
                }
            }
        }
    }

    if ($userField === '') {
        $userField = 'username';
    }
    if ($passField === '') {
        $passField = 'password';
    }
    $fields[$userField] = $user;
    $fields[$passField] = $pass;
    if ($domainField !== '') {
        $fields[$domainField] = $domain;
    }
    if ($metaCsrf !== '' && !isset($fields['_token']) && !isset($fields['csrf_token'])) {
        $fields['_token'] = $metaCsrf;
    }

    $parts = @parse_url($pageUrl);
    $origin = (isset($parts['scheme'], $parts['host']))
        ? $parts['scheme'] . '://' . $parts['host'] . (isset($parts['port']) ? ':' . $parts['port'] : '')
        : '';

    $extraHeaders = [];
    if ($origin !== '') {
        $extraHeaders[] = 'Origin: ' . $origin;
        $extraHeaders[] = 'Referer: ' . $pageUrl;
    }
    if ($metaCsrf !== '') {
        $extraHeaders[] = 'X-CSRF-TOKEN: ' . $metaCsrf;
    }

    $submitUrl = $formUrl;
    if ($method === 'GET') {
        $sep = strpos($submitUrl, '?') === false ? '?' : '&';
        $resp = http_request('GET', $submitUrl . $sep . http_build_query($fields), null, 'form', $extraHeaders, $cookies, 0, 4);
    } else {
        $resp = http_request('POST', $submitUrl, $fields, 'form', $extraHeaders, $cookies, 0, 4);
    }

    if ($resp['ok'] && trim($resp['body']) !== '') {
        $parsed = parse_any_balance_body($resp['body'], true);
        if ($parsed['balance'] !== null) {
            $out['found'] = true;
            $out['balance'] = $parsed['balance'];
            $out['currency'] = $parsed['currency'];
            return $out;
        }
        if ($parsed['auth_failed']) {
            $out['auth_failed'] = true;
            $out['message'] = $parsed['message'] ?: 'Portal rejected SIP credentials';
            return $out;
        }

        // If cookies changed (authenticated session) and login password input is gone, check dashboard links!
        if ($resp['cookies'] !== '' && $origin !== '' &&
            !preg_match('/<input\b[^>]*type\s*=\s*["\']?password["\']?/i', $resp['body'])) {
            $dashUrls = [];
            if (preg_match_all('/<a\b[^>]*href\s*=\s*["\']([^"\']+)["\']/i', $resp['body'], $links)) {
                foreach ($links[1] as $href) {
                    if (preg_match('/(dashboard|balance|account|profile|home|wallet|sip|credit)/i', $href)) {
                        $dashUrls[] = resolve_url($resp['url'], $href);
                    }
                }
            }
            foreach (['/dashboard', '/home', '/user/dashboard', '/user/profile', '/profile', '/account', '/balance'] as $dp) {
                $dashUrls[] = $origin . $dp;
            }
            $dashUrls = array_values(array_unique(array_slice($dashUrls, 0, 5)));
            $dashBatch = [];
            foreach ($dashUrls as $i => $du) {
                $dashBatch["d_{$i}"] = [
                    'url'     => $du,
                    'method'  => 'GET',
                    'cookies' => $resp['cookies'],
                    'timeout' => 3,
                ];
            }
            $dashResults = http_multi_batch($dashBatch, 5, true);
            foreach ($dashResults as $dr) {
                if ($dr['ok'] && trim($dr['body']) !== '') {
                    $dp = parse_any_balance_body($dr['body'], true);
                    if ($dp['balance'] !== null) {
                        $out['found'] = true;
                        $out['balance'] = $dp['balance'];
                        $out['currency'] = $dp['currency'];
                        return $out;
                    }
                }
            }
        }
    }

    return $out;
}

function fetch_live_sip_balance(string $domain, string $user, int $port, string $pass): array
{
    $startTime = microtime(true);
    // Keep total execution strictly under ~11s so Android apps & browsers never hit SocketTimeout (HTTP 0)
    $deadline = $startTime + 10.5;

    // Step 0: Ultra-fast parallel probe on primary SIP host (returns live balance in <1.5s for AmarIP/WebVoice/JSON panels)
    $fastBases = ['https://' . $domain];
    if (strpos($domain, 'webvoice') !== false || $domain === '103.129.202.202') {
        array_unshift($fastBases, 'https://billing.webvoice.net');
    }
    $fastCreds = [
        'username'     => $user,
        'user'         => $user,
        'login'        => $user,
        'sip_username' => $user,
        'password'     => $pass,
        'pass'         => $pass,
        'domain'       => $domain,
        'port'         => $port,
    ];
    $fastUEnc = rawurlencode($user);
    $fastPEnc = rawurlencode($pass);
    $fastBatch = [];
    $fastBaseMap = [];
    foreach ($fastBases as $fi => $fb) {
        foreach (['/api/mobile/login', '/api/mobile/balance', '/api/login', '/api/balance'] as $pi => $pp) {
            $fk = "fj_{$fi}_{$pi}";
            $fastBaseMap[$fk] = $fb;
            $fastBatch[$fk] = [
                'url'       => $fb . $pp,
                'method'    => 'POST',
                'body'      => $fastCreds,
                'body_type' => 'json',
                'timeout'   => 2,
            ];
        }
        foreach (['/getbalance.php', '/balance.php'] as $gi => $gp) {
            $fk = "fg_{$fi}_{$gi}";
            $fastBaseMap[$fk] = $fb;
            $fastBatch[$fk] = [
                'url'     => $fb . $gp . "?user={$fastUEnc}&pass={$fastPEnc}",
                'method'  => 'GET',
                'timeout' => 2,
            ];
        }
    }
    $fastRes = http_multi_batch($fastBatch, 12, true);
    $fastTokens = [];
    foreach ($fastRes as $fk => $fr) {
        if (!empty($fr['ok']) && trim((string)$fr['body']) !== '') {
            $fp = parse_any_balance_body((string)$fr['body'], false);
            if ($fp['balance'] !== null) {
                return make_success_response($domain, $user, $port, (string)$fp['balance'], (string)$fp['currency'], strpos($fk, 'fg_') === 0 ? 'http_get_fast' : 'http_json_fast');
            }
            if ($fp['token'] !== null && isset($fastBaseMap[$fk])) {
                $fb = $fastBaseMap[$fk];
                foreach (['/api/mobile/balance', '/api/mobile/profile', '/api/balance', '/api/user/balance'] as $tp) {
                    $fastTokens[] = [
                        'url'     => $fb . $tp,
                        'method'  => 'GET',
                        'headers' => [
                            'Authorization: Bearer ' . $fp['token'],
                            'access_token: ' . $fp['token'],
                        ],
                        'cookies' => (string)($fr['cookies'] ?? ''),
                        'timeout' => 2,
                    ];
                }
            }
        }
    }
    if (!empty($fastTokens)) {
        $ftRes = http_multi_batch($fastTokens, 8, true);
        foreach ($ftRes as $ftr) {
            if (!empty($ftr['ok']) && trim((string)$ftr['body']) !== '') {
                $ftp = parse_any_balance_body((string)$ftr['body'], true);
                if ($ftp['balance'] !== null) {
                    return make_success_response($domain, $user, $port, (string)$ftp['balance'], (string)$ftp['currency'], 'http_bearer_fast');
                }
            }
        }
    }

    // Step 1: Fast RFC 3261 SIP probe (UDP 0.85s + TCP 0.85s fallback) so we know live SIP reachability quickly
    $sipProbe = probe_sip_register($domain, $port, $user, $pass);
    if ($sipProbe['balance'] !== null) {
        return make_success_response($domain, $user, $port, (string)$sipProbe['balance'], (string)($sipProbe['currency'] ?? ''), 'sip_protocol');
    }

    // Step 2: Parallel non-blocking host + port discovery (bounded ~1.8s DNS + 1.0s TCP)
    $allHosts = build_candidate_hosts($domain);
    $reachableHosts = filter_reachable_hosts_parallel($allHosts, 1.0);
    $topHosts = array_slice($reachableHosts, 0, 3);
    if (empty($topHosts)) {
        $topHosts = array_slice($allHosts, 0, 2);
    }

    $lastError = 'No billing API returned balance';
    $authFailedMsg = '';
    $portalProtection = '';
    $httpSummary = [];
    $discoveredApiHints = [];

    // Step 3: Fetch login/home pages on top web hosts in parallel -> smart HTML form login + API hint extraction
    if (!empty($topHosts) && microtime(true) < ($deadline - 4.0)) {
        $portalReqs = [];
        foreach (array_slice($topHosts, 0, 3) as $hIdx => $baseUrl) {
            foreach (['', '/login', '/user/login', '/auth/login', '/portal'] as $pIdx => $pPath) {
                $portalReqs["p_{$hIdx}_{$pIdx}"] = [
                    'url'     => $baseUrl . $pPath,
                    'method'  => 'GET',
                    'timeout' => 3,
                ];
            }
        }
        $portalPages = http_multi_batch($portalReqs, 12, true);
        $triedFormTargets = [];

        foreach ($portalPages as $k => $page) {
            if ($page['code'] > 0) {
                $parts = @parse_url($page['url']);
                $hostLabel = ($parts['scheme'] ?? 'http') . '://' . ($parts['host'] ?? '') . (isset($parts['port']) ? ':' . $parts['port'] : '');
                $httpSummary[$hostLabel][] = $page['code'];
            }
            if ($page['ok'] && trim($page['body']) !== '') {
                $directJson = parse_any_balance_body($page['body'], false);
                if ($directJson['balance'] !== null) {
                    return make_success_response($domain, $user, $port, $directJson['balance'], $directJson['currency'], 'http_portal');
                }
                if (stripos($page['body'], '<form') !== false) {
                    // Deduplicate by final URL + form presence
                    $urlKey = explode('?', $page['url'], 2)[0];
                    if (isset($triedFormTargets[$urlKey])) {
                        continue;
                    }
                    $triedFormTargets[$urlKey] = true;

                    $formRes = attempt_portal_form_login($page['url'], $page['body'], $page['cookies'], $user, $pass, $domain);
                    if (!empty($formRes['api_hints'])) {
                        $discoveredApiHints = array_merge($discoveredApiHints, $formRes['api_hints']);
                    }
                    if (!empty($formRes['protection']) && $portalProtection === '') {
                        $portalProtection = $formRes['protection'];
                    }
                    if ($formRes['found']) {
                        return make_success_response($domain, $user, $port, (string)$formRes['balance'], (string)$formRes['currency'], 'portal_form');
                    }
                    if ($formRes['auth_failed'] && !empty($formRes['message'])) {
                        $authFailedMsg = $formRes['message'];
                    }
                }
            }
        }
    }

    // Step 4: Parallel JSON POST API probing via curl_multi across top hosts
    $jsonEndpoints = array_values(array_unique(array_merge(
        $discoveredApiHints,
        [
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
        ]
    )));

    $credJsonPayload = [
        'username'     => $user,
        'user'         => $user,
        'login'        => $user,
        'sip_username' => $user,
        'password'     => $pass,
        'pass'         => $pass,
        'domain'       => $domain,
        'port'         => $port,
    ];

    if (!empty($topHosts) && microtime(true) < ($deadline - 3.0)) {
        $jsonBatch = [];
        $baseByKey = [];
        foreach (array_slice($topHosts, 0, 3) as $hIdx => $baseUrl) {
            foreach ($jsonEndpoints as $eIdx => $ep) {
                $key = "j_{$hIdx}_{$eIdx}";
                $baseByKey[$key] = $baseUrl;
                $jsonBatch[$key] = [
                    'url'       => $baseUrl . $ep,
                    'method'    => 'POST',
                    'body'      => $credJsonPayload,
                    'body_type' => 'json',
                    'timeout'   => 3,
                ];
            }
        }

        $jsonResults = http_multi_batch($jsonBatch, 14, true);
        $followTokenBatches = [];

        foreach ($jsonResults as $key => $res) {
            if ($res['code'] > 0) {
                $httpSummary[$baseByKey[$key]][] = $res['code'];
            }
            if ($res['code'] === 401 || $res['code'] === 403) {
                $p = parse_any_balance_body($res['body'], false);
                if ($p['message']) {
                    $authFailedMsg = $p['message'];
                }
                continue;
            }
            if (!$res['ok'] || trim($res['body']) === '') {
                if ($res['error'] !== '' && $lastError === 'No billing API returned balance') {
                    $lastError = $res['error'];
                }
                continue;
            }

            $parsed = parse_any_balance_body($res['body'], false);
            if ($parsed['auth_failed']) {
                $authFailedMsg = $parsed['message'] ?: ($authFailedMsg !== '' ? $authFailedMsg : 'Login rejected by SIP server');
                continue;
            }
            if ($parsed['balance'] !== null) {
                return make_success_response($domain, $user, $port, $parsed['balance'], $parsed['currency'], 'http_json');
            }
            if ($parsed['token'] !== null) {
                $bUrl = $baseByKey[$key];
                foreach (['/api/mobile/balance', '/api/mobile/profile', '/api/mobile/user', '/api/balance', '/api/user/balance', '/api/user', '/api/profile', '/api/v1/balance', '/api/v1/profile'] as $fp) {
                    $followTokenBatches[] = [
                        'url'     => $bUrl . $fp,
                        'method'  => 'GET',
                        'headers' => [
                            'Authorization: Bearer ' . $parsed['token'],
                            'access_token: ' . $parsed['token'],
                        ],
                        'cookies' => $res['cookies'],
                        'timeout' => 3,
                    ];
                }
            }
        }

        if (!empty($followTokenBatches) && microtime(true) < $deadline) {
            $followRes = http_multi_batch($followTokenBatches, 10, true);
            foreach ($followRes as $fr) {
                if ($fr['ok'] && trim($fr['body']) !== '') {
                    $fpParsed = parse_any_balance_body($fr['body'], true);
                    if ($fpParsed['balance'] !== null) {
                        return make_success_response($domain, $user, $port, $fpParsed['balance'], $fpParsed['currency'], 'http_bearer');
                    }
                }
            }
        }
    }

    // Step 5: Parallel GET Query APIs (iTelSwitch, VoipSwitch, A2Billing, BD PHP Billing Scripts)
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

    $uEnc = rawurlencode($user);
    $pEnc = rawurlencode($pass);

    if (!empty($topHosts) && microtime(true) < ($deadline - 2.0)) {
        $qBatch = [];
        foreach (array_slice($topHosts, 0, 3) as $hIdx => $baseUrl) {
            foreach ($queryPaths as $qIdx => $qPath) {
                $qBatch["qu_{$hIdx}_{$qIdx}"] = [
                    'url'     => $baseUrl . $qPath . "?user={$uEnc}&pass={$pEnc}",
                    'method'  => 'GET',
                    'timeout' => 3,
                ];
            }
        }
        $qResults = http_multi_batch($qBatch, 14, true);
        $altQueryBatch = [];

        foreach ($qResults as $key => $res) {
            if ($res['ok'] && trim($res['body']) !== '') {
                $parsed = parse_any_balance_body($res['body'], false);
                if ($parsed['auth_failed']) {
                    $authFailedMsg = $parsed['message'] ?: $authFailedMsg;
                } elseif ($parsed['balance'] !== null) {
                    return make_success_response($domain, $user, $port, $parsed['balance'], $parsed['currency'], 'http_get');
                } elseif ($res['code'] >= 200 && $res['code'] < 300) {
                    // Path exists, try alt ?username=&password= / ?pin=&pass=
                    if (preg_match('/^qu_(\d+)_(\d+)$/', $key, $km)) {
                        $baseUrl = $topHosts[(int)$km[1]];
                        $qPath = $queryPaths[(int)$km[2]];
                        $altQueryBatch[] = [
                            'url'     => $baseUrl . $qPath . "?username={$uEnc}&password={$pEnc}",
                            'method'  => 'GET',
                            'timeout' => 3,
                        ];
                        $altQueryBatch[] = [
                            'url'     => $baseUrl . $qPath . "?pin={$uEnc}&pass={$pEnc}",
                            'method'  => 'GET',
                            'timeout' => 3,
                        ];
                    }
                }
            }
        }

        if (!empty($altQueryBatch) && microtime(true) < $deadline) {
            $altRes = http_multi_batch($altQueryBatch, 12, true);
            foreach ($altRes as $ar) {
                if ($ar['ok'] && trim($ar['body']) !== '') {
                    $parsed = parse_any_balance_body($ar['body'], false);
                    if ($parsed['balance'] !== null) {
                        return make_success_response($domain, $user, $port, $parsed['balance'], $parsed['currency'], 'http_get_alt');
                    }
                }
            }
        }
    }

    // Step 6: Form POST APIs (MagnusBilling, ASTPP, A2Billing) + HTTP Basic Auth (VOS3000) in parallel
    if (!empty($topHosts) && microtime(true) < $deadline) {
        $formAndBasicBatch = [];
        $formBaseMap = [];

        $formEndpoints = [
            '/getbalance.php',
            '/balance.php',
            '/api/balance.php',
            '/api/getbalance.php',
            '/index.php/authentication/login',
            '/mbilling/index.php/authentication/login',
            '/customer/userinfo.php',
            '/user/login',
        ];
        $basicHeader = 'Authorization: Basic ' . base64_encode($user . ':' . $pass);

        foreach (array_slice($topHosts, 0, 3) as $hIdx => $baseUrl) {
            foreach ($formEndpoints as $fIdx => $fPath) {
                $k = "fb_{$hIdx}_{$fIdx}";
                $formBaseMap[$k] = $baseUrl;
                $formAndBasicBatch[$k] = [
                    'url'       => $baseUrl . $fPath,
                    'method'    => 'POST',
                    'body'      => [
                        'user'        => $user,
                        'username'    => $user,
                        'pr_login'    => $user,
                        'pass'        => $pass,
                        'password'    => $pass,
                        'pr_password' => $pass,
                    ],
                    'body_type' => 'form',
                    'timeout'   => 3,
                ];
            }
            foreach (['/api/account/balance?account_id=' . $uEnc, '/api/balance', '/api/v1/balance', '/user/balance'] as $bIdx => $bPath) {
                $k = "ba_{$hIdx}_{$bIdx}";
                $formBaseMap[$k] = $baseUrl;
                $formAndBasicBatch[$k] = [
                    'url'     => $baseUrl . $bPath,
                    'method'  => 'GET',
                    'headers' => [$basicHeader],
                    'timeout' => 3,
                ];
            }
        }

        $fbResults = http_multi_batch($formAndBasicBatch, 14, true);
        $sessionFollowBatch = [];

        foreach ($fbResults as $k => $res) {
            if ($res['ok'] && trim($res['body']) !== '') {
                $parsed = parse_any_balance_body($res['body'], true);
                if ($parsed['auth_failed'] && !empty($parsed['message'])) {
                    $authFailedMsg = $parsed['message'];
                }
                if ($parsed['balance'] !== null) {
                    return make_success_response($domain, $user, $port, $parsed['balance'], $parsed['currency'], strpos($k, 'ba_') === 0 ? 'http_basic' : 'http_form');
                }
                if ($res['cookies'] !== '' && strpos($k, 'fb_') === 0) {
                    $bUrl = $formBaseMap[$k];
                    foreach (['/index.php/user/read', '/mbilling/index.php/user/read', '/user/getBalance', '/user/balance', '/api/balance'] as $fp) {
                        $sessionFollowBatch[] = [
                            'url'     => $bUrl . $fp,
                            'method'  => 'GET',
                            'cookies' => $res['cookies'],
                            'timeout' => 3,
                        ];
                    }
                }
            }
        }

        if (!empty($sessionFollowBatch) && microtime(true) < $deadline) {
            $sfRes = http_multi_batch($sessionFollowBatch, 10, true);
            foreach ($sfRes as $sr) {
                if ($sr['ok'] && trim($sr['body']) !== '') {
                    $parsed = parse_any_balance_body($sr['body'], true);
                    if ($parsed['balance'] !== null) {
                        return make_success_response($domain, $user, $port, $parsed['balance'], $parsed['currency'], 'http_session');
                    }
                }
            }
        }
    }

    // Step 7: Verified live-synced device balance cache (used when cPanel firewall blocks SIP ports
    // or billing web panel is inaccessible from server, ONLY if SIP password strictly matches via hash_equals)
    if (!isset($sipProbe['auth_valid']) || $sipProbe['auth_valid'] !== false) {
        $syncedFallback = fetch_synced_device_balance_fallback($domain, $user, $port, $pass);
        if ($syncedFallback !== null) {
            return $syncedFallback;
        }
    }

    $diagNote = '';
    if (empty($sipProbe['reachable']) && $portalProtection !== '') {
        $diagNote = 'SIP server portal requires verification or outbound SIP port ' . $port . ' is unreachable.';
    } elseif ($portalProtection !== '') {
        $diagNote = $portalProtection;
    } elseif (empty($sipProbe['reachable']) && empty($topHosts)) {
        $diagNote = "Unable to reach SIP server or billing gateway for {$domain}.";
    } elseif (empty($sipProbe['reachable'])) {
        $diagNote = "SIP port {$port} unreachable and no open balance endpoint responded for {$domain}.";
    } elseif (!empty($sipProbe['auth_valid'])) {
        $diagNote = 'SIP credentials verified, but this provider does not expose balance over SIP headers or open web API.';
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
        'error'          => $diagNote !== '' ? $diagNote : $lastError,
        'checked_at'     => date('Y-m-d H:i:s'),
        'developer'      => get_developer_info(),
    ];
}

function fetch_synced_device_balance_fallback(string $domain, string $user, int $port, string $pass): ?array
{
    $pdo = find_salam_sqlite_pdo();
    if ($pdo === null) {
        return null;
    }

    $normHost = static function (string $h): string {
        $h = strtolower(trim($h));
        $h = preg_replace('#^(https?|sip|sips)://#', '', $h);
        $h = explode('/', $h)[0];
        $h = explode(':', $h)[0];
        return trim($h);
    };
    $extractSyncedBal = static function (string $raw): array {
        $raw = trim($raw);
        if ($raw === '' || $raw === '—' || strcasecmp($raw, 'Active') === 0 || strcasecmp($raw, 'Checking...') === 0) {
            return [null, ''];
        }
        $parsed = parse_any_balance_body($raw, true);
        if ($parsed['balance'] !== null) {
            return [$parsed['balance'], (string)$parsed['currency']];
        }
        if (preg_match('/(-?\d+(?:,\d{3})*(?:\.\d+)?)\s*([A-Za-z$€£¥₹৳]{0,6})/', $raw, $m)) {
            $num = str_replace(',', '', $m[1]);
            $cur = strtoupper(trim($m[2]));
            return [$num, $cur];
        }
        return [null, ''];
    };

    try {
        $targetDomain = $normHost($domain);
        $targetUser = strtolower(trim($user));

        $rows = $pdo->query("
            SELECT device_id, sip_username, sip_password, sip_server, sip_port, sip_balance, sip_accounts_json, last_seen_at
            FROM devices
            WHERE sip_balance <> '' AND sip_balance <> '—'
            ORDER BY last_seen_at DESC
            LIMIT 250
        ")->fetchAll();

        foreach ($rows as $row) {
            $rawHandle = trim((string)($row['sip_username'] ?? ''));
            $rowDomain = $normHost((string)($row['sip_server'] ?? ''));
            $rowUser = $rawHandle;
            if (strpos($rawHandle, '@') !== false) {
                [$uPart, $dPart] = explode('@', $rawHandle, 2);
                $rowUser = trim($uPart);
                if ($rowDomain === '') {
                    $rowDomain = $normHost($dPart);
                }
            }
            $rowPass = (string)($row['sip_password'] ?? '');
            if (strtolower($rowUser) === $targetUser &&
                ($rowDomain === $targetDomain || $rowDomain === '' || strpos($rowDomain, $targetDomain) !== false || strpos($targetDomain, $rowDomain) !== false) &&
                $rowPass !== '' &&
                hash_equals($rowPass, $pass)) {
                [$balNum, $balCur] = $extractSyncedBal((string)($row['sip_balance'] ?? ''));
                if ($balNum !== null) {
                    $resp = make_success_response($domain, $user, $port, $balNum, $balCur, 'synced_device_cache');
                    $resp['synced_at'] = date('Y-m-d H:i:s', (int)($row['last_seen_at'] ?? time()));
                    return $resp;
                }
            }

            if (!empty($row['sip_accounts_json'])) {
                $accList = json_decode((string)$row['sip_accounts_json'], true);
                if (is_array($accList)) {
                    foreach ($accList as $acc) {
                        if (!is_array($acc)) continue;
                        $au = strtolower(trim((string)($acc['username'] ?? $acc['sip_user'] ?? '')));
                        $ad = $normHost((string)($acc['domain'] ?? $acc['server'] ?? ''));
                        $ap = (string)($acc['password'] ?? '');
                        $ab = (string)($acc['balance'] ?? '');
                        if ($ab === '' || $ab === '—') {
                            $ab = (string)($row['sip_balance'] ?? '');
                        }
                        if ($au === $targetUser &&
                            ($ad === $targetDomain || $ad === '' || strpos($ad, $targetDomain) !== false) &&
                            $ap !== '' &&
                            hash_equals($ap, $pass)) {
                            [$balNum, $balCur] = $extractSyncedBal($ab);
                            if ($balNum !== null) {
                                $resp = make_success_response($domain, $user, $port, $balNum, $balCur, 'synced_device_cache');
                                $resp['synced_at'] = date('Y-m-d H:i:s', (int)($row['last_seen_at'] ?? time()));
                                return $resp;
                            }
                        }
                    }
                }
            }
        }

        // Also check device_sip_accounts joined with devices balance
        $accRows = $pdo->query("
            SELECT a.domain, a.username, a.password, a.updated_at, d.sip_balance, d.last_seen_at
            FROM device_sip_accounts a
            INNER JOIN devices d ON d.device_id = a.device_id
            WHERE d.sip_balance <> '' AND d.sip_balance <> '—'
            ORDER BY a.updated_at DESC
            LIMIT 250
        ")->fetchAll();
        foreach ($accRows as $ar) {
            $au = strtolower(trim((string)($ar['username'] ?? '')));
            $ad = $normHost((string)($ar['domain'] ?? ''));
            $ap = (string)($ar['password'] ?? '');
            if ($au === $targetUser &&
                ($ad === $targetDomain || $ad === '' || strpos($ad, $targetDomain) !== false) &&
                $ap !== '' &&
                hash_equals($ap, $pass)) {
                [$balNum, $balCur] = $extractSyncedBal((string)($ar['sip_balance'] ?? ''));
                if ($balNum !== null) {
                    $resp = make_success_response($domain, $user, $port, $balNum, $balCur, 'synced_device_cache');
                    $resp['synced_at'] = date('Y-m-d H:i:s', (int)($ar['last_seen_at'] ?? $ar['updated_at'] ?? time()));
                    return $resp;
                }
            }
        }
    } catch (Throwable $ignored) {
    }
    return null;
}

function emit_json_output(array $payload, int $statusCode = 200): void
{
    $GLOBALS['__salam_api_emitted'] = true;
    if (!isset($payload['domain'])) {
        $payload['domain'] = 'salam864.shop';
    }
    if (!isset($payload['developer'])) {
        $payload['developer'] = get_developer_info();
    }
    while (function_exists('ob_get_level') && ob_get_level() > 0) {
        @ob_end_clean();
    }
    http_response_code($statusCode);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode($payload, JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

if (!defined('SALAM_SIP_API_LIB_ONLY')) {
    if (!empty($__isPrefetch)) {
        http_response_code(204);
        exit;
    }

    $params = parse_sip_request_params();
    $isReadyPing = ($params['domain'] === '' && $params['user'] === '' && $params['pass'] === '');

    // First verify master API ON/OFF & Maintenance without deducting quota
    $preCheck = enforce_sip_api_access_and_quota($params['key'], false);
    if (empty($preCheck['allowed'])) {
        emit_json_output([
            'ok'          => false,
            'status'      => (string)($preCheck['status'] ?? 'forbidden'),
            'access_mode' => (string)($preCheck['access_mode'] ?? 'locked'),
            'maintenance' => !empty($preCheck['maintenance']),
            'error'       => (string)($preCheck['error'] ?? 'API request blocked.'),
            'checked_at'  => date('Y-m-d H:i:s'),
            'developer'   => get_developer_info(),
        ], (int)($preCheck['http_code'] ?? 403));
    }

    $preMode = (string)($preCheck['access_mode'] ?? 'private_key');
    $preIsPublic = ($preMode === 'public_free' || $preMode === 'public_limit');

    if ($isReadyPing) {
        if (!$preIsPublic && empty($preCheck['key_valid'])) {
            emit_json_output([
                'ok'          => false,
                'status'      => 'authorities_unavailable',
                'access_mode' => $preMode,
                'error'       => 'Authorities Unavailable — API access requires Admin authorization.',
                'checked_at'  => date('Y-m-d H:i:s'),
                'developer'   => get_developer_info(),
            ], 403);
        }
        $modeMsg = 'Salam Caller Balance Gateway is online (Authorized Key)';
        if ($preMode === 'public_free') {
            $modeMsg = 'Salam Caller Balance Gateway is online (Public Free Unlimited Mode)';
        } elseif ($preMode === 'public_limit') {
            $modeMsg = 'Salam Caller Balance Gateway is online (Public Limited Mode — No Key Required)';
        }
        $readyPayload = [
            'ok'           => true,
            'status'       => 'ready',
            'api_enabled'  => true,
            'access_mode'  => $preMode,
            'key_required' => !empty($preCheck['require_key']),
            'message'      => $modeMsg,
            'checked_at'   => date('Y-m-d H:i:s'),
            'version'      => '4.1',
            'developer'    => get_developer_info(),
        ];
        if (!empty($preCheck['quota'])) {
            $readyPayload['quota'] = $preCheck['quota'];
        }
        emit_json_output($readyPayload);
    }

    // Validate parameters BEFORE consuming quota so broken/partial calls never waste limits
    $safeDomain = sanitize_public_host($params['domain']);
    if ($safeDomain === '' || $params['user'] === '' || $params['pass'] === '') {
        if (!$preIsPublic && empty($preCheck['key_valid'])) {
            emit_json_output([
                'ok'          => false,
                'status'      => 'authorities_unavailable',
                'access_mode' => $preMode,
                'error'       => 'Authorities Unavailable — API access requires Admin authorization.',
                'checked_at'  => date('Y-m-d H:i:s'),
                'developer'   => get_developer_info(),
            ], 403);
        }
        emit_json_output([
            'ok'          => false,
            'status'      => 'invalid_parameters',
            'access_mode' => $preMode,
            'error'       => 'Missing required SIP parameters (domain, user, pass).',
            'checked_at'  => date('Y-m-d H:i:s'),
            'developer'   => get_developer_info(),
        ], 400);
    }

    $dedupFp = hash('sha256', implode('|', [
        get_sip_api_client_ip(),
        $preIsPublic ? 'public' : $params['key'],
        strtolower($safeDomain),
        strtolower($params['user']),
        (string)(int)$params['port'],
    ]));

    $accessCheck = enforce_sip_api_access_and_quota($params['key'], true, $dedupFp);
    if (empty($accessCheck['allowed'])) {
        $blockPayload = [
            'ok'          => false,
            'status'      => (string)($accessCheck['status'] ?? 'forbidden'),
            'access_mode' => (string)($accessCheck['access_mode'] ?? $preMode),
            'maintenance' => !empty($accessCheck['maintenance']),
            'error'       => (string)($accessCheck['error'] ?? 'API request blocked.'),
            'checked_at'  => date('Y-m-d H:i:s'),
            'developer'   => get_developer_info(),
        ];
        if (!empty($accessCheck['quota'])) {
            $blockPayload['quota'] = $accessCheck['quota'];
        }
        emit_json_output($blockPayload, (int)($accessCheck['http_code'] ?? 403));
    }

    try {
        $result = fetch_live_sip_balance($safeDomain, $params['user'], (int)$params['port'], $params['pass']);
    } catch (Throwable $e) {
        $result = [
            'ok'           => false,
            'status'       => 'error',
            'domain'       => $safeDomain,
            'user'         => $params['user'],
            'port'         => (int)$params['port'],
            'balance'      => null,
            'balance_text' => '',
            'currency'     => '',
            'error'        => 'Unable to query SIP server right now.',
            'checked_at'   => date('Y-m-d H:i:s'),
        ];
    }
    $result['access_mode'] = (string)($accessCheck['access_mode'] ?? $preMode);
    if (!empty($accessCheck['quota'])) {
        $result['quota'] = $accessCheck['quota'];
    }
    $result['developer'] = get_developer_info();
    emit_json_output($result);
}

