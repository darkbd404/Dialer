<?php
declare(strict_types=1);
require_once __DIR__ . '/config.php';

$pdo = get_db();

$deviceId = preg_replace('/[^a-zA-Z0-9._:-]/', '', trim((string)($_REQUEST['device_id'] ?? '')));
$ackId = max(0, (int)($_REQUEST['ack_id'] ?? 0));

$stmt = $pdo->query('SELECT id, title, message, action_url, image_url, is_active, created_at FROM notifications ORDER BY id DESC LIMIT 30');
$rows = $stmt ? $stmt->fetchAll() : [];

$history = [];
$activeRow = null;
foreach ($rows as $r) {
    $isActive = ((int)($r['is_active'] ?? 0)) === 1;
    $item = [
        'id' => (int)$r['id'],
        'title' => (string)$r['title'],
        'message' => (string)$r['message'],
        'action_url' => sanitize_http_url((string)($r['action_url'] ?? '')),
        'image_url' => sanitize_http_url((string)($r['image_url'] ?? '')),
        'is_active' => $isActive,
        'created_at' => (int)$r['created_at'],
        'delivered_count' => 0,
    ];
    $history[] = $item;
    if ($activeRow === null && $isActive) {
        $activeRow = $item;
    }
}

if ($deviceId !== '') {
    $now = time();
    try {
        $delivStmt = $pdo->prepare('INSERT OR IGNORE INTO notification_deliveries (notif_id, device_id, delivered_at) VALUES (?, ?, ?)');
        if ($activeRow !== null) {
            $delivStmt->execute([(int)$activeRow['id'], $deviceId, $now]);
        }
        if ($ackId > 0 && ($activeRow === null || $ackId !== (int)$activeRow['id'])) {
            $delivStmt->execute([$ackId, $deviceId, $now]);
        }
    } catch (Throwable $ignored) {}
}

$deliveryCounts = [];
try {
    foreach ($pdo->query('SELECT notif_id, COUNT(*) AS cnt FROM notification_deliveries GROUP BY notif_id')->fetchAll() as $dc) {
        $deliveryCounts[(int)$dc['notif_id']] = (int)$dc['cnt'];
    }
} catch (Throwable $ignored) {}
$totalDevices = (int)$pdo->query('SELECT COUNT(*) FROM devices')->fetchColumn();

foreach ($history as &$hItem) {
    $hItem['delivered_count'] = $deliveryCounts[(int)$hItem['id']] ?? 0;
}
unset($hItem);

if ($activeRow !== null) {
    $activeRow['delivered_count'] = $deliveryCounts[(int)$activeRow['id']] ?? 0;
}

if ($activeRow === null) {
    json_response([
        'enabled' => false,
        'id' => 0,
        'title' => '',
        'message' => '',
        'action_url' => '',
        'image_url' => '',
        'created_at' => 0,
        'delivered_count' => 0,
        'total_devices' => $totalDevices,
        'history' => $history,
    ]);
}

json_response([
    'enabled' => true,
    'id' => $activeRow['id'],
    'title' => $activeRow['title'],
    'message' => $activeRow['message'],
    'action_url' => $activeRow['action_url'],
    'image_url' => $activeRow['image_url'],
    'created_at' => $activeRow['created_at'],
    'delivered_count' => $activeRow['delivered_count'],
    'total_devices' => $totalDevices,
    'history' => $history,
]);


