# TechGlance v2

Kişisel kullanım için yazılmış bir Android teknoloji haberleri uygulaması ve widget'ı. Haberler Türkçe özetlenir.

- **Sunucu:** ayrı, private `techglance-feed` reposu (GitHub Actions + Gemini). Kaynakları çeker, özetler, önem puanı verir ve günde iki brifing hazırlar.
- **Telefon:** yapay zekâ çalıştırmaz, API anahtarı tutmaz. Push gelince hazır JSON'u indirir. Böylece pil tüketimi en düşük düzeyde kalır.

| Özellik | Nasıl çalışır |
|---|---|
| Akış | Son 72 saatin haberleri; "Önemli" ya da "En yeni" sıralaması, kategori ve okunmamış filtresi |
| Widget | Uygulamadaki "Önemli" sırasıyla ilk 20 haber. Yenile düğmesi gerekirse sunucuyu da çalıştırır |
| Brifing | 10:00 ve 22:00'de günün en önemli 2 gelişmesi sessizce Brifing sekmesine eklenir |
| Beğeni | 👍 / 👎 ile telefon hangi konuları sevdiğini öğrenir; akış ve widget sırası buna göre değişir |
| Haftanın özeti | Pazar sabahı haftanın en önemli 5 olayı Brifing sekmesine eklenir |
| Bildirim | Yalnızca çok önemli olaylarda; günde en çok 1, olağanüstü bir olayda 2. Gece sessiz |
| Link özetle | Herhangi bir uygulamadan "Paylaş → TechGlance ile özetle"; sonuç yaklaşık 1 dakikada bildirim olarak gelir |
| Derin özet | Ayrıntısı olmayan bir habere 3 maddelik açıklama ister |
| Sonra oku | Habere uzun basarak ya da bildirimdeki düğmeyle kaydedilir |
| Geçmiş | 30 günlük arşivde Türkçe karakterden bağımsız arama |
| Sistem durumu | Push, izinler, pil kısıtı, kota ve kaynak sağlığı tek ekranda |

Kurulum adımları için [KURULUM.md](KURULUM.md) dosyasına bak. v1 (cihaz içinde Gemini kullanan sürüm) `v1` etiketinde duruyor.
