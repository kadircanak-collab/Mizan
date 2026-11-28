# Mizan — Ekran ve Bileşen Spesifikasyonları

> **Tasarım Token Referansı:** Tüm renk, tipografi, köşe yuvarlaklığı ve animasyon değerleri [`design-system.md`](design-system.md) dosyasına referans verir.  
> **İkon Eşleştirmesi:** Tüm `icon_key` değerleri [`icon-mapping.md`](icon-mapping.md) dosyasına referans verir.

---

## Navigasyon Mimarisi Özeti

- **Başlangıç Akışı:** Kullanıcı profili boşsa -> **Ekran 1 (Onboarding / BMR Kurulumu)** -> kayıt sonrası **Ekran 2 (Ana Ekran — Günlük Takip)**.
- **Ana Ekran (Dashboard):** Tek odaklı, sakin ana ekran; alt navigasyon barı karmaşası yoktur.
  - Üst Sağ Profil İkonu -> **Ekran 1 (Profil & Hedef Düzenleme modu)**.
  - Hero Karttaki `"Mikro Besinler & 7 Günlük Özet"` satırı -> **Ekran 4 (Mikro Besin & Geçmiş Özeti)**.
  - FAB (`+ Öğün Ekle`) veya öğün başlığındaki `+ Ekle` -> **Ekran 3 (Hibrit Öğün Ekleme ModalBottomSheet / Tam Ekran Sheet)**.
  - Tekil Besin Kartına dokunma -> **Tekil Besin Detay Bottom Sheet**.

---

## Ekran 1: Onboarding & Profil / BMR Kurulumu

İki modda çalışır:
1. **İlk Kurulum (`isOnboarding = true`):** Geri tuşu yok, başlık `"Mizan'a Hoş Geldin"`, alt başlık `"Günlük kalori hedefini birlikte belirleyelim."`, ana CTA `"Başla"`.
2. **Profil Düzenleme (`isOnboarding = false`):** Üst barda geri ikonu + `"Profil ve Hedefler"`, ana CTA `"Değişiklikleri Kaydet"`.

### 1.1. Compose Yerleşim Hiyerarşisi

```text
Scaffold(
    topBar = TopAppBar (profil modunda geri butonu + başlık),
    bottomBar = Surface (sticky alt çubuk, 1dp üst outlineVariant, padding 16.dp) {
        Button("Başla" / "Değişiklikleri Kaydet", height = 52.dp, fillMaxWidth)
    }
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item { LiveTargetPreviewCard(...) }          // Canlı BMR / TDEE / Hedef Önizleme
        item { BiologicalSexSelector(...) }          // Biyolojik Cinsiyet (Kadın / Erkek)
        item { BodyMetricsRow(...) }                 // Yaş, Boy (cm), Kilo (kg)
        item { ActivityLevelSelector(...) }          // 5 Kademeli Aktivite Seçici
        item { CalorieDeficitSelector(...) }         // Hedef Kalori Açığı (Hazır + Slider)
        item { Spacer(height = 24.dp) }
    }
}
```

### 1.2. Bileşen Detayları

#### A. Canlı Hesaplama Önizleme Kartı (`LiveTargetPreviewCard`)
- **Kart Stili:** `shapeHeroCard` (`24.dp`), `surfaceContainerLowest` (Light) / `surfaceContainerLow` (Dark), `1.dp outlineVariant`.
- **İçerik:**
  - Üst küçük etiket: `"GÜNLÜK HEDEF KALORİ"` (`labelSmall`, `onSurfaceVariant`).
  - Büyük hedef değeri: `1.820 kcal` (`headlineLarge`, `tnum`, `primary`).
  - Altında 3 sütunlu ayırıcılı özet şeridi (`surfaceContainerLow` / `surfaceContainer`, `14.dp` radius, padding `12.dp`):
    1. **BMR (Bazal):** `1.540 kcal`
    2. **Günlük İhtiyaç (TDEE):** `2.320 kcal`
    3. **Seçilen Açık:** `-500 kcal`
  - Alt satır (önerilen makro dağılımı önizlemesi): `Protein 135g • Karb 180g • Yağ 60g` (`labelSmall`, `onSurfaceVariant`, `tnum`).
  - **Güvenlik Uyarısı (Koşullu):** Hesaplanan günlük hedef kadınlarda `< 1.200 kcal` veya erkeklerde `< 1.500 kcal` düşerse kartın altında yumuşak `NEAR_TARGET.badgeBg` uyarı şeridi çıkar: `"Sağlıklı minimum alımın altındasın; daha dengeli bir açık seçmeni öneririz."`

