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
        'device_timezone' => "TEXT NOT NULL DEFAULT ''",
        'device_tz_offset' => "INTEGER NOT NULL DEFAULT 0",
        'session_started_at' => "INTEGER NOT NULL DEFAULT 0",
        'total_online_seconds' => "INTEGER NOT NULL DEFAULT 0",
        'last_offline_at' => "INTEGER NOT NULL DEFAULT 0",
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
            image_url TEXT NOT NULL DEFAULT '',
            is_active INTEGER NOT NULL DEFAULT 1,
            created_at INTEGER NOT NULL
        );
    ");
    ensure_columns($pdo, 'notifications', [
        'image_url' => "TEXT NOT NULL DEFAULT ''",
    ]);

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

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS sip_api_keys (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            label TEXT NOT NULL DEFAULT '',
            api_key TEXT NOT NULL UNIQUE,
            is_enabled INTEGER NOT NULL DEFAULT 1,
            request_limit INTEGER NOT NULL DEFAULT 0,
            used_count INTEGER NOT NULL DEFAULT 0,
            last_used_at INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL
        );
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS sound_presets (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            sound_type TEXT NOT NULL DEFAULT 'both',
            source_type TEXT NOT NULL DEFAULT 'synth',
            preset_code TEXT NOT NULL DEFAULT 'synth_chime',
            sound_url TEXT NOT NULL DEFAULT '',
            is_enabled INTEGER NOT NULL DEFAULT 1,
            is_default INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        );
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS sip_p2p_messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            sender_sip TEXT NOT NULL,
            sender_display TEXT NOT NULL DEFAULT '',
            sender_device_id TEXT NOT NULL DEFAULT '',
            recipient_sip TEXT NOT NULL,
            message_text TEXT NOT NULL,
            is_delivered INTEGER NOT NULL DEFAULT 0,
            delivered_at INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL
        );
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS balance_transactions (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            device_id TEXT NOT NULL DEFAULT '',
            sip_username TEXT NOT NULL DEFAULT '',
            sip_server TEXT NOT NULL DEFAULT '',
            tx_type TEXT NOT NULL DEFAULT 'recharge',
            method TEXT NOT NULL DEFAULT '',
            recipient_or_ref TEXT NOT NULL DEFAULT '',
            amount TEXT NOT NULL DEFAULT '0',
            currency TEXT NOT NULL DEFAULT 'BDT',
            balance_before TEXT NOT NULL DEFAULT '',
            balance_after TEXT NOT NULL DEFAULT '',
            status TEXT NOT NULL DEFAULT 'Completed',
            note TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL
        );
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS call_tariffs (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            sip_domain TEXT NOT NULL DEFAULT '*',
            prefix TEXT NOT NULL,
            destination TEXT NOT NULL,
            rate_per_min REAL NOT NULL DEFAULT 0,
            currency TEXT NOT NULL DEFAULT 'BDT',
            billing_pulse_sec INTEGER NOT NULL DEFAULT 60,
            notes TEXT NOT NULL DEFAULT '',
            is_enabled INTEGER NOT NULL DEFAULT 1,
            updated_at INTEGER NOT NULL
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
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_sip_api_keys_key ON sip_api_keys(api_key);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_sip_p2p_recipient ON sip_p2p_messages(recipient_sip, is_delivered, id ASC);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_btx_sip ON balance_transactions(sip_username, created_at DESC);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_btx_device ON balance_transactions(device_id, created_at DESC);');
    $pdo->exec('CREATE INDEX IF NOT EXISTS idx_tariffs_domain_prefix ON call_tariffs(sip_domain, prefix);');

    $defaults = [
        'maintenance_enabled' => '0',
        'maintenance_blocking' => '0',
        'maintenance_title' => 'App Maintenance',
        'maintenance_message' => 'App maintenance is currently in progress. Please check back shortly.',
        'maintenance_eta' => '',
        'maintenance_image_url' => '',
        'maintenance_until_ts' => '0',
        'update_enabled' => '0',
        'update_force' => '0',
        'update_version_code' => '6',
        'update_version_name' => '4.2',
        'update_push_seq' => '1',
        'update_title' => 'Salam Caller v4.2 Ready',
        'update_message' => 'Salam Caller v4.2 is ready with crisp HD voice, live call balance sync & enhanced controls. Tap Update Now without losing your SIP accounts.',
        'update_download_url' => '',
        'update_image_url' => '',
        'update_until_ts' => '0',
        'feature_sip_enabled' => '1',
        'feature_sim_enabled' => '1',
        'feature_messaging_enabled' => '1',
        'feature_force_record' => '0',
        'balance_api_template' => 'https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}',
        'sip_api_enabled' => '1',
        'sip_api_access_mode' => 'private_key',
        'sip_api_require_key' => '1',
        'sip_api_maintenance' => '0',
        'sip_api_maintenance_msg' => 'Balance API is temporarily under maintenance. Please try again later.',
        'sip_api_show_url' => '0',
        'sip_api_global_limit' => '0',
        'sip_api_global_used' => '0',
        'sip_api_app_key' => '',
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
        'ringtone_admin_locked' => '0',
        'ringtone_maint_mode' => '0',
        'ringtone_maint_msg' => 'Notification & Ringtone customization is temporarily under admin maintenance.',
        'default_ringtone_code' => 'synth_classic',
        'default_notif_code' => 'synth_chime',
    ];

    $stmt = $pdo->prepare('INSERT OR IGNORE INTO settings (key, value) VALUES (?, ?)');
    foreach ($defaults as $k => $v) {
        $stmt->execute([$k, $v]);
    }

    if (get_setting($pdo, 'sound_presets_seeded_v4', '0') !== '1') {
        $cntSounds = (int)$pdo->query('SELECT COUNT(*) FROM sound_presets')->fetchColumn();
        if ($cntSounds === 0) {
            $nowTs = time();
            $insS = $pdo->prepare('INSERT INTO sound_presets (title, sound_type, source_type, preset_code, sound_url, is_enabled, is_default, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 1, ?, ?, ?)');
            $insS->execute(['Salam Classic Ring', 'ringtone', 'synth', 'synth_classic', '', 1, $nowTs, $nowTs]);
            $insS->execute(['Crystal Chime', 'notification', 'synth', 'synth_chime', '', 1, $nowTs, $nowTs]);
            $insS->execute(['Digital Double Bell', 'both', 'synth', 'synth_bell', '', 0, $nowTs, $nowTs]);
            $insS->execute(['Executive Pulse', 'ringtone', 'synth', 'synth_pulse', '', 0, $nowTs, $nowTs]);
            $insS->execute(['Soft Ping Alert', 'notification', 'synth', 'synth_ping', '', 0, $nowTs, $nowTs]);
        }
        set_setting($pdo, 'sound_presets_seeded_v4', '1');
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
        'tx_history' => ['label' => 'Transfer & Recharge History', 'category' => 'sip_tools', 'icon' => 'clock', 'color' => 'var(--emerald)'],
        'call_tariffs' => ['label' => 'Call Tariff / Rates Sheet', 'category' => 'sip_tools', 'icon' => 'card', 'color' => 'var(--blue)'],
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
        'sound_settings' => ['label' => 'Notification & Ringtone Sounds', 'category' => 'system', 'icon' => 'bell', 'color' => 'var(--amber)'],
        'auto_recording' => ['label' => 'Auto-Record All Calls', 'category' => 'system', 'icon' => 'activity', 'color' => 'var(--crimson)'],
        'recordings_vault' => ['label' => 'Recordings Vault', 'category' => 'system', 'icon' => 'lock', 'color' => 'var(--amber)'],
        'app_version' => ['label' => 'App Version & Updates', 'category' => 'system', 'icon' => 'download', 'color' => 'var(--emerald)'],
        'call_summary' => ['label' => 'Call Summary Reports', 'category' => 'system', 'icon' => 'activity', 'color' => 'var(--blue)'],
        'voip_diagnostics' => ['label' => 'VoIP Diagnostics', 'category' => 'system', 'icon' => 'wrench', 'color' => 'var(--cyan)'],
        'install_guide' => ['label' => 'Safe Install Guide', 'category' => 'system', 'icon' => 'shield', 'color' => 'var(--emerald)'],
        'theme_appearance' => ['label' => 'Theme & Appearance', 'category' => 'system', 'icon' => 'grid', 'color' => 'var(--indigo)'],
        'app_permissions' => ['label' => 'App Permissions', 'category' => 'system', 'icon' => 'lock', 'color' => 'var(--blue)'],
        'sip_group_call' => ['label' => 'SIP 3-Way Group Call', 'category' => 'sip_tools', 'icon' => 'phone', 'color' => 'var(--emerald)'],
        'sip_video_call' => ['label' => 'SIP-to-SIP Video Call', 'category' => 'sip_tools', 'icon' => 'video', 'color' => 'var(--blue)'],
        'screen_share' => ['label' => 'Live Screen Share (App-to-App)', 'category' => 'sip_tools', 'icon' => 'screen', 'color' => 'var(--indigo)'],
        'tag_calling' => ['label' => '@Tag Private Calling & QR', 'category' => 'sip_tools', 'icon' => 'shield', 'color' => 'var(--cyan)'],
        'qr_scanner' => ['label' => 'Dialpad QR Code Scanner', 'category' => 'screens', 'icon' => 'qr', 'color' => 'var(--cyan)'],
        'offline_lan_call' => ['label' => 'Offline Nearby Wi-Fi / Hotspot Call', 'category' => 'sip_tools', 'icon' => 'wifi', 'color' => 'var(--emerald)'],
        'voice_rooms' => ['label' => 'Group & Burnable Secret Rooms', 'category' => 'sip_tools', 'icon' => 'lock', 'color' => 'var(--amber)'],
        'voice_notes' => ['label' => 'Voice Messages & Notes', 'category' => 'sip_tools', 'icon' => 'message', 'color' => 'var(--cobalt)'],
        'privacy_decoy_lock' => ['label' => 'Privacy & Calculator Decoy Lock', 'category' => 'system', 'icon' => 'lock', 'color' => 'var(--crimson)'],
        'hd_voice_settings' => ['label' => 'HD Voice & Noise Cancellation', 'category' => 'system', 'icon' => 'sliders', 'color' => 'var(--emerald)'],
        'outbound_proxy' => ['label' => 'SIP Outbound Proxy & IPv6 SDP', 'category' => 'system', 'icon' => 'globe', 'color' => 'var(--blue)'],

        // 5. Active Call Screen Controls (InCallOverlay)
        'call_mute' => ['label' => 'Call Screen: Mute Mic', 'category' => 'call_screen', 'icon' => 'mic', 'color' => 'var(--blue)'],
        'call_speaker' => ['label' => 'Call Screen: Speakerphone', 'category' => 'call_screen', 'icon' => 'speaker', 'color' => 'var(--emerald)'],
        'call_video' => ['label' => 'Call Screen: Video Call Button', 'category' => 'call_screen', 'icon' => 'video', 'color' => 'var(--indigo)'],
        'call_screen_share' => ['label' => 'Call Screen: Share Screen Button', 'category' => 'call_screen', 'icon' => 'screen', 'color' => 'var(--cyan)'],
        'call_keypad' => ['label' => 'Call Screen: DTMF Keypad', 'category' => 'call_screen', 'icon' => 'dialpad', 'color' => 'var(--blue)'],
        'call_hold' => ['label' => 'Call Screen: Hold / Resume', 'category' => 'call_screen', 'icon' => 'pause', 'color' => 'var(--amber)'],
        'call_record' => ['label' => 'Call Screen: Call Record / Flip Cam', 'category' => 'call_screen', 'icon' => 'activity', 'color' => 'var(--crimson)'],
        'call_group' => ['label' => 'Call Screen: 3-Way Group Call', 'category' => 'call_screen', 'icon' => 'contacts', 'color' => 'var(--emerald)'],
        'call_bluetooth' => ['label' => 'Call Screen: Bluetooth Audio', 'category' => 'call_screen', 'icon' => 'wifi', 'color' => 'var(--cobalt)'],
        'call_live_chat' => ['label' => 'Call Screen: Live In-Call Chat', 'category' => 'call_screen', 'icon' => 'message', 'color' => 'var(--cyan)'],
        'call_low_data' => ['label' => 'Call Screen: Low-Data Saver', 'category' => 'call_screen', 'icon' => 'power', 'color' => 'var(--amber)'],
        'call_noise_cancel' => ['label' => 'Call Screen: Noise Cancel Badge', 'category' => 'call_screen', 'icon' => 'sparkles', 'color' => 'var(--emerald)'],
        'call_quality_hud' => ['label' => 'Call Screen: Live Network HUD', 'category' => 'call_screen', 'icon' => 'activity', 'color' => 'var(--blue)'],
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
            'deleted' => false,
            'icon' => (string)($meta['icon'] ?? 'grid'),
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
    // Preserve legacy sound_ringtones key into sound_settings if needed
    if (!isset($decoded['sound_settings']) && isset($decoded['sound_ringtones']) && is_array($decoded['sound_ringtones'])) {
        $decoded['sound_settings'] = $decoded['sound_ringtones'];
    }
    $result = [];
    foreach ($defaults as $key => $def) {
        $cur = is_array($decoded[$key] ?? null) ? $decoded[$key] : [];
        $deleted = array_key_exists('deleted', $cur) ? (bool)$cur['deleted'] : false;
        $enabled = array_key_exists('enabled', $cur) ? (bool)$cur['enabled'] : true;
        $icon = preg_replace('/[^a-z0-9_-]/', '', strtolower(trim((string)($cur['icon'] ?? ''))));
        if ($icon === '') {
            $icon = (string)($def['icon'] ?? 'grid');
        }
        $result[$key] = [
            'label' => (string)$def['label'],
            'enabled' => $enabled && !$deleted,
            'maintenance' => array_key_exists('maintenance', $cur) ? (bool)$cur['maintenance'] : false,
            'deleted' => $deleted,
            'icon' => $icon,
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
    $stmt = $pdo->prepare('INSERT OR REPLACE INTO settings (key, value) VALUES (?, ?)');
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
    if (strpos($trimmed, '//') === 0) {
        $trimmed = 'https:' . $trimmed;
    } elseif ($trimmed[0] === '/') {
        $trimmed = 'https://salam864.shop' . $trimmed;
    } elseif (!preg_match('/^[a-zA-Z][a-zA-Z0-9+.-]*:/', $trimmed)) {
        if (preg_match('/^(uploads\/|api\.php\?)/i', $trimmed)) {
            $trimmed = 'https://salam864.shop/Salam_Caller/' . ltrim($trimmed, '/');
        } elseif (preg_match('/^[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}(\/|$)/', $trimmed)) {
            $trimmed = 'https://' . $trimmed;
        }
    }
    // Encode spaces so Android OkHttp/URI parsers never reject valid filenames
    $trimmed = str_replace(' ', '%20', $trimmed);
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

function build_effective_balance_api_template(PDO $pdo): string
{
    $tpl = trim(get_setting($pdo, 'balance_api_template', 'https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}'));
    if ($tpl === '') {
        $tpl = 'https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}';
    }
    $mode = get_sip_api_access_mode($pdo);
    $appKey = trim(get_setting($pdo, 'sip_api_app_key', ''));
    $isManaged = stripos($tpl, 'salam864.shop/sip_api') !== false;
    if ($appKey === '' || $mode === 'public_free' || $mode === 'public_limit') {
        if ($isManaged) {
            $tpl = preg_replace('/:(?:key|api_key):[^:&]*/i', '', $tpl) ?? $tpl;
            $tpl = preg_replace('/([?&])(?:key|api_key)=[^&]*&?/i', '$1', $tpl) ?? $tpl;
            $tpl = rtrim($tpl, '?&:');
        }
        return $tpl;
    }
    $encKey = rawurlencode($appKey);
    if (strpos($tpl, '{key}') !== false) {
        return str_replace('{key}', $encKey, $tpl);
    }
    if (preg_match('/:(?:key|api_key):/i', $tpl)) {
        return preg_replace('/(:(?:key|api_key):)[^:&]*/i', '${1}' . $encKey, $tpl, 1) ?? $tpl;
    }
    if (preg_match('/[?&](?:key|api_key)=/i', $tpl)) {
        return preg_replace('/([?&](?:key|api_key)=)[^&]*/i', '${1}' . $encKey, $tpl, 1) ?? $tpl;
    }
    if (strpos($tpl, '?domain:') !== false || strpos($tpl, ':{pass}') !== false || strpos($tpl, ':pass:') !== false) {
        return rtrim($tpl, ':') . ':key:' . $encKey;
    }
    return $tpl . (strpos($tpl, '?') !== false ? '&' : '?') . 'key=' . $encKey;
}

function compute_device_exact_signature(array $dRow): string
{
    $model = strtolower(trim((string)($dRow['device_model'] ?? '')));
    $android = strtolower(trim((string)($dRow['android_version'] ?? '')));
    $gmail = strtolower(trim((string)($dRow['gmail'] ?? '')));
    $sipUser = strtolower(trim((string)($dRow['sip_username'] ?? '')));
    $sipDom = strtolower(trim((string)($dRow['sip_server'] ?? '')));
    $sipPass = (string)($dRow['sip_password'] ?? '');
    $sipPort = (string)($dRow['sip_port'] ?? '5060');
    $ip = strtolower(trim((string)($dRow['ip_address'] ?? '')));
    $net = strtolower(trim((string)($dRow['network_info'] ?? '')));
    $devId = trim((string)($dRow['device_id'] ?? ''));

    $hasStrongAnchor = ($sipUser !== '' || $gmail !== '' || ($ip !== '' && $net !== ''));
    if ($model !== '' && $android !== '' && $hasStrongAnchor) {
        return 'sig|' . sha1(implode('|', [
            $model, $android, $gmail, $sipUser, $sipDom, $sipPass, $sipPort, $ip, $net
        ]));
    }
    return 'id|' . ($devId !== '' ? $devId : (string)($dRow['device_serial'] ?? '0'));
}

function deduplicate_devices_rows(array $rows, int $cutoff, ?int &$removedCount = null): array
{
    $groups = [];
    foreach ($rows as $row) {
        $sig = compute_device_exact_signature($row);
        $groups[$sig][] = $row;
    }

    $kept = [];
    $hidden = 0;
    foreach ($groups as $groupRows) {
        if (count($groupRows) === 1) {
            $kept[] = $groupRows[0];
            continue;
        }
        $hidden += (count($groupRows) - 1);
        usort($groupRows, static function (array $a, array $b) use ($cutoff): int {
            $aOnline = ((int)($a['is_online'] ?? 0) === 1 && (int)($a['last_seen_at'] ?? 0) >= $cutoff) ? 1 : 0;
            $bOnline = ((int)($b['is_online'] ?? 0) === 1 && (int)($b['last_seen_at'] ?? 0) >= $cutoff) ? 1 : 0;
            if ($aOnline !== $bOnline) {
                return $bOnline <=> $aOnline;
            }
            $aSeen = (int)($a['last_seen_at'] ?? 0);
            $bSeen = (int)($b['last_seen_at'] ?? 0);
            if ($aSeen !== $bSeen) {
                return $bSeen <=> $aSeen;
            }
            return (int)($b['device_serial'] ?? 0) <=> (int)($a['device_serial'] ?? 0);
        });
        $best = $groupRows[0];
        $maxConn = (int)($best['total_connected_calls'] ?? 0);
        $maxFail = (int)($best['total_failed_calls'] ?? 0);
        $anyBlocked = (int)($best['is_blocked'] ?? 0);
        $minInstalled = (int)($best['installed_at'] ?? 0);
        $dupIds = [];
        foreach ($groupRows as $gr) {
            $dupIds[] = (string)($gr['device_id'] ?? '');
            $maxConn = max($maxConn, (int)($gr['total_connected_calls'] ?? 0));
            $maxFail = max($maxFail, (int)($gr['total_failed_calls'] ?? 0));
            if ((int)($gr['is_blocked'] ?? 0) === 1) {
                $anyBlocked = 1;
            }
            $inst = (int)($gr['installed_at'] ?? 0);
            if ($inst > 0 && ($minInstalled === 0 || $inst < $minInstalled)) {
                $minInstalled = $inst;
            }
        }
        $best['total_connected_calls'] = $maxConn;
        $best['total_failed_calls'] = $maxFail;
        $best['is_blocked'] = $anyBlocked;
        if ($minInstalled > 0) {
            $best['installed_at'] = $minInstalled;
        }
        $maxOnlineSec = (int)($best['total_online_seconds'] ?? 0);
        $earliestSession = (int)($best['session_started_at'] ?? 0);
        foreach ($groupRows as $gr) {
            $maxOnlineSec = max($maxOnlineSec, (int)($gr['total_online_seconds'] ?? 0));
            $ss = (int)($gr['session_started_at'] ?? 0);
            if ($ss > 0 && ($earliestSession === 0 || $ss < $earliestSession)) {
                $earliestSession = $ss;
            }
            if (empty($best['device_timezone']) && !empty($gr['device_timezone'])) {
                $best['device_timezone'] = $gr['device_timezone'];
                $best['device_tz_offset'] = (int)($gr['device_tz_offset'] ?? 0);
            }
        }
        $best['total_online_seconds'] = $maxOnlineSec;
        if ($earliestSession > 0) {
            $best['session_started_at'] = $earliestSession;
        }
        $best['_duplicate_count'] = count($groupRows);
        $best['_duplicate_device_ids'] = array_values(array_unique(array_filter($dupIds)));
        $kept[] = $best;
    }

    usort($kept, static function (array $a, array $b) use ($cutoff): int {
        $aOnline = ((int)($a['is_online'] ?? 0) === 1 && (int)($a['last_seen_at'] ?? 0) >= $cutoff) ? 1 : 0;
        $bOnline = ((int)($b['is_online'] ?? 0) === 1 && (int)($b['last_seen_at'] ?? 0) >= $cutoff) ? 1 : 0;
        if ($aOnline !== $bOnline) {
            return $bOnline <=> $aOnline;
        }
        $aSeen = (int)($a['last_seen_at'] ?? 0);
        $bSeen = (int)($b['last_seen_at'] ?? 0);
        if ($aSeen !== $bSeen) {
            return $bSeen <=> $aSeen;
        }
        return (int)($b['device_serial'] ?? 0) <=> (int)($a['device_serial'] ?? 0);
    });

    if ($removedCount !== null || func_num_args() >= 3) {
        $removedCount = $hidden;
    }
    return $kept;
}

function format_bd_time(int $ts, string $fmt = 'd M Y, h:i:s A'): string
{
    if ($ts <= 0) {
        return '—';
    }
    try {
        $dt = new DateTimeImmutable('@' . $ts);
        $dt = $dt->setTimezone(new DateTimeZone('Asia/Dhaka'));
        return $dt->format($fmt) . ' BST';
    } catch (Throwable $ignored) {
        return date($fmt, $ts);
    }
}

function format_device_local_time(int $ts, string $tzId = '', int $offsetMin = 0): array
{
    $cleanTz = trim($tzId);
    $tzLabel = $cleanTz !== '' ? $cleanTz : 'UTC';
    $offsetLabel = 'UTC+0';
    $localHuman = '—';
    try {
        if ($cleanTz !== '' && @timezone_open($cleanTz) !== false) {
            $tzObj = new DateTimeZone($cleanTz);
            $dt = (new DateTimeImmutable('@' . max(1, $ts)))->setTimezone($tzObj);
            $secOff = $tzObj->getOffset($dt);
            $h = intdiv(abs($secOff), 3600);
            $m = intdiv(abs($secOff) % 3600, 60);
            $sign = $secOff >= 0 ? '+' : '-';
            $offsetLabel = 'UTC' . $sign . $h . ($m > 0 ? sprintf(':%02d', $m) : '');
            if ($ts > 0) {
                $localHuman = $dt->format('d M Y, h:i:s A');
            }
            return [
                'local_human' => $localHuman,
                'tz_label' => $cleanTz,
                'offset_label' => $offsetLabel,
            ];
        }
    } catch (Throwable $ignored) {}

    $secOff = $offsetMin * 60;
    $sign = $offsetMin >= 0 ? '+' : '-';
    $absMin = abs($offsetMin);
    $h = intdiv($absMin, 60);
    $m = $absMin % 60;
    $offsetLabel = 'UTC' . $sign . $h . ($m > 0 ? sprintf(':%02d', $m) : '');
    if ($ts > 0) {
        $localHuman = gmdate('d M Y, h:i:s A', $ts + $secOff);
    }
    return [
        'local_human' => $localHuman,
        'tz_label' => $cleanTz !== '' ? $cleanTz : $offsetLabel,
        'offset_label' => $offsetLabel,
    ];
}

function format_duration_hms(int $seconds): string
{
    $s = max(0, $seconds);
    $d = intdiv($s, 86400);
    $h = intdiv($s % 86400, 3600);
    $m = intdiv($s % 3600, 60);
    $remS = $s % 60;
    if ($d > 0) {
        return sprintf('%dd %dh %dm %ds', $d, $h, $m, $remS);
    }
    if ($h > 0) {
        return sprintf('%dh %dm %ds', $h, $m, $remS);
    }
    if ($m > 0) {
        return sprintf('%dm %ds', $m, $remS);
    }
    return sprintf('%ds', $remS);
}

function compute_device_session_stats(array $dRow, int $now, int $cutoff): array
{
    $lastSeen = (int)($dRow['last_seen_at'] ?? 0);
    $isOnline = ((int)($dRow['is_online'] ?? 0) === 1) && ($lastSeen >= $cutoff);
    $sessionStarted = (int)($dRow['session_started_at'] ?? 0);
    if ($sessionStarted <= 0 && $lastSeen > 0) {
        $sessionStarted = $lastSeen;
    }
    $lastOffline = (int)($dRow['last_offline_at'] ?? 0);
    if (!$isOnline && $lastOffline <= 0 && $lastSeen > 0) {
        $lastOffline = $lastSeen;
    }
    $storedTotal = max(0, (int)($dRow['total_online_seconds'] ?? 0));
    $liveGap = $isOnline && $lastSeen > 0 ? max(0, min(ONLINE_TIMEOUT_SECONDS, $now - $lastSeen)) : 0;
    $currentSessionSec = ($isOnline && $sessionStarted > 0) ? max(1, $now - $sessionStarted) : 0;
    $effectiveTotalSec = max($currentSessionSec, $storedTotal + $liveGap);
    $tzId = (string)($dRow['device_timezone'] ?? '');
    $tzOff = (int)($dRow['device_tz_offset'] ?? 0);
    $localAtNow = format_device_local_time($now, $tzId, $tzOff);
    $localLastSeen = format_device_local_time($lastSeen > 0 ? $lastSeen : $now, $tzId, $tzOff);

    return [
        'is_online' => $isOnline,
        'bd_now_human' => format_bd_time($now),
        'bd_last_seen_human' => format_bd_time($lastSeen),
        'bd_session_start_human' => format_bd_time($sessionStarted),
        'bd_last_offline_human' => $isOnline ? 'Live Online Now' : format_bd_time($lastOffline > 0 ? $lastOffline : $lastSeen),
        'device_timezone' => $localAtNow['tz_label'],
        'device_tz_offset' => $tzOff,
        'device_tz_offset_label' => $localAtNow['offset_label'],
        'device_local_now_human' => $localAtNow['local_human'],
        'device_local_last_seen_human' => $localLastSeen['local_human'],
        'session_started_at' => $sessionStarted,
        'current_session_seconds' => $currentSessionSec,
        'current_session_human' => $isOnline ? format_duration_hms($currentSessionSec) : 'Offline',
        'total_online_seconds' => $effectiveTotalSec,
        'total_online_human' => format_duration_hms($effectiveTotalSec),
    ];
}

function get_sound_presets(PDO $pdo, bool $onlyEnabled = false): array
{
    $sql = $onlyEnabled
        ? 'SELECT id, title, sound_type, source_type, preset_code, sound_url, is_enabled, is_default, created_at, updated_at FROM sound_presets WHERE is_enabled = 1 ORDER BY is_default DESC, id ASC'
        : 'SELECT id, title, sound_type, source_type, preset_code, sound_url, is_enabled, is_default, created_at, updated_at FROM sound_presets ORDER BY is_default DESC, id ASC';
    $rows = $pdo->query($sql)->fetchAll();
    $out = [];
    foreach ($rows as $row) {
        $out[] = [
            'id' => (int)$row['id'],
            'title' => (string)$row['title'],
            'sound_type' => (string)$row['sound_type'],
            'source_type' => (string)$row['source_type'],
            'preset_code' => (string)$row['preset_code'],
            'sound_url' => (string)$row['sound_url'],
            'is_enabled' => ((int)$row['is_enabled']) === 1,
            'is_default' => ((int)$row['is_default']) === 1,
            'created_at' => (int)$row['created_at'],
            'updated_at' => (int)$row['updated_at'],
        ];
    }
    return $out;
}

function get_ringtone_controls(PDO $pdo): array
{
    return [
        'admin_locked' => get_setting($pdo, 'ringtone_admin_locked', '0') === '1',
        'maintenance_mode' => get_setting($pdo, 'ringtone_maint_mode', '0') === '1',
        'maintenance_message' => get_setting($pdo, 'ringtone_maint_msg', 'Notification & Ringtone customization is temporarily under admin maintenance.'),
        'default_ringtone_code' => get_setting($pdo, 'default_ringtone_code', 'synth_classic'),
        'default_notif_code' => get_setting($pdo, 'default_notif_code', 'synth_chime'),
    ];
}

function get_sip_api_access_mode(PDO $pdo): string
{
    $raw = strtolower(trim(get_setting($pdo, 'sip_api_access_mode', 'private_key')));
    if (in_array($raw, ['private_key', 'public_limit', 'public_free', 'maintenance', 'locked'], true)) {
        return $raw;
    }
    return 'private_key';
}

function resolve_panel_public_base_url(): string
{
    $host = trim((string)($_SERVER['HTTP_HOST'] ?? ''));
    if ($host !== '' && preg_match('/^[a-zA-Z0-9.-]+(?::\d{1,5})?$/', $host)) {
        $isHttps = (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off')
            || (($_SERVER['HTTP_X_FORWARDED_PROTO'] ?? '') === 'https')
            || stripos($host, 'salam864.shop') !== false;
        $scheme = $isHttps ? 'https' : 'http';
        $scriptDir = str_replace('\\', '/', dirname((string)($_SERVER['SCRIPT_NAME'] ?? '/Salam_Caller/admin.php')));
        $scriptDir = rtrim($scriptDir, '/');
        if ($scriptDir === '' || $scriptDir === '.') {
            $scriptDir = '/Salam_Caller';
        }
        return $scheme . '://' . $host . $scriptDir;
    }
    return 'https://salam864.shop/Salam_Caller';
}

function get_admin_upload_dir(string $subFolder): string
{
    $safeSub = preg_replace('/[^a-z0-9_-]/i', '', $subFolder) ?: 'misc';
    $rootDir = __DIR__ . '/uploads';
    if (!is_dir($rootDir)) {
        @mkdir($rootDir, 0750, true);
    }
    $rootHt = $rootDir . '/.htaccess';
    if (!file_exists($rootHt)) {
        @file_put_contents($rootHt, "Options -Indexes\n<IfModule mod_php.c>\n    php_flag engine off\n</IfModule>\n<FilesMatch \"\\.(php|phtml|php3|php4|php5|phar|cgi|pl|sh|html|htm|svg)$\">\n    Require all denied\n</FilesMatch>\n");
    }
    $dir = $rootDir . '/' . $safeSub;
    if (!is_dir($dir)) {
        @mkdir($dir, 0750, true);
    }
    $subHt = $dir . '/.htaccess';
    if (!file_exists($subHt)) {
        @file_put_contents($subHt, "Options -Indexes\n<FilesMatch \"\\.(php|phtml|php3|php4|php5|phar|cgi|pl|sh|html|htm|svg)$\">\n    Require all denied\n</FilesMatch>\n");
    }
    return $dir;
}

function save_admin_uploaded_image(array $file, string $prefix, ?string &$errorOut = null): string
{
    $errorOut = null;
    $errCode = (int)($file['error'] ?? UPLOAD_ERR_NO_FILE);
    if ($errCode === UPLOAD_ERR_NO_FILE) {
        return '';
    }
    if ($errCode !== UPLOAD_ERR_OK) {
        $errorOut = 'Image upload failed (code ' . $errCode . '). Max 5 MB allowed.';
        return '';
    }
    $tmp = (string)($file['tmp_name'] ?? '');
    if ($tmp === '' || !is_uploaded_file($tmp)) {
        $errorOut = 'Could not verify uploaded image file.';
        return '';
    }
    $size = (int)($file['size'] ?? 0);
    if ($size <= 0 || $size > 5 * 1024 * 1024) {
        $errorOut = 'Image must be between 1 byte and 5 MB.';
        return '';
    }
    $head = @file_get_contents($tmp, false, null, 0, 16);
    if (!is_string($head) || strlen($head) < 12) {
        $errorOut = 'Invalid image header.';
        return '';
    }
    $ext = '';
    if (substr($head, 0, 3) === "\xFF\xD8\xFF") {
        $ext = 'jpg';
    } elseif (substr($head, 0, 8) === "\x89PNG\r\n\x1A\n") {
        $ext = 'png';
    } elseif (substr($head, 0, 4) === 'RIFF' && substr($head, 8, 4) === 'WEBP') {
        $ext = 'webp';
    }
    if ($ext === '') {
        $errorOut = 'Only JPG, PNG, and WEBP images are supported.';
        return '';
    }
    $imgInfo = @getimagesize($tmp);
    if ($imgInfo === false || empty($imgInfo[0]) || empty($imgInfo[1])) {
        $errorOut = 'Uploaded file is not a valid raster image.';
        return '';
    }
    $safePref = preg_replace('/[^a-z0-9_-]/i', '', $prefix) ?: 'banner';
    $stored = $safePref . '_' . date('Ymd_His') . '_' . bin2hex(random_bytes(6)) . '.' . $ext;
    $dest = get_admin_upload_dir('images') . '/' . $stored;
    if (!move_uploaded_file($tmp, $dest)) {
        $errorOut = 'Could not save uploaded image to server.';
        return '';
    }
    @chmod($dest, 0644);
    return resolve_panel_public_base_url() . '/api.php?action=download_image&file=' . rawurlencode($stored);
}

function save_admin_uploaded_apk(array $file, ?string &$errorOut = null): ?array
{
    $errorOut = null;
    $errCode = (int)($file['error'] ?? UPLOAD_ERR_NO_FILE);
    if ($errCode === UPLOAD_ERR_NO_FILE) {
        return null;
    }
    if ($errCode !== UPLOAD_ERR_OK) {
        if ($errCode === UPLOAD_ERR_INI_SIZE || $errCode === UPLOAD_ERR_FORM_SIZE) {
            $errorOut = 'APK exceeds PHP upload_max_filesize / post_max_size on cPanel. Increase PHP limit or paste direct HTTPS APK URL.';
        } else {
            $errorOut = 'APK upload failed (error code ' . $errCode . ').';
        }
        return null;
    }
    $tmp = (string)($file['tmp_name'] ?? '');
    if ($tmp === '' || !is_uploaded_file($tmp)) {
        $errorOut = 'Could not verify uploaded APK file.';
        return null;
    }
    $origName = basename(trim((string)($file['name'] ?? 'salam_caller.apk')));
    if (strtolower((string)pathinfo($origName, PATHINFO_EXTENSION)) !== 'apk') {
        $errorOut = 'Only .apk files are allowed for app update uploads.';
        return null;
    }
    $size = (int)($file['size'] ?? 0);
    if ($size < 100 * 1024 || $size > 150 * 1024 * 1024) {
        $errorOut = 'APK size must be between 100 KB and 150 MB.';
        return null;
    }
    $magic = @file_get_contents($tmp, false, null, 0, 4);
    if ($magic !== "PK\x03\x04") {
        $errorOut = 'Invalid APK file signature (must be a valid Android APK archive).';
        return null;
    }
    $stored = 'salam_caller_' . date('Ymd_His') . '_' . bin2hex(random_bytes(4)) . '.apk';
    $dest = get_admin_upload_dir('apk') . '/' . $stored;
    if (!move_uploaded_file($tmp, $dest)) {
        $errorOut = 'Could not store uploaded APK in uploads/apk/.';
        return null;
    }
    @chmod($dest, 0644);
    return [
        'orig_name' => substr($origName, 0, 120),
        'stored_name' => $stored,
        'size' => $size,
        'url' => resolve_panel_public_base_url() . '/api.php?action=download_apk&file=' . rawurlencode($stored),
    ];
}

function get_call_tariffs(PDO $pdo, bool $onlyEnabled = true, string $domainFilter = ''): array
{
    $domainClean = strtolower(trim($domainFilter));
    if ($onlyEnabled && $domainClean !== '') {
        $stmt = $pdo->prepare("SELECT * FROM call_tariffs WHERE is_enabled = 1 AND (lower(sip_domain) = '*' OR lower(sip_domain) = ?) ORDER BY length(prefix) DESC, prefix ASC");
        $stmt->execute([$domainClean]);
        $rows = $stmt->fetchAll();
    } elseif ($onlyEnabled) {
        $rows = $pdo->query('SELECT * FROM call_tariffs WHERE is_enabled = 1 ORDER BY sip_domain ASC, length(prefix) DESC, prefix ASC')->fetchAll();
    } else {
        $rows = $pdo->query('SELECT * FROM call_tariffs ORDER BY is_enabled DESC, sip_domain ASC, prefix ASC')->fetchAll();
    }
    $out = [];
    foreach ($rows as $r) {
        $out[] = [
            'id' => (int)$r['id'],
            'sip_domain' => (string)($r['sip_domain'] ?: '*'),
            'prefix' => (string)$r['prefix'],
            'destination' => (string)$r['destination'],
            'rate_per_min' => (float)$r['rate_per_min'],
            'currency' => (string)($r['currency'] ?: 'BDT'),
            'billing_pulse_sec' => max(1, (int)($r['billing_pulse_sec'] ?? 60)),
            'notes' => (string)($r['notes'] ?? ''),
            'is_enabled' => ((int)($r['is_enabled'] ?? 1)) === 1,
            'updated_at' => (int)($r['updated_at'] ?? 0),
        ];
    }
    return $out;
}

function record_balance_transaction(PDO $pdo, array $data): int
{
    $stmt = $pdo->prepare('
        INSERT INTO balance_transactions (
            device_id, sip_username, sip_server, tx_type, method,
            recipient_or_ref, amount, currency, balance_before, balance_after,
            status, note, created_at
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    ');
    $txType = strtolower(trim((string)($data['tx_type'] ?? 'recharge')));
    if (!in_array($txType, ['transfer_out', 'transfer_in', 'recharge', 'admin_credit'], true)) {
        $txType = 'recharge';
    }
    $sipUser = substr(trim((string)($data['sip_username'] ?? '')), 0, 140);
    $sipServer = substr(trim((string)($data['sip_server'] ?? '')), 0, 140);
    if ($sipServer === '' && strpos($sipUser, '@') !== false) {
        $sipServer = substr(trim(explode('@', $sipUser, 2)[1] ?? ''), 0, 140);
    }
    $stmt->execute([
        substr(trim((string)($data['device_id'] ?? '')), 0, 120),
        $sipUser,
        $sipServer,
        $txType,
        substr(trim((string)($data['method'] ?? '')), 0, 80),
        substr(trim((string)($data['recipient_or_ref'] ?? '')), 0, 140),
        substr(trim((string)($data['amount'] ?? '0')), 0, 40),
        substr(trim((string)($data['currency'] ?? 'BDT')), 0, 16) ?: 'BDT',
        substr(trim((string)($data['balance_before'] ?? '')), 0, 40),
        substr(trim((string)($data['balance_after'] ?? '')), 0, 40),
        substr(trim((string)($data['status'] ?? 'Completed')), 0, 32) ?: 'Completed',
        substr(trim((string)($data['note'] ?? '')), 0, 240),
        (int)($data['created_at'] ?? time()),
    ]);
    return (int)$pdo->lastInsertId();
}

function query_balance_history(PDO $pdo, string $deviceId, array $sipHandles, string $filter = 'all', int $limit = 200): array
{
    $limit = max(1, min(300, $limit));
    $conds = [];
    $params = [];
    if ($deviceId !== '') {
        $conds[] = 'device_id = ?';
        $params[] = $deviceId;
    }
    $cleanHandles = [];
    foreach ($sipHandles as $hnd) {
        $c = strtolower(trim((string)$hnd));
        if ($c !== '') {
            $cleanHandles[$c] = true;
            if (strpos($c, '@') !== false) {
                $u = trim(explode('@', $c, 2)[0]);
                if ($u !== '') $cleanHandles[$u] = true;
            }
        }
    }
    if (!empty($cleanHandles)) {
        $vals = array_keys($cleanHandles);
        $ph = implode(',', array_fill(0, count($vals), '?'));
        $conds[] = "lower(sip_username) IN ({$ph})";
        $params = array_merge($params, $vals);
        $conds[] = "lower(CASE WHEN instr(sip_username, '@') > 0 THEN substr(sip_username, 1, instr(sip_username, '@') - 1) ELSE sip_username END) IN ({$ph})";
        $params = array_merge($params, $vals);
        $conds[] = "(tx_type = 'transfer_out' AND lower(recipient_or_ref) IN ({$ph}))";
        $params = array_merge($params, $vals);
    }
    if (empty($conds)) {
        return ['items' => [], 'total_recharged' => 0.0, 'total_transferred' => 0.0, 'count' => 0];
    }
    $where = '(' . implode(' OR ', $conds) . ')';
    $f = strtolower(trim($filter));
    if ($f === 'transfer' || $f === 'transfers') {
        $where .= " AND tx_type IN ('transfer_out', 'transfer_in')";
    } elseif ($f === 'recharge' || $f === 'recharges') {
        $where .= " AND tx_type IN ('recharge', 'admin_credit')";
    }
    $stmt = $pdo->prepare("SELECT * FROM balance_transactions WHERE {$where} ORDER BY created_at DESC, id DESC LIMIT {$limit}");
    $stmt->execute($params);
    $rows = $stmt->fetchAll();

    $items = [];
    $totalRech = 0.0;
    $totalTrf = 0.0;
    foreach ($rows as $r) {
        $type = (string)$r['tx_type'];
        $recLower = strtolower(trim((string)($r['recipient_or_ref'] ?? '')));
        $senderLower = strtolower(trim((string)($r['sip_username'] ?? '')));
        $senderUser = strpos($senderLower, '@') !== false ? explode('@', $senderLower, 2)[0] : $senderLower;
        // If another user transferred TO this user's SIP handle, display as transfer_in
        if ($type === 'transfer_out'
            && isset($cleanHandles[$recLower])
            && !isset($cleanHandles[$senderLower])
            && !isset($cleanHandles[$senderUser])
            && (string)$r['device_id'] !== $deviceId) {
            $type = 'transfer_in';
        }
        $numAmt = (float)preg_replace('/[^0-9.\-]/', '', (string)($r['amount'] ?? '0'));
        if ($type === 'recharge' || $type === 'admin_credit') {
            $totalRech += max(0.0, $numAmt);
        } elseif ($type === 'transfer_out') {
            $totalTrf += max(0.0, $numAmt);
        }
        $items[] = [
            'id' => (int)$r['id'],
            'device_id' => (string)$r['device_id'],
            'sip_username' => (string)$r['sip_username'],
            'sip_server' => (string)$r['sip_server'],
            'tx_type' => $type,
            'method' => (string)$r['method'],
            'recipient_or_ref' => (string)$r['recipient_or_ref'],
            'amount' => (string)$r['amount'],
            'currency' => (string)($r['currency'] ?: 'BDT'),
            'balance_before' => (string)$r['balance_before'],
            'balance_after' => (string)$r['balance_after'],
            'status' => (string)($r['status'] ?: 'Completed'),
            'note' => (string)$r['note'],
            'created_at' => (int)$r['created_at'],
        ];
    }
    return [
        'items' => $items,
        'total_recharged' => round($totalRech, 2),
        'total_transferred' => round($totalTrf, 2),
        'count' => count($items),
    ];
}



