# گزارش فاز ۲.۲.۱ — اصلاح معنای timeout، سناریوهای شروع FGS و سیاست قفل R9

- **مبنا:** `PHASE-2.2-REPORT.md` (دست‌نخورده) و پیش از آن `PHASE-2.1-REPORT.md` / `PHASE-2-VALIDATION-REPORT.md` / `PHASE-2-REPORT.md` (همه دست‌نخورده).
- **دامنه:** فقط سه اصلاح مشخص — (۱) تفسیر callbackهای timeout، (۲) ادعای نادرست دربارهٔ شروع `dataSync` در Android 15، (۳) سیاست R9 برای عملیات مخرب متعارض — به‌همراه بخش چهارم (ریسک مرگ Process، فقط مستندسازی). بدون بازطراحی، بدون dependency تازه، بدون تغییر چیدمان UI، بدون commit/push.
- **محیط:** JDK / Android SDK / Gradle / `kotlinc` / `adb` / دسترسی Maven در این محیط نیست. تنها ابزار اجرایی `python3 tools/check.py` است. هیچ تست Kotlin یا دستگاهی اجرا نشده و PASS اعلام نمی‌شود.

---

## ۱) اصلاحات callbackهای timeout

### واقعیت API (مبنا: مستندات رسمی Android)

| callback | API | نوع سرویس مربوط |
|---|---|---|
| `Service.onTimeout(int startId)` | **API 34 (Android 14)** | فقط `FOREGROUND_SERVICE_TYPE_SHORT_SERVICE` |
| `Service.onTimeout(int startId, int foregroundServiceType)` | **API 35 (Android 15)** | `dataSync` (و انواع دیگر)؛ `foregroundServiceType` نوعی است که سهمیه‌اش تمام شده |

### وضعیت سورس پیش از این اصلاح (`OperationService.kt`)

هر دو override وجود داشت، اما کامنت‌ها **نادرست** بودند: ادعا می‌شد callback تک‌آرگومانی هم مسیر `dataSync` را می‌پوشاند و «Android 15 این نوع را از طریق overload دودسته‌ای گزارش می‌کند؛ هر دو به همین‌جا می‌رسند». این با مستندات نمی‌خواند و می‌توانست پوشش واقعی timeout را مبهم کند.

### وضعیت پس از اصلاح

| callback | متن/نقش در کد فعلی | نتیجه |
|---|---|---|
| `onTimeout(startId: Int)` | صریحاً «API 34، فقط `SHORT_SERVICE`» مستند شد. این سرویس `dataSync` است و هرگز `shortService` نیست، پس این callback برای **پوشش timeout این پروژه استفاده نمی‌شود**. | نگه داشته شد، **نه به‌عنوان پوشش `dataSync`** — حذف نشد چون: تنها ورودی دیگر timeout سیستم روی یک FGS است، به همان handler امن می‌رود، و حذف یک callback سیستمی تصمیمی نیست که باید شتاب‌زده گرفته شود. تصمیم و دلیلش مستند است. |
| `onTimeout(startId: Int, fgsType: Int)` | صریحاً «API 35 = callback واقعی `dataSync` در Android 15» مستند شد؛ `fgsType` همیشه `FOREGROUND_SERVICE_TYPE_DATA_SYNC` است. | **پوشش واقعی timeout سهمیه** فقط از این مسیر می‌آید. |

هر دو به `handleForegroundTimeout()` می‌رسند.

### چند ثانیه برای `stopSelf()`؟

مستندات Android 15 برای این حالت «چند ثانیه» (a few seconds) مهلت می‌دهد و اگر برنامه در این فاصله `stopSelf()` را صدا نزند، پلتفرم فرآیند را با خطای timeout خاتمه می‌دهد؛ عدد ثابتی به‌صورت یک ثابت عمومی منتشر نشده است. بنابراین طراحی به‌جای تکیه بر یک عدد، «فوراً و بدون کار سنگین» است:

```kotlin
private fun handleForegroundTimeout() {
    runCatching { OperationCenter.onForegroundTimeout() }  // فقط حافظه، بدون suspend/شبکه
    finishService()                                        // stopForeground + stopSelf
}
```

