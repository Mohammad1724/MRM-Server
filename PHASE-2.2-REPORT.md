# گزارش فاز ۲.۲ — سازگاری اندروید (R3) و ایمنی بین‌خانواده‌ای (R9)

- **مبنا:** `PHASE-2-REPORT.md`، `PHASE-2-VALIDATION-REPORT.md`، `PHASE-2.1-REPORT.md` (هر سه دست‌نخورده).
- **دامنه:** فقط دو موضوع بازماندهٔ فاز ۲.۱: بررسی نسخه‌محور Foreground Service (R3) و تکمیل قفل UNKNOWN در سطح سرور (R9). هیچ قابلیت، بازطراحی UI، dependency یا تغییر نامرتبط اضافه نشده است. فاز ۳ شروع نشده است.
- **محیط اجرا:** JDK / Android SDK / Gradle / `kotlinc` / `adb` و دسترسی Maven در این محیط موجود نیست. تنها ابزار اجرایی، `python3 tools/check.py` است. هیچ تست Kotlin یا تست دستگاهی اجرا نشده و هیچ‌کدام PASS اعلام نمی‌شوند.

---

## ۱) targetSdk، minSdk و compileSdk واقعی

منبع: `app/build.gradle.kts` (استخراج واقعی، نه حدس):

| مقدار | واقعیت پروژه | محل |
|---|---|---|
| `compileSdk` | **35** | `android { namespace="com.mrm.server"; compileSdk=35 … }` |
| `minSdk` | **26** | `defaultConfig { … minSdk=26 … }` |
| `targetSdk` | **35** | `defaultConfig { … targetSdk=35 … }` |
| versionCode / versionName | 89 / "1.4.58" | همان بلوک |
| AGP / Kotlin / Gradle | 8.5.2 / 1.9.24 / wrapper 8.7 | `build.gradle.kts`، `gradle/wrapper/gradle-wrapper.properties` |

`targetSdk == compileSdk == 35` است، پس رفتارهای API 35 در همان سطحی که کامپایل می‌شود هدف گرفته شده‌اند. این سه مقدار الان در `tools/check.py` هم به‌صورت گیت بررسی می‌شوند (بخش ۹).

## ۲) نوع واقعی Foreground Service

| مورد | مقدار واقعی |
|---|---|
| کلاس سرویس | `com.mrm.server.operation.OperationService` |
| نوع اعلام‌شده در Manifest | `android:foregroundServiceType="dataSync"` |
| نوع استفاده‌شده در زمان اجرا | `ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC` (شاخهٔ `Build.VERSION_CODES.Q`+)، شاخهٔ قدیمی‌تر `startForeground(id, notification)` دودسته‌ای |
| `exported` | `false` |
| `stopWithTask` | `false` |
| محل `startForeground` | `OperationService.startOrUpdate()` داخل `runCatching` |

نوع Manifest و نوع زمان اجرا **یکسان** هستند (`dataSync`)، پس ناسازگاری نوع وجود ندارد.

## ۳) permissionهای Manifest

`app/src/main/AndroidManifest.xml` (کل فایل ۲۳ خط است، همهٔ permissionها نمایش داده شده‌اند):

| permission | نقش |
|---|---|
| `android.permission.INTERNET` | اتصال SSH |
| `android.permission.POST_NOTIFICATIONS` | نمایش نوتیفیکیشن پیشرفت (از API 33 نیاز به اجازهٔ زمان اجرا دارد) |
| `android.permission.USE_BIOMETRIC` | قفل برنامه |
| `android.permission.FOREGROUND_SERVICE` | **عمومی** سرویس پیش‌زمینه (الزام API 28+) |
| `android.permission.FOREGROUND_SERVICE_DATA_SYNC` | **متناظر با نوع** `dataSync` (الزام API 34+) |

هر دو permission لازم برای Android 14+ موجود است و با نوع اعلام‌شده هم‌خوان است.

