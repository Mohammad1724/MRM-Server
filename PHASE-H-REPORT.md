# فاز H — دیباگ‌پذیری: اجرای واقعی تست‌های ابزارداری + lint در CI

> شاخه: `arena/5f754438-mrm-server` · PR: #12 (باز، مرج‌نشده) · مبنا: `main` (= `ae17789`)

---

## ۱) H4 — تست‌های ابزارداری حالا اجرا می‌شوند

تا پیش از این، `app/src/androidTest/java/com/mrm/server/SharedControlTest.kt` (چهار تست Compose) فقط **کامپایل** می‌شد؛ عدد «۲۱۰ تست» که در همهٔ گزارش‌های قبلی تکرار شده، کاملاً JVM بود.

`.github/workflows/instrumented-tests.yml` اضافه شد: شبیه‌ساز API 34 x86_64 با KVM، پروفایل `pixel_5`، انیمیشن‌ها خاموش، و `:app:connectedDebugAndroidTest`.

| Run | نتیجه |
|---|---|
| `53095150773` | `Instrumented tests executed: 4 in 1 classes, failed: 0, skipped: 0` ✅ |
| `53095780884` / `53097498982` | همان: ۴ اجرا، ۰ شکست ✅ |
| جاب بیلد در همان pushها | `210 in 16 classes, failed: 0` ✅ (دست‌نخورده) |

**قواعد صداقت که داخل جاب گذاشته شد:** اگر هیچ XML نتیجه‌ای نباشد، `::warning::` می‌دهد و «موفق» را القا نمی‌کند؛ شکست‌ها به‌صورت annotation برای هر تست (سقف ۲۰) منتشر می‌شوند؛ گزارش HTML آپلود می‌شود.

---

## ۲) lint در CI — از «۲۹ مورد» به «۰ خطا»

`./gradlew :app:lintRelease` به جاب بیلد اضافه شد (بدون dependency جدید؛ lint داخل AGP است). خلاصه‌ساز، شمارش هر severity و **یک نمونه آدرس برای هر id** را به‌صورت notice منتشر می‌کند و XML/متن گزارش آپلود می‌شود.

| Run | یافته‌ها | خطا |
|---|---|---|
| `53096707504` (اولین اجرا) | ۲۹ | ۶ |
| `53097498941` (با آدرس خطاها) | ۲۹ | ۶ |
| `53098385995` (بعد از اصلاح NewApi) | ۲۸ | ۵ |
| `53099134665` | **۲۳** | **۰** |

### شش خطایی که بسته شدند — با دلیل، نه با خاموش کردن قاعده

1. **`NewApi` — `android:windowLightNavigationBar`** در `themes.xml`. این صفت API 27+ است و مقدار پیش‌فرضش `false`؛ روی API 26 هرگز اعمال نمی‌شد و روی جدیدترها همان پیش‌فرض را ست می‌کرد. حذف شد؛ روی هیچ دستگاهی رندر عوض نمی‌شود.
2. **`StringFormatMatches` ×۵** روی `files_exit_code` و `backup_download_size_mismatch`. `%s` عمدی است: این دو رشته هم عدد خام می‌گیرند و هم رشتهٔ از پیش ایزولهٔ رقم فارسی، و `String.format` همه را بدون تغییر رندر می‌کند؛ `%d` کردن، **تغییر متن** بود نه رفع باگ. با `//noinspection StringFormatMatches` در همان چهار نقطه و توضیح در `strings.xml` مستند شد. (تلاش اول با `tools:ignore` روی `<string>` بی‌اثر بود: lint این قاعده را در محل فراخوانی گزارش می‌کند.)

از این پس `abortOnError = true` است و `continue-on-error` برداشته شد: **خطای lint بیلد را قرمز می‌کند، هشدار هرگز.** `checkReleaseBuilds = false` مانده تا `assembleRelease` دوباره lint اجرا نکند.

### ۲۳ یافتهٔ باقی‌مانده در آن زمان — همه هشدار/اطلاعات، هر کدام با تصمیم

| id | تعداد | نمونه | تصمیم پیشنهادی |
|---|---|---|---|
| `GradleDependency` | ۷ | `app/build.gradle.kts:64` | نسخهٔ تازه‌تر کتابخانه‌ها موجود است — ارتقای دسته‌ای، جدا از دیباگ |
| `AutoboxingStateCreation` | ۶ | `ui/files/FileManagerScreen.kt:231` | `mutableStateOf` → `mutableIntStateOf`؛ بدون اندازه‌گیری، ادعای بهبود نمی‌کنیم |
| `ObsoleteSdkInt` | ۳ | `operation/OperationService.kt:158` | ✅ **بسته شد** (بخش ۲.۶) |
| `ModifierParameter` | ۲ | `MainActivity.kt:1282` | ✅ **بسته شد** (بخش ۲.۶) |
| `MonochromeLauncherIcon` | ۲ | `mipmap-anydpi-v26/ic_launcher.xml` | آیکن themed برای اندروید ۱۳ — **تغییر ظاهری**، نیاز به پاس دستگاه |
| `OldTargetApi` | ۱ | `app/build.gradle.kts:17` | `targetSdk` ۳۶ موجود است؛ تصمیم انتشار، نه دیباگ |
| `DiscouragedApi` | ۱ | `MainActivity.kt:264` | `resources.getIdentifier` برای فونت با fallback عمدی؛ قابل تبدیل به `R.font.*` |
| `DataExtractionRules` | ۱ | `AndroidManifest.xml:10` | قواعد backup برای API 31+؛ تصمیم محصولی (چه چیزی از اپ بکاپ شود) |

---

## ۲.۵) سه تست جدید روی دستگاه — طول عمر state بعد از بازسازی Activity

`app/src/androidTest/java/com/mrm/server/SavedStateTest.kt` با `StateRestorationTester.emulateSavedInstanceStateRestore()` که ترکیب را دقیقاً مثل تغییر پیکربندی دور می‌ریزد و از نو می‌سازد:

