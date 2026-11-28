# Mizan — Tasarım Sistemi (Warm Minimalist / Sıcak Minimalist)

> **Platform:** Android — Kotlin + Jetpack Compose (Material 3)  
> **Tema Felsefesi:** Sıcak Minimalizm (*Warm Minimalism*) — sakin, yargılamayan, nefes alan boşluklara sahip, kağıt/taş sıcaklığında yüzeyler, adaçayı yeşili vurgu ve yüksek okunabilirlikli tabular sayılar.  
> **Dil:** Doğal, yalın Türkçe (tüm kullanıcı metinleri).

---

## 1. Renk Sistemi (Color Palette & Material 3 ColorScheme)

Mizan, soğuk beyaz (`#FFFFFF`) ve keskin siyah (`#000000`) yerine gözü yormayan **sıcak fildişi / krem** (Light) ve **yumuşak espresso-arduvaz** (Dark) yüzeyler kullanır. Kart ayrımı ağır gölgeler yerine **ton farkı + 1dp ince sıcak taş kenarlık (`outlineVariant`)** ile sağlanır.

### 1.1. Material 3 Temel Renk Rolleri

| Compose `ColorScheme` Rolü | Light Hex | Light Compose Literal | Dark Hex | Dark Compose Literal | Kullanım Alanı |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `background` | `#FAF8F5` | `Color(0xFFFAF8F5)` | `#141715` | `Color(0xFF141715)` | Ana ekran zemini |
| `onBackground` | `#1F2421` | `Color(0xFF1F2421)` | `#F2EFEA` | `Color(0xFFF2EFEA)` | Zemin üstü ana metin |
| `surface` | `#FAF8F5` | `Color(0xFFFAF8F5)` | `#141715` | `Color(0xFF141715)` | Scaffold, TopAppBar varsayılan zemin |
| `onSurface` | `#1F2421` | `Color(0xFF1F2421)` | `#F2EFEA` | `Color(0xFFF2EFEA)` | Kart içi başlık, sayı ve ana metin |
| `onSurfaceVariant` | `#5A635D` | `Color(0xFF5A635D)` | `#A8B0AA` | `Color(0xFFA8B0AA)` | Alt başlık, porsiyon, tarih, ikincil etiket |
| `surfaceContainerLowest` | `#FFFFFF` | `Color(0xFFFFFFFF)` | `#0F1210` | `Color(0xFF0F1210)` | Öne çıkan Hero kart & ana yemek kartları (Light) |
| `surfaceContainerLow` | `#F6F3EE` | `Color(0xFFF6F3EE)` | `#1C211E` | `Color(0xFF1C211E)` | Yemek kartları (Dark), alt bölümler, açık bileşik yemek iç alanı |
| `surfaceContainer` | `#F0ECE4` | `Color(0xFFF0ECE4)` | `#232925` | `Color(0xFF232925)` | Bottom Sheet zemini, giriş alanları, pasif çipler |
| `surfaceContainerHigh` | `#E8E3D9` | `Color(0xFFE8E3D9)` | `#2C332E` | `Color(0xFF2C332E)` | Seçili gün şeridi kapsayıcısı, ikincil butonlar |
| `surfaceContainerHighest` | `#DFD9CD` | `Color(0xFFDFD9CD)` | `#363E38` | `Color(0xFF363E38)` | Progress bar pasif rayı (`track`), basılı durumlar |
| `primary` | `#4F6F52` | `Color(0xFF4F6F52)` | `#8FB596` | `Color(0xFF8FB596)` | Ana CTA butonları, aktif sekmeler, FAB, seçili durum |
| `onPrimary` | `#FFFFFF` | `Color(0xFFFFFFFF)` | `#132617` | `Color(0xFF132617)` | Primary üstü metin ve ikon |
| `primaryContainer` | `#DDE7DD` | `Color(0xFFDDE7DD)` | `#293D2D` | `Color(0xFF293D2D)` | Aktif çip, seçili öğün sekmesi, ikon rozet zemini |
| `onPrimaryContainer` | `#1D3320` | `Color(0xFF1D3320)` | `#D4E8D6` | `Color(0xFFD4E8D6)` | PrimaryContainer üstü metin ve ikon |
| `secondary` | `#7A6351` | `Color(0xFF7A6351)` | `#C7AD95` | `Color(0xFFC7AD95)` | İkincil vurgular, tarif rozetleri |
| `onSecondary` | `#FFFFFF` | `Color(0xFFFFFFFF)` | `#2D2116` | `Color(0xFF2D2116)` | Secondary üstü metin |
| `secondaryContainer` | `#EFE6DD` | `Color(0xFFEFE6DD)` | `#3D3127` | `Color(0xFF3D3127)` | Kayıtlı tarif etiketi, bilgi kutusu zemini |
| `onSecondaryContainer` | `#2E2218` | `Color(0xFF2E2218)` | `#EFE3D7` | `Color(0xFFEFE3D7)` | SecondaryContainer üstü metin |
| `tertiary` | `#9E7B42` | `Color(0xFF9E7B42)` | `#D9B77B` | `Color(0xFFD9B77B)` | Mikro besin vurgusu, ipucu simgeleri |
| `onTertiary` | `#FFFFFF` | `Color(0xFFFFFFFF)` | `#30220A` | `Color(0xFF30220A)` | Tertiary üstü metin |
| `tertiaryContainer` | `#F4EAD6` | `Color(0xFFF4EAD6)` | `#42341C` | `Color(0xFF42341C)` | Öneri çipleri, yapay zeka/hızlı ayrıştırma rozeti |
| `onTertiaryContainer` | `#33250B` | `Color(0xFF33250B)` | `#F5E6CA` | `Color(0xFFF5E6CA)` | TertiaryContainer üstü metin |
| `outline` | `#C9C2B6` | `Color(0xFFC9C2B6)` | `#525B55` | `Color(0xFF525B55)` | Odaklanmamış `OutlinedTextField`, belirgin kenarlık |
| `outlineVariant` | `#E5DFD5` | `Color(0xFFE5DFD5)` | `#2E3530` | `Color(0xFF2E3530)` | **Standart 1dp kart kenarlığı ve liste ayırıcıları** |
| `error` | `#BA4D43` | `Color(0xFFBA4D43)` | `#E58A80` | `Color(0xFFE58A80)` | Doğrulama hatası, silme eylemi |
| `onError` | `#FFFFFF` | `Color(0xFFFFFFFF)` | `#471410` | `Color(0xFF471410)` | Error üstü metin |
| `errorContainer` | `#F9E4E1` | `Color(0xFFF9E4E1)` | `#4D2420` | `Color(0xFF4D2420)` | Hata banner zemini |
| `onErrorContainer` | `#4A1713` | `Color(0xFF4A1713)` | `#FCE4E1` | `Color(0xFFFCE4E1)` | ErrorContainer üstü metin |

