# Mizan — Besin İkon Eşleştirme & Varlık Spesifikasyonu (`icon_key`)

> **Amaç:** `backend-dev` (veritabanı/API/NLP parser), `frontend-dev` (Jetpack Compose drawable çözümleyici) ve `image-generator` (özel görsel varlık üretimi) arasında **%100 ortak `icon_key` sözleşmesi** sağlamak.

---

## 1. Özel Çizim Besin İkonları (8 Çekirdek Drawable Varlığı)

Bu 8 anahtar Android kaynaklarında `res/drawable/` altında PNG/WebP (veya VectorDrawable XML) olarak bulunur ve API/DB yanıtlarında **tam olarak aşağıdaki `icon_key` dizesiyle** döner.

| `icon_key` (API / DB) | Android Drawable Kaynağı | Kategori (TR) | Örnek Eşleşen Türk Besinleri | Kart Konteyner Zemin Tonu (Light / Dark) |
| :--- | :--- | :--- | :--- | :--- |
| **`ic_food_cheese`** | `R.drawable.ic_food_cheese` | Peynirler | Beyaz peynir, kaşar peyniri, lor, tulum, labne, süzme peynir, cheddar, hellim | `#FBF4E4` / `#2F2B21` |
| **`ic_food_olive`** | `R.drawable.ic_food_olive` | Zeytin & Zeytinyağı | Siyah zeytin, yeşil zeytin, kırma zeytin, zeytin ezmesi, zeytinyağı | `#EAF0E6` / `#222B22` |
| **`ic_food_egg`** | `R.drawable.ic_food_egg` | Yumurta & Yumurtalı Yemekler | Haşlanmış yumurta, sahanda yumurta, sucuklu yumurta, menemen, omlet, poşe yumurta | `#FDF2E3` / `#30281E` |
| **`ic_food_bread`** | `R.drawable.ic_food_bread` | Ekmek, Tahıl & Unlu Mamuller | Tam buğday ekmek, ekşi mayalı ekmek, simit, lavaş, yulaf, galeta, tost ekmeği, pilav, makarna | `#F6EDE2` / `#2E2720` |
| **`ic_food_vegetable`** | `R.drawable.ic_food_vegetable` | Sebze & Salata | Domates, salatalık, yeşil biber, roka, marul, ıspanak, brokoli, kabak, patlıcan, çoban salata, zeytinyağlı sebze | `#E5F0E7` / `#1F2D23` |
| **`ic_food_fruit`** | `R.drawable.ic_food_fruit` | Meyveler | Elma, muz, portakal, mandalina, çilek, karpuz, üzüm, avokado, hurma, kuru kayısı | `#FAEAE6` / `#312422` |
| **`ic_food_dairy`** | `R.drawable.ic_food_dairy` | Süt, Yoğurt & Kefir | Süt, yoğurt, süzme yoğurt, ayran, kefir, cacık, tereyağı, kaymak | `#EEF3F6` / `#222A30` |
| **`ic_food_drink`** | `R.drawable.ic_food_drink` | İçecekler | Türk kahvesi, filtre kahve, latte, siyah çay, yeşil çay, bitki çayı, taze sıkılmış portakal suyu, maden suyu, su | `#EFECE7` / `#292623` |

---

## 2. Yedek (Fallback) Material Icons Eşleştirmesi

8 özel ikonun kapsamadığı kategoriler (et, bakliyat, kuruyemiş, çorba, tatlı vb.) ve bilinmeyen/yeni eklenen besinler için backend aşağıdaki standart `icon_key` değerlerinden birini döner; frontend bunları `Icons.Rounded.*` (Material Icons Extended) ile çizer.

| `icon_key` (API / DB) | Compose Material İkonu (`Icons.Rounded.*`) | Kategori (TR) | Örnek Besinler | İkon Tint / Konteyner (Light / Dark) |
| :--- | :--- | :--- | :--- | :--- |
| **`ic_cat_meat`** | `Icons.Rounded.LunchDining` *(veya `OutdoorGrill`)* | Et, Tavuk, Şarküteri | Tavuk göğsü, köfte, biftek, sucuk, pastırma, hindi füme | `#9E5549` on `#F7E8E5` / `#E0988C` on `#332320` |
| **`ic_cat_seafood`** | `Icons.Rounded.SetMeal` | Balık & Deniz Ürünleri | Somon, ton balığı, levrek, hamsi, karides | `#497496` on `#E6EFF6` / `#85B4D9` on `#202D38` |
| **`ic_cat_legume`** | `Icons.Rounded.Spa` | Bakliyat & Kuruyemiş | Mercimek, nohut, kuru fasulye, badem, ceviz, fındık, fıstık ezmesi | `#8A6A4B` on `#F3ECE4` / `#C9AB8D` on `#2E2720` |
| **`ic_cat_soup`** | `Icons.Rounded.SoupKitchen` | Çorba & Sulu Yemek | Mercimek çorbası, ezogelin, tarhana, türlü, karnıyarık | `#B07838` on `#F8EFE2` / `#E0AE6E` on `#32291E` |
| **`ic_cat_oil`** | `Icons.Rounded.WaterDrop` | Yağlar & Soslar | Ayçiçek yağı, tereyağı (pişirme), tahin, nar ekşisi, bal | `#A88435` on `#F6F0DF` / `#DBC079` on `#302B1E` |
| **`ic_cat_sweet`** | `Icons.Rounded.BakeryDining` | Tatlı & Atıştırmalık | Bitter çikolata, protein bar, sütlaç, dondurma, kek, bal/reçel | `#9C5D6B` on `#F6E9EC` / `#DC9AA8` on `#322327` |
| **`ic_cat_composite`** | `Icons.Rounded.Restaurant` | Genel Bileşik Yemek | Belirli bir ana bileşene atanmayan çok malzemeli ev yemekleri / tabaklar | `#4F6F52` on `#E3EFE8` / `#8FB596` on `#213326` |
| **`ic_food_default`** | `Icons.Rounded.RestaurantMenu` | Genel / Bilinmeyen Fallback | Eşleşmeyen veya `null`/boş `icon_key` gelen her kayıt | `#5A635D` on `#F0ECE4` / `#A8B0AA` on `#2A302C` |

