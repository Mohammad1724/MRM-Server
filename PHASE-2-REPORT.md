# گزارش فاز ۲ — رفع CR-01 و زیرساخت H-12

**شاخه:** `arena/5f754438-mrm-server` · **کامیت پایه:** `ed14cc5` · **تاریخ:** ۲۰۲۶-۱۲-۳۱
**دامنه:** فقط `CR-01` (+ زیرساخت `H-12`) و الزامات همراه آن (درستی انتقال فایل، لغو/خطا، بدون Regression).
**وضعیت بارگذاری:** هیچ `commit` و هیچ `push` انجام نشده است. `PHASE-1-AUDIT-REPORT.md` دست‌نخورده باقی مانده. تنها فایل‌های مرتبط با این فاز تغییر کرده‌اند.

> محدودیت محیط (همان‌که در فاز ۱ هم گزارش شد): در این محیط JDK، Android SDK، Gradle، شبکهٔ Maven و دستگاه/امولاتور وجود ندارد. بنابراین **کامپایل، اجرای تست‌ها، لینت و اجرای واقعی روی دستگاه انجام نشده** و هیچ ادعای اجرایی در این گزارش «تأییدشده با اجرا» نیست. تنها بررسی قابل‌اجرا `python3 tools/check.py` است که با موفقیت (`gates OK`) عبور می‌کند.

---

## ۱) CR-01 چگونه رفع شد؟

**مشکل (از فاز ۱):** تمام عملیات طولانی در `rememberCoroutineScope()` اجرا می‌شدند. با بازسازی Activity (چرخش، تغییر اندازهٔ پنجره، split-screen) آن scope لغو می‌شد و در همان حال:
- کار روی سرور ادامه داشت (چون `launchDetached` + `nohup` است)،
- اما poller، لاگ زنده، درصد/زمان و نتیجهٔ عملیات از بین می‌رفت،
- و کاربر دیگر نمی‌توانست بفهمد عملیات واقعاً چه وضعی دارد.

**رفع در سه لایه:**

1. **مالکیت عملیات از Composition گرفته شد.** یک لایهٔ process-scoped زیر `com.mrm.server.operation` ساخته شد که coroutine عملیات را در `CoroutineScope(SupervisorJob() + Dispatchers.Default)` اجرا می‌کند؛ یعنی scope با نابودی Composition/Activity از بین نمی‌رود. همهٔ ۳۵ نقطهٔ `scope.launch` (و ۱۵ اعلان `rememberCoroutineScope`) به این لایه منتقل شدند.
2. **وضعیت عملیات از Composition جدا شد.** هر متغیری که عملیات روی آن می‌نویسد (وضعیت، لاگ، درصد، خطا، نتیجه، پرچم لغو، مرحلهٔ ویزارد) از `remember` به `rememberProcessState` منتقل شد؛ یک رجیستری کلید‌دار در سطح پروسه که همان `MutableState` را به Composition بعدی می‌دهد. بنابراین عملیاتی که در حال اجراست، پس از بازسازی Activity دقیقاً روی همان stateها می‌نویسد که UI جدید می‌خواند.
3. **اجرای پایدار (H-12) اضافه شد.** یک `ForegroundService` (نوع `dataSync`) با نوتیفیکیشن پیشرفت و دکمهٔ لغو (فقط برای عملیات واقعاً قابل‌لغو) اضافه شد؛ اگر Activity/صفحه ترک شود، نوتیفیکیشن تنها منبع وضعیت است و با پایان کار خودش را می‌بندد.

**نتیجهٔ عملی:** چرخش/تغییر اندازه/بازسازی Activity دیگر نه کار را متوقف می‌کند، نه لاگ و نتیجه را پاک می‌کند. اجرای مجدد ناخواسته هم با سه مکانیزم بسته شده است: پرچم‌های «busy» که حالا process-scoped هستند، قواعد single-flight در رجیستری (هم‌نام = تکراری، خانوادهٔ انحصاری = مسدود)، و نگه‌داشتن `running != null` به‌عنوان گارد صریح در `run()`.

