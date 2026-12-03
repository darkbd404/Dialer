<?php
declare(strict_types=1);
require_once __DIR__ . '/config.php';

$pdo = get_db();

$stmt = $pdo->query('SELECT id, title, message, action_url, is_active, created_at FROM notifications ORDER BY id DESC LIMIT 30');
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
        'is_active' => $isActive,
        'created_at' => (int)$r['created_at'],
    ];
    $history[] = $item;
    if ($activeRow === null && $isActive) {
        $activeRow = $item;
    }
}

if ($activeRow === null) {
    json_response([
        'enabled' => false,
        'id' => 0,
        'title' => '',
        'message' => '',
        'action_url' => '',
        'created_at' => 0,
        'history' => $history,
    ]);
}

json_response([
    'enabled' => true,
    'id' => $activeRow['id'],
    'title' => $activeRow['title'],
    'message' => $activeRow['message'],
    'action_url' => $activeRow['action_url'],
    'created_at' => $activeRow['created_at'],
    'history' => $history,
]);

