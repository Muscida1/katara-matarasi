# Kataranın Su Matarası – Kaynak Paketi

Minecraft **1.21.11** için. Bütün dosyalar `diyojen` isim alanında olduğu için mevcut paketle çakışmaz.

## Mevcut zorunlu pakete ekleme

`assets/diyojen/` klasörünü olduğu gibi paketinizin `assets/` klasörüne kopyalayın.

| Dosya | Görev |
|---|---|
| `items/katara_matarasi.json` | Dolu matara (envanter ve el, 2D çizim) |
| `items/katara_matarasi_bos.json` | Boş matara (envanter ve el, 2D çizim) |
| `items/katara_matarasi_bel.json` | `/matara göster` ile beldeki 3D kemer ve matara |
| `models/item/*.json` | Modeller |
| `textures/item/*.png` | Dokular (64×64 matara çizimleri, 32×32 bel modeli dokusu) |

`pack.mcmeta` sadece bu klasörü tek başına test etmek içindir, ana pakete kopyalamayın.

Eklenti matarada su varken item'a `diyojen:katara_matarasi`, su bitince `diyojen:katara_matarasi_bos` modelini verir. Bel görünümünde `diyojen:katara_matarasi_bel` kullanılır.

## Bel modeli

`katara_matarasi_bel.json`, bele dolanan kemer, önde metal toka, sol kalçada çapraz sarkan boynuz matara (ince ağızlık ve mantar, kalınlaşan çizgili gövde, geniş metal ağız) ve iki askıdan oluşur. Model `tools/bel_model.py` ile üretilir; yerleşim oyuncu modelinin piksel ölçülerine göre `tools/bel_kemer.py` içinde tanımlıdır.

`onizleme.png` el ve envanterdeki 2D çizimleri, `bel_onizleme.png` ise bel modelinin karakter üzerindeki yerleşimini gösterir.

## Boş görünüm için alternatif

`alternatif/katara_matarasi_bos.png`, dolu çizimden türetilmiş boş sürümdür: aynı duruş, su yerine mantar kapak. Kullanmak için `textures/item/katara_matarasi_bos.png` üzerine kopyalayın.
