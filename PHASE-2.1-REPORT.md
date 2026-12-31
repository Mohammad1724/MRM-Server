# گزارش فاز ۲.۱ — تثبیت و اصلاح صحت (D1–D5، R2، R9)

- **مبنای کار:** `PHASE-2-REPORT.md` و `PHASE-2-VALIDATION-REPORT.md` (حکم NEEDS FIXES، بخش ۸ فهرست اصلاحات).
- **دامنه:** فقط رفع نقص‌های ۲.۱. هیچ قابلیت تازه، هیچ بازطراحی معماری و هیچ تغییر گستردهٔ UI انجام نشده است. فاز ۳ شروع نشده است.
- **وضعیت گیت:** `git log --oneline -1` = `ed14cc5` (همان کامیت پایه). **هیچ commit و هیچ push انجام نشده است.**
- **وضعیت اجرایی محیط:** JDK، Android SDK، Gradle، `kotlinc`، `adb` و دسترسی به Maven Central در این محیط موجود نیستند. بنابراین build، تست واحد و تست دستگاه **قابل اجرا نبودند** و در بخش ۵ همین گزارش صریحاً به‌عنوان «اجرا نشده» ثبت شده‌اند. تنها ابزار اجرایی موجود، دروازهٔ `python3 tools/check.py` و بررسی‌های ساختاری/تعادل براکت است.

---

## ۱) وضعیت هر نقص پیش از اصلاح

| کد | محل (پیش از اصلاح) | رفتار غلط |
|---|---|---|
| **D1** | `OperationService.kt:79-90` | خطای `startForeground()` با `runCatching` بلعیده می‌شد؛ سرویس در حالت ناسازگار می‌ماند و پلتفرم آن را با `RemoteServiceException` می‌کشت. هیچ مسیر خروج امن و هیچ علامتی به لایهٔ نوتیفیکیشن داده نمی‌شد. |
| **D2** | `MainActivity.kt:9692` | دکمهٔ «لغو» درون‌برنامه‌ای فقط `cancelTransfer = true` می‌کرد؛ هیچ‌جا `OperationCenter.cancel` صدا زده نمی‌شد. تنها مسیر واقعی لغو، اکشن نوتیفیکیشن (`OperationService:36`) بود. نتیجه: Job هرگز واقعاً لغو نمی‌شد و در برخی ترتیب‌ها نتیجهٔ دیررس می‌توانست ثبت شود. |
| **D3** | `OperationCenter.kt:110` | بازگشت عادی از بلوک به‌طور پیش‌فرض **SUCCEEDED** ثبت می‌شد. `finishAs`/`ensureActive` بی‌استفاده بودند و هیچ بلوکی نتیجهٔ واقعی خود را ثبت نمی‌کرد؛ پس هر عملیاتی که بلوکش بدون خطا تمام می‌شد سبز نمایش داده می‌شد، حتی اگر نتیجهٔ واقعی روی سرور نامعلوم بود. |
| **D4** | `MainActivity.kt:7706` و `:9384` | پیام لغو آپلود به‌صورت خوش‌بینانه می‌گفت «فایل موقت روی سرور پاک شد»، بدون آنکه نتیجهٔ واقعی پاک‌سازی بررسی شده باشد. |
| **D5** | `Backup.kt:707,711` | نهایی‌سازی آپلود با `install` از `/tmp` به مقصد انجام می‌شد؛ بین فایل‌سیستم‌ها این یک «کپی» است نه rename اتمیک. فایل ناقص می‌توانست زیر نام نهایی ظاهر شود. |
| **R9** | `OperationRegistry.kt` | قفل خانواده فقط بر اساس `isRunning` بود؛ رکورد UNKNOWN خانواده را قفل نمی‌کرد و هیچ مسیر آزادسازی/انقضای مشخصی وجود نداشت. |
| **R2** | `OperationCenter.kt` | `scope.launch` بلافاصله کوروتین را اجرا می‌کرد، پیش از آنکه `active[id]` ثبت شود؛ اگر بلوک سریع تمام می‌شد، `finally` رکورد مرده را حذف نمی‌کرد (no-op) و `cancel()` هدف تمام‌شده می‌گرفت. |