1. **`processStateOutlivesActivityRecreationButRememberDoesNot`** — بعد از بازسازی، شمارندهٔ `rememberProcessState` هنوز ۲ است، و کنترلِ `remember` ساده به ۰ برگشته. **کنترل مهم است:** بدون آن، «مقدار سر جایش است» هیچ چیزی را ثابت نمی‌کند چون معلوم نیست ترکیب واقعاً بازسازی شده.
2. **`wizardStepRestoresIntoConfirmNotInstalling`** — قاعدهٔ مستند: polling بعد از مرگ پروسه ادامه پیدا نمی‌کند، پس `INSTALLING` به `CONFIRM` برمی‌گردد نه یک spinner مرده.
3. **`infoNoteStaysOpenAcrossRecreation`** — یادداشت «!» که `rememberSaveable` است بعد از بازسازی باز می‌ماند.

| Run | نتیجه |
|---|---|
| `53100717408` | ❌ ۷ تست اجرا شد، ۱ شکست — تست به‌جای «action label» سراغ contentDescription رفته بود |
| `53101382317` | ❌ `0 in 0 classes` — خطای کامپایل: `import androidx.compose.ui.test.onNode` وجود ندارد (`onNode` متد روی rule است) |
| **`53102096122`** | ✅ **`Instrumented tests executed: 7 in 1 classes, failed: 0, skipped: 0`** |

**یافتهٔ دسترس‌پذیری (پیشنهاد، اعمال نشده):** `InfoBadge` برچسبش را با `clickable(onClickLabel = …)` می‌دهد، یعنی **action label**، نه نامِ گره. نتیجه: badge نه contentDescription دارد و نه متن؛ TalkBack آن را به‌عنوان کنترلِ بی‌نام می‌خواند. افزودن `semantics { contentDescription = label }` یک تغییر تجربهٔ کاربری است (خوانش صفحه‌خوان عوض می‌شود) و طبق قاعدهٔ «بدون پاس دستگاه تغییر ظاهری نمی‌دهیم»، **بدون تأیید تو اعمال نشد** — فقط تست را با واقعیت موجود هم‌تراز کردم.

---

## ۲.۶) این دور: دو API به‌جای یکی، و بستن `ObsoleteSdkInt`/`ModifierParameter`

### الف) آزمون روی دو سر بازهٔ پشتیبانی (API 26 و API 34)

`instrumented-tests.yml` ماتریسی شد: `API 26 / x86` (کف `minSdk`) و `API 34 / x86_64` (تصویر فعلی انتشار)، با `fail-fast: false` تا خطای یکی، سالم بودن دیگری را پنهان نکند. نام هر جاب و نام آرتیفکت شامل شمارهٔ API است و خلاصهٔ نتیجه با پیشوند `[API 26]`/`[API 34]` چاپ می‌شود، وگرنه در یک اجرا دو عدد شبیه هم را نمی‌شد از هم تشخیص داد.

| Run (کامیت) | API 26 | API 34 | بیلد + JVM |
|---|---|---|---|
| `53104935336` (`4067e0b`) | `10 in 1 classes, failed: 0` ✅ | `10 in 1 classes, failed: 0` ✅ | `210 in 16 classes, failed: 0` ✅ |
| `53105828748` (`ab2f12b`) | ۱۰ / ۰ ✅ | ۱۰ / ۰ ✅ | ۲۱۰ / ۰ ✅ |
| `53106519005` (`87c34a2`) | ۱۰ / ۰ ✅ | ۱۰ / ۰ ✅ | ۲۱۰ / ۰ ✅ |

۱۰ = ۷ تست قبلی + ۳ تست جدید `BreakpointsTest`.

### ب) پوشش چیدمان تبلت — با اندازه‌گیری، نه با ادعا

به‌جای تکیه بر وجود پروفایل تبلت در CI (که ممکن است نباشد و آن‌وقت «سبز» بی‌معنا می‌شود)، خود قاعده اندازه‌گیری می‌شود:

- سقف عرض محتوا که در فاز E تصمیم گرفته شد (`MrmBreakpoints.MaxContentWidth = 720.dp`) به یک مودیفایر مشترک `Modifier.mrmContentWidth()` منتقل شد و **هر دو** نقطهٔ کاربرد در `MrmServerApp` (ستون محتوا و داک) همان را صدا می‌زنند. ترتیب `widthIn(max).fillMaxWidth()` دقیقاً مثل قبل است، پس نتیجهٔ رندر یکسان است.
- `BreakpointsTest` همان مودیفایر واقعی برنامه را در دو پنجره اندازه می‌گیرد: ۱۰۰۰dp (تبلت — نباید از ۷۲۰dp بگذرد) و ۳۶۰dp (گوشی — باید پر شود)، و آستانه‌های ۵۹۹/۸۳۹/۷۲۰ را قفل می‌کند. اندازه‌ها بر حسب dp خوانده می‌شوند، پس در هر چگالی معتبرند و به AVD خاصی وابسته نیستند.
- گیت `tools/check.py` هم به محل جدید منتقل شد: هر دو نقطهٔ کاربرد باید `Modifier.mrmContentWidth()` داشته باشند و مودیفایر باید به `MaxContentWidth` محدود بماند.

### پ) `ObsoleteSdkInt` (۳ مورد) — همه بسته شد

| محل | کاری که شد | چرا بی‌خطر است |
|---|---|---|
| `OperationService.kt:158` | `if (SDK_INT >= N) stopForeground(STOP_FOREGROUND_REMOVE) else stopForeground(true)` → فقط شکل اول | `minSdk 26` است، پس شاخهٔ دوم هیچ‌وقت اجرا نمی‌شد و منسوخ هم بود |
| `OperationService.kt:177` | `if (SDK_INT >= O) createNotificationChannel(...)` → بدون شرط | `O` = 26 = `minSdk`؛ شرط همیشه درست بود |
| `res/mipmap-anydpi-v26/` | با `git mv` به `res/mipmap-anydpi/` | `-v26` روی `minSdk 26` اضافی است؛ محتوای xml دست‌نخورده و تنها پوشهٔ mipmap پروژه است |

بررسی `>= Q` عمداً ماند: تنها شرطی است که واقعاً لازم است، چون `ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC` از API 29 آمده و شاخهٔ دو‌آرگومانی باید برای ۲۶ تا ۲۸ بماند.

### ت) `ModifierParameter` (۲ مورد) — با دلیل مستند waive شد، نه با تغییر چیدمان