- **هیچ عملیات طولانی، شبکه‌ای یا مسدودکننده‌ای پیش از توقف سرویس اجرا نمی‌شود.** `OperationCenter.onForegroundTimeout()` صرفاً چند نوشتن در نقشهٔ درون‌حافظهٔ رجیستری و یک `runCatching { notifier.unavailable() }` است؛ هیچ SSH، `delay`، `runBlocking` یا `Thread.sleep` ندارد. این ادعا فقط حرف نیست: گیت `tools/check.py` بدنهٔ همین تابع را با فهرست ممنوعه (`Jsch`, `Ssh`, `Thread.sleep`, `runBlocking`, `delay(`, `exec(`) اسکن می‌کند و در صورت وجود هر یک خطا می‌دهد.
- `runCatching` دور به‌روزرسانی وضعیت، تا یک خطای غیرمنتظره نتواند سرویس را از مهلت پلتفرم رد کند.

### «توقف سرویس» = «توقف فرمان SSH» نیست

`finishService()` فقط foreground service را برمی‌دارد و نوتیفیکیشن را حذف می‌کند. فرمان روی سرور:
- برای عملیات detached (نگهداری، بکاپ، نصب پنل/تانل) با `nohup … &` / `setsid … &` ادامه می‌یابد؛
- برای انتقال‌های زندهٔ JSch، با بسته‌شدن سوکت وضعیت نامعلوم می‌شود.

به همین دلیل callback هرگز SUCCEEDED ثبت نمی‌کند، کار را «تمام‌شده» اعلام نمی‌کند و عملیات را UNKNOWN می‌گذارد تا کاربر با «بررسی دوباره» تعیین تکلیف کند.

### اصلاح گیت

پیش از این، گیت فقط وجود **هر یک** از دو امضا را می‌خواست و وجود `onTimeout(startId)` به‌تنهایی می‌توانست به‌غلط «پوشش timeout» تلقی شود. اکنون:

- برای `targetSdk>=35` + نوع `dataSync`: **الزام** وجود `override fun onTimeout(startId: Int, fgsType: Int)`؛
- الزام اینکه هر دو callback به `handleForegroundTimeout()` برسند (`count >= 3` = تعریف + دو فراخوانی)؛
- الزام `runCatching { OperationCenter.onForegroundTimeout() }` و وجود `OperationCenter.onForegroundTimeout()`؛
- اسکن بدنهٔ handler برای کار مسدودکننده؛
- اگر امضای تک‌آرگومانی وجود دارد، فایل **باید** آن را به‌عنوان `SHORT_SERVICE`/API 34 مستند کند (وگرنه خطا).

---

## ۲) اصلاح سناریوهای شروع Foreground Service

### مسیرهای واقعی شروع سرویس در سورس (استخراج‌شده، نه فرضی)

`ForegroundOperationNotifier.sync()` تنها جایی است که سرویس را بالا می‌آورد:

- اگر سرویس قبلاً بالا آمده باشد: `context.startService(intent)` (فقط به‌روزرسانی).
- وگرنه: `ContextCompat.startForegroundService(context, intent)`.

`sync()` از سه مسیر واقعی صدا زده می‌شود:

1. `OperationCenter.launch()` → `syncNotifier(force = true)` — یعنی **همیشه از یک کلیک کاربر در صفحهٔ visible** (تنها جایی که عملیات شروع می‌شود).
2. `finally` هر عملیات (پایان/لغو/خطا) → `syncNotifier(force = true)`.
3. `OperationSession.update()` → `OperationCenter.notifyProgress()` → `syncNotifier(force = false)` (با dedupe امضای وضعیت).

`startForeground` فقط در `OperationService.startOrUpdate()` صدا زده می‌شود (بلافاصله در `onStartCommand`).

**هیچ receiver در Manifest وجود ندارد** (`grep -c "<receiver"` = ۰) و هیچ مسیری از `BOOT_COMPLETED` سرویس را شروع نمی‌کند. هیچ مسیر دیگری (AlarmManager/JobScheduler/WorkManager برای عملیات) وجود ندارد.

### اصلاح ادعای گزارش ۲.۲

ادعای نادرست گزارش قبلی این بود: «از Android 15 شروع `dataSync` FGS از پس‌زمینه به‌طور کلی ممنوع است». **این ادعا باطل است.** تفکیک درست:

1. **محدودیت عمومی شروع FGS از پس‌زمینه از Android 12 (API 31):** اگر برنامه در پس‌زمینه باشد و هیچ exemption نداشته باشد، `startForegroundService()` استثنای `ForegroundServiceStartNotAllowedException` می‌دهد. این محدودیت **عمومی** است و به `dataSync` یا Android 15 محدود نیست.
2. **محدودیت ویژهٔ Android 15 برای `dataSync`:** مربوط به شروع از **`BOOT_COMPLETED` broadcast receiver** است (برنامه‌های targetSdk 35 نمی‌توانند چند نوع FGS از جمله `dataSync` را از receiver راه‌اندازی بوت شروع کنند). **هیچ ممنوعیت کلی روی همهٔ شروع‌های پس‌زمینهٔ `dataSync` در Android 15 وجود ندارد** و در این پروژه هم اصلاً receiver بوت وجود ندارد، پس این محدودیت خاص به این اپ اعمال نمی‌شود.
3. **سهمیهٔ ۶ ساعتهٔ Android 15** (بخش ۳) جدا از موضوع شروع است: مربوط به مدت اجرای `dataSync` است.

### exemptionها (فقط موارد واقعی موجود در سورس)

| exemption | در این پروژه؟ |
|---|---|
| برنامه در foreground / پنجرهٔ visible دارد | **بله** — تنها تکیه‌گاه واقعی: هر عملیات از کلیک در Compose شروع می‌شود |
| exemptionهای بوت، آلارم، موقعیت، media، `SYSTEM_ALERT_WINDOW` و … | **خیر** — هیچ کدی برای این‌ها وجود ندارد و ادعا هم نمی‌شود |

### رفتار در صورت شکست شروع (واقعی در سورس)

`ForegroundOperationNotifier.sync()` فراخوانی را در `runCatching` دارد و در شاخهٔ شکست:

```kotlin
refusedId = lastAttemptId
started = false
```

- **fallback مشخص:** عملیات در `OperationCenter` ادامه می‌یابد و پیشرفتش درون برنامه دیده می‌شود؛ فقط نوتیفیکیشن/سرویس را نداریم.
- **بدون وضعیت ناسازگار:** سرویس نیمه‌بالا نمی‌ماند (`started` همچنان false است و وضعیت عملیات دست نمی‌خورد).
- **بدون موفقیت کاذب:** نتیجه فقط از بلوک عملیات ثبت می‌شود و `registry.finish` روی وضعیت پایانی اثر ندارد.
- **بدون تلاش مجدد بی‌نهایت:** `refusedId` برای همان شناسهٔ عملیات، همهٔ tickهای بعدی را کوتاه می‌کند؛ یک عملیات *دیگر* (شناسهٔ تازه) یک بار دیگر تلاش می‌کند. دو محل ثبت آن (شکست `startForeground` در سرویس و شکست `startForegroundService` در نوتیفایر) در گیت الزام شده‌اند.

---

## ۳) وضعیت سهمیهٔ timeout (Android 15)

- **شرط اعمال، برقرار است:** نوع سرویس `dataSync` است و `targetSdk = 35`.
- سهمیه: **۶ ساعت در هر پنجرهٔ ۲۴ ساعته**، و این سهمیه **میان همهٔ سرویس‌های `dataSync` برنامه مشترک است** (نه به‌ازای هر سرویس/نمونه).
- بر اساس مستندات Android 15، شمارندهٔ سهمیه با **بازگشت برنامه به foreground** ریست می‌شود. (این مورد از مستندات نقل می‌شود؛ در این محیط دسترسی به developer.android.com نبود و دوباره‌تأیید آنلاین انجام نشد.)
- پایان سهمیه → `onTimeout(startId, fgsType)` (بخش ۱) → ثبت UNKNOWN + توقف فوری سرویس + مسدودشدن عملیات حساس بعدی تا بررسی تازه.
- **ارتباط عملی با این پروژه پایین است:** بلندترین عملیات‌های درون‌برنامه‌ای کران دارند — نگهداری حداکثر ۲۰۰ × ۳ ثانیه ≈ **۱۰ دقیقه**، نصب‌ها حداکثر ۷۲۰ × ۵ ثانیه ≈ **۶۰ دقیقه**، آپلود حداکثر ۱۰۰ مگابایت. یعنی حتی بدترین حالت هم یک‌دهم سهمیه است؛ callback نقش «تور ایمنی» دارد، نه مسیر روزمره.

---

## ۴) سیاست نهایی R9

### تغییر نسبت به ۲.۲

