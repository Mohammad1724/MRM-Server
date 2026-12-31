# گزارش فاز ۰ + فاز A — پایهٔ اجرایی و یکسان‌سازی توکن‌های رنگ

> شاخه: `arena/5f754438-mrm-server` · PR: **#10** · HEAD: `b88da67`
> CI: **سبز** — `gates OK` + **۲۰۸ تست اجراشده، ۰ شکست، ۰ skip، در ۱۶ کلاس** + `assembleRelease` موفق (Run `53012792499`)

---

## ۱. خلاصه اقدامات

1. **فاز ۰ (پایهٔ اجرایی):** کار تمام فازهای قبلی Commit و Push شد و PR #10 باز شد تا CI واقعی اجرا شود. حاصل اولین اجرا سه **خطای واقعی کامپایل** و سپس **۶ تست شکسته** بود که همه اصلاح شدند.
2. **بهبود ابزار CI:** گام تست و گام APK جدا شدند، خروجی Gradle در فایل ذخیره می‌شود، خطاها و پیام‌های assertion به‌صورت Annotation منتشر می‌شوند و تعداد تست‌های اجراشده به‌صورت Notice گزارش می‌شود.
3. **فاز A (یکسان‌سازی توکن رنگ):** همهٔ ۴۲ رنگ hardcoded به `MrmTokens.kt` منتقل شدند؛ هیچ مقدار و هیچ ظاهری تغییر نکرد.
4. **گیت جدید در `tools/check.py`:** رنگ literal بیرون از `MrmTokens.kt` ممنوع شد و ارجاع به توکن ناموجود (که خطای کامپایل است) گیت گرفت. گیت‌های قدیمی هم بازنویسی شدند تا از رشتهٔ literal به زنجیرهٔ alias توکن متصل شوند.

---

## ۲. مشکلات شناسایی‌شده (در همین فاز)

| # | مشکل | محل دقیق | شاهد |
|---|---|---|---|
| P0-1 | **کد کامپایل نمی‌شد** — `MAX_ENTRIES` بعد از استفاده در مقدار اولیهٔ property تعریف شده بود (ترتیب مقداردهی در object) | `operation/ProcessStateRegistry.kt:74` در برابر `:100` | Annotation گیت‌ها در Run `53008777065` |
| P0-2 | `isTerminal` روی `OperationSnapshot` وجود ندارد (روی `OperationPhase` است) | `operation/OperationRegistry.kt:333` | همان |
| P0-3 | `runCatching { exec(...) }` نتیجهٔ تودرتو می‌ساخت: `exec` خودش `Result<SshResult>` برمی‌گرداند، پس `.exitCode` حل نمی‌شد | `MainActivity.kt:9649` | همان |
| P0-4 | همان اشتباه `isTerminal` در تست | `OperationOutcomeTest.kt:73` | Run `53009265532` |
| P0-5 | تست‌ها `serverId = "A"` می‌کاشتند ولی با `"1"` resolve می‌کردند ⇒ سه تست روی سرور قفل‌شده شکست | `OperationServerLockTest.kt:33` | Run `53010030889` |
| P0-6 | fixture تست، خودش توسط قاعدهٔ «سرور پاک» فاز ۲.۲.۱ رد می‌شد ⇒ دو رکورد از سه رکورد ساخته نمی‌شد | `OperationOutcomeTest.kt` | همان |
| P0-7 | assertion روی متن قبل از `shellQuote` بود؛ `privileged()` کوتیشن‌ها را دوباره escape می‌کند | `TransferVerifyTest.kt` | همان |
| P0-8 | تست `finalizeUpload` متن **قدیمی** (قبل از بازنویسی staging در ۲.۱) را pin کرده بود | `BackupTest.kt:172` | همان |
| A-1 | ۴۲ رنگ literal در دو فایل؛ سه «نیوی» تقریباً یکسان؛ دو مقدار متفاوت برای error و success | `MainActivity.kt:169-194` + ۱۱ رنگ inline + `RawLogTerminal.kt:83-85,453` | گزارش ممیزی C2 |
| A-2 | گیت‌های `check.py` به **متن literal** وابسته بودند، نه به معنا | `tools/check.py` (گیت‌های contrast و token) | `gates` قرمز بین دو Commit |

