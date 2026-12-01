<?php
declare(strict_types=1);
require_once __DIR__ . '/config.php';

$pdo = get_db();

$enabled = get_setting($pdo, 'update_enabled', '0') === '1';
$force = get_setting($pdo, 'update_force', '0') === '1';
$versionCode = (int)get_setting($pdo, 'update_version_code', '1');
$versionName = get_setting($pdo, 'update_version_name', '1.0');
$title = get_setting($pdo, 'update_title', 'New Update Available');
$message = get_setting($pdo, 'update_message', 'A new version of Salam Caller is ready.');
$downloadUrl = sanitize_http_url(get_setting($pdo, 'update_download_url', ''));

json_response([
    'enabled' => $enabled && $downloadUrl !== '',
    'update_available' => $enabled && $downloadUrl !== '',
    'force_update' => $force,
    'version_code' => $versionCode,
    'version_name' => $versionName,
    'title' => $title,
    'message' => $message,
    'download_url' => $downloadUrl,
    'updated_at' => time(),
]);