> **Kontrast Notu (WCAG AA):** `onBackground` / `background` oranı Light'ta **14.7:1**, Dark'ta **15.8:1**; `onSurfaceVariant` / kart zemini oranı Light'ta **6.1:1**, Dark'ta **7.5:1**; `primary` / kart zemini Light'ta **5.7:1**, Dark'ta **7.6:1** olarak doğrulanmıştır.

---

### 1.2. Kalori Işığı (Calorie Light) Semantik Renk Tokenları

`CompositionLocal` (`LocalMizanColors`) ile tema ağacına enjekte edilmelidir. Her durum için çekirdek küre (`orbCore`), halka parlaması (`orbGlow`), bar dolgusu (`barFill`), rozet zemini (`badgeBg`) ve rozet metni (`badgeText`) tanımlıdır.

| Durum (`CalorieLightStatus`) | Kural / Eşik (`ratio = consumed / target`) | Light Tokenları | Dark Tokenları | Kısa Rozet Etiketi |
| :--- | :--- | :--- | :--- | :--- |
| **`IDEAL_DEFICIT`** *(Yeşil / Sage Emerald)* | `0.60f <= ratio <= 0.90f` | `orbCore`: `#3E8E63`<br>`orbGlow`: `#3E8E63` (α 0.24→0)<br>`barFill`: `#4A8B66`<br>`badgeBg`: `#E3F1E8`<br>`badgeText`: `#1E5638` | `orbCore`: `#6CC292`<br>`orbGlow`: `#6CC292` (α 0.30→0)<br>`barFill`: `#6CC292`<br>`badgeBg`: `#1E3829`<br>`badgeText`: `#A8E2C0` | `İdeal Açıkta` |
| **`NEAR_TARGET`** *(Kehribar / Warm Amber)* | `0.90f < ratio <= 1.00f` | `orbCore`: `#D48A29`<br>`orbGlow`: `#D48A29` (α 0.24→0)<br>`barFill`: `#D48A29`<br>`badgeBg`: `#FBF0DC`<br>`badgeText`: `#7A4B0C` | `orbCore`: `#E8B15C`<br>`orbGlow`: `#E8B15C` (α 0.30→0)<br>`barFill`: `#E8B15C`<br>`badgeBg`: `#3B2E1A`<br>`badgeText`: `#F6D59E` | `Hedefe Yakın` *(veya `Tam Hedefte` eğer `ratio == 1f`)* |
| **`OVER_TARGET`** *(Mercan / Soft Terracotta Coral)* | `ratio > 1.00f` | `orbCore`: `#C85A4A`<br>`orbGlow`: `#C85A4A` (α 0.26→0)<br>`barFill`: `#C85A4A`<br>`badgeBg`: `#FAE6E3`<br>`badgeText`: `#7D271C` | `orbCore`: `#E68475`<br>`orbGlow`: `#E68475` (α 0.32→0)<br>`barFill`: `#E68475`<br>`badgeBg`: `#42221E`<br>`badgeText`: `#F8BCB2` | `Hedef Aşıldı` |
| **`UNDER_MINIMUM`** *(Sakin Mavi / Slate Sky)* | `ratio < 0.60f` *(gün başı veya düşük alım)* | `orbCore`: `#527FA3`<br>`orbGlow`: `#527FA3` (α 0.22→0)<br>`barFill`: `#5C8AB0`<br>`badgeBg`: `#E5EFF7`<br>`badgeText`: `#254B6B` | `orbCore`: `#7CAED6`<br>`orbGlow`: `#7CAED6` (α 0.28→0)<br>`barFill`: `#7CAED6`<br>`badgeBg`: `#1E3140`<br>`badgeText`: `#B4D5F0` | `Düşük Alım` *(eğer `consumed == 0`: `Yeni Gün`)* |