#### B. Biyolojik Cinsiyet (`BiologicalSexSelector`)
- Bölüm başlığı: `"Biyolojik Cinsiyet"` (`titleSmall`).
- 2 eşit genişlikli `SegmentedCard` (`Row`, `spacedBy(12.dp)`, yükseklik `52.dp`, `14.dp` radius):
  - `Kadın` | `Erkek`
  - Seçili: `primaryContainer` zemin, `1.5.dp primary` kenarlık, `onPrimaryContainer` metin.
  - Seçili değil: `surfaceContainerLowest` / `surfaceContainerLow`, `1.dp outlineVariant`.

#### C. Temel Ölçüler (`BodyMetricsRow`)
- 3 sütunlu `Row(spacedBy(10.dp))` — her biri `OutlinedTextField` (`14.dp` radius, `KeyboardType.Number`):
  1. **Yaş:** suffix `"yıl"`, aralık `15–99`, örnek `28`
  2. **Boy:** suffix `"cm"`, aralık `120–230`, örnek `175`
  3. **Kilo:** suffix `"kg"`, aralık `35–250` (ondalık destekli `74.5`), örnek `74`

#### D. Günlük Aktivite Seviyesi (`ActivityLevelSelector`)
- Bölüm başlığı: `"Günlük Aktivite Seviyesi"` (`titleSmall`).
- 5 kademeli dikey tek-seçimli kart listesi (`spacedBy(8.dp)`), her satır `14.dp` radius, padding `horizontal = 14.dp, vertical = 12.dp`, sağda radyo göstergesi:
  1. **Hareketsiz** (`1.2x`) — *"Masa başı çalışma, düzenli egzersiz yok"*
  2. **Hafif Aktif** (`1.375x`) — *"Haftada 1–3 gün hafif yürüyüş veya egzersiz"*
  3. **Orta Aktif** (`1.55x`) — *"Haftada 3–5 gün düzenli orta tempolu spor"* *(Varsayılan önerilen)*
  4. **Çok Aktif** (`1.725x`) — *"Haftada 6–7 gün yoğun antrenman veya hareketli iş"*
  5. **Ekstra Aktif** (`1.9x`) — *"Günde çift antrenman veya yüksek fiziksel eforlu iş"*

#### E. Hedef Kalori Açığı (`CalorieDeficitSelector`)
- Bölüm başlığı: `"Hedef Kalori Açığı"` (`titleSmall`) + sağda seçili değer rozeti (`-500 kcal/gün`).
- Hazır çip sırası (`Row`, `spacedBy(8.dp)`):
  - `Koruma (0)`
  - `-300 kcal` *(Yavaş & Sürdürülebilir)*
  - `-500 kcal` *(Önerilen)*
  - `-700 kcal` *(Hızlı)*
- Özel ince ayar Slider + sayısal giriş:
  - `Slider(valueRange = 0f..1000f, steps = 19)` (`50 kcal` adımlarla `0` – `1000 kcal` açık) + yanında `OutlinedTextField` (opsiyonel doğrudan yazım).
  - Alt açıklama: `"Tahmini haftalık değişim: ~0,45 kg / hafta"` (`bodySmall`, `onSurfaceVariant`).

### 1.3. Ekran Durumları
- **Boş / Eksik Giriş:** Yaş, boy veya kilo geçersizse önizleme kartında `"— kcal"` gösterilir, CTA pasif olur, ilgili alanda Türkçe hata metni görünür (ör. `"Geçerli bir boy girin (120–230 cm)"`).
- **Kaydetme Yükleniyor:** CTA içinde `18.dp` `CircularProgressIndicator` (`onPrimary`).
- **Hata:** Snackbar — `"Profil kaydedilemedi. Lütfen tekrar dene."`

---

## Ekran 2: Ana Ekran — Günlük Takip (Dashboard)

### 2.1. Compose Yerleşim Hiyerarşisi

```text
Scaffold(
    topBar = DashboardTopBar(title = "Mizan", onCalendarClick, onProfileClick),
    floatingActionButton = ExtendedFloatingActionButton(
        text = "Öğün Ekle",
        icon = Icons.Rounded.Add,
        containerColor = primary,
        contentColor = onPrimary,
        shape = RoundedCornerShape(16.dp)
    )
) { innerPadding ->
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = innerPadding.calculateTopPadding() + 8.dp,
            bottom = innerPadding.calculateBottomPadding() + 96.dp // FAB boşluğu
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { WeeklyDateStrip(...) }             // Haftalık gün şeridi (Pzt–Paz)
        item { CalorieLightHeroCard(...) }        // Hero: Kalori Işığı + Bar + Makrolar + Mikro Link
        
        // 4 Öğün Bölümü: Sabah, Öğle, Akşam, Ara Öğün
        mealSlots.forEach { slot ->
            item(key = "header_${slot.id}") { MealSectionHeader(...) }
            if (slot.entries.isEmpty()) {
                item(key = "empty_${slot.id}") { EmptyMealSlotCard(...) }
            } else {
                items(slot.entries, key = { it.id }) { entry ->
                    when (entry) {
                        is CompositeDishEntry -> CompositeDishCard(...)
                        is SimpleFoodEntry -> SimpleFoodCard(...)
                    }
                }
            }
        }
    }
}
```