---

## ۲) دقیقاً چه اصلاح شد

### D1 — خروج امن از شکست `startForeground` (`OperationService.kt`)
- `OperationService.kt:79` → نتیجهٔ فراخوانی در `enteredForeground` نگه داشته می‌شود (`runCatching{...}.isSuccess`)، نه بلعیده.
- `:90` → در صورت شکست: `OperationCenter.onForegroundUnavailable()` سپس `finishService()` (`stopForeground(STOP_FOREGROUND_REMOVE)` + `stopSelf()`). هیچ استثنایی پرتاب نمی‌شود و **عملیات در `OperationCenter` دست‌نخورده ادامه می‌یابد**.
- `OperationNotifier.unavailable()` با پیاده‌سازی پیش‌فرض `Unit` اضافه شد؛ `ForegroundOperationNotifier` با `lastAttemptId`/`refusedId` **یک تلاش به‌ازای هر شناسهٔ عملیات** انجام می‌دهد و روی همان شناسه تکرار نمی‌کند (بدون طوفان تلاش)، و `stop()` پس از تسلیم شدن سرویس، `ACTION_STOP` نمی‌فرستد.
- سازگاری نسخه‌ها: شاخهٔ `Build.VERSION_CODES.Q` برای `startForeground` سه‌آرگومانی و شاخهٔ قدیمی‌تر دست‌نخورده مانده‌اند؛ مسیر خروج هم برای N+ و پایین‌تر جداگانه نوشته شده است.

### D2 — یک مکانیزم مرکزی برای لغو (`MainActivity.kt` + `ProcessStateRegistry.kt`)
- `ProcessStateRegistry.kt:171` → `OperationHost.cancelRunning()`: شناسه‌ها را **از خود رجیستری** می‌خواند (`isRunning && family == family && serverId == serverId`) و برای هرکدام `OperationCenter.cancel(id)` می‌زند؛ پس شناسهٔ لغوشده دقیقاً همان شناسهٔ ثبت‌شده است.
- `MainActivity.kt:9812` → دکمهٔ لغو درون‌برنامه‌ای: `cancelTransfer = true` (فلگ همکارانه برای متوقف کردن حلقهٔ مسدودکنندهٔ JSch) **به‌همراه** `transfers.cancelRunning()`. هر دو مسیر (نوتیفیکیشن و دکمهٔ درون‌برنامه) به یک مکانیزم می‌رسند.
- مسیرهای انتقال بکاپ و مدیر فایل هر دو یک شکل دارند: `check(!cancelTransfer && !session.isCancelled)` داخل حلقه، `catch (cancelled: CancellationException) { throw cancelled }` (لغو هرگز به موفقیت تبدیل نمی‌شود) و `finally` با `withContext(NonCancellable)` برای پاک‌سازی فایل موقت — پاک‌سازی موقت حفظ شده است.
- `MainActivity.kt:9436` و `:9622` → شاخهٔ لغوِ واقعی با `finishAs(OperationPhase.CANCELLED, ...)` ثبت می‌شود (نه FAILED و نه SUCCEEDED).
- `OperationCenter.kt:121` → اگر بلوکی لغو خودش را ببلعد و عادی برگردد، وضعیت **CANCELLED** ثبت می‌شود، نه UNKNOWN و نه SUCCEEDED.

