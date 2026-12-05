# Ana sayfa eylemlerini dikey yığma

Branch: `fix/desktop-home-actions-vertical` · Worktree: `wt-homevert` · Taban HEAD: `249b95f85`

## Önce

`DesktopHomePanel.kt` (taban 112–120): üst bar tek bir `Row`; solda `TopBarTitleBlock("nav.home")`,
`Spacer(weight(1f))`, sağda iki yatay öğe:

```kotlin
DesktopTopBarButton({ controller.showSearch() }, enabled = enabled,
    modifier = Modifier.testTag("home-search")) { Text(desktopText("globalSearch.open")) }
DesktopSourceFilterControls(filter, state.sources, controller::homeFilter, enabled, "home")
```

Sağdaki kapsül, `DesktopSourceFilterControls` içindeki içerik türü düğmesi ("All") + kaynak türü ikonudur
(`home-content-type`, `home-source-tags`).

## Sonra

`DesktopHomePanel.kt` (113–129): ata `Box`; başlık `TopStart`, iki kapsül `TopEnd` hizasında dikey:

```kotlin
Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = inset + 8.dp, bottom = 8.dp)) {
    TopBarTitleBlock(desktopText("nav.home"))
    Column(Modifier.align(Alignment.TopEnd).width(IntrinsicSize.Max),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DesktopTopBarButton(..., modifier = Modifier.fillMaxWidth().testTag("home-search")) { ... }
        DesktopSourceFilterControls(..., "home", modifier = Modifier.fillMaxWidth())
    }
}
```

Sıra: Search üstte, All/filtre altta (ekran görüntüsündeki yatay sıranın dikey karşılığı).

`DesktopSourceFilters.kt`: `DesktopSourceFilterControls`'a `modifier: Modifier = Modifier` parametresi
eklendi (`actions`'tan önce, böylece `actions` trailing lambda'sı bozulmadı); kökte
`DesktopControlSurface(modifier.height(controlHeight), ...)` oldu. Diğer çağrı yerleri varsayılanla değişmeden
geçer (5 konumsal argüman + isteğe bağlı `actions`).

## Ölçüler

- Yeni renk/boyut/font yok. Kapsül yüksekliği mevcut `LocalInterfaceStyleTokens.topBarButtonSize`; köşe
  `RoundedCornerShape(percent = 50)` aynı.
- İki kapsül eşit genişlikte: `Column` `width(IntrinsicSize.Max)` ile en geniş kapsülün doğal (intrinsic)
  genişliğini alır, çocuklar `fillMaxWidth()` ile o genişliği doldurur. Sabit dp yazılmadı.
- Aradaki boşluk `Arrangement.spacedBy(8.dp)`, Kaynak sonuç eylem kümesindeki `itemSpacing = 8.dp` ile aynı.
- Dış boşluklar değişmedi: `start/end = 12.dp`, `top = inset + 8.dp`, `bottom = 8.dp`.

## Sağ kenar / bleed

`topBarWidth = Modifier.desktopRailBleed().fillMaxWidth()` değişmedi; `desktopRailBleed()` =
`bleedEnd(DesktopRailReservedWidth)` (`DesktopTheme.kt:51`), yani bar zaten pencere kenarına taşıyor.
`end = 12.dp` dolgusu kapsüllerin sağ kenarını pencere kenarından 12 dp içeride tutuyor; rail ile kesişme yok,
ek bleed gerekmedi.

## Yükseklik

`FloatingTopBarScaffold` (`FloatingTopBarScaffold.kt:68-70`) bar yüksekliğini `onSizeChanged` ile çocuktan
ölçüyor. `Column` iki kapsül + 8 dp kadar doğal büyüdüğü için `barHeight` kendiliğinden arttı; sayfa
`PaddingValues(top = barHeight)` ve hero'nun `8.dp + barTop` ofseti bu değeri izliyor. Elle
`Modifier.height(...)` eklenmedi, içerik alanı daralmıyor.

## Davranış ve testTag

- Search düğmesi yine `controller.showSearch()` çağırıyor; kapsül yine `controller::homeFilter` ile aynı
  `DesktopSourceFilter`'ı açıyor (içerik türü menüsü + kaynak türü menüsü).
- `DesktopHomePanel.kt` içindeki `testTag(` sayısı: önce 20, sonra 20. `home-search`, `home-content-type`,
  `home-source-tags` etiketleri korundu; `DesktopSourceFilters.kt` etiket şablonları (`$tagPrefix-...`)
  değişmedi.

## Doğrulanmayan

- Derleme/test çalıştırılmadı (görev talimatı: CI'da).
- Görsel/ekran görüntüsü doğrulaması yapılmadı; intrinsic genişlik ve dikey yığma statik olarak incelendi.
