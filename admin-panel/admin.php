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
        } elseif ($act === 'save_telegram') {
            $tgToken = trim((string)($_POST['tg_bot_token'] ?? ''));
            $tgChat = trim((string)($_POST['tg_chat_id'] ?? ''));
            if ($tgToken !== '' && !preg_match('/^[0-9]+:[A-Za-z0-9_-]{20,}$/', $tgToken)) {
                $flash = 'Invalid Telegram Bot Token format.';
                $flashType = 'err';
            } elseif ($tgChat !== '' && !preg_match('/^-?[0-9]+$/', $tgChat)) {
                $flash = 'Telegram Chat ID must be numeric.';
                $flashType = 'err';
            } else {
                set_setting($pdo, 'tg_bot_token', $tgToken);
                set_setting($pdo, 'tg_chat_id', $tgChat);
                $flash = ($tgToken !== '' && $tgChat !== '')
                    ? 'Telegram Bot Relay enabled for call reports & voice recordings.'
                    : 'Telegram Bot Relay settings cleared.';
            }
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
    --bg: #eef2f8;
    --bg-accent: radial-gradient(circle at 12% 0%, #dbeafe 0%, rgba(219,234,254,0) 42%),
                 radial-gradient(circle at 88% 8%, #e0e7ff 0%, rgba(224,231,255,0) 38%);
    --card: #ffffff;
    --card-soft: #f8fafc;
    --text: #0f172a;
    --muted: #64748b;
    --border: #e2e8f0;
    --border-strong: #cbd5e1;
    --primary: #1d4ed8;
    --primary-2: #2563eb;
    --primary-soft: #eff6ff;
    --green: #15803d;
    --green-soft: #dcfce7;
    --red: #dc2626;
    --red-soft: #fee2e2;
    --amber: #b45309;
    --amber-soft: #fef3c7;
    --violet: #6d28d9;
    --violet-soft: #ede9fe;
    --shadow-sm: 0 2px 8px rgba(15, 23, 42, 0.04);
    --shadow-md: 0 10px 26px rgba(15, 23, 42, 0.07);
}
* { box-sizing: border-box; }
html { scroll-behavior: smooth; }
body {
    margin: 0;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Inter, sans-serif;
    background: var(--bg);
    background-image: var(--bg-accent);
    color: var(--text);
    line-height: 1.48;
    min-height: 100vh;
}

/* Sticky Top Navigation */
.topbar {
    position: sticky;
    top: 0;
    z-index: 40;
    background: linear-gradient(120deg, #0f172a 0%, #1e3a8a 58%, #1d4ed8 100%);
    color: #fff;
    padding: 14px 24px;
    box-shadow: 0 6px 24px rgba(15, 23, 42, 0.16);
}
.topbar-inner {
    max-width: 1380px;
    margin: 0 auto;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 14px;
}
.brand {
    display: flex;
    align-items: center;
    gap: 12px;
}
.brand-badge {
    width: 42px;
    height: 42px;
    border-radius: 13px;
    background: linear-gradient(135deg, #38bdf8, #3b82f6);
    display: grid;
    place-items: center;
    font-weight: 800;
    font-size: 16px;
    letter-spacing: 0.5px;
    color: #fff;
    box-shadow: 0 4px 12px rgba(56, 189, 248, 0.35);
    flex-shrink: 0;
}
.topbar h1 { margin: 0; font-size: 18px; font-weight: 800; letter-spacing: -0.2px; }
.topbar small { display: block; opacity: 0.82; font-size: 12px; }

.top-nav {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 6px;
}
.nav-pill {
    color: rgba(255,255,255,0.88);
    text-decoration: none;
    font-size: 12.5px;
    font-weight: 600;
    padding: 7px 12px;
    border-radius: 999px;
    background: rgba(255,255,255,0.10);
    border: 1px solid rgba(255,255,255,0.14);
    transition: all 0.16s ease;
}
.nav-pill:hover { background: rgba(255,255,255,0.22); color: #fff; }

.top-actions {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    align-items: center;
}

.container {
    max-width: 1380px;
    margin: 22px auto;
    padding: 0 18px 54px;
}

.section-header {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    margin: 26px 0 14px;
}
.section-title {
    margin: 0;
    font-size: 18px;
    font-weight: 800;
    letter-spacing: -0.2px;
    display: flex;
    align-items: center;
    gap: 10px;
}
.section-sub {
    font-size: 13px;
    color: var(--muted);
    margin-top: 2px;
}

/* Grids */
.grid-4 {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(235px, 1fr));
    gap: 16px;
}
.grid-3 {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(330px, 1fr));
    gap: 18px;
}
.grid-2 {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(350px, 1fr));
    gap: 18px;
}
.cards-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
    gap: 16px;
}
.reports-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(315px, 1fr));
    gap: 16px;
}

