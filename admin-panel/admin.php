<?php
declare(strict_types=1);
require_once __DIR__ . '/config.php';

$pdo = get_db();
$flash = '';
$flashType = 'ok';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $act = (string)($_POST['act'] ?? '');

    if ($act === 'setup_admin' && !has_admin_password($pdo)) {
        if (!verify_csrf()) {
            $flash = 'Invalid security token. Please refresh and try again.';
            $flashType = 'err';
        } else {
            $p1 = (string)($_POST['password'] ?? '');
            $p2 = (string)($_POST['password_confirm'] ?? '');
            if (strlen($p1) < 6) {
                $flash = 'Password must be at least 6 characters.';
                $flashType = 'err';
            } elseif ($p1 !== $p2) {
                $flash = 'Passwords do not match.';
                $flashType = 'err';
            } else {
                set_setting($pdo, 'admin_password_hash', password_hash($p1, PASSWORD_DEFAULT));
                session_regenerate_id(true);
                $_SESSION['salam_admin_auth'] = true;
                header('Location: admin.php');
                exit;
            }
        }
    } elseif ($act === 'login') {
        if (!verify_csrf()) {
            $flash = 'Invalid security token. Please refresh and try again.';
            $flashType = 'err';
        } else {
            $pass = (string)($_POST['password'] ?? '');
            if (verify_admin_password($pdo, $pass)) {
                session_regenerate_id(true);
                $_SESSION['salam_admin_auth'] = true;
                header('Location: admin.php');
                exit;
            } else {
                $flash = 'Incorrect password.';
                $flashType = 'err';
            }
        }
    } elseif (!empty($_SESSION['salam_admin_auth'])) {
        if (!verify_csrf()) {
            $flash = 'Security token mismatch. Please try again.';
            $flashType = 'err';
        } elseif ($act === 'logout') {
            $_SESSION = [];
            session_destroy();
            header('Location: admin.php');
            exit;
        } elseif ($act === 'save_maintenance') {
            $enabled = !empty($_POST['maintenance_enabled']) ? '1' : '0';
            $blocking = !empty($_POST['maintenance_blocking']) ? '1' : '0';
            $title = trim((string)($_POST['maintenance_title'] ?? 'App Maintenance'));
            $message = trim((string)($_POST['maintenance_message'] ?? ''));
            $eta = trim((string)($_POST['maintenance_eta'] ?? ''));
            set_setting($pdo, 'maintenance_enabled', $enabled);
            set_setting($pdo, 'maintenance_blocking', $blocking);
            set_setting($pdo, 'maintenance_title', $title !== '' ? $title : 'App Maintenance');
            set_setting($pdo, 'maintenance_message', $message !== '' ? $message : 'App maintenance is currently in progress.');
            set_setting($pdo, 'maintenance_eta', $eta);
            $flash = $enabled === '1' ? 'Maintenance mode turned ON.' : 'Maintenance mode turned OFF.';
        } elseif ($act === 'save_update') {
            $enabled = !empty($_POST['update_enabled']) ? '1' : '0';
            $force = !empty($_POST['update_force']) ? '1' : '0';
            $verCode = max(1, (int)($_POST['update_version_code'] ?? 1));
            $verName = trim((string)($_POST['update_version_name'] ?? '1.0'));
            $title = trim((string)($_POST['update_title'] ?? 'New Update Available'));
            $message = trim((string)($_POST['update_message'] ?? ''));
            $rawUrl = trim((string)($_POST['update_download_url'] ?? ''));
            $cleanUrl = sanitize_http_url($rawUrl);
            if ($enabled === '1' && $cleanUrl === '') {
                $flash = 'Please enter a valid http:// or https:// download link to enable App Update.';
                $flashType = 'err';
            } else {
                set_setting($pdo, 'update_enabled', $enabled);
                set_setting($pdo, 'update_force', $force);
                set_setting($pdo, 'update_version_code', (string)$verCode);
                set_setting($pdo, 'update_version_name', $verName !== '' ? $verName : '1.0');
                set_setting($pdo, 'update_title', $title !== '' ? $title : 'New Update Available');
                set_setting($pdo, 'update_message', $message !== '' ? $message : 'A new version is available.');
                set_setting($pdo, 'update_download_url', $cleanUrl);
                $flash = $enabled === '1' ? 'App Update notice turned ON.' : 'App Update notice turned OFF.';
            }
        } elseif ($act === 'send_notification') {
            $title = trim((string)($_POST['notif_title'] ?? ''));
            $message = trim((string)($_POST['notif_message'] ?? ''));
            $url = sanitize_http_url((string)($_POST['notif_url'] ?? ''));
            if ($title === '' || $message === '') {
                $flash = 'Notification title and message are required.';
                $flashType = 'err';
            } else {
                $pdo->exec('UPDATE notifications SET is_active = 0 WHERE is_active = 1');
                $stmt = $pdo->prepare('INSERT INTO notifications (title, message, action_url, is_active, created_at) VALUES (?, ?, ?, 1, ?)');
                $stmt->execute([$title, $message, $url, time()]);
                $flash = 'Push notification sent to all connected devices.';
            }
        } elseif ($act === 'clear_notification') {
            $pdo->exec('UPDATE notifications SET is_active = 0 WHERE is_active = 1');
            $flash = 'Active notification cleared.';
        } elseif ($act === 'clear_reports') {
            $pdo->exec('DELETE FROM call_reports');
            $flash = 'All call reports cleared from Admin Panel.';
        } elseif ($act === 'change_password') {
            $newPass = (string)($_POST['new_password'] ?? '');
            $envPass = getenv('SALAM_ADMIN_PASSWORD');
            if (is_string($envPass) && trim($envPass) !== '') {
                $flash = 'Admin password is controlled by SALAM_ADMIN_PASSWORD server environment variable.';
                $flashType = 'err';
            } elseif (strlen($newPass) < 6) {
                $flash = 'New password must be at least 6 characters.';
                $flashType = 'err';
            } else {
                set_setting($pdo, 'admin_password_hash', password_hash($newPass, PASSWORD_DEFAULT));
                $flash = 'Admin password updated.';
            }
        }
    }
}

