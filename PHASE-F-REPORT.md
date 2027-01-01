# گزارش فاز F — معماری و QA (گام ۱ تا ۹ — بسته شد)

> شاخه: `arena/5f754438-mrm-server` · PR: **#11**
> CI: **سبز** در هر چهار گام — Runهای `53024295239` (گام ۱)، `53026068029`، `53026914379`، `53027948462` → هر بار `gates OK` + **۲۱۰ تست، ۰ شکست، ۰ skip** + `assembleRelease` + **`assembleDebugAndroidTest`**

---

## ۱. خلاصه اقدامات

1. **`FileManagerScreen`** (۱٬۲۵۴ خط) از `MainActivity.kt` به `ui/files/FileManagerScreen.kt` منتقل شد. `MainActivity` از **۱۵٬۰۶۷ → ۱۳٬۸۱۳** خط رسید.
2. **۱۲ نماد** که این صفحه از بقیهٔ فایل قرض می‌گرفت از `private` به `internal` رفتند (۶ alias رنگ + ۶ کنترل مشترک). هیچ تغییر رفتاری رخ نداد.
3. **`app/src/androidTest`** ساخته شد: اولین ۴ تست UI پروژه، روی همان کلاس نقصی که تست واحد نمی‌بیند (اندازه‌گیری واقعی کنترل در font scale و density مختلف).
4. **۸ گیت** تازه/اصلاح‌شده تا استخراج و زیرساخت تست از دست نروند.

---

## ۲. اندازه‌گیری قبل از تغییر

| سنجه | مقدار قبل |
|---|---|
| خطوط `MainActivity.kt` | ۱۵٬۰۶۷ |
| اعلان‌های top-level در آن فایل | ۱۴۴ |
| وابستگی `FileManagerScreen` به بقیهٔ همان فایل | **۱۲** (اندازه‌گیری‌شده، نه حدس) |
| `app/src/androidTest` | وجود نداشت |
| تست UI/دستگاهی | ۰ |

`FileManagerScreen` کم‌وابسته‌ترین صفحه بود: بزرگ‌ترین صفحه‌ای که با کمترین سطح تماس قابل جدا شدن است.

---

## ۳. اصلاحات انجام‌شده

**استخراج صفحه:**
- بدنهٔ تابع **بایت‌به‌بایت** یکسان است؛ تنها تفاوت `private fun` → `internal fun` است (شاهد: تست خودکار `body verbatim: True` در حین کار).
- ۱۲ نماد به `internal` رفتند: `Surface, TextPrimary, Muted, Accent, AccentInk, Danger, blockedByServerLock, Button, OutlinedButton, TextButton, Field, DetailRow`.
- `MainActivity` حالا `import com.mrm.server.ui.files.FileManagerScreen` دارد و همان نقطهٔ فراخوانی قبلی دست‌نخورده است.

**تست‌های دستگاهی (`SharedControlTest`):**
| تست | چه چیزی را تضمین می‌کند |
|---|---|
| `outlinedButtonKeepsItsTouchTargetAndClick` | هدف لمسی ≥ ۴۸dp + کلیک واقعی |
| `buttonGrowsInsteadOfClippingAtLargeFontScale` | در font scale = ۲ دکمه **بلندتر** می‌شود (قفل فاز E) |
| `fieldShowsItsLabelAndValue` | برچسب و مقدار فیلد هر دو رندر می‌شوند |
| `fingerSizedDockItemsKeepTheirMinimum` | ۴۸dp در density = ۳× هم حفظ می‌شود |

**گیت‌ها:** استخراج سالم می‌ماند (یک تعریف، در فایل خودش، بدون بازگشت به `MainActivity`)، بودجهٔ خط `MainActivity ≤ ۱۳۸۵۰`، وجود `androidTest` + `AndroidJUnitRunner` + هارنس Compose + گام `assembleDebugAndroidTest` در CI. گیت‌های موجودی که متن `MainActivity` را می‌خواندند به دو-منبعی شدن (`ui_source`) منتقل شدند و گیت «APK باید release باشد» طوری اصلاح شد که `assembleDebugAndroidTest` (APK تست، نه APK دیباگ) را رد نکند.

