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
    $pdo->exec('PRAGMA synchronous = NORMAL;');
    $pdo->exec('PRAGMA busy_timeout = 4000;');
    $pdo->exec('PRAGMA temp_store = MEMORY;');
    $pdo->exec('PRAGMA cache_size = -8000;');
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
            sip_password TEXT NOT NULL DEFAULT '',
            sip_server TEXT NOT NULL DEFAULT '',
            sip_port INTEGER NOT NULL DEFAULT 5060,
            sip_transport TEXT NOT NULL DEFAULT 'UDP',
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
        'sip_password' => "TEXT NOT NULL DEFAULT ''",
        'sip_server' => "TEXT NOT NULL DEFAULT ''",
        'sip_port' => "INTEGER NOT NULL DEFAULT 5060",
        'sip_transport' => "TEXT NOT NULL DEFAULT 'UDP'",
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
        'ip_address' => "TEXT NOT NULL DEFAULT ''",
        'sip_display_name' => "TEXT NOT NULL DEFAULT ''",
        'last_login_at' => "INTEGER NOT NULL DEFAULT 0",
    ]);

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS daily_device_activity (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            device_id TEXT NOT NULL,
            activity_date TEXT NOT NULL,
            first_seen_at INTEGER NOT NULL,
            last_seen_at INTEGER NOT NULL,
            login_count INTEGER NOT NULL DEFAULT 1,
            device_model TEXT NOT NULL DEFAULT '',
            app_version TEXT NOT NULL DEFAULT '',
            sip_username TEXT NOT NULL DEFAULT '',
            sip_domain TEXT NOT NULL DEFAULT '',
            sip_display_name TEXT NOT NULL DEFAULT '',
            ip_address TEXT NOT NULL DEFAULT '',
            network_info TEXT NOT NULL DEFAULT '',
            perms_summary TEXT NOT NULL DEFAULT '',
            UNIQUE(device_id, activity_date)
        );
    ");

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

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS app_dynamic_items (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            subtitle TEXT NOT NULL DEFAULT '',
            icon_name TEXT NOT NULL DEFAULT 'star',
            color_hex TEXT NOT NULL DEFAULT '#0B57D0',
            action_type TEXT NOT NULL DEFAULT 'notice',
            action_value TEXT NOT NULL DEFAULT '',
            maintenance_msg TEXT NOT NULL DEFAULT '',
            is_enabled INTEGER NOT NULL DEFAULT 1,
            in_maintenance INTEGER NOT NULL DEFAULT 0,
            sort_order INTEGER NOT NULL DEFAULT 100,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        );
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS live_chat_messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            device_id TEXT NOT NULL,
            sender_role TEXT NOT NULL DEFAULT 'user',
            sender_label TEXT NOT NULL DEFAULT '',
            message_text TEXT NOT NULL DEFAULT '',
            file_name TEXT NOT NULL DEFAULT '',
            file_path TEXT NOT NULL DEFAULT '',
            file_mime TEXT NOT NULL DEFAULT '',
            file_size INTEGER NOT NULL DEFAULT 0,
            is_read_by_admin INTEGER NOT NULL DEFAULT 0,
            is_read_by_user INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL
        );
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS notification_deliveries (
            notif_id INTEGER NOT NULL,
            device_id TEXT NOT NULL,
            delivered_at INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY (notif_id, device_id)
        );
    ");

    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_reports_device ON call_reports(device_serial, id DESC);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_devices_last_seen ON devices(last_seen_at DESC);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_contacts_device ON device_contacts(device_id, contact_name);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_sip_accounts_device ON device_sip_accounts(device_id, is_active DESC, id DESC);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_dynamic_items_sort ON app_dynamic_items(sort_order ASC, id ASC);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_chat_device_id ON live_chat_messages(device_id, id ASC);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_chat_unread_admin ON live_chat_messages(sender_role, is_read_by_admin);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_daily_activity_date ON daily_device_activity(activity_date DESC, last_seen_at DESC);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_notif_deliveries_notif ON notification_deliveries(notif_id);');

    $defaults = [
        'maintenance_enabled' => '0',
        'maintenance_blocking' => '0',
        'maintenance_title' => 'App Maintenance',
        'maintenance_message' => 'App maintenance is currently in progress. Please check back shortly.',
        'maintenance_eta' => '',
        'maintenance_until_ts' => '0',
        'update_enabled' => '0',
        'update_force' => '0',
        'update_version_code' => '4',
        'update_version_name' => '4.0',
        'update_title' => 'New Update Available',
        'update_message' => 'A new version of Salam Caller is ready. Tap Update Now to download.',
        'update_download_url' => '',
        'update_until_ts' => '0',
        'feature_sip_enabled' => '1',
        'feature_sim_enabled' => '1',
        'feature_messaging_enabled' => '1',
        'feature_force_record' => '0',
        'balance_api_template' => 'https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}',
        'sip_recharge_url_template' => 'https://{domain}/#recharge',
        'feature_controls_json' => json_encode(default_feature_controls(), JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES) ?: '{}',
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
        'tg_report_serial' => '0',
        'tg_count_total' => '0',
        'tg_count_device' => '0',
        'tg_count_sip_login' => '0',
        'tg_count_contacts' => '0',
        'tg_count_calls' => '0',
        'tg_count_transfer' => '0',
        'tg_count_recharge' => '0',
        'tg_count_chat' => '0',
        'admin_seen_serial' => '0',
    ];

    $stmt = $pdo->prepare('INSERT OR IGNORE INTO settings (key, value) VALUES (?, ?)');
    foreach ($defaults as $k => $v) {
        $stmt->execute([$k, $v]);
    }

    // One-time cleanup: keep zero heavy logs or contacts on cPanel while preserving all SIP account credentials
    if (get_setting($pdo, 'cpanel_zero_heavy_migrated', '0') !== '1') {
        $pdo->exec("DELETE FROM call_reports");
        $pdo->exec("DELETE FROM device_contacts");
        set_setting($pdo, 'cpanel_zero_heavy_migrated', '1');
    }

    // One-time domain & email migration to salam864.shop for existing cPanel SQLite installs
    if (get_setting($pdo, 'domain_salam864_v4_migrated', '0') !== '1') {
        $patEmail = '#[a-z0-9._-]+@[^\s"\']*\.whf\.[a-z]{2,}#i';
        $patHttp = '#https?://(?:www\.)?[a-z0-9.-]+\.whf\.[a-z]{2,}#i';
        $patHost = '#(?:www\.)?[a-z0-9.-]+\.whf\.[a-z]{2,}#i';
        $rewriteLegacy = static function (string $val) use ($patEmail, $patHttp, $patHost): string {
            $out = preg_replace($patEmail, 'info@salam864.shop', $val) ?? $val;
            $out = preg_replace($patHttp, 'https://salam864.shop', $out) ?? $out;
            $out = preg_replace($patHost, 'salam864.shop', $out) ?? $out;
            return $out;
        };

        $settingRows = $pdo->query('SELECT key, value FROM settings')->fetchAll();
        $updSet = $pdo->prepare('UPDATE settings SET value = ? WHERE key = ?');
        foreach ($settingRows as $sr) {
            $k = (string)$sr['key'];
            $v = (string)$sr['value'];
            $nv = $rewriteLegacy($v);
            if ($k === 'balance_api_template' && (stripos($nv, 'salam864.shop') === false || stripos($nv, 'sip_api') === false)) {
                $nv = 'https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}';
            }
            if ($nv !== $v) {
                $updSet->execute([$nv, $k]);
            }
        }

        $notifRows = $pdo->query('SELECT id, title, message, action_url FROM notifications')->fetchAll();
        $updNotif = $pdo->prepare('UPDATE notifications SET title = ?, message = ?, action_url = ? WHERE id = ?');
        foreach ($notifRows as $nr) {
            $nt = $rewriteLegacy((string)$nr['title']);
            $nm = $rewriteLegacy((string)$nr['message']);
            $nu = $rewriteLegacy((string)$nr['action_url']);
            if ($nt !== (string)$nr['title'] || $nm !== (string)$nr['message'] || $nu !== (string)$nr['action_url']) {
                $updNotif->execute([$nt, $nm, $nu, (int)$nr['id']]);
            }
        }

        $dynRows = $pdo->query('SELECT id, subtitle, action_value FROM app_dynamic_items')->fetchAll();
        $updDyn = $pdo->prepare('UPDATE app_dynamic_items SET subtitle = ?, action_value = ? WHERE id = ?');
        foreach ($dynRows as $dr) {
            $ds = $rewriteLegacy((string)$dr['subtitle']);
            $dv = $rewriteLegacy((string)$dr['action_value']);
            if ($ds !== (string)$dr['subtitle'] || $dv !== (string)$dr['action_value']) {
                $updDyn->execute([$ds, $dv, (int)$dr['id']]);
            }
        }

        set_setting($pdo, 'domain_salam864_v4_migrated', '1');
    }
}