### 2.2. Üst Bar & Haftalık Tarih Şeridi (`WeeklyDateStrip`)
- **TopBar (`56.dp`):**
  - Sol: `"Mizan"` (`headlineSmall`, `SemiBold`) + yanında seçili ay/yıl küçük etiketi (`"Kasım 2026"`, `labelMedium`, `onSurfaceVariant`).
  - Sağ: Takvim ikonu (`Icons.Rounded.CalendarToday`, `DatePickerDialog` açar) + Profil avatarı/ikonu (`36.dp` daire, `surfaceContainerHigh`, `Icons.Rounded.PersonOutline`).
- **Haftalık Gün Şeridi:**
  - 7 eşit sütun (`Pzt`, `Sal`, `Çar`, `Per`, `Cum`, `Cmt`, `Paz`), sağ/sol kaydırma veya oklarla hafta değiştirme.
  - Her gün hücresi (`48.dp` genişlik, `64.dp` yükseklik, `14.dp` radius):
    - Gün kısaltması (`labelSmall`), gün sayısı (`titleSmall`, `tnum`), en altta `5.dp` Kalori Işığı renk noktası (o gün kayıt varsa ilgili durum rengi, yoksa transparan).
    - Seçili gün: `primary` zemin, `onPrimary` metin. Bugün (seçili değilse): `1.dp primary` kenarlık.

### 2.3. Hero Bileşeni: Kalori Işığı & Hedef Barı (`CalorieLightHeroCard`)

Mizan'ın imza bileşenidir. `shapeHeroCard` (`24.dp`), iç boşluk `20.dp`, `1.dp outlineVariant` kenarlık.

```text
Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    // 1. Üst Satır: Kalori Işığı Küresi + Durum Metni + Durum Rozeti
    Row(verticalAlignment = Alignment.CenterVertically) {
        CalorieLightOrb(status = state.status, size = 44.dp)   // Nefes alan radial hale + 14dp çekirdek
        Spacer(12.dp)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("1.380", style = displayMedium /* tnum */)
                Spacer(4.dp)
                Text("/ 1.800 kcal", style = bodyMedium /* onSurfaceVariant, tnum */)
            }
            Text(
                text = statusFeedbackText, // ör. "420 kcal açığın kaldı"
                style = bodyMedium.copy(fontWeight = Medium),
                color = state.statusColors.badgeText
            )
        }
        StatusBadgePill(text = statusBadgeLabel, colors = state.statusColors)
    }

    // 2. Dinamik Hedef İlerleme Çubuğu
    CalorieDeficitProgressBar(
        consumed = state.consumedKcal,
        target = state.targetKcal,
        fillColor = state.statusColors.barFill,
        trackColor = surfaceContainerHighest,
        height = 10.dp
    )

    // 3. 3 Sütunlu Kompakt Makro Satırı
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MacroCompactColumn("Protein", consumed = 92, target = 135, unit = "g", colors = MacroProtein)
        MacroCompactColumn("Karb", consumed = 148, target = 180, unit = "g", colors = MacroCarb)
        MacroCompactColumn("Yağ", consumed = 44, target = 60, unit = "g", colors = MacroFat)
    }

    HorizontalDivider(thickness = 1.dp, color = outlineVariant)

    // 4. Günlük 8 Mikro Besin Özeti Bağlantısı
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onOpenMicroSummary() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.AutoAwesome /* 16.dp, tertiary */)
        Spacer(8.dp)
        Text("Günlük 8 Mikro Besin Özeti", style = labelLarge, color = onSurface)
        Spacer(Modifier.weight(1f))
        Text("Lif %64 • Demir %55", style = labelSmall, color = onSurfaceVariant) // hızlı özet
        Spacer(4.dp)
        Icon(Icons.Rounded.ChevronRight /* 18.dp, onSurfaceVariant */)
    }
}
```