---

## ۴. فایل‌های تغییرکرده

| فایل | تغییر |
|---|---|
| `ui/files/FileManagerScreen.kt` | **جدید** — ۱٬۴۵۱ خط (۱٬۲۵۴ بدنه + ۱۹۰ import + توضیح) |
| `MainActivity.kt` | −۱٬۲۵۴ خط، ۱۲ نماد `internal`، یک `import` |
| `app/src/androidTest/java/com/mrm/server/SharedControlTest.kt` | **جدید** — ۴ تست |
| `app/build.gradle.kts` | `testInstrumentationRunner` + ۳ وابستگی **فقط-تست** |
| `.github/workflows/build-apk.yml` | گام `Compile instrumented UI tests` |
| `tools/check.py` | ۸ گیت تازه/اصلاح‌شده |

---

## گام ۲ — استخراج سه صفحهٔ بعدی

| صفحه | خطوط | فایل مقصد | نمادهای `internal` شده |
|---|---|---|---|
| `TerminalScreen` | ۱۴۴ | `ui/terminal/TerminalScreen.kt` | ۷ (`Raised, TermText, Mono, SurfaceCard, AppPageHeader, chipColors, fieldColors`) |
| `SettingsScreen` | ۲۷۹ | `ui/settings/SettingsScreen.kt` | ۴ (`Faint, Warn, ThresholdRow, SecuritySection`) |
| `TunnelsScreen` | ۲۶۷ | `ui/tunnels/TunnelsScreen.kt` | ۴ (`tunnelIcon, CatalogSearch, TunnelManageActions, TunnelWizard`) |

**نتیجهٔ تجمعی:** `MainActivity` از **۱۵٬۰۶۷** به **۱۳٬۱۱۶** خط رسید (−۱٬۹۵۱ خط، **۱۳٪ کوچک‌تر**). چهار صفحه با مجموع **۱٬۹۴۴ خط** بیرون آمدند، هر چهار بدنه بایت‌به‌بایت یکسان است و **۲۷ نماد** از `private` به `internal` رفتند (همان پکیج، بدون تغییر رفتار).

**گیت‌ها بدون کم شدن سخت‌گیری:** سیزده خانوادهٔ گیت که متن صفحه‌ها را دستی در `MainActivity` می‌جستند (ترمینال/bidi، تنظیمات سلامت، محدودیت‌های واقعی اندروید، Vazirmatn، تانل‌ها، row wiring، اصلاحات اسکرین‌شات ۱.۲.۲، …) به «مجموعهٔ صفحه‌های استخراج‌شده» منتقل شدند. هیچ گیتی حذف نشد و بودجهٔ خط از ۱۳٬۸۵۰ → ۱۳٬۴۰۰ → ۱۳٬۱۵۰ سخت‌تر شد.

**باگ ثبت‌شده:** در اولین تلاش، اسکریپت خودِ `TerminalScreen` را هم به `internal` برد چون آن را «وابستگی» دید. آن تغییر قبل از Commit برگشت داده شد؛ فرآیند اصلاح شد (صفحهٔ هدف هرگز تغییر visibility نمی‌دهد) و همان اسکریپت اصلاح‌شده سه صفحهٔ بعدی را در یک تلاش منتقل کرد.

### وضعیت باقی‌ماندهٔ `MainActivity` (پیش از گام ۵)

| بلوک | خطوط |
|---|---|
| `PanelsScreen` و خانوادهٔ پنل‌ها | ~۳٬۲۰۰ |
| `LockScreen` (۵۹۶) + `AddServerScreen` (۳۵۳) + `ServersScreen` و بقیه | ~۲٬۰۰۰ |
| `MrmServerApp` (ناوبری) و قالب‌های مشترک که باید بمانند | ~۱٬۵۰۰ |

پیشنهاد: "کلید بعدی `MoreScreen` (۲٬۸۲۰) است، چون نسبت وابستگی به اندازه‌اش از همه کمتر است.

