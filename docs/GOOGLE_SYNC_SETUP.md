# راهنمای فاز ۰ — آماده‌سازی حساب‌ها برای سینک با Google Tasks و Google Calendar

این کارها فقط از دست صاحب پروژه برمی‌آید (کنسول گوگل، Firebase و Cloudflare) و کد برنامه به
آن‌ها نیاز دارد. ترتیب مراحل مهم است. هر جا عبارتی داخل کادر `این‌شکلی` آمده، همان را عیناً
وارد کنید.

> **پیش از شروع:** کنسول‌های گوگل از ایران فقط با اینترنت آزاد (VPN) باز می‌شوند. همه مراحل را
> با **همان حساب گوگلی** انجام دهید که مالک پروژه Firebase است؛ تأیید دامنه در Search Console هم
> باید با همین حساب باشد، وگرنه گوگل در مرحله بازبینی دامنه را نمی‌پذیرد.
>
> نام منوها بر اساس کنسول‌ها در آذر ۱۴۰۵ (دسامبر ۲۰۲۶) نوشته شده است. اگر نامی کمی فرق داشت،
> عبارت انگلیسی را در کادر جستجوی بالای کنسول جستجو کنید.

**زمان لازم:** حدود یک ساعت · **هزینه:** رایگان

| مرحله | کجا | خروجی |
|---|---|---|
| ۱ | Cloudflare | سایت gmtc.ir با صفحه حریم خصوصی |
| ۲ | Google Search Console | دامنه gmtc.ir تأییدشده |
| ۳ | Google Cloud | APIهای Tasks و Calendar روشن |
| ۴ | Google Auth Platform | صفحه رضایت (Branding، Audience، Data Access) |
| ۵ | کامپیوتر خودتان + Google Auth Platform | کلید انتشار ثابت، کلاینت‌های OAuth اندروید و ویندوز |
| ۶ | Firebase | ورود با گوگل روشن، حالت مهمان دست‌نخورده |
| ۷ | GitHub | ذخیره شناسه‌ها به‌صورت Secret |
| ۸ | — | فرستادن نتیجه برای من |

---

## مرحله ۱ — انتشار سایت gmtc.ir روی Cloudflare Pages

صفحه‌های سایت در پوشه `site/` همین مخزن آماده است: صفحه اصلی، سیاست حریم خصوصی (فارسی و
انگلیسی) و شرایط استفاده. گوگل برای بازبینی، آدرس صفحه اصلی و حریم خصوصی را روی دامنه خودتان
می‌خواهد.

1. وارد <https://dash.cloudflare.com> شوید.
2. از منوی چپ **Compute (Workers) → Workers & Pages** را باز کنید و **Create** را بزنید.
3. زبانه **Pages** را انتخاب کنید و **Import an existing Git repository** (یا **Connect to Git**) را بزنید.
4. حساب GitHub را وصل کنید و فقط مخزن `GMTask` را دسترسی دهید، بعد آن را انتخاب کنید.
5. تنظیمات ساخت:
   - **Project name:** `gmtask-site`
   - **Production branch:** `main`
   - **Framework preset:** `None`
   - **Build command:** خالی بگذارید
   - **Build output directory:** `site`
6. **Save and Deploy** را بزنید. بعد از یکی دو دقیقه آدرسی مثل `gmtask-site.pages.dev` می‌گیرید.
7. در همان پروژه به **Custom domains → Set up a custom domain** بروید، `gmtc.ir` را وارد کنید و
   تأیید کنید. چون دامنه روی همین حساب Cloudflare است، رکورد DNS خودکار ساخته می‌شود. همین کار
   را برای `www.gmtc.ir` هم تکرار کنید.
8. چند دقیقه بعد این سه آدرس باید باز شوند:
   - <https://gmtc.ir>
   - <https://gmtc.ir/privacy/>
   - <https://gmtc.ir/terms/>

> تا وقتی این Pull Request در `main` ادغام نشده، Cloudflare پوشه `site` را پیدا نمی‌کند. اگر
> زودتر می‌خواهید، در مرحله ۵ شاخه `claude/project-thread-8syucm` را به‌جای `main` بگذارید و
> بعد از ادغام برگردانید.

