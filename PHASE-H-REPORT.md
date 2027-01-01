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

### ۲۳ یافتهٔ باقی‌مانده — همه هشدار/اطلاعات، هر کدام با تصمیم

| id | تعداد | نمونه | تصمیم پیشنهادی |
|---|---|---|---|
| `GradleDependency` | ۷ | `app/build.gradle.kts:64` | نسخهٔ تازه‌تر کتابخانه‌ها موجود است — ارتقای دسته‌ای، جدا از دیباگ |
| `AutoboxingStateCreation` | ۶ | `ui/files/FileManagerScreen.kt:231` | `mutableStateOf` → `mutableIntStateOf`؛ بدون اندازه‌گیری، ادعای بهبود نمی‌کنیم |
| `ObsoleteSdkInt` | ۳ | `operation/OperationService.kt:158` | شاخه‌های `SDK_INT >= N/O` روی `minSdk 26` مرده‌اند؛ حذف بی‌خطر، ولی در `OperationService` جدا و با احتیاط |
| `ModifierParameter` | ۲ | `MainActivity.kt:1282` | ترتیب پارامتر `modifier` در دو کامپوزبل؛ تغییر امضا، کم‌ریسک |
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

## ۳) چیزهایی که «باز» ماندند (صادقانه)

- تست ابزارداری حالا **۷ تست در ۲ فایل** است؛ بازسازی Activity پوشش دارد، ولی هنوز تستی برای RTL یا چیدمان تبلت وجود ندارد.
- شبیه‌ساز فقط **API 34 / pixel_5**: `minSdk = 26` و هیچ پروفایل tablet اجرا نمی‌شود، پس بازبینی چیدمان تبلت (باقی‌ماندهٔ فاز E) هنوز خودکار نیست.
- ثبت کرش روی گوشی وجود ندارد (بدون dependency جدید ممکن است، ولی سطح UI لازم دارد → تصمیم محصولی).
- ۱۰ رشتهٔ inline باقی‌مانده در `MainActivity` (سه تابع بدون `Context`) و `values-en` — کار ناتمام فاز G.

---

## ۴) وضعیت

- کد اپ: **صفر تغییر رفتاری** در این فاز؛ تنها `themes.xml` یک صفت بی‌اثر کم کرد و دو رشته `//noinspection` گرفتند.
- CI: `gates OK` · `210 / 0 / 0` · `assembleRelease` · `assembleDebugAndroidTest` · **۷ تست ابزارداری اجراشده** · lint با ۰ خطا (۲۳ هشدار/اطلاعات).