---

## گام ۳ — بزرگ‌ترین صفحه: `ServerDetailScreen`

| صفحه | خطوط | فایل مقصد | نمادهای `internal` شده |
|---|---|---|---|
| `ServerDetailScreen` | ۱٬۱۵۶ | `ui/detail/ServerDetailScreen.kt` | ۱۵ (۱۳ تابع/مقدار + `ToolSheet` + `TermBg`) |

**نتیجهٔ تجمعی فاز F:** `MainActivity` از **۱۵٬۰۶۷** → **۱۱٬۹۶۱** خط (**−۳٬۱۰۶ خط، ۲۱٪ کوچک‌تر**). پنج صفحه با مجموع **۳٬۱۰۰ خط** بیرون آمده‌اند و **۴۲ نماد** `internal` شده‌اند (همان پکیج).

### خطای واقعی که قبل از فاجعه گرفته شد

شمارش آکولاد با `count('{') - count('}')` روی این صفحه **۱۲ خط** گزارش داد در حالی که تابع **۱٬۱۵۶ خط** است: آکولادهای داخل رشته‌ها (اسنیپت‌های شل) شمارش را زودتر به صفر می‌رسانند. اگر همان روش استفاده می‌شد، یک صفحهٔ نصفه‌بریده با کد کامپایل‌شونده و تست‌های سبز ساخته می‌شد — بدترین نوع رگرسیون خاموش.

- اسکنر تازه (`match_brace`) رشته‌ها، char literal، `//` و `/* */` را نادیده می‌گیرد.
- استخراج‌کننده حالا **assert می‌کند** فایل نوشته‌شده با همان بدنهٔ اصلی تمام می‌شود؛ بریدگی، خطا می‌دهد نه فایل.
- چهار استخراج قبلی با همین اسکنر دقیق بازبینی شدند: بدنه‌ها کامل و یکسان‌اند (تفاوت تنها در `private`→`internal`).

### دو اشتباه دیگر که ثبت شد

1. پاک‌سازی یک تلاش نیمه‌کاره، `ui/more/MoreComponents.kt` را حذف کرد؛ گیت‌ها فوراً گرفتند و از git برگشت داده شد.
2. یک اسکن نام‌محور، `PanelsScreen` (که هنوز منتقل نشده) و یک تابع extension را هم `internal` کرد؛ هر دو قبل از Commit برگشت داده شدند. درس: نوع اعلان را صریح تطبیق بده و اجازه نده اسکن نام، visibility صفحه‌ای را که هنوز منتقل نشده تغییر دهد.

### گیت‌ها

- **۵۷ گیت حضوری** از «دقیقاً در `MainActivity`» به «جایی در مجموعهٔ UI» منتقل شدند؛ گیت‌های ممنوعیت (`if banned in main`) دست‌نخورده ماندند.
- برش توابع از `"private fun NAME("` به `"fun NAME("` تغییر کرد تا `internal` شدن یک helper، گیت را نشکند.
- **دو گیت تازه:** هیچ خطی دو `import` روی یک خط نداشته باشد (همین باگ یک بار CI را قرمز کرد) و `MainActivity` باید هر صفحهٔ استخراج‌شده را import کند.
- بودجهٔ خط: ۱۳٬۸۵۰ → ۱۳٬۴۰۰ → ۱۳٬۱۵۰ → **۱۲٬۰۰۰**.

---

## گام ۴ — `BackupSection` و `MaintenanceSection`

| صفحه/بخش | خطوط بدنه | فایل مقصد | نمادهای `internal` شده |
|---|---|---|---|
| `BackupSection` | ۱٬۰۷۰ | `ui/backup/BackupSection.kt` | ۶ |
| `MaintenanceSection` | ۱٬۰۱۹ | `ui/maintenance/MaintenanceSection.kt` | ۱۱ |

**نتیجهٔ تجمعی فاز F:** `MainActivity` از **۱۵٬۰۶۷** → **۹٬۸۷۲** خط (**−۵٬۱۹۵ خط، ۳۴٪ کوچک‌تر**). هفت صفحه/بخش با مجموع **۵٬۱۸۴ خط بدنه** بیرون آمده‌اند و **۵۹ نماد** `internal` شده‌اند.