> **Tasarım Notu:** `OVER_TARGET` durumu agresif neon kırmızı yerine **yumuşak mercan/terakota (`#C85A4A`)** kullanır; kullanıcıyı suçlamadan sakin ve net bir görsel geri bildirim verir.

---

### 1.3. Makro Besin Renk Tokenları (Makro Hapları & Mini Çubuklar)

| Makro | Kısaltma | Light (`accent` / `container` / `onContainer`) | Dark (`accent` / `container` / `onContainer`) |
| :--- | :--- | :--- | :--- |
| **Protein** | `P` | `#3F7A5E` / `#E3EFE8` / `#1E4734` | `#7AC29E` / `#21382C` / `#B5E4CC` |
| **Karbonhidrat** | `K` | `#B87D32` / `#F7ECDC` / `#633F10` | `#E0AE6A` / `#3A2E1E` / `#F4D5A9` |
| **Yağ** | `Y` | `#B56254` / `#F6E6E3` / `#662B22` | `#DF9184` / `#3B2522` / `#F5C3BA` |

### 1.4. Mikro Besin İlerleme Renkleri (8 Temel Mikro Besin)

- **Normal / Hedefe İlerleyen (Lif, Kalsiyum, Demir, C, D, B12):** `primary` (`#4F6F52` Light / `#8FB596` Dark), %100'e ulaşınca `IDEAL_DEFICIT.barFill`.
- **Üst Sınır Takibi Olanlar (Şeker, Sodyum):**
  - `%0 – %80`: `onSurfaceVariant` / `primary` yumuşak ton
  - `%81 – %100`: `NEAR_TARGET.barFill` (`#D48A29` / `#E8B15C`)
  - `> %100`: `OVER_TARGET.barFill` (`#C85A4A` / `#E68475`)