### D3 — نتیجهٔ واقعی، نه پیش‌فرض سبز (`OperationCenter.kt` + همهٔ بلوک‌های عملیات)
- `OperationCenter.kt:130` → حالت پیش‌فرض بازگشت عادی اکنون **UNKNOWN** است با توضیح فارسی «نتیجهٔ این عملیات ثبت نشد…». SUCCEEDED فقط با ثبت صریح ممکن است.
- سه کمک‌تابع روی `OperationSession`: `succeed(detail)` (`:259`)، `fail(error, detail)` (`:262`)، `markUnknown(detail)` (`:266`) — همه از `finishAs` عبور می‌کنند.
- محافظت از وضعیت پایانی: `OperationRegistry.finish` اگر رکورد دیگر `RUNNING` نباشد، تغییری نمی‌دهد؛ پس نتیجهٔ دیررس هرگز CANCELLED/FAILED/UNKNOWN را بازنویسی نمی‌کند. `update` هم پس از پایانی‌شدن نادیده گرفته می‌شود.
- **همهٔ ۳۶ محل `launch` در `MainActivity.kt` بازبینی و نتیجه‌گیری شدند** (بازبینی خودکار: ۳۶ محل، ۳۶ محل دارای `succeed/fail/markUnknown/finishAs`). معیارها برای هر بلوک از منطق واقعی گرفته شده است، نه از متن UI:
  - نگهداری (maint): probe موفق → `succeed()`؛ probe ناموفق → `fail()`؛ پیش‌نیاز برقرارنشدن/شروع‌نشدن detached → `fail()`؛ `DONE` با کد خروج ۰ → `succeed()`؛ کد خروج غیرصفر → `fail()`؛ پایان پنجرهٔ پایش → `markUnknown()`.
  - بکاپ: probe، حذف، دانلود (با تأیید تعداد بایت)، آپلود (با تأیید حجم staging و rename اتمیک) → `succeed()`؛ خطاها → `fail()`؛ آپلود/ری‌استور بدون نتیجه → `markUnknown()`.
  - نصب پنل (۳ ویزارد)، نصب تانل، مدیریت PasarGuard، مدیریت تانل، سرویس‌ها، ترمینال، سلامت، مدیر فایل (باز کردن پوشه، عملیات، مشخصات، آپلود/دانلود) و پیش‌بررسی‌ها → همه بر اساس `exitCode`/نتیجهٔ پارس‌شده ثبت می‌شوند.
  - «نتیجهٔ فنی، نه نام متغیر»: مثلاً در ترمینال، `exitCode == 0` موفق و غیرصفر ناموفق ثبت می‌شود (خروجی به کاربر نشان داده می‌شود)؛ در خواندن لاگ پنل، لاگ خالی «موفق» است چون خواندن انجام شده و پیام جدا دارد.
- **نقص ازپیش‌موجود که همین‌جا رفع شد:** در هر سه ویزارد نصب پنل، `finishChecks` روی همان خانوادهٔ عملیات (`wizard:*`) اجرا می‌شد در حالی که رکورد نصب هنوز `RUNNING` بود؛ `begin()` برای خانوادهٔ انحصاری `FamilyBusy` برمی‌گرداند و در نتیجه بلوک «بررسی وضعیت نصب» **هرگز اجرا نمی‌شد** (ویزارد در حالت INSTALLING گیر می‌کرد). با ثبت `succeed()` پیش از `finishChecks`، رکورد نصب پایانی می‌شود و بررسی وضعیت واقعاً اجرا می‌شود. (تحلیل ایستا؛ در دستگاه اجرا نشده است.)

### D4 — پیام‌های لغو با نتیجهٔ واقعی پاک‌سازی هم‌خوان شد
- `MainActivity.kt:7763` (آپلود بکاپ) و `:9463` (آپلود مدیر فایل): ادعای «فایل موقت پاک شد» حذف شد. پیام اکنون: «نسخهٔ ناقص ساخته نشد. اگر فایل موقت روی سرور مانده باشد، از مدیر فایل پاکش کن.»
- مسیر شکستِ مدیر فایل که `tempRemoved` واقعی را می‌داند، همچنان دقیق است: «پاک شد» فقط وقتی `tempRemoved == true`، و «باید دستی پاک شود» وقتی پاک‌سازی تأیید نشده (`:9601`/`:9603`).

