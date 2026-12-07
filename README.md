# Kataranın Su Matarası

ProjectKorra **1.12.0** + Paper **1.21.11** için su bükücülere özel matara eklentisi.

## Kurulum

1. `KataraMatarasi-1.0.0.jar` dosyasını `plugins/` klasörüne koyun. ProjectKorra zorunlu bağımlılıktır.
2. `assets/diyojen/` klasörünü zorunlu kaynak paketinize ekleyin (ayrıntılar `resourcepack/README.md` dosyasında).
3. Sunucuyu **tamamen yeniden başlatın**. `/reload` veya PlugMan desteklenmez (nedeni aşağıda).

## Oyuncu açısından

| Durum | Ne olur |
|---|---|
| Matara envanterdeyken su yeteneği kullanmak | Normal şişeler yerine **önce matara** kullanılır (envanterin herhangi bir yerinde, sol el dahil). Birden fazla matara varsa yalnızca ilki çalışır. Aksiyon çubuğunda doluluk görünür. |
| Su geri döner (Bottlebending) | Su mataraya akar, eksilen şişe geri gelir. |
| Su geri dönmez (yolda bir bloğa çarpar, 30 bloğu aşar vb.) | Matarada 1 şişe eksik kalır. |
| Matara boş | Normal su şişelerine geçilir. |
| `/matara göster` | Matara envanterdeyse karakterin beline dolanmış kemer ve sol kalçadan çapraz sarkan 3D matara görünür (herkes ve kendisi görür, sol el serbest kalır). `/matara gizle` ile kapanır. Matara envanterden çıkınca görünüm kendiliğinden kalkar. |
| Matara boşaldığında | Görünüm boş matara modeline geçer. Dolunca tekrar dolu modele döner. |
| Su kaynağına sağ tık | Matara tamamen dolar (iki elde de matara varsa ikisi birden). Su bükücü değilse uyarı alır. Ana el boş olmalı ya da kullanılmayan bir item (kılıç, blok değil) tutmalı. Ana eldeki kova, yemek gibi item'lar sağ tıkı kendisi kullanır. |
| Su bükücü olmayan biri | Matarayı taşıyabilir ve takas edebilir ama kullanamaz. |
| Ölüm | Matara normal item gibi düşer. |
| Yere düşen matara | Ateş, lav, kaktüs ve patlamada yok olmaz (kırılmaz). Normal item gibi 5 dakika sonra kaybolur. |

**Craft tarifi:** 1 şişe suyla çıkar.

```
D İ D      D = Deri
D Ş D      İ = İp
D D D      Ş = Su şişesi
```

**Komutlar:**
- `/matara göster`, `/matara gizle`: herkes.
- `/matara ver <oyuncu> [su]`: yetki `diyojen.matara.admin` (varsayılan: op). Kasa ve site entegrasyonu için konsoldan da çalışır.
- `/matara ayar <dikey|olcek|yumusatma> <değer>` ve `/matara ayar cevir`: bel görünümünü oyunda ince ayarlar (yönetici). `yumusatma` dönüş yumuşatmasıdır (tick, 0-3; önerilen 1).

**Bel görünümü için gerekli:** sunucuda **ProtocolLib** veya **PacketEvents** (hangisi varsa o kullanılır). İkisi de yoksa matara normal çalışır, yalnızca `/matara göster` kullanılamaz.

**Ayar:** `config.yml` → `kapasite: 12`

**Bel görünümü nasıl çalışır:** Sunucuda kalıcı olmayan bir ItemDisplay oluşturulur ve oyuncuyla birlikte taşınır. ProtocolLib veya PacketEvents ile oyunculara bu nesnenin oyuncuya "bindiği" bilgisi gönderilir; böylece istemcide gövdeye yapışık durur. Sunucu bunu gerçek binme saymadığı için dünya değiştiren ışınlanmalar etkilenmez. Uçarken, yüzerken, uyurken, görünmezken ve izleyici modunda gizlenir.

## Tasarım kararları