#### Kalori Işığı Türkçe Durum Mesajları (Deterministik Kurallar)
- `consumed == 0`: `"Güne başlamaya hazırsın • ${target} kcal hedefin"` (Rozet: `Yeni Gün`)
- `consumed < target` ve `status == UNDER_MINIMUM`: `"${remaining} kcal açığın kaldı • Düşük alım"` (Rozet: `Düşük Alım`)
- `consumed < target` ve `status == IDEAL_DEFICIT`: `"${remaining} kcal açığın kaldı"` (Rozet: `İdeal Açıkta`)
- `consumed < target` ve `status == NEAR_TARGET`: `"${remaining} kcal açığın kaldı • Hedefe çok yakınsın"` (Rozet: `Hedefe Yakın`)
- `consumed == target`: `"Hedefini tam tutturdun"` (Rozet: `Tam Hedefte`)
- `consumed > target` (`status == OVER_TARGET`): `"${excess} kcal fazla tükettin"` (Rozet: `Hedef Aşıldı`)

*(Not: Sayı formatlamada binlik ayırıcı Türkçe standardına uygun nokta ile yapılır: `1.380`, `1.800`.)*

---

### 2.4. Öğün Bölümleri (Sabah, Öğle, Akşam, Ara Öğün)

#### Öğün Bölüm Başlığı (`MealSectionHeader`)
- `Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically)`:
  - Sol: Öğün adı (`Sabah`, `Öğle`, `Akşam`, `Ara Öğün` — `titleMedium`) + toplam kalori (`485 kcal` — `labelMedium`, `onSurfaceVariant`, `tnum`).
  - Sağ: Kompakt `+ Ekle` butonu (`TextButton` veya `surfaceContainerHigh` küçük hap, `primary` metin, `32.dp` yükseklik).

#### Boş Öğün Satırı (`EmptyMealSlotCard`)
- Çok sakin, tek satırlık tıklanabilir kart (`height = 48.dp`, kesikli veya `1.dp outlineVariant` kenarlık, `surfaceContainerLow` zemin, `14.dp` radius):
  - Sol: `"Henüz kayıt yok"` (`bodySmall`, `onSurfaceVariant`)
  - Sağ: `"Ekle"` (`labelMedium`, `primary`)

---

### 2.5. Bileşik Yemek Kartı (`CompositeDishCard` — Genişleyebilir Akordeon)

Örnek: **Sucuklu Yumurta** (`2 adet Yumurta`, `50 g Sucuk`, `1 yk Zeytinyağı`).

#### Kapalı Durum (Collapsed — Varsayılan)
- **Kart:** `shapeCard` (`18.dp`), `1.dp outlineVariant`, `Modifier.animateContentSize()`.
- **Üst Satır (`padding = 14.dp`, tıklanabilir -> `expanded = !expanded`):**
  - **Sol:** `40.dp` yuvarlatılmış kare (`12.dp` radius, `primaryContainer.copy(alpha = 0.55f)` zemin) içinde yemek ikonu (`ic_food_egg` veya yemek kategorisi ikonu).
  - **Orta (`Modifier.weight(1f)`):**
    - Satır 1: Yemek adı (`"Sucuklu Yumurta"`, `titleSmall`, `SemiBold`, `maxLines = 1`, `Ellipsis`) + yanında küçük malzeme rozeti (`"3 malzeme"`, `surfaceContainer`, `labelSmall`, `padding = 6.dp x 2.dp`, `CircleShape`).
    - Satır 2 (`Spacer(6.dp)`): 3 kompakt makro hapı (`Row(spacedBy(6.dp))`):
      - `P 24g` (Protein renk tokenı)
      - `K 2g` (Karb renk tokenı)
      - `Y 31g` (Yağ renk tokenı)
  - **Sağ:**
    - Toplam kalori: `"385 kcal"` (`titleSmall`, `SemiBold`, `tnum`, `onSurface`).
    - Dönen chevron ikonu (`Icons.Rounded.KeyboardArrowDown`, `20.dp`, `onSurfaceVariant`, açıkken `180°`).

#### Açık Durum (Expanded — Akordeon İçeriği)
`AnimatedVisibility(visible = expanded)` altında, `1.dp outlineVariant` ayırıcı sonrası `surfaceContainerLow` (Light) / `surfaceContainer` (Dark) zemin üzerinde:

1. **Malzeme Listesi (`padding = 14.dp`, `spacedBy(10.dp)`):**
   Her malzeme için girintili satır (`padding(start = 8.dp)` + sol kenarda `2.dp` dikey `outlineVariant` kılavuz çizgisi):
   - **Satır 1:** `2 adet Yumurta` (`bodyMedium`, `Medium`) — Sağda: `148 kcal` (`bodySmall`, `SemiBold`, `tnum`).
   - **Satır 2:** `P 12,6g • K 1,1g • Y 10,0g` (`labelSmall`, `onSurfaceVariant`, `tnum`).
   - **Satır 3 (Mikro Besin Mini Satırı):** O malzemenin sıfırdan büyük öne çıkan mikro besinleri (yatay sarılan mini etiketler, ör. `Demir 1,8 mg • D Vit 2,0 mcg • B12 1,1 mcg • Sodyum 140 mg`) — malzemeye dokununca o malzemenin tam 8 mikro besin dökümü açılır/kapanır.
   *(Diğer örnek satırlar: `50 g Sucuk` — `165 kcal`, `P 11,0g • K 0,9g • Y 13,0g`, `Sodyum 680 mg • Demir 1,1 mg • B12 0,9 mcg`; `1 yk Zeytinyağı` — `119 kcal`, `P 0g • K 0g • Y 13,5g`).*
2. **Yemek Toplam 8 Mikro Besin Özeti Kutusu (`12.dp` radius, `surfaceContainerLowest` / `surfaceContainerLow`, `padding = 10.dp`):**
   - Başlık: `"Yemeğin Toplam Mikro Besinleri"` (`labelSmall`, `onSurfaceVariant`).
   - 2 sütun x 4 satır kompakt ızgara:
     - `Lif: 0,2 g` | `Şeker: 0,8 g`
     - `Sodyum: 820 mg` | `Kalsiyum: 68 mg`
     - `Demir: 2,9 mg` | `C Vit: 0 mg`
     - `D Vit: 2,0 mcg` | `B12 Vit: 2,0 mcg`
3. **Kart Alt Eylem Satırı (`Row`, sağa hizalı, `spacedBy(8.dp)`):**
   - `"Tarife Kaydet"` (henüz kayıtlı değilse, `Icons.Rounded.BookmarkBorder`, `labelMedium`, `primary`)
   - `"Düzenle"` (`Icons.Rounded.Edit`, `labelMedium`, `onSurfaceVariant`)
   - `"Sil"` (`Icons.Rounded.DeleteOutline`, `labelMedium`, `error`)

---

### 2.6. Tekil Besin Kartı (`SimpleFoodCard`)

Örnek: **Beyaz Peynir (40 g)**, **Siyah Zeytin (6 adet)**.

- **Kart:** `shapeCard` (`18.dp`), `1.dp outlineVariant`, `padding = 12.dp` (`horizontal = 14.dp, vertical = 12.dp`), tam satır tıklanabilir (`onClick -> openSimpleFoodDetailSheet(entry)`).
- **Tek Satır Düzen (`Row`, `verticalAlignment = Alignment.CenterVertically`):**
  - **Sol:** `40.dp` yuvarlatılmış kare (`12.dp` radius, `surfaceContainerLow` Light / `surfaceContainerHigh` Dark zemin) içinde özel besin ikonu (`ic_food_cheese`, `ic_food_olive`, `28.dp` iç boyut).
  - **Orta (`Modifier.weight(1f)`, `padding(horizontal = 12.dp)`):**
    - Satır 1: Besin adı (`"Beyaz Peynir"`, `titleSmall`, `Medium`, `maxLines = 1`, `Ellipsis`).
    - Satır 2: Porsiyon alt başlığı (`"40 g"`, `bodySmall`, `onSurfaceVariant`).
  - **Sağ (`Column(horizontalAlignment = Alignment.End)`):**
    - Üst: `"112 kcal"` (`titleSmall`, `SemiBold`, `tnum`).
    - Alt: Kompakt makro metni (`"P 7g · K 1g · Y 9g"`, `labelSmall`, `onSurfaceVariant`, `tnum` — harfler makro renk tonunda).

#### Tekil Besin Detay Bottom Sheet (`SimpleFoodDetailSheet`)
Tekil besin kartına dokunulduğunda açılır (`shapeBottomSheet`, `28.dp` üst köşe):
- Üst başlık: `48.dp` ikon + Besin adı (`Beyaz Peynir`) + porsiyon stepper (`-` `40 g` `+` anlık güncelleme ile) + toplam kcal.
- 3 büyük makro kutusu (Protein, Karbonhidrat, Yağ).
- **8 Mikro Besin Dökümü** (2x4 temiz ızgara, günlük referans yüzdeleriyle).
- Alt butonlar: `"Sil"` (`OutlinedButton`, `error` kenar/metin) + `"Güncelle"` (`Button`, `primary`).