### D5 — نهایی‌سازی اتمیک بکاپ (`Backup.kt:712`)
`finalizeUploadCommand` بازنویسی شد تا الگوی مرجع `FileManager.transferScript` را دنبال کند:
1. `stage=$BACKUP_DIR/.$name.staging` — فایل موقت **در همان پوشهٔ مقصد**.
2. پیش‌بررسی‌ها: symlink بودن `part` (`exit 12`)، خالی بودن (`exit 11`)، وجود از قبل `final`/`side` (حتی با `sudo -n test`) → `exit 12`.
3. `install -m 600 "$part" "$stage"` سپس مقایسهٔ اندازهٔ `part` و `stage`؛ ناسازگاری → `rm -f "$stage"; echo partial; exit 14`.
4. `mv -f "$stage" "$final"` — rename اتمیک در همان فایل‌سیستم.
5. sidecar sha256 با `.part` موقت و `mv` بعدی، سپس `chmod 600`.
6. پاک‌سازی staging در **همهٔ** مسیرهای شکست (شامل شکست mv در مسیر کاربر و مسیر sudo: `exit 23`, `exit 15`)؛ `rm -f "$part"` فقط پس از موفقیت.
7. مسیر sudo برای پوشهٔ محافظت‌شده با همان ترتیب staging → تأیید اندازه → rename حفظ شد؛ مجوزها (`install -m 600`، `chmod 600`) حفظ شده‌اند.
8. هیچ نوشتنی مستقیم روی نام نهایی انجام نمی‌شود (تنها راه ورود، `mv` فایل تأییدشده است).

### R9 — قفل خانواده پس از UNKNOWN (`OperationRegistry.kt` + `ProcessStateRegistry.kt`)
- `OperationSnapshot.keepsFamilyLocked(now, ttl)` (`:76`): RUNNING یا UNKNOWNِ داخل پنجرهٔ TTL خانواده را قفل نگه می‌دارد. `begin()` از همین تابع استفاده می‌کند.
- `DEFAULT_UNKNOWN_TTL_MILLIS = 30 دقیقه` (`:259`): قفل **هرگز دائمی نیست**؛ پس از انقضا مسیر بازیابی خودکار است.
- `OperationRegistry.resolveUnknown(family, serverId)` (`:232`) و `OperationCenter.clearUnknown` (`:187`) و `OperationHost.clearUnknown()` (`ProcessStateRegistry.kt:185`): آزادسازی **فقط** با یک بررسی تازهٔ موفق (probe/recheck) رخ می‌دهد، نه با حدس.
- در UI دو پیام متفاوت است: «یک عملیات دیگر در حال اجراست» در برابر «وضعیت عملیات قبلی نامعلوم است؛ اول «بررسی دوباره» را بزن» (نگهداری و بکاپ) — کاربر مسیر بازیابی را می‌بیند.
- وضعیت درون‌حافظه پس از UNKNOWN درست است: رکورد پایانی با `detail` و `finishedAtMillis` می‌ماند و `registry.finish` بعدی آن را تغییر نمی‌دهد (تست‌ها).

### R2 — ترتیب ثبت `active` و شروع کوروتین (`OperationCenter.kt:110-158`)
- `scope.launch(start = CoroutineStart.LAZY)` → ثبت `active[id] = Active(job, session)` → `syncNotifier(force = true)` → `job.start()`. کوچک‌ترین تغییر ممکن؛ single-flight (`registry.begin`) دست‌نخورده و همچنان **پیش از** هر اجرا انجام می‌شود، بنابراین رگرسیونی در تک‌اجرایی رخ نداده است.

---

## ۳) فایل‌های تغییرکرده