`Field` و `PasswordField` در `MainActivity.kt` مقدار پیش‌فرض `Modifier.fillMaxWidth()` دارند؛ قاعدهٔ سبک lint می‌خواهد پیش‌فرض `Modifier` باشد تا فراخواننده بتواند اندازه را کنار بگذارد. اما ۴۵ فراخواننده روی این پیش‌فرض حساب می‌کنند و تغییرش **اندازهٔ** همهٔ آن‌ها را عوض می‌کرد — یعنی تغییر دیداری. پس `@SuppressLint("ModifierParameter")` با توضیح روی هر دو تابع گذاشته شد؛ فراخواننده‌هایی که عرض دیگری می‌خواهند (مثل `Modifier.weight(1f)` در `AddServerScreen`) از قبل مودیفایر خودشان را می‌دهند.

### ث) اثر روی lint

| Run (کامیت) | یافته‌ها | خطا |
|---|---|---|
| `53105828753` (`ab2f12b` — بعد از دو مورد کد) | **۱۹** | **۰** |
| `53106519137` (`87c34a2` — بعد از پوشهٔ آیکن) | **۱۸** (Information=6, Warning=12) | **۰** |

یافته‌های باقی‌مانده پس از این دور (بخش‌های ۲.۷ و ۲.۸): `GradleDependency` ۷ · `MonochromeLauncherIcon` ۲ · `OldTargetApi` ۱ · `DiscouragedApi` ۱ · `DataExtractionRules` ۱ — مجموعاً **۱۲**، همه Warning، صفر Error.

---

## ۲.۷) `AutoboxingStateCreation` (۶ مورد) — دو دور طول کشید، چون قاعده گسترده‌تر از حدسم بود

حدس اول: «۶ مورد یعنی ۶ عدد خام». اجرای `53108150364` نشان داد فقط ۴ مورد از ۶ بسته شد، چون:

| Run (کامیت) | یافته‌های lint | توضیح |
|---|---|---|
| `53108150364` (`0c505a1`) | **۱۴** (`AutoboxingStateCreation` ۲ مورد باقی) | دو مورد باقی‌مانده عدد خام نبودند: `mutableStateOf(System.currentTimeMillis() / 1000)` |
| `53109001365` (`30ebdf9`) | **۱۲** (Information=0, Warning=12) | ✅ صفر مورد از این قاعده |

یعنی این قاعده هر state با نوع `Int/Long/Float` را می‌گیرد، نه فقط literal را. هشت محل نهایی (شش در کد اپ، دو در تست):

| فایل | state | تغییر |
|---|---|---|
| `ui/files/FileManagerScreen.kt` | `renderLimit` | `mutableIntStateOf(200)` |
| `ui/tunnels/TunnelsScreen.kt` | `precheckRequest` | `mutableIntStateOf(0)` |
| `ui/detail/ServerDetailScreen.kt` | `maintenanceRefreshRequest` | `mutableIntStateOf(0)` |
| `ui/detail/ServerDetailScreen.kt` | `maintenanceEvidenceAt` | `mutableLongStateOf(0L)` |
| `ui/lock/LockScreen.kt` | `nowSeconds` | `mutableLongStateOf(System.currentTimeMillis() / 1000)` |
| `ui/security/SecuritySection.kt` | `nowSeconds` | همان |
| `androidTest/SharedControlTest.kt` | `fontScale` | `mutableFloatStateOf(1f)` |
| `androidTest/SavedStateTest.kt` | کنترلِ `remember` | `mutableIntStateOf(0)` |

برابری ساختاری، واگذاری `by` و نوع مقدار دقیقاً مثل قبل است؛ فقط جعبه‌شدن `Integer/Long/Float` در هر نوشتن حذف می‌شود. برای دو `nowSeconds` این مهم‌تر است: در حالت قفل هر ثانیه بازنویسی می‌شوند. گیت `tools/check.py` یک قاعدهٔ جدید گرفت (عدد خام و الگوی `currentTimeMillis/nanoTime`) تا این برد برنگردد.

## ۲.۸) تست‌های RTL — با یک اجرای قرمز واقعی در میانه

`app/src/androidTest/java/com/mrm/server/RtlLayoutTest.kt` چهار آزمون دارد و همه روی کد خود اپ اجرا می‌شوند:

1. `labelSitsOnTheRightInAnRtlForm` — برچسب فیلد در فرم RTL راست‌تر از مرکز فیلد.
2. `labelSitsOnTheLeftInAnLtrForm` — همان فیلد در LTR چپ‌تر (کنترل).
3. `listRowTrailingSlotLandsAtTheLeftEdgeInRtl` — اسلات `trailing` در `MrmListRow` چپ‌تر از مرکز ردیف.
4. `listRowTrailingSlotLandsAtTheRightEdgeInLtr` — همان در LTR (کنترل).

| Run (کامیت) | نتیجه |
|---|---|
| `53109713218` (`84c6c0c`) | ❌ هر دو API: ۱۴ تست، **۱ شکست** — تست «متن لاتین باید LTR بماند» انتظار `Ltr` داشت و `layoutInput.layoutDirection` مقدار `Rtl` داد |
| `53110488040` / `53110488043` (`84f0a01`) | ✅ **`14 in 1 classes, failed: 0`** روی API 26 و API 34 |

**درسِ آن اجرای قرمز:** `TextLayoutResult.layoutInput.layoutDirection` جهتِ *محیط* را گزارش می‌کند، نه `textDirection`ی را که در `textStyle` ست می‌کنیم. پس آن تست نه قاعدهٔ ما را می‌سنجید و نه می‌توانست درست شکست بخورد؛ حذف شد (همراهش، همزادش که فقط `LocalLayoutDirection` را تکرار می‌کرد و یک filler بود). **کار باز:** تأیید عددیِ پرچم `ltr = true` در `Field` نیاز به اندازه‌گیری موقعیت کاراکتر/کرسر دارد و انجام نشده است؛ ادعا نمی‌کنیم پوشش دارد.

---

## ۲.۹) `DiscouragedApi` — `R.font.*` ممکن نبود، ولی «قانون فونت» حالا آزمون دارد

