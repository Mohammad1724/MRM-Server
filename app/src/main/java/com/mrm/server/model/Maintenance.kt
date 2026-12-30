package com.mrm.server.model

import java.util.Base64

/**
 * Update / optimize stage (2026-12-22). Every task follows the same
 * contract as panels and tunnels: a read-only precheck first, an explicit
 * confirmation that names the risk, a detached background script with a
 * live log, and a fresh precheck afterwards. Nothing here runs in tests;
 * scripts are only generated and asserted as text.
 *
 * Safety rules baked in:
 *  - SSH hardening never touches password/root login: this app itself
 *    logs in with a password, so disabling it would lock the user out.
 *  - UFW allows the SSH port and every currently-listening port BEFORE
 *    it is enabled, so panel/tunnel ports keep working.
 *  - Config files we add are separate drop-ins (sysctl.d, sshd_config.d,
 *    journald.conf.d) so every change is reversible by removing one file.
 *  - Docker cleanup never prunes volumes or tagged images.
 */
enum class MaintenanceTask(
    val id: String,
    val label: String,
    val description: String,
    val risk: String,
    val reversible: String
) {
    PACKAGE_REFRESH(
        "package-refresh", "آپدیت",
        "فقط فهرست بسته‌های تازه از مخزن رسمی گرفته می‌شود؛ هیچ بسته‌ای نصب یا آپگرید نمی‌شود. بعدش می‌بینی چند آپدیت آماده است.",
        "خطر خاصی ندارد؛ فقط چند ثانیه شبکه و دیسک درگیر می‌شوند.",
        "چیزی نصب نمی‌شود که نیاز به برگشت داشته باشد."
    ),
    UPDATE(
        "update", "آپگرید سرور",
        "نسخهٔ تازهٔ بسته‌های آماده نصب می‌شود؛ بسته‌ای که به وابستگی تازه نیاز داشته باشد نگه داشته می‌شود و آن کار آپگرید کامل است. در پس‌زمینه اجرا می‌شود و بستن اپ قطعش نمی‌کند.",
        "سرویس‌ها ممکن است هنگام آپگرید لحظه‌ای ری‌استارت شوند. اگر کرنل تازه بیاید، برای فعال‌شدنش ری‌استارت لازم است.",
        "آپگرید برگشت‌پذیر نیست؛ نسخهٔ قبلی بسته‌ها برنمی‌گردد."
    ),
    UPDATE_AND_UPGRADE(
        "update-and-upgrade", "آپدیت و آپگرید با هم",
        "اول فهرست بسته‌ها از مخزن رسمی تازه می‌شود و بعد بسته‌های آماده آپگرید می‌شوند؛ در پس‌زمینه اجرا می‌شود و بستن اپ قطعش نمی‌کند.",
        "سرویس‌ها ممکن است هنگام آپگرید لحظه‌ای ری‌استارت شوند. اگر کرنل تازه بیاید، برای فعال‌شدنش ری‌استارت لازم است.",
        "آپگرید برگشت‌پذیر نیست؛ نسخهٔ قبلی بسته‌ها برنمی‌گردد."
    ),
    FULL_UPGRADE(
        "full-upgrade", "آپگرید کامل سرور",
        "فقط برای بسته‌های نگه‌داشته‌شده‌ای است که آپگرید معمولی به‌خاطر وابستگی تازه نصبشان نمی‌کند؛ مثل متاپکیج‌های کرنل که به بستهٔ کرنل تازه اشاره می‌کنند. قبل از اجرا، شبیه‌سازی apt بررسی می‌شود و اگر حذف بسته‌ای لازم باشد این دکمه از اپ اجرا نمی‌شود.",
        "ممکن است بسته‌های تازه نصب و سرویس‌ها لحظه‌ای ری‌استارت شوند؛ اگر کرنل تازه بیاید ری‌استارت سرور لازم است. بسته‌های مرحله‌ای اوبونتو با آپگرید کامل هم زودتر نصب نمی‌شوند.",
        "آپگرید کامل برگشت‌پذیر نیست؛ نسخهٔ قبلی بسته‌ها برنمی‌گردد."
    ),
    APT_MIRROR(
        "apt-mirror", "تعویض میرور apt",
        "سرعت میرور فعلی و چند میرور شناخته‌شدهٔ اوبونتو یا دبیان با گرفتن فایل InRelease همان نسخهٔ سرور تست می‌شود؛ سریع‌ترین میرور پاسخ‌دهنده انتخاب می‌شود. قبل از تعویض از همهٔ فایل‌های منابع apt بکاپ گرفته می‌شود و بعد از تعویض، آپدیت فهرست اجرا می‌شود؛ اگر موفق نباشد، منابع قبلی خودکار برمی‌گردند. میرور امنیتی جدا دست نمی‌خورد و بسته‌ای نصب نمی‌شود.",
        "میرور کند یا ناقص می‌تواند آپدیت را کند یا موقتاً ناموفق کند؛ امضای apt همچنان اصالت بسته‌ها را بررسی می‌کند، ولی میرور می‌تواند پاسخ ندهد یا نسخه‌ها را دیر برساند. برای همین بعد از تعویض آپدیت فهرست تست می‌شود و در صورت خطا برگشت خودکار انجام می‌شود.",
        "کاملاً برگشت‌پذیر: بکاپ منابع قبلی روی سرور می‌ماند و دکمهٔ «برگشت به میرور قبلی» همان را برمی‌گرداند."
    ),
    APT_MIRROR_RESTORE(
        "apt-mirror-restore", "برگشت به میرور قبلی",
        "فایل‌های منابع apt از آخرین بکاپی که اپ قبل از تعویض میرور گرفته برگردانده می‌شوند و بعد آپدیت فهرست برای اطمینان اجرا می‌شود. قبل از برگشت، از وضعیت فعلی هم بکاپ تازه گرفته می‌شود تا خود برگشت هم قابل برگشت باشد.",
        "اگر میرور قبلی دیگر پاسخ ندهد، آپدیت فهرست ناموفق می‌شود و وضعیت فعلی خودکار برمی‌گردد.",
        "برگشت‌پذیر: بکاپ وضعیت قبل از برگشت نگه داشته می‌شود."
    ),
    AYENEH(
        "ayeneh", "آینهٔ ابزار توسعه",
        "آینه (ayeneh) میرورهای pip و uv و npm و Gradle و Maven را بنچمارک و رتبه‌بندی می‌کند و هنگام نصب، اگر میروری خطا بدهد سراغ بعدی می‌رود؛ برای apt نیست. اگر نصب باشد، هر سه رجیستری PyPI و npm و Gradle تست سرعت می‌شوند. اگر نصب نباشد و git و Cargo روی سرور باشند، فقط با تأیید تو از سورس پین‌شدهٔ مخزن pasta-engineers/ayeneh ساخته و نصب می‌شود؛ باینری ریلیز بدون چک‌سام دانلود و اجرا نمی‌شود. بنچمارک نمونهٔ واقعی دانلود و فایل موقتش را پاک می‌کند و بسته‌ای نصب نمی‌کند.",
        "ساخت از سورس ممکن است چند دقیقه طول بکشد و به شبکه برای گرفتن وابستگی‌های Rust نیاز دارد. اگر git یا Cargo نباشد، نصب خودکار انجام نمی‌شود تا باینری بررسی‌نشده روی سرور اجرا نشود.",
        "حذفش ساده است: فایل‌های /usr/local/bin/ayeneh-cli و /usr/local/lib/ayeneh و /usr/local/share/ayeneh پاک می‌شوند؛ تنظیم pip یا npm یا Gradle و Maven عوض نمی‌شود."
    ),
    REBOOT(
        "reboot", "ری‌استارت سرور",
        "سرور یک بار ری‌استارت می‌شود تا کرنل یا کتابخانه‌های تازه فعال شوند.",
        "همهٔ سرویس‌ها چند دقیقه قطع می‌شوند؛ پنل و تانل‌ها بعد از بالا آمدن خودکار برمی‌گردند، اگر سرویس‌شان فعال باشد.",
        "ری‌استارت برگشت ندارد، ولی چیزی حذف نمی‌شود."
    ),
    CLEANUP(
        "cleanup", "پاک‌سازی بسته‌ها",
        "بسته‌های یتیم و کش قدیمی مدیر بسته پاک می‌شود؛ فایل‌های کاربر و پنل دست نمی‌خورند.",
        "بستهٔ یتیم یعنی دیگر هیچ برنامه‌ای به آن نیاز ندارد؛ حذفش امن است.",
        "بستهٔ حذف‌شده را می‌شود دوباره نصب کرد."
    ),
    BBR(
        "bbr", "فعال‌سازی BBR",
        "الگوریتم کنترل ازدحام BBR و صف fq برای سرعت و پایداری بهتر تانل‌ها فعال می‌شود.",
        "روی بعضی شبکه‌ها BBR بدتر از پیش‌فرض جواب می‌دهد؛ اگر بد شد از همین‌جا خاموشش کن.",
        "فایل تنظیم اپ حذف می‌شود؛ مقدارهای قبلی در اولین فعال‌سازی ذخیره می‌شوند و برمی‌گردند. اگر تنظیم قدیمی بدون پشتیبان باشد، مقدار فعلی عوض نمی‌شود و ممکن است ری‌استارت لازم باشد."
    ),
    SWAP(
        "swap", "ساخت Swap",
        "اگر سرور Swap ندارد، یک فایل Swap دو گیگی ساخته می‌شود تا زیر فشار رم، پنل و تانل کشته نشوند.",
        "Swap روی دیسک کندتر از رم است و جای رم واقعی را نمی‌گیرد؛ فقط جلوی کرش را می‌گیرد.",
        "با swapoff و حذف فایل و خط fstab برمی‌گردد؛ از ترمینال قابل انجام است."
    ),
    FAIL2BAN(
        "fail2ban", "نصب Fail2Ban",
        "تلاش‌های ورود ناموفق SSH بعد از چند بار، موقتاً مسدود می‌شوند.",
        "اگر خودت رمز را چند بار اشتباه بزنی، IP تو هم موقتاً مسدود می‌شود.",
        "سرویس را می‌شود متوقف یا حذف کرد؛ تنظیم ما یک فایل جداست."
    ),
    UFW(
        "ufw", "فایروال UFW",
        "فایروال روشن می‌شود؛ اول پورت SSH و پورت‌هایی که همین حالا از بیرون شنود می‌شوند باز می‌مانند و پیش‌فرض ورودی بسته می‌شود، بعد فعال می‌شود. سرویس‌های فقط محلی (loopback) باز نمی‌شوند.",
        "پورت تازه‌ای که بعداً باز کنی تا وقتی در UFW اجازه ندهی از بیرون دیده نمی‌شود. فایروال ارائه‌دهندهٔ سرور جدا از این است.",
        "از همین‌جا خاموش می‌شود و قانون‌ها می‌مانند."
    ),
    SSH_HARDEN(
        "ssh-harden", "سخت‌سازی امن SSH",
        "تعداد تلاش ورود، مهلت ورود و نشست‌های بی‌کار محدود می‌شود. ورود با رمز و root دست نمی‌خورد، چون خود این اپ با رمز وصل می‌شود و بستنش یعنی قفل شدن خودت.",
        "نشست SSH بی‌کار بعد از چند دقیقه بسته می‌شود.",
        "کاملاً برگشت‌پذیر: فایل تنظیم ما حذف و SSH ری‌لود می‌شود."
    ),
    UNATTENDED(
        "unattended", "آپدیت خودکار امنیتی",
        "وصله‌های امنیتی خودکار نصب می‌شوند تا سرور بی‌خبر عقب نماند.",
        "ممکن است سرویس‌ها بی‌خبر ری‌استارت شوند؛ ری‌استارت خودکار سرور فعال نمی‌شود.",
        "تایمرش را می‌شود خاموش کرد."
    ),
    TIME_SYNC(
        "time-sync", "همگام‌سازی ساعت",
        "همگام‌سازی NTP روشن می‌شود؛ ساعت غلط، گواهی SSL و توکن‌ها را خراب می‌کند. روشن شدن سرویس با همگام شدن واقعی فرق دارد.",
        "اگر ساعت خیلی عقب بوده، لاگ‌ها و زمان انقضاها جابه‌جا دیده می‌شوند. همگام شدن ممکن است چند دقیقه طول بکشد؛ منطقهٔ زمانی عوض نمی‌شود.",
        "منطقهٔ زمانی و تنظیمات دستی ساعت تغییر نمی‌کنند؛ اگر لازم باشد، سرویس NTP را از تنظیمات سرور می‌توان خاموش کرد."
    ),
    JOURNAL(
        "journal", "محدود کردن لاگ سیستم",
        "حجم لاگ systemd سقف می‌گیرد و لاگ‌های قدیمی‌تر از سقف پاک می‌شوند تا دیسک پر نشود.",
        "لاگ قدیمی پاک‌شده برنمی‌گردد.",
        "سقف با حذف فایل تنظیم ما برداشته می‌شود."
    ),
    DOCKER_CLEANUP(
        "docker-cleanup", "پاک‌سازی داکر",
        "کانتینرهای متوقف، ایمیج‌های بی‌نام و کش ساخت پاک می‌شوند؛ ایمیج‌های در حال استفاده و Volumeها دست نمی‌خورند.",
        "کانتینر متوقف حذف می‌شود؛ اگر چیزی را دستی متوقف کرده‌ای و می‌خواهی برگردانی، اول روشنش کن.",
        "ایمیج پاک‌شده دوباره دانلود می‌شود؛ کانتینر حذف‌شده از روی ایمیج و تنظیمش دوباره ساخته می‌شود."
    );

    /** Dynamic button label: toggles read as their undo where we own the file. */
    fun actionLabel(state: MaintenanceState): String = when (this) {
        BBR -> when {
            state.mrmBbrApplied == true && state.bbrActive == true -> "خاموش کردن BBR"
            state.mrmBbrApplied == true -> "حذف تنظیم BBR"
            state.bbrActive == true -> "وضعیت BBR"
            else -> "فعال‌سازی BBR"
        }
        UFW -> if (state.ufwActive == true) "خاموش کردن فایروال" else "روشن کردن فایروال"
        SSH_HARDEN -> if (state.mrmSshHardening == true) "برداشتن سخت‌سازی" else "اعمال سخت‌سازی"
        JOURNAL -> if (state.mrmJournalLimit == true) "برداشتن سقف لاگ" else "اعمال سقف لاگ"
        PACKAGE_REFRESH -> "آپدیت"
        UPDATE -> "شروع آپگرید"
        UPDATE_AND_UPGRADE -> "شروع آپدیت و آپگرید"
        FULL_UPGRADE -> "شروع آپگرید کامل"
        APT_MIRROR -> "تست سرعت و تعویض میرور"
        APT_MIRROR_RESTORE -> "برگشت به میرور قبلی"
        AYENEH -> if (state.ayenehInstalled == true) "تست سرعت آینه" else "نصب و تست آینه"
        REBOOT -> "ری‌استارت"
        else -> label
    }

    /** Hard blocker text, or null when the task may run. */
    fun blocker(state: MaintenanceState): String? {
        if (!state.canElevate) {
            return "کاربر SSH نه root است و نه sudo بدون رمز دارد؛ تغییر سیستم ممکن نیست."
        }
        return when (this) {
            PACKAGE_REFRESH, CLEANUP, FAIL2BAN, UFW, UNATTENDED ->
                if (state.packageManager == null)
                    "مدیر بستهٔ شناخته‌شده‌ای (apt یا dnf) پیدا نشد."
                else null
            UPDATE, UPDATE_AND_UPGRADE -> when {
                state.packageManager == null ->
                    "مدیر بستهٔ شناخته‌شده‌ای (apt یا dnf) پیدا نشد."
                this == UPDATE && state.updatesAvailable == null ->
                    "تعداد بسته‌های آماده معلوم نیست؛ اول «آپدیت» را بزن یا بررسی را تکرار کن."
                this == UPDATE && state.updatesAvailable == 0 ->
                    "فهرست فعلی خالی است؛ بسته‌ای برای آپگرید معمولی نیست."
                // The combined task refreshes first and may find new packages.
                this == UPDATE && state.updateSimulationKnown &&
                    state.installableUpdates == 0 && state.deferredUpdates > 0 ->
                    "آپگرید معمولی این ${PersianFormat.digits(state.deferredUpdates)} بسته را نصب نمی‌کند؛ یا مرحله‌ای‌اند یا به وابستگی تازه نیاز دارند و برای دومی آپگرید کامل جداست."
                else -> null
            }
            FULL_UPGRADE -> when {
                state.packageManager == null ->
                    "مدیر بستهٔ سرور معلوم نیست؛ اول وضعیت را دوباره بررسی کن."
                state.packageManager != "apt" ->
                    "آپگرید کامل جدا فقط برای apt است؛ dnf وابستگی‌های تازه را در آپگرید معمولی مدیریت می‌کند."
                state.keptBackUpdates == null && state.updatesAvailable != 0 ->
                    "وضعیت بسته‌های نگه‌داشته‌شده معلوم نیست؛ اول شبیه‌سازی آپگرید معمولی باید از سرور گرفته شود."
                (state.keptBackUpdates ?: 0) == 0 ->
                    if ((state.phasedUpdates ?: 0) > 0) {
                        "این بسته‌ها مرحله‌ای‌اند؛ آپگرید کامل هم مرحله‌بندی اوبونتو را دور نمی‌زند و باید صبر کنی تا نوبت سرورت برسد."
                    } else {
                        "بستهٔ نگه‌داشته‌شده‌ای پیدا نشد که آپگرید کامل لازم داشته باشد."
                    }
                !state.fullUpgradeSimulationKnown ->
                    "شبیه‌سازی آپگرید کامل از سرور گرفته نشد؛ بدون دیدن بسته‌های تازه و حذف‌شونده اجرا نمی‌شود."
                state.fullUpgradeRemovedPackages.isNotEmpty() ->
                    "شبیه‌سازی می‌گوید آپگرید کامل این بسته‌ها را حذف می‌کند: ${state.fullUpgradeRemovedPackages.take(12).joinToString("، ")}. برای امنیت از اپ اجرا نمی‌شود؛ اول دستی بررسی کن."
                state.fullUpgradeDowngradedPackages.isNotEmpty() ->
                    "شبیه‌سازی می‌گوید آپگرید کامل این بسته‌ها را به نسخهٔ قدیمی‌تر برمی‌گرداند: ${state.fullUpgradeDowngradedPackages.take(12).joinToString("، ")}. برای امنیت از اپ اجرا نمی‌شود؛ اول دستی بررسی کن."
                state.updatePackages.none {
                    it.disposition == UpdateDisposition.KEPT_BACK &&
                        it.name in state.fullUpgradeUpgradedPackages
                } ->
                    "شبیه‌سازی آپگرید کامل هیچ‌کدام از بسته‌های نگه‌داشته‌شده را نصب نمی‌کند؛ اجرایش فایده‌ای ندارد و اول باید دلیل وابستگی بررسی شود."
                (state.diskFreeKb ?: Long.MAX_VALUE) < 512L * 1024 ->
                    "فضای آزاد دیسک کمتر از ۵۱۲ مگابایت است؛ آپگرید کامل، مخصوصاً کرنل تازه، امن نیست."
                else -> null
            }
            APT_MIRROR -> when {
                state.packageManager == null ->
                    "مدیر بستهٔ سرور معلوم نیست؛ اول وضعیت را دوباره بررسی کن."
                state.packageManager != "apt" ->
                    "تعویض میرور این صفحه فقط برای apt است؛ این سرور dnf دارد."
                state.aptMirror == null ->
                    "میرور فعلی apt از فایل‌های منابع خوانده نشد؛ اول «بررسی دوباره» را بزن."
                else -> null
            }
            APT_MIRROR_RESTORE -> when {
                state.packageManager != "apt" ->
                    "برگشت میرور فقط برای apt است."
                state.aptMirrorBackup != true ->
                    "بکاپ میرور قبلی روی سرور پیدا نشد؛ چیزی برای برگرداندن نیست."
                else -> null
            }
            AYENEH -> when {
                state.ayenehInstalled == true -> null
                state.ayenehInstalled == null ->
                    "نصب بودن آینه معلوم نیست؛ اول «بررسی دوباره» را بزن."
                state.gitAvailable != true || state.cargoAvailable != true ->
                    "آینه نصب نیست و ابزار لازم روی سرور نیست؛ فایل ریلیز چک‌سام ندارد و خودکار دانلود و اجرا نمی‌شود."
                else -> null
            }
            SWAP -> when {
                (state.swapTotalKb ?: 0) > 0 ->
                    "این سرور همین حالا ${PersianFormat.gib(state.swapTotalKb)} Swap دارد."
                (state.diskFreeKb ?: Long.MAX_VALUE) < 4L * 1024 * 1024 ->
                    "فضای آزاد دیسک کمتر از ۴ گیگ است؛ ساخت Swap امن نیست."
                else -> null
            }
            DOCKER_CLEANUP ->
                if (state.dockerVersion == null) "داکر روی این سرور نصب نیست." else null
            BBR -> when {
                state.bbrConfigUnsafe == true ->
                    "فایل تنظیم BBR یا پشتیبانش لینک است؛ برای جلوگیری از تغییر فایل دیگری، عملیات متوقف می‌شود."
                state.mrmBbrApplied == true -> null
                state.bbrActive == true ->
                    "BBR از قبل فعال است و تنظیمش مال این اپ نیست؛ برای جلوگیری از تغییر تنظیمات دستی، از اینجا خاموش نمی‌شود."
                state.bbrAvailable == false ->
                    "کرنل این سرور BBR را پشتیبانی نمی‌کند؛ تنظیم شبکه عوض نمی‌شود."
                else -> null
            }
            TIME_SYNC -> when {
                state.timeSyncActive == true && state.ntpEnabled != false -> "ساعت همین حالا همگام است."
                state.timeSyncAvailable == false ->
                    "ابزار همگام‌سازی ساعت روی سرور پیدا نشد؛ تنظیم ساعت عوض نمی‌شود."
                else -> null
            }
            else -> null
        }
    }

    /** One-line current-state badge from the precheck, honest about unknowns. */
    fun stateLabel(state: MaintenanceState): String = when (this) {
        PACKAGE_REFRESH -> when {
            state.updatesAvailable == null -> "نامعلوم"
            state.updatesAvailable == 0 -> "به‌روز است"
            else -> "${PersianFormat.digits(state.updatesAvailable ?: 0)} آپدیت آماده"
        }
        UPDATE, UPDATE_AND_UPGRADE -> when {
            state.updatesAvailable == null -> "نامعلوم"
            state.updatesAvailable == 0 -> "به‌روز است"
            state.updateSimulationKnown && state.installableUpdates == 0 ->
                "${PersianFormat.digits(state.deferredUpdates)} نگه‌داشته‌شده"
            state.updateSimulationKnown && state.installableUpdates != null ->
                "${PersianFormat.digits(state.installableUpdates ?: 0)} الان نصب می‌شود"
            else -> "${PersianFormat.digits(state.updatesAvailable ?: 0)} آپدیت آماده"
        }
        FULL_UPGRADE -> when {
            state.packageManager == null -> "نامعلوم"
            state.packageManager != "apt" -> "فقط برای apt"
            (state.keptBackUpdates ?: 0) > 0 ->
                "${PersianFormat.digits(state.keptBackUpdates ?: 0)} نگه‌داشته‌شده"
            state.keptBackUpdates == null && state.updatesAvailable != 0 -> "نامعلوم"
            (state.phasedUpdates ?: 0) > 0 -> "مرحله‌ای؛ صبر لازم است"
            else -> "لازم نیست"
        }
        APT_MIRROR -> state.aptMirror?.let { PersianFormat.latinPhrase(it) } ?: "میرور فعلی نامعلوم"
        APT_MIRROR_RESTORE -> if (state.aptMirrorBackup == true) "بکاپ قبلی هست" else "بکاپی پیدا نشد"
        AYENEH -> when (state.ayenehInstalled) {
            true -> "نصب است"
            false -> if (state.gitAvailable == true && state.cargoAvailable == true) {
                "نصب نیست؛ قابل ساخت از سورس"
            } else "نصب نیست"
            null -> "نامعلوم"
        }
        REBOOT -> when (state.rebootRequired) {
            true -> "ری‌استارت لازم است"
            false -> "ری‌استارت لازم نیست"
            null -> "نامعلوم"
        }
        CLEANUP -> "مقدار قابل پاک‌سازی معلوم نیست"
        BBR -> when {
            state.bbrConfigUnsafe == true -> "فایل تنظیم امن نیست"
            state.bbrActive == true -> "BBR فعال است"
            state.mrmBbrApplied == true && state.bbrActive == false -> "تنظیم اپ هست؛ BBR فعال نیست"
            state.mrmBbrApplied == true -> "تنظیم اپ هست؛ وضعیت فعال بودن نامعلوم"
            state.bbrAvailable == false -> "BBR پشتیبانی نمی‌شود"
            state.congestionControl != null -> "فعلی: ${state.congestionControl}"
            else -> "نامعلوم"
        }
        SWAP -> state.swapTotalKb?.let {
            if (it > 0) PersianFormat.gib(it) else "وجود ندارد"
        } ?: "نامعلوم"
        FAIL2BAN -> when {
            state.fail2banActive == true -> "فعال است"
            state.fail2banInstalled == true -> "نصب است؛ فعال نیست"
            state.fail2banInstalled == false -> "نصب نیست"
            else -> "نامعلوم"
        }
        UFW -> when {
            state.ufwActive == true -> "روشن است"
            state.ufwInstalled == true -> "نصب است؛ فعال نیست"
            state.ufwInstalled == false -> "نصب نیست"
            else -> "نامعلوم"
        }
        SSH_HARDEN -> when (state.mrmSshHardening) {
            true -> "فعال است"
            false -> "فعال نیست"
            null -> "نامعلوم"
        }
        UNATTENDED -> when (state.unattendedActive) {
            true -> "فعال است"
            false -> "فعال نیست"
            null -> "نامعلوم"
        }
        TIME_SYNC -> when {
            state.timeSyncActive == true && state.ntpEnabled == false -> "همگام است؛ NTP خاموش است"
            state.timeSyncActive == true -> "همگام است"
            state.ntpEnabled == true && state.timeSyncActive == false -> "NTP روشن است؛ هنوز همگام نیست"
            state.ntpEnabled == true -> "NTP روشن است؛ همگام بودن نامعلوم"
            state.timeSyncAvailable == false -> "ابزار همگام‌سازی پیدا نشد"
            state.ntpEnabled == false -> "NTP خاموش است"
            state.timeSyncActive == false -> "همگام نیست"
            else -> "نامعلوم"
        }
        JOURNAL -> PersianFormat.journalUsageLabel(state.journalUsage)?.let { "حجم فعلی $it" } ?: "نامعلوم"
        DOCKER_CLEANUP -> if (state.dockerVersion == null) "داکر نصب نیست" else "مقدار قابل پاک‌سازی معلوم نیست"
    }

    /** Extra evidence shown in the confirmation dialog, when it matters. */
    fun confirmationDetails(state: MaintenanceState): String? = when (this) {
        FULL_UPGRADE -> buildString {
            append(
                "هشدار صریح: این آپگرید معمولی نیست و وابستگی‌های تازه را هم نصب می‌کند."
            )
            if (state.fullUpgradeNewPackages.isNotEmpty()) {
                append(
                    "\nبسته‌های تازه‌ای که شبیه‌سازی نشان داده: " +
                        state.fullUpgradeNewPackages.take(12).joinToString("، ") +
                        if (state.fullUpgradeNewPackages.size > 12) " و ${PersianFormat.digits(state.fullUpgradeNewPackages.size - 12)} تای دیگر" else ""
                )
            } else {
                append("\nشبیه‌سازی بستهٔ تازه‌ای نشان نداده است.")
            }
            if (state.fullUpgradeRemovedPackages.isEmpty()) {
                append("\nشبیه‌سازی حذف هیچ بسته‌ای را نشان نداده است.")
            } else {
                append(
                    "\nبسته‌های حذف‌شونده در شبیه‌سازی: " +
                        state.fullUpgradeRemovedPackages.take(12).joinToString("، ")
                )
            }
            if ((state.phasedUpdates ?: 0) > 0) {
                append(
                    "\n${PersianFormat.digits(state.phasedUpdates ?: 0)} بستهٔ مرحله‌ای با این کار هم نصب نمی‌شوند و باید منتظر نوبت اوبونتو بمانند."
                )
            }
        }
        UPDATE, UPDATE_AND_UPGRADE -> if (state.deferredUpdates > 0) {
            "${PersianFormat.digits(state.deferredUpdates)} بسته نگه داشته شده‌اند و آپگرید معمولی نصبشان نمی‌کند؛ دلیل هرکدام در فهرست آپدیت‌ها جدا شده است."
        } else null
        APT_MIRROR -> buildString {
            append("میرور فعلی apt: ${state.aptMirror ?: "نامعلوم"}.")
            state.aptMirrorCount?.let {
                append("\n${PersianFormat.digits(it)} منبع apt در فایل‌های منابع دیده شد؛ فقط میرور اصلی عوض می‌شود و میرور امنیتی و مخزن‌های جدا دست نمی‌خورند.")
            }
            append("\nاول سرعت میرورها تست می‌شود؛ اگر میرور فعلی سریع‌ترین باشد، هیچ تغییری انجام نمی‌شود.")
        }
        APT_MIRROR_RESTORE ->
            "آخرین بکاپ منابع apt که اپ گرفته برگردانده می‌شود و از وضعیت فعلی هم قبلش بکاپ تازه گرفته می‌شود."
        AYENEH -> if (state.ayenehInstalled == true) {
            "آینه نصب است${state.ayenehPath?.let { " ($it)" } ?: ""}؛ هر سه رجیستری PyPI و npm و Gradle تست سرعت می‌شوند و بسته‌ای نصب نمی‌شود."
        } else {
            "آینه از سورس پین‌شدهٔ ${InstallerSources.AYENEH_REF.take(7)} مخزن pasta-engineers/ayeneh با Cargo ساخته می‌شود؛ باینری ریلیز بدون چک‌سام اجرا نمی‌شود. بعد از نصب، هر سه رجیستری تست سرعت می‌شوند."
        }
        BBR -> buildString {
            if (state.mrmBbrApplied == true) {
                append("تنظیم BBR متعلق به این اپ پیدا شد؛ حذف آن فقط تنظیم همین اپ را تغییر می‌دهد.")
                if (state.bbrBackupPresent == false) append("\nپشتیبان مقدار قبلی پیدا نشد؛ اگر مقدار قبلی معلوم نباشد، تنظیم فعلی عوض نمی‌شود و ممکن است ری‌استارت لازم باشد.")
            } else {
                append("الگوریتم فعلی: ${state.congestionControl?.let { PersianFormat.isolate(it) } ?: "نامعلوم"}؛ صف فعلی: ${state.defaultQdisc?.let { PersianFormat.isolate(it) } ?: "نامعلوم"}.")
                if (state.bbrAvailable == true) append("\nکرنل BBR را پشتیبانی می‌کند.")
                if (state.bbrAvailable == null) append("\nپشتیبانی کرنل از BBR هنوز مشخص نشد؛ پیش از تغییر روی سرور بررسی می‌شود.")
            }
        }
        TIME_SYNC -> buildString {
            append("وضعیت NTP: ${when (state.ntpEnabled) { true -> "روشن"; false -> "خاموش"; null -> "نامعلوم" }}؛ همگام بودن: ${when (state.timeSyncActive) { true -> "همگام"; false -> "هنوز همگام نیست"; null -> "نامعلوم" }}.")
            state.timezone?.let { append("\nمنطقهٔ زمانی فعلی: $it؛ این عملیات آن را تغییر نمی‌دهد.") }
            if (state.ntpEnabled == true && state.timeSyncActive != true) append("\nNTP روشن است؛ دوباره فعال می‌شود و نتیجه بررسی می‌شود.")
        }
        else -> null
    }
}