### 2.7. Ana Ekran Durumları
- **Yükleniyor (Loading):** Hero kart + 2 öğün kartı için sıcak tonlu (`surfaceContainer` ↔ `surfaceContainerHigh`) yumuşak shimmer iskeleti.
- **Gün Boş (Populated Profile, 0 kcal):** Hero kartta `UNDER_MINIMUM` (Sakin Mavi) ile `"Güne başlamaya hazırsın"`, öğün başlıkları altında sakin `+ Ekle` boş satırları.
- **Hata (Error):** Üstte `errorContainer` banner: `"Günlük veriler yüklenemedi"` + `"Yeniden Dene"` butonu.

---

## Ekran 3: Hibrit Öğün / Besin Ekleme (ModalBottomSheet / Tam Ekran Sheet)

`ModalBottomSheet` (tam yüksekliğe genişleyebilen, `imePadding()` destekli, üst köşeler `28.dp`).

### 3.1. Üst Sabit Alan (Tüm Sekmelerde Ortak)
1. **Başlık Satırı:** `"Öğün Ekle"` (`titleMedium`) + sağda kapatma `X` ikonu.
2. **Öğün Slot Seçici (`Row`, `spacedBy(8.dp)`):** 4 eşit genişlikli `FilterChip` (`Sabah`, `Öğle`, `Akşam`, `Ara Öğün`). Karttaki `+ Ekle` ile açıldıysa ilgili öğün otomatik seçili gelir; FAB ile açıldıysa saate göre akıllı varsayılan seçilir (05–11 Sabah, 11–16 Öğle, 16–21 Akşam, diğer Ara Öğün).
3. **3'lü Sekme Çubuğu (`SegmentedTabRow`, `surfaceContainer`, `14.dp` radius, iç padding `4.dp`):**
   - `Hızlı Yaz` (Doğal Dil)
   - `Manuel Ekle`
   - `Tariflerim`

---

### 3.2. Sekme 1: Hızlı Yaz (Doğal Dil Girişi)

Kullanıcının tek cümlede bileşik yemek veya birden fazla tekil besin yazıp anında yapılandırılmış kayda dönüştürdüğü ana akış.

- **Giriş Kutusu (`OutlinedTextField`):**
  - `minLines = 3`, `maxLines = 5`, `14.dp` radius.
  - Placeholder: `"Ne yedin? Örn: Sucuklu yumurta (2 yumurta, 50g sucuk, 1 yk zeytinyağı) veya 40g beyaz peynir ve 6 zeytin"`
- **Örnek Hızlı Çipler (Yatay kaydırılabilir `LazyRow`, `spacedBy(8.dp)`):**
  - `"Sucuklu yumurta: 2 yumurta, 50g sucuk, 1 yk zeytinyağı"`
  - `"40g beyaz peynir ve 6 adet siyah zeytin"`
  - `"1 kase mercimek çorbası ve 1 dilim tam buğday ekmek"`
  - *(Tıklandığında metin kutusunu doldurur.)*
- **Ayrıştırma Butonu:** Tam genişlik `Button("Analiz Et", icon = Icons.Rounded.AutoAwesome, height = 48.dp)`.
  - Yüklenirken: `"Besin değerleri hesaplanıyor..."` + küçük progress göstergesi.
- **Canlı Düzenlenebilir Önizleme Alanı (`ParsedPreviewSection` — analiz sonrası görünür):**
  - Sonuç **Bileşik Yemek** ise:
    - Düzenlenebilir yemek başlığı (`OutlinedTextField`, ör. `"Sucuklu Yumurta"`) + toplam kcal ve makro özeti.
    - Her ayrıştırılan malzeme için düzenlenebilir satır: Malzeme adı, miktar & birim düzenleyici (`2`, `adet`), hesaplanan kcal, satır silme ikonu (`X`).
    - `"+ Eksik Malzeme Ekle"` ikincil aksiyonu.
    - Genişleyebilir `"8 Mikro Besin Önizlemesi"` satırı.
    - `"Tariflerime kaydet"` `Switch` satırı (kapalı varsayılan).
  - Sonuç **Tekil Besinler** ise (ör. Beyaz Peynir + Siyah Zeytin):
    - Her biri kendi ikonu, düzenlenebilir gramajı, kcal ve makrosuyla ayrı kart satırları; istenmeyen çıkarılabilir.
  - **Alt Onay CTA:** `"Günlüğe Ekle (+385 kcal)"` (`primary`, `height = 52.dp`).
- **Hata / Anlaşılamayan Metin Durumu:** Yumuşak `tertiaryContainer` bilgi kutusu: `"Bazı besinleri tam eşleştiremedik. Miktarları aşağıdan düzenleyebilir veya Manuel Ekle sekmesini kullanabilirsin."`

