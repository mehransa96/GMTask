# کلید امضای ثابت برای نسخه‌های اندروید

اندروید فقط وقتی نسخه جدید را **روی** نسخه قبلی نصب می‌کند که هر دو با **یک کلید** امضا شده
باشند. تا وقتی Secretهای امضا در GitHub تنظیم نشده‌اند، هر Release با یک کلید موقت و متفاوت
امضا می‌شود. در این حالت برای نصب نسخه جدید باید نسخه قبلی را حذف کنید، که داده‌های محلی گوشی
را پاک می‌کند (پیش از آن از تنظیمات پشتیبان بگیرید یا همگام‌سازی ابری را روشن کنید).

این کار **یک بار** انجام می‌شود. از آن به بعد همه نسخه‌ها با همان کلید امضا می‌شوند.

## ۱. ساخت کلید با اسکریپت آماده (پیشنهادی، ویندوز)

به Android Studio یا یک JDK نسخه ۱۷ به بالا نیاز دارید (اسکریپت `keytool` را خودش پیدا می‌کند).

1. فایل [`tools/new-release-keystore.ps1`](../tools/new-release-keystore.ps1) را دانلود کنید و در
   پوشه‌ای امن بگذارید (نه داخل پوشه مخزن).
2. در همان پوشه PowerShell را باز کنید و بزنید:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\new-release-keystore.ps1
   ```
3. یک رمز حداقل ۸ حرفی انتخاب و تکرار کنید. رمز روی صفحه نمایش داده نمی‌شود و در خط فرمان هم
   ثبت نمی‌شود.
4. اسکریپت این کارها را می‌کند:
   - فایل `gmtask-release.jks` را می‌سازد (RSA 4096، اعتبار ۱۰۰ سال).
   - اثر انگشت‌های **SHA-1** و **SHA-256** را نشان می‌دهد و در `gmtask-release.fingerprints.txt`
     ذخیره می‌کند. این‌ها محرمانه نیستند و برای ورود با گوگل لازم‌اند (پایین همین صفحه).
   - متن Base64 فایل را در کلیپ‌بورد می‌گذارد تا در مرحله ۳ Paste کنید.
5. **همین الان پشتیبان بگیرید:** فایل `gmtask-release.jks` و رمز را در یک مدیر رمز عبور و یک نسخه
   دوم بیرون از کامپیوتر (مثلاً فلش) نگه دارید. **اگر این فایل یا رمز گم شود، دیگر نمی‌توان
   به‌روزرسانی سازگار منتشر کرد.** هرگز آن را در مخزن قرار ندهید یا برای کسی نفرستید.

بعد مستقیم به مرحله ۳ بروید.

## ۲. روش دستی (Linux / macOS یا بدون اسکریپت)

```bash
keytool -genkeypair -v -keystore gmtask-release.jks -storetype PKCS12 -alias gmtask \
  -keyalg RSA -keysize 4096 -validity 36500 \
  -dname "CN=GMTask, O=Mehran Sabzali, C=IR"
keytool -list -v -keystore gmtask-release.jks -alias gmtask   # SHA1 و SHA256 را یادداشت کنید
base64 -w0 gmtask-release.jks                                  # در macOS: base64 -i gmtask-release.jks
```

در قالب PKCS12 رمز کلید همان رمز keystore است.

## ۳. افزودن چهار Secret در GitHub

مخزن → **Settings → Secrets and variables → Actions → New repository secret**:

| Name | مقدار |
|---|---|
| `GMTASK_KEYSTORE_BASE64` | متن Base64 مرحله ۲ |
| `GMTASK_KEYSTORE_PASSWORD` | رمز keystore |
| `GMTASK_KEY_ALIAS` | `gmtask` (همان alias دستور بالا) |
| `GMTASK_KEY_PASSWORD` | رمز کلید |

## ۴. بررسی

یک Release جدید بسازید. در متن صفحه Release، ردیف «امضای APK» باید
**«کلید انتشار (release keystore)»** باشد و SHA-1 زیر آن با فایل اثر انگشت شما یکی باشد. اگر
Secretها اشتباه باشند، ساخت با پیام روشن متوقف می‌شود و APK با کلید اشتباه منتشر نمی‌شود. از این نسخه به بعد، به‌روزرسانی‌ها بدون حذف برنامه
نصب می‌شوند. تنها استثنا اولین نصب با کلید جدید است: چون نسخه‌های قبلی با کلید موقت امضا شده‌اند،
یک بار باید برنامه قبلی را حذف کنید (پیش از آن پشتیبان بگیرید یا همگام‌سازی کنید).

## ورود با گوگل (Google Sign-In و سینک Google Tasks)

گوگل اپ اندروید را با اثر انگشت کلید امضا می‌شناسد. بعد از ساخت کلید، **SHA-1** آن را در دو جا
ثبت کنید (جزئیات در `docs/GOOGLE_SYNC_SETUP.md`، مراحل ۵-الف و ۶):

1. Google Cloud → **Google Auth Platform → Clients** → کلاینت Android با پکیج
   `com.aistudio.taskyar.fkwpqz` و همین SHA-1.
2. Firebase → **Project settings → Your apps → Android → Add fingerprint**: هم SHA-1 و هم SHA-256.

هر Release هم اثر انگشت کلیدی را که واقعاً با آن امضا شده، در متن صفحه Release می‌نویسد؛ باید با
فایل `gmtask-release.fingerprints.txt` یکی باشد. اگر برنامه را در Google Play منتشر کنید، Play با
کلید خودش دوباره امضا می‌کند و SHA-1 «App signing key» از Play Console را هم باید اضافه کنید.

## نسخه ویندوز

نصب‌کننده‌های ویندوز امضای دیجیتال (Authenticode) ندارند. ویندوز ممکن است پیام
«Windows protected your PC» نشان دهد: **More info → Run anyway**. برای حذف این پیام، یک
گواهی Code Signing از یک مرجع معتبر لازم است که هزینه دارد و اختیاری است.
