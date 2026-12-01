<?php
declare(strict_types=1);
require_once __DIR__ . '/config.php';

$pdo = get_db();

$stmt = $pdo->query('SELECT id, title, message, action_url, created_at FROM notifications WHERE is_active = 1 ORDER BY id DESC LIMIT 1');
$row = $stmt ? $stmt->fetch() : false;

if ($row === false) {
    json_response([
        'enabled' => false,
        'id' => 0,
        'title' => '',
        'message' => '',
        'action_url' => '',
        'created_at' => 0,
    ]);
}

json_response([
    'enabled' => true,
    'id' => (int)$row['id'],
    'title' => (string)$row['title'],
    'message' => (string)$row['message'],
    'action_url' => sanitize_http_url((string)$row['action_url']),
    'created_at' => (int)$row['created_at'],
]);