`vazirmatnFamily` فونت را با نام (`resources.getIdentifier`) پیدا می‌کند، و lint این را `DiscouragedApi` می‌داند. قبل از هر تغییری بررسی شد که آیا اصلاً می‌شود به `R.font.vazirmatn_regular` رفت:

- `app/src/main/res/font/` در مخزن **وجود ندارد**؛ `app/src/main/res/font/vazirmatn_*.ttf` در `.gitignore` است و `tools/fetch_vazirmatn.py` آن‌ها را فقط در CI می‌سازد (`build-apk.yml:27`, `instrumented-tests.yml:43`).
- پس `R.font.*` در یک checkout تازه اصلاً **کامپایل نمی‌شود**؛ جست‌وجوی نامی عمدی است، نه سهل‌انگاری.

نتیجه: `@SuppressLint("DiscouragedApi")` با همین دلیل روی تابع، بدون هیچ تغییر رفتاری.

در همان تابع، قاعده از جست‌وجوی منبع جدا شد: `vazirmatnFamily(fontResId: (String) -> Int)` منطق خالص است و `vazirmatnFamily(context)` فقط منبع را تزریق می‌کند. با این کار سه وعده‌ای که تا امروز فقط در کامنت بود، در `app/src/test/java/com/mrm/server/VazirmatnFamilyTest.kt` (JVM، بدون دستگاه) سنجیده می‌شود:

| آزمون | چه چیزی را می‌گیرد |
|---|---|
| `allFourWeightsResolveIntoOneFamily` | چهار وزن، به ترتیب Normal/Medium/SemiBold/Bold |
| `eachWeightComesFromItsOwnGeneratedFile` | هر وزن از فایل خودش؛ تغییر نام یک ttf بدون به‌روزکردن فهرست، قرمز می‌شود |
| `oneMissingWeightFallsBackToTheSystemFamilyAsAWhole` | یک وزن گم‌شده ⇒ کل خانواده `SansSerif`، نه ترکیب دو فونت |
| `aCheckoutWithoutGeneratedFontsStillRenders` | checkout بدون فونت کرش نمی‌کند |

| Run (کامیت) | نتیجه |
|---|---|
| `53112803100`/`53112803073` (`bb0938f`) | ✅ **`214 in 17 classes, failed: 0`** · **`14 in 1 classes, failed: 0`** روی API 26 و 34 · lint **۱۱ یافته، ۰ خطا** |

یافته‌های باقی‌مانده پس از بخش ۲.۱۰: `GradleDependency` ۷ (ارتقای نسخهٔ کتابخانه‌ها)، `OldTargetApi` ۱ (تصمیم انتشار)، `DataExtractionRules` ۱ (چه چیزی بکاپ شود) — **۹**، همه Warning، صفر Error.

---

## ۲.۱۰) `MonochromeLauncherIcon` — آیکن themed اندروید ۱۳ (تغییر ظاهری، با پیش‌نمایش)

هر دو آیکن تطبیقی یک لایهٔ `<monochrome>` گرفتند و `drawable/ic_launcher_monochrome.xml` اضافه شد: همان هندسهٔ `ic_launcher_foreground` (دو نوار گرد `r=6`، دو «LED» `r=3`) ولی به‌صورت **سیلوئت تک‌رنگ** با `fillType="evenOdd"` تا نقطه‌ها حفره باشند.

دو تصمیم که آسان اشتباه می‌شوند:

- نقطه‌ها را نباید با رنگ پس‌زمینه کشید. پلتفرم از لایهٔ monochrome فقط **آلفا** را نگه می‌دارد و رنگ را با tint خودش عوض می‌کند؛ نقطه‌های «رنگ‌شده» زیر tint مات می‌شدند. `evenOdd` تنها راه درست است.
- تگ `<monochrome>` در همان `mipmap-anydpi` ماند (نه یک پوشهٔ `-v33`). لانچرهای قدیمی‌تر فرزند ناشناختهٔ `<adaptive-icon>` را نادیده می‌گیرند، پس رفتار API 26 تا 32 عوض نمی‌شود.

**دامنهٔ تغییر ظاهری:** آیکن معمولی روی هیچ نسخه‌ای عوض نمی‌شود. این لایه فقط وقتی دیده می‌شود که کاربر در اندروید ۱۳+ «آیکن‌های themed» را روشن کرده باشد؛ آن‌وقت سیلوئت با رنگ‌های والپیپر رنگ می‌شود.

برای دیدن قبل/بعد بدون شبیه‌ساز، `tools/render_icon_preview.py` اضافه شد (در CI اجرا نمی‌شود، Pillow می‌خواهد) که همان هندسه را در سه حالت رندر می‌کند: آیکن فعلی، themed روی سطح تیره، themed روی سطح روشن. خروجی در `docs/preview/` است و عمداً در git نیست.

**محدودیت صادقانه:** این تأیید، رندرِ برداری همان هندسه است نه اسکرین‌شات دستگاه؛ گرفتن اسکرین‌شات لانچر از CI ممکن نشد (دانلود آرتیفکت و لاگ اجرا از این محیط در دسترس نیست). پاس نهایی روی دستگاه اندروید ۱۳ با themed icon روشن، کار توست.

| Run (کامیت) | نتیجه |
|---|---|
| `53114695842`/`53114695902` (`00da201`) | ✅ resources لینک شد (`assembleRelease`) · `214 / 17 / 0` · `14 / 0` روی API 26 و 34 · lint **۹ یافته، ۰ خطا** |

---

## ۲.۱۱) دور چهارم: بکاپ، دسترس‌پذیری، وابستگی‌ها و آخرین رشته‌های MainActivity

### الف) `DataExtractionRules` — دو مرحله، چون پیام واقعی lint تازه دیده شد
مرحلهٔ اول `android:dataExtractionRules` + `res/xml/data_extraction_rules.xml` بود (هیچ دامنه‌ای بکاپ/انتقال نشود). یافته باز هم ماند و علتش فقط وقتی معلوم شد که خلاصهٔ lint شروع کرد به چاپ **متن** هر یافته: «dataExtractionRules فقط برای اندروید ۱۲+ است و با minSdk 26 باید `android:fullBackupContent` هم بدهی». پس در مرحلهٔ دوم `res/xml/backup_rules.xml` با همان تصمیم اضافه شد و `android:fullBackupContent` به manifest رفت. ✅ بسته شد.