---

## 2. Tipografi Sistemi (Compose `Typography`)

### 2.1. Yazı Tipi Ailesi
- **Önerilen Font:** `Plus Jakarta Sans` (Google Fonts / `res/font/` — Türkçe karakterler `ğ, ü, ş, ı, İ, ö, ç` tam destekli, geometrik-sıcak karakterli).
- **Yedek (Fallback):** `FontFamily.SansSerif` (Android Roboto / sistem sans-serif).
- **Tabular Rakam Kuralı (`tnum`):** Tüm kalori sayaçları, makro gramajları, BMR/TDEE önizlemesi ve mikro besin değerleri animasyon sırasında yatay kayma (*jitter*) olmaması için mutlaka `fontFeatureSettings = "tnum"` kullanır.

### 2.2. Tipografi Ölçeği

| Rol | Compose `TextStyle` | Boyut (`sp`) | Satır Yüksekliği (`sp`) | Ağırlık (`FontWeight`) | Harf Aralığı (`sp`) | `tnum` | Kullanım Örneği |
| :--- | :--- | :---: | :---: | :--- | :---: | :---: | :--- |
| **Hero Kalori** | `displayMedium` | `36.sp` | `42.sp` | `Bold (700)` | `-0.5.sp` | **Evet** | `1.380` (Hero tüketilen kcal) |
| **BMR / Hedef Sayı** | `headlineLarge` | `28.sp` | `34.sp` | `SemiBold (600)` | `-0.3.sp` | **Evet** | `1.800 kcal` (Onboarding önizleme) |
| **Ekran Başlığı** | `headlineSmall` | `22.sp` | `28.sp` | `SemiBold (600)` | `-0.2.sp` | Hayır | `Mizan`, `Mikro Besinler` |
| **Bölüm Başlığı** | `titleMedium` | `16.sp` | `22.sp` | `SemiBold (600)` | `0.sp` | Hayır | `Sabah`, `Sucuklu Yumurta` |
| **Kart Alt Başlığı** | `titleSmall` | `14.sp` | `20.sp` | `Medium (500)` | `0.sp` | Evet | `Beyaz Peynir`, `485 kcal` |
| **Ana Gövde** | `bodyMedium` | `14.sp` | `20.sp` | `Normal (400)` | `0.1.sp` | Hayır | `420 kcal açığın kaldı`, açıklama metinleri |
| **İkincil / Malzeme** | `bodySmall` | `12.sp` | `16.sp` | `Normal (400)` | `0.2.sp` | Evet | `2 adet Yumurta • 148 kcal`, `40 g` |
| **Buton / Sekme** | `labelLarge` | `14.sp` | `20.sp` | `SemiBold (600)` | `0.1.sp` | Hayır | `Analiz Et`, `Günlüğe Ekle` |
| **Rozet / Makro Hapı** | `labelMedium` | `12.sp` | `16.sp` | `Medium (500)` | `0.2.sp` | **Evet** | `P 24g`, `3 malzeme`, `İdeal Açıkta` |
| **Mikro Etiket** | `labelSmall` | `11.sp` | `14.sp` | `Medium (500)` | `0.3.sp` | **Evet** | `Pzt`, `12/28 g`, `%65` |

---

## 3. Şekil, Yükselti ve Boşluk Sistemi (Shape, Elevation & Spacing)

### 3.1. Köşe Yuvarlaklıkları (`Shapes`)

