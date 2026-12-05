# Kaynak filtresi menüsünde eksik ikon çökmesi

## Kök neden

`desktop-app/src/main/kotlin/org/skepsun/kototoro/desktop/app/DesktopSourceFilters.kt:64` (çökme satırı 156) her
`SourceTag` için ikon adını körlemesine `icons/ic_source_<id>.svg` diye üretiyordu:

```kotlin
private fun SourceTag.desktopIcon(): String = "icons/ic_source_$id.svg"
```

Masaüstü SVG'leri repoda hazır durmuyor; `desktop-app/build.gradle` içindeki `desktopIcons` listesinden,
`app/src/main/res/drawable/*.xml` vektörlerinin `prepareDesktopIcons` göreviyle SVG'ye çevrilmesiyle üretiliyor.
Listede `ic_source_legado`, `ic_source_ireader`, `ic_source_lnreader` yoktu. Kullanıcı filtre düğmesine basınca
`DropdownMenu` bu etiketlerin satırlarını kurdu, `painterResource("icons/ic_source_legado.svg")` sınıf yolunda
dosyayı bulamadı ve `IllegalArgumentException` fırlattı (crash_20261205_144246.log).

Yani hata eşlemede değil, **üretim listesinin eksikliğindeydi**; eşleme de aynı anda savunmasızdı.

## İkon envanteri

`app/src/main/res/drawable/` içinde var olan kaynak ikonları:

```
ic_source_aniyomi.xml   ic_source_builtin.xml    ic_source_cloudstream.xml
ic_source_empty.xml     ic_source_ireader.xml    ic_source_js.xml
ic_source_legado.xml    ic_source_lnreader.xml   ic_source_mihon.xml
ic_source_tsundoku.xml  ic_source_tvbox.xml
```

Masaüstüne üretilenler (düzeltme öncesi): `builtin, mihon, aniyomi, tsundoku, cloudstream, tvbox`.
Filtre menüsünün istediği etiketler (`DesktopSourceTagEntries`): `builtin, mihon, aniyomi, legado, tvbox, ireader,
cloudstream, lnreader, tsundoku`. Eksik üçlü: **legado, ireader, lnreader**.

`ic_source_empty` ve `ic_source_js` yalnız Android tarafında kullanılıyor, masaüstünde istenmiyor; listeye eklenmedi.

## Düzeltme

1. **Eşleme / üretim:** `desktop-app/build.gradle` `desktopIcons` listesine `ic_source_legado`,
   `ic_source_ireader`, `ic_source_lnreader` eklendi.
2. **Açık eşleme:** `DesktopIcons.kt` içinde `SourceTag.desktopIconName()` eklendi; kendi görseli olmayan
   `PINNED` doğrudan genel ikona düşüyor. `DesktopSourceFilters.kt`'teki eski `desktopIcon()` kaldırıldı.
3. **Savunma:** `rememberDesktopPainter(name)` yardımcısı, adı sınıf yolunda (`contextClassLoader` → modül
   sınıf yükleyicisi) arar; bulamazsa `icons/ic_source_builtin.svg` ile devam eder, çökmez. Saf çekirdek
   `resolveDesktopIcon(name, exists)` test edilebilir haldedir.
4. Aynı yardıma bağlanan diğer dinamik çağrılar: `DesktopSourceFilters` (düğme + menü satırı), `DesktopHomePanel`
   (bölüm türü ikonu, hızlı erişim ikonları), `DesktopDetailsInfo` (durum ikonu), `DesktopMorePanel` (satır ve
   grup ikonları), `DesktopLibraryPanel` (liste modu ve facet ikonu).

## Regresyon testi

`desktop-app/src/test/kotlin/org/skepsun/kototoro/desktop/app/DesktopSourceIconsTest.kt`:

- bilinmeyen ad → `DesktopFallbackIcon`;
- paketlenmiş ad → aynen korunur;
- her `DesktopSourceTagEntries` etiketi için üretilen ikon sınıf yolunda gerçekten var (gradle listesi eksikse test kırılır);
- `PINNED` → genel ikon.

## Doğrulanmayanlar

- Görev gereği derleme/çalıştırma yapılmadı; Kotlin derlemesi ve testin gerçekten geçtiği **CI'da doğrulanacak**.
- `prepareDesktopIcons` görevinin ürettiği SVG'ler bu oturumda çalıştırılmadı; envanter kaynak XML dosyalarına dayanıyor.
- jpackage ile paketlenmiş dağıtımda sınıf yolu aramasının davranışı gözlemlenmedi.
