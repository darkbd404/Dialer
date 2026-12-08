<?php
declare(strict_types=1);
require_once __DIR__ . '/config.php';

$pdo = get_db();

$enabled = get_setting($pdo, 'maintenance_enabled', '0') === '1';
$blocking = get_setting($pdo, 'maintenance_blocking', '0') === '1';
$title = get_setting($pdo, 'maintenance_title', 'App Maintenance');
$message = get_setting($pdo, 'maintenance_message', 'App maintenance is currently in progress.');
$eta = get_setting($pdo, 'maintenance_eta', '');
$imageUrl = sanitize_http_url(get_setting($pdo, 'maintenance_image_url', ''));
$untilTs = max(0, (int)get_setting($pdo, 'maintenance_until_ts', '0'));

$featureSip = get_setting($pdo, 'feature_sip_enabled', '1') === '1';
$featureSim = get_setting($pdo, 'feature_sim_enabled', '1') === '1';
$featureMsg = get_setting($pdo, 'feature_messaging_enabled', '1') === '1';
$featureForceRec = get_setting($pdo, 'feature_force_record', '0') === '1';

$devAboutEnabled = get_setting($pdo, 'dev_about_enabled', '1') === '1';
$devMobileCall = get_setting($pdo, 'dev_mobile_call', '1') === '1';
$devIpCall1 = get_setting($pdo, 'dev_ip_call_1', '1') === '1';
$devIpCall2 = get_setting($pdo, 'dev_ip_call_2', '1') === '1';
$devMail = get_setting($pdo, 'dev_mail', '1') === '1';
$devGmail = get_setting($pdo, 'dev_gmail', '1') === '1';
$devFacebook = get_setting($pdo, 'dev_facebook', '1') === '1';
$devMessenger = get_setting($pdo, 'dev_messenger', '1') === '1';
$devTgChannel = get_setting($pdo, 'dev_tg_channel', '1') === '1';
$devTgId = get_setting($pdo, 'dev_tg_id', '1') === '1';

$featureControls = get_feature_controls($pdo);
$dynamicItems = get_dynamic_items($pdo);
$balanceApiTemplate = build_effective_balance_api_template($pdo);
$sipApiEnabled = get_setting($pdo, 'sip_api_enabled', '1') === '1';
$sipApiAccessMode = get_sip_api_access_mode($pdo);
$sipApiMaintenance = get_setting($pdo, 'sip_api_maintenance', '0') === '1' || $sipApiAccessMode === 'maintenance';
$sipApiMaintenanceMsg = trim(get_setting($pdo, 'sip_api_maintenance_msg', 'Balance API is temporarily under maintenance. Please try again later.'));
$sipApiShowUrl = get_setting($pdo, 'sip_api_show_url', '0') === '1';
$sipApiGlobalLimit = max(0, min(1000000, (int)get_setting($pdo, 'sip_api_global_limit', '0')));
$sipApiGlobalUsed = max(0, (int)get_setting($pdo, 'sip_api_global_used', '0'));
$sipApiRequireKey = ($sipApiAccessMode === 'private_key');
$sipApiAppKey = trim(get_setting($pdo, 'sip_api_app_key', ''));
$sipRechargeUrlTemplate = trim(get_setting($pdo, 'sip_recharge_url_template', 'https://{domain}/#recharge'));