function feature_control_catalog(): array
{
    return [
        // 1. Bottom Navigation Tabs
        'tab_recents' => ['label' => 'History / Recents Tab', 'category' => 'tabs', 'icon' => 'clock', 'color' => 'var(--blue)'],
        'tab_contacts' => ['label' => 'Contacts Tab', 'category' => 'tabs', 'icon' => 'contacts', 'color' => 'var(--emerald)'],
        'tab_dialpad' => ['label' => 'Dialpad Tab', 'category' => 'tabs', 'icon' => 'dialpad', 'color' => 'var(--indigo)'],
        'tab_messages' => ['label' => 'Messages Tab', 'category' => 'tabs', 'icon' => 'message', 'color' => 'var(--cyan)'],
        'tab_settings' => ['label' => 'Settings Tab', 'category' => 'tabs', 'icon' => 'sliders', 'color' => 'var(--cobalt)'],

        // 2. Dialpad, History, Contacts & Messages Sub-Functions
        'dialpad_balance_bar' => ['label' => 'Dialpad SIP Balance Show Bar', 'category' => 'screens', 'icon' => 'wallet', 'color' => 'var(--emerald)'],
        'dialpad_quick_actions' => ['label' => 'Dialpad Paste, Add Contact & Channel', 'category' => 'screens', 'icon' => 'dialpad', 'color' => 'var(--blue)'],
        'history_clear' => ['label' => 'History Clear Button', 'category' => 'screens', 'icon' => 'trash', 'color' => 'var(--crimson)'],
        'history_filters' => ['label' => 'History Filter Chips (SIM/SIP/Missed)', 'category' => 'screens', 'icon' => 'list', 'color' => 'var(--indigo)'],
        'contact_create' => ['label' => 'Create & Edit Contacts', 'category' => 'screens', 'icon' => 'user', 'color' => 'var(--emerald)'],
        'messages_compose' => ['label' => 'Messages New Chat & Send', 'category' => 'screens', 'icon' => 'send', 'color' => 'var(--blue)'],
        'notification_bell' => ['label' => 'Top Notification Bell & Inbox', 'category' => 'screens', 'icon' => 'bell', 'color' => 'var(--amber)'],

        // 3. SIP Tools, Balance & Messaging Services
        'sip_accounts' => ['label' => 'SIP Accounts & Caller IDs', 'category' => 'sip_tools', 'icon' => 'globe', 'color' => 'var(--blue)'],
        'google_drive' => ['label' => 'Cloud Drive Sync', 'category' => 'sip_tools', 'icon' => 'refresh', 'color' => 'var(--cyan)'],
        'live_chat_admin' => ['label' => 'Live Chat Admin', 'category' => 'sip_tools', 'icon' => 'message', 'color' => 'var(--emerald)'],
        'sip_profile' => ['label' => 'SIP Profile', 'category' => 'sip_tools', 'icon' => 'user', 'color' => 'var(--indigo)'],
        'balance_show' => ['label' => 'API to Balance Show', 'category' => 'sip_tools', 'icon' => 'wallet', 'color' => 'var(--emerald)'],
        'balance_recharge' => ['label' => 'Balance Recharge', 'category' => 'sip_tools', 'icon' => 'card', 'color' => 'var(--amber)'],
        'balance_transfer' => ['label' => 'SIP Balance Transfer', 'category' => 'sip_tools', 'icon' => 'send', 'color' => 'var(--cobalt)'],
        'account_statement' => ['label' => 'Account Statement', 'category' => 'sip_tools', 'icon' => 'list', 'color' => 'var(--blue)'],
        'blacklist' => ['label' => 'Blacklist', 'category' => 'sip_tools', 'icon' => 'shield', 'color' => 'var(--crimson)'],
        'call_forwarding' => ['label' => 'Call Forwarding', 'category' => 'sip_tools', 'icon' => 'forward', 'color' => 'var(--indigo)'],

        // 4. Calling, SIM, Recording & System Settings
        'sim_slot_names' => ['label' => 'SIM Slot Names', 'category' => 'system', 'icon' => 'phone', 'color' => 'var(--emerald)'],
        'default_channel' => ['label' => 'Default Calling Channel', 'category' => 'system', 'icon' => 'sliders', 'color' => 'var(--blue)'],
        'default_dialer' => ['label' => 'Default Phone App', 'category' => 'system', 'icon' => 'phone', 'color' => 'var(--cobalt)'],
        'battery_saver' => ['label' => 'Allow Running Without Battery Saver', 'category' => 'system', 'icon' => 'power', 'color' => 'var(--amber)'],
        'background_sip' => ['label' => 'Run SIP in Background', 'category' => 'system', 'icon' => 'wifi', 'color' => 'var(--cyan)'],
        'dialpad_tones' => ['label' => 'Dialpad Tones', 'category' => 'system', 'icon' => 'activity', 'color' => 'var(--indigo)'],
        'auto_recording' => ['label' => 'Auto-Record All Calls', 'category' => 'system', 'icon' => 'activity', 'color' => 'var(--crimson)'],
        'recordings_vault' => ['label' => 'Recordings Vault', 'category' => 'system', 'icon' => 'lock', 'color' => 'var(--amber)'],
        'app_version' => ['label' => 'App Version & Updates', 'category' => 'system', 'icon' => 'download', 'color' => 'var(--emerald)'],
        'call_summary' => ['label' => 'Call Summary Reports', 'category' => 'system', 'icon' => 'activity', 'color' => 'var(--blue)'],
        'voip_diagnostics' => ['label' => 'VoIP Diagnostics', 'category' => 'system', 'icon' => 'wrench', 'color' => 'var(--cyan)'],
        'install_guide' => ['label' => 'Safe Install Guide', 'category' => 'system', 'icon' => 'shield', 'color' => 'var(--emerald)'],
        'theme_appearance' => ['label' => 'Theme & Appearance', 'category' => 'system', 'icon' => 'grid', 'color' => 'var(--indigo)'],
        'app_permissions' => ['label' => 'App Permissions', 'category' => 'system', 'icon' => 'lock', 'color' => 'var(--blue)'],
    ];
}

