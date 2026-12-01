# Salam Caller — cPanel Admin Control Panel

Upload all files inside this `admin-panel/` folder to your cPanel directory:
`public_html/Salam_Caller/`

## Files Included
- `admin.php` / `index.php` — Password-protected Admin Control Panel dashboard
- `config.php` — SQLite database setup (`data/salam_admin.sqlite`, protected by `data/.htaccess`)
- `Maintenance.php` — Live JSON endpoint checked by the Android app (`https://www.salam.whf.bz/Salam_Caller/Maintenance.php`)
- `Update.php` — Live JSON endpoint checked by the Android app (`https://www.salam.whf.bz/Salam_Caller/Update.php`)
- `Notification.php` — Live push notification endpoint (`https://www.salam.whf.bz/Salam_Caller/Notification.php`)
- `api.php` — Receives device install registrations, online/offline heartbeats, active call count, and text-only call reports (without voice audio)

## Setup
1. Upload all files in `admin-panel/` (including `data/.htaccess`) into `public_html/Salam_Caller/`.
2. Ensure PHP PDO SQLite (`pdo_sqlite`) is enabled on cPanel (enabled by default on cPanel PHP 8.x) and the `Salam_Caller/` folder is writable so `data/salam_admin.sqlite` can be created automatically.
3. Visit `https://www.salam.whf.bz/Salam_Caller/admin.php` in your browser and create your admin password on first launch (or set `SALAM_ADMIN_PASSWORD` in cPanel environment variables).