| فایل | تغییر ۲.۱ |
|---|---|
| `app/src/main/java/com/mrm/server/operation/OperationService.kt` | D1: خروج امن + `unavailable()` + یک‌تلاش‌به‌ازای‌هرعملیات |
| `app/src/main/java/com/mrm/server/operation/OperationCenter.kt` | D3 پیش‌فرض UNKNOWN، `succeed/fail/markUnknown`، CANCELLED برای لغو بلعیده‌شده، `clearUnknown`، `onForegroundUnavailable`، R2 lazy-start |
| `app/src/main/java/com/mrm/server/operation/OperationRegistry.kt` | R9: `keepsFamilyLocked`، `resolveUnknown`، TTL، `begin()` مبتنی بر قفل تازه |
| `app/src/main/java/com/mrm/server/operation/ProcessStateRegistry.kt` | D2: `OperationHost.cancelRunning()`؛ R9: `OperationHost.clearUnknown()` |
| `app/src/main/java/com/mrm/server/MainActivity.kt` | D2 لغو مرکزی، D3 ثبت نتیجه در ۳۶ بلوک عملیات، D4 پیام‌های صادق، پیام‌های UNKNOWN/FamilyBusy، import `OperationPhase` |
| `app/src/main/java/com/mrm/server/model/Backup.kt` | D5 بازنویسی `finalizeUploadCommand` |
| `app/src/test/java/com/mrm/server/OperationOutcomeTest.kt` | **جدید** — ۱۷ تست فاز ۲.۱ |

تغییرنکرده (طبق محدودیت): `PHASE-1-AUDIT-REPORT.md`, `PHASE-2-REPORT.md`, `PHASE-2-VALIDATION-REPORT.md`, `model/FileManager.kt` (فقط الگوی مرجع)، `AndroidManifest.xml`, `ssh/SshClient.kt`, `model/ShellQuote.kt`, `tools/check.py` (هر چهار مورد آخر از فاز ۲ دست‌نخورده مانده‌اند).

---

## ۴) تست‌های افزوده‌شده

`app/src/test/java/com/mrm/server/OperationOutcomeTest.kt` — ۱۷ تست (JUnit 4، همان چیدمان موجود پروژه، بدون وابستگی تازه):

**D3 (ثبت نتیجه):** `finishRecordsTheRealTerminalPhase`، `failedStaysFailedAndIsNeverGreen`، `aLateResultNeverOverwritesACancellation`، `unknownIsNotSuccessAndIsNotOverwritten`، `progressUpdatesAreIgnoredOnceTerminal`، `finishedOperationLeavesTheRunningSet`.

**R9 (قفل پس از UNKNOWN):** `unknownRecordKeepsItsFamilyLocked` (شامل انقضای TTL)، `aFreshCheckReleasesTheUnknownLock`، `resolvingUnknownIgnoresOtherServersAndFamilies`، `resolvingWithNothingUnknownIsANoop`، `snapshotKeepsFamilyLockedIsExplicitAboutRunning`.

**D5 (اتمی‌بودن و ایمنی):** `backupFinalizeStagesInsideTheDestinationDirectory` (staging داخل پوشهٔ مقصد، `mv -f`، و نبودِ `install ... "$final"`)، `backupFinalizeVerifiesSizeBeforeTheRename`، `backupFinalizeCleansStagingOnEveryFailurePath`، `backupFinalizeDeletesTheTempFileOnlyAfterSuccess`، `backupFinalizeRejectsUnsafeNames`، `fileManagerFinalizeKeepsTheSameAtomicShape`.

**D2 بخشی از پوشش:** رفتار «لغو به‌جای موفقیت» در سطح رجیستری با `aLateResultNeverOverwritesACancellation` پوشش داده شده است؛ اما مسیر UI درون‌برنامه و اکشن نوتیفیکیشن به Android/Compose وابسته است و تست واحد JVM برای آن اضافه نشد (بخش ۵ و ۶).

**D1:** تست واحد JVM ممکن نیست (`startForeground`/`ServiceInfo`/`NotificationManager` اندرویدی است و در این پروژه هیچ `Robolectric`/`androidTest` وجود ندارد). هیچ تستی برای D1 ادعا نمی‌شود.

---

## ۵) تست‌های واقعاً اجراشده و نتیجه