### سه شکست CI و علت واقعی هر کدام

| Run | خطا | ریشه |
|---|---|---|
| `53034717820` | `Unresolved reference: launchDetached` | اعلان `private suspend fun` بود و پاسِ `internal` کردن فقط `private fun` می‌شناخت |
| `53035113978` | `Unresolved reference: MaintenanceSection` + سه «Cannot infer a type» | یک `import` کهنه (`com.mrm.server.MaintenanceSection`) از زمان استخراج مانده بود؛ import بی‌مقصد، استنتاج نوع محل فراخوانی را می‌شکند و کامپایلر انگشت را به لامبداها نشان می‌دهد |
| `53035471763` | ✅ سبز | — |

### سه گیت تازه که همین کلاس خطا را می‌گیرند

1. **Borrowed-helper:** هر فایل زیر `ui/` که از یک اعلان `internal` در پکیج دیگر استفاده می‌کند باید آن را import کرده باشد (کامنت‌ها قبل از اسکن حذف می‌شوند تا اشارهٔ متنی، وابستگی شمرده نشود).
2. **Stale-import:** هر `import com.mrm.server.<pkg>.<Name>` باید به اعلانی اشاره کند که واقعاً در همان پکیج است — این همان خطایی بود که یک دور CI را سوزاند.
3. **Import hygiene:** دو import روی یک خط ممنوع؛ `MainActivity` باید هر صفحهٔ مستخرج را import کند.

### اصلاح گیت‌های موجود

پنج برش دستی `detail`/`home` (از `ServerDetailScreen` تا یک تابع بعدی) با گسترش مجموعه به چند فایل، صفحه‌های بی‌ربط را می‌بلعید و در یک گیت **ممنوعیت** مثبت کاذب می‌ساخت. همه به `ui_function("ServerDetailScreen")` تبدیل شدند که در تابع بعدی متوقف می‌شود. بودجهٔ خط: ۱۲٬۰۰۰ → **۹٬۹۰۰**.

---

## گام ۵ — خانوادهٔ پنل‌ها

| فایل | خطوط بدنه | مقصد |
|---|---|---|
| `PanelsScreen` | ۲۰۹ | `ui/panels/PanelsScreen.kt` |
| `PasarGuardWizard` | ۳۷۶ | `ui/panels/PasarGuardWizard.kt` |
| `ThreeXUiWizard` | ۳۷۷ | `ui/panels/ThreeXUiWizard.kt` |
| `GenericPanelWizard` | ۵۹۲ | `ui/panels/GenericPanelWizard.kt` |

**نتیجهٔ تجمعی فاز F:** `MainActivity` از **۱۵٬۰۶۷** → **۸٬۳۱۸** خط (**−۶٬۷۴۹، ۴۵٪ کوچک‌تر**؛ ۹۷ اعلان باقی مانده). یازده فایل مستخرج با مجموع **۶٬۷۳۸ خط بدنه**، همه بایت‌به‌بایت یکسان.

### گیت‌های تازه این دور چه گرفتند

سه نقص واقعی **قبل از CI** توسط گیت‌ها گرفته شد و اصلاح شد (نه خاموش):
- `launchDetached` در هر سه ویزارد بدون import استفاده شده بود؛
- `PanelsScreen` سه import کهنه از پکیج قدیمی داشت؛
- گیت «هر اعلان `internal` که از پکیج دیگر قرض گرفته می‌شود باید import شود» دقیقاً همین‌ها را نشان داد.

### یک تصمیم که «اطاعت» نبود، «قضاوت» بود

گیت اندازهٔ فونت در `ui/panels` همه‌جا ۱۲sp می‌خواهد؛ استخراج، دو خط **دستور مونواسپیس** با ۱۱sp را به این پوشه آورد. بزرگ‌کردنشان یک **تغییر بصری بدون بازبینی دستگاه** بود و شما در فاز B صریحاً متن مونو/ترمینال را روی ۱۱sp نگه داشتید. پس گیت اصلاح شد: خطی که خانوادهٔ فونت مونو ست می‌کند از قاعده مستثنی است، و بقیهٔ برچسب‌ها همچنان محافظت می‌شوند.