- **Su, onu harcayan yeteneğe bağlıdır.** Eklenti mataradan çıkan her suyu, onu kullanan yeteneğe (WaterManipulation, Torrent, Surge…) yazar. Bir dönüş, ancak aynı yeteneğin mataradan aldığı ve henüz dönmemiş suyu varsa mataraya gider. Yetenek bittiğinde dönmeyen su kaybolmuş sayılır; sonradan başka bir dönüşle geri kazanılamaz.
- **Matara bedavaya dolmaz.** Göl, bitki ya da normal şişeden bükülen su, Torrent dalgası ve fırlatılamayan Surge gibi matarayı kullanmadan başlayan dönüşler mataraya gitmez, PK'nin normal boş şişe davranışına kalır. Tek bir kullanımda iki dönüş başlatan yetenekler (ör. Surge) de en fazla bir şişe geri alır.
- **Aynı anda tek dönüş:** PK'de olduğu gibi bir oyuncunun aynı anda tek bir su dönüşü olabilir. Su mataraya akarken başlayan ikinci dönüş kaybolur. Bu, vanilla PK ile aynı kural.
- **Nadir istisna:** Aynı yetenekten iki örnek üst üste binerse (ör. matarayla bir WaterManipulation havadayken gölden ikinci bir WaterManipulation), biri bittiğinde öbürünün matara suyu kaybolmuş sayılabilir. Bu durumda su sadece kaybolur, hiçbir zaman çoğalmaz.
- **Yönlendirilen su:** Başka bir oyuncu matara suyunu yönlendirirse o su sahibine geri dönmez.
- **HealingWaters:** Şarj anında matara 1 azalır (şarj olmadan biten iyileştirme hiçbir şey değiştirmez). PK yetenek bitince suyu envanterdeki boş cam şişeye koyarsa su oraya aktarılmış olur. Koymazsa su mataraya geri döner. İki durumda da su çoğalmaz.
- **Bükülen su kaynak sayılmaz:** Surge duvarı, Torrent halkası gibi bükülmüş geçici suya sağ tıklamak matarayı doldurmaz.
- **PK'nin bükme kurallarına uyulur:** Chi engeli, felç, bükmenin kapalı olması ya da korunan bölge gibi PK'nin suyu döndürmediği durumlarda su mataraya da dönmez.
- **Korunan bölgeler:** PK'nin bölge koruması (WorldGuard vb.) altındaki sudan matara doldurulamaz.
- **Tarif koruması:** Matara ne craft tezgâhında ne de Crafter bloğunda prizmarin parçası yerine harcanabilir.
- **Taban item** prizmarin parçasıdır. İçilemez, yerleştirilemez, yakıt değildir. Görünüşü tamamen `item_model` ile verilir.
- Oyuncu oyundan çıkarsa uçuştaki su kaybolur.

## Teknik not: neden yeniden başlatma gerekiyor

PK şişe aramayı `WaterReturn.BOTTLE_FINDER` adlı bir `static final` alan üzerinden yapar. Eklenti açılışta bu alanı kendi sarmalayıcısıyla değiştirir (`sun.misc.Unsafe`). Java bu tür alanları çalışma sırasında sabit gibi derleyebildiği için değişikliğin sunucu açılışında yapılması gerekir. Eklenti kapatıldığında sarmalayıcı pasifleşir ve her şeyi PK'nin orijinaline bırakır, yani kapatmak güvenlidir. Ama sunucu açıkken tekrar yüklemek matarayı devre dışı bırakabilir.

Bu yöntem Java 21'de test edildi. Java 24 ve sonrasında konsolda `sun.misc.Unsafe` uyarısı görünebilir; bu uyarı zararsızdır. İleride çok yeni bir Java sürümü `Unsafe`'i kaldırırsa eklenti açılışta hata verip kendini kapatır, sunucuyu bozmaz.

## Test

Geliştirme sırasında PK'nin şişe ve dönüş akışını taklit eden bir simülasyonla 38 senaryo test edildi: su çoğaltma ve kaybolma durumları, Torrent dalgası, fırlatılamayan Surge, yönlendirilen su, HealingWaters'ın tüm durumları ve envanterdeki çoklu matara.

## Depo yapısı

| Klasör | İçerik |
|---|---|
| `plugin/` | Eklenti kaynak kodu (Maven). Derlemek için sunucudaki ProjectKorra 1.12.0 jar'ını `plugin/libs/ProjectKorra-1.12.0.jar` olarak koyup `mvn package` çalıştırın. |
| `resourcepack/` | Kaynak paketi dosyaları. `assets/diyojen/` klasörü sunucunun zorunlu paketine eklenir. |
| `tools/` | 3D bel modelini üreten ve yerleşimini karakter modeli üzerinde önizleyen Python betikleri. |