---

### 3.3. Sekme 2: Manuel Ekle

- **Alt Mod Seçici (`Row`, `spacedBy(8.dp)`):**
  - `Tekil Besin` | `Bileşik Yemek`
- **Mod A — Tekil Besin:**
  - Anlık arama çubuğu (`"Besin ara (ör. beyaz peynir, yumurta)..."`, `Icons.Rounded.Search`).
  - Kategori filtre çipleri (`Tümü`, `Kahvaltılık`, `Süt & Peynir`, `Sebze`, `Meyve`, `Ekmek & Tahıl`, `İçecek`, `Et & Protein`).
  - Sonuç listesi: Sol `36.dp` özel ikon, besin adı, referans porsiyon (`100 g • 280 kcal`).
  - Besin seçilince alt panelde **Hızlı Miktar & Birim Seçici** açılır:
    - Sayısal miktar alanı + hızlı birim çipleri (`g`, `adet`, `yk`, `tk`, `dilim`, `su bardağı`, `porsiyon`).
    - Canlı hesaplanan kcal + P/K/Y + 8 mikro önizlemesi.
    - `"Günlüğe Ekle"` butonu.
- **Mod B — Bileşik Yemek Oluşturucu:**
  - `"Yemek Adı"` giriş alanı (ör. `"Menemen"`, `"Tavuklu Salata"`).
  - Eklenen malzemeler listesi (her satırda miktar düzenleme + silme).
  - `"+ Malzeme Ara ve Ekle"` butonu (Mod A aramasını malzeme seçici olarak açar).
  - Canlı toplam kartı (Toplam kcal + P/K/Y + 8 mikro).
  - `"Tarif olarak kaydet"` `Switch`.
  - `"Günlüğe Ekle"` butonu (en az 1 malzeme ve yemek adı girilmeden pasif).

---

### 3.4. Sekme 3: Kayıtlı Tariflerim

- Üstte arama çubuğu (`"Kayıtlı tariflerinde ara..."`).
- **Tarif Kartları (`LazyColumn`, `spacedBy(10.dp)`):**
  - Sol: `40.dp` ikon kapsayıcı.
  - Orta: Tarif adı (`"Sucuklu Yumurta"`), malzeme özeti (`"3 malzeme • 385 kcal"`), P/K/Y mini hapları.
  - Sağ: Tek dokunuşlu **`+ Ekle`** tonal butonu (`primaryContainer` / `onPrimaryContainer`, `height = 36.dp`, `CircleShape`) — dokunulduğunda seçili öğün slotuna anında ekler ve Snackbar gösterir (`"Sucuklu Yumurta, Sabah öğününe eklendi"`).
  - Kartın gövdesine dokunulduğunda malzemeleri inceleme/düzenleme veya porsiyon çarpanı (`0.5x`, `1x`, `1.5x`, `2x`) seçme açılır.
- **Boş Durum:**
  - Sakin ikon (`Icons.Rounded.MenuBook`, `40.dp`, `onSurfaceVariant`), başlık `"Henüz kayıtlı tarifin yok"`, açıklama `"Bileşik yemek eklerken 'Tarif olarak kaydet' seçeneğini açarak sık yediğin öğünleri tek dokunuşla ekleyebilirsin."`

---

## Ekran 4: Günlük Mikro Besin & Geçmiş Özeti

### 4.1. Compose Yerleşim Hiyerarşisi

```text
Scaffold(
    topBar = TopAppBar(
        navigationIcon = BackButton,
        title = { Column { Text("Mikro Besin & Geçmiş"); Text("26 Kasım Perşembe", bodySmall) } }
    )
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { WeeklyAdherenceCard(...) }         // 7 Günlük Kalori & Açık Uyumu Çubuk/Nokta Şeridi
        item { MicroNutrientsHeader(...) }        // "Günlük 8 Temel Mikro Besin" + Referans notu
        items(eightMicroNutrients) { micro ->
            MicroNutrientRowCard(micro)           // 8 Mikro Besin ilerleme kartı
        }
    }
}
```