**ایمیل پشتیبانی:** در صفحه حریم خصوصی آدرس `privacy@gmtc.ir` آمده تا ایمیل شخصی شما عمومی
نشود. برای اینکه نامه‌ها به صندوق خودتان برسد:

1. در Cloudflare دامنه `gmtc.ir` را باز کنید و به **Email → Email Routing** بروید.
2. **Enable Email Routing** و بعد **Add records and enable** را بزنید.
3. در **Routing rules → Create address**، آدرس `privacy` را بسازید و مقصد را جیمیل خودتان بگذارید.
4. ایمیل تأییدی که Cloudflare به جیمیلتان می‌فرستد را باز و تأیید کنید.

## مرحله ۲ — تأیید مالکیت دامنه در Google Search Console

1. به <https://search.google.com/search-console> بروید (با حساب مالک پروژه Firebase).
2. **Add property** را بزنید و نوع **Domain** را انتخاب کنید (نه URL prefix).
3. `gmtc.ir` را وارد کنید و **Continue** را بزنید.
4. گوگل یک رکورد TXT شبیه `google-site-verification=…` نشان می‌دهد؛ آن را کپی کنید.
5. در Cloudflare: دامنه `gmtc.ir` → **DNS → Records → Add record**:
   - **Type:** `TXT`
   - **Name:** `@`
   - **Content:** همان متن کپی‌شده
   - **TTL:** `Auto`
6. **Save** کنید، به Search Console برگردید و **Verify** را بزنید. اگر خطا داد، ده دقیقه بعد
   دوباره امتحان کنید.

## مرحله ۳ — روشن‌کردن APIها در Google Cloud

پروژه Firebase در واقع یک پروژه Google Cloud است؛ پروژه جدید نسازید.

1. به <https://console.cloud.google.com> بروید و از انتخابگر بالای صفحه، **همان پروژه Firebase**
   را انتخاب کنید.
2. به **APIs & Services → Library** بروید.
3. `Google Tasks API` را جستجو کنید، باز کنید و **Enable** را بزنید.
4. `Google Calendar API` را هم به همین شکل **Enable** کنید.

## مرحله ۴ — صفحه رضایت (Google Auth Platform)

این همان صفحه‌ای است که کاربر هنگام دادن دسترسی می‌بیند.

1. در کنسول Google Cloud به **APIs & Services → OAuth consent screen** بروید (یا **Google Auth
   Platform** را جستجو کنید). اگر اولین بار است، **Get started** را بزنید.

### ۴-الف) Branding
| فیلد | مقدار |
|---|---|
| App name | `GMTask` |
| User support email | جیمیل خودتان |
| App logo | لوگوی مربع ۱۲۰×۱۲۰ پیکسل PNG (اختیاری؛ با لوگو، بازبینی برند لازم می‌شود و چند روز طول می‌کشد) |
| Application home page | `https://gmtc.ir` |
| Application privacy policy link | `https://gmtc.ir/privacy/` |
| Application terms of service link | `https://gmtc.ir/terms/` |
| Authorized domains | `gmtc.ir` (دامنه Firebase مثل `…firebaseapp.com` احتمالاً از قبل هست؛ بماند) |
| Developer contact information | جیمیل خودتان |

### ۴-ب) Audience
1. **User type:** `External`.
2. **Publishing status:** فعلاً روی `Testing` بماند.
3. در بخش **Test users** روی **Add users** بزنید و جیمیل خودتان و هر کسی که می‌خواهد زودتر
   امتحان کند را اضافه کنید (حداکثر ۱۰۰ نفر).

> در حالت Testing، دسترسی هر کاربر ۷ روز بعد منقضی می‌شود و باید دوباره «اتصال به گوگل» را بزند.
> این برای دوره آزمایش طبیعی است. بعد از تأیید گوگل (فاز ۲) وضعیت را **Publish app** می‌کنیم.

### ۴-ج) Data Access (Scopes)
1. **Add or remove scopes** را بزنید.
2. این پنج مورد را تیک بزنید یا در کادر **Manually add scopes** وارد کنید:
   ```
   openid
   https://www.googleapis.com/auth/userinfo.email
   https://www.googleapis.com/auth/tasks
   https://www.googleapis.com/auth/calendar.events.owned
   https://www.googleapis.com/auth/calendar.calendarlist.readonly
   ```