در ۲.۲ فقط عملیات **IRREVERSIBLE** درخواست‌کننده مسدود می‌شد؛ بنابراین یک `DESTRUCTIVE` (حذف فایل، دستور دلخواه ترمینال) می‌توانست روی همان سروری شروع شود که یک آپگرید/ری‌استور UNKNOWN دارد. این با الزام فاز ۲.۲.۱ نمی‌خواند و اصلاح شد.

### قاعدهٔ نهایی (پیاده‌سازی‌شده)

```
قفل سرور: رکوردی که impact.isSensitive است (DESTRUCTIVE یا IRREVERSIBLE)
          و در حال اجراست  یا  UNKNOWNِ بازبینی‌نشده داخل TTL
درخواست‌کننده مسدود می‌شود اگر impact.requiresCleanServer باشد
          ⇒ همهٔ رده‌ها به‌جز READ_ONLY  (READ_ONLY = false، بقیه = true)
```

| ردهٔ درخواست‌کننده | در برابر UNKNOWN حساس سرور | در برابر عملیات حساس در حال اجرا | دلیل |
|---|---|---|---|
| `READ_ONLY` | **مجاز** | **مجاز** | مسیر بازیابی (probe/لاگ/سلامت) باید همیشه باز باشد |
| `REVERSIBLE` | **مسدود** | **مسدود** | «برگشت‌پذیر» فقط اثر خودش را پوشش می‌دهد؛ نمی‌توان اثبات کرد با فرمانی که ممکن است هنوز در حال اجرا باشد تعارض ندارد |
| `DESTRUCTIVE` | **مسدود** | **مسدود** | حذف/بازنویسی روی آپگریدِ UNKNOWN همان ترکیب جبران‌ناپذیر است |
| `IRREVERSIBLE` | **مسدود** | **مسدود** | الزام صریح R9 |

مطابقت با الزامات درخواست:

| # | الزام | تحقق |
|---|---|---|
| ۱ | READ_ONLY مجاز | `requiresCleanServer == false` برای READ_ONLY؛ تست `readOnlyRecoveryPathsAreNeverBlocked` |
| ۲ | DESTRUCTIVE/IRREVERSIBLE متعارض مسدود | `impact.requiresCleanServer` در `begin()`؛ تست‌های `destructiveWorkIsRefusedByAnUnknownSensitiveOperation` و `destructiveWorkIsRefusedWhileASensitiveOperationIsRunning` |
| ۳ | REVERSIBLE فقط با اثبات عدم تعارض | مسدود تا وقتی سرور از عملیات حساس پاک نشود؛ تست `reversibleWorkIsRefusedUntilTheServerStateIsChecked` |
| ۴ | سرورهای دیگر آزاد | فیلتر روی `serverId`؛ تست `anotherServerIsNotAffected` |
| ۵ | آزادسازی با بررسی تازه | `clearUnknownForServer()` از چهار مسیر واقعی (probe نگهداری، «بررسی دوباره»، probe بکاپ، بررسی سلامت) |
| ۶ | TTL اثبات پایان نیست | TTL فقط مسدودسازی را برمی‌دارد؛ فاز UNKNOWN و `reviewedAtMillis == null` می‌ماند؛ تست `theTtlStopsBlockingButNeverCountsAsProof` |
| ۷ | مسیر بازیابی و نبود قفل دائمی | همان چهار مسیر + سقف ۳۰ دقیقه |
| ۸ | پرهیز از قفل بیش‌ازحد | READ_ONLY همیشه آزاد؛ سرورهای دیگر مستقل؛ رکوردهای غیرحساس هیچ‌وقت قفل نمی‌کنند؛ قفل شدیدترین حالت ۳۰ دقیقه |

### «اگر نوع عملیات قابل تشخیص نیست»

رده‌بندی در محل شروع با فرمان واقعی تعیین می‌شود و `impact` در `rememberOperationHost` **الزامی** است (۲۱ میزبان). برای مواردی که ماهیت فرمان قابل دانستن نیست، محافظه‌کارانه‌ترین ردهٔ غیرقطعی انتخاب شده و مستند است: `terminal` = `DESTRUCTIVE` (فرمان دلخواه کاربر).

### پیام‌دهی (بدون تغییر UI)

گسترش قفل باعث می‌شود درخواست‌هایی که قبلاً هرگز رد نمی‌شدند، حالا رد شوند. برای اینکه هیچ صفحه‌ای «بی‌صدا هیچ‌کار نکند»، یک متن مشترک اضافه شد:

```kotlin
private fun blockedByServerLock(start: OperationStart): String?
```