/** A view request is distinct from an explicit request to execute a task. */
data class MaintenanceFocus(
    val task: MaintenanceTask? = null,
    val request: Int = 0,
    val startPending: Boolean = false
) {
    fun view(task: MaintenanceTask) = copy(task = task, startPending = false)
    fun start(task: MaintenanceTask) = MaintenanceFocus(task, request + 1, true)
    fun consume(request: Int) = if (this.request == request && startPending) {
        copy(startPending = false)
    } else this
    fun clear() = copy(task = null, startPending = false)
}

/**
 * One finished maintenance operation, recorded on the phone when it
 * ends (1.4.42) so the update page can show real history instead of
 * an empty page. Only operations this app ran and observed finishing
 * are recorded; nothing is inferred from the server.
 */
data class OperationHistoryRecord(
    val task: MaintenanceTask,
    val succeeded: Boolean?,
    val finishedAtEpochSeconds: Long
)

object OperationHistoryCodec {
    const val MAX_RECORDS = 10

    fun vaultId(serverId: String) = "operation_history_$serverId"

    fun append(
        existing: List<OperationHistoryRecord>,
        record: OperationHistoryRecord
    ): List<OperationHistoryRecord> =
        (listOf(record) + existing).take(MAX_RECORDS)

    fun encode(records: List<OperationHistoryRecord>): String =
        records.joinToString("\n") { record ->
            val outcome = when (record.succeeded) {
                true -> "1"
                false -> "0"
                null -> "-"
            }
            "${record.task.name}|$outcome|${record.finishedAtEpochSeconds}"
        }

    fun decode(text: String?): List<OperationHistoryRecord> {
        if (text.isNullOrBlank()) return emptyList()
        return text.lineSequence().mapNotNull { line ->
            val parts = line.trim().split("|")
            if (parts.size != 3) return@mapNotNull null
            val task = runCatching { MaintenanceTask.valueOf(parts[0]) }
                .getOrNull() ?: return@mapNotNull null
            val finishedAt = parts[2].toLongOrNull()
                ?.takeIf { it > 0 } ?: return@mapNotNull null
            OperationHistoryRecord(
                task = task,
                succeeded = when (parts[1]) {
                    "1" -> true
                    "0" -> false
                    else -> null
                },
                finishedAtEpochSeconds = finishedAt
            )
        }.take(MAX_RECORDS).toList()
    }
}

val MaintenanceTask.isUpdateTask: Boolean
    get() = this == MaintenanceTask.PACKAGE_REFRESH || this == MaintenanceTask.UPDATE ||
        this == MaintenanceTask.UPDATE_AND_UPGRADE || this == MaintenanceTask.FULL_UPGRADE

val MaintenanceTask.needsUpdateConfirmation: Boolean
    get() = this == MaintenanceTask.UPDATE || this == MaintenanceTask.UPDATE_AND_UPGRADE ||
        this == MaintenanceTask.FULL_UPGRADE

val MaintenanceTask.isMirrorTask: Boolean
    get() = this == MaintenanceTask.APT_MIRROR ||
        this == MaintenanceTask.APT_MIRROR_RESTORE ||
        this == MaintenanceTask.AYENEH

val MaintenanceTask.needsMirrorConfirmation: Boolean
    get() = isMirrorTask

val MaintenanceTask.isOptimizeTask: Boolean
    get() = this == MaintenanceTask.BBR || this == MaintenanceTask.TIME_SYNC

val MaintenanceTask.needsOptimizeConfirmation: Boolean
    get() = isOptimizeTask

enum class OptimizationHint { NONE, BBR_EXTERNAL, BBR_UNSUPPORTED, BBR_UNSAFE, TIME_SYNCED, TIME_UNSUPPORTED }

enum class OptimizationOutcome { VERIFIED, PENDING, UNCHANGED, UNVERIFIED, FAILED }

