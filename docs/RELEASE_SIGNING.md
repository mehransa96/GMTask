# کلید امضای ثابت برای نسخه‌های اندروید

اندروید فقط وقتی نسخه جدید را **روی** نسخه قبلی نصب می‌کند که هر دو با **یک کلید** امضا شده
باشند. تا وقتی Secretهای امضا در GitHub تنظیم نشده‌اند، هر Release با یک کلید موقت و متفاوت
امضا می‌شود. در این حالت برای نصب نسخه جدید باید نسخه قبلی را حذف کنید، که داده‌های محلی گوشی
را پاک می‌کند (پیش از آن از تنظیمات پشتیبان بگیرید یا همگام‌سازی ابری را روشن کنید).

این کار **یک بار** انجام می‌شود. از آن به بعد همه نسخه‌ها با همان کلید امضا می‌شوند.

## ۱. ساخت کلید (روی کامپیوتر خودتان)

به JDK نیاز دارید (همان که Android Studio نصب می‌کند). دستور `keytool` در
`<JDK>/bin` قرار دارد. در PowerShell یا ترمینال:

```bash
keytool -genkeypair -v -keystore gmtask-release.jks -alias gmtask \
  -keyalg RSA -keysize 4096 -validity 36500 \
  -dname "CN=GMTask, O=Mehran Sabzali, C=IR"
```

- دو بار رمز keystore را می‌پرسد (**STORE_PASSWORD**) و در صورت درخواست، رمز کلید
  (**KEY_PASSWORD**؛ می‌تواند همان رمز قبلی باشد).
- فایل `gmtask-release.jks` و رمزها را در جای امنی نگه دارید، مثلاً یک مدیر رمز عبور. **اگر این
  فایل گم شود، دیگر نمی‌توان به‌روزرسانی سازگار منتشر کرد.** هرگز آن را در مخزن قرار ندهید.

## ۲. تبدیل فایل به متن Base64

- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("gmtask-release.jks")) | Set-Clipboard
  ```
  (متن در کلیپ‌بورد کپی می‌شود.)
- **Linux / macOS:**
  ```bash
  base64 -w0 gmtask-release.jks      # در macOS: base64 -i gmtask-release.jks
  ```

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
**«کلید انتشار (release keystore)»** باشد. از این نسخه به بعد، به‌روزرسانی‌ها بدون حذف برنامه
نصب می‌شوند. تنها استثنا اولین نصب با کلید جدید است: چون نسخه‌های قبلی با کلید موقت امضا شده‌اند،
یک بار باید برنامه قبلی را حذف کنید (پیش از آن پشتیبان بگیرید یا همگام‌سازی کنید).

## نسخه ویندوز

نصب‌کننده‌های ویندوز امضای دیجیتال (Authenticode) ندارند. ویندوز ممکن است پیام
«Windows protected your PC» نشان دهد: **More info → Run anyway**. برای حذف این پیام، یک
گواهی Code Signing از یک مرجع معتبر لازم است که هزینه دارد و اختیاری است.