و در **۱۴ نقطهٔ شروع تغییردهنده** به‌کار رفت (حذف بکاپ، عملیات سرویس، عملیات فایل، ترمینال، اکشن PasarGuard، ۳ نصب پنل، نصب تانل، مدیریت تانل، و چهار انتقال بکاپ/فایل که پیامشان هم اصلاح شد تا «یک انتقال دیگر» نگوید وقتی مانع یک آپگرید است). پیام دو حالت را تفکیک می‌کند: «عملیات حساس دیگر در حال اجراست» و «وضعیت عملیات قبلی نامعلوم است؛ اول «بررسی دوباره» را بزن». گیت تعداد این نقاط را الزام می‌کند.

---

## ۵) محدودیت مرگ Process (فقط مستندسازی — بدون persistence/WorkManager)

بررسی واقعی سورس:

1. **رجیستری کاملاً درون‌حافظه است.** `OperationCenter.registry = OperationRegistry()` یک شئ process-scoped است؛ در `app/src/main/java/com/mrm/server/operation/` هیچ نوشتن روی دیسک، `SharedPreferences`، vault یا فایل وجود ندارد (`grep` روی `vault.put|writeText|SharedPreferences|ObjectOutputStream` = خالی). `ProcessStateRegistry` (وضعیت صفحه‌ها) هم درون‌حافظه است.
2. **نتیجه:** با مرگ فرآیند، **همهٔ رکوردها از جمله قفل UNKNOWN از بین می‌روند**. هیچ قفل پایداری بعد از مرگ Process وجود ندارد و ادعایی هم نمی‌شود. اگر فرمان روی سرور ادامه داشته باشد، اجرای بعدی اپ هیچ‌چیز از آن نمی‌داند و می‌تواند عملیات حساس تازه‌ای روی همان سرور شروع کند.
3. **آیا فرمان SSH بعد از مرگ Process ادامه می‌یابد؟**
   - **بله برای عملیات detached:** اسکریپت‌ها با `nohup bash … >/dev/null 2>&1 </dev/null &` (`ShellQuote.kt:203`) و `setsid bash -c … &` (`Panels.kt:1100`) اجرا می‌شوند؛ این‌ها به اتصال SSH وابسته نیستند و بعد از مرگ اپ روی سرور ادامه می‌دهند (نگهداری، بکاپ، نصب پنل/تانل).
   - **برای انتقال‌های زنده (JSch) و ترمینال:** اتصال با مرگ فرآیند قطع می‌شود؛ سرنوشت دقیق فرمان سمت سرور تضمین‌شده نیست. آنچه تضمین می‌شود فقط شکل فایل مقصد است: آپلودها با staging + تأیید اندازه + rename اتمیک کار می‌کنند، پس در بدترین حالت یک فایل موقت `/tmp/…part` می‌ماند و هرگز فایل ناقص زیر نام نهایی ظاهر نمی‌شود (فاز ۲.۱، `Backup.finalizeUploadCommand` و `FileManager.transferCommand`).
4. **پس چه چیزی درست است و چه چیزی نه:** قفل R9 برای «زندگی همین فرآیند» طراحی شده و در همان محدوده معتبر است. هیچ تضمین ایمنی بین‌پروسه‌ای یا بین‌ری‌بوت‌ی ادعا نمی‌شود. رفع کامل این ریسک نیازمند persistence (ثبت رکورد عملیات و وضعیت UNKNOWN روی دیسک) یا WorkManager است که **در این مرحله ممنوع** بوده و انجام نشده.

---

## ۶) تست‌های نوشته‌شده و اجراشده

### نوشته/به‌روزشده (اجرا نشده‌اند)

`app/src/test/java/com/mrm/server/OperationServerLockTest.kt` — **۱۶ تست** (۲ تست از ۲.۲ معکوس/بازنویسی شد و ۲ تست تازه اضافه شد):