| بررسی | اجرا شد؟ | نتیجه |
|---|---|---|
| `python3 tools/check.py` | **بله** | **`gates OK`** (exit code 0) — پس از آخرین تغییرات کد اجرا شد |
| بررسی تعادل براکت/پرانتز روی فایل‌های تغییرکرده | **بله** | `ok` برای `MainActivity.kt` و `OperationCenter.kt` (روی `Backup.kt` این اسکریپت به‌خاطر رشته‌های `"""` هشدار کاذب می‌دهد؛ همان رفتار روی نسخهٔ commit‌شده هم هست) |
| بازبینی پوشش نتیجه در محل‌های `launch` | **بله** (اسکریپت) | ۳۶ محل `launch`، ۳۶ محل دارای ثبت نتیجه |
| `OperationOutcomeTest` (۱۷ تست) | **نه** | اجرا نشد — JDK/Gradle در محیط نیست |
| `OperationRegistryTest` (۱۶ تست) و `TransferVerifyTest` (۶ تست) | **نه** | اجرا نشد — همان دلیل |
| build/`assembleDebug`، lint، تست دستگاهی، سناریوی واقعی SSH | **نه** | اجرا نشد — Android SDK/دستگاه/شبکهٔ Maven در دسترس نیست |

**هیچ تستی در این گزارش PASS اعلام نشده است، مگر `tools/check.py` که واقعاً اجرا شد.** تست‌های Kotlin نوشته شده‌اند اما تنها اثبات‌شان «بازبینی کد و اعتبارسنجی نحوی دستی» است.

---

## ۶) مواردی که هنوز نیاز به بازبینی دارند

1. **قفل R9 در سطح خانواده است، نه در سطح سرور.** اگر عملیات `maint-run` با UNKNOWN تمام شود، عملیات خانوادهٔ دیگری مانند `backup-op` روی همان سرور قفل نمی‌شود. بستن کامل این شکاف نیازمند یک پرچم «فقط‌خواندنی/برگشت‌ناپذیر» روی همهٔ محل‌های `launch` و یک مسیر آزادسازی معتبر برای هر خانواده است. چون هیچ محل `launch` فعلی `exclusive=false` نمی‌فرستد، هر تغییر سراسری می‌توانست مسیرهای فقط‌خواندنی (probe، باز کردن پوشه، لاگ) را هم قفل کند و بازیابی را غیرممکن سازد؛ بنابراین در این فاز عمداً انجام نشد و به‌عنوان کار باقی‌مانده ثبت می‌شود.
2. **`resolveUnknown` رکورد پاک می‌کند** (نه فقط علامت‌گذاری). از دید قفل درست است و تاریخچه پاک می‌شود؛ اگر تاریخچهٔ عملیات لازم شود، باید به «علامت‌گذاری به‌عنوان حل‌شده» تغییر کند.
3. **اتصال StateFlow به Compose:** `OperationRegistry.snapshots` (StateFlow) داده‌های درست و تغییرناپذیر می‌دهد و تست‌های رجیستری همین را می‌سنجند، اما هیچ‌جا `collectAsState` مصرف نمی‌شود؛ صفحه‌ها همچنان از `rememberProcessState` استفاده می‌کنند. وصل‌کردن اسنپ‌شات‌ها به UI یک تغییر رابط کاربری است و طبق محدودیت فاز ۲.۱ انجام نشد.
4. **`finishChecks` پس از نصب پنل** فقط بر اساس «خوانده‌شدن health» نتیجه می‌دهد؛ اگر health خوانده نشود، UNKNOWN ثبت می‌شود و مسیر بازبینی خودکار برای ویزارد وجود ندارد (تا انقضای TTL).
5. **D1 روی دستگاه آزمایش نشده است.** مسیرهای `FOREGROUND_SERVICE_TYPE_DATA_SYNC` (Q+) و مسیر قدیمی‌تر دست‌نخورده‌اند، اما رفتار واقعی «پلتفرم سرویس را رد می‌کند» فقط با اجرا روی دستگاه/امیولاتور اثبات می‌شود.
6. **مسیر شکست sidecar در D5:** اگر پس از `mv` اتمیک، `sha256sum` شکست بخورد (`exit 13`)، فایل کامل زیر نام نهایی می‌ماند ولی sidecar ندارد. فایل ناقص نیست (اندازه تأیید شده)، اما بی‌sidecar است و باید در بازبینی بعدی یا حذف یا retry شود.
7. **پیام‌های فارسی** به‌صورت رشته‌های درون‌خطی اضافه شده‌اند (مطابق سبک فعلی فایل‌ها)؛ اگر پروژه به `strings.xml` مهاجرت کند، این‌ها باید منتقل شوند.