/** Known no-ops are explained without presenting a misleading confirmation. */
fun MaintenanceTask.optimizationHint(state: MaintenanceState?): OptimizationHint {
    if (state == null || !state.canElevate) return OptimizationHint.NONE
    return when (this) {
        MaintenanceTask.BBR -> when {
            state.bbrConfigUnsafe == true -> OptimizationHint.BBR_UNSAFE
            state.mrmBbrApplied == true -> OptimizationHint.NONE
            state.bbrActive == true -> OptimizationHint.BBR_EXTERNAL
            state.bbrAvailable == false -> OptimizationHint.BBR_UNSUPPORTED
            else -> OptimizationHint.NONE
        }
        MaintenanceTask.TIME_SYNC -> when {
            state.timeSyncActive == true && state.ntpEnabled != false -> OptimizationHint.TIME_SYNCED
            state.timeSyncAvailable == false -> OptimizationHint.TIME_UNSUPPORTED
            else -> OptimizationHint.NONE
        }
        else -> OptimizationHint.NONE
    }
}

enum class UpdateTaskHint { NONE, NO_PACKAGES, DEFERRED_ONLY, FULL_NOT_NEEDED, FULL_PHASED }

/** UI guidance only when the precheck proves there is nothing to do. */
fun MaintenanceTask.updateHint(state: MaintenanceState?): UpdateTaskHint {
    if (state == null || !state.canElevate) return UpdateTaskHint.NONE
    return when (this) {
        MaintenanceTask.UPDATE -> when {
            state.packageManager == null -> UpdateTaskHint.NONE
            state.updatesAvailable == 0 -> UpdateTaskHint.NO_PACKAGES
            state.updateSimulationKnown && state.installableUpdates == 0 && state.deferredUpdates > 0 ->
                UpdateTaskHint.DEFERRED_ONLY
            else -> UpdateTaskHint.NONE
        }
        MaintenanceTask.FULL_UPGRADE -> when {
            state.packageManager != "apt" -> UpdateTaskHint.NONE
            state.keptBackUpdates == null && state.updatesAvailable != 0 -> UpdateTaskHint.NONE
            (state.keptBackUpdates ?: 0) > 0 -> UpdateTaskHint.NONE
            (state.phasedUpdates ?: 0) > 0 -> UpdateTaskHint.FULL_PHASED
            else -> UpdateTaskHint.FULL_NOT_NEEDED
        }
        else -> UpdateTaskHint.NONE
    }
}

/**
 * Why a pending apt package is or is not installed by ordinary upgrade.
 * PHASED is Ubuntu's gradual rollout: apt deliberately waits for this
 * machine's turn. KEPT_BACK needs a new dependency (or a removal), which
 * ordinary `apt-get upgrade` refuses; kernel meta-packages are the
 * common case because they point at a brand-new kernel package.
 */
enum class UpdateDisposition(val label: String) {
    INSTALLABLE("الان نصب می‌شود"),
    PHASED("مرحله‌ای؛ فعلاً نگه داشته شده"),
    KEPT_BACK("نگه‌داشته‌شده؛ وابستگی تازه می‌خواهد"),
    UNKNOWN("وضعیت نصب مشخص نشد")
}

/** One pending package exactly as the package manager reported it. */
data class PendingUpdate(
    val name: String,
    val suite: String? = null,
    val candidateVersion: String? = null,
    val security: Boolean? = null,
    val architecture: String? = null,
    val disposition: UpdateDisposition = UpdateDisposition.UNKNOWN
)

/** Read-only maintenance snapshot; null = the server did not report it. */
data class MaintenanceState(
    val osName: String? = null,
    val packageManager: String? = null, // "apt" | "dnf"
    val isRoot: Boolean? = null,
    val passwordlessSudo: Boolean? = null,
    val updatesAvailable: Int? = null,
    val updatePackages: List<PendingUpdate> = emptyList(),
    val securityUpdates: Int? = null,
    val updateDownloadBytes: Long? = null,
    val updateSimulationKnown: Boolean = false,
    val installableUpdates: Int? = null,
    val phasedUpdates: Int? = null,
    val keptBackUpdates: Int? = null,
    val fullUpgradeSimulationKnown: Boolean = false,
    val fullUpgradeNewPackages: List<String> = emptyList(),
    val fullUpgradeUpgradedPackages: List<String> = emptyList(),
    val fullUpgradeRemovedPackages: List<String> = emptyList(),
    val fullUpgradeDowngradedPackages: List<String> = emptyList(),
    val fullUpgradeNotUpgraded: Int? = null,
    val updateCacheEpochSeconds: Long? = null,
    val failedServiceCount: Int? = null,
    val tunnelUnitCount: Int? = null,
    val activeTunnelUnitCount: Int? = null,
    val newestBackupEpochSeconds: Long? = null,
    val backupChecked: Boolean = false,
    val rebootRequired: Boolean? = null,
    val congestionControl: String? = null,
    val defaultQdisc: String? = null,
    val bbrAvailable: Boolean? = null,
    val mrmBbrApplied: Boolean? = null,
    val bbrBackupPresent: Boolean? = null,
    val bbrConfigUnsafe: Boolean? = null,
    val swapTotalKb: Long? = null,
    val diskFreeKb: Long? = null,
    val fail2banInstalled: Boolean? = null,
    val fail2banActive: Boolean? = null,
    val ufwInstalled: Boolean? = null,
    val ufwActive: Boolean? = null,
    val mrmSshHardening: Boolean? = null,
    val unattendedActive: Boolean? = null,
    val timeSyncActive: Boolean? = null,
    val ntpEnabled: Boolean? = null,
    val timeSyncAvailable: Boolean? = null,
    val timezone: String? = null,
    val serverClockEpochSeconds: Long? = null,
    val journalUsage: String? = null,
    val mrmJournalLimit: Boolean? = null,
    val dockerVersion: String? = null,
    val aptMirror: String? = null,
    val aptMirrorCount: Int? = null,
    val aptMirrorBackup: Boolean? = null,
    val aptMirrorBackupEpochSeconds: Long? = null,
    val ayenehInstalled: Boolean? = null,
    val ayenehPath: String? = null,
    val cargoAvailable: Boolean? = null,
    val gitAvailable: Boolean? = null,
    val listeningTcpPorts: Set<Int> = emptySet()
) {
    val canElevate: Boolean get() = isRoot == true || passwordlessSudo == true
    val bbrActive: Boolean? get() = congestionControl?.equals("bbr", ignoreCase = true)
    val deferredUpdates: Int
        get() = (phasedUpdates ?: 0) + (keptBackUpdates ?: 0)
}

enum class UpdateOverviewKind { CHECKING, FAILED, UNKNOWN, STALE, UP_TO_DATE, AVAILABLE }

/** The drawer distinguishes a live result from cached or unavailable evidence. */
data class UpdateOverview(
    val count: Int?,
    val installable: Int?,
    val deferred: Int?,
    val security: Int?,
    val downloadBytes: Long?,
    val checkedAt: Long?,
    val rebootRequired: Boolean?,
    val kind: UpdateOverviewKind
) {
    val canUpgrade: Boolean
        get() = count != null && count > 0 && (installable ?: 0) > 0

    companion object {
        fun from(
            state: MaintenanceState?,
            cached: UpdateCountSnapshot?,
            checking: Boolean,
            failed: Boolean,
            stale: Boolean
        ): UpdateOverview {
            val count = if ((stale || failed) && cached != null) cached.count
                else state?.updatesAvailable ?: cached?.count
            val trustedState = if (count != null && state?.updatesAvailable != null && state.updatesAvailable != count) null else state
            val kind = when {
                checking -> UpdateOverviewKind.CHECKING
                failed && count == null -> UpdateOverviewKind.FAILED
                count == null -> UpdateOverviewKind.UNKNOWN
                failed || stale || state?.updatesAvailable == null -> UpdateOverviewKind.STALE
                count == 0 -> UpdateOverviewKind.UP_TO_DATE
                else -> UpdateOverviewKind.AVAILABLE
            }
            return UpdateOverview(
                count = count,
                installable = trustedState?.installableUpdates ?: if (trustedState?.updatesAvailable == 0) 0 else null,
                deferred = trustedState?.takeIf { it.updateSimulationKnown }?.deferredUpdates,
                security = trustedState?.securityUpdates,
                downloadBytes = trustedState?.updateDownloadBytes,
                checkedAt = cached?.checkedAtEpochSeconds,
                rebootRequired = trustedState?.rebootRequired,
                kind = kind
            )
        }
    }
}