### بررسی Android 14+
- نوع FGS صریحاً در Manifest اعلام شده است؟ **بله** (`dataSync`).
- permission عمومی و permission متناظر با نوع؟ **هر دو موجود**.
- تطابق نوع Manifest با نوع `startForeground`؟ **بله** (`FOREGROUND_SERVICE_TYPE_DATA_SYNC`).
- رفتار در صورت ناسازگاری (اگر روزی پیش بیاید): روی Android 14+ پلتفرم در `startForeground` استثنای `SecurityException` / `MissingForegroundServiceTypeException` پرتاب می‌کند. در این پروژه آن فراخوانی داخل `runCatching` است (`OperationService:79`) و مسیر D1 آن را به «تسلیم امن سرویس» می‌برد: `OperationCenter.onForegroundUnavailable()` + `finishService()`؛ عملیات در `OperationCenter` سالم می‌ماند و هیچ استثنایی به کاربر نمی‌رسد.

## ۴) شرایط شروع سرویس در Android 12+

جای شروع: `ForegroundOperationNotifier.sync()` → `ContextCompat.startForegroundService(context, intent)` (اگر سرویس از قبل `started` باشد: `context.startService(intent)`).
`sync()` از سه جا صدا زده می‌شود: `OperationCenter.launch()`، `finally` هر عملیات، و `notifyProgress()` (هر تغییر پیشرفت، با dedupe امضای وضعیت).

| سناریو | بررسی | نتیجه |
|---|---|---|
| ۱. Activity در foreground | شروع عملیات همیشه از کلیک کاربر در Compose انجام می‌شود؛ برنامه پنجرهٔ visible دارد ⇒ exemption «app in foreground» | مجاز؛ سرویس بالا می‌آید و بلافاصله `startForeground` صدا زده می‌شود |
| ۲. Activity به پس‌زمینه رفته و بعد سرویس شروع می‌شود | اگر سرویس قبلاً بالا آمده باشد، فقط `startService` برای سرویس در حال اجرا انجام می‌شود (مجاز). اگر سرویس هرگز بالا نیامده باشد (مثلاً tick پیشرفت پس از رفتن به پس‌زمینه)، فراخوانی FGS از پس‌زمینه روی 12+ مجاز نیست | `ForegroundServiceStartNotAllowedException` توسط `runCatching` گرفته می‌شود؛ `refusedId = lastAttemptId` ثبت می‌شود ⇒ **fallback**: ادامهٔ عملیات فقط درون‌برنامه‌ای بدون نوتیفیکیشن؛ هیچ تلاش مجددی برای همان شناسه انجام نمی‌شود |
| ۳. برنامه کاملاً در پس‌زمینه | همان محدودیت؛ افزون بر آن، از **Android 15** (targetSdk 35) شروع `dataSync` FGS از پس‌زمینه به‌طور کلی ممنوع است | همان مسیر fallback بالا؛ عملیات در `OperationCenter` ادامه می‌یابد و وضعیتش هرگز به‌اشتباه موفق ثبت نمی‌شود |

نکات ایمنی که رعایت شده‌اند:
- **بدون وضعیت ناسازگار:** سرویس هیچ‌گاه «نیمه‌فارغ‌وردرگو» نمی‌ماند؛ در شکست `startForeground` (D1) و در timeout (R3) بلافاصله تسلیم می‌شود.
- **بدون موفقیت کاذب:** ثبت نتیجه فقط از بلوک عملیات می‌آید و `registry.finish` روی وضعیت پایانی اثر ندارد.
- **بدون تلاش مجدد بی‌نهایت:** `refusedId` (هر عملیات یک تلاش) در دو مسیر تنظیم می‌شود: شکست `startForeground` (`unavailable()`) و شکست `startForegroundService` (شاخهٔ جدید `else`).
- **exemptionهای معتبر:** فقط تکیه‌گاه واقعی، visible Activity است؛ هیچ exemption دیگری (boot، alarm، location، media) در کد استفاده نمی‌شود و ادعا هم نشده است.

## ۵) رفتار timeout در Android 15 (با توجه به نوع سرویس و targetSdk واقعی)

**هر دو شرط به‌طور واقعی برقرار است:** نوع سرویس `dataSync` است **و** `targetSdk = 35` است. پس محدودیت ۶ ساعت در هر ۲۴ ساعت (**سهمیهٔ کل، نه هر بار**) روی این پروژه اعمال می‌شود و `Service.onTimeout()` الزامی است. این محدودیت قابل تعمیم‌نشدن ندارد؛ برعکس، کاملاً شامل این پروژه است.

