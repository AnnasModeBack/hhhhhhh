# OTPAutoFillPro v4.1.0

Aplikasi Android berbasis **Kotlin + Jetpack Compose + Material 3** yang terhubung secara paralel ke seluruh **Thirdwave API (`https://thirdwave.im/api/v1/traffic`)**, mencocokkan nomor login WhatsApp / WA Bisnis (`com.whatsapp` & `com.whatsapp.w4b`) saat opsi SMS dipilih, membaca notifikasi secara akurat, serta mendukung keyboard dan login/pembuatan akun GitHub.

## Penyebab Error `Warning: Failed to find package 'tools'` & Perbaikannya
`android-actions/setup-android@v3` secara default menjalankan `sdkmanager tools`, sedangkan paket `tools` lama sudah dihapus oleh Google dari repositori Android SDK (digantikan `cmdline-tools;latest`). Pada `.github/workflows/android-build.yml`, workflow kini langsung menerima lisensi menggunakan `cmdline-tools/latest/bin/sdkmanager --licenses` pada SDK yang sudah terpasang di runner `ubuntu-latest` dan menjalankan `./gradlew :app:assembleDebug :app:assembleRelease`.