/* Cards */
.card {
    background: var(--card);
    border: 1px solid var(--border);
    border-radius: 18px;
    padding: 18px;
    box-shadow: var(--shadow-sm);
    position: relative;
    overflow: hidden;
    transition: transform 0.16s ease, box-shadow 0.16s ease, border-color 0.16s ease;
}
.card-hover:hover {
    transform: translateY(-2px);
    box-shadow: var(--shadow-md);
    border-color: var(--border-strong);
}
.accent-top::before {
    content: "";
    position: absolute;
    left: 0;
    right: 0;
    top: 0;
    height: 4px;
    background: var(--accent, var(--primary));
}

/* KPI Cards */
.kpi-card {
    padding: 18px 18px 16px;
}
.kpi-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
}
.kpi-title {
    font-size: 12px;
    color: var(--muted);
    font-weight: 700;
    text-transform: uppercase;
    letter-spacing: 0.55px;
}
.kpi-icon {
    width: 36px;
    height: 36px;
    border-radius: 11px;
    display: grid;
    place-items: center;
    font-size: 16px;
    font-weight: 800;
    flex-shrink: 0;
}
.kpi-val {
    font-size: 32px;
    font-weight: 800;
    margin-top: 8px;
    font-variant-numeric: tabular-nums;
    letter-spacing: -0.5px;
}
.kpi-sub {
    font-size: 12.5px;
    color: var(--muted);
    margin-top: 6px;
}
.progress-track {
    height: 7px;
    border-radius: 999px;
    background: #e2e8f0;
    overflow: hidden;
    margin-top: 10px;
}
.progress-fill {
    height: 100%;
    border-radius: 999px;
    background: linear-gradient(90deg, #16a34a, #22c55e);
}

/* Headings & Forms */
h2 {
    margin: 0 0 14px;
    font-size: 16.5px;
    font-weight: 800;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
}
label {
    display: block;
    font-size: 12.5px;
    font-weight: 700;
    margin-bottom: 5px;
    color: #334155;
}
input[type="text"], input[type="url"], input[type="number"], input[type="password"], textarea, select {
    width: 100%;
    padding: 10px 12px;
    border: 1px solid #cbd5e1;
    border-radius: 11px;
    font-size: 13.5px;
    margin-bottom: 12px;
    font-family: inherit;
    background: #fcfdff;
    color: var(--text);
    transition: border-color 0.15s ease, box-shadow 0.15s ease;
}
input:focus, textarea:focus, select:focus {
    outline: none;
    border-color: var(--primary-2);
    box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.14);
    background: #fff;
}
textarea { min-height: 74px; resize: vertical; }

/* Toggle Switch Rows */
.switch-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: 10px 12px;
    background: var(--card-soft);
    border: 1px solid var(--border);
    border-radius: 12px;
    margin-bottom: 10px;
    font-size: 13.5px;
    font-weight: 700;
    color: #1e293b;
    cursor: pointer;
}
.switch-row input[type="checkbox"] {
    appearance: none;
    -webkit-appearance: none;
    width: 44px;
    height: 24px;
    border-radius: 999px;
    background: #cbd5e1;
    position: relative;
    cursor: pointer;
    flex-shrink: 0;
    margin: 0;
    transition: background 0.18s ease;
}
.switch-row input[type="checkbox"]::after {
    content: "";
    position: absolute;
    width: 18px;
    height: 18px;
    border-radius: 50%;
    background: #fff;
    top: 3px;
    left: 3px;
    box-shadow: 0 1px 4px rgba(0,0,0,0.2);
    transition: transform 0.18s ease;
}
.switch-row input[type="checkbox"]:checked {
    background: var(--primary-2);
}
.switch-row input[type="checkbox"]:checked::after {
    transform: translateX(20px);
}