---

## ۷) وضعیت نهایی D1–D5، R2، R9

| مورد | وضعیت | توضیح کوتاه |
|---|---|---|
| **D1** | اصلاح شد (بازبینی کد؛ روی دستگاه تأیید نشد) | `enteredForeground` + `onForegroundUnavailable()` + `finishService()`؛ عملیات در `OperationCenter` سالم می‌ماند |
| **D2** | اصلاح شد | دکمهٔ درون‌برنامه و اکشن نوتیفیکیشن هر دو به `OperationCenter.cancel` می‌رسند؛ شناسه از رجیستری؛ لغو واقعاً Job را کنسل می‌کند؛ پاک‌سازی موقت حفظ شد؛ CANCELLED هرگز موفق یا FAILED ثبت نمی‌شود |
| **D3** | اصلاح شد | پیش‌فرض UNKNOWN؛ ۳۶ بلوک با نتیجهٔ واقعی؛ محافظت از بازنویسی وضعیت پایانی؛ نقص ازپیش‌موجود `finishChecks` هم رفع شد |
| **D4** | اصلاح شد | ادعای پاک‌سازی فقط با نتیجهٔ تأییدشده؛ پیام لغو صادق |
| **D5** | اصلاح شد | staging داخل پوشهٔ مقصد + تأیید اندازه + rename اتمیک + پاک‌سازی در همهٔ مسیرهای شکست + حفظ مجوزها/مسیر sudo |
| **R2** | اصلاح شد | ثبت `active` پیش از اجرا با `CoroutineStart.LAZY` + `job.start()`؛ single-flight بدون رگرسیون |
| **R9** | اصلاح شد (قفل در سطح خانواده) | قفل UNKNOWN با TTL ۳۰ دقیقه، آزادسازی فقط با بررسی تازهٔ موفق، پیام بازیابی در UI؛ شکاف «خانواده‌های دیگر» باقی‌مانده و ثبت شده |

---

## ۸) خروجی دروازهٔ مخزن

```
$ python3 tools/check.py
gates OK
$ echo $?
0
```

---

## ۹) تأیید عدم commit/push

- `git log --oneline -1` → `ed14cc5 MRM Server 1.4.58 — fix nullable state` (کامیت پایه؛ هیچ کامیت تازه‌ای ساخته نشد).
- `git push` **اجرا نشد**. هیچ branch تازه‌ای ساخته/سوییچ نشد.
- همهٔ تغییرات به‌صورت کاری و uncommitted در شاخهٔ `arena/5f754438-mrm-server` هستند.

---

## حکم نهایی

**PASS در سطح اصلاح و بازبینی کد** — هر هفت مورد (D1، D2، D3، D4، D5، R2، R9) اصلاح و مستند شده‌اند، `python3 tools/check.py` با نتیجهٔ `gates OK` اجرا شد، ۱۷ تست تازه نوشته شد و هیچ تست اجرانشده‌ای PASS اعلام نشده است.

**PASS اجرایی (build + تست + دستگاه) صادر نمی‌شود**، چون در این محیط JDK/Android SDK/Gradle/Maven وجود ندارد. برای بستن کامل فاز ۲.۱ روی ماشین دارای ابزار، این چهار دستور باید اجرا و نتیجه‌شان ضمیمه شود:

```
./gradlew :app:testDebugUnitTest --tests "com.mrm.server.*"
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
# و سناریوهای دستگاهی: شکست startForeground، لغو درون‌برنامه، لغو از نوتیفیکیشن،
# بکاپ با شبکهٔ قطع‌شده در میانهٔ آپلود (نبود فایل ناقص زیر نام نهایی)
```

فاز ۳ شروع نشده است.
