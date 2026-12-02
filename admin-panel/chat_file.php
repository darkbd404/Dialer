<?php
declare(strict_types=1);
require_once __DIR__ . '/config.php';

$pdo = get_db();
$msgId = max(0, (int)($_GET['id'] ?? 0));
if ($msgId <= 0) {
    http_response_code(400);
    exit('Invalid attachment ID.');
}

$isAdmin = !empty($_GET['admin']) && !empty($_SESSION['salam_admin_auth']);
$deviceId = preg_replace('/[^a-zA-Z0-9._:-]/', '', trim((string)($_GET['device_id'] ?? '')));

$stmt = $pdo->prepare('SELECT * FROM live_chat_messages WHERE id = ? LIMIT 1');
$stmt->execute([$msgId]);
$row = $stmt->fetch();

if ($row === false || trim((string)($row['file_path'] ?? '')) === '') {
    http_response_code(404);
    exit('Attachment not found.');
}

// Strict privacy guard: a user can ONLY access files belonging to their own device_id
if (!$isAdmin) {
    if ($deviceId === '' || !hash_equals((string)$row['device_id'], $deviceId)) {
        http_response_code(403);
        exit('Access denied.');
    }
}

$stored = basename((string)$row['file_path']);
$fullPath = get_chat_upload_dir() . '/' . $stored;
if (!is_file($fullPath)) {
    http_response_code(404);
    exit('File no longer exists on server.');
}

$displayName = trim((string)($row['file_name'] ?? 'attachment'));
if ($displayName === '') {
    $displayName = 'attachment';
}
$mime = strtolower(trim((string)($row['file_mime'] ?? 'application/octet-stream')));

// Neutralize active content types so files can never execute inline script in browser
$inlineSafeImages = ['image/jpeg', 'image/png', 'image/webp', 'image/gif'];
$isInlineImage = in_array($mime, $inlineSafeImages, true);
if (!$isInlineImage) {
    if (strpos($mime, 'html') !== false || strpos($mime, 'svg') !== false || strpos($mime, 'javascript') !== false) {
        $mime = 'application/octet-stream';
    }
}

header('Content-Type: ' . $mime);
header('X-Content-Type-Options: nosniff');
header('Content-Length: ' . (string)filesize($fullPath));
$disp = ($isInlineImage && empty($_GET['download'])) ? 'inline' : 'attachment';
header('Content-Disposition: ' . $disp . '; filename="' . str_replace('"', '', $displayName) . '"');
readfile($fullPath);
exit;