- `onlyReadOnlyIsExemptFromTheCleanServerRule` — قرارداد `isSensitive` / `requiresCleanServer`.
- `reversibleWorkIsRefusedUntilTheServerStateIsChecked` — REVERSIBLE مسدود می‌شود و **بعد از بررسی تازه** مجاز می‌شود.
- `destructiveWorkIsRefusedByAnUnknownSensitiveOperation` — حذف فایل و ترمینال در برابر UNKNOWN مسدود می‌شوند (همان موردی که در ۲.۲ مجاز بود).
- `destructiveWorkIsRefusedWhileASensitiveOperationIsRunning` — نصب در حال اجرا؛ خواندن هم‌زمان مجاز است.
- `nonSensitiveRecordsNeverHoldTheServer` — رکورد REVERSIBLE مانع نمی‌شود.
- به‌علاوه تست‌های قبلی: قفل بین‌خانواده‌ای، عدم اثر روی سرور دیگر، آزادسازی با بررسی تازه، رفتار TTL، عدم قفل در FAILED/SUCCEEDED، `AlreadyRunning`، و `keepsServerLocked`.

`OperationOutcomeTest` (۱۷ تست) و `OperationRegistryTest` (۱۶ تست) بدون تغییر باقی ماندند تا معنای فاز ۲.۱ حفظ شود.

### واقعاً اجراشده

```
$ python3 tools/check.py
gates OK
$ echo $?
0
```

در همین اجرا این موارد واقعاً سنجیده شدند (همه در `tools/check.py`):

- SDKها: `minSdk=26`، `targetSdk=35`، `compileSdk=35`، `targetSdk == compileSdk`.
- Manifest: اعلام `OperationService` با `foregroundServiceType="dataSync"`، `exported=false`، و هر دو permission `FOREGROUND_SERVICE` و `FOREGROUND_SERVICE_DATA_SYNC`.
- تطابق نوع زمان اجرا با Manifest (`FOREGROUND_SERVICE_TYPE_DATA_SYNC`).
- **callback درست timeout:** الزام `onTimeout(startId, fgsType)` برای `dataSync`/API 35؛ عدم پذیرش پوشش با امضای تک‌آرگومانی؛ الزام مستندسازی `SHORT_SERVICE` برای امضای تک‌آرگومانی؛ الزام مسیر مشترک `handleForegroundTimeout()`؛ الزام `runCatching { OperationCenter.onForegroundTimeout() }`؛ و اسکن بدنهٔ handler در برابر کار مسدودکننده.
- مسیرهای شروع FGS و fallback بدون تکرار (`refusedId = lastAttemptId` در دو محل) و استناد به `ForegroundServiceStartNotAllowedException`.
- R9: وجود `keepsServerLocked`، استفاده از `impact.isSensitive` و `impact.requiresCleanServer`، `val requiresCleanServer` و `get() = this != READ_ONLY` در `OperationImpact`، وجود `clearUnknownForServer`، طبقه‌بندی هر ۲۱ میزبان، ۴ مسیر بازیابی، و الزام `blockedByServerLock` در ۱۵ محل (تعریف + ۱۴ استفاده).
- بررسی تعادل براکت/پرانتز روی فایل‌های تغییرکرده: `ok`.

**اجرا نشده:** همهٔ تست‌های Kotlin (نیاز به JDK/Gradle)، build، lint، و هر سناریوی دستگاهی (timeout سهمیهٔ `dataSync`، شروع FGS از پس‌زمینه، لغو از نوتیفیکیشن). هیچ‌کدام PASS اعلام نمی‌شوند.

---

## ۷) فایل‌های تغییرکرده

| فایل | تغییر ۲.۲.۱ |
|---|---|
| `app/src/main/java/com/mrm/server/operation/OperationService.kt` | تفسیر درست دو callback (`API 34 / SHORT_SERVICE` در برابر `API 35 / dataSync`)، مهلت چندثانیه‌ای، `runCatching` دور به‌روزرسانی وضعیت، مستندسازی اینکه توقف سرویس ≠ توقف SSH |
| `app/src/main/java/com/mrm/server/operation/OperationImpact.kt` | `needsServerLock` حذف و `requiresCleanServer` جای‌گزین شد (همهٔ رده‌ها به‌جز READ_ONLY) با توضیح چرایی |
| `app/src/main/java/com/mrm/server/operation/OperationRegistry.kt` | قاعدهٔ `begin()` بر اساس `requiresCleanServer` + کامنت روشن دربارهٔ دامنهٔ قفل |
| `app/src/main/java/com/mrm/server/MainActivity.kt` | `blockedByServerLock(...)` و به‌کارگیری در ۱۴ نقطهٔ شروع تغییردهنده؛ اصلاح پیام چهار انتقال |
| `tools/check.py` | گیت‌های timeout (تفکیک callbackها، ممنوعیت کار مسدودکننده) و R9 (`requiresCleanServer`, `blockedByServerLock`) |
| `app/src/test/java/com/mrm/server/OperationServerLockTest.kt` | ۲ تست معکوس/بازنویسی + ۲ تست تازه = ۱۶ تست |

