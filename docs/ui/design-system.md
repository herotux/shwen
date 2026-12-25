# SHWEN — Premium Minimal UI Direction

## Product character
SHWEN is a private family document vault. Its interface should feel calm, discreet, dependable and premium—not like a file manager or a finance dashboard. Visual restraint is intentional: content and document status lead; decoration stays quiet.

## Visual principles
- Warm, paper-like surfaces instead of pure white.
- Deep forest green as the single primary brand color.
- Champagne is a rare accent for small highlights only; never use it for body text or critical actions.
- Charcoal typography with clear hierarchy and generous line spacing.
- Thin warm-gray dividers, restrained borders, almost no elevation.
- One consistent outline icon family.
- Short, subtle transitions; no decorative motion that delays tasks.
- Persian and RTL are the default product experience. English remains supported as a language option.

## Color tokens
| Token | Light | Purpose |
|---|---|---|
| Brand | #23483D | Primary actions, brand mark |
| Brand deep | #18382F | Pressed/strong brand surfaces |
| Canvas | #F6F5F0 | App background |
| Surface | #FFFDF9 | Cards and sheets |
| Surface raised | #FFFFFF | Dialogs and elevated surfaces |
| Ink | #242B27 | Main text |
| Muted ink | #737A74 | Secondary text |
| Border | #E7E5DE | Dividers and outlines |
| Champagne | #B69A6B | Rare decorative accent |
| Success | #34745B | Positive status |
| Warning | #A56F35 | Caution |
| Error | #A34E49 | Destructive/error state |

Dark mode should use deep green-charcoal surfaces and preserve contrast; it must not simply invert the light palette.

## Typography
- Primary family: Vazirmatn, bundled locally in the APK (no network font loading).
- Persian numerals and dates must be visually consistent.
- Use regular for body, medium for controls, semibold for titles.
- Avoid excessive bolding and oversized headings.
- Typography scale: display 32/40, headline 24/32, title 18/26, body 14/24, label 12/18 (sp/line height).

## Layout and components
- Base spacing unit: 4dp; common rhythm 8, 12, 16, 24, 32.
- Main screen horizontal inset: 20dp on compact phones.
- Cards: 18–22dp corner radius, 1dp warm border, no heavy shadow.
- Inputs: 14–16dp radius, calm filled surface, persistent labels and clear focus state.
- Primary button: forest green, 52dp target height, 16dp radius.
- Secondary action: text or low-emphasis outlined button; avoid competing filled buttons.
- Bottom navigation: 4–5 primary destinations maximum; secondary areas live under “More”.
- Bottom sheets and dialogs use the same surface, spacing and typography rules.

## Current navigation implementation (PR #25)

The installed MVP now uses four persistent primary destinations:
1. **Home:** vault overview, three compact counts, quick actions, recent documents, and a restrained test-build notice.
2. **Documents:** the complete document list, attachment counts, encrypted file names, and an add-attachment action per document.
3. **Family:** family members and the number of documents assigned to each person.
4. **Settings:** biometric enrollment, local-storage status, backup/restore readiness notice, and lock action.

Document creation is a focused dialog with title, optional document number, and optional owner selection. Family-member creation is a separate focused dialog. The dashboard is not a data-entry form.

This is an MVP navigation structure, not the final complete product IA. Search, document categories, document detail/editing, reminders, scanner, backup/restore, archive management, and richer family-member details remain future work. The current glyph markers are temporary; replace them with one consistent bundled icon set before visual sign-off.

## Dashboard hierarchy (implemented MVP)
1. Compact SHWEN brand header with an explicit lock action.
2. One calm brand panel describing the private vault.
3. Three compact counts for documents, family members, and files.
4. Two quick actions: add a document and add a family member.
5. Up to four recent documents, linking to the complete document list.
6. A low-emphasis status/safety note.

The dashboard must not contain inline forms or a long unfiltered list.

## Information architecture
1. Vault gate: brand, short reassurance, master-password field, one clear primary action, optional biometric action.
2. Home: greeting and vault status; compact summary; next reminders; recent documents; quick add.
3. People: family member list and member detail.
4. Documents: categories, search/filter, document detail and encrypted attachments.
5. Scanner: capture/import flow.
6. Reminders: upcoming and expired documents.
7. Settings & backup: security, appearance, language, export/restore.

## Dashboard hierarchy
1. Header: SHWEN wordmark and discreet lock state.
2. One prominent but restrained summary of stored documents.
3. “Upcoming” reminder section only when relevant.
4. Recent documents as clean rows, not a wall of cards.
5. Quick-add affordance that does not obscure navigation.

## Accessibility and acceptance
- RTL is forced for the Persian default locale, independent of the device language.
- All interactive targets are at least 48dp.
- Text/background contrast is checked in both themes.
- No information is conveyed by color alone.
- Small screens must not clip fields or buttons; keyboard and system picker flows remain intact.
- Existing vault, database, attachment and biometric behavior must remain unchanged during visual refactoring.
- No real personal documents are used in UI testing.

