<?php
declare(strict_types=1);
require_once __DIR__ . '/config.php';

$pdo = get_db();

$enabled = get_setting($pdo, 'update_enabled', '0') === '1';
$force = get_setting($pdo, 'update_force', '0') === '1';
$versionCode = (int)get_setting($pdo, 'update_version_code', '6');
$versionName = get_setting($pdo, 'update_version_name', '4.2');
$updateSeq = (int)get_setting($pdo, 'update_push_seq', '1');
$title = get_setting($pdo, 'update_title', 'New Update Available');
$message = get_setting($pdo, 'update_message', 'A new version of Salam Caller is ready.');
$downloadUrl = sanitize_http_url(get_setting($pdo, 'update_download_url', ''));
$imageUrl = sanitize_http_url(get_setting($pdo, 'update_image_url', ''));
$untilTs = max(0, (int)get_setting($pdo, 'update_until_ts', '0'));

if (wants_json_response()) {
    $isApkDirect = (bool)preg_match('/(\.apk(\?|$)|action=download_apk)/i', $downloadUrl);
    json_response([
        'enabled' => $enabled && $downloadUrl !== '',
        'update_available' => $enabled && $downloadUrl !== '',
        'force_update' => $force,
        'version_code' => $versionCode,
        'version_name' => $versionName,
        'update_seq' => $updateSeq,
        'is_direct_apk' => $isApkDirect,
        'title' => $title,
        'message' => $message,
        'download_url' => $downloadUrl,
        'image_url' => $imageUrl,
        'until_ts' => $untilTs,
        'updated_at' => time(),
    ]);
}
$active = $enabled && $downloadUrl !== '';
?>
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title><?= h($title) ?> • Salam Caller</title>
<style>
* { box-sizing: border-box; }
body {
    margin: 0;
    min-height: 100vh;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    background: radial-gradient(circle at 80% 18%, #dbeafe 0%, #f1f5f9 55%, #e2e8f0 100%);
    color: #0f172a;
    display: grid;
    place-items: center;
    padding: 20px;
}
.card {
    width: 100%;
    max-width: 480px;
    background: #fff;
    border: 1px solid #e2e8f0;
    border-radius: 26px;
    padding: 30px 24px;
    text-align: center;
    box-shadow: 0 18px 42px rgba(15, 23, 42, 0.08);
}
.orb {
    width: 96px;
    height: 96px;
    margin: 0 auto 18px;
    border-radius: 50%;
    background: rgba(11, 87, 208, 0.12);
    display: grid;
    place-items: center;
    position: relative;
    animation: float 2.4s ease-in-out infinite;
}
.orb::after {
    content: "";
    position: absolute;
    inset: -6px;
    border-radius: 50%;
    border: 3px solid transparent;
    border-top-color: #0b57d0;
    border-left-color: rgba(11, 87, 208, 0.35);
    animation: spin 3s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
@keyframes float { 0%,100% { transform: translateY(0); } 50% { transform: translateY(-5px); } }
.pill {
    display: inline-block;
    padding: 4px 12px;
    border-radius: 999px;
    font-size: 12px;
    font-weight: 800;
    background: #dbeafe;
    color: #1d4ed8;
    margin-bottom: 10px;
}
h1 { margin: 6px 0 8px; font-size: 22px; }
p { margin: 0 0 18px; color: #475569; font-size: 14.5px; line-height: 1.5; }
.clock-box {
    background: #f8fafc;
    border: 1px solid #e2e8f0;
    border-radius: 18px;
    padding: 14px;
    margin-bottom: 18px;
}
.live-date {
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    font-size: 13px;
    font-weight: 700;
    color: #0b57d0;
    margin-bottom: 10px;
}
.countdown-grid {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 8px;
}
.cd-cell {
    background: #fff;
    border: 1px solid #e2e8f0;
    border-radius: 12px;
    padding: 10px 4px;
}
.cd-num {
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    font-size: 22px;
    font-weight: 800;
    color: #0b57d0;
}
.cd-lbl { font-size: 10px; font-weight: 700; color: #64748b; }
.btn {
    display: inline-block;
    background: linear-gradient(135deg, #0b57d0, #2563eb);
    color: #fff;
    text-decoration: none;
    padding: 12px 24px;
    border-radius: 999px;
    font-weight: 700;
    font-size: 14px;
}
</style>
</head>
<body>
<div class="card">
    <div class="orb">
        <svg width="42" height="42" viewBox="0 0 24 24" fill="none" stroke="#0b57d0" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
            <polyline points="7 10 12 15 17 10"></polyline>
            <line x1="12" y1="15" x2="12" y2="3"></line>
        </svg>
    </div>
    <span class="pill"><?= $active ? 'VERSION ' . h($versionName) : 'UP TO DATE' ?></span>
    <h1><?= h($active ? $title : 'Salam Caller Update Center') ?></h1>
    <?php if ($active && $imageUrl !== ''): ?>
        <img src="<?= h($imageUrl) ?>" alt="Update banner" style="width:100%;max-height:210px;object-fit:cover;border-radius:16px;margin:10px 0 14px;border:1px solid #e2e8f0;">
    <?php endif; ?>
    <p><?= h($active ? $message : 'No pending APK release right now. Check back later.') ?></p>
    <div class="clock-box">
        <div class="live-date" id="liveClock">Loading time...</div>
        <?php if ($untilTs > 0): ?>
            <div class="countdown-grid">
                <div class="cd-cell"><div class="cd-num" id="cdDays">00</div><div class="cd-lbl">DAYS</div></div>
                <div class="cd-cell"><div class="cd-num" id="cdHours">00</div><div class="cd-lbl">HRS</div></div>
                <div class="cd-cell"><div class="cd-num" id="cdMins">00</div><div class="cd-lbl">MIN</div></div>
                <div class="cd-cell"><div class="cd-num" id="cdSecs">00</div><div class="cd-lbl">SEC</div></div>
            </div>
        <?php endif; ?>
    </div>
    <?php if ($active): ?>
        <a class="btn" href="<?= h($downloadUrl) ?>">Download Update Now</a>
    <?php else: ?>
        <a class="btn" href="Update.php">Check Again</a>
    <?php endif; ?>
</div>
<script>
var targetTs = <?= (int)$untilTs ?>;
function pad(n) { return n < 10 ? '0' + n : '' + n; }
function tick() {
    var d = new Date();
    document.getElementById('liveClock').textContent = d.toDateString() + ' • ' + d.toLocaleTimeString();
    if (targetTs > 0 && document.getElementById('cdDays')) {
        var rem = Math.max(0, targetTs - Math.floor(Date.now() / 1000));
        document.getElementById('cdDays').textContent = pad(Math.floor(rem / 86400));
        document.getElementById('cdHours').textContent = pad(Math.floor((rem % 86400) / 3600));
        document.getElementById('cdMins').textContent = pad(Math.floor((rem % 3600) / 60));
        document.getElementById('cdSecs').textContent = pad(rem % 60);
    }
}
tick();
setInterval(tick, 1000);
</script>
</body>
</html>