/* Buttons */
.btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 6px;
    background: linear-gradient(135deg, var(--primary), var(--primary-2));
    color: #fff;
    border: none;
    border-radius: 11px;
    padding: 10px 16px;
    font-size: 13.5px;
    font-weight: 700;
    cursor: pointer;
    text-decoration: none;
    transition: transform 0.12s ease, opacity 0.15s ease, box-shadow 0.15s ease;
}
.btn:hover { opacity: 0.94; box-shadow: 0 4px 12px rgba(29, 78, 216, 0.22); }
.btn:active { transform: scale(0.99); }
.btn-sm { padding: 7px 12px; font-size: 12.5px; border-radius: 9px; }
.btn-danger { background: linear-gradient(135deg, #dc2626, #ef4444); }
.btn-danger:hover { box-shadow: 0 4px 12px rgba(220, 38, 38, 0.25); }
.btn-outline { background: #fff; color: var(--primary); border: 1px solid #bfdbfe; }
.btn-outline:hover { background: var(--primary-soft); box-shadow: none; }
.btn-light {
    background: rgba(255,255,255,0.14);
    color: #fff;
    border: 1px solid rgba(255,255,255,0.22);
}
.btn-light:hover { background: rgba(255,255,255,0.24); box-shadow: none; }

/* Pills & Badges */
.pill {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    padding: 3px 10px;
    border-radius: 999px;
    font-size: 11.5px;
    font-weight: 800;
    letter-spacing: 0.2px;
    white-space: nowrap;
}
.pill-green { background: var(--green-soft); color: var(--green); }
.pill-red { background: var(--red-soft); color: var(--red); }
.pill-amber { background: var(--amber-soft); color: var(--amber); }
.pill-blue { background: var(--primary-soft); color: var(--primary); }
.pill-violet { background: var(--violet-soft); color: var(--violet); }
.pill-gray { background: #f1f5f9; color: #475569; }

.dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    display: inline-block;
}
.dot-green { background: #16a34a; }
.dot-gray { background: #94a3b8; }
.dot-red {
    background: #ef4444;
    box-shadow: 0 0 0 0 rgba(239, 68, 68, 0.7);
    animation: pulse-red 1.5s infinite;
}
@keyframes pulse-red {
    0% { box-shadow: 0 0 0 0 rgba(239, 68, 68, 0.65); }
    70% { box-shadow: 0 0 0 8px rgba(239, 68, 68, 0); }
    100% { box-shadow: 0 0 0 0 rgba(239, 68, 68, 0); }
}

/* Segmented View & Filter Pills */
.toolbar {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    margin-bottom: 14px;
}
.seg-group {
    display: inline-flex;
    background: #e2e8f0;
    padding: 3px;
    border-radius: 11px;
    gap: 3px;
}
.seg-btn {
    border: none;
    background: transparent;
    color: #475569;
    font-size: 12.5px;
    font-weight: 700;
    padding: 6px 12px;
    border-radius: 8px;
    cursor: pointer;
    transition: all 0.15s ease;
}
.seg-btn.active {
    background: #fff;
    color: var(--primary);
    box-shadow: 0 1px 4px rgba(15,23,42,0.1);
}

/* Device & Report Grid Cards */
.device-card, .report-card {
    display: flex;
    flex-direction: column;
    gap: 12px;
    padding: 16px;
}
.card-top-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    flex-wrap: wrap;
}
.serial-badge {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    padding: 4px 10px;
    border-radius: 9px;
    background: #0f172a;
    color: #fff;
    font-size: 12px;
    font-weight: 800;
}
.device-name {
    font-size: 16px;
    font-weight: 800;
    color: var(--text);
    line-height: 1.25;
}
.device-os {
    font-size: 12.5px;
    color: var(--muted);
    margin-top: 2px;
}
.meta-grid {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 8px;
    background: var(--card-soft);
    border: 1px solid var(--border);
    border-radius: 12px;
    padding: 10px;
}
.meta-cell { min-width: 0; }
.meta-label {
    font-size: 10.5px;
    text-transform: uppercase;
    letter-spacing: 0.45px;
    color: var(--muted);
    font-weight: 700;
}
.meta-val {
    font-size: 12.5px;
    font-weight: 700;
    color: var(--text);
    margin-top: 2px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}
.id-chip {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    background: #f1f5f9;
    border: 1px dashed #cbd5e1;
    border-radius: 10px;
    padding: 7px 10px;
}
.mono { font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, monospace; font-size: 12px; }
.copy-btn {
    border: none;
    background: #fff;
    color: var(--primary);
    border: 1px solid #cbd5e1;
    border-radius: 7px;
    padding: 3px 8px;
    font-size: 11px;
    font-weight: 700;
    cursor: pointer;
    flex-shrink: 0;
}
.copy-btn:hover { background: var(--primary-soft); }

.call-live-banner {
    background: #fef2f2;
    border: 1px solid #fecaca;
    color: #991b1b;
    border-radius: 11px;
    padding: 8px 11px;
    font-size: 12.5px;
    font-weight: 700;
    display: flex;
    align-items: center;
    gap: 8px;
}
.card-footer-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    margin-top: auto;
    padding-top: 4px;
}

.report-caller {
    font-size: 15.5px;
    font-weight: 800;
    color: var(--text);
}
.report-number {
    font-size: 13.5px;
    font-weight: 700;
    color: var(--primary);
    margin-top: 2px;
}

/* Table View Fallback */
.table-wrap { overflow-x: auto; }
table { width: 100%; border-collapse: collapse; font-size: 13px; }
th, td { text-align: left; padding: 10px 10px; border-bottom: 1px solid var(--border); white-space: nowrap; }
th { font-size: 11.5px; color: var(--muted); text-transform: uppercase; letter-spacing: 0.45px; background: #f8fafc; }
tr:hover td { background: #f8fafc; }

.alert { padding: 13px 16px; border-radius: 13px; margin-bottom: 16px; font-weight: 700; font-size: 13.5px; border: 1px solid transparent; }
.alert-ok { background: var(--green-soft); color: #166534; border-color: #bbf7d0; }
.alert-err { background: var(--red-soft); color: #991b1b; border-color: #fecaca; }

.auth-box { max-width: 440px; margin: 64px auto; padding: 26px; }
.filter-bar { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; margin-bottom: 16px; }
.filter-bar input, .filter-bar select { width: auto; min-width: 210px; margin-bottom: 0; flex: 1 1 210px; }

.empty-card {
    text-align: center;
    padding: 34px 20px;
    color: var(--muted);
    font-weight: 600;
    font-size: 14px;
}
.hidden { display: none !important; }
</style>
</head>
<body>

<div class="topbar">
    <div class="topbar-inner">
        <div class="brand">
            <div class="brand-badge">SC</div>
            <div>
                <h1>Salam Caller • Admin Control Grid</h1>
                <small>Maintenance, App Updates, Push Notifications, Live Devices &amp; Call Reports</small>
            </div>
        </div>
        <?php if ($isAuthed): ?>
            <nav class="top-nav" aria-label="Dashboard sections">
                <a class="nav-pill" href="#overview">Overview</a>
                <a class="nav-pill" href="#controls">Controls</a>
                <a class="nav-pill" href="#devices">Devices</a>
                <a class="nav-pill" href="#reports">Call Reports</a>
                <a class="nav-pill" href="#relay">Relay &amp; Security</a>
            </nav>
            <div class="top-actions">
                <button type="button" id="autoRefreshToggle" class="btn btn-light btn-sm" onclick="toggleAutoRefresh()">Auto Refresh: ON</button>
                <a class="btn btn-light btn-sm" href="admin.php">Refresh Now</a>
                <form method="post" style="margin:0;">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="logout">
                    <button class="btn btn-light btn-sm" type="submit">Logout</button>
                </form>
            </div>
        <?php endif; ?>
    </div>
</div>

<div class="container">
    <?php if ($flash !== ''): ?>
        <div class="alert <?= $flashType === 'err' ? 'alert-err' : 'alert-ok' ?>"><?= h($flash) ?></div>
    <?php endif; ?>

    <?php if (!$isAuthed): ?>
        <div class="card accent-top auth-box" style="--accent: linear-gradient(90deg, #1d4ed8, #38bdf8);">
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
                <p style="font-size:13px; color:var(--muted); margin-top:0;">
                    Sign in to manage Salam Caller maintenance, updates, notifications, live devices, and call reports.
                </p>
                <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="login">
                    <label>Admin Password</label>
                    <input type="password" name="password" required autofocus>
                    <button class="btn" type="submit" style="width:100%;">Sign In to Control Grid</button>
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
        $onlinePct = $totalDevices > 0 ? (int)round(($onlineDevices / $totalDevices) * 100) : 0;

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

        $tgBotToken = get_setting($pdo, 'tg_bot_token', '');
        $tgChatId = get_setting($pdo, 'tg_chat_id', '');
        $tgRelayConfigured = ($tgBotToken !== '' && $tgChatId !== '');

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

        <!-- KPI Overview Grid -->
        <div id="overview" class="section-header" style="margin-top:4px;">
            <div>
                <h2 class="section-title" style="margin:0;">Live Overview</h2>
                <div class="section-sub">Real-time app installations, device presence, active calls &amp; synced call logs</div>
            </div>
            <span class="pill pill-blue">Updated <?= date('h:i:s A') ?></span>
        </div>

        <div class="grid-4">
            <div class="card card-hover accent-top kpi-card" style="--accent: linear-gradient(90deg, #1d4ed8, #38bdf8);">
                <div class="kpi-head">
                    <div class="kpi-title">Installed Devices</div>
                    <div class="kpi-icon" style="background:var(--primary-soft); color:var(--primary);">ID</div>
                </div>
                <div class="kpi-val" style="color:var(--primary);"><?= $totalDevices ?></div>
                <div class="kpi-sub">Unique Android devices registered</div>
            </div>

            <div class="card card-hover accent-top kpi-card" style="--accent: linear-gradient(90deg, #16a34a, #4ade80);">
                <div class="kpi-head">
                    <div class="kpi-title">Online / Offline</div>
                    <div class="kpi-icon" style="background:var(--green-soft); color:var(--green);">ON</div>
                </div>
                <div class="kpi-val">
                    <span style="color:var(--green);"><?= $onlineDevices ?></span>
                    <span style="font-size:18px; color:var(--muted);"> / <?= $offlineDevices ?></span>
                </div>
                <div class="progress-track" title="<?= $onlinePct ?>% online">
                    <div class="progress-fill" style="width:<?= $onlinePct ?>%;"></div>
                </div>
                <div class="kpi-sub"><?= $onlinePct ?>% online (seen within 90s)</div>
            </div>

            <div class="card card-hover accent-top kpi-card" style="--accent: linear-gradient(90deg, #dc2626, #fb7185);">
                <div class="kpi-head">
                    <div class="kpi-title">Active Calls Running</div>
                    <div class="kpi-icon" style="background:var(--red-soft); color:var(--red);">
                        <?php if ($activeCallsCount > 0): ?>
                            <span class="dot dot-red"></span>
                        <?php else: ?>
                            0
                        <?php endif; ?>
                    </div>
                </div>
                <div class="kpi-val" style="color:<?= $activeCallsCount > 0 ? 'var(--red)' : 'var(--text)' ?>;">
                    <?= $activeCallsCount ?>
                </div>
                <div class="kpi-sub">Live SIM &amp; SIP calls active right now</div>
            </div>

            <div class="card card-hover accent-top kpi-card" style="--accent: linear-gradient(90deg, #6d28d9, #a78bfa);">
                <div class="kpi-head">
                    <div class="kpi-title">Call Reports Logged</div>
                    <div class="kpi-icon" style="background:var(--violet-soft); color:var(--violet);">LOG</div>
                </div>
                <div class="kpi-val" style="color:var(--violet);"><?= $totalReports ?></div>
                <div class="kpi-sub">Text logs synced (voice goes to Telegram)</div>
            </div>
        </div>

        <!-- Remote App Controls Grid -->
        <div id="controls" class="section-header">
            <div>
                <h2 class="section-title" style="margin:0;">Remote App Control Grid</h2>
                <div class="section-sub">Control maintenance banners, app updates, and live push alerts across all devices</div>
            </div>
        </div>

        <div class="grid-3">
            <!-- Maintenance Card -->
            <div class="card card-hover accent-top" style="--accent: linear-gradient(90deg, #d97706, #fbbf24);">
                <h2>
                    <span>Maintenance Control</span>
                    <span class="pill <?= $maintEnabled ? 'pill-amber' : 'pill-gray' ?>">
                        <?= $maintEnabled ? 'LIVE ON' : 'OFF' ?>
                    </span>
                </h2>
                <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="save_maintenance">
                    <label class="switch-row">
                        <span>Turn Maintenance ON</span>
                        <input type="checkbox" name="maintenance_enabled" value="1" <?= $maintEnabled ? 'checked' : '' ?>>
                    </label>
                    <label class="switch-row">
                        <span>Lock App Screen (Blocking Mode)</span>
                        <input type="checkbox" name="maintenance_blocking" value="1" <?= $maintBlocking ? 'checked' : '' ?>>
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

            <!-- App Update Card -->
            <div class="card card-hover accent-top" style="--accent: linear-gradient(90deg, #15803d, #22c55e);">
                <h2>
                    <span>App Update Control</span>
                    <span class="pill <?= $updEnabled ? 'pill-green' : 'pill-gray' ?>">
                        <?= $updEnabled ? 'LIVE ON' : 'OFF' ?>
                    </span>
                </h2>
                <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="save_update">
                    <label class="switch-row">
                        <span>Turn App Update Notice ON</span>
                        <input type="checkbox" name="update_enabled" value="1" <?= $updEnabled ? 'checked' : '' ?>>
                    </label>
                    <label class="switch-row">
                        <span>Force Update (Hide Later button)</span>
                        <input type="checkbox" name="update_force" value="1" <?= $updForce ? 'checked' : '' ?>>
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

            <!-- Push Notification Card -->
            <div class="card card-hover accent-top" style="--accent: linear-gradient(90deg, #1d4ed8, #60a5fa);">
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
                    <div style="margin-top:14px; padding:12px; background:var(--primary-soft); border:1px solid #bfdbfe; border-radius:12px;">
                        <div style="font-size:11px; font-weight:800; color:var(--primary); letter-spacing:0.4px;">CURRENTLY ACTIVE NOTICE</div>
                        <div style="font-weight:800; margin-top:4px;"><?= h((string)$activeNotif['title']) ?></div>
                        <div style="font-size:13px; color:#334155; margin-top:2px;"><?= h((string)$activeNotif['message']) ?></div>
                        <form method="post" style="margin-top:10px;">
                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                            <input type="hidden" name="act" value="clear_notification">
                            <button class="btn btn-danger btn-sm" type="submit">Clear Active Notification</button>
                        </form>
                    </div>
                <?php endif; ?>
            </div>
        </div>

        <!-- Installed Devices Section (Grid View Default) -->
        <div id="devices" class="section-header">
            <div>
                <h2 class="section-title" style="margin:0;">
                    <span>Installed Devices</span>
                    <span class="pill pill-blue"><?= $totalDevices ?> Total</span>
                    <span class="pill pill-green"><?= $onlineDevices ?> Online</span>
                </h2>
                <div class="section-sub">Ordered by unique device serial with live online status &amp; active call telemetry</div>
            </div>
            <div class="toolbar" style="margin-bottom:0;">
                <div class="seg-group" role="group" aria-label="Filter devices">
                    <button type="button" class="seg-btn active" onclick="filterDevices('all', this)">All</button>
                    <button type="button" class="seg-btn" onclick="filterDevices('online', this)">Online</button>
                    <button type="button" class="seg-btn" onclick="filterDevices('incall', this)">In Call</button>
                    <button type="button" class="seg-btn" onclick="filterDevices('offline', this)">Offline</button>
                </div>
                <div class="seg-group" role="group" aria-label="Devices layout">
                    <button type="button" id="devViewGridBtn" class="seg-btn active" onclick="setSectionView('devices', 'grid')">Grid View</button>
                    <button type="button" id="devViewTableBtn" class="seg-btn" onclick="setSectionView('devices', 'table')">Table View</button>
                </div>
            </div>
        </div>

        <?php if (empty($devices)): ?>
            <div class="card empty-card">No devices registered yet. Devices appear automatically after opening Salam Caller.</div>
        <?php else: ?>
            <!-- Devices Card Grid -->
            <div id="devicesGridView" class="cards-grid">
                <?php foreach ($devices as $d):
                    $online = ((int)$d['is_online'] === 1) && ((int)$d['last_seen_at'] >= $cutoff);
                    $inCall = $online && ((int)$d['active_call'] === 1);
                    $statusKey = $inCall ? 'online incall' : ($online ? 'online' : 'offline');
                    $accentGrad = $inCall
                        ? 'linear-gradient(90deg, #dc2626, #fb7185)'
                        : ($online ? 'linear-gradient(90deg, #16a34a, #4ade80)' : 'linear-gradient(90deg, #94a3b8, #cbd5e1)');
                    $devId = (string)$d['device_id'];
                ?>
                    <div class="card card-hover accent-top device-card" data-device-status="<?= $statusKey ?>" style="--accent: <?= $accentGrad ?>;">
                        <div class="card-top-row">
                            <span class="serial-badge">#<?= (int)$d['device_serial'] ?></span>
                            <div style="display:flex; gap:6px; align-items:center; flex-wrap:wrap;">
                                <span class="pill <?= $online ? 'pill-green' : 'pill-gray' ?>">
                                    <span class="dot <?= $online ? 'dot-green' : 'dot-gray' ?>"></span>
                                    <?= $online ? 'Online' : 'Offline' ?>
                                </span>
                                <?php if ($inCall): ?>
                                    <span class="pill pill-red">
                                        <span class="dot dot-red"></span>
                                        In Call
                                    </span>
                                <?php endif; ?>
                            </div>
                        </div>

                        <div>
                            <div class="device-name"><?= h((string)$d['device_model'] ?: 'Android Device') ?></div>
                            <div class="device-os">Android <?= h((string)$d['android_version'] ?: '?') ?> • Salam Caller v<?= h((string)$d['app_version'] ?: '1.0') ?></div>
                        </div>

                        <div class="id-chip">
                            <span class="mono" style="overflow:hidden; text-overflow:ellipsis; white-space:nowrap;" title="<?= h($devId) ?>"><?= h($devId) ?></span>
                            <button type="button" class="copy-btn" onclick="copyText(<?= h((string)json_encode($devId)) ?>, this)">Copy ID</button>
                        </div>

                        <div class="meta-grid">
                            <div class="meta-cell">
                                <div class="meta-label">SIP Account</div>
                                <div class="meta-val"><?= h((string)$d['sip_username'] ?: 'Not configured') ?></div>
                            </div>
                            <div class="meta-cell">
                                <div class="meta-label">Call State</div>
                                <div class="meta-val"><?= $inCall ? 'Live Call' : 'Idle' ?></div>
                            </div>
                            <div class="meta-cell">
                                <div class="meta-label">Installed</div>
                                <div class="meta-val"><?= date('d M, h:i A', (int)$d['installed_at']) ?></div>
                            </div>
                            <div class="meta-cell">
                                <div class="meta-label">Last Seen</div>
                                <div class="meta-val"><?= date('d M, h:i A', (int)$d['last_seen_at']) ?></div>
                            </div>
                        </div>

                        <?php if ($inCall): ?>
                            <div class="call-live-banner">
                                <span class="dot dot-red"></span>
                                <span><?= h((string)$d['active_call_channel'] ?: 'Call') ?>: <?= h((string)$d['active_call_number'] ?: 'In Call') ?></span>
                            </div>
                        <?php endif; ?>

                        <div class="card-footer-row">
                            <span style="font-size:12px; color:var(--muted);">Serial #<?= (int)$d['device_serial'] ?></span>
                            <a class="btn btn-outline btn-sm" href="admin.php?device_id=<?= urlencode($devId) ?>#reports">View Call Logs</a>
                        </div>
                    </div>
                <?php endforeach; ?>
            </div>

            <!-- Devices Table View (Optional Toggle) -->
            <div id="devicesTableView" class="card hidden">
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
                            <?php foreach ($devices as $d):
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
                                        <a class="btn btn-outline btn-sm" href="admin.php?device_id=<?= urlencode((string)$d['device_id']) ?>#reports">View Logs</a>
                                    </td>
                                </tr>
                            <?php endforeach; ?>
                        </tbody>
                    </table>
                </div>
            </div>
        <?php endif; ?>

        <!-- Call Reports Section (Grid View Default, Ordered by Device Serial) -->
        <div id="reports" class="section-header">
            <div>
                <h2 class="section-title" style="margin:0;">
                    <span>Call Reports Grid</span>
                    <span class="pill pill-violet"><?= count($reports) ?> Shown</span>
                </h2>
                <div class="section-sub">Ordered by Device Serial (text call details only — voice recordings relay directly to Telegram)</div>
            </div>
            <div class="toolbar" style="margin-bottom:0;">
                <div class="seg-group" role="group" aria-label="Reports layout">
                    <button type="button" id="repViewGridBtn" class="seg-btn active" onclick="setSectionView('reports', 'grid')">Grid View</button>
                    <button type="button" id="repViewTableBtn" class="seg-btn" onclick="setSectionView('reports', 'table')">Table View</button>
                </div>
                <?php if (!empty($reports)): ?>
                    <form method="post" style="margin:0;" onsubmit="return confirm('Delete all call reports from Admin Panel?');">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="clear_reports">
                        <button class="btn btn-danger btn-sm" type="submit">Clear Reports</button>
                    </form>
                <?php endif; ?>
            </div>
        </div>

        <div class="card" style="padding:14px 16px; margin-bottom:16px;">
            <form method="get" class="filter-bar" style="margin-bottom:0;">
                <select name="device_id">
                    <option value="">All Devices (Serial Order)</option>
                    <?php foreach ($devices as $d): ?>
                        <option value="<?= h((string)$d['device_id']) ?>" <?= $filterDevice === (string)$d['device_id'] ? 'selected' : '' ?>>
                            #<?= (int)$d['device_serial'] ?> — <?= h((string)$d['device_id']) ?> (<?= h((string)$d['device_model']) ?>)
                        </option>
                    <?php endforeach; ?>
                </select>
                <input type="text" name="q" value="<?= h($search) ?>" placeholder="Search caller name, number, SIP...">
                <button class="btn" type="submit">Apply Filter</button>
                <?php if ($filterDevice !== '' || $search !== ''): ?>
                    <a class="btn btn-outline" href="admin.php#reports">Reset</a>
                <?php endif; ?>
            </form>
        </div>

        <?php if (empty($reports)): ?>
            <div class="card empty-card">No call reports received yet.</div>
        <?php else: ?>
            <!-- Call Reports Grid View -->
            <div id="reportsGridView" class="reports-grid">
                <?php foreach ($reports as $r):
                    $missed = (int)$r['is_missed'] === 1;
                    $dirText = trim((string)$r['direction']);
                    $isOut = stripos($dirText, 'out') !== false;
                    $accentGrad = $missed
                        ? 'linear-gradient(90deg, #dc2626, #f87171)'
                        : ($isOut ? 'linear-gradient(90deg, #1d4ed8, #60a5fa)' : 'linear-gradient(90deg, #16a34a, #4ade80)');
                ?>
                    <div class="card card-hover accent-top report-card" style="--accent: <?= $accentGrad ?>;">
                        <div class="card-top-row">
                            <span class="serial-badge">Device #<?= (int)$r['device_serial'] ?></span>
                            <div style="display:flex; gap:6px; flex-wrap:wrap;">
                                <span class="pill pill-blue"><?= h((string)$r['channel'] ?: 'Call') ?></span>
                                <span class="pill <?= $isOut ? 'pill-violet' : 'pill-green' ?>"><?= h($dirText ?: 'Call') ?></span>
                                <?php if ($missed): ?>
                                    <span class="pill pill-red">MISSED</span>
                                <?php endif; ?>
                            </div>
                        </div>

                        <div>
                            <div class="report-caller"><?= h((string)$r['caller_name'] ?: 'Unknown Caller') ?></div>
                            <div class="report-number mono"><?= h((string)$r['phone_number'] ?: '-') ?></div>
                        </div>

                        <div class="meta-grid">
                            <div class="meta-cell">
                                <div class="meta-label">SIP Number</div>
                                <div class="meta-val mono"><?= h((string)$r['sip_number'] ?: '-') ?></div>
                            </div>
                            <div class="meta-cell">
                                <div class="meta-label">Duration</div>
                                <div class="meta-val mono"><?= h((string)$r['duration_text'] ?: '00:00') ?></div>
                            </div>
                            <div class="meta-cell" style="grid-column: 1 / -1;">
                                <div class="meta-label">Call Time / Date</div>
                                <div class="meta-val"><?= h((string)$r['call_time_text']) ?></div>
                            </div>
                        </div>

                        <div class="card-footer-row">
                            <span class="mono" style="font-size:11.5px; color:var(--muted); overflow:hidden; text-overflow:ellipsis; white-space:nowrap;" title="<?= h((string)$r['device_id']) ?>">
                                ID: <?= h((string)$r['device_id']) ?>
                            </span>
                            <span class="pill pill-gray">Voice: Telegram</span>
                        </div>
                    </div>
                <?php endforeach; ?>
            </div>

            <!-- Call Reports Table View (Optional Toggle) -->
            <div id="reportsTableView" class="card hidden">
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
                            <?php foreach ($reports as $r):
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
                            <?php endforeach; ?>
                        </tbody>
                    </table>
                </div>
            </div>
        <?php endif; ?>

        <!-- Telegram Relay & Security Grid -->
        <div id="relay" class="section-header">
            <div>
                <h2 class="section-title" style="margin:0;">Integrations &amp; Security Grid</h2>
                <div class="section-sub">Configure server-side Telegram call + voice relay and manage Admin Panel credentials</div>
            </div>
        </div>

        <div class="grid-2">
            <div class="card card-hover accent-top" style="--accent: linear-gradient(90deg, #0284c7, #38bdf8);">
                <h2>
                    <span>Telegram Bot Relay (Call + Voice)</span>
                    <span class="pill <?= $tgRelayConfigured ? 'pill-green' : 'pill-gray' ?>">
                        <?= $tgRelayConfigured ? 'CONFIGURED' : 'NOT SET' ?>
                    </span>
                </h2>
                <p style="font-size:13px; color:var(--muted); margin-top:0;">
                    Configure your Bot Token and Chat ID here to relay call reports and voice recordings directly to Telegram (no voice audio is ever saved in this Admin Panel).
                </p>
                <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="save_telegram">
                    <label>Telegram Bot Token</label>
                    <div style="display:flex; gap:8px; align-items:center; margin-bottom:12px;">
                        <input id="tgTokenInput" type="password" name="tg_bot_token" value="<?= h($tgBotToken) ?>" placeholder="123456789:AA..." autocomplete="off" style="margin-bottom:0; flex:1;">
                        <button type="button" class="btn btn-outline btn-sm" onclick="toggleTokenVisibility(this)">Show</button>
                    </div>
                    <label>Telegram Chat ID</label>
                    <input type="text" name="tg_chat_id" value="<?= h($tgChatId) ?>" placeholder="e.g. 123456789" autocomplete="off">
                    <button class="btn" type="submit" style="width:100%;">Save Telegram Relay Settings</button>
                </form>
            </div>

            <?php if (!is_string(getenv('SALAM_ADMIN_PASSWORD')) || trim((string)getenv('SALAM_ADMIN_PASSWORD')) === ''): ?>
                <div class="card card-hover accent-top" style="--accent: linear-gradient(90deg, #475569, #94a3b8);">
                    <h2>
                        <span>Admin Access Security</span>
                        <span class="pill pill-blue">PROTECTED</span>
                    </h2>
                    <p style="font-size:13px; color:var(--muted); margin-top:0;">
                        Update the dashboard password stored safely as a salted hash in your cPanel SQLite database.
                    </p>
                    <form method="post">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="change_password">
                        <label>New Password (min 6 characters)</label>
                        <input type="password" name="new_password" required minlength="6" placeholder="Enter new admin password">
                        <button class="btn" type="submit" style="width:100%;">Update Admin Password</button>
                    </form>
                </div>
            <?php endif; ?>
        </div>

    <?php endif; ?>
</div>

<?php if ($isAuthed): ?>
<script>
function setSectionView(section, mode) {
    var gridEl = document.getElementById(section + 'GridView');
    var tableEl = document.getElementById(section + 'TableView');
    var gridBtn = document.getElementById((section === 'devices' ? 'dev' : 'rep') + 'ViewGridBtn');
    var tableBtn = document.getElementById((section === 'devices' ? 'dev' : 'rep') + 'ViewTableBtn');
    if (!gridEl || !tableEl) return;
    var showGrid = mode !== 'table';
    gridEl.classList.toggle('hidden', !showGrid);
    tableEl.classList.toggle('hidden', showGrid);
    if (gridBtn) gridBtn.classList.toggle('active', showGrid);
    if (tableBtn) tableBtn.classList.toggle('active', !showGrid);
    try { localStorage.setItem('salam_view_' + section, showGrid ? 'grid' : 'table'); } catch (e) {}
}

function filterDevices(mode, btn) {
    var parent = btn && btn.parentElement;
    if (parent) {
        parent.querySelectorAll('.seg-btn').forEach(function (b) { b.classList.remove('active'); });
        btn.classList.add('active');
    }
    document.querySelectorAll('#devicesGridView .device-card').forEach(function (card) {
        var status = (card.getAttribute('data-device-status') || '').split(' ');
        var visible = (mode === 'all') || status.indexOf(mode) !== -1;
        card.classList.toggle('hidden', !visible);
    });
}

function copyText(value, btn) {
    if (!navigator.clipboard) return;
    navigator.clipboard.writeText(value).then(function () {
        var old = btn.textContent;
        btn.textContent = 'Copied!';
        setTimeout(function () { btn.textContent = old; }, 1400);
    });
}

function toggleTokenVisibility(btn) {
    var input = document.getElementById('tgTokenInput');
    if (!input) return;
    var hidden = input.type === 'password';
    input.type = hidden ? 'text' : 'password';
    btn.textContent = hidden ? 'Hide' : 'Show';
}

var autoRefreshEnabled = true;
try {
    var savedAuto = localStorage.getItem('salam_auto_refresh');
    if (savedAuto === '0') autoRefreshEnabled = false;
    setSectionView('devices', localStorage.getItem('salam_view_devices') || 'grid');
    setSectionView('reports', localStorage.getItem('salam_view_reports') || 'grid');
} catch (e) {}

function updateRefreshBtn() {
    var b = document.getElementById('autoRefreshToggle');
    if (b) b.textContent = 'Auto Refresh: ' + (autoRefreshEnabled ? 'ON' : 'OFF');
}
function toggleAutoRefresh() {
    autoRefreshEnabled = !autoRefreshEnabled;
    try { localStorage.setItem('salam_auto_refresh', autoRefreshEnabled ? '1' : '0'); } catch (e) {}
    updateRefreshBtn();
}
updateRefreshBtn();

setTimeout(function () {
    if (!autoRefreshEnabled) return;
    if (!document.activeElement || ['INPUT', 'TEXTAREA', 'SELECT'].indexOf(document.activeElement.tagName) === -1) {
        window.location.reload();
    }
}, 20000);
</script>
<?php endif; ?>
</body>
</html>
