# Mizan — Türkçe Diyet, Beslenme ve Kalori Açığı Uygulaması

**Mizan**, sade ve şık (**Sıcak Minimalist**) arayüzüyle günlük beslenmeni, bileşik yemeklerinin iç malzemelerini (makro + 8 temel mikro besin), bazal metabolizma hızını (BMR), TDEE değerini ve kalori açığını takip eden **bağımsız Android (Kotlin + Jetpack Compose + Material 3)** uygulamasıdır. İsteğe bağlı olarak Python FastAPI + Web arayüzü de içerir.

## Öne Çıkan Özellikler
- **Bileşik Yemek & Tekil Besin Ayrımı:** *Sucuklu Yumurta*, *Etli Kuru Fasulye* gibi yemekleri iç malzemelerine göre makro + 8 mikro besinle (Lif, Şeker, Sodyum, Kalsiyum, Demir, C/D/B12 Vitamini) açılır kartlarda gösterir; peynir, zeytin gibi tekil besinleri özel illüstrasyon ikonlarıyla listeler.
- **Akışkan Açılır–Kapanır Öğün Kartları:** *Sabah, Öğle, Akşam, Ara Öğün* kartları kapalıyken tek kartta toplam kalori + makro/mikro özeti gösterir, dokununca tüm öğün detayları akışkan yay animasyonuyla açılır.
- **Kalori Işığı & BMR/TDEE Motoru:** Mifflin-St Jeor formülü, 5 aktivite seviyesi, kişiselleştirilebilir kalori açığı ve güvenli alt sınır koruması.
- **Cihaz İçi Türk Mutfağı Tarif Kataloğu + Doğrudan Gemini AI:** 35+ hazır Türk ev yemeği (tabak/kepçe/kase desteği) + telefon üzerinden doğrudan Gemini API tahmini ve yerel önbellek.
- **Resmi Gemini Uygulamasından İçe Aktarma (`mizan_import_v1`):** İzlenen klasör tarama (SAF), **Paylaş → Mizan**, `.json` dosya açma ve otomatik pano algılama (önizleme onay ekranlı).
- **Uygulama İçi Otomatik Güncelleme (GitHub Releases):** Yeni bir sürüm yayınlandığında uygulama içinden tek dokunuşla indirip kurma.

## Kurulum
En güncel imzalı APK dosyasını [Releases](https://github.com/kadircanak-collab/Mizan/releases/latest) sayfasından indirebilirsin. İlk kurulumdan sonra sonraki tüm güncellemeleri doğrudan **Mizan → Profil → Uygulama Güncellemesi** bölümünden (veya açılıştaki güncelleme uyarısından) alabilirsin.