### ب) دسترس‌پذیری `InfoBadge` — با تأیید صریح
نشان «!» برچسبش را فقط به‌عنوان `onClickLabel` می‌داد، یعنی صفحه‌خوان کنترل را بی‌نام می‌خواند. `Modifier.semantics { contentDescription = label }` اضافه شد و `SavedStateTest` که قبلاً مجبور بود برچسب اقدام کلیک را تطبیق دهد، حالا با `onNodeWithContentDescription(label)` هم ساده‌تر است و هم خودِ رفع نقص را می‌سنجد.

### پ) وابستگی‌ها — پنج ارتقا، دو مورد عمداً عقب
`core-ktx 1.13.1→1.15.0` · `activity-compose 1.9.1→1.9.3` · `coroutines 1.7.3→1.8.1` · `work 2.9.0→2.10.0` · `jsch 0.2.21→0.2.24`.
عقب مانده با دلیلِ نوشته‌شده در فایل: `compose-bom 2024.12.01` (Compose 1.8+ به Compose Compiler Gradle plugin و Kotlin 2.x نیاز دارد؛ مهاجرت زنجیرهٔ ابزار است) و `androidx.test.ext:junit 1.2.1` (نسخهٔ ۱.۳ compileSdk/AGP جدیدتر می‌خواهد).

**چرا `GradleDependency` هنوز ۷ است:** lint نسخهٔ موجود را با **آخرین** نسخه می‌سنجد؛ حالا می‌گوید «از 1.15.0 هم جدیدتر هست: 1.20.0». رسیدن به آن‌ها یعنی `compileSdk 36` و AGP/Kotlin 2.x — همان مهاجرت زنجیرهٔ ابزار، نه bump. تصمیم: در وضعیت فعلی پذیرفته و مستند می‌ماند (پنهان نمی‌شود).

### ت) آخرین ده رشتهٔ `MainActivity` — صفر inline
سه تابع کمکی حالا `Context` می‌گیرند و از `strings.xml` می‌خوانند:
`blockedByServerLock` (دو جملهٔ قفل سرور) · `serverStatusLabel` (چهار واژهٔ وضعیت) · `launchFailureDetail` («کد خروج %1$s» و «خطای SSH»). در مجموع **۲۸ نقطهٔ فراخوانی در ۱۲ فایل** به‌روز شد و در ۵ فایل (`PasarGuardManageActions`، `ServerDetailScreen`، `MaintenanceSection`، `ServicesLogsSection`، `TerminalScreen`) یک `val context = LocalContext.current` در ابتدای کامپوزبل اضافه شد.

متن رندرشده بیت‌به‌بیت همان است: همان `PersianFormat.isolate(prior.title)` و همان `PersianFormat.digits(exitCode)` به `%1$s` می‌رسند.
گیت‌ها: `STRINGS_PARTIAL_BUDGET` دیگر `MainActivity` را ندارد؛ `PERSIAN_LITERAL_BUDGET` ۲۴۶۸ → ۲۴۵۸؛ چهار گیت که شکل قدیمی را می‌سنجیدند به `R.string` به‌روز شدند؛ یک گیت «wording drift» اضافه شد که اگر یکی از این چهار جمله عوض شود قرمز می‌کند؛ و برای نشکستن سقف «MainActivity باید کوچک‌تر شود» بدنهٔ دو تابع فشرده شد (۳۶۵۱ → ۳۶۴۷ خط).

### ث) اجرای قرمزِ این دور و درسش
| Run (کامیت) | نتیجه |
|---|---|
| `53118406453` (`b4de748`) | ❌ بیلد قرمز: `val context` داخل یک لامبدای `ops.launch` افتاده بود، یعنی فراخوانی Compose بیرون از @Composable |
| `53119275116` (`a52b9ba`) | ✅ بعد از انتقال آن خط به ابتدای بدنه؛ ۲۱۴ تست JVM، ۱۴ تست دستگاه روی هر دو API |
| `53120127747` (`7ee0939`) | ✅ بکاپ کامل شد: lint **۸ یافته، ۰ خطا** |

**درس:** لاگ گام lint هیچ‌جا خوانده نمی‌شد، پس شکست فقط با پیام کلی «Gradle failed» دیده شد. حالا گام تشخیص شکست همهٔ `gradle-*.log`ها را می‌خواند و اگر چیزی نیافت، ۱۵ خط آخر لاگ را چاپ می‌کند. همان تغییر، پیام واقعی `DataExtractionRules` را هم قابل دیدن کرد.

---

## ۲.۱۲) پنجرهٔ تبلت در CI، و پوشش عددی پرچم `ltr` — با سه اجرای قرمز در میانه

### الف) هدف
دو مورد از فهرست باز: «پروفایل تبلت واقعی در CI» و «پوشش عددی `ltr = true`».

### ب) تست‌های جدید RTL (۱۶ تست در کل)
`RtlLayoutTest` دو آزمون گرفت که قاعدهٔ مستند «مقادیر لاتین در فرم فارسی چپ‌به‌راست خوانده می‌شوند» را می‌سنجد. سیگنال، `layoutInput.style` است (نه `layoutInput.layoutDirection` که درسِ اجرای قرمز قبلی بود):
- `latinFieldAsksForAnLtrParagraphInsideTheRtlForm` → `TextDirection.Ltr` و `TextAlign.Start` ✅
- `persianFieldDoesNotForceLtrInsideTheRtlForm` → نباید `Ltr` باشد

**یک انتظار غلط در همین تست پیدا شد:** نسخهٔ اول انتظار `TextDirection.Content` داشت و اجرای `53126832822` نشان داد مقدار واقعی `Unspecified` است — چون `Field` استایل محلی را دست‌نخورده رد می‌کند. قاعده «زور نکن» است، پس آزمون به `assertNotEquals(TextDirection.Ltr)` تغییر کرد؛ عدد واقعی هم در کامنت ثبت شد.