3. **Update** و بعد **Save** را بزنید. دو مورد Tasks و Calendar در بخش «Sensitive scopes»
   قرار می‌گیرند؛ این درست است.

متن توضیح هر دسترسی (برای فاز ۲ و فرم بازبینی، همین حالا هم می‌توانید ذخیره کنید):

- **tasks:** `GMTask is a task manager. With the user's permission it keeps the user's GMTask tasks and their Google Tasks lists in two-way sync, so a task created, edited, completed or deleted in either app appears the same way in the other. Each GMTask category maps to one Google Tasks list.`
- **calendar.events.owned:** `GMTask shows the user's Google Calendar events in its Persian (Jalali) calendar and lets the user create and edit events from the app. Only calendars the user owns are read or changed.`
- **calendar.calendarlist.readonly:** `Used only to list the user's calendars so they can choose which calendars GMTask shows. The list is never changed.`

## مرحله ۵ — ساخت کلاینت‌های OAuth

در **Google Auth Platform → Clients** روی **Create client** بزنید. دو کلاینت لازم است.

### ۵-الف) کلاینت اندروید
1. **Application type:** `Android`.
2. **Name:** `GMTask Android`.
3. **Package name:** `com.aistudio.taskyar.fkwpqz`
4. **SHA-1 certificate fingerprint:** اثر انگشت کلید امضای APK.
   - برای نسخه آزمایشی (debug) روی کامپیوتر خودتان:
     ```
     keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android -keypass android
     ```
     و خط `SHA1:` را کپی کنید.
   - برای نسخه انتشار، SHA-1 کلید انتشار را که اسکریپت `tools/new-release-keystore.ps1` نشان
     می‌دهد اضافه کنید (فایل `gmtask-release.fingerprints.txt`، راهنمای `docs/RELEASE_SIGNING.md`).
     اگر برنامه را در Google Play منتشر کنید، اثر انگشت **App signing key** از Play Console هم لازم است.
   - برای هر اثر انگشت جداگانه یک کلاینت اندروید بسازید (گوگل در هر کلاینت فقط یکی می‌پذیرد).
5. **Create** را بزنید. کلاینت اندروید رمز ندارد و چیزی برای کپی‌کردن لازم نیست.

> ⚠ تا کلید انتشار ثابت ساخته نشود، APKهای GitHub Actions با کلید موقت و متغیر امضا می‌شوند و
> ورود با گوگل روی آن‌ها کار نمی‌کند. **اول** کلید را با اسکریپت `tools/new-release-keystore.ps1`
> بسازید (`docs/RELEASE_SIGNING.md`، چند دقیقه کار است). اسکریپت SHA-1 لازم برای همین مرحله را
> هم نشان می‌دهد.

### ۵-ب) کلاینت ویندوز
1. دوباره **Create client**.
2. **Application type:** `Desktop app`.
3. **Name:** `GMTask Windows`.
4. **Create** را بزنید. پنجره‌ای **Client ID** و **Client secret** را نشان می‌دهد. هر دو را در
   جای امنی یادداشت کنید (یا JSON را دانلود کنید). در مرحله ۷ لازم‌اند.

> برای برنامه‌های دسکتاپ، گوگل خودش می‌گوید Client secret محرمانه نمی‌ماند و امنیت از PKCE و
> برگشت به `127.0.0.1` می‌آید، که برنامه همین کار را می‌کند. با این حال آن را عمومی منتشر نکنید.

## مرحله ۶ — ورود با گوگل در Firebase (حالت مهمان می‌ماند)

1. به <https://console.firebase.google.com> بروید و پروژه را باز کنید.
2. **Security → Authentication → Sign-in method** را باز کنید.
3. روی **Add new provider** بزنید، **Google** را انتخاب کنید، **Enable** را روشن کنید، ایمیل
   پشتیبانی را انتخاب و **Save** کنید.
4. ارائه‌دهنده‌های فعلی (ایمیل/رمز عبور و Anonymous اگر روشن است) را **خاموش نکنید**؛ حالت مهمان
   و ورود با ایمیل مثل قبل کار می‌کنند.
5. به **Project settings (چرخ‌دنده) → General → Your apps** بروید و اپ اندروید را انتخاب کنید.
6. در **SHA certificate fingerprints** روی **Add fingerprint** بزنید و همان SHA-1های مرحله ۵-الف را
   اضافه کنید.