object MaintenanceProbe {
    // Read-only: reads os-release, package cache, sysctl, /proc, service
    // states and listening sockets. Writes nothing, installs nothing.
    // apt list uses the existing cache only; it never refreshes the cache.
    val command: String = """
        LC_ALL=C; export LC_ALL
        os_name=""
        if [ -r /etc/os-release ]; then
          os_name=${'$'}(sed -n 's/^PRETTY_NAME=//p' /etc/os-release | head -n 1 | tr -d '"')
        fi
        printf 'os=%s\n' "${'$'}os_name"
        if command -v apt-get >/dev/null 2>&1; then echo 'pkg=apt';
        elif command -v dnf >/dev/null 2>&1; then echo 'pkg=dnf';
        else echo 'pkg='; fi
        printf 'uid=%s\n' "${'$'}(id -u 2>/dev/null)"
        if sudo -n true 2>/dev/null; then echo 'sudo=1'; else echo 'sudo=0'; fi
        updates=""
        update_security=""
        update_download_bytes=""
        update_sim_known=0
        update_installable=""
        update_phased=""
        update_kept=""
        full_sim_known=0
        full_not_upgraded=""
        if command -v apt >/dev/null 2>&1; then
          # apt list reads the existing cache only. The suite in each
          # line (for example noble-security) is the evidence for the
          # security count; apt-cache show gives the candidate .deb
          # size. If any size is missing, the total stays unknown.
          update_raw=${'$'}(apt list --upgradable 2>/dev/null)
          update_code=${'$'}?
          update_lines=${'$'}(printf '%s\n' "${'$'}update_raw" | tail -n +2 | grep -E '^[A-Za-z0-9][A-Za-z0-9+._:-]*/[^ ]+ [^ ]+ [^ ]+')
          if [ "${'$'}update_code" -ne 0 ]; then
            updates=""
            update_lines=""
          elif [ -n "${'$'}update_lines" ]; then
            updates=${'$'}(printf '%s\n' "${'$'}update_lines" | grep -c .)
          else
            updates=0
          fi
          update_security=0
          update_download_bytes=0
          update_size_unknown=0
          printf '%s\n' "${'$'}update_lines" | while IFS= read -r update_line; do
            [ -n "${'$'}update_line" ] || continue
            update_first=${'$'}(printf '%s\n' "${'$'}update_line" | awk '{print ${'$'}1}')
            update_version=${'$'}(printf '%s\n' "${'$'}update_line" | awk '{print ${'$'}2}')
            update_name=${'$'}{update_first%%/*}
            update_suite=${'$'}{update_first#*/}
            if [ "${'$'}update_suite" = "${'$'}update_first" ]; then update_suite=""; fi
            case "${'$'}update_suite" in *security*) update_is_security=1;; *) update_is_security=0;; esac
            update_arch=${'$'}(printf '%s\n' "${'$'}update_line" | awk '{print ${'$'}3}')
            printf 'update_package=%s|%s|%s|%s|%s\n' "${'$'}update_name" "${'$'}update_suite" "${'$'}update_version" "${'$'}update_is_security" "${'$'}update_arch"
          done
          # A pipeline subshell cannot update the counters above, so
          # derive them in this shell from the same captured lines.
          update_security=${'$'}(printf '%s\n' "${'$'}update_lines" | awk '{split(${'$'}1,a,"/"); if (a[2] ~ /security/) c++} END {print c+0}')
          update_download_bytes=${'$'}(printf '%s\n' "${'$'}update_lines" | while IFS= read -r update_line; do
            [ -n "${'$'}update_line" ] || continue
            update_first=${'$'}(printf '%s\n' "${'$'}update_line" | awk '{print ${'$'}1}')
            update_version=${'$'}(printf '%s\n' "${'$'}update_line" | awk '{print ${'$'}2}')
            update_arch=${'$'}(printf '%s\n' "${'$'}update_line" | awk '{print ${'$'}3}')
            update_name=${'$'}{update_first%%/*}
            apt-cache show "${'$'}update_name:${'$'}update_arch=${'$'}update_version" 2>/dev/null | awk '/^Size: [0-9]+$/{print ${'$'}2; exit}'
          done | awk -v want="${'$'}updates" '{sum += ${'$'}1; count++} END {if (want != "" && count == want) print sum+0}')
          if [ -z "${'$'}update_download_bytes" ]; then update_size_unknown=1; fi
          if [ "${'$'}update_size_unknown" = 1 ]; then update_download_bytes=""; fi
          if [ -z "${'$'}updates" ]; then update_security=""; update_download_bytes=""; fi
          if [ -n "${'$'}updates" ] && [ "${'$'}updates" -gt 0 ] && command -v apt-get >/dev/null 2>&1; then
            # Simulation only (-s): apt itself says which pending
            # packages ordinary upgrade installs, which Ubuntu phased
            # rollout defers, and which are kept back for new
            # dependencies. Nothing is installed or written.
            update_sim=${'$'}(timeout 8 apt-get -s -o Debug::NoLocking=true upgrade 2>/dev/null)
            update_sim_code=${'$'}?
            if [ "${'$'}update_sim_code" -eq 0 ]; then
              update_sim_known=1
              deferred_lines=${'$'}(printf '%s\n' "${'$'}update_sim" | awk '
                /^The following upgrades have been deferred due to phasing:/ { section="phased"; next }
                /^The following packages have been kept back:/ { section="kept"; next }
                /^[^ ]/ { section="" }
                section != "" && /^  / {
                  for (i=1; i<=NF; i++) {
                    name=${'$'}i; sub(/:.*/, "", name); print name "|" section
                  }
                }')
              printf '%s\n' "${'$'}deferred_lines" | while IFS='|' read -r deferred_name deferred_kind; do
                [ -n "${'$'}deferred_name" ] || continue
                printf 'update_deferred=%s|%s\n' "${'$'}deferred_name" "${'$'}deferred_kind"
              done
              update_phased=${'$'}(printf '%s\n' "${'$'}deferred_lines" | awk -F'|' '${'$'}2 == "phased" { c++ } END { print c+0 }')
              update_kept=${'$'}(printf '%s\n' "${'$'}deferred_lines" | awk -F'|' '${'$'}2 == "kept" { c++ } END { print c+0 }')
              update_installable=${'$'}(printf '%s\n' "${'$'}update_sim" | sed -n 's/^\([0-9][0-9]*\) upgraded,.*/\1/p' | head -n 1)
              full_sim=${'$'}(timeout 8 apt-get -s -o Debug::NoLocking=true full-upgrade 2>/dev/null)
              full_sim_code=${'$'}?
              if [ "${'$'}full_sim_code" -eq 0 ]; then
                full_sim_known=1
                full_lines=${'$'}(printf '%s\n' "${'$'}full_sim" | awk '
                  /^The following NEW packages will be installed:/ { section="new"; next }
                  /^The following packages will be upgraded:/ { section="upgraded"; next }
                  /^The following packages will be REMOVED:/ { section="removed"; next }
                  /^The following packages will be DOWNGRADED:/ { section="downgraded"; next }
                  /^[^ ]/ { section="" }
                  section != "" && /^  / {
                    for (i=1; i<=NF; i++) {
                      name=${'$'}i; sub(/:.*/, "", name); print section "|" name
                    }
                  }')
                printf '%s\n' "${'$'}full_lines" | while IFS='|' read -r full_kind full_name; do
                  [ -n "${'$'}full_name" ] || continue
                  case "${'$'}full_kind" in
                    new) printf 'full_new_package=%s\n' "${'$'}full_name";;
                    upgraded) printf 'full_upgraded_package=%s\n' "${'$'}full_name";;
                    removed) printf 'full_removed_package=%s\n' "${'$'}full_name";;
                    downgraded) printf 'full_downgraded_package=%s\n' "${'$'}full_name";;
                  esac
                done
                full_not_upgraded=${'$'}(printf '%s\n' "${'$'}full_sim" | sed -n 's/^[0-9][0-9]* upgraded, [0-9][0-9]* newly installed, [0-9][0-9]* to remove and \([0-9][0-9]*\) not upgraded.*/\1/p' | head -n 1)
              fi
            fi
          fi
        elif [ -x /usr/lib/update-notifier/apt-check ]; then
          updates=${'$'}(/usr/lib/update-notifier/apt-check 2>&1 | cut -d';' -f1)
        elif command -v dnf >/dev/null 2>&1; then
          update_raw=${'$'}(dnf -q --cacheonly check-update 2>/dev/null)
          update_code=${'$'}?
          update_lines=${'$'}(printf '%s\n' "${'$'}update_raw" | awk '/^Obsoleting Packages/{exit} NF >= 3 && ${'$'}1 ~ /^[A-Za-z0-9]/ {name=${'$'}1; sub(/\.(x86_64|aarch64|noarch|i686)$/,"",name); print name "|" ${'$'}3 "|" ${'$'}2 "||"}')
          # dnf check-update exits 100 when updates exist, 0 when
          # none, and 1 on error; an error must stay unknown.
          if [ "${'$'}update_code" -ne 0 ] && [ "${'$'}update_code" -ne 100 ]; then
            updates=""
          elif [ -n "${'$'}update_lines" ]; then
            updates=${'$'}(printf '%s\n' "${'$'}update_lines" | grep -c .)
            printf '%s\n' "${'$'}update_lines" | sed 's/^/update_package=/'
          else
            updates=0
          fi
        fi
        printf 'updates=%s\n' "${'$'}updates"
        printf 'update_security=%s\n' "${'$'}update_security"
        printf 'update_download_bytes=%s\n' "${'$'}update_download_bytes"
        printf 'update_sim_known=%s\n' "${'$'}update_sim_known"
        printf 'update_installable=%s\n' "${'$'}update_installable"
        printf 'update_phased=%s\n' "${'$'}update_phased"
        printf 'update_kept=%s\n' "${'$'}update_kept"
        printf 'full_sim_known=%s\n' "${'$'}full_sim_known"
        printf 'full_not_upgraded=%s\n' "${'$'}full_not_upgraded"
        update_cache_epoch=""
        for cache_file in /var/cache/apt/pkgcache.bin /var/lib/apt/lists; do
          if [ -e "${'$'}cache_file" ]; then
            cache_epoch=${'$'}(stat -c %Y "${'$'}cache_file" 2>/dev/null)
            if [ -n "${'$'}cache_epoch" ] && { [ -z "${'$'}update_cache_epoch" ] || [ "${'$'}cache_epoch" -gt "${'$'}update_cache_epoch" ]; }; then update_cache_epoch=${'$'}cache_epoch; fi
          fi
        done
        printf 'update_cache_epoch=%s\n' "${'$'}update_cache_epoch"
        failed_raw=${'$'}(systemctl --failed --no-legend --plain 2>/dev/null)
        if [ ${'$'}? -eq 0 ]; then
          printf 'failed_services=%s\n' "${'$'}(printf '%s\n' "${'$'}failed_raw" | awk '${'$'}1 ~ /\.service$/ {c++} END {print c+0}')"
        else
          echo 'failed_services='
        fi
        tunnel_units=0
        active_tunnel_units=0
        tunnel_checked=0
        if systemctl list-unit-files >/dev/null 2>&1; then tunnel_checked=1; fi
        for unit in hysteria-server cloudflared tailscaled zerotier-one; do
          if systemctl cat "${'$'}unit" >/dev/null 2>&1; then
            tunnel_units=${'$'}((tunnel_units + 1))
            if systemctl is-active --quiet "${'$'}unit" 2>/dev/null; then active_tunnel_units=${'$'}((active_tunnel_units + 1)); fi
          fi
        done
        if [ -f /etc/wireguard/mrmwg0.conf ]; then
          tunnel_units=${'$'}((tunnel_units + 1))
          if systemctl is-active --quiet wg-quick@mrmwg0 2>/dev/null; then active_tunnel_units=${'$'}((active_tunnel_units + 1)); fi
        fi
        if [ -f /etc/amneziawg/mrmag0.conf ] || [ -f /etc/wireguard/mrmag0.conf ]; then
          tunnel_units=${'$'}((tunnel_units + 1))
          if systemctl is-active --quiet awg-quick@mrmag0 2>/dev/null; then active_tunnel_units=${'$'}((active_tunnel_units + 1)); fi
        fi
        for f in /etc/systemd/system/mrm-tunnel-*.service; do
          [ -e "${'$'}f" ] || continue
          unit=${'$'}(basename "${'$'}f" .service)
          tunnel_units=${'$'}((tunnel_units + 1))
          if systemctl is-active --quiet "${'$'}unit" 2>/dev/null; then active_tunnel_units=${'$'}((active_tunnel_units + 1)); fi
        done
        if [ "${'$'}tunnel_checked" = 1 ]; then
          printf 'tunnel_units=%s\n' "${'$'}tunnel_units"
          printf 'active_tunnel_units=%s\n' "${'$'}active_tunnel_units"
        else
          echo 'tunnel_units='
          echo 'active_tunnel_units='
        fi
        backup_epoch=""
        backup_checked=1
        for bdir in /var/backups/mrm /var/lib/pasarguard/backups; do
          [ -d "${'$'}bdir" ] || continue
          found_raw=${'$'}(find "${'$'}bdir" -maxdepth 1 -type f \( -name 'mrm-backup-*.tar.gz' -o -name 'mrm-backup-*.tar.gz.enc' \) ! -name 'mrm-backup-prerestore-*' ! -name 'mrm-backup-upload-*' -printf '%T@\n' 2>/dev/null)
          find_code=${'$'}?
          found=${'$'}(printf '%s\n' "${'$'}found_raw" | sort -n | tail -n 1 | cut -d. -f1)
          if [ "${'$'}find_code" -ne 0 ]; then backup_checked=0; fi
          if [ -n "${'$'}found" ] && { [ -z "${'$'}backup_epoch" ] || [ "${'$'}found" -gt "${'$'}backup_epoch" ]; }; then backup_epoch=${'$'}found; fi
        done
        printf 'backup_epoch=%s\n' "${'$'}backup_epoch"
        printf 'backup_checked=%s\n' "${'$'}backup_checked"
        if [ -f /var/run/reboot-required ]; then echo 'reboot=1';
        elif command -v needs-restarting >/dev/null 2>&1; then
          needs-restarting -r >/dev/null 2>&1; reboot_code=${'$'}?
          if [ "${'$'}reboot_code" -eq 1 ]; then echo 'reboot=1';
          elif [ "${'$'}reboot_code" -eq 0 ]; then echo 'reboot=0';
          else echo 'reboot='; fi
        elif [ -d /run/systemd/system ] && command -v apt >/dev/null 2>&1; then echo 'reboot=0';
        else echo 'reboot='; fi
        printf 'cc=%s\n' "${'$'}(sysctl -n net.ipv4.tcp_congestion_control 2>/dev/null)"
        printf 'qdisc=%s\n' "${'$'}(sysctl -n net.core.default_qdisc 2>/dev/null)"
        cc_available=${'$'}(sysctl -n net.ipv4.tcp_available_congestion_control 2>/dev/null)
        bbr_available=""
        if printf '%s\n' "${'$'}cc_available" | grep -qw bbr; then bbr_available=1
        elif command -v modprobe >/dev/null 2>&1; then
          if modprobe -n -v tcp_bbr >/dev/null 2>&1; then bbr_available=1; else bbr_available=0; fi
        elif [ -n "${'$'}cc_available" ]; then bbr_available=0; fi
        printf 'bbr_available=%s\n' "${'$'}bbr_available"
        if [ -f /etc/sysctl.d/99-mrm-bbr.conf ] && [ ! -L /etc/sysctl.d/99-mrm-bbr.conf ]; then echo 'mrm_bbr=1'; else echo 'mrm_bbr=0'; fi
        if [ -f /etc/sysctl.d/99-mrm-bbr.conf.mrm-backup ] && [ ! -L /etc/sysctl.d/99-mrm-bbr.conf.mrm-backup ]; then echo 'mrm_bbr_backup=1'; else echo 'mrm_bbr_backup=0'; fi
        if [ -L /etc/sysctl.d/99-mrm-bbr.conf ] || [ -L /etc/sysctl.d/99-mrm-bbr.conf.mrm-backup ] || [ -L /etc/sysctl.d ]; then echo 'mrm_bbr_unsafe=1'; else echo 'mrm_bbr_unsafe=0'; fi
        printf 'swap_kb=%s\n' "${'$'}(awk '/^SwapTotal:/{print ${'$'}2}' /proc/meminfo 2>/dev/null)"
        df -Pk / 2>/dev/null | awk 'NR==2{printf "disk_free_kb=%s\n", ${'$'}4}'
        if command -v fail2ban-client >/dev/null 2>&1; then echo 'f2b_installed=1'; else echo 'f2b_installed=0'; fi
        if systemctl is-active --quiet fail2ban 2>/dev/null; then echo 'f2b_active=1'; else echo 'f2b_active=0'; fi
        if command -v ufw >/dev/null 2>&1; then echo 'ufw_installed=1'; else echo 'ufw_installed=0'; fi
        ufw_status=${'$'}((ufw status 2>/dev/null || sudo -n ufw status 2>/dev/null) | head -n 1)
        case "${'$'}ufw_status" in "Status: active"*) echo 'ufw_active=1';; *) echo 'ufw_active=0';; esac
        if [ -f /etc/ssh/sshd_config.d/00-mrm-hardening.conf ] || [ -f /etc/ssh/sshd_config.d/99-mrm-hardening.conf ]; then echo 'mrm_ssh=1'; else echo 'mrm_ssh=0'; fi
        if systemctl is-enabled --quiet apt-daily-upgrade.timer 2>/dev/null || systemctl is-enabled --quiet dnf-automatic.timer 2>/dev/null; then echo 'unattended=1'; else echo 'unattended=0'; fi
        time_available=""
        ntp_enabled=""
        ntp_sync=""
        if command -v timedatectl >/dev/null 2>&1; then
          ntp_enabled=${'$'}(timedatectl show -p NTP --value 2>/dev/null)
          ntp_sync=${'$'}(timedatectl show -p NTPSynchronized --value 2>/dev/null)
          if [ -z "${'$'}ntp_enabled" ] || [ -z "${'$'}ntp_sync" ]; then
            time_status=${'$'}(timedatectl status 2>/dev/null)
            if [ -z "${'$'}ntp_enabled" ]; then
              if printf '%s\n' "${'$'}time_status" | grep -Eq '^[[:space:]]*(NTP service:[[:space:]]*active|NTP enabled:[[:space:]]*yes)'; then ntp_enabled=yes
              elif printf '%s\n' "${'$'}time_status" | grep -Eq '^[[:space:]]*(NTP service:[[:space:]]*inactive|NTP enabled:[[:space:]]*no)'; then ntp_enabled=no; fi
            fi
            if [ -z "${'$'}ntp_sync" ]; then
              if printf '%s\n' "${'$'}time_status" | grep -Eq '^[[:space:]]*System clock synchronized:[[:space:]]*yes'; then ntp_sync=yes
              elif printf '%s\n' "${'$'}time_status" | grep -Eq '^[[:space:]]*System clock synchronized:[[:space:]]*no'; then ntp_sync=no; fi
            fi
          fi
          if [ -n "${'$'}ntp_enabled" ] || [ -n "${'$'}ntp_sync" ]; then time_available=1; fi
        fi
        if [ -z "${'$'}time_available" ]; then
          for time_unit in chronyd.service chrony.service systemd-timesyncd.service ntp.service ntpd.service openntpd.service; do
            if systemctl cat "${'$'}time_unit" >/dev/null 2>&1; then
              time_available=1
              if systemctl is-enabled --quiet "${'$'}time_unit" 2>/dev/null; then ntp_enabled=yes; else ntp_enabled=no; fi
              break
            fi
          done
          if [ -z "${'$'}time_available" ]; then
            if ! command -v timedatectl >/dev/null 2>&1 && ! command -v systemctl >/dev/null 2>&1; then time_available=0
            elif systemctl list-unit-files >/dev/null 2>&1; then time_available=0; fi
          fi
        fi
        if { [ -z "${'$'}ntp_sync" ] || [ "${'$'}ntp_sync" = no ]; } && command -v chronyc >/dev/null 2>&1; then
          tracking=${'$'}(chronyc tracking 2>/dev/null)
          if [ -n "${'$'}tracking" ]; then
            ref=${'$'}(printf '%s\n' "${'$'}tracking" | sed -n 's/^Reference ID[[:space:]]*:[[:space:]]*\([^ ]*\).*/\1/p' | head -n 1)
            stratum=${'$'}(printf '%s\n' "${'$'}tracking" | sed -n 's/^Stratum[[:space:]]*:[[:space:]]*\([0-9][0-9]*\).*/\1/p' | head -n 1)
            if printf '%s\n' "${'$'}tracking" | grep -Eq '^Leap status[[:space:]]*:[[:space:]]*(Normal|Insert second|Delete second)' && [ -n "${'$'}ref" ] && [ "${'$'}ref" != '00000000' ] && [ -n "${'$'}stratum" ] && [ "${'$'}stratum" -gt 0 ] && [ "${'$'}stratum" -lt 16 ]; then ntp_sync=yes
            elif [ -z "${'$'}ntp_sync" ]; then ntp_sync=no; fi
          fi
        fi
        case "${'$'}ntp_enabled" in yes|true|1) ntp_enabled=1;; no|false|0) ntp_enabled=0;; *) ntp_enabled="";; esac
        printf 'ntp=%s\n' "${'$'}ntp_sync"
        printf 'ntp_enabled=%s\n' "${'$'}ntp_enabled"
        printf 'time_available=%s\n' "${'$'}time_available"
        printf 'tz=%s\n' "${'$'}(timedatectl show -p Timezone --value 2>/dev/null)"
        printf 'server_epoch=%s\n' "${'$'}(date +%s 2>/dev/null)"
        printf 'journal=%s\n' "${'$'}(journalctl --disk-usage 2>/dev/null | sed -n 's/.*take up \(.*\) in.*/\1/p')"
        if [ -f /etc/systemd/journald.conf.d/99-mrm.conf ]; then echo 'mrm_journal=1'; else echo 'mrm_journal=0'; fi
        printf 'docker=%s\n' "${'$'}(docker --version 2>/dev/null | head -n 1)"
        apt_mirror=""
        apt_mirror_count=""
        apt_mirror_backup=""
        apt_mirror_backup_epoch=""
        if command -v apt-get >/dev/null 2>&1; then
          mirror_uris=${'$'}({ grep -hE '^[[:space:]]*deb(-src)?[[:space:]]' /etc/apt/sources.list /etc/apt/sources.list.d/*.list 2>/dev/null | sed -E 's/^[[:space:]]*deb(-src)?[[:space:]]+(\[[^]]*\][[:space:]]+)?([^[:space:]]+).*/\3/'; grep -hiE '^[[:space:]]*URIs:' /etc/apt/sources.list.d/*.sources 2>/dev/null | sed -E 's/^[[:space:]]*[Uu][Rr][Ii]s:[[:space:]]*//' | tr ' ' '\n'; } | grep -E '^(https?|ftp)://' | sed 's:/*${'$'}::' | awk '!seen[${'$'}0]++')
          apt_mirror_count=${'$'}(printf '%s\n' "${'$'}mirror_uris" | grep -c .)
          # Third-party repos (Docker, NodeSource, PPAs, ...) are not the
          # distro archive; showing them as «میرور فعلی apt» was wrong.
          archive_uris=${'$'}(printf '%s\n' "${'$'}mirror_uris" | grep -viE '(docker|nodesource|microsoft|launchpad|github|hashicorp|elastic|grafana|mongodb|postgresql|yarnpkg|kubernetes|google|redis|spotify|ppa\.)')
          apt_mirror=${'$'}(printf '%s\n' "${'$'}archive_uris" | grep -E '/(ubuntu|debian)(/|${'$'})' | grep -v security | head -n 1)
          if [ -z "${'$'}apt_mirror" ]; then apt_mirror=${'$'}(printf '%s\n' "${'$'}archive_uris" | grep -v security | head -n 1); fi
          if [ -d /var/backups/mrm/apt-mirror-latest ]; then
            apt_mirror_backup=1
            apt_mirror_backup_epoch=${'$'}(stat -c %Y /var/backups/mrm/apt-mirror-latest 2>/dev/null)
          else apt_mirror_backup=0; fi
        fi
        printf 'apt_mirror=%s\n' "${'$'}apt_mirror"
        printf 'apt_mirror_count=%s\n' "${'$'}apt_mirror_count"
        printf 'apt_mirror_backup=%s\n' "${'$'}apt_mirror_backup"
        printf 'apt_mirror_backup_epoch=%s\n' "${'$'}apt_mirror_backup_epoch"
        ayeneh_path=${'$'}(command -v ayeneh-cli 2>/dev/null)
        if [ -n "${'$'}ayeneh_path" ]; then echo 'ayeneh_installed=1'; else echo 'ayeneh_installed=0'; fi
        printf 'ayeneh_path=%s\n' "${'$'}ayeneh_path"
        if command -v cargo >/dev/null 2>&1 || [ -x /root/.cargo/bin/cargo ] || [ -x "${'$'}HOME/.cargo/bin/cargo" ]; then echo 'cargo_available=1'; else echo 'cargo_available=0'; fi
        if command -v git >/dev/null 2>&1; then echo 'git_available=1'; else echo 'git_available=0'; fi
        printf 'ports=%s\n' "${'$'}(ss -tlnH 2>/dev/null | awk '{print ${'$'}4}' | sed 's/.*://' | sort -un | tr '\n' ',')"
    """.trimIndent()