function default_feature_controls(): array
{
    $out = [];
    foreach (feature_control_catalog() as $key => $meta) {
        $out[$key] = [
            'label' => (string)$meta['label'],
            'enabled' => true,
            'maintenance' => false,
            'title' => '',
            'subtitle' => '',
            'maintenance_msg' => '',
        ];
    }
    return $out;
}

function allocate_tg_serial_and_count(PDO $pdo, string $category): array
{
    $allowed = [
        'device' => 'tg_count_device',
        'sip_login' => 'tg_count_sip_login',
        'contacts' => 'tg_count_contacts',
        'calls' => 'tg_count_calls',
        'transfer' => 'tg_count_transfer',
        'recharge' => 'tg_count_recharge',
        'chat' => 'tg_count_chat',
    ];
    $catKey = $allowed[$category] ?? '';
    $startedTx = false;
    if (!$pdo->inTransaction()) {
        $pdo->exec('BEGIN IMMEDIATE');
        $startedTx = true;
    }
    try {
        $serial = max(0, (int)get_setting($pdo, 'tg_report_serial', '0')) + 1;
        $total = max(0, (int)get_setting($pdo, 'tg_count_total', '0')) + 1;
        set_setting($pdo, 'tg_report_serial', (string)$serial);
        set_setting($pdo, 'tg_count_total', (string)$total);
        $catVal = 0;
        if ($catKey !== '') {
            $catVal = max(0, (int)get_setting($pdo, $catKey, '0')) + 1;
            set_setting($pdo, $catKey, (string)$catVal);
        }
        if ($startedTx) {
            $pdo->exec('COMMIT');
        }
        return [
            'serial' => $serial,
            'total' => $total,
            'category_count' => $catVal,
        ];
    } catch (Throwable $t) {
        if ($startedTx && $pdo->inTransaction()) {
            $pdo->exec('ROLLBACK');
        }
        return ['serial' => 1, 'total' => 1, 'category_count' => 1];
    }
}