---

## 3. Frontend Çözümleme Kuralı (`FoodIconResolver`)

`frontend-dev` tek bir merkezi eşleyici kullanmalıdır:

1. `iconKey` gelen 8 özel anahtardan biriyse (`ic_food_cheese`, `ic_food_olive`, `ic_food_egg`, `ic_food_bread`, `ic_food_vegetable`, `ic_food_fruit`, `ic_food_dairy`, `ic_food_drink`):
   - `Image(painter = painterResource(id = drawableRes), contentDescription = null, modifier = Modifier.size(28.dp), contentScale = ContentScale.Fit)`
   - Konteyner: `40.dp` kare (`RoundedCornerShape(12.dp)`), yukarıdaki kategori zemin tonu ile.
2. `iconKey` `ic_cat_*` veya `ic_food_default` ise (veya tanınmayan/boş bir dize gelirse):
   - `Icon(imageVector = materialVector, contentDescription = null, tint = categoryTint, modifier = Modifier.size(22.dp))`
   - Konteyner: `40.dp` kare (`RoundedCornerShape(12.dp)`), yukarıdaki kategori zemin tonu ile.
3. **Bileşik Yemeklerde İkon Seçimi Kuralı (Backend & Frontend):**
   - Yemeğin baskın bir ana malzemesi varsa (ör. *Sucuklu Yumurta* -> `ic_food_egg`, *Mercimek Çorbası* -> `ic_cat_soup`, *Çoban Salata* -> `ic_food_vegetable`), o `icon_key` kullanılır; yoksa `ic_cat_composite` atanır.

---

## 4. `image-generator` Ajanı İçin Görsel Varlık Üretim Rehberi

8 özel ikonun Mizan'ın **Warm Minimalist (Sıcak Minimalist)** estetiğiyle tam uyumlu olması için tüm varlıklar aşağıdaki ortak sanat yönetimiyle üretilmelidir:

- **Stil:** Yumuşak vektörel / modern editorial minimal illüstrasyon (sıcak, organik, hafif kağıt/mat doku hissi, keskin siyah dış çizgi YOK, aşırı parlak 3D plastik görünüm YOK).
- **Kompozisyon:** Kare `1:1` oranında, ortalanmış tek obje/grup, kenarlardan ~%15 güvenli boşluk, **şeffaf arka plan** (PNG) veya kolayca şeffaflaştırılabilir tek düz açık nötr zemin.
- **Renk Uyumu:** Doygunluğu dengelenmiş doğal pastel-toprak tonları (adaçayı yeşili `#4F6F52`, sıcak krem `#FAF8F5`, bal kehribar `#D48A29`, terakota `#C85A4A`, yumuşak taş grisi); hem Light (`#FFFFFF`) hem Dark (`#1C211E`) kart konteynerlerinde rahat seçilebilmeli.
- **Hedef Boyut / Export:** Kaynak 512x512px PNG -> Android `res/drawable-nodpi/` veya `xhdpi/xxhdpi` (`128x128px` optimize WebP/PNG).

| Dosya Adı | Kısa Üretim Betimlemesi |
| :--- | :--- |
| `ic_food_cheese.png` | Minimalist sıcak illüstrasyon: krem rengi taze Türk beyaz peyniri dilimi (hafif delikli mat doku), yanında ince bir dal adaçayı yaprağı, sade geometrik gölgeleme. |
| `ic_food_olive.png` | Minimalist sıcak illüstrasyon: iki adet parlak mat siyah ve yeşil zeytin, küçük yumuşak zeytin yaprağıyla birlikte. |
| `ic_food_egg.png` | Minimalist sıcak illüstrasyon: pürüzsüz açık krem yumurta ve yanında sıcak kehribar sarılı yarım kesilmiş haşlanmış yumurta. |
| `ic_food_bread.png` | Minimalist sıcak illüstrasyon: sıcak kabuklu tam buğday ekşi mayalı ekmek dilimi, yumuşak toprak ve buğday tonları. |
| `ic_food_vegetable.png` | Minimalist sıcak illüstrasyon: taze çeri domates, dilimlenmiş salatalık ve yeşil yapraklardan oluşan dengeli küçük sebze grubu. |
| `ic_food_fruit.png` | Minimalist sıcak illüstrasyon: mercan-kırmızı tonlu sade bir elma ve yanında yarım yeşil armut/yaprak detayı. |
| `ic_food_dairy.png` | Minimalist sıcak illüstrasyon: sade seramik kase içinde kremamsı yoğurt ve yanında küçük cam süt şişesi, yumuşak fildişi ve açık mavi-gri tonlar. |
| `ic_food_drink.png` | Minimalist sıcak illüstrasyon: ince belli çay bardağı veya minimal seramik kahve fincanı, üstünde ince bir buhar kıvrımı, sıcak kehribar ve taş tonları. |