پیاده‌سازی (`OperationService`):
- `override fun onTimeout(startId: Int, fgsType: Int)` — امضای Android 15 (API 35).
- `override fun onTimeout(startId: Int)` — امضای Android 14 (API 34) برای اطمینان از پوشش هر دو مسیر.
- هر دو به `handleForegroundTimeout()` می‌رسند: `OperationCenter.onForegroundTimeout()` سپس `finishService()` (`stopForeground(STOP_FOREGROUND_REMOVE)` + `stopSelf()`)، بدون پرتاب استثنا و بدون انتظار.

`OperationCenter.onForegroundTimeout()`:
1. همهٔ عملیات **در حال اجرا و foreground** با فاز **UNKNOWN** و توضیح صریح ثبت می‌شوند («سیستم‌عامل سرویس پس‌زمینه را بست (محدودیت ۶ ساعت Android 15)…»).
2. نوتیفایر `unavailable()` می‌شود تا برای همان شناسه دوباره تلاش نشود (سهمیه مصرف شده است).
3. **کار روی سرور لغو نمی‌شود** — عملیات ممکن است برگشت‌ناپذیر باشد؛ فقط ادعای «تضمین پس‌زمینه» رها می‌شود.

چرا نتیجه به‌اشتباه SUCCEEDED نمی‌شود: `registry.finish` فقط روی رکورد `RUNNING` اثر دارد؛ وقتی timeout رکورد را UNKNOWN می‌کند، هر `succeed()` دیررس no-op است (قاعدهٔ فاز ۲.۱، اینجا هم تست دارد).
پاک‌سازی امن: سرویس خودش را می‌بندد، نوتیفیکیشن برداشته می‌شود، عملیات در `OperationCenter` با وضعیت صادقانه ادامه می‌یابد، و مسیر بازیابی «بررسی دوباره»/probe قفل سرور را آزاد می‌کند.

**تست timeout:** در سطح JVM قابل تست نیست، چون `Service.onTimeout` اندرویدی است و پروژه نه Robolectric دارد نه `androidTest`. آنچه به‌جایش تست/گیت شده: قاعدهٔ «وضعیت پایانی بازنویسی نمی‌شود» (تست‌های رجیستری) و وجود هر دو override + فراخوانی `onForegroundTimeout` (گیت ساختاری `tools/check.py`). این تست دستگاهی نوشته نشده و PASS اعلام نمی‌شود.

## ۶) وضعیت پیاده‌سازی و تست R3

| زیرموضوع | پیاده‌سازی | تست |
|---|---|---|
| نوع FGS و permissionها (14+) | از قبل درست بود؛ اکنون در گیت بررسی می‌شود | گیت ساختاری **اجرا شد** |
| timeout اندروید ۱۵ | `onTimeout(int, int)` + `onTimeout(int)` + `OperationCenter.onForegroundTimeout()` **جدید** | گیت ساختاری اجرا شد؛ تست JVM/دستگاه ممکن نیست |
| شکست شروع در اندروید ۱۲+ | شاخهٔ `else` در `ForegroundOperationNotifier.sync` (fallback + بدون تکرار) **جدید** | گیت ساختاری (وجود دو محل ثبت `refusedId`) اجرا شد |
| شکست `startForeground` (D1) | فاز ۲.۱ (بدون تغییر) | — |

## ۷) دسته‌بندی خانواده‌های عملیات

دسته‌بندی **در محل شروع عملیات** و بر اساس فرمان واقعی همان عملیات انجام شده است، نه از روی عنوان یا متن UI. برای اینکه هیچ میزبان تازه‌ای بدون تصمیم اضافه نشود، پارامتر `impact` در `rememberOperationHost(...)` **الزامی** است (کامپایلر اجازهٔ فراموش‌کردن نمی‌دهد) و هر بلوک می‌تواند با override خودش دقیق‌تر شود.