دست‌نخورده: `PHASE-2-REPORT.md`، `PHASE-2-VALIDATION-REPORT.md`، `PHASE-2.1-REPORT.md`، `PHASE-2.2-REPORT.md`، `AndroidManifest.xml`، `model/*` (به‌جز تغییرات پیشین)، `ssh/SshClient.kt`.

---

## ۸) Git status و آخرین commit

```
$ git log --oneline -1
ed14cc5 MRM Server 1.4.58 — fix nullable state
$ git rev-parse HEAD
ed14cc55c88cc117e7ec437974313ef7dfb0e086
$ git status --porcelain   (خلاصه)
 M app/src/main/AndroidManifest.xml
 M app/src/main/java/com/mrm/server/MainActivity.kt
 M app/src/main/java/com/mrm/server/model/{Backup,FileManager,ShellQuote}.kt
 M app/src/main/java/com/mrm/server/ssh/SshClient.kt
 M tools/check.py
?? PHASE-1-AUDIT-REPORT.md  ?? PHASE-2-REPORT.md  ?? PHASE-2-VALIDATION-REPORT.md
?? PHASE-2.1-REPORT.md      ?? PHASE-2.2-REPORT.md
?? app/src/main/java/com/mrm/server/operation/
?? app/src/test/java/com/mrm/server/{OperationRegistryTest,OperationOutcomeTest,OperationServerLockTest,TransferVerifyTest}.kt
```

- آخرین commit همان کامیت پایهٔ `ed14cc5` است.
- **هیچ Commit و هیچ Push انجام نشده است.** همهٔ تغییرات uncommitted روی شاخهٔ `arena/5f754438-mrm-server` هستند.
- فاز ۳ شروع نشده است.

---

## ۹) حکم نهایی

**PASS در سطح پیاده‌سازی، بازبینی کد و گیت‌های اجراشده.**

- **بخش اول:** دو callback بر اساس API و نوع سرویس تفکیک شد؛ پوشش `dataSync` فقط از `onTimeout(startId, fgsType)` (API 35) می‌آید و این در کد، کامنت و گیت الزام شده است؛ callback تک‌آرگومانی با دلیل نگه داشته شد و نقشش (SHORT_SERVICE/API 34) صریح مستند است؛ مهلت چندثانیه‌ای با handler بدون I/O رعایت می‌شود و گیت وجود کار مسدودکننده را رد می‌کند؛ توقف سرویس هیچ‌جا معادل توقف SSH فرض نشده است.
- **بخش دوم:** ادعای نادرست «ممنوعیت کلی شروع پس‌زمینهٔ dataSync در Android 15» باطل و تفکیک شد: محدودیت عمومی از Android 12، و محدودیت ویژهٔ ۱۵ مخصوص `BOOT_COMPLETED` (که این پروژه receiver بوت ندارد). مسیرهای شروع از سورس استخراج شد و exemptionها فقط همان «برنامهٔ visible» است که واقعاً استفاده می‌شود.
- **بخش سوم:** `DESTRUCTIVE` و `REVERSIBLE` هم اکنون در برابر UNKNOWN/عملیات در حال اجرای حساس روی همان سرور مسدود می‌شوند؛ READ_ONLY همیشه آزاد است؛ آزادسازی فقط با بررسی تازه، TTL فقط سقف زمانی، و هیچ رد شدنی بی‌صدا نمی‌ماند.
- **بخش چهارم:** ریسک مرگ Process با شواهد سورس مستند شد و هیچ ادعای ایمنی پایدار مطرح نشده است.

**PASS اجرایی (build/test/دستگاه) صادر نمی‌شود**، چون هیچ ابزار اجرایی JVM/Android در این محیط نیست. برای بستن کامل روی ماشین دارای ابزار:

```
./gradlew :app:testDebugUnitTest --tests "com.mrm.server.*"   # ۳۳ تست نوشته‌شده، اجرا نشده
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
# دستگاهی: رسیدن به سهمیهٔ timeout و فراخوانی onTimeout(int,int)، شکست شروع FGS از پس‌زمینه،
#           مسدودشدن حذف فایل پس از UNKNOWN نگهداری و آزادسازی با «بررسی دوباره»
```
