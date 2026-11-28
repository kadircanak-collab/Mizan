# Mizan — Android Uygulaması (Kotlin + Jetpack Compose / Material 3)

**Mizan**, Warm Minimalist (*Sıcak Minimalist*) tasarım diliyle geliştirilmiş, dinamik **Kalori Işığı**, **genişleyebilir bileşik yemek kartları**, **hibrit doğal dil & manuel öğün girişi** ve **8 temel mikro besin takibi** sunan native Android uygulamasıdır.

---

## Mimari & Klasör Yapısı (`com.mizan.app`)

- `domain/`
  - `model/MizanModels.kt` — Tüm domain modelleri (`UserProfile`, `MetabolismMetrics`, `NutritionTotals`, `CalorieStatus`, `MealEntry`, `DailyDashboard`, `HistorySummary`, `SavedMealTemplate` vb.)
  - `calculator/MetabolismCalculator.kt` — Backend ile %100 uyumlu saf Kotlin Mifflin-St Jeor BMR/TDEE/güvenli alt sınır, Kalori Işığı durum hesaplayıcı ve besin ölçekleyici.
  - `util/TurkishFormatter.kt` — Türkçe binlik ayırıcı (`1.380`), ondalık (`12,6`), Kalori Işığı metinleri (`"420 kcal açığın kaldı"` / `"180 kcal fazla tükettin"`), tarih ve Türkçe-ASCII arama katlama yardımcıları.
- `data/`
  - `remote/` — `MizanApiService.kt`, `MizanDtos.kt` (`docs/api-contract.md` ile birebir snake_case eşleşme), dinamik Base URL destekli `ApiClient.kt`.
  - `local/` — `PreferencesManager.kt` & zengin Türk besin kataloğu + çevrimdışı NLP ayrıştırıcı içeren `OfflineMizanStore.kt`.
  - `repository/MizanRepository.kt` — Canlı FastAPI sunucusunu önceliklendiren, sunucu erişilemezse sorunsuz şekilde yerel çevrimdışı moda geçen tek doğruluk kaynağı.
- `ui/`
  - `theme/` — `Color.kt` (Light/Dark Material 3 + `LocalMizanColors`), `Type.kt` (`tnum` tabular rakamlar), `Shape.kt`, `Theme.kt`.
  - `components/` — `FoodIconResolver.kt` (8 özel drawable + Material Rounded yedekleri), `CalorieLightHeroCard.kt`, `WeeklyDateStrip.kt`, `CompositeDishCard.kt`, `SimpleFoodCard.kt` + `SimpleFoodDetailSheet`.
  - `screens/`
    - `onboarding/` — `ProfileScreen.kt` & `ProfileViewModel.kt` (Canlı BMR/TDEE/Hedef önizleme, güvenlik uyarısı, API URL yapılandırması)
    - `dashboard/` — `DashboardScreen.kt` & `DashboardViewModel.kt`
    - `addmeal/` — `AddMealBottomSheet.kt` & `AddMealViewModel.kt` (`Hızlı Yaz`, `Manuel Ekle`, `Tariflerim`)
    - `history/` — `MicroHistoryScreen.kt` & `MicroHistoryViewModel.kt` (7 günlük Kalori Işığı çubuk grafiği + 8 temel mikro besin)
  - `navigation/MizanNavHost.kt`

---

## Android Studio'da Çalıştırma

### 1. Gereksinimler
- **Android Studio Ladybug (2024.2+)** veya üzeri
- **JDK 17** (Android Studio ile birlikte gelir)
- **Android SDK 35** (Compile/Target SDK 35, Min SDK 26)

### 2. Projeyi Açma & Derleme
1. Android Studio'yu açın ve **Open** seçeneğiyle `mizan/android/` klasörünü seçin.
2. Gradle senkronizasyonunun tamamlanmasını bekleyin.
3. (İsteğe bağlı) `mizan/backend/` içindeki FastAPI sunucusunu başlatın (`./run.ps1` veya `uvicorn app.main:app --host 0.0.0.0 --port 8000`).
   - *Not: Backend çalışmıyor olsa bile Mizan otomatik olarak **Çevrimdışı Mod** ile 23+ hazır Türk besini ve doğal dil ayrıştırıcısıyla çalışmaya devam eder.*

### 3. Emülatör vs Fiziksel Telefon Bağlantısı
- **Android Emülatör:** Varsayılan sunucu adresi `http://10.0.2.2:8000/` olarak ayarlıdır — ek ayar gerekmez.
- **Fiziksel Android Telefon (Aynı Wi-Fi Ağı):**
  1. Backend'i bilgisayarınızda `--host 0.0.0.0 --port 8000` ile başlatın.
  2. Uygulamada **Profil & Hedefler** ekranındaki **"Sunucu Bağlantısı (API URL)"** bölümünü açın.
  3. Bilgisayarınızın yerel IP adresini girin (ör. `http://192.168.1.42:8000/`) ve **"Test Et"** butonuna dokunun.

### 4. Birim Testleri Çalıştırma
```bash
./gradlew testDebugUnitTest
```