    fun parse(output: String): MaintenanceState {
        val values = linkedMapOf<String, String>()
        val packages = linkedMapOf<String, PendingUpdate>()
        val deferred = linkedMapOf<String, UpdateDisposition>()
        val fullNew = linkedSetOf<String>()
        val fullUpgraded = linkedSetOf<String>()
        val fullRemoved = linkedSetOf<String>()
        val fullDowngraded = linkedSetOf<String>()
        val packageName = Regex("[A-Za-z0-9][A-Za-z0-9+._:-]*")
        output.lineSequence().forEach { line ->
            val sep = line.indexOf('=')
            if (sep <= 0) return@forEach
            val key = line.substring(0, sep).trim()
            val value = line.substring(sep + 1).trim()
            if (key == "update_package") {
                val fields = value.split("|")
                val name = fields.getOrNull(0)?.trim().orEmpty()
                // Package names are display data from the server; keep
                // only the package-manager charset and bound the list.
                if (name.matches(packageName) && packages.size < 500) {
                    packages.putIfAbsent(
                        name + "|" + fields.getOrNull(1).orEmpty() + "|" +
                            fields.getOrNull(2).orEmpty() + "|" +
                            fields.getOrNull(4).orEmpty(),
                        PendingUpdate(
                            name = name,
                            suite = fields.getOrNull(1)?.trim()?.take(80)
                                ?.takeIf { it.isNotBlank() },
                            candidateVersion = fields.getOrNull(2)?.trim()?.take(80)
                                ?.takeIf { it.isNotBlank() },
                            security = when (fields.getOrNull(3)?.trim()) {
                                "1" -> true
                                "0" -> false
                                else -> null
                            },
                            architecture = fields.getOrNull(4)?.trim()?.take(32)
                                ?.takeIf { it.isNotBlank() }
                        )
                    )
                }
            } else if (key == "update_deferred") {
                val fields = value.split("|")
                val name = fields.getOrNull(0)?.trim().orEmpty()
                val disposition = when (fields.getOrNull(1)?.trim()) {
                    "phased" -> UpdateDisposition.PHASED
                    "kept" -> UpdateDisposition.KEPT_BACK
                    else -> null
                }
                if (disposition != null && name.matches(packageName) &&
                    deferred.size < 500
                ) {
                    // Phased is the more specific explanation if apt
                    // ever reports a name in both sections.
                    if (deferred[name] != UpdateDisposition.PHASED) {
                        deferred[name] = disposition
                    }
                }
            } else if (key in setOf(
                    "full_new_package", "full_upgraded_package",
                    "full_removed_package", "full_downgraded_package"
                )
            ) {
                val name = value.trim()
                if (name.matches(packageName)) {
                    val target = when (key) {
                        "full_new_package" -> fullNew
                        "full_upgraded_package" -> fullUpgraded
                        "full_removed_package" -> fullRemoved
                        else -> fullDowngraded
                    }
                    if (target.size < 500) target += name
                }
            } else {
                values[key] = value
            }
        }
        fun bool(key: String) = when (values[key]) { "1" -> true; "0" -> false; else -> null }
        val updatesAvailable = values["updates"]?.trim()?.toIntOrNull()
            ?.takeIf { it >= 0 }
            ?: packages.size.takeIf { it in 1 until 500 }
        val simulationKnown = values["update_sim_known"] == "1"
        fun boundedCount(key: String): Int? =
            values[key]?.trim()?.toIntOrNull()?.takeIf {
                it >= 0 && (updatesAvailable == null || it <= updatesAvailable)
            }
        val installableCount = if (simulationKnown) {
            boundedCount("update_installable")
        } else null
        val resolvedPackages = packages.values.map { update ->
            update.copy(
                disposition = deferred[update.name]
                    ?: if (installableCount != null) {
                        UpdateDisposition.INSTALLABLE
                    } else UpdateDisposition.UNKNOWN
            )
        }
        return MaintenanceState(
            osName = values["os"]?.takeIf { it.isNotBlank() },
            packageManager = values["pkg"]?.takeIf { it.isNotBlank() },
            isRoot = values["uid"]?.toIntOrNull()?.let { it == 0 },
            passwordlessSudo = bool("sudo"),
            updatesAvailable = updatesAvailable,
            updatePackages = resolvedPackages,
            securityUpdates = values["update_security"]?.trim()?.toIntOrNull()
                ?.takeIf { it >= 0 && (updatesAvailable == null || it <= updatesAvailable) },
            updateDownloadBytes = values["update_download_bytes"]?.trim()?.toLongOrNull()
                ?.takeIf { it >= 0 },
            updateSimulationKnown = simulationKnown,
            installableUpdates = installableCount,
            phasedUpdates = if (simulationKnown) {
                boundedCount("update_phased")
                    ?: deferred.values.count { it == UpdateDisposition.PHASED }
            } else null,
            keptBackUpdates = if (simulationKnown) {
                boundedCount("update_kept")
                    ?: deferred.values.count { it == UpdateDisposition.KEPT_BACK }
            } else null,
            fullUpgradeSimulationKnown = values["full_sim_known"] == "1",
            fullUpgradeNewPackages = fullNew.toList(),
            fullUpgradeUpgradedPackages = fullUpgraded.toList(),
            fullUpgradeRemovedPackages = fullRemoved.toList(),
            fullUpgradeDowngradedPackages = fullDowngraded.toList(),
            fullUpgradeNotUpgraded = values["full_not_upgraded"]?.trim()
                ?.toIntOrNull()?.takeIf { it >= 0 },
            updateCacheEpochSeconds = values["update_cache_epoch"]?.trim()?.toLongOrNull()
                ?.takeIf { it > 0 },
            failedServiceCount = values["failed_services"]?.trim()?.toIntOrNull()
                ?.takeIf { it >= 0 },
            tunnelUnitCount = values["tunnel_units"]?.trim()?.toIntOrNull()
                ?.takeIf { it >= 0 },
            activeTunnelUnitCount = values["active_tunnel_units"]?.trim()?.toIntOrNull()
                ?.takeIf { active ->
                    active >= 0 && (values["tunnel_units"]?.trim()?.toIntOrNull()
                        ?.let { active <= it } ?: false)
                },
            newestBackupEpochSeconds = values["backup_epoch"]?.trim()?.toLongOrNull()
                ?.takeIf { it > 0 },
            backupChecked = values["backup_checked"] == "1",
            rebootRequired = bool("reboot"),
            congestionControl = values["cc"]?.takeIf { it.matches(Regex("[A-Za-z0-9_.-]{1,64}")) },
            defaultQdisc = values["qdisc"]?.takeIf { it.matches(Regex("[A-Za-z0-9_.-]{1,64}")) },
            bbrAvailable = bool("bbr_available"),
            mrmBbrApplied = bool("mrm_bbr"),
            bbrBackupPresent = bool("mrm_bbr_backup"),
            bbrConfigUnsafe = bool("mrm_bbr_unsafe"),
            swapTotalKb = values["swap_kb"]?.toLongOrNull()?.takeIf { it >= 0 },
            diskFreeKb = values["disk_free_kb"]?.toLongOrNull()?.takeIf { it >= 0 },
            fail2banInstalled = bool("f2b_installed"),
            fail2banActive = bool("f2b_active"),
            ufwInstalled = bool("ufw_installed"),
            ufwActive = bool("ufw_active"),
            mrmSshHardening = bool("mrm_ssh"),
            unattendedActive = bool("unattended"),
            timeSyncActive = when (values["ntp"]?.trim()?.lowercase()) {
                "yes", "true", "1" -> true; "no", "false", "0" -> false; else -> null
            },
            ntpEnabled = bool("ntp_enabled"),
            timeSyncAvailable = bool("time_available"),
            timezone = values["tz"]?.takeIf { it.isNotBlank() },
            serverClockEpochSeconds = values["server_epoch"]?.trim()?.toLongOrNull()
                ?.takeIf { it > 0 && it < 4_102_444_800L },
            journalUsage = values["journal"]?.takeIf { it.isNotBlank() },
            mrmJournalLimit = bool("mrm_journal"),
            dockerVersion = values["docker"]?.takeIf { it.isNotBlank() },
            aptMirror = values["apt_mirror"]?.trim()?.take(300)?.takeIf {
                it.matches(Regex("(https?|ftp)://[^\\s|]+"))
            },
            aptMirrorCount = values["apt_mirror_count"]?.trim()?.toIntOrNull()
                ?.takeIf { it >= 0 },
            aptMirrorBackup = bool("apt_mirror_backup"),
            aptMirrorBackupEpochSeconds = values["apt_mirror_backup_epoch"]
                ?.trim()?.toLongOrNull()?.takeIf { it > 0 },
            ayenehInstalled = bool("ayeneh_installed"),
            ayenehPath = values["ayeneh_path"]?.trim()?.take(300)?.takeIf {
                it.matches(Regex("/[^\\s|]+"))
            },
            cargoAvailable = bool("cargo_available"),
            gitAvailable = bool("git_available"),
            listeningTcpPorts = values["ports"].orEmpty().split(',')
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..65535 }.toSet()
        )
    }
}

object MaintenanceRun {
    // /tmp so a sudo (non-root) SSH user can still launch and poll; the
    // script self-elevates with sudo -n before touching the system.
    fun logPath(task: MaintenanceTask) = "/tmp/.mrm-maint-${task.id}.log"
    fun statusPath(task: MaintenanceTask) = "/tmp/.mrm-maint-${task.id}.status"
    private fun scriptPath(task: MaintenanceTask) = "/tmp/.mrm-maint-${task.id}.sh"

    // Mirror bodies use § as the shell-dollar placeholder so the
    // Kotlin raw string needs no escaping on every shell variable.
    private fun shell(body: String): String =
        body.trimIndent().replace('§', '$')

    private val mirrorHelpers: String = shell("""
        mirror_uris() {
          { grep -hE '^[[:space:]]*deb(-src)?[[:space:]]' /etc/apt/sources.list /etc/apt/sources.list.d/*.list 2>/dev/null | sed -E 's/^[[:space:]]*deb(-src)?[[:space:]]+(\[[^]]*\][[:space:]]+)?([^[:space:]]+).*/\3/'
            grep -hiE '^[[:space:]]*URIs:' /etc/apt/sources.list.d/*.sources 2>/dev/null | sed -E 's/^[[:space:]]*[Uu][Rr][Ii]s:[[:space:]]*//' | tr ' ' '\n'
          } | grep -E '^(https?|ftp)://' | sed 's:/*§::' | awk '!seen[§0]++'
        }
        current_mirror() {
          uris=§(mirror_uris)
          picked=§(printf '%s\n' "§uris" | grep -E '/(ubuntu|debian)(/|§)' | grep -v security | head -n 1)
          if [ -z "§picked" ]; then picked=§(printf '%s\n' "§uris" | grep -v security | head -n 1); fi
          if [ -z "§picked" ]; then picked=§(printf '%s\n' "§uris" | head -n 1); fi
          printf '%s' "§picked"
        }
        snapshot_sources() {
          dest=§1
          mkdir -p "§dest/sources.list.d" || return 1
          if [ -f /etc/apt/sources.list ]; then cp -a /etc/apt/sources.list "§dest/sources.list" || return 1; fi
          cp -a /etc/apt/sources.list.d/. "§dest/sources.list.d/" 2>/dev/null || true
          return 0
        }
        restore_sources() {
          src=§1
          if [ -f "§src/sources.list" ]; then cp -a "§src/sources.list" /etc/apt/sources.list || return 1
          else rm -f /etc/apt/sources.list || return 1; fi
          mkdir -p /etc/apt/sources.list.d || return 1
          find /etc/apt/sources.list.d -mindepth 1 -maxdepth 1 -type f -delete || return 1
          cp -a "§src/sources.list.d/." /etc/apt/sources.list.d/ 2>/dev/null || true
          return 0
        }
        point_latest() {
          rm -f /var/backups/mrm/apt-mirror-latest || return 1
          ln -s "§1" /var/backups/mrm/apt-mirror-latest || return 1
        }
    """)

    private fun aptMirrorBody(): String = shell("""
        export LC_ALL=C
        export DEBIAN_FRONTEND=noninteractive
        command -v apt-get >/dev/null 2>&1 || { echo "[mrm] apt-get not found; nothing changed"; exit 13; }
        if [ -L /etc/apt/sources.list ] || [ -L /etc/apt/sources.list.d ]; then echo "[mrm] apt sources path is a symlink; refusing"; exit 14; fi
        if [ -e /var/backups/mrm/apt-mirror-latest ] && [ ! -L /var/backups/mrm/apt-mirror-latest ]; then echo "[mrm] mirror backup pointer is not a symlink; refusing"; exit 14; fi
        distro=""; codename=""
        if [ -r /etc/os-release ]; then
          distro=§(sed -n 's/^ID=//p' /etc/os-release | head -n 1 | tr -d '"')
          codename=§(sed -n 's/^VERSION_CODENAME=//p' /etc/os-release | head -n 1 | tr -d '"')
        fi
        case "§distro" in ubuntu|debian) ;; *) echo "[mrm] mirror switch supports Ubuntu/Debian only (found: §distro); nothing changed"; exit 14;; esac
        if ! command -v curl >/dev/null 2>&1 && ! command -v wget >/dev/null 2>&1; then echo "[mrm] curl/wget not found for speed test; nothing changed"; exit 13; fi
        @MIRROR_HELPERS@
        current=§(current_mirror)
        if [ -z "§current" ]; then echo "[mrm] current apt mirror not found; nothing changed"; exit 14; fi
        echo "[mrm] mirror current=§current distro=§distro codename=§codename"
        if [ "§distro" = ubuntu ]; then
          candidates="§current
        https://archive.ubuntu.com/ubuntu
        https://mirrors.edge.kernel.org/ubuntu
        https://mirror.init7.net/ubuntu
        https://ftp.halifax.rwth-aachen.de/ubuntu
        https://mirrors.tuna.tsinghua.edu.cn/ubuntu
        https://mirrors.aliyun.com/ubuntu
        https://mirror.yandex.ru/ubuntu
        https://ubuntu.mirror.constant.com
        https://mirrors.digitalocean.com/ubuntu
        https://ftp.uni-stuttgart.de/ubuntu"
        else
          candidates="§current
        https://deb.debian.org/debian
        https://ftp.debian.org/debian
        https://mirrors.edge.kernel.org/debian
        https://mirror.init7.net/debian
        https://ftp.halifax.rwth-aachen.de/debian
        https://mirrors.tuna.tsinghua.edu.cn/debian
        https://mirrors.aliyun.com/debian
        https://mirror.yandex.ru/debian
        https://mirrors.digitalocean.com/debian
        https://ftp.uni-stuttgart.de/debian"
        fi
        best=""; best_ms=""
        for mirror in §(printf '%s\n' "§candidates" | awk '!seen[§0]++'); do
          if [ -n "§codename" ]; then test_url="§mirror/dists/§codename/InRelease"; else test_url="§mirror/"; fi
          ms=""
          if command -v curl >/dev/null 2>&1; then
            seconds=§(curl -fsSL --connect-timeout 3 --max-time 10 -o /dev/null -w '%{time_total}' "§test_url" 2>/dev/null) && ms=§(awk -v t="§seconds" 'BEGIN { printf "%d", t * 1000 }')
          else
            start_ns=§(date +%s%N)
            if wget -q -T 10 -O /dev/null "§test_url" 2>/dev/null; then
              end_ns=§(date +%s%N); ms=§(( (end_ns - start_ns) / 1000000 ))
            fi
          fi
          if [ -n "§ms" ]; then
            echo "[mrm] mirror candidate §mirror §{ms}ms"
            if [ -z "§best_ms" ] || [ "§ms" -lt "§best_ms" ]; then best="§mirror"; best_ms="§ms"; fi
          else
            echo "[mrm] mirror candidate §mirror failed"
          fi
        done
        if [ -z "§best" ]; then echo "[mrm] no mirror answered; nothing changed"; exit 15; fi
        echo "[mrm] mirror best=§best §{best_ms}ms"
        if [ "§best" = "§current" ]; then echo "[mrm] mirror unchanged; current mirror is fastest"; exit 0; fi
        stamp=§(date +%Y%m%d%H%M%S)
        backup="/var/backups/mrm/apt-mirror-§stamp"
        if [ -e "§backup" ]; then backup="§backup-§§"; fi
        mkdir -p /var/backups/mrm || exit 12
        snapshot_sources "§backup" || { echo "[mrm] mirror backup failed; nothing changed"; exit 12; }
        printf 'from=%s\nto=%s\nepoch=%s\n' "§current" "§best" "§(date +%s)" > "§backup/mrm-mirror.txt" || exit 12
        echo "[mrm] mirror backup=§backup"
        old_esc=§(printf '%s' "§current" | sed 's/[.[\*^$#]/\\&/g')
        new_esc=§(printf '%s' "§best" | sed 's/[&#]/\\&/g')
        for f in /etc/apt/sources.list /etc/apt/sources.list.d/*.list /etc/apt/sources.list.d/*.sources; do
          [ -f "§f" ] && [ ! -L "§f" ] || continue
          sed -i -E "/^[[:space:]]*(deb(-src)?[[:space:]]|[Uu][Rr][Ii]s:)/ s#§old_esc/*#§new_esc#g" "§f" || { echo "[mrm] mirror edit failed; rolling back"; restore_sources "§backup"; exit 12; }
        done
        if ! grep -Rqs "§best" /etc/apt/sources.list /etc/apt/sources.list.d 2>/dev/null; then
          echo "[mrm] mirror switch did not apply; rolling back"
          restore_sources "§backup" || true
          exit 12
        fi
        echo "[mrm] mirror switched from=§current to=§best; verifying with apt-get update"
        if ! apt-get update; then
          echo "[mrm] apt-get update failed on new mirror; rolling back to previous sources"
          restore_sources "§backup" || { echo "[mrm] mirror rollback failed; backup is at §backup"; exit 16; }
          apt-get update || true
          echo "[mrm] mirror rollback done"
          exit 16
        fi
        point_latest "§backup" || { echo "[mrm] mirror switched but backup pointer failed; backup is at §backup"; exit 12; }
        echo "[mrm] mirror done current=§best backup=§backup"
    """).replace("@MIRROR_HELPERS@", mirrorHelpers)

    private fun aptMirrorRestoreBody(): String = shell("""
        export LC_ALL=C
        export DEBIAN_FRONTEND=noninteractive
        command -v apt-get >/dev/null 2>&1 || { echo "[mrm] apt-get not found; nothing changed"; exit 13; }
        latest=/var/backups/mrm/apt-mirror-latest
        if [ ! -L "§latest" ]; then echo "[mrm] no mirror backup pointer; nothing changed"; exit 14; fi
        target=§(readlink -f "§latest" 2>/dev/null)
        case "§target" in /var/backups/mrm/apt-mirror-*) ;; *) echo "[mrm] mirror backup target is outside the backup directory; refusing"; exit 14;; esac
        if [ ! -d "§target/sources.list.d" ]; then echo "[mrm] mirror backup is incomplete; nothing changed"; exit 14; fi
        @MIRROR_HELPERS@
        stamp=§(date +%Y%m%d%H%M%S)
        snapshot="/var/backups/mrm/apt-mirror-before-restore-§stamp"
        if [ -e "§snapshot" ]; then snapshot="§snapshot-§§"; fi
        snapshot_sources "§snapshot" || { echo "[mrm] snapshot before restore failed; nothing changed"; exit 12; }
        printf 'before-restore-of=%s\nepoch=%s\n' "§target" "§(date +%s)" > "§snapshot/mrm-mirror.txt" || exit 12
        echo "[mrm] mirror restore from=§target snapshot=§snapshot"
        restore_sources "§target" || { echo "[mrm] mirror restore failed; rolling back"; restore_sources "§snapshot" || true; exit 12; }
        if ! apt-get update; then
          echo "[mrm] apt-get update failed after restore; rolling back"
          restore_sources "§snapshot" || { echo "[mrm] restore rollback failed; snapshot is at §snapshot"; exit 16; }
          apt-get update || true
          echo "[mrm] mirror rollback done"
          exit 16
        fi
        point_latest "§snapshot" || { echo "[mrm] mirror restored but backup pointer failed; snapshot is at §snapshot"; exit 12; }
        current=§(current_mirror)
        echo "[mrm] mirror restored current=§current backup=§snapshot"
    """).replace("@MIRROR_HELPERS@", mirrorHelpers)

