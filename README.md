# Payout Mod (Fabric 1.21.11, client-side)

- `/payout` : tab listesindeki herkese sırayla `/pay isim 1` gönderir.
- `/announce` (veya `/anounce`) : aç/kapa. Açıkken her 30 saniyede bir 30 varyasyondan biri sohbete yazılır.
- `/start`  : aç/kapa. Açıkken sana `/pay` ile para gelirse orana göre geri ödeme yapar.

## GitHub'da derleme
1. Bu klasörü bir repoya yükle (push).
2. Actions sekmesi -> Build -> çalışan işlemin sonunda **Artifacts > payoutmod** içinden jar'ı indir.
3. Jar'ı `mods` klasörüne at (Fabric API gerekli).

Gelen para mesajı formatı farklıysa `PAID_PATTERN` regex'ini düzenle.