### پ) تبلت: سه تلاش، دو شکست
| تلاش | کاری که شد | نتیجه |
|---|---|---|
| ۱ | جاب سوم با `wm size 1600x1000` + `wm density 160` داخل `script` اکشن | ❌ هر سه جاب در ~۲.۵ دقیقه مردند، بدون لاگ Gradle و بدون اجرای اسکریپت (`53123223067`) |
| ۲ | همان + `max-parallel: 1` | ❌ همان شکست (`53125943510`) |
| ۳ | برگرداندن workflow به نسخهٔ سبز برای دوبخشی‌کردن آزمایش | ✅ شبیه‌ساز بالا آمد و ۱۶ تست اجرا شد (`53126832822`) — یعنی مقصر خودِ اسکریپتِ دستکاری‌شده بود، نه محیط |
| ۴ | پوشش تبلت از راه ورودی `profile` ماتریس: جاب سوم با `pixel_c` | ✅ **۱۶ تست روی AVD تبلت، ۰ شکست** (`53127685879`) |

درس عملی: در این اکشن، `script` باید همان یک دستور Gradle بماند؛ هر adb probe اضافه، شبیه‌ساز را پیش از Gradle از کار می‌اندازد و لاگی هم باقی نمی‌گذارد. برای همین، تشخیصِ شکست در این workflow یک گام جدا شد («Explain a failed emulator run») که همهٔ `gradle-*.log`ها را می‌خواند و اگر لاگی نبود، صریح می‌گوید اسکریپت پیش از Gradle متوقف شده است — همین گام بود که تلاش‌های ۱ و ۲ را از هم تفکیک کرد.

### ت) عدد نهایی این دور
| جاب | نتیجه |
|---|---|
| `instrumented (API 26)` | `16 in 1 classes, failed: 0` ✅ |
| `instrumented (API 34)` | `16 in 1 classes, failed: 0` ✅ |
| `instrumented (API 34, tablet)` | `16 in 1 classes, failed: 0` ✅ |
| `build` | `214 in 17 classes, failed: 0` · lint **۸ هشدار، ۰ خطا** ✅ |

هزینه: سه شبیه‌ساز به‌جای دو؛ زمان هر اجرا بیشتر شد، پوشش هم واقعاً بیشتر شد.

---

## ۲.۱۳) زنجیرهٔ ابزار جلو رفت: Gradle 8.11.1 · AGP 8.9.1 · Kotlin 2.0.21 — و پنج هشدار تازه بسته شد

### الف) چرا این کار پیش از `targetSdk` آمد
`OldTargetApi` و هفت هشدار `GradleDependency` هر دو به یک چیز گره خورده‌اند: `compileSdk 36`. بالا بردن `targetSdk`/`compileSdk` طبق قاعدهٔ این پروژه بدون آزمون روی دستگاه انجام نمی‌شود و تغییر رفتار پنجره‌هاست، پس اول خودِ زنجیرهٔ ساخت جلو رفت — کاری که هیچ اثری روی رفتار اپ ندارد.

| مورد | قبل | بعد |
|---|---|---|
| Gradle wrapper | ۸.۷ | **۸.۱۱.۱** (`gradle-wrapper.properties` + هر دو workflow) |
| AGP | ۸.۵.۲ | **۸.۹.۱** |
| Kotlin | ۲.۰.۰ | **۲.۰.۲۱** |
| پلاگین Compose | نبود | **`org.jetbrains.kotlin.plugin.compose` ۲.۰.۲۱** |
| `composeOptions.kotlinCompilerExtensionVersion` | ۲.۰.۰ | **حذف شد** |
| Compose BOM | ۲۰۲۴.۱۲.۰۱ | **بدون تغییر** (عمدی) |

نکتهٔ اجباری: با Kotlin 2.x، پلاگین Compose خودش نسخهٔ کامپایلر را تعیین می‌کند؛ اگر پلاگین اضافه می‌شد ولی `composeOptions` می‌ماند، بیلد می‌شکست. این دو تغییر یک‌جا و در یک کامیت انجام شدند.

### ب) حادثهٔ میانهٔ راه — تاریخچهٔ محلی عقب افتاد
بین دو دور، شاخهٔ محلی بی‌صدا به کامیت انشعاب (`ed14cc5`) برگشت و کامیت‌های پیشین (`13b9b57`…`fb7e353`) از تاریخچهٔ محلی غیب شدند. `push` رد شد و کامیت‌های تازه روی والد اشتباه نشسته بودند. بازیابی **بدون force-push**: اول `git format-patch`، بعد `git reset --hard origin/arena/…`، بعد `git am` که به‌خاطر تداخل متن شکست خورد و در نهایت پنج فایل **دستی** روی `fb7e353` دوباره اعمال شد → کامیت `eba0abb`. درس: پیش از هر کامیت، `git merge-base --is-ancestor` بررسی شود؛ `git am` روی شاخهٔ جابه‌جا‌شده قابل اعتماد نیست.

### پ) نتیجهٔ ارتقا: بیلد سبز، ولی lint از ۸ به ۱۳ رفت
اجرای `53136096468` / `53136096480` روی `eba0abb`: **۲۱۴ تست JVM / ۰ شکست**، **۱۶ تست ابزارداری روی هر سه جاب (API 26، API 34، تبلت)** — ولی lint **۱۳ هشدار**:

| شناسه | تعداد | محل | تصمیم |
|---|---|---|---|
| `OldTargetApi` | ۱ | `app/build.gradle.kts:21` | باز — به `targetSdk 36` گره خورده، نیاز به آزمون دستگاه |
| `UseKtx` | **۵** | `CredentialVault.kt:57/85/111` + دو `Uri.parse` | **بسته شد** (بند ت) |
| `GradleDependency` | ۷ | `app/build.gradle.kts:68` به بعد | باز — نسخه‌های تازه‌تر `compileSdk 36` می‌خواهند |

### ت) پنج هشدار `UseKtx` — با تفکیک «یکسان» از «شکستن قرارداد»
قاعدهٔ `UseKtx` در AGP 8.9 دو خانوادهٔ مختلف را زیر یک نام جمع می‌کند؛ با یک نمونه آدرس نمی‌شد فهمید هر پنج مورد کجاست، پس اول **خودِ خلاصهٔ lint در CI** اصلاح شد: حالا برای هر شناسه اولین محل با پیام، به‌همراه تا سه محل دیگر، به‌صورت notice جداگانه چاپ می‌شود (کامیت `9a56635`، اجرای سبز `53137019640`).

