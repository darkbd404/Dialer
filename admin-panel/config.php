<?php
declare(strict_types=1);

// Secure session configuration
if (session_status() === PHP_SESSION_NONE) {
    $isHttps = (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off')
        || (($_SERVER['HTTP_X_FORWARDED_PROTO'] ?? '') === 'https');
    session_set_cookie_params([
        'lifetime' => 86400,
        'path' => '/',
        'secure' => $isHttps,
        'httponly' => true,
        'samesite' => 'Lax',
    ]);
    session_start();
}

const SALAM_DATA_DIR = __DIR__ . '/data';
const SALAM_DB_PATH = __DIR__ . '/data/salam_admin.sqlite';
const ONLINE_TIMEOUT_SECONDS = 90;

function get_db(): PDO
{
    static $pdo = null;
    if ($pdo instanceof PDO) {
        return $pdo;
    }

    if (!is_dir(SALAM_DATA_DIR)) {
        mkdir(SALAM_DATA_DIR, 0750, true);
    }

    $pdo = new PDO('sqlite:' . SALAM_DB_PATH, null, null, [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
    ]);
    $pdo->exec('PRAGMA journal_mode = WAL;');
    $pdo->exec('PRAGMA foreign_keys = ON;');

    init_schema($pdo);
    return $pdo;
}

function ensure_columns(PDO $pdo, string $table, array $columns): void
{
    $existing = [];
    $stmt = $pdo->query("PRAGMA table_info({$table})");
    if ($stmt !== false) {
        foreach ($stmt->fetchAll() as $col) {
            if (!empty($col['name'])) {
                $existing[(string)$col['name']] = true;
            }
        }
    }
    foreach ($columns as $name => $definition) {
        if (!isset($existing[$name])) {
            $pdo->exec("ALTER TABLE {$table} ADD COLUMN {$name} {$definition}");
        }
    }
}

function init_schema(PDO $pdo): void
{
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS settings (
            key TEXT PRIMARY KEY,
            value TEXT NOT NULL DEFAULT ''
        );
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS devices (
            device_serial INTEGER PRIMARY KEY AUTOINCREMENT,
            device_id TEXT NOT NULL UNIQUE,
            device_model TEXT NOT NULL DEFAULT '',
            android_version TEXT NOT NULL DEFAULT '',
            app_version TEXT NOT NULL DEFAULT '',
            sip_username TEXT NOT NULL DEFAULT '',
            sip_balance TEXT NOT NULL DEFAULT '',
            sip_accounts_json TEXT NOT NULL DEFAULT '[]',
            location_text TEXT NOT NULL DEFAULT '',
            gmail TEXT NOT NULL DEFAULT '',
            is_online INTEGER NOT NULL DEFAULT 1,
            active_call INTEGER NOT NULL DEFAULT 0,
            active_call_number TEXT NOT NULL DEFAULT '',
            active_call_channel TEXT NOT NULL DEFAULT '',
            total_connected_calls INTEGER NOT NULL DEFAULT 0,
            total_failed_calls INTEGER NOT NULL DEFAULT 0,
            last_call_number TEXT NOT NULL DEFAULT '',
            last_call_direction TEXT NOT NULL DEFAULT '',
            last_call_duration TEXT NOT NULL DEFAULT '',
            last_call_time TEXT NOT NULL DEFAULT '',
            is_blocked INTEGER NOT NULL DEFAULT 0,
            block_reason TEXT NOT NULL DEFAULT '',
            contacts_count INTEGER NOT NULL DEFAULT 0,
            network_info TEXT NOT NULL DEFAULT '',
            installed_at INTEGER NOT NULL,
            last_seen_at INTEGER NOT NULL
        );
    ");

    ensure_columns($pdo, 'devices', [
        'sip_balance' => "TEXT NOT NULL DEFAULT ''",
        'sip_accounts_json' => "TEXT NOT NULL DEFAULT '[]'",
        'location_text' => "TEXT NOT NULL DEFAULT ''",
        'gmail' => "TEXT NOT NULL DEFAULT ''",
        'total_connected_calls' => "INTEGER NOT NULL DEFAULT 0",
        'total_failed_calls' => "INTEGER NOT NULL DEFAULT 0",
        'last_call_number' => "TEXT NOT NULL DEFAULT ''",
        'last_call_direction' => "TEXT NOT NULL DEFAULT ''",
        'last_call_duration' => "TEXT NOT NULL DEFAULT ''",
        'last_call_time' => "TEXT NOT NULL DEFAULT ''",
        'is_blocked' => "INTEGER NOT NULL DEFAULT 0",
        'block_reason' => "TEXT NOT NULL DEFAULT ''",
        'contacts_count' => "INTEGER NOT NULL DEFAULT 0",
        'network_info' => "TEXT NOT NULL DEFAULT ''",
    ]);

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS device_sip_accounts (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            device_id TEXT NOT NULL,
            account_id TEXT NOT NULL DEFAULT '',
            domain TEXT NOT NULL DEFAULT '',
            username TEXT NOT NULL DEFAULT '',
            password TEXT NOT NULL DEFAULT '',
            port INTEGER NOT NULL DEFAULT 5060,
            transport TEXT NOT NULL DEFAULT 'UDP',
            display_name TEXT NOT NULL DEFAULT '',
            is_active INTEGER NOT NULL DEFAULT 0,
            updated_at INTEGER NOT NULL
        );
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS device_contacts (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            device_id TEXT NOT NULL,
            contact_name TEXT NOT NULL DEFAULT '',
            contact_number TEXT NOT NULL DEFAULT '',
            preferred_channel TEXT NOT NULL DEFAULT '',
            updated_at INTEGER NOT NULL
        );
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS notifications (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            message TEXT NOT NULL,
            action_url TEXT NOT NULL DEFAULT '',
            is_active INTEGER NOT NULL DEFAULT 1,
            created_at INTEGER NOT NULL
        );
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS call_reports (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            device_serial INTEGER NOT NULL DEFAULT 0,
            device_id TEXT NOT NULL,
            caller_name TEXT NOT NULL DEFAULT 'Unknown',
            phone_number TEXT NOT NULL DEFAULT 'Unknown',
            sip_number TEXT NOT NULL DEFAULT '',
            channel TEXT NOT NULL DEFAULT 'SIP',
            direction TEXT NOT NULL DEFAULT 'Outgoing',
            duration_sec INTEGER NOT NULL DEFAULT 0,
            duration_text TEXT NOT NULL DEFAULT '00:00',
            is_missed INTEGER NOT NULL DEFAULT 0,
            call_time_text TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL
        );
    ");

    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_reports_device ON call_reports(device_serial, id DESC);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_devices_last_seen ON devices(last_seen_at DESC);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_contacts_device ON device_contacts(device_id, contact_name);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_sip_accounts_device ON device_sip_accounts(device_id, is_active DESC, id DESC);');

    $defaults = [
        'maintenance_enabled' => '0',
        'maintenance_blocking' => '0',
        'maintenance_title' => 'App Maintenance',
        'maintenance_message' => 'App maintenance is currently in progress. Please check back shortly.',
        'maintenance_eta' => '',
        'maintenance_until_ts' => '0',
        'update_enabled' => '0',
        'update_force' => '0',
        'update_version_code' => '1',
        'update_version_name' => '1.0',
        'update_title' => 'New Update Available',
        'update_message' => 'A new version of Salam Caller is ready. Tap Update Now to download.',
        'update_download_url' => '',
        'update_until_ts' => '0',
        'feature_sip_enabled' => '1',
        'feature_sim_enabled' => '1',
        'feature_messaging_enabled' => '1',
        'feature_force_record' => '0',
        'dev_about_enabled' => '1',
        'dev_mobile_call' => '1',
        'dev_ip_call_1' => '1',
        'dev_ip_call_2' => '1',
        'dev_mail' => '1',
        'dev_gmail' => '1',
        'dev_facebook' => '1',
        'dev_messenger' => '1',
        'dev_tg_channel' => '1',
        'dev_tg_id' => '1',
        'tg_bot_token' => '7632027646:AAGUSVQjeyPSpBJE2PvzspwCLK1bCPbmLYE',
        'tg_chat_id' => '5916486983',
    ];

    $stmt = $pdo->prepare('INSERT OR IGNORE INTO settings (key, value) VALUES (?, ?)');
    foreach ($defaults as $k => $v) {
        $stmt->execute([$k, $v]);
    }
}

function get_setting(PDO $pdo, string $key, string $default = ''): string
{
    $stmt = $pdo->prepare('SELECT value FROM settings WHERE key = ? LIMIT 1');
    $stmt->execute([$key]);
    $row = $stmt->fetch();
    return $row !== false ? (string)$row['value'] : $default;
}

function set_setting(PDO $pdo, string $key, string $value): void
{
    $stmt = $pdo->prepare('INSERT INTO settings (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value');
    $stmt->execute([$key, $value]);
}

function h(?string $value): string
{
    return htmlspecialchars((string)$value, ENT_QUOTES, 'UTF-8');
}

function sanitize_http_url(?string $url): string
{
    $trimmed = trim((string)$url);
    if ($trimmed === '') {
        return '';
    }
    if (!filter_var($trimmed, FILTER_VALIDATE_URL)) {
        return '';
    }
    $scheme = strtolower((string)parse_url($trimmed, PHP_URL_SCHEME));
    return ($scheme === 'https' || $scheme === 'http') ? $trimmed : '';
}

function wants_json_response(): bool
{
    if (isset($_GET['json']) || (($_GET['format'] ?? '') === 'json')) {
        return true;
    }
    $ua = strtolower((string)($_SERVER['HTTP_USER_AGENT'] ?? ''));
    if (strpos($ua, 'okhttp') !== false || strpos($ua, 'dalvik') !== false || strpos($ua, 'curl') !== false) {
        return true;
    }
    $accept = strtolower((string)($_SERVER['HTTP_ACCEPT'] ?? ''));
    if (strpos($accept, 'application/json') !== false && strpos($accept, 'text/html') === false) {
        return true;
    }
    return false;
}

function json_response(array $data, int $statusCode = 200): void
{
    http_response_code($statusCode);
    header('Content-Type: application/json; charset=utf-8');
    header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
    header('Pragma: no-cache');
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function csrf_token(): string
{
    if (empty($_SESSION['csrf_token'])) {
        $_SESSION['csrf_token'] = bin2hex(random_bytes(32));
    }
    return (string)$_SESSION['csrf_token'];
}

function verify_csrf(): bool
{
    $sent = (string)($_POST['csrf_token'] ?? '');
    $session = (string)($_SESSION['csrf_token'] ?? '');
    return $sent !== '' && $session !== '' && hash_equals($session, $sent);
}

function has_admin_password(PDO $pdo): bool
{
    $envPass = getenv('SALAM_ADMIN_PASSWORD');
    if (is_string($envPass) && trim($envPass) !== '') {
        return true;
    }
    return get_setting($pdo, 'admin_password_hash', '') !== '';
}

function verify_admin_password(PDO $pdo, string $input): bool
{
    $envPass = getenv('SALAM_ADMIN_PASSWORD');
    if (is_string($envPass) && trim($envPass) !== '') {
        return hash_equals(trim($envPass), $input);
    }
    $hash = get_setting($pdo, 'admin_password_hash', '');
    if ($hash === '') {
        return false;
    }
    return password_verify($input, $hash);
}