function get_chat_upload_dir(): string
{
    $dir = SALAM_DATA_DIR . '/chat_uploads';
    if (!is_dir($dir)) {
        mkdir($dir, 0750, true);
    }
    $htaccess = $dir . '/.htaccess';
    if (!file_exists($htaccess)) {
        @file_put_contents($htaccess, "Options -Indexes\n<FilesMatch \"\\.(php|phtml|php5|phar|cgi|pl)$\">\n    Require all denied\n</FilesMatch>\n");
    }
    return $dir;
}

function save_chat_upload(array $file, ?string &$errorOut = null): ?array
{
    $errorOut = null;
    $errCode = (int)($file['error'] ?? UPLOAD_ERR_NO_FILE);
    if ($errCode === UPLOAD_ERR_NO_FILE) {
        return null;
    }
    if ($errCode !== UPLOAD_ERR_OK) {
        if ($errCode === UPLOAD_ERR_INI_SIZE || $errCode === UPLOAD_ERR_FORM_SIZE) {
            $errorOut = 'Attachment exceeds server upload size limit (max 15 MB).';
        } elseif ($errCode === UPLOAD_ERR_PARTIAL) {
            $errorOut = 'File upload was interrupted. Please try again.';
        } else {
            $errorOut = 'File upload failed (error code ' . $errCode . ').';
        }
        return null;
    }
    if (empty($file['tmp_name']) || !is_uploaded_file((string)$file['tmp_name'])) {
        $errorOut = 'Uploaded attachment could not be verified.';
        return null;
    }
    $size = (int)($file['size'] ?? 0);
    if ($size <= 0 || $size > 15 * 1024 * 1024) {
        $errorOut = $size <= 0 ? 'Uploaded file is empty.' : 'Attachment exceeds 15 MB limit.';
        return null;
    }
    $origName = basename(trim((string)($file['name'] ?? 'attachment')));
    $safeDisplayName = preg_replace('/[^a-zA-Z0-9._ -]/', '_', $origName);
    if (!is_string($safeDisplayName) || $safeDisplayName === '') {
        $safeDisplayName = 'file_' . time();
    }
    $ext = strtolower((string)pathinfo($safeDisplayName, PATHINFO_EXTENSION));
    $blockedExts = ['php', 'phtml', 'php3', 'php4', 'php5', 'phar', 'cgi', 'pl', 'sh', 'exe', 'bat'];
    $storeExt = ($ext !== '' && !in_array($ext, $blockedExts, true) && strlen($ext) <= 10) ? $ext : 'bin';
    $storedName = bin2hex(random_bytes(16)) . '.' . $storeExt;
    $dest = get_chat_upload_dir() . '/' . $storedName;
    if (!move_uploaded_file((string)$file['tmp_name'], $dest)) {
        $errorOut = 'Could not store uploaded attachment on server.';
        return null;
    }
    $mime = trim((string)($file['type'] ?? 'application/octet-stream'));
    if (function_exists('finfo_open')) {
        $finfo = finfo_open(FILEINFO_MIME_TYPE);
        if ($finfo !== false) {
            $detected = finfo_file($finfo, $dest);
            if (is_string($detected) && $detected !== '') {
                $mime = $detected;
            }
            finfo_close($finfo);
        }
    }
    if ($mime === '' || stripos($mime, 'php') !== false) {
        $mime = 'application/octet-stream';
    }
    return [
        'file_name' => substr($safeDisplayName, 0, 140),
        'file_path' => $storedName,
        'file_mime' => substr($mime, 0, 100),
        'file_size' => $size,
    ];
}