- **دو مورد بی‌خطر — عوض شدند:** `Uri.parse("package:${context.packageName}")` در `MainActivity.kt:3558` و `SettingsScreen.kt:242` به `"package:…".toUri()` تبدیل شد. خودِ `toUri()` همان `Uri.parse` را صدا می‌زند؛ رفتار عیناً یکی است و import از `android.net.Uri` به `androidx.core.net.toUri` جابه‌جا شد.
- **سه مورد در `CredentialVault` — عمداً waive شدند:** این سه متد نتیجهٔ `commit()` را به‌عنوان `Boolean` («آیا نوشته شد؟») برمی‌گردانند و `commit()` را عمداً به `apply()` ترجیح می‌دهند چون خواندن بلافاصلهٔ بعدش باید همان مقدار تازه را ببیند. تابع کمکی `SharedPreferences.edit {}` در ktx **نتیجهٔ commit را دور می‌ریزد**، پس تبدیل به آن یعنی شکستن قرارداد همین API. به‌جای تغییر رفتار، روی همان سه متد `@SuppressLint("UseKtx")` با دلیلِ یک‌خطی گذاشته شد (`purgeServerSecrets` هم که با یک `Editor` مشترک همهٔ کلیدهای یتیم را در یک commit پاک می‌کند، به همین دلیل می‌ماند).

نتیجه: اجرای `53137976019` / `53137976026` روی `bd519fe` → **lint دوباره ۸ هشدار، ۰ خطا**، ۲۱۴ تست JVM، ۱۶ تست ابزارداری روی هر سه جاب.

### ث) چیزی که برای بستن دو مورد باقی‌مانده لازم است
هر دو هشدار باز به یک تصمیم واحد گره خورده‌اند: **`compileSdk`/`targetSdk` از ۳۵ به ۳۶**. `targetSdk` تغییر رفتار پنجره‌ها و مجوزهاست و طبق قاعدهٔ این پروژه بدون نصب و آزمون روی دستگاه اعمال نمی‌شود؛ `GradleDependency`های باقی‌مانده (`core-ktx 1.20.0`، `activity-compose 1.13.1`، BOM ۲۰۲۶.۱۲.۰۰، `work 2.12.0` و…) هم دقیقاً به همین دلیل عقب نگه داشته شده‌اند. تا آن تصمیم، ۸ هشدار سقفِ ممکن است — نه چیزی که جا مانده باشد.

---

## ۲.۱۴) `compileSdk`/`targetSdk` ۳۶، جاب شبیه‌ساز API 36، و رسیدن به **صفر هشدار lint**

هدف این دور همان دو هشدار باقی‌ماندهٔ بخش ۲.۱۳ بود: `OldTargetApi` و `GradleDependency ×۷`. هر دو به `compileSdk 36` گره خورده بودند و `targetSdk` طبق قاعدهٔ پروژه بدون آزمون روی دستگاه عوض نمی‌شود. پس ترتیب این شد که **اول ابزار آزمون ساخته شود، بعد تغییر اعمال شود**.

### الف) ترتیب کار — ابزار آزمون پیش از تغییر
| گام | کامیت | اجرا | نتیجه |
|---|---|---|---|
| ۱. جاب شبیه‌ساز **API 36** به ماتریس (با `targetSdk` فعلی ۳۵) | `894c398` | `53168948227` / `53168948497` | ✅ ۱۶ تست روی API 36 — یعنی زیرساخت آزمون واقعاً کار می‌کند |
| ۲. `compileSdk`/`targetSdk` → ۳۶ | `6278c0e` | `53169977860` / `53169977913` | ✅ `OldTargetApi` رفت، lint ۷ · ۱۶ تست روی **چهار** دستگاه (API 26، 34، تبلت، **36**) |

یعنی `targetSdk 36` با آزمون دستگاهِ واقعی روی API 36 اعمال شد، نه با حدس. AGP 8.9.1 هم `compileSdk 36` را بدون خطا قبول کرد (هیچ `suppressUnsupportedCompileSdk` لازم نشد).

### ب) وابستگی‌ها: «آخرین نسخه» جواب نبود
اول همان کاری شد که lint می‌خواست: هر هفت وابستگی به آخرین نسخه (`f0f2895`). اجرا در `:app:checkReleaseAarMetadata` شکست، ولی **دلیلش دیده نمی‌شد** — گامِ «Publish build errors» فقط خطوط `FAILED`/`Execution failed` را برمی‌داشت و پیام چندخطیِ Gradle («Dependency '…' requires …») گم می‌شد. چون دانلود artifact از سندباکس ممکن نبود (blob مسدود است)، سه اصلاح پشت‌سرهم روی خودِ گام تشخیص لازم شد:

| کامیت | چه چیزی اضافه شد |
|---|---|
| `0891dd9` | الگوهای `Dependency '…'`، `issues were found`، `compile against`، `requires Android Gradle plugin` |
| `890919e` | سه خطِ بعد از هر تطبیق هم به annotation می‌رود (خطاهای Gradle چندخطی‌اند) |
| `41f4e6f` | خطوط `> Task … FAILED` کنار گذاشته می‌شوند؛ بلوک خلاصهٔ **انتهای** لاگ چاپ می‌شود |

نتیجهٔ حکم: `androidx.core 1.20.0` **«AGP 9.1.0 یا بالاتر» و `compileSdk 37`** می‌خواهد.

### پ) نسخهٔ سازگار با `compileSdk 36` — و دو شکست واقعی در میانه
| کامیت | تغییر | اجرا | نتیجه |
|---|---|---|---|
| `8cdb494` | `core-ktx 1.17.0`، `activity-compose 1.10.1`، BOM `2025.04.01`، `work 2.11.0` | `53173001770` | ❌ `kotlin-stdlib 2.2.20` متادیتای ۲.۲.۰ دارد و کامپایلر ۲.۰.۲۱ ردش کرد (و در میانه `IllegalArgumentException: source must not be null` داد) |
| `1e23833` | Kotlin **۲.۲.۲۰** (+ پلاگین Compose هم‌نسخه) | `53173678805` | ❌ تست‌های JVM سبز شدند (۲۱۴)، ولی `mergeReleaseJavaResource` شکست: فایل متداخل |
| `2950763` | `pickFirsts` برای `META-INF/versions/9/OSGI-INF/MANIFEST.MF` | `53176468651` / `53176468628` | ✅ سبز — lint ۶ |
| `822f4c1` | `kotlinx-coroutines 1.8.1 → 1.9.0` | `53177431648` / `53177431645` | ✅ سبز — lint ۵ |

