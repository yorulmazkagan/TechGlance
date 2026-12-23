# Kurulum (bir kez yapılır)

Toplam süre yaklaşık 30–40 dakika. Sıra önemli.

## 1. Sunucu reposu

`techglance-feed.zip` içindeki README'deki adımları uygula: private repo, push, `GEMINI_API_KEY` secret'ı, bir kez elle çalıştırma. Sonunda repoda `data` dalı görünmeli.

## 2. Firebase (bildirimler için)

1. https://console.firebase.google.com → **Proje ekle** → ad: `techglance`. Analytics kapalı olabilir.
2. **Android uygulaması ekle** → paket adı: `com.kagan.techglance.tech_glance` → `google-services.json` dosyasını indir → `mobile/android/app/` klasörüne koy. Bu dosya `.gitignore` içinde, repoya gitmez.
3. **Proje ayarları → Hizmet hesapları → Yeni özel anahtar oluştur** ile bir JSON indir.
4. `techglance-feed` reposunda iki secret ekle:
   - `FCM_SERVICE_ACCOUNT`: indirdiğin JSON'un tamamı.
   - `FCM_TOPIC`: uygulama ayarlarındaki zar düğmesiyle üretilen konu (ör. `tg-k3m9...`). Önce uygulamada üret, sonra buraya aynısını yaz.

`google-services.json` olmadan da uygulama derlenir. Bu durumda push çalışmaz; uygulama açılınca ve 12 saatte bir eşitlenir.

## 3. GitHub token'ları

GitHub → Settings → Developer settings → **Fine-grained tokens**. Her iki token da yalnızca `techglance-feed` reposuna erişmeli.

| Token | İzinler | Nerede kullanılır |
|---|---|---|
| telefon | Contents: Read, Actions: Read and write | Uygulama ayarları |
| cron | Actions: Read and write | cron-job.org |

Süreyi en fazla 1 yıl seç ve bitmeden yenile. Sistem durumu ekranında 401 hatası görürsen token'ın süresi dolmuştur.

## 4. cron-job.org

Hesap aç, saat dilimini **Europe/Istanbul** yap ve sunucu README'sindeki tabloya göre 3 iş oluştur (düzenli, sabah brifingi, akşam brifingi). "Test run" ile `204` cevabı gelmeli.

## 5. Uygulamayı derle ve kur (CachyOS)

```bash
cd ~/TechGlance
git fetch && git checkout v2
cd mobile
flutter pub get
flutter test
flutter build apk --release --target-platform android-arm64
adb install -r build/app/outputs/flutter-apk/app-release.apk
```

İlk kurulumdan önce telefondaki v1'i kaldır. İmza farklıysa `adb install` hata verir. Widget'ı da yeniden ekle.

## 6. Uygulama ayarları

1. Ayarlar → GitHub kullanıcı adı, `techglance-feed`, telefon token'ı.
2. Zar düğmesiyle konu üret → **Kaydet ve test et** → "Bağlantı çalışıyor" görmelisin.
3. Aynı konuyu `FCM_TOPIC` secret'ına yaz.

## 7. MIUI ayarları

Bunlar yapılmazsa uygulama kapalıyken bildirimler gelmeyebilir. Üçü de Ayarlar ekranından açılabilir.

- **Otomatik başlatma:** açık.
- **Pil tasarrufu:** "Kısıtlama yok".
- **Bildirimler:** açık. "Çok önemli gelişme" kanalında kilit ekranı ve kayan bildirim izinleri de açık olmalı.
- Son uygulamalar ekranında TechGlance kartını aşağı çekip **kilitle**. Böylece MIUI temizlik yaparken uygulamayı kapatmaz.

## 8. Doğrulama

- Actions → run → `regular` çalıştır. 1–2 dakika içinde telefonda Sistem durumu → "Son push: sync" görünmeli. Widget kendiliğinden yenilenmeli.
- Actions → run → `briefing` çalıştır. Brifing sekmesine iki haber eklenmeli (bildirim gelmez).
- Chrome'da bir makaleyi paylaş → TechGlance ile özetle. Yaklaşık 1 dakika içinde "Özet hazır" bildirimi gelmeli.

## APK'yı GitHub'da derlemek

`mobile/` altında bir değişiklik `main` ya da `v2` dalına gönderilince `apk.yml` çalışır ve APK'yı Releases sayfasına koyar.
TechGlance reposunda iki secret gerekir:

- `KEYSTORE_BASE64`: `base64 -w0 ~/.android/debug.keystore` çıktısı. Aynı anahtar kullanıldığı için yeni sürüm eskisinin üzerine kurulur.
- `GOOGLE_SERVICES_JSON`: `google-services.json` dosyasının tamamı.