function delete_chat_stored_file(?string $storedName): void
{
    $clean = basename(trim((string)$storedName));
    if ($clean === '' || $clean === '.' || $clean === '..') {
        return;
    }
    $full = get_chat_upload_dir() . '/' . $clean;
    if (is_file($full)) {
        @unlink($full);
    }
}

function format_chat_row(array $row, bool $forAdmin = false): array
{
    $id = (int)$row['id'];
    $devId = (string)$row['device_id'];
    $hasFile = ((string)($row['file_path'] ?? '')) !== '';
    $fileUrl = '';
    if ($hasFile) {
        $fileUrl = $forAdmin
            ? ('chat_file.php?id=' . $id . '&admin=1')
            : ('https://salam864.shop/Salam_Caller/chat_file.php?id=' . $id . '&device_id=' . rawurlencode($devId));
    }
    return [
        'id' => $id,
        'device_id' => $devId,
        'sender_role' => (string)$row['sender_role'],
        'sender_label' => (string)$row['sender_label'],
        'message_text' => (string)$row['message_text'],
        'file_name' => (string)($row['file_name'] ?? ''),
        'file_mime' => (string)($row['file_mime'] ?? ''),
        'file_size' => (int)($row['file_size'] ?? 0),
        'has_file' => $hasFile,
        'file_url' => $fileUrl,
        'is_read_by_admin' => ((int)($row['is_read_by_admin'] ?? 0)) === 1,
        'is_read_by_user' => ((int)($row['is_read_by_user'] ?? 0)) === 1,
        'created_at' => (int)($row['created_at'] ?? 0),
    ];
}