    private fun ayenehBody(): String = shell("""
        export LC_ALL=C
        data_dir=""
        for d in /usr/local/share/ayeneh/data /opt/ayeneh/data "§HOME/.local/share/ayeneh/data"; do
          if [ -f "§d/pypi.json" ] && [ -f "§d/npm.json" ] && [ -f "§d/gradle.json" ]; then data_dir="§d"; break; fi
        done
        if command -v ayeneh-cli >/dev/null 2>&1; then
          echo "[mrm] ayeneh already installed at §(command -v ayeneh-cli)"
        else
          if [ -e /usr/local/bin/ayeneh-cli ]; then echo "[mrm] /usr/local/bin/ayeneh-cli exists but is not on PATH; refusing to overwrite"; exit 14; fi
          cargo_bin=§(command -v cargo 2>/dev/null)
          if [ -z "§cargo_bin" ] && [ -x /root/.cargo/bin/cargo ]; then cargo_bin=/root/.cargo/bin/cargo; fi
          if [ -z "§cargo_bin" ] && [ -x "§HOME/.cargo/bin/cargo" ]; then cargo_bin="§HOME/.cargo/bin/cargo"; fi
          if [ -z "§cargo_bin" ] || ! command -v git >/dev/null 2>&1; then
            echo "[mrm] ayeneh not installed and git/Cargo missing; release binary has no checksum, refusing unsafe install"
            exit 17
          fi
          work=§(mktemp -d /tmp/mrm-ayeneh.XXXXXX) || exit 12
          echo "[mrm] ayeneh building from pinned source ${InstallerSources.AYENEH_REF}"
          if ! git clone --filter=blob:none ${InstallerSources.AYENEH_REPO} "§work/src"; then rm -rf "§work"; echo "[mrm] ayeneh clone failed"; exit 11; fi
          if ! git -C "§work/src" fetch --depth 1 origin ${InstallerSources.AYENEH_REF} || ! git -C "§work/src" checkout --detach ${InstallerSources.AYENEH_REF}; then
            rm -rf "§work"; echo "[mrm] ayeneh pinned checkout failed"; exit 11
          fi
          head=§(git -C "§work/src" rev-parse HEAD 2>/dev/null)
          if [ "§head" != "${InstallerSources.AYENEH_REF}" ]; then rm -rf "§work"; echo "[mrm] ayeneh source revision mismatch; refusing"; exit 14; fi
          if ! (cd "§work/src" && "§cargo_bin" build --release --locked -p ayeneh-cli); then
            rm -rf "§work"; echo "[mrm] ayeneh build failed"; exit 12
          fi
          mkdir -p /usr/local/lib/ayeneh /usr/local/share/ayeneh/data || { rm -rf "§work"; exit 12; }
          install -m 0755 "§work/src/target/release/ayeneh-cli" /usr/local/lib/ayeneh/ayeneh-cli || { rm -rf "§work"; exit 12; }
          install -m 0644 "§work/src/data/pypi.json" "§work/src/data/npm.json" "§work/src/data/gradle.json" /usr/local/share/ayeneh/data/ || { rm -rf "§work"; exit 12; }
          printf '%s\n' '#!/bin/sh' '# mrm-ayeneh-wrapper' 'AYN_DATA_DIR=§{AYN_DATA_DIR:-/usr/local/share/ayeneh/data}' 'export AYN_DATA_DIR' 'exec /usr/local/lib/ayeneh/ayeneh-cli "§@"' > /usr/local/bin/ayeneh-cli || { rm -rf "§work"; exit 12; }
          chmod 0755 /usr/local/bin/ayeneh-cli || { rm -rf "§work"; exit 12; }
          rm -rf "§work"
          data_dir=/usr/local/share/ayeneh/data
          echo "[mrm] ayeneh installed from pinned source ${InstallerSources.AYENEH_REF}"
        fi
        if [ -z "§data_dir" ]; then
          echo "[mrm] ayeneh data files (pypi.json/npm.json/gradle.json) not found; benchmark cannot run"
          exit 14
        fi
        failures=0
        for registry in pypi npm gradle; do
          echo "[mrm] ayeneh benchmark §registry started"
          if command -v timeout >/dev/null 2>&1; then
            timeout 180 env AYN_DATA_DIR="§data_dir" ayeneh-cli run "§registry"
          else
            env AYN_DATA_DIR="§data_dir" ayeneh-cli run "§registry"
          fi
          code=§?
          if [ "§code" -eq 0 ]; then echo "[mrm] ayeneh benchmark §registry ok"
          else echo "[mrm] ayeneh benchmark §registry failed code=§code"; failures=§((failures + 1)); fi
        done
        if [ "§failures" -ne 0 ]; then echo "[mrm] ayeneh benchmark finished with §failures failed registries"; exit 18; fi
        echo "[mrm] ayeneh benchmark complete"
    """)

    /**
     * Detached background script. [sshPort] is only used by UFW (allow it
     * before enabling) and [state] only to pick apply-vs-undo for toggles.
     * No secret ever enters the script.
     */
    fun script(task: MaintenanceTask, state: MaintenanceState, sshPort: Int): String {
        val body = when (task) {
            MaintenanceTask.PACKAGE_REFRESH -> """
                if command -v apt-get >/dev/null 2>&1; then
                  export DEBIAN_FRONTEND=noninteractive
                  export LC_ALL=C
                  apt-get update || exit 11
                elif command -v dnf >/dev/null 2>&1; then
                  dnf -y makecache || exit 11
                else echo "[mrm] no apt/dnf"; exit 13; fi
                echo "[mrm] package lists refreshed; nothing installed"
            """.trimIndent()
            MaintenanceTask.UPDATE -> """
                if command -v apt-get >/dev/null 2>&1; then
                  export DEBIAN_FRONTEND=noninteractive
                  export LC_ALL=C
                  apt-get -y -o Dpkg::Options::=--force-confold upgrade || exit 12
                elif command -v dnf >/dev/null 2>&1; then
                  dnf -y upgrade || exit 12
                else echo "[mrm] no apt/dnf"; exit 13; fi
                if [ -f /var/run/reboot-required ]; then echo "[mrm] reboot required"; fi
            """.trimIndent()
            MaintenanceTask.UPDATE_AND_UPGRADE -> """
                if command -v apt-get >/dev/null 2>&1; then
                  export DEBIAN_FRONTEND=noninteractive
                  export LC_ALL=C
                  apt-get update || exit 11
                  apt-get -y -o Dpkg::Options::=--force-confold upgrade || exit 12
                elif command -v dnf >/dev/null 2>&1; then
                  dnf -y makecache || exit 11
                  dnf -y upgrade || exit 12
                else echo "[mrm] no apt/dnf"; exit 13; fi
                if [ -f /var/run/reboot-required ]; then echo "[mrm] reboot required"; fi
            """.trimIndent()
            MaintenanceTask.FULL_UPGRADE -> """
                if command -v apt-get >/dev/null 2>&1; then
                  export DEBIAN_FRONTEND=noninteractive
                  export LC_ALL=C
                  apt-get update || exit 11
                  # Re-simulate immediately before changing anything:
                  # if the plan now removes a package, stop instead of
                  # doing a removal the user never confirmed.
                  full_sim=${'$'}(timeout 8 apt-get -s -o Debug::NoLocking=true full-upgrade 2>/dev/null) || exit 14
                  if printf '%s\n' "${'$'}full_sim" | grep -Eq '^The following packages will be (REMOVED|DOWNGRADED):'; then
                    echo "[mrm] full-upgrade simulation now removes or downgrades packages; refusing"
                    printf '%s\n' "${'$'}full_sim" | sed -n '/^The following packages will be \(REMOVED\|DOWNGRADED\):/,/^[^ ]/p'
                    exit 15
                  fi
                  apt-get -y -o Dpkg::Options::=--force-confold full-upgrade || exit 12
                else echo "[mrm] full-upgrade is apt-only"; exit 13; fi
                if [ -f /var/run/reboot-required ]; then echo "[mrm] reboot required"; fi
            """.trimIndent()
            MaintenanceTask.APT_MIRROR -> aptMirrorBody()
            MaintenanceTask.APT_MIRROR_RESTORE -> aptMirrorRestoreBody()
            MaintenanceTask.AYENEH -> ayenehBody()
            MaintenanceTask.REBOOT -> """
                echo "[mrm] reboot scheduled in 5 seconds; done means scheduled, not yet rebooted"
                sync
                (sleep 5; systemctl reboot || reboot) >/dev/null 2>&1 &
            """.trimIndent()
            MaintenanceTask.CLEANUP -> """
                if command -v apt-get >/dev/null 2>&1; then
                  export DEBIAN_FRONTEND=noninteractive
                  apt-get -y autoremove || exit 11
                  apt-get -y autoclean || exit 12
                elif command -v dnf >/dev/null 2>&1; then
                  dnf -y autoremove || exit 11
                  dnf -y clean packages || exit 12
                else echo "[mrm] no apt/dnf"; exit 13; fi
                df -h / | tail -n 1
            """.trimIndent()
            MaintenanceTask.BBR -> if (state.mrmBbrApplied == true) """
                config=/etc/sysctl.d/99-mrm-bbr.conf
                backup=/etc/sysctl.d/99-mrm-bbr.conf.mrm-backup
                if [ -L /etc/sysctl.d ] || [ -L "${'$'}config" ] || [ -L "${'$'}backup" ]; then echo "[mrm] unsafe BBR config or backup symlink"; exit 14; fi
                if [ ! -f "${'$'}config" ]; then echo "[mrm] owned BBR config no longer present; nothing changed"; exit 15; fi
                if [ -e "${'$'}backup" ] && [ ! -f "${'$'}backup" ]; then echo "[mrm] unsafe BBR backup"; exit 14; fi
                old_cc=""; old_qdisc=""
                if [ -f "${'$'}backup" ]; then
                  old_cc=${'$'}(sed -n 's/^net\.ipv4\.tcp_congestion_control=\([A-Za-z0-9_.-]*\)$/\1/p' "${'$'}backup")
                  old_qdisc=${'$'}(sed -n 's/^net\.core\.default_qdisc=\([A-Za-z0-9_.-]*\)$/\1/p' "${'$'}backup")
                  if [ -z "${'$'}old_cc" ] || [ "${'$'}old_cc" = bbr ] || [ -z "${'$'}old_qdisc" ]; then echo "[mrm] BBR backup invalid; no values changed"; exit 15; fi
                fi
                rm -f /etc/sysctl.d/99-mrm-bbr.conf || exit 11
                echo "[mrm] BBR config removed"
                if [ -z "${'$'}old_cc" ]; then
                  echo "[mrm] previous network values unknown; no live value changed; reboot may be needed"
                  sysctl -n net.ipv4.tcp_congestion_control
                  exit 0
                fi
                available=${'$'}(sysctl -n net.ipv4.tcp_available_congestion_control 2>/dev/null)
                case " ${'$'}available " in *" ${'$'}old_cc "*) ;; *) echo "[mrm] previous congestion algorithm unavailable; live value unchanged"; exit 13;; esac
                sysctl -w "net.ipv4.tcp_congestion_control=${'$'}old_cc" || exit 12
                if ! sysctl -w "net.core.default_qdisc=${'$'}old_qdisc"; then echo "[mrm] previous qdisc unavailable; congestion restored"; exit 13; fi
                [ "${'$'}(sysctl -n net.ipv4.tcp_congestion_control 2>/dev/null)" = "${'$'}old_cc" ] || exit 13
                [ "${'$'}(sysctl -n net.core.default_qdisc 2>/dev/null)" = "${'$'}old_qdisc" ] || exit 13
                rm -f "${'$'}backup" || exit 13
                echo "[mrm] BBR disabled and previous values restored"
                sysctl -n net.ipv4.tcp_congestion_control
            """.trimIndent() else """
                config=/etc/sysctl.d/99-mrm-bbr.conf
                backup=/etc/sysctl.d/99-mrm-bbr.conf.mrm-backup
                if [ -L /etc/sysctl.d ] || [ -L "${'$'}config" ] || [ -L "${'$'}backup" ]; then echo "[mrm] unsafe BBR config or backup symlink"; exit 14; fi
                if [ -e "${'$'}config" ] || { [ -e "${'$'}backup" ] && [ ! -f "${'$'}backup" ]; }; then echo "[mrm] unexpected BBR config or unsafe backup"; exit 14; fi
                current=${'$'}(sysctl -n net.ipv4.tcp_congestion_control 2>/dev/null)
                if [ "${'$'}current" = bbr ]; then echo "[mrm] BBR already active outside our config; nothing changed"; exit 15; fi
                qdisc=${'$'}(sysctl -n net.core.default_qdisc 2>/dev/null)
                if ! printf '%s\n' "${'$'}current" | grep -Eq '^[A-Za-z0-9_.-]+$' || ! printf '%s\n' "${'$'}qdisc" | grep -Eq '^[A-Za-z0-9_.-]+$'; then echo "[mrm] current network values unavailable; nothing changed"; exit 16; fi
                modprobe tcp_bbr 2>/dev/null || true
                avail=${'$'}(sysctl -n net.ipv4.tcp_available_congestion_control 2>/dev/null)
                case " ${'$'}avail " in *" bbr "*) ;; *) echo "[mrm] kernel has no BBR: ${'$'}avail"; exit 11;; esac
                mkdir -p /etc/sysctl.d || exit 12
                printf 'net.core.default_qdisc=%s\nnet.ipv4.tcp_congestion_control=%s\n' "${'$'}qdisc" "${'$'}current" > "${'$'}backup" || exit 12
                rollback() {
                  rm -f /etc/sysctl.d/99-mrm-bbr.conf
                  sysctl -w "net.core.default_qdisc=${'$'}qdisc" >/dev/null 2>&1 || true
                  sysctl -w "net.ipv4.tcp_congestion_control=${'$'}current" >/dev/null 2>&1 || true
                  rm -f "${'$'}backup"
                }
                if ! sysctl -w net.core.default_qdisc=fq; then rollback; echo "[mrm] fq unavailable; rolled back"; exit 12; fi
                if ! sysctl -w net.ipv4.tcp_congestion_control=bbr; then rollback; echo "[mrm] BBR activation failed; rolled back"; exit 12; fi
                if ! printf 'net.core.default_qdisc=fq\nnet.ipv4.tcp_congestion_control=bbr\n' > "${'$'}config"; then rollback; exit 12; fi
                if ! sysctl -p "${'$'}config" || [ "${'$'}(sysctl -n net.ipv4.tcp_congestion_control 2>/dev/null)" != bbr ] || [ "${'$'}(sysctl -n net.core.default_qdisc 2>/dev/null)" != fq ]; then rollback; echo "[mrm] BBR verification failed; rolled back"; exit 13; fi
                echo "[mrm] BBR enabled and verified"
                sysctl -n net.ipv4.tcp_congestion_control
            """.trimIndent()
            MaintenanceTask.SWAP -> """
                if [ "${'$'}(awk '/^SwapTotal:/{print ${'$'}2}' /proc/meminfo)" -gt 0 ]; then
                  echo "[mrm] swap already exists"; exit 0; fi
                if [ -L /swapfile ]; then
                  echo "[mrm] /swapfile is a symlink; refusing to follow it"; exit 14; fi
                if [ -e /swapfile ]; then
                  # An existing file is only reused when it really is a
                  # swap area; mkswap over unknown data would destroy it.
                  if [ "${'$'}(blkid -o value -s TYPE /swapfile 2>/dev/null)" != "swap" ]; then
                    echo "[mrm] /swapfile exists and is not a swap file; refusing to overwrite"; exit 14
                  fi
                  echo "[mrm] reusing existing swap file"
                else
                  fallocate -l 2G /swapfile 2>/dev/null || dd if=/dev/zero of=/swapfile bs=1M count=2048 || exit 11
                  chmod 600 /swapfile
                  mkswap /swapfile || exit 12
                fi
                chmod 600 /swapfile
                swapon /swapfile || exit 13
                if [ ! -f /etc/fstab.mrm-backup ]; then cp -a /etc/fstab /etc/fstab.mrm-backup 2>/dev/null || true; fi
                grep -q '^/swapfile ' /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
                free -h | tail -n 1
            """.trimIndent()
            MaintenanceTask.FAIL2BAN -> """
                if ! command -v fail2ban-client >/dev/null 2>&1; then
                  if command -v apt-get >/dev/null 2>&1; then
                    export DEBIAN_FRONTEND=noninteractive
                    apt-get update && apt-get -y install fail2ban || exit 11
                  elif command -v dnf >/dev/null 2>&1; then
                    dnf -y install fail2ban || exit 11
                  else echo "[mrm] no apt/dnf"; exit 13; fi
                fi
                mkdir -p /etc/fail2ban/jail.d
                # Own drop-in only: the user's jail.local is never
                # overwritten (jail.d/*.local is read after jail.local,
                # so our sshd jail still wins). One no-clobber backup
                # of jail.local is kept for reference.
                if [ -f /etc/fail2ban/jail.local ] && [ ! -f /etc/fail2ban/jail.local.mrm-backup ]; then cp -a /etc/fail2ban/jail.local /etc/fail2ban/jail.local.mrm-backup; fi
                printf '[sshd]\nenabled = true\nport = %s\nbackend = systemd\nmaxretry = 5\nbantime = 1h\n' "$sshPort" > /etc/fail2ban/jail.d/mrm-sshd.local
                systemctl enable --now fail2ban || exit 12
                fail2ban-client status sshd || true
            """.trimIndent()
            MaintenanceTask.UFW -> if (state.ufwActive == true) """
                ufw --force disable || exit 11
                ufw status | head -n 1
            """.trimIndent() else """
                if ! command -v ufw >/dev/null 2>&1; then
                  if command -v apt-get >/dev/null 2>&1; then
                    export DEBIAN_FRONTEND=noninteractive
                    apt-get update && apt-get -y install ufw || exit 11
                  elif command -v dnf >/dev/null 2>&1; then
                    dnf -y install ufw || exit 11
                  else echo "[mrm] no apt/dnf"; exit 13; fi
                fi
                # Allow SSH and every non-loopback listening port BEFORE
                # enabling, so this can never lock the user out or
                # silently break the panel/tunnels already running.
                # Loopback-only listeners stay loopback-only: opening
                # them in UFW would expose local-only services.
                ufw default deny incoming || exit 12
                ufw default allow outgoing >/dev/null 2>&1 || true
                ufw allow $sshPort/tcp || exit 12
                for p in ${'$'}(ss -tlnH 2>/dev/null | awk '{print ${'$'}4}' | grep -vE '^(127\.|\[::1\]|::1:)' | sed 's/.*://' | sort -un); do
                  ufw allow "${'$'}p/tcp" >/dev/null 2>&1 || true
                done
                for p in ${'$'}(ss -ulnH 2>/dev/null | awk '{print ${'$'}4}' | grep -vE '^(127\.|\[::1\]|::1:)' | sed 's/.*://' | sort -un); do
                  ufw allow "${'$'}p/udp" >/dev/null 2>&1 || true
                done
                ufw --force enable || exit 13
                ufw status verbose | head -n 20
            """.trimIndent()
            MaintenanceTask.SSH_HARDEN -> if (state.mrmSshHardening == true) """
                rm -f /etc/ssh/sshd_config.d/00-mrm-hardening.conf /etc/ssh/sshd_config.d/99-mrm-hardening.conf
                sshd -t || exit 11
                systemctl reload ssh 2>/dev/null || systemctl reload sshd || exit 12
                echo "[mrm] hardening removed"
            """.trimIndent() else """
                # Password/root login intentionally untouched: this app
                # logs in with a password; disabling it locks the user out.
                # 00- prefix: for most sshd options the FIRST obtained
                # value wins, so a 99- drop-in could be silently
                # overridden by an earlier file.
                mkdir -p /etc/ssh/sshd_config.d
                rm -f /etc/ssh/sshd_config.d/99-mrm-hardening.conf
                printf 'MaxAuthTries 3\nLoginGraceTime 30\nX11Forwarding no\nClientAliveInterval 300\nClientAliveCountMax 2\n' > /etc/ssh/sshd_config.d/00-mrm-hardening.conf
                if ! sshd -t; then
                  rm -f /etc/ssh/sshd_config.d/00-mrm-hardening.conf
                  echo "[mrm] sshd config invalid, rolled back"; exit 11
                fi
                systemctl reload ssh 2>/dev/null || systemctl reload sshd || exit 12
                # Verify the effective config, not just our file: if an
                # earlier drop-in still wins, say so and roll back.
                effective=${'$'}(sshd -T 2>/dev/null)
                for want in 'maxauthtries 3' 'logingracetime 30' 'x11forwarding no' 'clientaliveinterval 300' 'clientalivecountmax 2'; do
                  if ! printf '%s\n' "${'$'}effective" | grep -qx "${'$'}want"; then
                    echo "[mrm] effective sshd config lacks: ${'$'}want; rolled back"
                    rm -f /etc/ssh/sshd_config.d/00-mrm-hardening.conf
                    systemctl reload ssh 2>/dev/null || systemctl reload sshd || true
                    exit 13
                  fi
                done
                echo "[mrm] hardening applied and verified with sshd -T"
            """.trimIndent()
            MaintenanceTask.UNATTENDED -> """
                if command -v apt-get >/dev/null 2>&1; then
                  export DEBIAN_FRONTEND=noninteractive
                  apt-get update && apt-get -y install unattended-upgrades || exit 11
                  printf 'APT::Periodic::Update-Package-Lists "1";\nAPT::Periodic::Unattended-Upgrade "1";\n' > /etc/apt/apt.conf.d/20auto-upgrades
                  systemctl enable --now apt-daily.timer apt-daily-upgrade.timer || exit 12
                elif command -v dnf >/dev/null 2>&1; then
                  dnf -y install dnf-automatic || exit 11
                  sed -i 's/^apply_updates.*/apply_updates = yes/' /etc/dnf/automatic.conf
                  systemctl enable --now dnf-automatic.timer || exit 12
                else echo "[mrm] no apt/dnf"; exit 13; fi
            """.trimIndent()
            MaintenanceTask.TIME_SYNC -> """
                LC_ALL=C; export LC_ALL
                time_unit=""
                enabled=0
                if command -v timedatectl >/dev/null 2>&1; then
                  if timedatectl set-ntp true; then
                    enabled=1
                    enabled_value=${'$'}(timedatectl show -p NTP --value 2>/dev/null)
                    case "${'$'}enabled_value" in no|false|0) enabled=0;; esac
                  fi
                fi
                if [ "${'$'}enabled" -eq 0 ]; then
                  for candidate in chronyd.service chrony.service systemd-timesyncd.service ntp.service ntpd.service openntpd.service; do
                    if systemctl cat "${'$'}candidate" >/dev/null 2>&1; then time_unit=${'$'}candidate; break; fi
                  done
                  if [ -n "${'$'}time_unit" ]; then
                    if ! systemctl enable --now "${'$'}time_unit"; then echo "[mrm] NTP service could not be enabled"; exit 11; fi
                    enabled=1
                  else echo "[mrm] no timedatectl or available NTP service"; exit 12; fi
                fi
                echo "[mrm] NTP enabled; waiting for synchronization"
                synced() {
                  if command -v timedatectl >/dev/null 2>&1; then
                    sync=${'$'}(timedatectl show -p NTPSynchronized --value 2>/dev/null)
                    case "${'$'}sync" in yes|true|1) return 0;; esac
                    if [ -z "${'$'}sync" ] && timedatectl status 2>/dev/null | grep -Eq '^[[:space:]]*System clock synchronized:[[:space:]]*yes'; then return 0; fi
                  fi
                  if command -v chronyc >/dev/null 2>&1; then
                    tracking=${'$'}(chronyc tracking 2>/dev/null)
                    ref=${'$'}(printf '%s\n' "${'$'}tracking" | sed -n 's/^Reference ID[[:space:]]*:[[:space:]]*\([^ ]*\).*/\1/p' | head -n 1)
                    stratum=${'$'}(printf '%s\n' "${'$'}tracking" | sed -n 's/^Stratum[[:space:]]*:[[:space:]]*\([0-9][0-9]*\).*/\1/p' | head -n 1)
                    if printf '%s\n' "${'$'}tracking" | grep -Eq '^Leap status[[:space:]]*:[[:space:]]*(Normal|Insert second|Delete second)' && [ -n "${'$'}ref" ] && [ "${'$'}ref" != '00000000' ] && [ -n "${'$'}stratum" ] && [ "${'$'}stratum" -gt 0 ] && [ "${'$'}stratum" -lt 16 ]; then return 0; fi
                  fi
                  return 1
                }
                for attempt in 1 2 3 4 5 6 7 8 9 10; do
                  if synced; then echo "[mrm] clock synchronized"; exit 0; fi
                  if [ "${'$'}attempt" -lt 10 ]; then sleep 2; fi
                done
                echo "[mrm] NTP enabled but clock not synchronized yet; recheck later"
                exit 0
            """.trimIndent()
            MaintenanceTask.JOURNAL -> if (state.mrmJournalLimit == true) """
                rm -f /etc/systemd/journald.conf.d/99-mrm.conf
                systemctl restart systemd-journald || exit 11
                echo "[mrm] journal limit removed"
            """.trimIndent() else """
                mkdir -p /etc/systemd/journald.conf.d
                printf '[Journal]\nSystemMaxUse=200M\n' > /etc/systemd/journald.conf.d/99-mrm.conf
                systemctl restart systemd-journald || exit 11
                journalctl --vacuum-size=200M || true
                journalctl --disk-usage || true
            """.trimIndent()
            MaintenanceTask.DOCKER_CLEANUP -> """
                command -v docker >/dev/null 2>&1 || { echo "[mrm] docker not installed"; exit 11; }
                docker system df || true
                # No all-images and no volume pruning: tagged images and data volumes
                # are never deleted by this task.
                docker system prune -f || exit 12
                docker system df || true
            """.trimIndent()
        }
        return """
            #!/bin/bash
            umask 077
            if [ "${'$'}(id -u)" != "0" ]; then
              sudo -n bash "${'$'}0" "${'$'}@"
              code=${'$'}?
              if [ "${'$'}code" -ne 0 ]; then echo "failed:${'$'}code" > ${statusPath(task)} 2>/dev/null; fi
              exit ${'$'}code
            fi
            echo running > ${statusPath(task)}
            finish() {
              code=${'$'}?
              if [ "${'$'}code" -eq 0 ]; then echo done > ${statusPath(task)}; else echo "failed:${'$'}code" > ${statusPath(task)}; fi
            }
            trap finish EXIT
            {
              echo "[mrm] ${task.id} started"
              (
            ${body.prependIndent("    ")}
              )
              code=${'$'}?
              echo "[mrm] exit code: ${'$'}code"
              exit ${'$'}code
            } >> ${logPath(task)} 2>&1
        """.trimIndent()
    }