### شکست CI و علت

| Run | خطا | ریشه |
|---|---|---|
| `53037401430` | `Unresolved reference: pollBounded` و مقایسهٔ enum ناموفق | `pollBounded` یک `private suspend fun` بود و پاسِ `internal` هنوز `suspend` را نمی‌دید |
| `53037768187` | ✅ سبز | — |

ضمناً همان پاس یک بار دیگر تلاش کرد تابع extension با receiver `RowScope` را «`fun androidx`» بخواند؛ برگشت داده شد و الگو حالا بعد از نام، `(` می‌خواهد تا زنجیرهٔ receiver نتواند تطبیق بخورد.

### وضعیت باقی‌ماندهٔ `MainActivity` (۸٬۳۱۸ خط — ۹۷ اعلان)

| بلوک | خطوط |
|---|---|
| `TunnelWizard` | ۷۱۰ |
| `ServicesLogsSection` | ۴۷۲ |
| `OptimizationActions` | ۳۶۵ |
| `AddServerScreen` | ۳۵۰ |
| `SecuritySection` | ۳۲۹ |
| `HealthSection` | ۲۳۸ |
| `LockScreen` | ۲۳۰ |
| `MrmServerApp` (ناوبری) و کنترل‌های مشترک که باید بمانند | ~۲٬۰۰۰ |

---

## گام ۶ و ۷ — تانل، سرویس‌ها، امنیت، سلامت، قفل

| فایل | خطوط بدنه | مقصد |
|---|---|---|
| `TunnelWizard` | ۷۱۲ | `ui/tunnels/TunnelWizard.kt` |
| `ServicesLogsSection` | ۴۷۹ | `ui/services/ServicesLogsSection.kt` |
| `SecuritySection` | ۳۳۱ | `ui/security/SecuritySection.kt` |
| `HealthSection` | ۲۴۶ | `ui/health/HealthSection.kt` |
| `LockScreen` | ۲۳۲ | `ui/lock/LockScreen.kt` |

**نتیجهٔ تجمعی فاز F:** `MainActivity` از **۱۵٬۰۶۷** → **۶٬۳۱۹** خط (**−۸٬۷۴۸ خط، ۵۸٪ کوچک‌تر**؛ ۹۲ اعلان باقی مانده). **۲۰ فایل مستخرج** با مجموع **۸٬۵۴۴ خط بدنه**، همه بایت‌به‌بایت یکسان، همه گیت‌ها سبز.

### اسکریپت استخراج، حالا درس‌آموخته

سه باگ تکرارشوندهٔ دورهای قبل در اسکریپت اصلاح شد و **این دو گام بدون شکست CI** پیش رفتند:
- `suspend`/`inline`/`operator`/`infix`/`tailrec` قبل از اعلان شناخته می‌شوند؛
- نام باید بعد از خودش جداکننده داشته باشد، پس زنجیرهٔ receiver دیگر «`fun androidx`» خوانده نمی‌شود؛
- assert بایت‌به‌بایت + assert «دو import روی یک خط» داخل خود اسکریپت.

### گیت‌ها همان چیزی را گرفتند که باید

- **Stale-import:** `TunnelsScreen` هنوز `com.mrm.server.TunnelWizard` را import می‌کرد و `SettingsScreen` هنوز `com.mrm.server.SecuritySection` — هر دو حذف/اصلاح شدند.
- **Borrowed-helper:** `SettingsScreen` پس از استخراج، `SecuritySection` را از پکیج جدید می‌خواست و import نداشت.
- دو گیت که رشتهٔ `private val AppBackground = …` را پین کرده بودند، حالا **اعلان** را می‌سنجند نه کلیدواژهٔ visibility را (helper مشترک باید از فایل‌های دیگر قابل دسترسی باشد).