---

## ۲) چه معماری‌ای پیاده شد؟

چهار فایل جدید، همه مستقل و کوچک (جمعاً ۸۵۰ خط با کامنت):

| فایل | نقش |
|---|---|
| `operation/OperationRegistry.kt` | ماشین حالت خالص (بدون اندروید/Compose): `OperationPhase` = `RUNNING/SUCCEEDED/FAILED/CANCELLED/UNKNOWN`، `OperationSnapshot`، و قواعد `begin/update/finish` با `StateFlow<Map<String, OperationSnapshot>>`. فقط یک عملیات هم‌نام می‌تواند فعال باشد؛ خانوادهٔ انحصاری (آپدیت، ریستور، نصب، انتقال) هم‌زمان دومی را نمی‌پذیرد. `finish` فقط روی عملیات در حال اجرا اثر دارد، پس یک «موفقیت» دیرهنگام هرگز روی «لغو شده» نوشته نمی‌شود. |
| `operation/OperationCenter.kt` | مالک پروسه‌ای: `launch(id, family, title, serverId, cancellable, exclusive, foreground, onCancelled, block)`، `cancel`، `isRunning`، `cancelServer`. `CancellationException` هیچ‌جا بلعیده نمی‌شود؛ به `CANCELLED` تبدیل و دوباره پرتاب می‌شود. `OperationSession` به بلوک داده می‌شود تا پیشرفت/لاگ/نتیجه را ثبت کند و پرچم لغو را هم در حین یک فراخوانی مسدودکنندهٔ JSch ببیند. |
| `operation/OperationService.kt` | `ForegroundService` نوع `dataSync` + `ForegroundOperationNotifier`. شروع فقط از Activity دیده‌شده (قواعد اندروید ۱۲+)، به‌روزرسانی با `startService` روی سرویسِ در حال اجرا، توقف خودکار پس از پایان، `stopWithTask=false` تا بستن پنجره عملیات برگشت‌ناپذیر را پنهان نکند. هر خطای سرویس (مثلاً نبود اجازه) با `runCatching` خنثی می‌شود: بدترین حالت = نبود نوتیفیکیشن، نه از دست رفتن عملیات. |
| `operation/ProcessStateRegistry.kt` | `KeyedRegistry` (کتابخانهٔ خالص با eviction و تست واحد) + `ProcessStateRegistry` + `rememberProcessState` (جانشین `remember`) + `OperationHost`/`rememberOperationHost` که API محلی هر صفحه است. |

**چرا ViewModel نه؟** ViewModel با `ViewModelStore` اکتیویتی می‌میرد؛ برای عملیات برگشت‌ناپذیر ده‌دقیقه‌ای کافی نیست (خودتان هم در صورت مسئله همین را گفتید). مالک اینجا سطح پروسه + سرویس foreground است که ابرمجموعهٔ ViewModel است؛ API آن (`StateFlow`) دقیقاً ViewModel-friendly است و بعداً می‌توان یک `ViewModel` نازک روی همین `OperationCenter` گذاشت بدون تغییر این لایه.

**الگو در هر صفحه:**

```kotlin
val ops = rememberOperationHost("maint-run", server.id)   // خانوادهٔ عملیات
val probes = rememberOperationHost("maint-probe", server.id)
var running by rememberProcessState("maint:${server.id}:running") { null }
ops.launch("run:" + task.name, "اجرای ${task.label}", cancellable = false) { ... }
```

خانواده‌ها عمداً تفکیک شده‌اند تا یک «بررسی read-only» هیچ‌وقت جلوی عملیات واقعی را نگیرد: `maint-run`/`maint-probe`، `backup-op`/`backup-probe`/`backup-transfer`، `files-read`/`files-op`/`files-transfer`، `services`/`services-read`، `panel-precheck`، `wizard:<panel>`، `tunnel-*`، `terminal`، `health`، `add`، `detail`.

---

## ۳) چه فایل‌هایی تغییر کردند؟