| Token | Değer (`dp`) | Compose Shape | Kullanım |
| :--- | :---: | :--- | :--- |
| `shapeHeroCard` | `24.dp` | `RoundedCornerShape(24.dp)` | Kalori Işığı Hero Kartı, Onboarding Önizleme Kartı |
| `shapeCard` | `18.dp` | `RoundedCornerShape(18.dp)` | Bileşik Yemek Kartı, Tekil Besin Kartı, Mikro Besin Kartı |
| `shapeBottomSheet` | `28.dp` (üst) | `RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)` | ModalBottomSheet (Hibrit Ekleme, Besin Detay) |
| `shapeInput` | `14.dp` | `RoundedCornerShape(14.dp)` | Metin alanları, doğal dil giriş kutusu, nested malzeme kutusu |
| `shapeThumbnail` | `12.dp` | `RoundedCornerShape(12.dp)` | 40dp özel yemek ikonu kapsayıcısı |
| `shapeButton` | `14.dp` | `RoundedCornerShape(14.dp)` | Ana CTA butonları (height `52.dp`), FAB (`16.dp`) |
| `shapeChip` | `100.dp` (`CircleShape`) | `CircleShape` | Makro hapları, Kalori Işığı durum rozeti, örnek metin çipleri |
| `shapeProgressBar` | `100.dp` (`CircleShape`) | `CircleShape` | Kalori hedef çubuğu (`10.dp` yükseklik), makro mini çubukları (`5.dp`) |

### 3.2. Yükselti & Kenarlık Kuralları (Warm Minimalist Flat-Layered Approach)

Ağır gölgeler kullanılmaz. Hiyerarşi **yüzey rengi + ince kenarlık** ile kurulur:

| Bileşen | `tonalElevation` | `shadowElevation` | `BorderStroke` | Kart Zemin Rengi (Light / Dark) |
| :--- | :---: | :---: | :--- | :--- |
| **Hero Kart (Kalori Işığı)** | `0.dp` | `1.dp` (Light) / `0.dp` (Dark) | `1.dp`, `outlineVariant` | `surfaceContainerLowest` (`#FFFFFF`) / `surfaceContainerLow` (`#1C211E`) |
| **Yemek Kartları (Bileşik & Tekil)** | `0.dp` | `0.dp` | `1.dp`, `outlineVariant` | `surfaceContainerLowest` (`#FFFFFF`) / `surfaceContainerLow` (`#1C211E`) |
| **Açılan Malzeme Alt Alanı** | `0.dp` | `0.dp` | Üst ayırıcı `1.dp`, `outlineVariant` | `surfaceContainerLow` (`#F6F3EE`) / `surfaceContainer` (`#232925`) |
| **Bottom Sheet** | `0.dp` | `6.dp` | Yok | `background` (`#FAF8F5`) / `surfaceContainer` (`#232925`) |
| **FAB (`+ Öğün Ekle`)** | `0.dp` | `3.dp` | Yok | `primary` (`#4F6F52` / `#8FB596`) |

### 3.3. Boşluk Ölçeği (4dp Grid)

| Token | Değer | Kullanım |
| :--- | :---: | :--- |
| `spaceXXS` | `4.dp` | Makro hapları arası, başlık-altbaşlık dikey mesafe |
| `spaceXS` | `8.dp` | Kart içi ikincil boşluklar, ikon-metin arası |
| `spaceSM` | `12.dp` | Yemek kartları arası dikey boşluk, küçük padding |
| `spaceMD` | `16.dp` | **Standart ekran yatay kenar boşluğu (`horizontal = 16.dp`)**, standart kart iç boşluğu |
| `spaceLG` | `20.dp` | Hero kart iç boşluğu (`padding = 20.dp`), öğün bölümleri arası mesafe |
| `spaceXL` | `24.dp` | Büyük bölüm ayrımları, BottomSheet başlık altı |
| `spaceXXL` | `32.dp` | Onboarding adımları arası, liste alt boşluğu (FAB için ek `88.dp` bottom padding) |

