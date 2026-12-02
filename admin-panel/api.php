<?php
declare(strict_types=1);
require_once __DIR__ . '/config.php';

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

$action = trim((string)($input['action'] ?? ''));
$deviceId = preg_replace('/[^a-zA-Z0-9._:-]/', '', trim((string)($input['device_id'] ?? '')));
if ($deviceId === '' || strlen($deviceId) > 120) {
    json_response(['ok' => false, 'error' => 'Valid device_id is required'], 400);
}

$pdo = get_db();
$now = time();

function upsert_device(PDO $pdo, string $deviceId, array $input, int $now): int
{
    $stmt = $pdo->prepare('SELECT device_serial FROM devices WHERE device_id = ? LIMIT 1');
    $stmt->execute([$deviceId]);
    $existing = $stmt->fetch();

    $model = substr(trim((string)($input['device_model'] ?? '')), 0, 120);
    $androidVer = substr(trim((string)($input['android_version'] ?? '')), 0, 40);
    $appVer = substr(trim((string)($input['app_version'] ?? '')), 0, 40);
    $sipUser = substr(trim((string)($input['sip_username'] ?? '')), 0, 120);
    $isOnline = isset($input['is_online']) ? ((int)$input['is_online'] ? 1 : 0) : 1;
    $activeCall = isset($input['active_call']) ? ((int)$input['active_call'] ? 1 : 0) : 0;
    $activeNum = $activeCall ? substr(trim((string)($input['active_call_number'] ?? '')), 0, 64) : '';
    $activeCh = $activeCall ? substr(trim((string)($input['active_call_channel'] ?? '')), 0, 32) : '';

    if ($existing === false) {
        $ins = $pdo->prepare('
            INSERT INTO devices (
                device_id, device_model, android_version, app_version, sip_username,
                is_online, active_call, active_call_number, active_call_channel,
                installed_at, last_seen_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ');
        $ins->execute([
            $deviceId, $model, $androidVer, $appVer, $sipUser,
            $isOnline, $activeCall, $activeNum, $activeCh,
            $now, $now
        ]);
        return (int)$pdo->lastInsertId();
    }

    $upd = $pdo->prepare('
        UPDATE devices SET
            device_model = CASE WHEN ? <> "" THEN ? ELSE device_model END,
            android_version = CASE WHEN ? <> "" THEN ? ELSE android_version END,
            app_version = CASE WHEN ? <> "" THEN ? ELSE app_version END,
            sip_username = CASE WHEN ? <> "" THEN ? ELSE sip_username END,
            is_online = ?,
            active_call = ?,
            active_call_number = ?,
            active_call_channel = ?,
            last_seen_at = ?
        WHERE device_id = ?
    ');
    $upd->execute([
        $model, $model,
        $androidVer, $androidVer,
        $appVer, $appVer,
        $sipUser, $sipUser,
        $isOnline,
        $activeCall,
        $activeNum,
        $activeCh,
        $now,
        $deviceId
    ]);
    return (int)$existing['device_serial'];
}

if ($action === 'heartbeat' || $action === 'register' || $action === 'register_device') {
    $serial = upsert_device($pdo, $deviceId, $input, $now);
    json_response([
        'ok' => true,
        'device_serial' => $serial,
        'device_id' => $deviceId,
        'server_time' => $now,
    ]);
}

if ($action === 'call_report') {
    $serial = upsert_device($pdo, $deviceId, [
        'device_model' => $input['device_model'] ?? '',
        'android_version' => $input['android_version'] ?? '',
        'app_version' => $input['app_version'] ?? '',
        'sip_username' => $input['sip_number'] ?? ($input['sip_username'] ?? ''),
        'is_online' => 1,
        'active_call' => 0,
    ], $now);

    $callerName = substr(trim((string)($input['caller_name'] ?? 'Unknown')), 0, 120);
    if ($callerName === '') $callerName = 'Unknown';

    $phoneNumber = substr(trim((string)($input['number'] ?? 'Unknown')), 0, 80);
    if ($phoneNumber === '') $phoneNumber = 'Unknown';

    $sipNumber = substr(trim((string)($input['sip_number'] ?? 'Not Configured')), 0, 120);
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

    $stmt = $pdo->prepare('
        INSERT INTO call_reports (
            device_serial, device_id, caller_name, phone_number, sip_number,
            channel, direction, duration_sec, duration_text, is_missed,
            call_time_text, created_at
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    ');
    $stmt->execute([
        $serial, $deviceId, $callerName, $phoneNumber, $sipNumber,
        $channel, $direction, $durationSec, $durationText, $isMissed,
        $callTimeText, $now
    ]);

    $tgRelayed = false;
    $wantRelay = !empty($input['relay_telegram']);
    if ($wantRelay && function_exists('curl_init')) {
        $tgToken = trim(get_setting($pdo, 'tg_bot_token', ''));
        $tgChat = trim(get_setting($pdo, 'tg_chat_id', ''));
        if ($tgToken !== '' && $tgChat !== '') {
            $tgText = trim((string)($input['telegram_text'] ?? ''));
            if ($tgText === '') {
                $tgText = ($isMissed ? "MISSED CALL ALERT\n" : "CALL REPORT\n")
                    . "Caller name: {$callerName}\n"
                    . "Number: {$phoneNumber}\n"
                    . "SIP Number: {$sipNumber}\n"
                    . "Channel: {$channel}\n"
                    . "Call time / date: {$callTimeText}\n"
                    . "Call duration: {$durationText}\n"
                    . "Incoming or outgoing call: {$direction}\n"
                    . "Miss call alert: " . ($isMissed ? 'YES - MISSED CALL' : 'No');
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
                    CURLOPT_POSTFIELDS => json_encode(['chat_id' => $tgChat, 'text' => $tgText]),
                    CURLOPT_RETURNTRANSFER => true,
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
        'report_id' => (int)$pdo->lastInsertId(),
        'device_serial' => $serial,
        'telegram_relayed' => $tgRelayed,
    ]);
}

json_response(['ok' => false, 'error' => 'Unknown action'], 400);
