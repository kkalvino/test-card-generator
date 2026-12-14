# Test Card Generator — Android App (Research Only)

سازنده‌ی کارت تستی برای تحقیق دانشگاهی — فقط داده‌ی تستی، با فرمول Luhn.
این کارت‌ها هیچ حساب بانکی پشتشان نیست و برای تراکنش واقعی نیستند.

## چی توی این پروژه هست
- اپ اندروید native با Kotlin
- انتخاب برند: Visa, Mastercard, Amex, Discover, JCB, Diners, UnionPay, RuPay
- تعداد دلخواه: 100، 1000، 10000، 100000 و عدد دلخواه
- خروجی با فرمت `cardnumber|month|year|cvc`
- دکمه‌ی کپی و ذخیره‌ی فایل txt

## چطور توی گیت‌هاب بسازیش
1. توی گیت‌هاب یه ریپوی جدید بساز، مثلاً `test-card-generator`
2. همه‌ی فایل‌های این پوشه رو توی اون ریپو آپلود کن
3. برو به تب **Actions** — ورک‌فلوی `Build Android APK` خودش اجرا می‌شه
4. وقتی تموم شد، از بخش **Artifacts** فایل `app-debug.apk` رو دانلود کن
5. APK رو روی گوشی اندرویدت نصب کن

## ساخت لوکال (اختیاری)
این بسته `gradlew` ندارد. برای ساخت لوکال پروژه را در Android Studio باز کن و Run بزن،
یا از GitHub Actions بالا استفاده کن.
فایل APK این‌جا ساخته می‌شه:
`app/build/outputs/apk/debug/app-debug.apk`
