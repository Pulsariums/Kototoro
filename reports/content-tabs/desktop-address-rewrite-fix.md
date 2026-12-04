# Masaüstü kaynak adresi (host) rewrite — eksik parça

Dal: `fix/desktop-address-rewrite` · taban HEAD `7a66ffc40` · iş worktree: `wt-rewrite`

## Önce

- `source-host` içindeki `HostDomain` (Mihon eklentilerinin "源地址" ayarı) adresi iki yolla uyguluyordu:
  1. `baseUrl` alanını yansımayla değiştirmek (`HostDomain.apply`, `baseUrlField`).
  2. Alan bulunamazsa/doğrulanamazsa istek seviyesinde yönlendirme: `HostDomainRewrites` tablosuna
     `host -> https://yeni-host[:port]` yazmak (`HostDomain.kt:81`).
- `HostDomainRewrites` tablosunu okuyan bir interceptor **yalnız iOS'ta** vardı
  (`mihon-ios-compat/.../IosDomainRewrite.kt`), ve `installed` bayrağını yalnız iOS set ediyordu
  (`IosDomainRewrite.kt:51`).
- Masaüstünde (`mihon-desktop-compat`) böyle bir interceptor yoktu. Sonuç: `getBaseUrl()` sabitlenmiş
  (R8 constant-fold) veya hesaplanan eklentilerde adres ayarı **etkisizdi**; ayrıca eklentinin kendi
  kurduğu mutlak adresler ve kütüphanede eski host'la kayıtlı URL'ler yeni adrese gitmiyordu.

## Sonra

- `mihon-desktop-compat/src/main/kotlin/org/skepsun/kototoro/desktop/compat/DesktopDomainRewrite.kt` (yeni):
  - `DesktopDomainRewriteInterceptor`: `HostDomainRewrites.target(request.url.host)` hedefini okur, yalnız
    `https` hedefi kabul eder (http hedefte istek olduğu gibi geçer), şema/host/port'u değiştirir, path ve
    query'i korur.
  - iOS ile aynı davranış: isteğin `Referer`/`Origin` başlıkları eski host'u gösteriyorsa yeni host'a taşınır
    (`Origin` sonda `/` kırpılır).
  - `installDesktopDomainRewrite(helper)`: interceptor'ı SDK istemci zincirinin **0. sırasına** ekler,
    `NetworkHelper`'ın sabitlenmiş `client`/`cloudflareClient` lazy delegate'lerini `replaceSdkClient` ile
    değiştirir ve `HostDomainRewrites.installed = true` yapar.
- `MihonDesktopPlatform.initialize()`: `client = helper.client` sonrası, proxy/challenge istemcileri türetilmeden
  **önce** `client = installDesktopDomainRewrite(helper)` çağrılır. Böylece proxy ve Cloudflare istemcileri de
  aynı interceptor'ı zincirin başında taşır ve `sharedHttpClient()` bunu döndürür.
- `MihonDesktopPlatform.close()`: iOS ile parite için `HostDomainRewrites.installed = false`.
- `DesktopChallengeInterceptor.kt`: `replaceSdkClient` `private` → `internal` (yeni kurucu aynı yansıma
  adaptörünü kullanıyor; kopya kod yok, davranış değişmedi).

## Eşleme kaynağı (tek kaynak)

Masaüstü, iOS ile **aynı** `source-host` tablosunu (`HostDomainRewrites`) kullanıyor; tabloyu yine
`source-host/HostDomain.apply` dolduruyor. Android'in `app/.../SourceHostRewrites` + `MihonSourceAddressOverride`
ikilisi `app` (Android uygulama) modülünde yaşıyor ve masaüstünden erişilemez; bu yüzden masaüstüne ayrı bir
tablo konmadı, mevcut platform-nötr tablo kullanıldı. İşlevsellik Android ile aynı: https zorunlu, hedef port
korunur (port verilmemişse 443), path+query korunur.

## Test

`mihon-desktop-compat/src/test/kotlin/.../DesktopDomainRewriteTest.kt` (yeni, 7 test):
host eşleme + path/query korunumu, açık port korunumu, http hedefin reddi, eşlemesi olmayan host, Referer/Origin
taşıma, yabancı Referer'ın korunumu, override temizlenince eski host. Test, gerçek ağ istemcisi yerine zincirin
sonuna yakalanan bir interceptor koyuyor (modülde MockWebServer yok; mevcut `DesktopChallengeInterceptorTest`
deseniyle aynı).

**Bu test çalıştırılmadı** (aşağıya bakın).

## Doğrulama

- `git diff --stat`: 2 dosya değişti (+9/−1), 2 dosya yeni.
- `grep -rn "SourceHostRewrites" desktop-runtime desktop-app`: **BULUNAMADI** — beklenen sonuç; `SourceHostRewrites`
  `app/` içinde ve masaüstü ona bağımlı değil. Masaüstü karşılığı `HostDomainRewrites`.
- `git diff --name-only`: yalnız `mihon-desktop-compat` üretim dosyaları; Android/iOS üretim koduna dokunulmadı.

## Riskler

- **Yanlış host eşlemesi**: tablo `host -> origin` anahtarlı; bir kaynağın eski host'u başka bir kaynağın
  adresiyle çakışırsa o host'a giden tüm istekler yeni adrese gider (Android'deki tablo da aynı global davranışı
  taşır; host başına tek hedef). Tipik kullanımda kaynak başına bir host olduğundan risk düşük.
- **Referer/Origin yeniden yazımı** iOS ile aynı; sunucu bu başlıklardaki host'u bekliyorsa doğru, ama birebir
  eşleşmeyen bir imzalama şeması varsa istek reddedilebilir (mevcut iOS davranışıyla aynı sınır).
- `HostDomainRewrites.installed` global bir bayrak; aynı JVM'de iki platform örneği açılmıyor
  (`processOwner`/`claimed` kontrolü). Kapanışta false'a çekiliyor.
- Interceptor her istekte `toHttpUrlOrNull()` + map lookup yapıyor; eşleme yoksa ek maliyet yok.

## Doğrulanmayanlar

- **Derleme yapılmadı**: `mihon-desktop-compat` derlemesi `-PmihonCompatibilityDirectory` ile sağlanan
  sabitlenmiş AndroidCompat/Mihon JAR'larını ve JDK 21+ istiyor; bu ortamda Android SDK/pin dizini yok. CI'da
  doğrulanacak.
- **Test çalıştırılmadı**: yukarıdaki derleme bağımlılığı nedeniyle. `DesktopDomainRewriteTest` yalnız statik
  olarak yazıldı.
- **Uçtan uca doğrulama yok**: gerçek bir Mihon eklentisi + adres override ile canlı istek denenmedi; interceptor
  birim düzeyinde doğrulanmış mantığa dayanıyor.