> **درس مهم فاز ۰:** گیت متنی جای build را نمی‌گیرد. سه خطای کامپایل و شش تست شکسته هفته‌ها «PASS در سطح پیاده‌سازی» گزارش شده بودند در حالی که هیچ‌گاه کامپایل نشده بودند. این ادعا در این گزارش تصحیح شده است.

---

## ۳. اصلاحات انجام‌شده

### ۳.۱ فاز ۰ — کامپایل
- `ProcessStateRegistry`: `MAX_ENTRIES` به **ابتدای** بدنهٔ object منتقل شد (با توضیح اینکه object به ترتیب اعلان مقداردهی می‌شود).
- `OperationRegistry.trimTerminal`: `it.phase.isTerminal`؛ و **رکورد UNKNOWN دیگر evict نمی‌شود** — تنها شاهد اینکه یک کار detached روی سرور ممکن است هنوز در حال اجرا باشد؛ حذف آن یعنی آزاد کردن قفل بدون شاهد. (این تغییر امن‌تر است، نه looser.)
- `MainActivity`: `runCatching { … }.getOrNull()?.getOrNull()?.exitCode == 0` با توضیح دو لایهٔ Result.

### ۳.۲ فاز ۰ — تست‌ها (منطق محصول تغییر نکرد)
- `OperationServerLockTest`: `serverId` پیش‌فرض به `"1"` تغییر کرد (هم‌راستا با id‌ها).
- `OperationOutcomeTest`: fixture به‌صورت کار «غیرانحصاری/فقط‌خواندنی» کاشته می‌شود تا قاعدهٔ سرور پاک آن را رد نکند؛ خودِ قاعده در `OperationServerLockTest` پوشش دارد.
- `TransferVerifyTest`: به‌جای کوتیشن داخلی، نشانگر `size=%s` بررسی می‌شود (با پیام assertion).
- `BackupTest`: تست به قرارداد جدید (staging در دایرکتوری مقصد → بررسی تعداد بایت → `mv` اتمیک → checksum → `chmod 600` → پاک‌سازی) به‌روزرسانی شد؛ **قبل از Push** رشتهٔ تولیدشدهٔ Kotlin در پایتون شبیه‌سازی و هر ۹ assertion + دو ترتیب مهم تأیید شد.

### ۳.۳ CI
- تفکیک «Unit tests» و «Release APK» تا گام شکست‌خورده مشخص باشد.
- `--console=plain` + `tee` به `gradle-tests.log`/`gradle-assemble.log`، آپلود Artifact در شکست.
- گام «Publish build errors as annotations»: خطاهای کامپایلر + پیام `failure` از XML نتایج JUnit به Annotation تبدیل می‌شوند (حداکثر ۱۰ مورد).
- گام «Test summary»: `::notice::Unit tests executed: N in M classes, failed: F, skipped: S`.

### ۳.۴ فاز A — یک منبع برای رنگ
- `MrmTokens.kt`: دو object تازه
  - `MrmAppColors`: **دقیقاً** همان مقادیری که امروز روی صفحه است؛ هرجا مقدار با `MrmColors` یکسان است، alias شده و هرجا متفاوت است، مقدار فعلی با ذکر نقش هدف در کامنت نگه داشته شده (مثلاً `Error = #F28B82` در برابر `MrmColors.Error = #E45D66`).
  - `MrmAppShapes`: `Card = 12.dp` (مقدار امروز) و `Control = MrmShapes.Control`.