## Delivery sequence
1. Establish tokens, typography and RTL defaults.
2. Redesign the vault gate and dashboard as the first two reference screens.
3. Extract reusable components (buttons, fields, cards, section headers, document rows, empty states).
4. Apply the system to people, document details, scanner, reminders and settings.
5. Verify light/dark, RTL/LTR, compact screens and all existing security flows on a physical device.


## تعاملات مشاهده مدرک — بازبینی با Open UI

این تصمیم‌ها از بررسی راهنمای عامل و نمونه‌های واقعی Open UI گرفته شده‌اند:
- **Zomato Image Preview Slider — reference 1934107458:** بازشدن تصویر از کارت/گالری به نمایشگر متمرکز، مخفی‌شدن عناصر مزاحم، پیمایش بین تصاویر و حفظ زمینه بازگشت.
- **Bevel Personality Picker — reference 1641945550:** کارت افقی باید در مرکز و در حالت انتخاب‌شده پایدار بنشیند؛ حرکت کوتاه و لغوشده نباید انتخاب را تغییر دهد.
- الگوی کلی Open UI: رفتار و وضعیت‌های ابتدا/حین تعامل/پایان را منتقل کنیم، نه ظاهر اپ مرجع را کپی کنیم.

### قواعد قطعی برای مدارک
1. کارت مدرک باید تصویر واقعی مدرک را به‌عنوان محتوای غالب نشان دهد؛ آیکون یا بندانگشتی تزئینی جای تصویر را نمی‌گیرد.
2. تصویر کارت با نسبت اصلی و بدون بریدن نوشته‌ها نمایش داده شود (Fit، نه Crop). اندازه کارت باید برای تشخیص نوع مدرک کافی باشد.
3. لمس کارت تصویری، نمایشگر تمام‌صفحه را باز کند؛ نمایشگر باید pinch-to-zoom، جابه‌جایی تصویر، دوبار لمس برای بزرگ‌نمایی/بازگشت و کنترل خروج واضح داشته باشد.
4. چند تصویر متعلق به یک مدرک باید با شمارنده و کنترل‌های قبلی/بعدی قابل مرور باشند. صفحه فعلی همیشه مشخص باشد.
5. نمایشگر باید از فایل رمزگذاری‌شده اصلی بخواند؛ تصویر بندانگشتی فقط برای فهرست است. فایل اصلی هیچ‌وقت با نسخه ویرایش‌شده جایگزین نشود.
6. نمایشگر تمام‌صفحه پس‌زمینه تیره و کنترل‌های کم‌تعداد داشته باشد تا کنتراست و تمرکز روی متن مدرک حفظ شود.
7. همه عملکردهای حرکتی باید مسیر جایگزین دکمه‌ای داشته باشند؛ بزرگ‌نمایی و مرور صفحه صرفاً به ژست وابسته نباشند.
8. هنگام خروج یا جابه‌جایی صفحه، Bitmapهای موقت آزاد شوند و فایل رمزگشایی‌شده فقط در مسیر موقت مدیریت‌شده باقی بماند.

### چک‌لیست آزمون تجربه کاربری
- کارت بدون تصویر، با یک تصویر و با چند تصویر.
- مدرک عمودی، افقی، اسکن کم‌کیفیت و عکس با نسبت نامتعارف.
- pinch، pan، دوبار لمس، بازنشانی بزرگ‌نمایی، قبلی/بعدی و بستن.
- متن‌های ریز مدرک در بزرگ‌نمایی واقعاً خوانا بمانند.
- بازگشت از نمایشگر، کاربر را به همان جای قبلی فهرست برگرداند.
- چرخش صفحه، قفل‌شدن گاوصندوق، خطای رمزگشایی و کمبود حافظه باعث نشت تصویر یا crash نشوند.
- حالت تاریک/روشن، RTL، متن‌های طولانی و اندازه فونت بزرگ بررسی شوند.



## کتابخانه مدارک — طراحی تجربه مرور و جست‌وجو

### ساختار صفحه
- نوار عنوان و زمینه عضو انتخاب‌شده در بالا؛ در نمای عضو، مسیر بازگشت به «همه مدارک» همیشه آشکار است.
- جست‌وجوی ثابت و در دسترس در بالای فهرست، با فیلترهای ترکیبی در یک Bottom Sheet استاندارد Material 3.
- در حالت بدون جست‌وجو: «نشان‌شده‌ها» به شکل کارت‌های افقی کوتاه، «اخیراً بازشده» و سپس «همه مدارک» به شکل ردیف‌های عمودی.
- هر ردیف از بندانگشتی واقعی اولین تصویر، عنوان، مالک، نوع، تاریخ شمسی و تعداد فایل‌ها استفاده می‌کند. مدرک بدون تصویر، جایگزین خنثی و قابل تشخیص دارد.
- لمس ردیف به صفحه جزئیات می‌رود؛ دکمه برگشت و Back سیستم هر دو به همان فهرست بازمی‌گردند. وضعیت جست‌وجو و فیلتر تا زمان خروج از تب حفظ می‌شود.