**جدید (۴ + ۲ تست):**
- `app/src/main/java/com/mrm/server/operation/OperationRegistry.kt`
- `app/src/main/java/com/mrm/server/operation/OperationCenter.kt`
- `app/src/main/java/com/mrm/server/operation/OperationService.kt`
- `app/src/main/java/com/mrm/server/operation/ProcessStateRegistry.kt`
- `app/src/test/java/com/mrm/server/OperationRegistryTest.kt` (۱۶ تست)
- `app/src/test/java/com/mrm/server/TransferVerifyTest.kt` (۶ تست)

**تغییر‌یافته (۷):**
- `MainActivity.kt` (+۷۰۱/−۲۷۰): انتقال ۳۵ نقطهٔ اجرا و stateهای عملیات در ۱۲ صفحه — `AddServerScreen`، `ServerDetailScreen`، `MaintenanceSection`، `BackupSection`، `ServicesLogsSection`، `FileManagerScreen`، `TerminalScreen`، `PanelDetail`، `PasarGuardManageActions`، سه ویزارد پنل، `TunnelManageActions`، `TunnelWizard`، `HealthSection`؛ به‌علاوه بازنویسی دانلود/آپلود (بخش ۶)، گاردهای auto-probe، و پاک‌سازی state هنگام حذف سرور.
- `ssh/SshClient.kt` (+۵۹/−…): `CancellationException` دیگر بلعیده نمی‌شود؛ حلقهٔ انتظار exec از `Thread.sleep` به `delay` (نقطهٔ لغو) تغییر کرد؛ channel/session در `finally` بسته می‌شود.
- `model/Backup.kt` (+۱۴): `tempSizeCommand` (اندازهٔ فایل موقت روی سرور) و `cleanupUploadCommand`.
- `model/FileManager.kt` (+۲۱): `tempSizeCommand` با همان گارد نام `.mrm-upload-`.
- `model/ShellQuote.kt` (+۱۳): `parseSizeLine` (پارسر سخت‌گیر `size=<bytes>`).
- `AndroidManifest.xml` (+۱۳): `FOREGROUND_SERVICE`، `FOREGROUND_SERVICE_DATA_SYNC` و سرویس `OperationService` (بدون `exported`).
- `tools/check.py` (+۱۰/−۵): دو رشتهٔ گیت که به کد قدیمی اشاره می‌کردند به‌روزرسانی شدند — شفاف ذکر می‌شود:
  - گیت «update confirmation focus safety»: پیش‌تر عیناً `mutableStateOf(autoLoad && (...))` را می‌خواست؛ اکنون هم کلید `rememberProcessState("$maintKey:probing")` و هم همان عبارت `autoLoad && (...needsUpdateConfirmation...)` را می‌خواهد (سخت‌گیرتر: هم‌زمان محل state و محتوای آن).
  - گیت «1.3.1 maintenance feedback»: عیناً `if (autoLoad && !(focusTask == MaintenanceTask.PACKAGE_REFRESH && focusStartPending)) probe()` را می‌خواست؛ اکنون دو شرط `autoLoad && running == null` و `!(focusTask == … && focusStartPending)` را جدا می‌خواهد تا هر دو نیت (پروب ورودی + استثنای PACKAGE_REFRESH) حفظ شود.
  هیچ بررسی‌ای حذف نشد؛ فقط دو تطبیق‌دهی رشته‌ای با همان نیت انجام گرفت.

**تغییر نکرده:** `build.gradle.kts` (هیچ dependency جدیدی لازم نشد: `lifecycle-viewmodel-compose` اضافه نشد، `NotificationCompat` از `androidx.core` موجود است)، `security/*`، `health/*`، `ui/*`، و فایل گزارش فاز ۱.

---

## ۴) چه تست‌هایی اجرا شد؟