- `MainActivity.kt`: بلوک ۲۶ خطی رنگ‌ها و ۱۱ رنگ inline به ارجاع توکن تبدیل شدند؛ **نام‌های محلی حفظ شد** تا هیچ call site تغییر نکند.
- `RawLogTerminal.kt`: پالت ترمینال دیگر دوباره اعلان نمی‌شود.
- نتیجه: `Color(0x…)` در کل سورس فقط در `MrmTokens.kt` (۴۲ مورد، همه در یک فایل) وجود دارد.

### ۳.۵ گیت‌های جدید
- ممنوعیت `Color(0x` در هر فایل به‌جز `MrmTokens.kt`.
- وجود `MrmAppColors` / `MrmAppShapes`.
- **هر ارجاع `MrmAppColors.X` / `MrmAppShapes.X` باید تعریف شده باشد** (این گیت در همین جلسه یک خطای کامپایل واقعی گرفت: `MrmAppColors.CardRaised` ارجاع داده شده بود ولی تعریف نشده بود).
- `app_color()` در `check.py`: گیت‌های contrast حالا زنجیرهٔ `MainActivity → MrmAppColors → MrmColors` را دنبال می‌کنند و بدنهٔ هر object جداگانه استخراج می‌شود تا `MrmColors.Error` روی `MrmAppColors.Error` سایه نیندازد.

---

## ۴. فایل‌های تغییرکرده

| فایل | تغییر |
|---|---|
| `app/src/main/java/com/mrm/server/MainActivity.kt` | پالت به توکن، ۱۱ رنگ inline، ۳ خطای کامپایل |
| `app/src/main/java/com/mrm/server/ui/designsystem/MrmTokens.kt` | `MrmAppColors` + `MrmAppShapes` |
| `app/src/main/java/com/mrm/server/ui/update/RawLogTerminal.kt` | پالت ترمینال از توکن |
| `app/src/main/java/com/mrm/server/operation/ProcessStateRegistry.kt` | ترتیب `MAX_ENTRIES` |
| `app/src/main/java/com/mrm/server/operation/OperationRegistry.kt` | `phase.isTerminal` + عدم evict رکورد UNKNOWN |
| `app/src/test/java/com/mrm/server/BackupTest.kt` | تست قرارداد staging |
| `app/src/test/java/com/mrm/server/TransferVerifyTest.kt` | assertion متناسب با `shellQuote` |
| `app/src/test/java/com/mrm/server/OperationServerLockTest.kt` | هم‌راستایی `serverId` |
| `app/src/test/java/com/mrm/server/OperationOutcomeTest.kt` | fixture + `phase.isTerminal` |
| `tools/check.py` | resolver + ۴ گیت رنگ + بازنویسی گیت‌های وابسته به literal |
| `.github/workflows/build-apk.yml` | تفکیک گام‌ها + Annotation + Test summary + Artifact شکست |
| `.gitignore` | `__pycache__/`, `*.pyc` |

مجموع نسبت به `ed14cc5`: ۲۸ فایل، ۵٬۹۰۳ درج، ۳۸۱ حذف (شامل فایل‌های تست جدید فازهای قبل).

---

## ۵. مشکلات باقی‌مانده (کشف‌شده در این فاز)

| # | مورد | شدت | وضعیت |
|---|---|---|---|
| B-1 | **قفل family بین سرورها مشترک است**: `begin()` در حالت `exclusive` فقط `it.family == family` را می‌بیند و `serverId` را فیلتر نمی‌کند؛ یعنی UNKNOWN شدن «maint-run» روی سرور A، شروع همان family روی سرور B را هم رد می‌کند — در تناقض با سیاست مستند «سرورهای دیگر تحت تأثیر نیستند» | بالا | **اصلاح نشد** (تغییر معنای قفل است و باید در فاز مستقل با تأیید انجام شود) |
| B-2 | مقادیر رنگی هنوز واگرا هستند (Error/Success/border دو مقدار دارند) | متوسط | فقط متمرکز شد؛ یکسان‌سازی = تغییر بصری، منتظر تأیید |
| B-3 | ۳۷۱ `remember` در برابر ۲۲ `rememberSaveable` | متوسط | باقی |
| B-4 | صفر تست UI/دستگاهی | بالا | باقی |
| B-5 | تایپوگرافی hardcoded (۴۰۲ `fontSize`) | بالا | فاز C |