---

## 4. Hareket ve Etkileşim Kuralları (Motion & Micro-Interactions)

Mizan'da animasyonlar **sakin, akışkan ve organik** olmalıdır; sert zıplama (*bouncy overshoot*) kullanılmaz (`Spring.DampingRatioNoBouncy`).

### 4.1. Kalori Işığı Ortam Nefes Animasyonu (Ambient Orb Breathing)
- **Kompozisyon:** `Box(44.dp)` içinde iki katmanlı `Canvas`:
  1. Dış halka (`RadialGradient`): `orbGlow` rengi (merkezde Light `0.26f`, Dark `0.34f` alfa -> kenarda `0f`).
  2. İç çekirdek küre (`14.dp` çap): `orbCore` rengi + merkezinde `4.dp` yumuşak parlaklık (`Color.White.copy(alpha = 0.35f)`).
- **Animasyon (`rememberInfiniteTransition`):**
  - Dış hale ölçeği: `0.90f` ↔ `1.12f`
  - Dış hale alfası: `0.75f` ↔ `1.0f`
  - Süre: `2800 ms`, `RepeatMode.Reverse`, `FastOutSlowInEasing`
  - Renk geçişi (durum değiştiğinde): `animateColorAsState(tween(500, easing = FastOutSlowInEasing))`
- **Erişilebilirlik:** Sistem `Reduce Motion` / animasyon ölçeği 0 ise sabit hale gösterilir.

### 4.2. Hedef Çubuğu & Sayaç Animasyonu
- **Progress Bar Dolumu:** `animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing))`
- **Aşım Durumu (`ratio > 1.0f`):** Çubuk %100'de sabitlenir, rengi yumuşakça `OVER_TARGET.barFill` rengine döner ve sağ uçta `2.dp` hedef işaret çentiği (`targetMarker`) belirerek ne kadar aşıldığını görselleştirir.
- **Kalori Sayacı:** `animateIntAsState(targetValue = consumedKcal, animationSpec = tween(450))` + `tnum` font özelliği.

### 4.3. Bileşik Yemek Kartı Genişleme (Composite Dish Accordion)
- **Kapsayıcı:** `Modifier.animateContentSize(animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow))`
- **İçerik:** `AnimatedVisibility(visible = expanded, enter = expandVertically(tween(240)) + fadeIn(tween(200)), exit = shrinkVertically(tween(200)) + fadeOut(tween(150)))`
- **Chevron İkonu:** `animateFloatAsState(if (expanded) 180f else 0f, tween(240))` ile `Icons.Rounded.KeyboardArrowDown` döndürülür.
- **Dokunsal Geri Bildirim (Haptics):** Genişletme, öğün ekleme ve hedef değişikliğinde hafif `HapticFeedbackType.TextHandleMove` / `LongPress` (aşırıya kaçmadan).

### 4.4. Liste & Sheet Geçişleri
- Yeni eklenen yemek kartları `LazyColumn` içinde `Modifier.animateItem()` ile yumuşakça yerleşir.
- Tekil besin kartına dokunulduğunda açılan mikro besin detay ekranı standart Material 3 `ModalBottomSheet` (`skipPartiallyExpanded = false`) kullanır.

---

## 5. Compose Theme Yapısı Önerisi (`ui/theme/`)

`frontend-dev` için önerilen dosya organizasyonu:
- `Color.kt`: Yukarıdaki tüm Light, Dark, `CalorieLightPalette` ve `MacroPalette` sabitleri.
- `Type.kt`: `MizanTypography` + `TnumTextStyle` yardımcısı (`fontFeatureSettings = "tnum"`).
- `Shape.kt`: `MizanShapes`.
- `Theme.kt`: `MizanTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit)` — `LocalMizanColors` `CompositionLocalProvider` ile `MaterialTheme` sarar. *(Not: Warm Minimalist tutarlılığı için Android 12+ `dynamicColor` varsayılan olarak `false` olmalıdır.)*