| تست | اجرا شد؟ | نتیجه |
|---|---|---|
| `python3 tools/check.py` (گیت‌های مخزن) | بله | **`gates OK`** (exit 0) |
| بررسی ساختاری brace/paren روی همهٔ فایل‌های تغییر‌یافته (اسکریپت موقت) | بله | بدون عدم‌توازن (یک هشدار کاذب روی `Backup.kt` که روی نسخهٔ `HEAD` هم تکرار می‌شود) |
| `OperationRegistryTest` (۱۶ تست واحد، JUnit4) | **خیر** | JDK/Gradle نیست؛ نوشته شد ولی اجرا نشد |
| `TransferVerifyTest` (۶ تست واحد) | **خیر** | همان |
| `assembleDebug` / `assembleRelease` | **خیر** | Android SDK نیست |
| لینت/اندروید‌تست/اجرا روی دستگاه | **خیر** | دستگاه و امولاتور در دسترس نیست |

بنابراین «تست‌های الزامی هشت‌گانه» روی دستگاه اجرا نشده‌اند. در بخش ۵ فقط مسیر کد و دلیل طراحی برای هرکدام بیان می‌شود؛ هیچ‌کدام «تأییدشده با اجرا» نیست.

---

## ۵) نتیجهٔ هر سناریو (تحلیل کد، نه اجرای دستگاه)

| # | سناریو | چه اتفاقی می‌افتد (بر اساس کد) | وضعیت |
|---|---|---|---|
| ۱ | شروع آپدیت، سپس چرخش | `run()` عملیات را در `OperationCenter` با id `maint-run:<server>:run:UPDATE` می‌گذارد؛ `running/status/log/operationResult` در رجیستری پروسه‌اند. پس از چرخش، `running` غیرتهی خوانده می‌شود، poller در همان scope ادامه دارد و کارت «در حال انجام» با لاگ زنده برمی‌گردد. `LaunchedEffect(server.id)` ورودی به‌خاطر `running == null` پروب نمی‌کند تا وضعیت زنده پاک نشود. | منطقاً درست؛ اجرا نشده |
| ۲ | شروع بکاپ، سپس تغییر اندازهٔ پنجره | `runOp` با id `backup-op:<server>:op:CREATE`؛ `busyOp/status/log` process-scoped. تغییر اندازه همان بازسازی Composition است → همان مسیر سناریوی ۱. پروب خودکار به شرط `busyOp == null && !transferring` محدود شد. | منطقاً درست؛ اجرا نشده |
| ۳ | شروع آپلود، سپس بازسازی Activity | انتقال در خانوادهٔ `files-transfer`؛ `tempPath` (`.mrm-upload-<uuid>`) و `useSudo` داخل بلوک ثابت‌اند؛ `transferLabel/Done/Total` و `cancelTransfer` process-scoped هستند؛ پس از بازسازی، درصد از همان state خوانده می‌شود و در پایان هم `finalize` و هم پیام نتیجه در همان state نوشته می‌شود. | منطقاً درست؛ اجرا نشده |
| ۴ | قطع اینترنت هنگام انتقال | هر `exec` با `withContext(IO)` شکست می‌خورد → `catch (Throwable)` → پرچم خطا؛ در `finally` فایل موقت (سمت سرور با `removeTempCommand`/`cleanupUploadCommand`، سمت گوشی با `temp.delete()`) پاک می‌شود و سند مقصد نیمه‌کاره حذف می‌شود. فایل ناقص با **نام نهایی** ساخته نمی‌شود چون `finalize` هرگز اجرا نمی‌شود و قبل از آن هم اندازهٔ staging بررسی می‌شود. | منطقاً درست؛ اجرا نشده |
| ۵ | قطع SSH هنگام عملیات | حلقهٔ poll حالا خطای متوالی را می‌شمارد: تا ۵ بار پیام «ارتباط قطع شد؛ تلاش دوباره (n/۵)» و سپس خروج با `UNKNOWN` و پیام صریح «وضعیت واقعی نامعلوم است + مسیر لاگ + بررسی دوباره». برای maintenance و backup هر دو پیاده شد؛ ویزاردهای پنل/تانل از قبل `maxFailures` در `pollBounded` داشتند. | منطقاً درست؛ اجرا نشده |
| ۶ | بازگشت به اپ پس از ترک صفحه | عملیات با `foreground = true` در سرویس foreground ثبت شده؛ اگر کاربر صفحه را ترک کند، نوتیفیکیشن پیشرفت/عنوان را نشان می‌دهد و با پایان، سرویس خودش را می‌بندد. محدودیت واقعی: اگر **پروسه** کشته شود (نه فقط Activity)، poller برنمی‌گردد — این باقی‌ماندهٔ H-12 است و در UI به‌صورت «نامعلوم + بررسی دوباره + مسیر لاگ روی سرور» صادقانه است. | جزئی |
| ۷ | لغو عملیات در حال اجرا | انتقال‌ها و عملیات read-only واقعاً قابل‌لغو هستند: `cancelTransfer` (state پروسه) + `OperationSession.isCancelled` در callbackهای JSch، دکمهٔ لغو در نوتیفیکیشن → `OperationCenter.cancel` (اول پرچم، بعد `job.cancel`)؛ مسیر پاک‌سازی هم اجرا می‌شود. عملیات detached (آپدیت/ریستور/نصب) عمداً **قابل‌لغو معرفی نشدند**، چون کار روی سرور ادامه دارد و دکمهٔ لغو فقط دروغ می‌گفت. | منطقاً درست؛ اجرا نشده |
| ۸ | جلوگیری از اجرای دوبارهٔ عملیات فعال | سه لایه: گارد صریح `if (running != null) return`، قواعد `AlreadyRunning`/`FamilyBusy` در رجیستری (id و خانوادهٔ انحصاری)، و پیام کاربرپسند در محل (`«یک عملیات دیگر روی این سرور در حال اجراست…»`). `begin` قبل از هر کار اجرا می‌شود، پس دو تپ هم‌زمان (یا تپ در حین بازسازی) نمی‌تواند task برگشت‌ناپذیر را دوبار اجرا کند. | منطقاً درست؛ اجرا نشده |