    /**
     * One SSH command that uploads (base64) and launches detached.
     * Setup (symlink refusal, script/log/status creation with modes,
     * clearing any stale status) runs synchronously and must succeed
     * before "launched" is echoed; the fixed /tmp paths are created
     * under umask 077 and pre-planted symlinks are refused.
     */
    fun launchSpec(task: MaintenanceTask, state: MaintenanceState, sshPort: Int): LaunchSpec {
        val encoded = Base64.getEncoder()
            .encodeToString(script(task, state, sshPort).toByteArray(Charsets.UTF_8))
        val setup = "${noSymlink(scriptPath(task))} && ${noSymlink(logPath(task))}" +
            " && ${noSymlink(statusPath(task))}" +
            " && printf '%s' '$encoded' | base64 -d > ${scriptPath(task)}" +
            " && chmod 700 ${scriptPath(task)}" +
            " && : > ${logPath(task)} && chmod 600 ${logPath(task)}" +
            " && : > ${statusPath(task)} && chmod 600 ${statusPath(task)}"
        // No secret payload: stdin stays empty.
        return LaunchSpec(detachedLaunch(setup, scriptPath(task)))
    }

    fun pollCommand(task: MaintenanceTask): String =
        "cat ${statusPath(task)} 2>/dev/null; echo ---LOG---; tail -n 160 ${logPath(task)} 2>/dev/null"

    fun parseProgress(output: String): PasarGuardInstall.InstallProgress =
        PasarGuardInstall.parseProgress(output)
}


/** Before/after evidence for one maintenance operation. */
data class MaintenanceOperationResult(
    val task: MaintenanceTask,
    val succeeded: Boolean,
    val beforeUpdates: Int?,
    val afterUpdates: Int?,
    val changedPackages: List<String>,
    val newlyPendingPackages: List<String>,
    val remainingPhasedPackages: List<String> = emptyList(),
    val remainingKeptBackPackages: List<String> = emptyList(),
    val elapsedSeconds: Long,
    val exitCode: Int? = null,
    val unknown: Boolean = false,
    val optimizationOutcome: OptimizationOutcome? = null
)

object MaintenanceFeedback {
    /** Human phase from the newest meaningful package-manager log line. */
    fun phase(task: MaintenanceTask, log: String): String {
        val lines = log.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val last = lines.lastOrNull().orEmpty()
        val marker = lines.lastOrNull { it.startsWith("[mrm]") && !it.startsWith("[mrm] exit code:") }.orEmpty()
        val error = lines.lastOrNull {
            it.startsWith("Err:") || it.startsWith("E: ") ||
                it.contains("Failed to fetch") || it.contains("Could not resolve")
        }
        return when {
            task == MaintenanceTask.BBR && marker.contains("previous network values unknown") ->
                "تنظیم اپ حذف شد؛ مقدار قبلی معلوم نیست"
            task == MaintenanceTask.BBR && marker.contains("previous values restored") ->
                "BBR خاموش شد و مقدارهای قبلی برگشتند"
            task == MaintenanceTask.BBR && marker.contains("BBR disabled") -> "در حال بررسی خاموش شدن BBR"
            task == MaintenanceTask.BBR && marker.contains("BBR enabled and verified") -> "BBR فعال و تأیید شد"
            task == MaintenanceTask.BBR && marker.contains("rolled back") -> "تغییر BBR برگشت داده شد"
            task == MaintenanceTask.BBR && marker.contains("kernel has no BBR") -> "کرنل از BBR پشتیبانی نمی‌کند"
            task == MaintenanceTask.BBR && marker.contains("already active outside") -> "BBR از قبل فعال است؛ تنظیم دستی عوض نشد"
            task == MaintenanceTask.BBR && marker.contains("BBR config removed") -> "فایل تنظیم BBR حذف شد"
            task == MaintenanceTask.BBR -> "در حال بررسی و تغییر تنظیم BBR"
            task == MaintenanceTask.TIME_SYNC && marker.contains("clock synchronized") -> "ساعت با NTP همگام شد"
            task == MaintenanceTask.TIME_SYNC && marker.contains("not synchronized yet") -> "NTP روشن شد؛ هنوز همگام نیست"
            task == MaintenanceTask.TIME_SYNC && marker.contains("waiting for synchronization") -> "NTP روشن شد؛ در انتظار همگام شدن ساعت"
            task == MaintenanceTask.TIME_SYNC && marker.contains("could not be enabled") -> "سرویس همگام‌سازی روشن نشد"
            task == MaintenanceTask.TIME_SYNC && marker.contains("no timedatectl") -> "ابزار همگام‌سازی پیدا نشد"
            task == MaintenanceTask.TIME_SYNC -> "در حال روشن کردن همگام‌سازی ساعت"
            task == MaintenanceTask.APT_MIRROR && marker.contains("mirror done") ->
                "میرور عوض شد و آپدیت فهرست موفق بود"
            task == MaintenanceTask.APT_MIRROR && marker.contains("mirror unchanged") ->
                "میرور فعلی سریع‌ترین بود؛ تغییری انجام نشد"
            task == MaintenanceTask.APT_MIRROR && marker.contains("mirror rollback done") ->
                "میرور تازه جواب نداد؛ منابع قبلی برگشتند"
            task == MaintenanceTask.APT_MIRROR && marker.contains("mirror switched") ->
                "میرور عوض شد؛ در حال تست آپدیت فهرست"
            task == MaintenanceTask.APT_MIRROR && marker.contains("mirror best=") ->
                "سریع‌ترین میرور انتخاب شد"
            task == MaintenanceTask.APT_MIRROR && lines.any { it.contains("mirror candidate") } ->
                "در حال تست سرعت میرورها"
            task == MaintenanceTask.APT_MIRROR -> "در حال خواندن میرور فعلی"
            task == MaintenanceTask.APT_MIRROR_RESTORE && marker.contains("mirror restored") ->
                "میرور قبلی برگشت و آپدیت فهرست موفق بود"
            task == MaintenanceTask.APT_MIRROR_RESTORE && marker.contains("mirror rollback done") ->
                "برگشت ناموفق بود؛ وضعیت فعلی برگردانده شد"
            task == MaintenanceTask.APT_MIRROR_RESTORE -> "در حال برگرداندن میرور قبلی"
            task == MaintenanceTask.AYENEH && marker.contains("benchmark complete") ->
                "تست سرعت آینه برای هر سه رجیستری تمام شد"
            task == MaintenanceTask.AYENEH && marker.contains("benchmark") && marker.contains("started") ->
                "در حال تست سرعت آینه: ${marker.substringAfter("benchmark ").substringBefore(" started")}"
            task == MaintenanceTask.AYENEH && marker.contains("ayeneh installed") ->
                "آینه نصب شد؛ تست سرعت شروع می‌شود"
            task == MaintenanceTask.AYENEH && marker.contains("building from pinned") ->
                "در حال ساخت آینه از سورس پین‌شده"
            task == MaintenanceTask.AYENEH -> "در حال بررسی نصب آینه"
            error != null -> "خطا در گرفتن بسته‌ها: $error"
            last.startsWith("Setting up ") ->
                "در حال نصب و تنظیم بسته: ${last.removePrefix("Setting up ").substringBefore(" ")}"
            last.startsWith("Unpacking ") ->
                "در حال باز کردن بسته: ${last.removePrefix("Unpacking ").substringBefore(" ")}"
            last.startsWith("Get:") || last.startsWith("Hit:") || last.startsWith("Ign:") ->
                "در حال گرفتن فهرست بسته‌ها از مخزن‌ها"
            last.contains("Reading package lists") -> "در حال خواندن فهرست تازهٔ بسته‌ها"
            last.contains("Building dependency tree") -> "در حال بررسی وابستگی بسته‌ها"
            last.contains("Calculating upgrade") -> "در حال محاسبهٔ بسته‌هایی که آپگرید می‌شوند"
            last.contains("packages will be upgraded") -> "بسته‌های قابل آپگرید مشخص شدند"
            last.startsWith("Preparing to unpack") ->
                "در حال آماده‌سازی نصب: ${last.substringAfterLast('/').substringBefore('_')}"
            last.contains("Processing triggers") -> "در حال اجرای مرحله‌های پایانی نصب"
            last.contains("Downloading") || last.contains("Downloaded") -> "در حال دانلود بسته‌ها"
            last.contains("Installing") || last.contains("Upgrading") -> "در حال نصب بسته‌ها"
            last.contains("package lists refreshed") -> "آپدیت انجام شد؛ چیزی نصب نشد"
            last.contains("reboot required") -> "آپگرید تمام شد؛ ری‌استارت لازم است"
            lines.any { it.contains("deferred due to phasing") } ->
                "بعضی بسته‌ها مرحله‌ای‌اند و اوبونتو فعلاً نصبشان نمی‌کند"
            lines.any { it.contains("packages have been kept back") } ->
                "بعضی بسته‌ها به‌خاطر وابستگی تازه نگه داشته شده‌اند"
            task == MaintenanceTask.PACKAGE_REFRESH -> "در حال آپدیت؛ بدون نصب یا آپگرید"
            task == MaintenanceTask.UPDATE || task == MaintenanceTask.UPDATE_AND_UPGRADE -> "در حال آپگرید بسته‌های آماده"
            else -> "در حال انجام روی سرور"
        }
    }

