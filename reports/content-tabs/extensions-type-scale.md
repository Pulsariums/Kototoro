# Eklentiler sayfası: tek tip ölçeği

Worktree: `C:/Users/pulsa/Desktop/Github/kototoro/wt-size` · branch `fix/desktop-extensions-type-scale` · base `f4e89b69f`.
Tipografi kaynağı: `core-ui/src/commonMain/kotlin/org/skepsun/kototoro/core/ui/theme/KototoroTypography.kt`
(labelMedium 12/16, labelLarge 14/20, bodyMedium 14/20, bodyLarge 16/24, bodySmall 12/16).

## 1. Ölçüm (önce)

| Öğe | Bileşen | Tipografi | Dikey dolgu | Yükseklik | Kaynak |
|---|---|---|---|---|---|
| Sekmeler | `ExtensionManagementTabs` | labelMedium 12sp / 16sp | şerit 3dp iç boşluk, etiket yatay 9dp | **44dp** (şerit), öğe 38dp | `core-ui/.../extensions/ExtensionManagementTabs.kt:44` (height), `:231` (style) |
| Arama | `DesktopSearchField` → `SettingsSearchField` | bodyMedium 14sp / 20sp | sabit yükseklik, yatay 12dp | **44dp** (`topBarButtonSize`) | `desktop-app/.../DesktopTheme.kt:241`, `core-ui/.../settings/SettingsSearchField.kt:30,65` |
| Çipler | `CompactChoicePill` | labelMedium 12sp / 16sp | contentPadding yatay 10dp, dikey 0 | **32dp** (min dokunma 36dp) | `core-ui/.../chips/CompactChoicePill.kt:73` (height), `:77` (style) |
| Eylem yazıları (`Select` / `Select all` / `Enable all` / `Disable all`) | `TextButton` (M3 varsayılanı) | labelLarge 14sp / 20sp | iç dolgu 12dp / 8dp | **min 40dp** | `core-ui/.../buttons/ExpressiveButtons.kt:103` → `M3TextButton` |
| Grup başlığı | `SettingsValueRow` | bodyLarge 16sp / 24sp + bodySmall 12sp / 16sp | **12dp** | **~66dp** | `core-ui/.../settings/SharedSettingsRows.kt:246` (padding), `:460` (title), `:470` (summary) |
| Kaynak satırı | `SettingsSplitSwitchRow` | bodyLarge 16sp / 24sp + bodySmall 12sp / 16sp | **12dp** | **~66dp** | `SharedSettingsRows.kt:380` |
| Kurulu eklenti satırı | `SettingsActionRow(verticalPadding = 6.dp)` | bodyLarge 16sp / 24sp | **6dp** | **~54dp** | `DesktopExtensionsPanel.kt:479` (önce) |
| Katalog satırı | `SettingsActionRow(verticalPadding = 10.dp)` | bodyLarge 16sp / 24sp | **10dp** | **~62dp** | `DesktopExtensionsPanel.kt:347` (önce) |

Yükseklik hesabı (2 satırlı satır): 24 (başlık) + 2 (Column aralığı) + 16 (alt yazı) + 2×12 (dolgu) ≈ 66dp.

## 2. Kök neden

1. **Aynı ekranda üç ayrı tipografi katmanı var.** Sayfanın en üstündeki iki kontrol (sekme şeridi ve çipler)
   metnin *en küçüğünü* kullanıyor: `labelMedium` 12sp (`ExtensionManagementTabs.kt:231`,
   `CompactChoicePill.kt:77`), içerik satırları ise `bodyLarge` 16sp (`SharedSettingsRows.kt:460`). Yani üst blok ile
   liste iki ayrı ölçekte duruyor.
2. **Aynı 12sp metin, iki farklı kapsül.** Sekme şeridi 44dp (`ExtensionManagementTabs.kt:44`), çip 32dp
   (`CompactChoicePill.kt:73`): çip satırı sekmelerin %27 kısa, küçültülmüş bir kopyası gibi okunuyor. Aradaki arama
   alanı da 44dp olduğu için fark daha da belirginleşiyor.
3. **Satır bazında küçültme.** Paylaşılan `SettingsActionRow` varsayılanı 12dp dikey dolgu
   (`SharedSettingsRows.kt:431`); bu sayfada iki satır bunu 6dp ve 10dp'ye indiriyordu
   (`DesktopExtensionsPanel.kt:479`, `:347`). Grup başlığındaki 6dp `f372c7d19` ile zaten paylaşılan varsayılana
   döndürülmüş; kurulu eklenti ve katalog satırlarındaki küçültme kalmıştı.