---

## ۶) چه چیزی باقی مانده؟

1. **باقی‌ماندهٔ H-12 (پروسه/ربوت):** اگر پروسهٔ اپ کشته شود یا گوشی ری‌استارت شود، poller برنمی‌گردد. کار روی سرور (nohup + فایل لاگ) باقی می‌ماند و UI فعلی «نامعلوم + بررسی دوباره» می‌دهد، اما «ازسرگیری خودکار پس از مرگ پروسه» نیاز به WorkManager/ذخیرهٔ وضعیت عملیات و طراحی جدا دارد و در این فاز آگاهانه انجام نشد.
2. **فرم‌های ویزارد/افزودن سرور:** فیلدهای متنی (دامنه، پورت، رمز ادمین) همچنان `remember` هستند؛ چرخش آن‌ها را پاک می‌کند (این یک نقص قدیمی و جدا از CR-01 است). عمداً رمزها را به رجیستری پروسه منتقل نکردم تا عمر ماندگاری رازها بیشتر نشود؛ اگر بخواهید، در فاز بعد با `rememberSaveable` یا state محدود به صفحه انجام می‌شود.
3. **ناپایداری `profileId` در `AddServerScreen`:** `profileId` با `remember` ساخته می‌شود، پس با چرخش UUID تازه می‌شود و pin یادگرفته‌شده در حین تست به سرور ذخیره‌شده نمی‌رسد. این یک باگ واقعی جداگانه است (به CR-01 مربوط است ولی رفع آن نیاز به بازطراحی جریان test→save دارد) و در این فاز دست نخورد؛ برای فاز بعد ثبت می‌شود.
4. **نسخهٔ فارسی اعداد:** اعداد پیام‌های جدید با `PersianFormat.digits` تولید می‌شوند (سازگار با بقیهٔ کد).
5. **i18n (H-11):** رشته‌های نوتیفیکیشن مثل بقیهٔ کد پروژه فارسی و درون‌خطی هستند؛ `strings.xml` عمداً اضافه نشد.
6. **تست روی دستگاه:** هشت سناریو باید روی دستگاه واقعی اجرا و ثبت شوند؛ ابزارش اینجا نبود.

---

## ۷) آیا CR-01 واقعاً رفع شد یا جزئی؟