7. فایل جدید `google-services.json` را دانلود کنید. آن را در مخزن قرار ندهید؛ طبق
   `docs/FIREBASE_SETUP.md` به‌صورت Secret ذخیره می‌شود.
8. در **Authentication → Settings → Authorized domains** دامنه `gmtc.ir` را اضافه کنید.

## مرحله ۷ — ذخیره شناسه‌ها در GitHub

1. در GitHub مخزن `GMTask` → **Settings → Secrets and variables → Actions → New repository secret**.
2. این Secretها را بسازید:

| نام | مقدار |
|---|---|
| `GOOGLE_OAUTH_DESKTOP_CLIENT_ID` | Client ID کلاینت ویندوز (به `.apps.googleusercontent.com` ختم می‌شود) |
| `GOOGLE_OAUTH_DESKTOP_CLIENT_SECRET` | Client secret کلاینت ویندوز |
| `GOOGLE_SERVICES_JSON` | محتوای فایل `google-services.json` جدید (اگر از قبل هست، جایگزین کنید) |

ساخت نسخه‌ها در فاز ۲ این مقدارها را هنگام build در برنامه قرار می‌دهد؛ در کد مخزن ذخیره
نمی‌شوند.

## مرحله ۸ — برای من بفرستید

فقط این‌ها را در همین گفتگو بنویسید (هیچ رمز یا Client secret نفرستید):

- [ ] آدرس <https://gmtc.ir/privacy/> باز می‌شود.
- [ ] دامنه در Search Console تأیید شد.
- [ ] Tasks API و Calendar API روشن شدند.
- [ ] صفحه رضایت در حالت Testing ذخیره شد و جیمیلتان Test user است.
- [ ] کلاینت اندروید ساخته شد (با کدام SHA-1ها: debug، انتشار، Play).
- [ ] کلاینت ویندوز ساخته شد و Secretهای مرحله ۷ در GitHub ثبت شدند.
- [ ] ورود با گوگل در Firebase روشن شد.

---

## بعداً (فاز ۲): درخواست تأیید گوگل برای انتشار عمومی

وقتی سینک Tasks در برنامه آماده شد، برای اینکه همه کاربران (نه فقط ۱۰۰ نفر آزمایشی) بتوانند وصل
شوند، در **Google Auth Platform → Verification Center** درخواست بازبینی می‌دهیم. لازم دارد:

1. سایت و صفحه حریم خصوصی روی gmtc.ir (مرحله ۱) و تأیید دامنه (مرحله ۲).
2. یک **ویدیوی نمایشی در YouTube** (Unlisted) که نشان دهد: انتخاب «اتصال به گوگل»، صفحه رضایت با
   نام GMTask و آدرس کامل آن (که client_id در آن دیده شود)، و استفاده از هر دسترسی در برنامه
   (ساخت کار و دیدنش در Google Tasks، نمایش رویداد تقویم). متن و ترتیب صحنه‌ها را آماده می‌کنم.
3. متن توضیح هر دسترسی (مرحله ۴-ج).

بازبینی دسترسی‌های Sensitive معمولاً چند روز تا چند هفته طول می‌کشد و هزینه‌ای ندارد.

## سؤال‌های رایج

- **«This app isn't verified» می‌بینم.** در حالت Testing طبیعی است. روی **Advanced → Go to GMTask
  (unsafe)** بزنید. بعد از تأیید گوگل این هشدار برداشته می‌شود.
- **خطای `access_denied` یا `403: access_denied`.** جیمیل در فهرست Test users نیست (مرحله ۴-ب).
- **خطای `redirect_uri_mismatch` در ویندوز.** نوع کلاینت باید `Desktop app` باشد، نه `Web application`.
- **خطای `DEVELOPER_ERROR` یا `10:` در اندروید.** SHA-1 کلید امضای همان APK نصب‌شده در کلاینت
  اندروید یا Firebase ثبت نشده است.
- **کاربر ایران بدون VPN.** گوگل سرویس‌هایش را برای آدرس‌های ایران می‌بندد؛ سینک گوگل فقط با
  اینترنت آزاد کار می‌کند و بقیه برنامه بدون آن هم کامل کار می‌کند. این را در برنامه هم می‌گوییم.