## 3. Değişiklikler

| Dosya | Değişiklik |
|---|---|
| `core-ui/.../chips/CompactChoicePill.kt` | Opsiyonel `height: Dp?` ve `textStyle: TextStyle?` eklendi; varsayılanlar (32dp / 28dp / 48dp, labelMedium) aynı, diğer ekranlar etkilenmiyor. |
| `core-ui/.../extensions/ExtensionManagementTabs.kt` | Opsiyonel `labelStyle: TextStyle = labelMedium` eklendi ve etikete geçirildi; Android çağrısı (`UnifiedSourcesTopBar`) varsayılanda kaldı. |
| `desktop-app/.../DesktopExtensionsPanel.kt` | `ExtensionsFilterPill` sarmalayıcısı: `topBarButtonSize` (44dp) + `bodyLarge` (16sp). Sayfadaki 6 çip çağrısı buna bağlandı. Sekmelere `labelStyle = bodyLarge`. Kurulu/katalog satırlarındaki `verticalPadding = 6.dp` / `10.dp` kaldırıldı (paylaşılan 12dp). Seçim sayacı `labelMedium` → `bodyMedium`. |

Davranış ve test etiketleri korundu: `testTag` sayısı 65 → 65, etiket adları değişmedi.

## 4. Sonra: tek ölçek

| Katman | Rol | Kullananlar |
|---|---|---|
| 16sp (bodyLarge) | birincil | sekmeler, çipler, grup başlığı, kaynak/kurulu/katalog satır başlıkları |
| 14sp (bodyMedium / labelLarge) | ikincil | arama girişi ve placeholder, `Select`/`Select all`/`Enable all`/`Disable all`, bölüm başlığı, seçim sayacı |
| 12sp (bodySmall) | üçüncül | satır alt yazıları (paylaşılan `SettingsRowText`; diğer ekranları kaydırmamak için dokunulmadı) |

Dikey ritim: sekme şeridi **44dp** = arama **44dp** = çipler **44dp**; satırlar **12dp** dolgu (**~66dp**);
eylem düğmeleri M3 varsayılanı **40dp**. Sekme öğesi (şerit içi 38dp) artık 16sp/24sp metni rahat taşıyor.

## 5. Doğrulama

```
$ git diff --stat
 .../kototoro/core/ui/chips/CompactChoicePill.kt    | 21 ++++++++---
 .../core/ui/extensions/ExtensionManagementTabs.kt  | 11 +++++-
 .../kototoro/desktop/app/DesktopExtensionsPanel.kt | 45 +++++++++++++++++-----
 3 files changed, 62 insertions(+), 15 deletions(-)
```

```
$ grep -n "bodyLarge\|bodyMedium\|labelMedium" <değişen dosyalar>
ExtensionManagementTabs.kt:54:      * The host's label face. ... bodyLarge ...
ExtensionManagementTabs.kt:57:   labelStyle: TextStyle = MaterialTheme.typography.labelMedium,
ExtensionManagementTabs.kt:166:  labelStyle: TextStyle = MaterialTheme.typography.labelMedium,
CompactChoicePill.kt:86:          else -> MaterialTheme.typography.labelMedium     (paylaşılan varsayılan)
DesktopExtensionsPanel.kt:137:    labelStyle = MaterialTheme.typography.bodyLarge
DesktopExtensionsPanel.kt:224:    textStyle = MaterialTheme.typography.bodyLarge
DesktopExtensionsPanel.kt:731:    style = MaterialTheme.typography.bodyMedium        (seçim sayacı)
```

## 6. Doğrulanmayan

- Derleme ve test çalıştırılmadı (görev talimatı: CI'da). Bu yüzden yeni parametrelerin derlendiğine dair kanıt yok.
- Görsel doğrulama yapılmadı; ekran görüntüsüyle önce/sonra karşılaştırması yok.
- 16sp sekme etiketlerinin dar paneide sarılması/taşması ölçülmedi. `DesktopExtensionTabsWidthTest` varsayılan
  `labelStyle` (labelMedium) ile çalıştığı için davranışının değişmemesi beklenir; çalıştırılmadı.
- `FlowRow` araç çubuğunun daha geniş çiplerle kaç satıra sardığı ölçülmedi.