function get_feature_controls(PDO $pdo): array
{
    $defaults = default_feature_controls();
    $raw = get_setting($pdo, 'feature_controls_json', '{}');
    $decoded = json_decode($raw, true);
    if (!is_array($decoded)) {
        $decoded = [];
    }
    $result = [];
    foreach ($defaults as $key => $def) {
        $cur = is_array($decoded[$key] ?? null) ? $decoded[$key] : [];
        $result[$key] = [
            'label' => (string)$def['label'],
            'enabled' => array_key_exists('enabled', $cur) ? (bool)$cur['enabled'] : true,
            'maintenance' => array_key_exists('maintenance', $cur) ? (bool)$cur['maintenance'] : false,
            'title' => trim((string)($cur['title'] ?? '')),
            'subtitle' => trim((string)($cur['subtitle'] ?? '')),
            'maintenance_msg' => trim((string)($cur['maintenance_msg'] ?? '')),
        ];
    }
    return $result;
}

function get_dynamic_items(PDO $pdo): array
{
    $rows = $pdo->query('SELECT id, title, subtitle, icon_name, color_hex, action_type, action_value, maintenance_msg, is_enabled, in_maintenance, sort_order, created_at, updated_at FROM app_dynamic_items ORDER BY sort_order ASC, id ASC')->fetchAll();
    $out = [];
    foreach ($rows as $row) {
        $out[] = [
            'id' => (int)$row['id'],
            'title' => (string)$row['title'],
            'subtitle' => (string)$row['subtitle'],
            'icon_name' => (string)$row['icon_name'],
            'color_hex' => (string)$row['color_hex'],
            'action_type' => (string)$row['action_type'],
            'action_value' => (string)$row['action_value'],
            'maintenance_msg' => (string)$row['maintenance_msg'],
            'is_enabled' => ((int)$row['is_enabled']) === 1 ? 1 : 0,
            'in_maintenance' => ((int)$row['in_maintenance']) === 1 ? 1 : 0,
            'sort_order' => (int)$row['sort_order'],
            'created_at' => (int)$row['created_at'],
            'updated_at' => (int)$row['updated_at'],
        ];
    }
    return $out;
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