### وضعیت باقی‌ماندهٔ `MainActivity` (۶٬۳۱۹ خط — ۹۲ اعلان)

| بلوک | خطوط |
|---|---|
| `OptimizationActions` | ۳۶۵ |
| `AddServerScreen` | ۳۵۰ |
| `UpdateOverviewCard` / `UfwRulesMenu` / `OptimizationOperationCard` | ۲۰۴ / ۱۸۹ / ۱۷۶ |
| `PasarGuardManageActions` / `OperationCardShell` / `PanelDetail` | ۱۷۲ / ۱۵۵ / ۱۴۲ |
| `MrmServerApp` (ناوبری)، داک، کنترل‌های مشترک، دیالوگ‌ها، مدل‌های نمایشی | ~۴٬۵۰۰ |

از این نقطه به بعد، بلوک‌های باقی‌مانده کوچک‌اند و چندتایی با هم معنا دارند (خانوادهٔ آپدیت، خانوادهٔ بهینه‌سازی، دیالوگ‌های مشترک) — ادامه در گام ۸.

---

## گام ۸ — خانوادهٔ بهینه‌سازی/آپدیت و `AddServerScreen`

| فایل | خطوط بدنه | مقصد |
|---|---|---|
| `OptimizationActions` | ۳۶۷ | `ui/optimize/OptimizationActions.kt` |
| `OptimizationOperationCard` | ۱۷۸ | `ui/optimize/OptimizationOperationCard.kt` |
| `UpdateOverviewCard` | ۲۰۶ | `ui/update/UpdateOverviewCard.kt` |
| `OperationCardShell` | ۱۶۴ | `ui/update/OperationCardShell.kt` |
| `AddServerScreen` | ۳۵۲ | `ui/servers/AddServerScreen.kt` |

**نتیجهٔ تجمعی فاز F:** `MainActivity` از **۱۵٬۰۶۷** → **۵٬۰۵۲** خط (**−۱۰٬۰۱۵ خط، ۶۶٪ کوچک‌تر**؛ ۸۷ اعلان باقی مانده). **۲۵ فایل مستخرج**، همه بایت‌به‌بایت یکسان، CI سبز (`53041106372`، ۲۱۰ تست).

### درسی که این دور گران تمام شد: «صفحه» از «تابع» بزرگ‌تر است

سه گیت که یک صفحه را با بدنهٔ یک تابع می‌سنجیدند شکستند:
- شمارش `title = "میرور"` که به `MirrorMenu` رفته بود؛
- عناصر مرحلهٔ ۱ و ۲ بهینه‌سازی که در `DnsMenu`/`TelegramAlertMenu`/`QdiscMenu` هستند؛
- قاب کارت عملیات که به فایل خودش منتقل شد.

راه‌حل، **تضعیف گیت نبود**: هر گیت یک «حوزهٔ صفحه» صریح گرفت
(`UpdateActions + MirrorMenu + UpdateUnavailableCard` و `OptimizationActions + DnsMenu + TelegramAlertMenu + QdiscMenu`). گیت‌های حضوری و ممنوعیت هر دو روی همان حوزه می‌مانند، پس سخت‌گیری نه‌کم شد و نه با ریختن همه‌چیز در یک مجموعه، یک ممنوعیت تصادفی پاس شد.

سه import کهنه هم به پکیج‌های جدید اشاره داده شدند (`OptimizationActions`, `OptimizationOperationCard`, `UpdateOverviewCard`).

### وضعیت باقی‌ماندهٔ `MainActivity` (۵٬۰۵۲ خط — ۸۷ اعلان)

بزرگ‌ترین بلوک‌های باقی‌مانده دیگر از ۲۰۰ خط عبور نمی‌کنند: `UfwRulesMenu` (۱۸۹)، `PasarGuardManageActions` (۱۷۲)، `PanelDetail` (۱۴۲)، `UpdateActions` (۱۳۴)، `SshLoginAlertMenu` (۱۲۱)، `FirewallActions` (۱۱۸). بقیه: `MrmServerApp` (ناوبری)، داک، کنترل‌های مشترک، دیالوگ‌ها و مدل‌های نمایشی که **باید بمانند**.