### 4.2. 7 Günlük Kalori & Açık Uyumu Kartı (`WeeklyAdherenceCard`)
- **Kart Stili:** `shapeHeroCard` (`24.dp`), `padding = 18.dp`, `1.dp outlineVariant`.
- **Başlık:** `"Son 7 Gün"` (`titleMedium`) + sağda özet rozet (`"5/7 gün ideal açıkta"`, `IDEAL_DEFICIT.badgeBg`).
- **Görselleştirme (`height = 140.dp`):**
  - Yatay kesikli **Hedef Kalori Çizgisi** (`1.dp dashed outline`, sağda `"1.800"` etiketi).
  - 7 sütunlu dikey yuvarlatılmış çubuklar (`width = 16.dp`, üst köşe `8.dp` radius), her çubuk o günün **Kalori Işığı** renginde (`IDEAL_DEFICIT`, `NEAR_TARGET`, `OVER_TARGET`, `UNDER_MINIMUM`).
  - Çubuk altında: `6.dp` durum noktası + gün etiketi (`Pzt`, `Sal`, `Çar`, `Per`, `Cum`, `Cmt`, `Paz`).
  - Herhangi bir güne dokunulunca üstte o günün özet şeridi güncellenir: `"Salı • 1.490 / 1.800 kcal • 310 kcal açık"` ve alttaki 8 mikro besin listesi seçili güne geçer.

### 4.3. 8 Temel Mikro Besin Listesi

Her satır `16.dp` radiuslu kart (`padding = 14.dp`, `1.dp outlineVariant`), içinde:
- **Üst Satır:** Mikro besin adı (`titleSmall`) + üst limit göstergesi (Şeker & Sodyum için küçük `"Üst Sınır"` rozeti) + sağda `tnum` değer (`18,4 / 28 g`) ve yüzde (`%66`).
- **Orta:** `6.dp` yüksekliğinde yuvarlatılmış ilerleme çubuğu (`animateFloatAsState`).
- **Alt Satır (varsa):** `"En yüksek kaynak: Tam Buğday Ekmek (4,2 g)"` (`labelSmall`, `onSurfaceVariant`).

#### Referans Tablosu (Backend & Frontend Ortak Sabitleri)

| # | Anahtar (`key`) | Türkçe Etiket | Birim | Günlük Referans Hedef | Takip Türü |
| :-: | :--- | :--- | :---: | :--- | :--- |
| 1 | `fiber_g` | **Lif** | `g` | `28 g` | Minimum Hedef |
| 2 | `sugar_g` | **Şeker** | `g` | `36 g` | Üst Sınır *(aşılırsa mercan)* |
| 3 | `sodium_mg` | **Sodyum** | `mg` | `2.300 mg` | Üst Sınır *(aşılırsa mercan)* |
| 4 | `calcium_mg` | **Kalsiyum** | `mg` | `1.000 mg` | Minimum Hedef |
| 5 | `iron_mg` | **Demir** | `mg` | `18 mg` (Kadın) / `8 mg` (Erkek) | Minimum Hedef |
| 6 | `vitamin_c_mg` | **C Vitamini** | `mg` | `90 mg` | Minimum Hedef |
| 7 | `vitamin_d_mcg` | **D Vitamini** | `mcg` | `15 mcg` | Minimum Hedef |
| 8 | `vitamin_b12_mcg` | **B12 Vitamini** | `mcg` | `2,4 mcg` | Minimum Hedef |

### 4.4. Boş & Hata Durumları
- **Kayıt Olmayan Gün:** Çubuklar `0%` boş track olarak görünür; kart üstünde `"Bu gün için henüz öğün kaydı yok."` bilgilendirmesi yer alır.
- **Hata:** `"Geçmiş veriler yüklenirken bir sorun oluştu."` + `"Yeniden Dene"` butonu.

---

## Uygulama İçi Tasarım & UI İnceleme Kontrol Listesi (UI Review Checklist)

- [ ] Tüm sayısal sayaçlarda (`kcal`, `g`, `mg`, `mcg`, `%`) `fontFeatureSettings = "tnum"` aktif.
- [ ] Hem Light (`#FAF8F5`) hem Dark (`#141715`) modda tüm kartlar `1.dp outlineVariant` kenarlıkla net ayrışıyor, ağır gölge yok.
- [ ] Kalori Işığı 4 durum (`IDEAL_DEFICIT`, `NEAR_TARGET`, `OVER_TARGET`, `UNDER_MINIMUM`) için doğru eşik ve Türkçe kopya gösteriyor.
- [ ] Bileşik yemek kartı tek dokunuşla pürüzsüz genişleyip her malzemenin makro + 8 mikro bilgisini gösteriyor.
- [ ] Tekil besin kartları `icon_key` eşleştirmesiyle özel 40dp ikonu gösteriyor ve dokunulduğunda 8 mikro besin sheet'ini açıyor.
- [ ] Tüm dokunma hedefleri en az `48.dp x 48.dp` erişilebilirlik standardına uygun.
- [ ] FAB ve klavye (`imePadding`) alt içeriklerin üstünü kapatmıyor.