    /**
     * Coarse progress (0..1) from real package-manager log markers, or
     * null when the log carries no stage evidence (indeterminate bar).
     * Never a timer guess: every step is a line the server printed.
     */
    fun progress(task: MaintenanceTask, log: String): Float? {
        val lines = log.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return null
        if (task == MaintenanceTask.BBR) return when {
            lines.any { it.contains("BBR enabled and verified") || it.contains("previous values restored") } -> 0.95f
            lines.any { it.contains("BBR config removed") } -> 0.75f
            lines.any { it.contains("started") } -> 0.15f
            else -> null
        }
        if (task == MaintenanceTask.TIME_SYNC) return when {
            lines.any { it.contains("clock synchronized") || it.contains("not synchronized yet") } -> 0.95f
            lines.any { it.contains("waiting for synchronization") } -> 0.65f
            lines.any { it.contains("started") } -> 0.15f
            else -> null
        }
        if (task == MaintenanceTask.APT_MIRROR) return when {
            lines.any { it.contains("mirror done") || it.contains("mirror unchanged") } -> 0.95f
            lines.any { it.contains("mirror switched") } -> 0.85f
            lines.any { it.contains("mirror best=") } -> 0.7f
            lines.any { it.contains("mirror candidate") } ->
                0.15f + 0.05f * lines.count { it.contains("mirror candidate") }.coerceAtMost(10)
            lines.any { it.contains("mirror current=") } -> 0.1f
            lines.any { it.contains("started") } -> 0.08f
            else -> null
        }
        if (task == MaintenanceTask.APT_MIRROR_RESTORE) return when {
            lines.any { it.contains("mirror restored") } -> 0.95f
            lines.any { it.contains("mirror restore from=") } -> 0.55f
            lines.any { it.contains("started") } -> 0.15f
            else -> null
        }
        if (task == MaintenanceTask.AYENEH) return when {
            lines.any { it.contains("benchmark complete") } -> 0.95f
            lines.any { it.contains("benchmark gradle") } -> 0.85f
            lines.any { it.contains("benchmark npm") } -> 0.7f
            lines.any { it.contains("benchmark pypi") } -> 0.55f
            lines.any { it.contains("ayeneh installed") || it.contains("already installed") } -> 0.45f
            lines.any { it.contains("building from pinned") } -> 0.25f
            lines.any { it.contains("started") } -> 0.1f
            else -> null
        }
        // dnf/yum print real percentages while downloading/installing.
        val percent = lines.asReversed().firstNotNullOfOrNull { line ->
            if (line.contains("Downloading") || line.contains("Installing") ||
                line.contains("Upgrading") || line.contains("Progress")
            ) {
                Regex("""(\d{1,3})\s*%""").find(line)?.groupValues?.get(1)?.toIntOrNull()
            } else null
        }
        if (percent != null) return (percent.coerceIn(0, 100)) / 100f
        val packageTask = task in listOf(
            MaintenanceTask.PACKAGE_REFRESH, MaintenanceTask.UPDATE,
            MaintenanceTask.UPDATE_AND_UPGRADE, MaintenanceTask.FULL_UPGRADE
        )
        if (!packageTask) return null
        fun any(marker: (String) -> Boolean) = lines.any(marker)
        // apt update is short and strictly ordered (sources -> Fetched
        // -> Reading -> refreshed), so its markers get their own
        // scale; on the upgrade scale Reading would read as halfway
        // when the refresh is in fact nearly done.
        if (task == MaintenanceTask.PACKAGE_REFRESH) return when {
            any { it.contains("package lists refreshed") } -> 0.95f
            any { it.contains("Reading package lists") } -> 0.8f
            any { it.startsWith("Fetched ") } -> 0.55f
            any { it.startsWith("Get:") || it.startsWith("Hit:") || it.startsWith("Ign:") } -> 0.25f
            any { it.contains("started") } -> 0.08f
            else -> null
        }
        return when {
            any { it.contains("Processing triggers") } -> 0.95f
            any { it.startsWith("Setting up ") } -> 0.88f
            any { it.startsWith("Unpacking ") || it.startsWith("Preparing to unpack") } -> 0.78f
            // Fetched only means "downloads done" for a plain upgrade;
            // combined/full runs fetch the lists first, so there the
            // refreshed marker below is the honest early step.
            task == MaintenanceTask.UPDATE && any { it.startsWith("Fetched ") } -> 0.7f
            any { it.contains("packages will be upgraded") || it.contains("Need to get") } -> 0.62f
            any { it.contains("Calculating upgrade") || it.contains("Building dependency tree") } -> 0.52f
            any { it.contains("Reading package lists") } -> 0.42f
            any { it.contains("package lists refreshed") } -> 0.35f
            any { it.startsWith("Get:") || it.startsWith("Hit:") || it.startsWith("Ign:") } -> 0.25f
            any { it.contains("started") } -> 0.08f
            else -> null
        }
    }

    fun optimizationOutcome(
        task: MaintenanceTask,
        succeeded: Boolean,
        before: MaintenanceState?,
        after: MaintenanceState?,
        unknown: Boolean = false
    ): OptimizationOutcome? {
        if (!task.isOptimizeTask) return null
        if (unknown) return OptimizationOutcome.UNVERIFIED
        if (!succeeded) return OptimizationOutcome.FAILED
        if (after == null) return OptimizationOutcome.UNVERIFIED
        return when (task) {
            MaintenanceTask.BBR -> if (before?.mrmBbrApplied == true) when {
                after.mrmBbrApplied == false && after.bbrActive == false -> OptimizationOutcome.VERIFIED
                after.mrmBbrApplied == false && after.bbrActive == true -> OptimizationOutcome.PENDING
                after.mrmBbrApplied == true -> OptimizationOutcome.UNCHANGED
                else -> OptimizationOutcome.UNVERIFIED
            } else when {
                after.mrmBbrApplied == true && after.bbrActive == true -> OptimizationOutcome.VERIFIED
                after.mrmBbrApplied == false && after.bbrActive == false -> OptimizationOutcome.UNCHANGED
                after.mrmBbrApplied == false && after.bbrActive == true -> OptimizationOutcome.UNVERIFIED
                else -> OptimizationOutcome.UNVERIFIED
            }
            MaintenanceTask.TIME_SYNC -> when {
                after.timeSyncActive == true && after.ntpEnabled != false -> OptimizationOutcome.VERIFIED
                after.ntpEnabled == false -> OptimizationOutcome.UNCHANGED
                after.ntpEnabled == true -> OptimizationOutcome.PENDING
                after.timeSyncActive == false && after.timeSyncAvailable == true -> OptimizationOutcome.PENDING
                else -> OptimizationOutcome.UNVERIFIED
            }
            else -> null
        }
    }

    fun optimizationTitle(task: MaintenanceTask, result: MaintenanceOperationResult, before: MaintenanceState?): String = when (result.optimizationOutcome) {
        OptimizationOutcome.VERIFIED -> when (task) {
            MaintenanceTask.BBR -> if (before?.mrmBbrApplied == true) "BBR خاموش شد" else "BBR فعال شد"
            MaintenanceTask.TIME_SYNC -> "ساعت همگام شد"
            else -> "تغییر تأیید شد"
        }
        OptimizationOutcome.PENDING -> when (task) {
            MaintenanceTask.BBR -> "تنظیم حذف شد؛ BBR هنوز فعال است"
            MaintenanceTask.TIME_SYNC -> "NTP روشن شد؛ هنوز همگام نیست"
            else -> "در انتظار تأیید"
        }
        OptimizationOutcome.UNCHANGED -> if (task == MaintenanceTask.BBR) "تغییر BBR تأیید نشد" else "همگام‌سازی روشن نشد"
        OptimizationOutcome.UNVERIFIED -> if (result.unknown) "نتیجه هنوز معلوم نیست" else "نتیجه روی سرور تأیید نشد"
        OptimizationOutcome.FAILED -> "عملیات ناموفق بود"
        null -> if (result.succeeded) "عملیات تمام شد" else "عملیات ناموفق بود"
    }

    fun updateResultTitle(
        task: MaintenanceTask,
        result: MaintenanceOperationResult,
        log: String
    ): String = when {
        result.unknown -> "نتیجه هنوز معلوم نیست"
        !result.succeeded -> "عملیات ناموفق بود"
        task == MaintenanceTask.APT_MIRROR &&
            log.contains("mirror unchanged") -> "میرور فعلی سریع‌ترین بود"
        task == MaintenanceTask.APT_MIRROR -> "میرور عوض شد"
        task == MaintenanceTask.APT_MIRROR_RESTORE -> "میرور قبلی برگشت"
        task == MaintenanceTask.AYENEH -> "تست سرعت آینه تمام شد"
        task == MaintenanceTask.PACKAGE_REFRESH -> "آپدیت انجام شد"
        result.afterUpdates == 0 -> "سرور به‌روز است"
        log.lineSequence().any {
            it.contains("0 upgraded") || it.contains("Nothing to do", ignoreCase = true) ||
                it.contains("No packages marked for upgrade", ignoreCase = true)
        } -> "بسته‌ای برای نصب نبود"
        result.changedPackages.isNotEmpty() -> "آپگرید انجام شد"
        else -> "عملیات آپگرید تمام شد"
    }

    fun result(
        task: MaintenanceTask,
        succeeded: Boolean,
        before: MaintenanceState?,
        after: MaintenanceState?,
        elapsedSeconds: Long,
        exitCode: Int? = null,
        unknown: Boolean = false
    ): MaintenanceOperationResult {
        fun complete(state: MaintenanceState?): Boolean {
            val count = state?.updatesAvailable ?: return false
            return count == 0 || state.updatePackages.size >= count
        }
        val evidenceComplete = complete(before) && complete(after)
        fun keys(state: MaintenanceState?) = state?.updatePackages
            ?.map { "${it.name}|${it.candidateVersion.orEmpty()}|${it.suite.orEmpty()}" }
            ?.toSet().orEmpty()
        val beforeKeys = keys(before)
        val afterKeys = keys(after)
        fun names(changed: Set<String>) = changed.map { it.substringBefore("|") }
            .distinct().sorted()
        // A package whose suite/version key changed is still pending:
        // it neither left nor entered the list, so it must not show
        // in both lists at once (seen on the phone after apt update).
        val leftNames = if (!evidenceComplete) emptyList()
            else names(beforeKeys - afterKeys)
        val enteredNames = if (!evidenceComplete) emptyList()
            else names(afterKeys - beforeKeys)
        val stillPending = leftNames.intersect(enteredNames.toSet())
        return MaintenanceOperationResult(
            task = task,
            succeeded = succeeded,
            beforeUpdates = before?.updatesAvailable,
            afterUpdates = after?.updatesAvailable,
            // For upgrade these left the pending list; for refresh they
            // are no longer pending in the fresh list. Never invent a
            // name when either snapshot lacks package evidence.
            changedPackages = leftNames - stillPending,
            newlyPendingPackages = enteredNames - stillPending,
            remainingPhasedPackages = if (!complete(after)) emptyList()
                else after?.updatePackages
                    ?.filter { it.disposition == UpdateDisposition.PHASED }
                    ?.map { it.name }?.distinct()?.sorted().orEmpty(),
            remainingKeptBackPackages = if (!complete(after)) emptyList()
                else after?.updatePackages
                    ?.filter { it.disposition == UpdateDisposition.KEPT_BACK }
                    ?.map { it.name }?.distinct()?.sorted().orEmpty(),
            elapsedSeconds = elapsedSeconds.coerceAtLeast(0),
            exitCode = exitCode,
            unknown = unknown,
            optimizationOutcome = optimizationOutcome(task, succeeded, before, after, unknown)
        )
    }


    enum class RadarStageState { DONE, CURRENT, PENDING, FAILED }
    data class RadarStage(val label: String, val state: RadarStageState)
    data class Radar(
        val progress: Float?,
        val stages: List<RadarStage>,
        val sourceCount: Int?,
        val suites: List<String>,
        val fetchedLabel: String?
    )

    /**
     * Radar/stage state parsed only from lines the server printed.
     * Progress stays the coarse marker-based estimate from [progress]
     * (labelled approximate in UI); sources/suites/fetched size are
     * counted from real apt lines, never invented. Unknown stays null.
     */
    fun radar(task: MaintenanceTask, log: String, finished: Boolean, failed: Boolean): Radar {
        val lines = log.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        fun any(marker: (String) -> Boolean) = lines.any(marker)
        val sourceLine = Regex("""^(?:Get|Hit|Ign):(\d+)\s+\S+\s+(\S+)""")
        val sources = lines.mapNotNull { sourceLine.find(it) }
        val suites = sources.map { match ->
            val suite = match.groupValues[2]
            suite.substringAfter('/', suite.substringAfterLast('-', suite))
        }.filter { it.isNotBlank() && !it.contains("://") }.distinct().take(6)
        val fetched = lines.asReversed().firstNotNullOfOrNull { line ->
            Regex("""Fetched\s+([0-9]+(?:\.[0-9]+)?)\s*([kKMGT]?B)""").find(line)
                ?.let { "${it.groupValues[1]} ${it.groupValues[2]}" }
        }
        // Stage order follows what each task really does, in order,
        // so evidence advances one stage at a time: a refresh goes
        // sources -> fetched -> reading, an upgrade goes check ->
        // download -> install. Stage 0 is the start/precheck itself,
        // current even before the first log line arrives.
        val (labels, reached) = when (task) {
            MaintenanceTask.PACKAGE_REFRESH ->
                listOf("شروع", "مخزن‌ها", "دریافت", "خواندن", "پایان") to booleanArrayOf(
                    true,
                    sources.isNotEmpty(),
                    fetched != null,
                    any { it.contains("Reading package lists") },
                    any { it.contains("package lists refreshed") } || (finished && !failed)
                )
            MaintenanceTask.UPDATE ->
                listOf("شروع", "بررسی", "دریافت", "نصب", "پایان") to booleanArrayOf(
                    true,
                    any {
                        it.contains("Reading package lists") ||
                            it.contains("Building dependency tree") ||
                            it.contains("Calculating upgrade") ||
                            it.contains("packages will be upgraded")
                    },
                    any {
                        it.contains("Need to get") || it.contains("Downloading") ||
                            it.startsWith("Get:") || fetched != null
                    },
                    any {
                        it.startsWith("Preparing to unpack") ||
                            it.startsWith("Unpacking ") || it.startsWith("Setting up ") ||
                            it.contains("Processing triggers")
                    },
                    any { it.contains("reboot required") } || (finished && !failed)
                )
            MaintenanceTask.UPDATE_AND_UPGRADE, MaintenanceTask.FULL_UPGRADE ->
                listOf("شروع", "آپدیت فهرست", "بررسی", "نصب", "پایان") to booleanArrayOf(
                    true,
                    sources.isNotEmpty() || fetched != null ||
                        any { it.contains("package lists refreshed") },
                    any {
                        it.contains("Building dependency tree") ||
                            it.contains("Calculating upgrade") ||
                            it.contains("packages will be upgraded") ||
                            it.contains("Need to get")
                    },
                    any {
                        it.startsWith("Preparing to unpack") ||
                            it.startsWith("Unpacking ") || it.startsWith("Setting up ") ||
                            it.contains("Processing triggers")
                    },
                    any { it.contains("reboot required") } || (finished && !failed)
                )
            MaintenanceTask.APT_MIRROR ->
                listOf("شروع", "تست سرعت", "انتخاب", "اعمال", "پایان") to booleanArrayOf(
                    true,
                    lines.any { it.contains("mirror candidate") },
                    lines.any { it.contains("mirror best=") },
                    lines.any {
                        it.contains("mirror switched") || it.contains("mirror unchanged")
                    },
                    lines.any {
                        it.contains("mirror done") || it.contains("mirror unchanged")
                    } || (finished && !failed)
                )
            MaintenanceTask.APT_MIRROR_RESTORE ->
                listOf("شروع", "بکاپ فعلی", "برگشت", "تست", "پایان") to booleanArrayOf(
                    true,
                    lines.any { it.contains("mirror restore from=") },
                    lines.any { it.contains("mirror restore from=") },
                    lines.any { it.contains("Get:") || it.contains("Hit:") },
                    lines.any { it.contains("mirror restored") } || (finished && !failed)
                )
            MaintenanceTask.AYENEH ->
                listOf("شروع", "نصب", "PyPI", "npm و Gradle", "پایان") to booleanArrayOf(
                    true,
                    lines.any {
                        it.contains("ayeneh installed") ||
                            it.contains("already installed") ||
                            it.contains("building from pinned")
                    },
                    lines.any { it.contains("benchmark pypi") },
                    lines.any {
                        it.contains("benchmark npm") || it.contains("benchmark gradle")
                    },
                    lines.any { it.contains("benchmark complete") } ||
                        (finished && !failed)
                )
            else ->
                listOf("شروع", "مخزن‌ها", "دریافت", "بررسی", "پایان") to booleanArrayOf(
                    true,
                    sources.isNotEmpty(),
                    fetched != null || any { it.contains("Need to get") },
                    any {
                        it.contains("Reading package lists") ||
                            it.contains("Building dependency tree") ||
                            it.contains("Calculating upgrade")
                    },
                    any {
                        it.contains("Processing triggers") ||
                            it.contains("package lists refreshed") ||
                            it.contains("reboot required")
                    } || (finished && !failed)
                )
        }
        val highest = reached.indexOfLast { it }.coerceAtLeast(0)
        val stages = labels.mapIndexed { index, label ->
            RadarStage(label, when {
                finished && !failed -> RadarStageState.DONE
                failed && index == highest -> RadarStageState.FAILED
                index < highest -> RadarStageState.DONE
                index == highest -> RadarStageState.CURRENT
                else -> RadarStageState.PENDING
            })
        }
        return Radar(
            progress = if (finished && !failed) 1f else progress(task, log),
            stages = stages,
            sourceCount = sources.map { it.groupValues[1] }.distinct().size.takeIf { it > 0 },
            suites = suites,
            fetchedLabel = fetched
        )
    }

    fun elapsedLabel(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        return when {
            s < 60 -> "$s ثانیه"
            s < 3600 -> "${s / 60} دقیقه و ${s % 60} ثانیه"
            else -> "${s / 3600} ساعت و ${(s % 3600) / 60} دقیقه"
        }
    }
}