if (wants_json_response()) {
    json_response([
        'enabled' => $enabled,
        'maintenance' => $enabled,
        'blocking' => $blocking,
        'title' => $title,
        'message' => $message,
        'eta' => $eta,
        'image_url' => $imageUrl,
        'until_ts' => $untilTs,
        'feature_sip_enabled' => $featureSip,
        'feature_sim_enabled' => $featureSim,
        'feature_messaging_enabled' => $featureMsg,
        'feature_force_record' => $featureForceRec,
        'dev_about_enabled' => $devAboutEnabled,
        'dev_mobile_call' => $devMobileCall,
        'dev_ip_call_1' => $devIpCall1,
        'dev_ip_call_2' => $devIpCall2,
        'dev_mail' => $devMail,
        'dev_gmail' => $devGmail,
        'dev_facebook' => $devFacebook,
        'dev_messenger' => $devMessenger,
        'dev_tg_channel' => $devTgChannel,
        'dev_tg_id' => $devTgId,
        'feature_controls' => $featureControls,
        'dynamic_items' => $dynamicItems,
        'sound_presets' => get_sound_presets($pdo, true),
        'ringtone_controls' => get_ringtone_controls($pdo),
        'call_tariffs' => get_call_tariffs($pdo, true),
        'balance_api_template' => $balanceApiTemplate,
        'sip_api_enabled' => $sipApiEnabled && $sipApiAccessMode !== 'locked',
        'sip_api_access_mode' => $sipApiAccessMode,
        'sip_api_maintenance' => $sipApiMaintenance,
        'sip_api_maintenance_msg' => $sipApiMaintenanceMsg,
        'sip_api_show_url' => $sipApiShowUrl,
        'sip_api_global_limit' => $sipApiGlobalLimit,
        'sip_api_global_used' => $sipApiGlobalUsed,
        'sip_api_require_key' => $sipApiRequireKey,
        'sip_api_has_key' => $sipApiAppKey !== '',
        'sip_api_app_key' => $sipApiAppKey,
        'sip_recharge_url_template' => $sipRechargeUrlTemplate,
        'panel_version' => '4.1',
        'domain' => 'salam864.shop',
        'updated_at' => time(),
    ]);
}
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
    background: radial-gradient(circle at 20% 20%, #fff7ed 0%, #f1f5f9 55%, #e2e8f0 100%);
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
    background: <?= $enabled ? 'rgba(227, 116, 0, 0.14)' : 'rgba(30, 142, 62, 0.14)' ?>;
    display: grid;
    place-items: center;
    position: relative;
    animation: pulse 2.2s ease-in-out infinite;
}
.orb::after {
    content: "";
    position: absolute;
    inset: -6px;
    border-radius: 50%;
    border: 3px solid transparent;
    border-top-color: <?= $enabled ? '#e37400' : '#1e8e3e' ?>;
    border-right-color: <?= $enabled ? 'rgba(227,116,0,0.35)' : 'rgba(30,142,62,0.35)' ?>;
    animation: spin 3.2s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
@keyframes pulse { 0%,100% { transform: scale(0.96); } 50% { transform: scale(1.04); } }
.pill {
    display: inline-block;
    padding: 4px 12px;
    border-radius: 999px;
    font-size: 12px;
    font-weight: 800;
    background: <?= $enabled ? '#fef3c7' : '#dcfce7' ?>;
    color: <?= $enabled ? '#b45309' : '#15803d' ?>;
    margin-bottom: 10px;
}
h1 { margin: 6px 0 8px; font-size: 22px; }
p { margin: 0 0 18px; color: #475569; font-size: 14.5px; line-height: 1.5; }
.clock-box {
    background: #f8fafc;
    border: 1px solid #e2e8f0;
    border-radius: 18px;
    padding: 14px;
    margin-bottom: 16px;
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
    color: #e37400;
}
.cd-lbl { font-size: 10px; font-weight: 700; color: #64748b; }
.btn {
    display: inline-block;
    background: #0b57d0;
    color: #fff;
    text-decoration: none;
    padding: 11px 20px;
    border-radius: 999px;
    font-weight: 700;
    font-size: 14px;
}
</style>
</head>
<body>
<div class="card">
    <div class="orb">
        <svg width="42" height="42" viewBox="0 0 24 24" fill="none" stroke="<?= $enabled ? '#e37400' : '#1e8e3e' ?>" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="12" r="3"></circle>
            <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.6.77 1 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"></path>
        </svg>
    </div>
    <span class="pill"><?= $enabled ? ($blocking ? 'MAINTENANCE LOCK ACTIVE' : 'MAINTENANCE IN PROGRESS') : 'ALL SYSTEMS NORMAL' ?></span>
    <h1><?= h($enabled ? $title : 'Salam Caller Online') ?></h1>
    <?php if ($enabled && $imageUrl !== ''): ?>
        <img src="<?= h($imageUrl) ?>" alt="Maintenance banner" style="width:100%;max-height:210px;object-fit:cover;border-radius:16px;margin:10px 0 14px;border:1px solid #e2e8f0;">
    <?php endif; ?>
    <p><?= h($enabled ? $message : 'All calling & messaging services are running smoothly.') ?></p>
    <div class="clock-box">
        <div class="live-date" id="liveClock">Loading time...</div>
        <?php if ($untilTs > 0): ?>
            <div class="countdown-grid">
                <div class="cd-cell"><div class="cd-num" id="cdDays">00</div><div class="cd-lbl">DAYS</div></div>
                <div class="cd-cell"><div class="cd-num" id="cdHours">00</div><div class="cd-lbl">HRS</div></div>
                <div class="cd-cell"><div class="cd-num" id="cdMins">00</div><div class="cd-lbl">MIN</div></div>
                <div class="cd-cell"><div class="cd-num" id="cdSecs">00</div><div class="cd-lbl">SEC</div></div>
            </div>
        <?php elseif ($eta !== ''): ?>
            <div style="font-size:13px; font-weight:700; color:#b45309;">Expected finish: <?= h($eta) ?></div>
        <?php endif; ?>
    </div>
    <a class="btn" href="Maintenance.php">Refresh Status</a>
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