| خانواده (`family`) | پیش‌فرض میزبان | override در محل شروع | دلیل |
|---|---|---|---|
| `add` | READ_ONLY | — | تست اتصال و دریافت آمار |
| `detail` | READ_ONLY | — | تازه‌سازی آمار |
| `maint-probe` | READ_ONLY | — | probe وضعیت |
| `backup-probe` | READ_ONLY | — | probe بکاپ |
| `services-read` | READ_ONLY | — | فهرست سرویس‌ها و لاگ |
| `files-read` | READ_ONLY | — | باز کردن پوشه و مشخصات |
| `panel-precheck` | READ_ONLY | — | پیش‌بررسی پنل |
| `health` | READ_ONLY | — | بررسی سلامت |
| `maint-run` | IRREVERSIBLE | — | خانواده شامل آپگرید/ری‌استارت سرور است؛ با حساسترین عضو رده‌بندی می‌شود (نه حدس مورد‌به‌مورد) |
| `wizard:pasarguard` / `wizard:3x-ui` / `wizard:<panel>` / `tunnel-wizard` | IRREVERSIBLE | `precheck` و `finish` → **READ_ONLY** | نصب برگشت‌ناپذیر است، ولی پیش‌بررسی و خواندن وضعیت فقط‌خواندنی‌اند |
| `backup-op` | REVERSIBLE | `RESTORE` → **IRREVERSIBLE** | ساخت/زمان‌بندی بکاپ برنمی‌گرداند چیزی؛ ریستور روی سرور زنده می‌نویسد |
| `pg-manage` | REVERSIBLE | `LOGS` → READ_ONLY، `UPDATE` → **IRREVERSIBLE** | لاگ/ری‌استارت/بکاپ در برابر آپگرید پنل |
| `services` | REVERSIBLE | — | start/stop/restart سرویس |
| `tunnel-manage` | REVERSIBLE | — | ری‌استارت/توقف تانل (سرویس و کانفیگش می‌ماند) |
| `terminal` | DESTRUCTIVE | — | فرمان دلخواه کاربر؛ اثرش قابل دانستن نیست، پس محافظه‌کارانه‌ترین ردهٔ غیرقطعی |
| `files-op` | DESTRUCTIVE | — | حذف/تغییرنام/کپی |
| `files-transfer` | DESTRUCTIVE | — | آپلود (بازنویسی) |
| `backup-transfer` | DESTRUCTIVE | — | آپلود آرشیو به پوشهٔ بکاپ |

نتیجه: **۲۱ میزبان** همه با `impact` صریح (گیت: `hosts=21`, `with impact=21`) و **۱۱ نقطهٔ override** برای میزبان‌های مختلط.

## ۸) وضعیت قفل UNKNOWN در سطح سرور

قاعدهٔ جدید (`OperationRegistry.begin`):
- رکوردی در سطح **سرور** قفل می‌کند اگر: `impact.isSensitive` باشد (DESTRUCTIVE یا IRREVERSIBLE) **و** (در حال اجرا) یا (UNKNOWN و بازبینی‌نشده و داخل TTL).
- درخواست‌کننده فقط وقتی مسدود می‌شود که `impact.needsServerLock` باشد، یعنی **IRREVERSIBLE**. پس خواندن/لاگ/ری‌استارت هرگز به‌خاطر یک UNKNOWN در خانوادهٔ دیگر بسته نمی‌شود (الزام ۳ و ۸).

مطابقت با الزامات:

| الزام | تحقق |
|---|---|
| ۱. UNKNOWN حساس در سطح سرور قابل تشخیص | فیلدهای `impact` و `reviewedAtMillis` روی هر اسنپ‌شات + `keepsServerLocked(now, ttl)`؛ در UI همان `FamilyBusy` با پیام موجود نمایش داده می‌شود |
| ۲. شروع عملیات برگشت‌ناپذیر متعارض ممنوع | `begin()` پیش از رزرو، رکوردهای حساس همان `serverId` را بررسی می‌کند و `FamilyBusy` با اسنپ‌شات همان عملیات قبلی برمی‌گرداند |
| ۳. عملیات فقط‌خواندنی مسدود نشوند | READ_ONLY هرگز نه مسدود می‌شود نه مسدود می‌کند؛ به‌علاوه در میزبان‌های مختلط با `exclusive = false` از single-flight خانواده هم خارج شدند (پیش‌بررسی/بررسی وضعیت/لاگ) |
| ۴. آزادسازی فقط با بررسی تازه | `OperationCenter.clearUnknownForServer()` از **چهار** مسیر بررسی تازه: probe نگهداری، «بررسی دوباره» نگهداری، probe بکاپ، بررسی سلامت. همهٔ این چهار فرمان وضعیت واقعی سرور را می‌خوانند |
| ۵. TTL به‌معنای اثبات پایان نیست | TTL فقط «مسدودسازی» را برمی‌دارد؛ فاز رکورد **UNKNOWN** می‌ماند، `reviewedAtMillis` پر نمی‌شود و هیچ‌جا به SUCCEEDED تبدیل نمی‌شود (تست `theTtlStopsBlockingButNeverCountsAsProof`) |
| ۶. مسیر بازیابی مشخص | دکمهٔ «بررسی دوباره» در نگهداری، probe خودکار هنگام باز شدن صفحهٔ بکاپ، و بررسی سلامت؛ پیام‌ها مستقیماً می‌گویند «اول بررسی دوباره را بزن» |
| ۷. قفل دائمی نیست | سقف ۳۰ دقیقه (`DEFAULT_UNKNOWN_TTL_MILLIS`) + آزادسازی زودتر با بررسی تازه |
| ۸. بدون قفل‌گذاری بیش‌ازحد/deadlock | فقط درخواست‌کنندهٔ IRREVERSIBLE مسدود می‌شود؛ عملیات فقط‌خواندنی همیشه راه بازیابی را باز نگه می‌دارند؛ تست‌های `readOnlyRecoveryPathsAreNeverBlocked` و `readOnlyOperationsNeverBlockSensitiveWork` |

**تغییر معنایی نسبت به ۲.۱:** `resolveUnknown` دیگر رکورد را **حذف** نمی‌کند؛ آن را «بازبینی‌شده» علامت می‌زند. دلیل: حذف رکورد یعنی ادعای «این عملیات تسویه شد»، در حالی که فقط وضعیت فعلی سرور بررسی شده است. نتیجه: فاز UNKNOWN (حقیقت) حفظ می‌شود ولی قفل آزاد می‌شود.

**نمونهٔ ذکرشده در درخواست، اکنون:** `maint-run` روی سرور A → UNKNOWN ⇒ `backup-op` با `RESTORE` (IRREVERSIBLE) روی همان سرور **مسدود** می‌شود؛ `CREATE` (REVERSIBLE) و probe/لاگ/سلامت **آزاد** هستند؛ پس از یک بررسی تازهٔ موفق، قفل آزاد می‌شود.

## ۹) تست‌های نوشته‌شده و تست‌های واقعاً اجراشده

**نوشته‌شده (اجرا نشده‌اند):**
- جدید: `app/src/test/java/com/mrm/server/OperationServerLockTest.kt` — **۱۴ تست**: قفل سرور برای UNKNOWN بین‌خانواده‌ای، قفل برای عملیات در حال اجرا، عدم مسدودسازی عملیات برگشت‌پذیر/فقط‌خواندنی، عدم اثر روی سرور دیگر، آزادسازی با بررسی تازه بدون بازنویسی نتیجه، رفتار TTL، عدم قفل‌گذاری FAILED/SUCCEEDED، `AlreadyRunning` در حضور قفل سرور، و `keepsServerLocked` برای رکوردهای غیرحساس.
- به‌روزشده: `OperationOutcomeTest` — یک assert تغییر کرد (رکورد UNKNOWN پس از بررسی حذف نمی‌شود، بازبینی می‌شود) و `assertNotNull` به importها برگشت. جمعاً ۱۷ تست.

**واقعاً اجراشده:**

```
$ python3 tools/check.py
gates OK
$ echo $?
0
```

گیت‌های تازهٔ فاز ۲.۲ که در همین اجرا واقعاً سنجیده شدند (همه در `tools/check.py`):
- `minSdk`/`targetSdk`/`compileSdk` صریح و `targetSdk == compileSdk` و `minSdk >= 26`.
- اعلام `OperationService` با `foregroundServiceType="dataSync"` و `exported=false`.
- وجود هر دو permission `FOREGROUND_SERVICE` و `FOREGROUND_SERVICE_DATA_SYNC`.
- تطابق نوع زمان اجرا (`FOREGROUND_SERVICE_TYPE_DATA_SYNC`) با Manifest.
- چون `targetSdk>=35` و `dataSync`: الزام `onTimeout(int,int)` + `onTimeout(int)` + فراخوانی `OperationCenter.onForegroundTimeout()` + وجود آن تابع.
- وجود مسیر مستندسازی/مدیریت `ForegroundServiceStartNotAllowedException` و دست‌کم دو محل ثبت `refusedId = lastAttemptId`.
- وجود `keepsServerLocked`، استفادهٔ `impact.needsServerLock`/`isSensitive` در رجیستری، وجود `clearUnknownForServer`، طبقه‌بندی همهٔ ۲۱ میزبان با `OperationImpact`، و دست‌کم ۴ مسیر بازیابی `clearUnknownForServer()` در UI.