---

## گام ۹ (پایانی) — خانوادهٔ فایروال و پنل/آپدیت

| پکیج | فایل‌ها | خطوط بدنه |
|---|---|---|
| `ui/firewall/` | `UfwRulesMenu` (۱۹۷)، `FirewallActions` (۱۲۸)، `SshLoginAlertMenu` (۱۲۸)، `Fail2banIgnoreMenu` (۱۱۹)، `TelegramAlertMenu` (۱۱۸)، `Fail2banBannedMenu` (۹۲) | ۷۸۲ |
| `ui/panels/` | `PanelDetail` (۱۴۴)، `PasarGuardManageActions` (۱۸۰) | ۳۲۴ |
| `ui/update/` | `UpdateActions` (۱۳۶)، `UpdateOperationCard` (۱۱۵)، `UpdateConfirmation` (۱۱۴) | ۳۶۵ |

**بستن فاز F:**

| سنجه | قبل | بعد |
|---|---|---|
| خطوط `MainActivity.kt` | ۱۵٬۰۶۷ | **۳٬۵۸۱** (**−۷۶٪**) |
| اعلان‌های top-level در آن | ۱۴۴ | ۷۶ |
| پکیج‌های `ui/` | ۵ | **۱۸** |
| فایل‌های مستخرج در فاز F | ۰ | **۳۶** |
| تست واحد | ۲۱۰ | ۲۱۰ (۰ شکست در همهٔ گام‌ها) |
| تست UI (کامپایل‌شده) | ۰ | ۴ |

هیچ تابعی در `MainActivity` بزرگ‌تر از ۱۰۸ خط نیست؛ بودجهٔ خط به گیت ۳٬۶۰۰ تبدیل شد.

### آنچه عمداً در `MainActivity` ماند

`MrmServerApp` (ناوبری و `when (screen)`)، `HorizontalDock`، کنترل‌های مشترک (`Button`/`Field`/`DetailRow`/…)، پالت رنگ، ریشهٔ تم و دیالوگ‌های کوچک. این‌ها **نقطهٔ اتصال** برنامه‌اند؛ بیرون بردنشان فقط یک فایل ناوبری دیگر می‌ساخت.

### اخطارهای باقی‌مانده (صادقانه)

- استخراج، behavior را ثابت نگه داشت اما **تست دستگاهی برای صفحه‌های مستخرج نوشته نشد**؛ ۴ تست موجود فقط کنترل‌های مشترک را می‌سنجند و **اجرا نشده‌اند**.
- ۹۵۵ خط از `MainActivity` import و ریشهٔ layout است؛ این عدد با استخراج بیشتر کوچک نمی‌شود و طبیعی است.
- ۱٬۸۱۹ رشتهٔ فارسی همچنان inline است.

---

## ۵. مسیر قرمز شدن CI (صادقانه)

این استخراج چهار بار CI را قرمز کرد و هر بار علت واقعی از لاگ CI استخراج شد:

| Run | خطا | ریشه |
|---|---|---|
| `53021840681` | `Unresolved reference: FileManager, CredentialVault, JschSshClient, MrmColors…` | اسکریپت import، نام‌های موجود در **زیرپکیج‌ها** را با پیشوند `com.mrm.server.` وارد کرده بود |
| `53022752330` | `Unresolved reference: rememberSaveable, rememberLauncherForActivityResult, withContext, blockedByServerLock` | فیلتر «فقط importهای استفاده‌شده» برخی نمادها را جا انداخت |
| `53023110952` | `Unresolved reference: blockedByServerLock` | هم‌پکیج بودن، نیاز به import صریح ندارد مگر از پکیج دیگر — که این‌جا همین‌طور است |
| `53023468163` | ✅ سبز | — |

درس ثبت‌شده: بازسازی import با حدس، سه دور CI سوخت؛ راه‌حل نهایی، حل قطعی نام→پکیج از خود سورس و حمل مجموعهٔ کامل importهای `MainActivity` بود (import بلااستفاده فقط warning است).

