# স্থায়ী সাইনিং কী ও অটো-রিলিজ সেটআপ গাইড (ShieldGuard)

ভবিষ্যতে নতুন আপডেট ইনস্টল করার সময় যেন `"App not installed"` এরর না আসে, সেজন্য একবার আপনার নিজের স্থায়ী সাইনিং কী বানিয়ে GitHub Secrets-এ রাখুন।

## ধাপ ১: নিজের Keystore বানান (একবারের কাজ)
কম্পিউটারের টার্মিনালে (বা ফোনে Termux-এ `pkg install openjdk-17` দিয়ে) নিচের কমান্ডটি চালান:

```bash
keytool -genkeypair -v -keystore shieldguard-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias shieldguard
```

এরপর কমান্ডটি আপনার কাছে একটি পাসওয়ার্ড ও নাম চাইবে। পাসওয়ার্ডটি নিরাপদ জায়গায় লিখে রাখুন (কখনো হারাবেন না!)।

## ধাপ ২: Keystore-কে Base64 টেক্সটে রূপান্তর করুন
- **Linux / macOS / Termux:**
  ```bash
  base64 -w 0 shieldguard-release.jks > keystore.txt
  ```
- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("shieldguard-release.jks")) | Out-File -Encoding ascii keystore.txt
  ```

`keystore.txt` ফাইলটি খুলে ভেতরের পুরো লেখাটা কপি করুন। *(সতর্কতা: `shieldguard-release.jks` বা `keystore.txt` কখনোই GitHub-এ আপলোড করবেন না!)*

## ধাপ ৩: GitHub Secrets-এ ৪টি মান যোগ করুন
আপনার GitHub রিপোজিটরিতে যান: **Settings → Secrets and variables → Actions → New repository secret**

নিচের ৪টি Secret যোগ করুন:
1. `KEYSTORE_BASE64` → `keystore.txt`-এর কপি করা পুরো লেখা
2. `KEYSTORE_PASSWORD` → Keystore বানানোর সময় দেওয়া পাসওয়ার্ড
3. `KEY_ALIAS` → `shieldguard`
4. `KEY_PASSWORD` → Key-এর পাসওয়ার্ড (সাধারণত একই পাসওয়ার্ড)

## ধাপ ৪: স্বয়ংক্রিয় রিলিজ প্রকাশ করুন
এরপর যখনই নতুন ভার্সন ছাড়তে চাইবেন, শুধু একটি ট্যাগ তৈরি করুন (যেমন `v0.1.1` বা `v0.2.0`):
- GitHub-এ **Releases → Draft a new release → Choose a tag** থেকে নতুন ট্যাগ লিখুন, অথবা গিট থেকে `git tag v0.1.1 && git push origin v0.1.1` দিন।
- **Actions** নিজে থেকে সই করা `ShieldGuard-v0.1.1.apk` বানিয়ে সরাসরি **Releases** পেজে যুক্ত করে দেবে!