**اجرا نشده:** همهٔ تست‌های Kotlin (JVM)، build، lint، و هر سناریوی دستگاهی (timeout اندروید ۱۵، شکست شروع در ۱۲+، لغو از نوتیفیکیشن). در این محیط JDK/Android SDK/Gradle/Maven موجود نیست.

## ۱۰) فایل‌های تغییرکرده

| فایل | تغییر ۲.۲ |
|---|---|
| `app/src/main/java/com/mrm/server/operation/OperationImpact.kt` | **جدید** — رده‌بندی اثر عملیات + `isSensitive` / `needsServerLock` |
| `.../operation/OperationRegistry.kt` | `impact` و `reviewedAtMillis` روی اسنپ‌شات، `keepsServerLocked`، قفل سرور در `begin`، `resolveUnknownForServer`، بازبینی به‌جای حذف |
| `.../operation/OperationCenter.kt` | پارامتر `impact` در `launch`، `clearUnknownForServer`، `onForegroundTimeout` |
| `.../operation/ProcessStateRegistry.kt` | `OperationHost` با `defaultImpact` الزامی، `launch(impact = …)`، `clearUnknownForServer()`، `rememberOperationHost(family, serverId, impact)` |
| `.../operation/OperationService.kt` | `onTimeout(int,int)` + `onTimeout(int)` + `handleForegroundTimeout`، شاخهٔ fallback برای شکست شروع FGS |
| `app/src/main/java/com/mrm/server/MainActivity.kt` | طبقه‌بندی ۲۱ میزبان + ۱۱ override، `exclusive=false` برای خواندن‌های میزبان مختلط، `clearUnknownForServer()` در چهار مسیر بررسی تازه، import `OperationImpact` |
| `tools/check.py` | گیت‌های ساختاری Gradle/Manifest/R3/R9 (بخش ۹) |
| `app/src/test/java/com/mrm/server/OperationServerLockTest.kt` | **جدید** — ۱۴ تست |
| `app/src/test/java/com/mrm/server/OperationOutcomeTest.kt` | هم‌راستا با معنای جدید «بازبینی‌شده» |

دست‌نخورده: `PHASE-1-AUDIT-REPORT.md`، `PHASE-2-REPORT.md`، `PHASE-2-VALIDATION-REPORT.md`، `PHASE-2.1-REPORT.md`، `model/*` (به‌جز تغییرات فاز ۲.۱ قبلی)، `AndroidManifest.xml`، `ssh/SshClient.kt`.

## ۱۱) محدودیت‌های باقی‌مانده