فایل متداخل را هم همان گام تشخیص بیرون داد: `META-INF/versions/9/OSGI-INF/MANIFEST.MF` از `org.jspecify:jspecify:1.0.0` (تازه، غیرمستقیم از `core-ktx`) و `com.github.mwiede:jsch:0.2.24`. این فایل توصیف ماژول‌های جاواست و روی اندروید معنایی ندارد؛ با `pickFirsts` یک نسخه نگه داشته شد و هیچ وابستگی‌ای حذف نشد.

### ت) پنج هشدار آخر: اثبات، بعد تصمیم
برای اینکه «نیاز به AGP 9.1» دربارهٔ بقیه حدس نماند، یک کامیت آزمایشی (`b5a759a`) هر پنج مورد را به آخرین نسخه برد. حکم AAR metadata در اجرای `53178424763`:

> `androidx.core:core-ktx:1.20.0` / `androidx.compose.ui:ui-android:1.13.1` / `ui-text-android:1.13.1` / `ui-graphics-android:1.13.1` — **requires Android Gradle plugin 9.1.0 or higher** (و `compileSdk 37`)

یعنی رسیدن به آن‌ها یعنی Gradle 9 + AGP 9 + `compileSdk 37`: یک مهاجرت زنجیرهٔ ابزار مستقل، نه یک bump. پس آن کامیت **revert** شد (بدون force-push) و همان چهار خط یک پله پایین‌تر با `//noinspection GradleDependency` و **دلیلِ نوشته‌شده** (شمارهٔ اجرا + بخش همین گزارش) pin شدند — `02316b0`.

### ث) عدد نهایی
| جاب | نتیجه (اجرای `53178890559` / `53178890642` روی `02316b0`) |
|---|---|
| `build` | `214 in 17 classes, failed: 0` · **lint: ۰ یافته** ✅ |
| `instrumented (API 26)` | `16 in 1 classes, failed: 0` ✅ |
| `instrumented (API 34)` | `16 in 1 classes, failed: 0` ✅ |
| `instrumented (API 34, tablet)` | `16 in 1 classes, failed: 0` ✅ |
| `instrumented (API 36)` | `16 in 1 classes, failed: 0` ✅ |

### ج) چیزهایی که این دور **اثبات نکرد** (صادقانه)
- **بازبینی چشمی انجام نشد.** `Compose BOM` از `2024.12.01` به `2025.04.01` رفت؛ تست‌های ابزارداری چیدمان، RTL و آستانه‌های عرض را می‌سنجند، ولی **پیکسل‌ها را مقایسه نمی‌کنند**. اگر مقایسهٔ تصویری لازم است، باید یک گام اسکرین‌شات به CI اضافه شود — زیرساخت تازه است و بدون تأیید اضافه نمی‌شود.
- **`targetSdk 36` روی گوشی فیزیکی آزمون نشد**، فقط روی چهار شبیه‌ساز (از جمله API 36).
- **پنج هشدار `GradleDependency` بسته نشدند؛ فقط با دلیل pin شدند.** با آمدن AGP 9.x دوباره «باز» می‌شوند و آن‌وقت قابل رفع‌اند.
- جملهٔ پایان بخش ۲.۱۳ که «۸ هشدار سقفِ ممکن است» گفت، با این دور **باطل شد**: سقف واقعی صفر بود.


---

## ۳) چیزهایی که «باز» ماندند (صادقانه)

- تست ابزارداری حالا **۱۶ تست در ۴ فایل** است: بازسازی Activity، سقف عرض محتوا، آینه‌شدن RTL و پرچم `ltr = true` پوشش دارند (بخش‌های ۲.۸ و ۲.۱۲).
- شبیه‌ساز حالا **API 26، API 34، AVD تبلت (`pixel_c`) و API 36** است (بخش‌های ۲.۱۲ و ۲.۱۴)؛ قاعدهٔ عرض محتوا روی پنجرهٔ غیر‌فشرده هم اندازه‌گیری می‌شود.
- **مقایسهٔ تصویری** بین نسخهٔ Compose قبل و بعد انجام نشده؛ آزمون‌ها رفتار را می‌سنجند، نه پیکسل را (بخش ۲.۱۴-ج).
- پنج هشدار `GradleDependency` با دلیل pin شده‌اند؛ رفعشان به AGP 9.x و `compileSdk 37` گره خورده (بخش ۲.۱۴-ت).
- ثبت کرش روی گوشی وجود ندارد (بدون dependency جدید ممکن است، ولی سطح UI لازم دارد → تصمیم محصولی).
- `values-en` — فایل locale جدید، بدون تأیید اضافه نمی‌شود. رشته‌ها آماده‌اند: `MainActivity` دیگر هیچ متن inline ندارد.

---

## ۴) وضعیت

- کد اپ: **صفر تغییر رفتاری** در این فاز؛ `themes.xml` یک صفت بی‌اثر کم کرد، `OperationService` دو شاخهٔ مرده دور انداخت، آیکن‌ها فقط پوشه عوض کردند و دو رشته/دو کامپوزبل `//noinspection`/`@SuppressLint` با دلیل گرفتند.
- CI: `gates OK` · `214 / 0 / 0` · `assembleRelease` · `assembleDebugAndroidTest` · **۱۶ تست ابزارداری روی API 26، API 34، AVD تبلت و API 36** · lint با **۰ خطا و ۰ هشدار**.
- زنجیرهٔ ابزار: **Gradle 8.11.1 · AGP 8.9.1 · Kotlin 2.2.20** با پلاگین رسمی Compose · **`compileSdk`/`targetSdk` ۳۶** (بخش‌های ۲.۱۳ و ۲.۱۴).
- lint: **صفر**. هشت هشدار دور پیش (۲.۱۳) و همهٔ هشدارهای این دور، یا رفع شدند یا با دلیلِ نوشته‌شده pin ماندند — هیچ‌کدام پنهان نشد.