**برای مسئلهٔ اصلی که در فاز ۱ توصیف شد — «بازسازی Activity، state عملیات را از UI جدا می‌کند» — کامل رفع شد:** هیچ عملیاتی دیگر در scope مربوط به Composition اجرا نمی‌شود؛ هیچ state عملیاتی در `remember` نمانده (همهٔ ۳۵ نقطه و همهٔ متغیرهای مؤثر منتقل شدند)؛ و پایدارسازی با سرویس foreground هم اضافه شد.

**اما دو استثنا را باید صریح گفت تا «کامل» ادعا نشود:**
- **مرگ پروسه/ربوت** (بالا، بند ۱): عملیات ادامه می‌دهد ولی poller برنمی‌گردد → وضعیت «نامعلوم» صادقانه است، نه «بازیابی».
- **سناریوهای اجرایی:** بدون کامپایل و بدون دستگاه، «رفع» بر پایهٔ خواندن کد و تست‌های واحدِ نوشته‌شده است، نه اجرای موفق. تا زمانی که یک بیلد سبز + اجرای هشت سناریو نداشته باشیم، این رفع «طراحی‌شده و بازبینی‌شده» است، نه «اثبات‌شده».

حکم: **CR-01 در محدودهٔ خودش رفع شد؛ H-12 فقط زیرساخت گرفت (سرویس foreground + مالکیت پروسه‌ای) و کامل نشد.**

---

## ۸) وضعیت بیلد و گیت‌های مخزن

- `python3 tools/check.py` → **`gates OK`** (قبل و بعد از همهٔ تغییرات اجرا شد؛ دو گیت رشته‌ای به‌روزرسانی شد و دلیلش در بخش ۳ آمده).
- **بیلد اجرا نشده** (نه JDK، نه SDK، نه Gradle، نه شبکهٔ Maven). بنابراین «بیلد سبز» تأیید نمی‌شود.
- **تست واحد اجرا نشده** (همان دلیل). ۲۲ تست جدید نوشته شد.
- هیچ `commit` و `push` انجام نشد؛ شاخه همان `arena/5f754438-mrm-server` روی `ed14cc5` است و `PHASE-1-AUDIT-REPORT.md` دست‌نخورده مانده است.

---

## ۹) آیا تغییر معماری بیشتری لازم است؟

**در این فاز نه.** لایهٔ فعلی حداقلِ چیزی است که CR-01 را اصولی می‌بندد: یک مالک پروسه‌ای + یک رجیستری state + یک سرویس foreground + قواعد single-flight. افزودن ViewModel/Navigation/Hilt در این مرحله فقط سطح تغییر را بالا می‌برد بدون آنکه چیزی را که باقی مانده (مرگ پروسه) حل کند.

**پیشنهاد برای فاز بعد (نه بیشتر):**
1. پل نازک `ViewModel` روی `OperationCenter` **فقط اگر** صفحه‌ای به `SavedStateHandle` یا چرخهٔ حیات دقیق‌تر نیاز پیدا کند (API آماده است).
2. برای باقی‌ماندهٔ H-12: ثبت عملیات‌های detached در یک store پایدار + `WorkManager` برای «ازسرگیری poll» پس از مرگ پروسه.
3. رفع `profileId` ناپایدار در `AddServerScreen` و انتقال فرم‌های حساس به `rememberSaveable` (بدون نگه‌داشتن رمز در رجیستری پروسه).

---

### خلاصهٔ یک‌خطی
مالکیت ۳۵ عملیات از Composition به یک لایهٔ process-scoped با `StateFlow` و سرویس foreground منتقل شد؛ دانلود/آپلود حالا temp-first با تأیید اندازه و پاک‌سازی در مسیر خطا/لغو هستند؛ `CancellationException` دیگر بلعیده نمی‌شود و قطع SSH وضعیت `UNKNOWN` صریح می‌دهد. `gates OK` است، اما کامپایل/دستگاه در این محیط ممکن نبود، پس تأیید نهایی نیاز به بیلد سبز و اجرای هشت سناریو دارد.