1. **هیچ اجرای واقعی اندروید در دسترس نبود.** `onTimeout`, `ForegroundServiceStartNotAllowedException` و مسیر تسلیم سرویس فقط از راه بازبینی کد و گیت ساختاری تأیید شده‌اند؛ در دستگاه/امیولاتور آزمایش نشده‌اند.
2. **`POST_NOTIFICATIONS` مجوز زمان اجرا ندارد** (تصمیم قبلی پروژه). روی API 33+ نوتیفیکیشن ممکن است نمایش داده نشود؛ سرویس پیش‌زمینه همچنان کار می‌کند و عملیات اثری نمی‌گیرد، ولی «دیده‌شدن پیشرفت بیرون از برنامه» تضمین نمی‌شود.
3. **وضعیت عملیات فقط در حافظه است.** با کشته‌شدن فرآیند، رکوردها از بین می‌روند؛ UNKNOWN فعلی برای «زندهٔ همین فرآیند» درست است، اما اثری روی دیسک ندارد (WorkManager/persistence خارج از دامنهٔ این فاز).
4. **`StateFlow` به Compose وصل نیست** (محدودیت فاز ۲.۱): قفل و فازها درست‌اند، ولی UI از وضعیت محلی صفحه استفاده می‌کند؛ بنابراین پیام مسدودشدن از مسیر `FamilyBusy` (که وجود دارد) می‌آید، نه از اشتراک اسنپ‌شات.
5. **آستانهٔ TTL ثابت (۳۰ دقیقه)** است و قابل تنظیم از UI نیست.
6. **رده‌بندی برخی خانواده‌ها در سطح خانواده انجام شده** (`maint-run` = IRREVERSIBLE برای همهٔ وظایف، `terminal` = DESTRUCTIVE)؛ این تصمیم صریح و مستند است، نه حدس موردی، اما ریزدانه‌تر کردنش (مثلاً `UFW_RULE_ALLOW` در برابر `UPDATE`) به تصمیم محصولی نیاز دارد.
7. **`finish` ویزارد نصب** فقط بر اساس خواندن health نتیجه می‌دهد؛ اگر health خوانده نشود UNKNOWN می‌ماند و مسیر بازبینی خودکار آن خانواده وجود ندارد (تا TTL).
8. **مسیر شکست `sha256sum` در D5** (فاز ۲.۱، بدون تغییر): فایل کامل زیر نام نهایی با sidecar غایب.

## ۱۲) حکم نهایی

**PASS در سطح پیاده‌سازی، بازبینی کد و گیت‌های اجراشده** — هر دو موضوع بازمانده رسیدگی شد:

- R3: مقادیر واقعی SDK استخراج و مستند شد؛ نوع سرویس و permissionها با هم و با Manifest هم‌خوان‌اند؛ هر دو شرط محدودیت ۶ ساعتهٔ Android 15 (dataSync + targetSdk 35) **برقرار است**، لذا `onTimeout` هر دو امضا پیاده شد، نتیجه در timeout به UNKNOWN ثبت می‌شود (هرگز SUCCEEDED)، سرویس امن تسلیم می‌شود و تلاش مجدد بی‌نهایت ممکن نیست.
- R9: قفل UNKNOWN در سطح سرور با محوریت `OperationImpact` پیاده شد؛ فقط عملیات برگشت‌ناپذیر مسدود می‌شوند، خواندن‌ها هرگز، آزادسازی با بررسی تازه است (نه TTL)، رکورد UNKNOWN حذف نمی‌شود و قفل دائمی نیست.

**PASS اجرایی صادر نمی‌شود:** هیچ تست Kotlin، build، lint یا تست دستگاهی اجرا نشده است (نبود JDK/Android SDK/Gradle/Maven). برای بستن کامل فاز روی ماشین دارای ابزار:

```
./gradlew :app:testDebugUnitTest --tests "com.mrm.server.*"   # 31 تست نوشته‌شده
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
# دستگاهی: timeout سهمیهٔ dataSync، شروع FGS از پس‌زمینه (12+/15)، لغو از نوتیفیکیشن،
#           مسدودشدن RESTORE پس از UNKNOWN نگهداری و آزادسازی با probe
```

## وضعیت Git

```
$ git log --oneline -1
ed14cc5 MRM Server 1.4.58 — fix nullable state
$ git status --porcelain   (خلاصه)
 M app/src/main/AndroidManifest.xml      M app/src/main/java/com/mrm/server/MainActivity.kt
 M app/src/main/java/com/mrm/server/model/{Backup,FileManager,ShellQuote}.kt
 M app/src/main/java/com/mrm/server/ssh/SshClient.kt
 M tools/check.py
?? PHASE-1-AUDIT-REPORT.md  ?? PHASE-2-REPORT.md  ?? PHASE-2-VALIDATION-REPORT.md  ?? PHASE-2.1-REPORT.md
?? app/src/main/java/com/mrm/server/operation/
?? app/src/test/java/com/mrm/server/{OperationRegistryTest,OperationOutcomeTest,OperationServerLockTest,TransferVerifyTest}.kt
```

- آخرین commit همان کامیت پایهٔ `ed14cc5` است.
- **هیچ Commit و هیچ Push انجام نشده است.** همهٔ تغییرات کاری و uncommitted روی شاخهٔ `arena/5f754438-mrm-server` هستند.
- فاز ۳ شروع نشده است.