---

## ۶. نتایج تست‌ها

| اجرا | نتیجه |
|---|---|
| `python3 tools/check.py` (محلی) | `gates OK` — exit 0 |
| CI Run `53012792499` | **success** — گیت‌ها OK |
| `:app:testReleaseUnitTest` | **۲۰۸ تست در ۱۶ کلاس، ۰ شکست، ۰ skip** (شاهد: Notice همان Run) |
| تست دستگاهی / UI | **۰ تست وجود دارد؛ اجرا نشد** — ادعایی هم مطرح نمی‌شود |

---

## ۷. وضعیت Build

- `:app:assembleRelease` **موفق** و APK در Artifact آپلود شد (Run `53012792499`).
- **تصحیح ادعای قبلی ممیزی (H3):** با `AGP 8.5.2` و `compileSdk=35` ساخت **شکست نمی‌خورد**؛ ریسک واقعی نبود. H3 از «بالا» به «پایین/مشاهده‌ای» تنزل می‌کند (فقط هشدار نسخه).
- `gradlew` در مخزن اجرایی نیست و CI خودش `chmod +x` می‌زند (بدون تغییر).

---

## ۸. بررسی Regression

- **ظاهر:** هیچ مقدار رنگی تغییر نکرد (هر مقدار بایت‌به‌بایت همان مقدار قبلی است)؛ تنها منبع آن عوض شد.
- **رفتار:** در محصول فقط دو تغییر رفتاری هست، هر دو fail-safe: (۱) رکورد UNKNOWN دیگر با trim حذف نمی‌شود، (۲) ترتیب مقداردهی ثابت شد. تست‌های قفل و outcome همه سبزند.
- **CI:** گام‌های Keystore و Artifact دست‌نخورده؛ فقط گام‌های تست/APK تفکیک شدند.
- **تعهد نقض‌نشده:** هیچ مدل داده، قرارداد SSH/API، یا منطق دامنه تغییر نکرد.

---

## ۹. میزان پیشرفت

| فاز نقشهٔ راه | وضعیت |
|---|---|
| فاز ۰ (پایهٔ اجرایی) | ✅ **کامل** — CI سبز، ۲۰۸ تست واقعی، APK |
| فاز A (توکن رنگ، بدون تغییر ظاهر) | ✅ **کامل** |
| فاز B (دسترس‌پذیری) | ⏳ شروع نشده |
| فاز C (تایپوگرافی/فاصله) | ⏳ |
| فاز D (حرکت/بازخورد) | ⏳ |
| فاز E (واکنش‌گرایی) | ⏳ |
| فاز F (معماری + تست UI) | ⏳ |

از ۲۳ مشکل ممیزی، ۳ مورد بسته شد (C2→متمرکز، H3→منتفی، H4→نیمه: واحد سبز، UI باقی) و ۱ باگ تازه (B-1) اضافه شد.

---

## ۱۰. پیشنهاد فاز بعدی

**فاز B — دسترس‌پذیری** (کم‌ریسک‌ترین تغییر با بیشترین اثر کاربر):
1. بازبینی هر ۳۰ `Icon(…, null)`: تزئینی بماند یا `contentDescription` بگیرد.
2. اعمال `minimumInteractiveComponentSize()` روی کنترل‌های تعاملی و اثبات ≥48dp.
3. سمانتیک نمودارها/نوارها (مقدار به‌صورت متن، نه فقط رنگ).
4. بررسی Font Scaling ۱.۳ و ۲.۰ روی سه صفحهٔ پرترافیک.

**گزینهٔ موازی (نیازمند تصمیم شما):** اصلاح B-1 (قفل family بین سرورها) — تغییر کوچک اما در معنای قفل عملیات؛ اگر تأیید کنید در فاز مستقل با تست اختصاصی انجام می‌شود.
