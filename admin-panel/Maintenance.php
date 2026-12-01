<?php
declare(strict_types=1);
require_once __DIR__ . '/config.php';

$pdo = get_db();

$enabled = get_setting($pdo, 'maintenance_enabled', '0') === '1';
$blocking = get_setting($pdo, 'maintenance_blocking', '0') === '1';
$title = get_setting($pdo, 'maintenance_title', 'App Maintenance');
$message = get_setting($pdo, 'maintenance_message', 'App maintenance is currently in progress.');
$eta = get_setting($pdo, 'maintenance_eta', '');

json_response([
    'enabled' => $enabled,
    'maintenance' => $enabled,
    'blocking' => $blocking,
    'title' => $title,
    'message' => $message,
    'eta' => $eta,
    'updated_at' => time(),
]);