---

## ۶. نتایج تست‌ها

| مورد | نتیجه |
|---|---|
| `python3 tools/check.py` | `gates OK` |
| `:app:testReleaseUnitTest` | **۲۱۰ تست، ۰ شکست، ۰ skip** |
| `:app:assembleRelease` | موفق |
| `:app:assembleDebugAndroidTest` | موفق (کامپایل تست‌های UI) |
| تست‌های دستگاهی **اجرا** | ❌ اجرا نشده — job امولاتور وجود ندارد |

---

## ۷. وضعیت Build

هر دو APK ساخته می‌شوند: `release` (محصول) و `debugAndroidTest` (APK تست). وابستگی‌های تازه فقط در کانفیگ تست هستند (`androidTestImplementation`, `debugImplementation`)، پس در APK نهایی هیچ چیزی اضافه نمی‌شود.

---

## ۸. بررسی Regression

- **رفتار صفحهٔ فایل‌ها:** بدنه بایت‌به‌بایت یکسان است؛ تنها تفاوت سطح دسترسی. ۲۱۰ تست واحد سبز و هر دو APK ساخته می‌شوند.
- **گیت‌های موجود:** همه سبز؛ آن‌هایی که متن `MainActivity` را می‌خواندند حالا دو فایل را می‌خوانند (سخت‌گیری کم نشد).
- **گیت بودجهٔ خط:** اگر کسی صفحه را به `MainActivity` برگرداند، CI قرمز می‌شود.
- **وابستگی‌های تست:** در release شریک نیستند.

---

## ۹. میزان پیشرفت

| فاز | وضعیت |
|---|---|
| ۰ پایهٔ اجرایی | ✅ |
| A رنگ | ✅ |
| B دسترس‌پذیری | ✅ |
| C تایپوگرافی | ✅ |
| D حرکت | ✅ |
| E واکنش‌گرایی | ✅ |
| **F معماری + QA (گام ۱ تا ۹)** | ✅ **بسته شد: ۳۶ فایل مستخرج + androidTest؛ `MainActivity` ۷۶٪ کوچک‌تر (۱۵٬۰۶۷ → ۳٬۵۸۱)** |
| F گام‌های بعد | ⏳ `ServerDetailScreen` / `PanelsScreen` / `MoreScreen`، اجرای تست‌های دستگاهی روی دستگاه، انتقال رشته‌ها به `strings.xml` |

از ۲۳ مشکل ممیزی: **H4 (شکاف QA) اکنون نیمه‌بسته** — زیرساخت و ۴ تست UI وجود دارد، اما اجرای دستگاهی هنوز انجام نشده.

---

## ۱۰. پیشنهاد فاز بعدی

1. **اجرای تست‌های دستگاهی** (تنها راه بستن H4): روی گوشی با `./gradlew :app:connectedDebugAndroidTest` یا با تأیید شما یک job امولاتور در CI.
2. **انتقال ۱٬۸۱۹ رشتهٔ فارسی به `strings.xml`** — گام بعدی پیشنهادی؛ با همین روش (گیت + Commit کوچک) و بدون تغییر متن.
3. صفحه‌های مستخرج حالا تست‌پذیرند: پیشنهاد نوشتن ۵ تست Compose برای جریان‌های بحرانی (باز شدن فایل‌ها، لغو عملیات، خطای اتصال، چرخش، قفل برنامه).
2. **اجرای واقعی تست‌های دستگاهی:** یا روی گوشی خودتان با `./gradlew :app:connectedDebugAndroidTest`، یا با افزودن یک job امولاتور (هزینهٔ CI بیشتر — نیازمند تأیید شما).
3. **جابه‌جایی ۱٬۸۱۹ رشتهٔ فارسی inline به `strings.xml`** — بزرگ‌ترین کار باقی‌ماندهٔ دسترس‌پذیری/بین‌الملل‌سازی؛ پیشنهاد می‌کنم بعد از پایان استخراج صفحه‌ها انجام شود.