### جست‌وجو و فیلتر
- جست‌وجو در عنوان، شماره، صادرکننده، توضیحات، برچسب‌ها، نام/نسبت صاحب مدرک، نوع و دسته، فیلدهای سفارشی و نام/نوع فایل پیوست انجام می‌شود.
- نرمال‌سازی فارسی/عربی: «ي/ی»، «ك/ک»، نیم‌فاصله و ارقام فارسی/عربی؛ هر واژه عبارت باید در متن قابل جست‌وجو وجود داشته باشد.
- فیلترهای ترکیبی: صاحب مدرک، نوع، دسته، برچسب، نشان‌شده، دارای تصویر، دارای فایل و وضعیت انقضا.
- انتخاب چند فیلتر هم‌زمان مجاز است؛ تعداد فیلترهای فعال کنار دکمه فیلتر نشان داده می‌شود و پاک‌کردن همه فیلترها یک‌مرحله‌ای است.
- نشان‌شده و زمان آخرین مشاهده در SQLCipher ذخیره می‌شوند؛ ارتقای دیتابیس نسخه ۳ به ۴ بدون پاک‌کردن اطلاعات قبلی انجام می‌شود.

### الگوهای مرجع Open UI
- **Bear Pull Down to Search — 1841361384:** جست‌وجو باید بدون از دست‌دادن متن و فوکوس وارد حالت فعال شود. در SHWEN ورودی همیشه قابل مشاهده است تا جست‌وجو به ژست پنهان وابسته نباشد.
- **Amie Search Sheet — 1262776232:** ورود/خروج از سطح جست‌وجو سریع است، فوکوس و صفحه‌کلید هماهنگ‌اند و بستن باید کاربر را به محل شروع برگرداند. در SHWEN این اصل در صفحه ثابت و Bottom Sheet فیلتر به‌کار می‌رود.
- **Zomato Image Preview Slider — 1934107458:** تصویر بندانگشتی به پیش‌نمایش متمرکز و قابل پیمایش وصل می‌شود؛ وضعیت فعال و راه بازگشت واضح می‌ماند.
- **Dropbox Dash Carousel — 3402375733:** کارت‌های افقی باید وضعیت انتخاب و توقف پایدار داشته باشند؛ این الگو فقط برای نشان‌شده‌ها استفاده می‌شود، نه برای فهرست اصلی که باید سریع اسکن شود.

### معیار پذیرش
- جست‌وجو با ارقام فارسی و عربی، حروف عربی/فارسی، نیم‌فاصله و عبارت چندواژه‌ای.
- جست‌وجو در فیلدهای سفارشی و اطلاعات مالک/نوع/فایل.
- ترکیب چند فیلتر و پاک‌کردن آن‌ها؛ نتایج خالی و متن‌های طولانی.
- مدرک با صفر، یک و چند تصویر؛ تصاویر عمودی/افقی؛ فایل غیرتصویری.
- نشان‌کردن/برداشتن نشان و باقی‌ماندن آن پس از قفل و بازکردن مجدد گاوصندوق.
- آخرین مشاهده پس از بازکردن جزئیات و مرتب‌سازی درست بخش اخیرها.
- بازگشت با دکمه داخل صفحه و دکمه Back اندروید؛ حفظ query و فیلترها.
- صفحه‌کلید باز، فونت بزرگ، صفحه کوچک، RTL و تم روشن/تاریک.


## فرم‌ها و انتخابگرها (نسخه ۲)

- فرم‌های ایجاد/ویرایش باید از یک الگوی Bottom Sheet استفاده کنند: عنوان واضح، محتوای قابل پیمایش، ناحیه عملیات ثابت در پایین، فاصله‌های ۱۲ تا ۱۶dp و کنترل‌های تمام‌عرض.
- انتخاب‌های قابل جست‌وجو از کامپوننت مشترک `SearchableSelectionBottomSheet` استفاده می‌کنند؛ گزینه انتخاب‌شده مشخص است و افزودن گزینه سفارشی باید در لایه داده پایدار ذخیره شود.
- دسته‌های سفارشی داخل دیتابیس SQLCipher گاوصندوق ذخیره می‌شوند؛ SharedPreferences برای داده‌های کاربر استفاده نمی‌شود.
- انتخاب تاریخ فقط با تقویم شمسی آفلاین انجام می‌شود؛ هفته از شنبه آغاز می‌شود، ماه/سال قابل انتخاب مستقیم‌اند، روز جاری مشخص است و تاریخ ذخیره‌شده همچنان epoch day باقی می‌ماند.
- ویرایش برچسب‌ها به‌صورت token input است: فاصله، ویرگول فارسی و انگلیسی کلمه را به چیپ تبدیل می‌کند؛ متن ناقص برای ادامه تایپ باقی می‌ماند و تکراری‌ها حذف می‌شوند.
- خطاها نزدیک فیلد مربوط نمایش داده می‌شوند؛ تأیید نهایی در پایین فرم قرار دارد و با صفحه‌کلید/پیمایش محتوا تداخل نمی‌کند.
- همه اجزا باید در تم روشن/تیره، راست‌چین، با اعداد فارسی و اندازه لمس مناسب بررسی شوند.