$isAuthed = !empty($_SESSION['salam_admin_auth']);
$hasPass = has_admin_password($pdo);
$token = csrf_token();
?>
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>Salam Caller • Admin Control Panel</title>
<style>
:root {
    --bg: #f4f7fb;
    --card: #ffffff;
    --text: #111827;
    --muted: #6b7280;
    --border: #e5e7eb;
    --primary: #0b57d0;
    --primary-soft: #e8f0fe;
    --green: #16a34a;
    --green-soft: #dcfce7;
    --red: #dc2626;
    --red-soft: #fee2e2;
    --amber: #d97706;
    --amber-soft: #fef3c7;
}
* { box-sizing: border-box; }
body {
    margin: 0;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    background: var(--bg);
    color: var(--text);
    line-height: 1.45;
}
.topbar {
    background: #0b57d0;
    color: #fff;
    padding: 16px 24px;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
}
.topbar h1 { margin: 0; font-size: 20px; }
.topbar small { opacity: 0.85; font-size: 13px; }
.container { max-width: 1260px; margin: 22px auto; padding: 0 16px 40px; }
.grid-4 { display: grid; grid-template-columns: repeat(auto-fit, minmax(210px, 1fr)); gap: 14px; margin-bottom: 20px; }
.grid-3 { display: grid; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 16px; margin-bottom: 20px; }
.card {
    background: var(--card);
    border: 1px solid var(--border);
    border-radius: 16px;
    padding: 18px;
    box-shadow: 0 2px 8px rgba(15, 23, 42, 0.04);
}
.kpi-title { font-size: 13px; color: var(--muted); font-weight: 600; text-transform: uppercase; letter-spacing: 0.4px; }
.kpi-val { font-size: 30px; font-weight: 800; margin-top: 6px; }
.kpi-sub { font-size: 12px; color: var(--muted); margin-top: 4px; }
h2 { margin: 0 0 12px; font-size: 17px; display: flex; align-items: center; justify-content: space-between; gap: 8px; }
label { display: block; font-size: 13px; font-weight: 600; margin-bottom: 5px; color: #374151; }
input[type="text"], input[type="url"], input[type="number"], input[type="password"], textarea, select {
    width: 100%;
    padding: 10px 12px;
    border: 1px solid #d1d5db;
    border-radius: 10px;
    font-size: 14px;
    margin-bottom: 12px;
    font-family: inherit;
}
textarea { min-height: 70px; resize: vertical; }
.check-row { display: flex; align-items: center; gap: 8px; margin-bottom: 10px; font-size: 14px; font-weight: 600; cursor: pointer; }
.check-row input { width: 18px; height: 18px; accent-color: var(--primary); }
.btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 6px;
    background: var(--primary);
    color: #fff;
    border: none;
    border-radius: 10px;
    padding: 10px 16px;
    font-size: 14px;
    font-weight: 600;
    cursor: pointer;
    text-decoration: none;
}
.btn:hover { opacity: 0.92; }
.btn-danger { background: var(--red); }
.btn-outline { background: transparent; color: var(--primary); border: 1px solid var(--primary); }
.btn-light { background: rgba(255,255,255,0.18); color: #fff; }
.pill {
    display: inline-block;
    padding: 3px 10px;
    border-radius: 999px;
    font-size: 12px;
    font-weight: 700;
}
.pill-green { background: var(--green-soft); color: var(--green); }
.pill-red { background: var(--red-soft); color: var(--red); }
.pill-amber { background: var(--amber-soft); color: var(--amber); }
.pill-blue { background: var(--primary-soft); color: var(--primary); }
.pill-gray { background: #f3f4f6; color: #4b5563; }
.alert { padding: 12px 16px; border-radius: 12px; margin-bottom: 16px; font-weight: 600; font-size: 14px; }
.alert-ok { background: var(--green-soft); color: #166534; }
.alert-err { background: var(--red-soft); color: #991b1b; }
.table-wrap { overflow-x: auto; }
table { width: 100%; border-collapse: collapse; font-size: 13px; }
th, td { text-align: left; padding: 10px 10px; border-bottom: 1px solid var(--border); white-space: nowrap; }
th { font-size: 12px; color: var(--muted); text-transform: uppercase; letter-spacing: 0.4px; background: #f9fafb; }
tr:hover td { background: #f9fafb; }
.mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 12px; }
.auth-box { max-width: 420px; margin: 70px auto; }
.filter-bar { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; margin-bottom: 12px; }
.filter-bar input, .filter-bar select { width: auto; min-width: 210px; margin-bottom: 0; }
</style>
</head>
<body>

<div class="topbar">
    <div>
        <h1>Salam Caller • Admin Control Panel</h1>
        <small>Maintenance, App Updates, Push Notifications, Live Devices &amp; Call Reports</small>
    </div>
    <?php if ($isAuthed): ?>
        <div style="display:flex; gap:10px; align-items:center;">
            <a class="btn btn-light" href="admin.php">Refresh Live Data</a>
            <form method="post" style="margin:0;">
                <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                <input type="hidden" name="act" value="logout">
                <button class="btn btn-light" type="submit">Logout</button>
            </form>
        </div>
    <?php endif; ?>
</div>

<div class="container">
    <?php if ($flash !== ''): ?>
        <div class="alert <?= $flashType === 'err' ? 'alert-err' : 'alert-ok' ?>"><?= h($flash) ?></div>
    <?php endif; ?>

    <?php if (!$isAuthed): ?>
        <div class="card auth-box">
            <?php if (!$hasPass): ?>
                <h2>Create Admin Password</h2>
                <p style="font-size:13px; color:var(--muted); margin-top:0;">
                    Set your cPanel Admin Control Panel password once. After setup, only this password can access the dashboard.
                </p>
                <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="setup_admin">
                    <label>New Admin Password (min 6 characters)</label>
                    <input type="password" name="password" required minlength="6">
                    <label>Confirm Password</label>
                    <input type="password" name="password_confirm" required minlength="6">
                    <button class="btn" type="submit" style="width:100%;">Save &amp; Open Admin Panel</button>
                </form>
            <?php else: ?>
                <h2>Admin Sign In</h2>
                <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="login">
                    <label>Admin Password</label>
                    <input type="password" name="password" required autofocus>
                    <button class="btn" type="submit" style="width:100%;">Sign In</button>
                </form>
            <?php endif; ?>
        </div>
    <?php else:
        $now = time();
        $cutoff = $now - ONLINE_TIMEOUT_SECONDS;

        $totalDevices = (int)$pdo->query('SELECT COUNT(*) FROM devices')->fetchColumn();
        $stmtOnline = $pdo->prepare('SELECT COUNT(*) FROM devices WHERE is_online = 1 AND last_seen_at >= ?');
        $stmtOnline->execute([$cutoff]);
        $onlineDevices = (int)$stmtOnline->fetchColumn();
        $offlineDevices = max(0, $totalDevices - $onlineDevices);

        $stmtActiveCalls = $pdo->prepare('SELECT COUNT(*) FROM devices WHERE active_call = 1 AND is_online = 1 AND last_seen_at >= ?');
        $stmtActiveCalls->execute([$cutoff]);
        $activeCallsCount = (int)$stmtActiveCalls->fetchColumn();

        $totalReports = (int)$pdo->query('SELECT COUNT(*) FROM call_reports')->fetchColumn();

        $maintEnabled = get_setting($pdo, 'maintenance_enabled', '0') === '1';
        $maintBlocking = get_setting($pdo, 'maintenance_blocking', '0') === '1';
        $maintTitle = get_setting($pdo, 'maintenance_title', 'App Maintenance');
        $maintMsg = get_setting($pdo, 'maintenance_message', '');
        $maintEta = get_setting($pdo, 'maintenance_eta', '');

        $updEnabled = get_setting($pdo, 'update_enabled', '0') === '1';
        $updForce = get_setting($pdo, 'update_force', '0') === '1';
        $updCode = get_setting($pdo, 'update_version_code', '1');
        $updName = get_setting($pdo, 'update_version_name', '1.0');
        $updTitle = get_setting($pdo, 'update_title', 'New Update Available');
        $updMsg = get_setting($pdo, 'update_message', '');
        $updUrl = get_setting($pdo, 'update_download_url', '');

        $activeNotif = $pdo->query('SELECT * FROM notifications WHERE is_active = 1 ORDER BY id DESC LIMIT 1')->fetch();

        $devices = $pdo->query('SELECT * FROM devices ORDER BY device_serial ASC')->fetchAll();

        $filterDevice = trim((string)($_GET['device_id'] ?? ''));
        $search = trim((string)($_GET['q'] ?? ''));
        $reportSql = 'SELECT * FROM call_reports WHERE 1=1';
        $reportParams = [];
        if ($filterDevice !== '') {
            $reportSql .= ' AND device_id = ?';
            $reportParams[] = $filterDevice;
        }
        if ($search !== '') {
            $like = '%' . $search . '%';
            $reportSql .= ' AND (device_id LIKE ? OR caller_name LIKE ? OR phone_number LIKE ? OR sip_number LIKE ?)';
            array_push($reportParams, $like, $like, $like, $like);
        }
        $reportSql .= ' ORDER BY device_serial ASC, id DESC LIMIT 200';
        $stmtRep = $pdo->prepare($reportSql);
        $stmtRep->execute($reportParams);
        $reports = $stmtRep->fetchAll();
    ?>

        <!-- KPI Dashboard -->
        <div class="grid-4">
            <div class="card">
                <div class="kpi-title">Total Installed Devices</div>
                <div class="kpi-val" style="color:var(--primary);"><?= $totalDevices ?></div>
                <div class="kpi-sub">Unique devices with Salam Caller installed</div>
            </div>
            <div class="card">
                <div class="kpi-title">Online / Offline Devices</div>
                <div class="kpi-val">
                    <span style="color:var(--green);"><?= $onlineDevices ?></span>
                    <span style="font-size:18px; color:var(--muted);"> / <?= $offlineDevices ?></span>
                </div>
                <div class="kpi-sub">Green = Online (seen within 90s)</div>
            </div>
            <div class="card">
                <div class="kpi-title">Active Calls Running</div>
                <div class="kpi-val" style="color:<?= $activeCallsCount > 0 ? 'var(--red)' : 'var(--text)' ?>;">
                    <?= $activeCallsCount ?>
                </div>
                <div class="kpi-sub">Live SIM &amp; SIP calls active right now</div>
            </div>
            <div class="card">
                <div class="kpi-title">Call Reports Logged</div>
                <div class="kpi-val"><?= $totalReports ?></div>
                <div class="kpi-sub">Text call logs synced (without voice audio)</div>
            </div>
        </div>

        <!-- Control Forms: Maintenance, Update, Push Notification -->
        <div class="grid-3">
            <!-- Maintenance -->
            <div class="card">
                <h2>
                    <span>Maintenance Control</span>
                    <span class="pill <?= $maintEnabled ? 'pill-amber' : 'pill-gray' ?>">
                        <?= $maintEnabled ? 'ON' : 'OFF' ?>
                    </span>
                </h2>
                <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="save_maintenance">
                    <label class="check-row">
                        <input type="checkbox" name="maintenance_enabled" value="1" <?= $maintEnabled ? 'checked' : '' ?>>
                        <span>Turn Maintenance ON</span>
                    </label>
                    <label class="check-row">
                        <input type="checkbox" name="maintenance_blocking" value="1" <?= $maintBlocking ? 'checked' : '' ?>>
                        <span>Lock App Screen (Blocking Mode)</span>
                    </label>
                    <label>Title</label>
                    <input type="text" name="maintenance_title" value="<?= h($maintTitle) ?>" required>
                    <label>Message</label>
                    <textarea name="maintenance_message"><?= h($maintMsg) ?></textarea>
                    <label>Expected Finish Time (Optional)</label>
                    <input type="text" name="maintenance_eta" value="<?= h($maintEta) ?>" placeholder="e.g. 30 minutes / 10:30 PM">
                    <button class="btn" type="submit" style="width:100%;">Save Maintenance Settings</button>
                </form>
            </div>

            <!-- App Update -->
            <div class="card">
                <h2>
                    <span>App Update Control</span>
                    <span class="pill <?= $updEnabled ? 'pill-green' : 'pill-gray' ?>">
                        <?= $updEnabled ? 'ON' : 'OFF' ?>
                    </span>
                </h2>
                <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="save_update">
                    <label class="check-row">
                        <input type="checkbox" name="update_enabled" value="1" <?= $updEnabled ? 'checked' : '' ?>>
                        <span>Turn App Update Notice ON</span>
                    </label>
                    <label class="check-row">
                        <input type="checkbox" name="update_force" value="1" <?= $updForce ? 'checked' : '' ?>>
                        <span>Force Update (Hide Later button)</span>
                    </label>
                    <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                        <div>
                            <label>Version Code</label>
                            <input type="number" name="update_version_code" min="1" value="<?= h($updCode) ?>">
                        </div>
                        <div>
                            <label>Version Name</label>
                            <input type="text" name="update_version_name" value="<?= h($updName) ?>" placeholder="e.g. 2.0">
                        </div>
                    </div>
                    <label>APK / Release Download Link (https://...)</label>
                    <input type="url" name="update_download_url" value="<?= h($updUrl) ?>" placeholder="https://www.salam.whf.bz/Salam_Caller/SalamCaller_v2.apk">
                    <label>Title</label>
                    <input type="text" name="update_title" value="<?= h($updTitle) ?>">
                    <label>What's New Message</label>
                    <textarea name="update_message"><?= h($updMsg) ?></textarea>
                    <button class="btn" type="submit" style="width:100%;">Save Update Settings</button>
                </form>
            </div>

            <!-- Push Notification -->
            <div class="card">
                <h2>
                    <span>Push Notification</span>
                    <span class="pill <?= $activeNotif ? 'pill-blue' : 'pill-gray' ?>">
                        <?= $activeNotif ? 'ACTIVE #' . (int)$activeNotif['id'] : 'NONE' ?>
                    </span>
                </h2>
                <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="send_notification">
                    <label>Notification Title</label>
                    <input type="text" name="notif_title" placeholder="e.g. Important Announcement" required>
                    <label>Notification Message</label>
                    <textarea name="notif_message" placeholder="Write the notification message for all app users..." required></textarea>
                    <label>Optional Action Link (https://...)</label>
                    <input type="url" name="notif_url" placeholder="https://www.salam.whf.bz/...">
                    <button class="btn" type="submit" style="width:100%;">Send Notification Now</button>
                </form>

                <?php if ($activeNotif): ?>
                    <div style="margin-top:14px; padding:12px; background:var(--primary-soft); border-radius:12px;">
                        <div style="font-size:12px; font-weight:700; color:var(--primary);">CURRENTLY ACTIVE NOTICE</div>
                        <div style="font-weight:700; margin-top:4px;"><?= h((string)$activeNotif['title']) ?></div>
                        <div style="font-size:13px; color:#374151;"><?= h((string)$activeNotif['message']) ?></div>
                        <form method="post" style="margin-top:8px;">
                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                            <input type="hidden" name="act" value="clear_notification">
                            <button class="btn btn-danger" type="submit" style="padding:6px 12px; font-size:12px;">Clear Active Notification</button>
                        </form>
                    </div>
                <?php endif; ?>
            </div>
        </div>

        <!-- Installed Devices Table -->
        <div class="card" style="margin-bottom:20px;">
            <h2>
                <span>Installed Devices (Total: <?= $totalDevices ?>)</span>
                <span class="pill pill-green"><?= $onlineDevices ?> Online</span>
            </h2>
            <div class="table-wrap">
                <table>
                    <thead>
                        <tr>
                            <th>Serial</th>
                            <th>Device ID</th>
                            <th>Device Model</th>
                            <th>Android / App</th>
                            <th>SIP Account</th>
                            <th>Status</th>
                            <th>Active Call</th>
                            <th>Installed</th>
                            <th>Last Seen</th>
                            <th>Reports</th>
                        </tr>
                    </thead>
                    <tbody>
                        <?php if (empty($devices)): ?>
                            <tr><td colspan="10" style="text-align:center; color:var(--muted);">No devices registered yet. Devices appear automatically after opening Salam Caller.</td></tr>
                        <?php else: foreach ($devices as $d):
                            $online = ((int)$d['is_online'] === 1) && ((int)$d['last_seen_at'] >= $cutoff);
                            $inCall = $online && ((int)$d['active_call'] === 1);
                        ?>
                            <tr>
                                <td><strong>#<?= (int)$d['device_serial'] ?></strong></td>
                                <td class="mono"><?= h((string)$d['device_id']) ?></td>
                                <td><?= h((string)$d['device_model'] ?: 'Android') ?></td>
                                <td>Android <?= h((string)$d['android_version'] ?: '?') ?> • v<?= h((string)$d['app_version'] ?: '1.0') ?></td>
                                <td><?= h((string)$d['sip_username'] ?: '-') ?></td>
                                <td>
                                    <span class="pill <?= $online ? 'pill-green' : 'pill-gray' ?>">
                                        <?= $online ? 'Online' : 'Offline' ?>
                                    </span>
                                </td>
                                <td>
                                    <?php if ($inCall): ?>
                                        <span class="pill pill-red">
                                            Active (<?= h((string)$d['active_call_channel'] ?: 'Call') ?>: <?= h((string)$d['active_call_number'] ?: 'In Call') ?>)
                                        </span>
                                    <?php else: ?>
                                        <span class="pill pill-gray">Idle</span>
                                    <?php endif; ?>
                                </td>
                                <td><?= date('d M Y, h:i A', (int)$d['installed_at']) ?></td>
                                <td><?= date('d M Y, h:i A', (int)$d['last_seen_at']) ?></td>
                                <td>
                                    <a class="btn btn-outline" style="padding:4px 10px; font-size:12px;" href="admin.php?device_id=<?= urlencode((string)$d['device_id']) ?>#reports">
                                        View Logs
                                    </a>
                                </td>
                            </tr>
                        <?php endforeach; endif; ?>
                    </tbody>
                </table>
            </div>
        </div>

        <!-- Call Reports Table (Serial by Device ID, Text Only - No Voice) -->
        <div class="card" id="reports" style="margin-bottom:20px;">
            <h2>
                <span>Call Reports by Device Serial (No Voice Audio)</span>
                <?php if (!empty($reports)): ?>
                    <form method="post" style="margin:0;" onsubmit="return confirm('Delete all call reports from Admin Panel?');">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="clear_reports">
                        <button class="btn btn-danger" type="submit" style="padding:6px 12px; font-size:12px;">Clear Reports</button>
                    </form>
                <?php endif; ?>
            </h2>
            <form method="get" class="filter-bar">
                <select name="device_id">
                    <option value="">All Devices (Serial Order)</option>
                    <?php foreach ($devices as $d): ?>
                        <option value="<?= h((string)$d['device_id']) ?>" <?= $filterDevice === (string)$d['device_id'] ? 'selected' : '' ?>>
                            #<?= (int)$d['device_serial'] ?> — <?= h((string)$d['device_id']) ?> (<?= h((string)$d['device_model']) ?>)
                        </option>
                    <?php endforeach; ?>
                </select>
                <input type="text" name="q" value="<?= h($search) ?>" placeholder="Search caller, number, SIP...">
                <button class="btn" type="submit">Filter</button>
                <?php if ($filterDevice !== '' || $search !== ''): ?>
                    <a class="btn btn-outline" href="admin.php#reports">Reset</a>
                <?php endif; ?>
            </form>
            <div class="table-wrap">
                <table>
                    <thead>
                        <tr>
                            <th>Device Serial</th>
                            <th>Device ID</th>
                            <th>Caller Name</th>
                            <th>Number</th>
                            <th>SIP Number</th>
                            <th>Channel</th>
                            <th>Direction</th>
                            <th>Duration</th>
                            <th>Missed Alert</th>
                            <th>Call Time / Date</th>
                        </tr>
                    </thead>
                    <tbody>
                        <?php if (empty($reports)): ?>
                            <tr><td colspan="10" style="text-align:center; color:var(--muted);">No call reports received yet.</td></tr>
                        <?php else: foreach ($reports as $r):
                            $missed = (int)$r['is_missed'] === 1;
                        ?>
                            <tr>
                                <td><strong>#<?= (int)$r['device_serial'] ?></strong></td>
                                <td class="mono"><?= h((string)$r['device_id']) ?></td>
                                <td><?= h((string)$r['caller_name']) ?></td>
                                <td class="mono"><?= h((string)$r['phone_number']) ?></td>
                                <td class="mono"><?= h((string)$r['sip_number']) ?></td>
                                <td><span class="pill pill-blue"><?= h((string)$r['channel']) ?></span></td>
                                <td><?= h((string)$r['direction']) ?></td>
                                <td class="mono"><?= h((string)$r['duration_text']) ?></td>
                                <td>
                                    <span class="pill <?= $missed ? 'pill-red' : 'pill-gray' ?>">
                                        <?= $missed ? 'YES - MISSED' : 'No' ?>
                                    </span>
                                </td>
                                <td><?= h((string)$r['call_time_text']) ?></td>
                            </tr>
                        <?php endforeach; endif; ?>
                    </tbody>
                </table>
            </div>
        </div>

        <!-- Admin Password -->
        <?php if (!is_string(getenv('SALAM_ADMIN_PASSWORD')) || trim((string)getenv('SALAM_ADMIN_PASSWORD')) === ''): ?>
            <div class="card" style="max-width:460px;">
                <h2>Change Admin Password</h2>
                <form method="post" style="display:flex; gap:10px; align-items:flex-end; flex-wrap:wrap;">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="change_password">
                    <div style="flex:1; min-width:200px;">
                        <label>New Password (min 6 characters)</label>
                        <input type="password" name="new_password" required minlength="6" style="margin-bottom:0;">
                    </div>
                    <button class="btn" type="submit">Update Password</button>
                </form>
            </div>
        <?php endif; ?>

    <?php endif; ?>
</div>

<?php if ($isAuthed): ?>
<script>
setTimeout(function () {
    if (!document.activeElement || ['INPUT', 'TEXTAREA', 'SELECT'].indexOf(document.activeElement.tagName) === -1) {
        window.location.reload();
    }
}, 20000);
</script>
<?php endif; ?>
</body>
</html>
