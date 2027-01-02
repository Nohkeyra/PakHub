# Standard reka bentuk PakHub

Dokumen ini ada dua jenis isi:

- **Rekod rupa sekarang** (bahagian 1, 2, 3, 4 dan 6): supaya semua halaman sepadan. Ia bebas berubah bila-bila masa Noh mahu, dan tidak boleh menjadi alasan untuk menolak atau mengecilkan permintaannya.
- **Mutu yang kekal** (bahagian 5, 7, 8 dan 9): keadaan komponen, kebolehcapaian, banding gambar dan ujian. Ia berlaku pada apa-apa rupa.

Kod ialah sumber nilai. Bila `StandardTest` gagal selepas perubahan yang diminta, kemas kini dokumen ini; jangan patah balik ke rupa lama.
Semua komponen dalam semua keadaan ada dalam dua gambar: `app/src/test/screens/standard-gelap.jpg` dan `standard-cerah.jpg`.

## 1. Rupa sekarang

- Batik, Jawi, tulisan jenama Uncial Antiqua. Hiasan di kepala halaman, panel emas dan hujung halaman, bukan di belakang senarai atau angka.
- Di kaki halaman, di atas bar bawah: lukisan kisah Noh dari hujung ke hujung (tablet, bungkus, rider, dewan; `storyFoot`), satu warna, pudar, selepas isi.
- Satu panel emas untuk perkara terpenting dan satu butang emas utama bagi setiap halaman. Dalam tema gelap, panel emas berakhir dengan merah bara di sudut kanan bawah (`GoldEmber`), dan tajuk widget ikut sama (`widget_header_dark`). Pada butang dan status, merah bermaksud bahaya.
- Kad tanpa garis. Latar, kad dan kotak isi dibezakan dengan tiga tona. Hidangan timbul keluar dari kadnya, angka tebal (`figure()`).
- Satu gambar, satu nama dan satu ayat ialah kad terapung (`DishPopUp`), bukan satu skrin.
- Setiap hidangan dan minuman (73) terbuka di atas kad itu sebagai gambar Google AI Studio Noh, dengan animasinya (1 Jan 2027: "Pakai exploded dari google ai studio punya"; `feature/dish3d/DishExploded.kt`, sama seperti Wawasan Hub): kad turun, bahan paling atas naik dahulu dan pulang terakhir, lurus tanpa berpusing, mula dan berhenti perlahan ("Buat nampak smooth je perjalanannya"), minuman mengalir keluar dari gelasnya. Gambar menu ialah hidangan daripada gambar terbuka itu sendiri. Empat belas hidangan ada gambar penuh dan gambar tanpa lauk (`exploded/plates.json`, dalam fail gambar hidangan itu sendiri, `ExplodedPlate.kt`): bahannya meninggalkan tempatnya di pinggan dan tempat itu kosong sehingga ia pulang. Bila terbuka semuanya terapung dan condong mengikut telefon. Bila ditutup, semuanya masuk semula dahulu dan hidangan kembali ke menu. Tiada pusing atau seret dengan jari. Tiada nama dalam gambar; bahannya disenaraikan pada kad untuk tetamu yang ada alahan. Ini menggantikan gambar yang terurai dengan nama di kiri dan kanan, dan telur yang merekah. Hidangan tanpa gambar itu masih boleh terurai daripada `tools/dish_pieces`.
- Peta 3D: arang dalam tema gelap, krim dalam tema cerah, jalan putih; kuning atau jingga hanya untuk rider, dan dalam peta tempahan hanya untuk papan tanda dan bangunan yang dipilih.
- Peta tempahan (`PlacePicker`): papan tanda majlis bertiang dengan nama tempat di atasnya, bukan pin. Peta kecil dengan senarai bernombor; peta besar bila digerakkan dengan jari. Seluruh bangunan yang dipilih menyala, termasuk kubah dan menara; papan berdiri di atas bumbungnya, dan peta undur sehingga seluruh bangunan nampak. Butang peta dalam borang ialah peta itu sendiri (`MapStrip`), dan mengecil selepas dipilih. **Jangan tiru WhatsApp** (Noh, 25 Dis 2026: "janganlah tiru whatsapp punya visual bulat²").
- Pratonton tempahan (`OrderPreview`) ialah kad yang sama, satu halaman bagi setiap hidangan. Terurai sendiri bila berhenti, bercantum sebaik sahaja ia bergerak keluar, bercantum bila ditutup. Tiada langkah tambahan sebelum itu.

Pernah dicuba dan dibuang oleh Noh. Jangan dipulangkan sendiri, kecuali Noh minta:

- Bunga batik sebagai hiasan sudut atau kepala halaman, dan batik besar yang pudar di belakang isi.
- Bunyi sentuhan dan tetapan warna aksen.
- Kotak kraft, mangkuk kertas, meja dan dewan 3D dalam pratonton, dengan butang buka dan tutupnya.

Skrin selamat datang (Noh, 29 Dis 2026):

- Dinding di belakang segala-galanya: plaster krim dengan daun palma hijau di sudut kiri atas (cerah), dinding malam (gelap). Logo daripada lukisan Noh digantung di dinding dengan bayang (cerah) atau neon dengan cahayanya (gelap), kecil seperti dipandang dari jauh.
- Dua ikon biasa tanpa bulatan di atas: bahasa di kiri, tema di kanan, dengan cahaya atau bayang lembut di belakang. Tiada ikon gear; "Bantuan dan tetapan" ialah teks kecil di bawah "Log masuk".
- Kain batik di kaki menipis ke dinding (`WelcomeClothFoot`). Dalam mod cerah ia lebih lembut, paling lembut di belakang butang, dan dicerminkan supaya lambang merah tidak kelihatan. Batik gelap sama seperti dahulu. "Log masuk" bergaris tepi dalam mod cerah.

## 2. Warna (`ui/theme/Color.kt`)

| Peranan | Gelap | Cerah |
|---|---|---|
| Latar | #1C1716 | #FBF1E1 |
| Kad | #2A2322 | #FFFDF8 |
| Kotak isi | #393130 | #F3E7D5 |
| Garis | #453C3A | #E6D8C3 |
| Tulisan | #FFF8EC | #211A19 |
| Tulisan malap | #CBBFAF | #665850 |
| Isi jenama | #FFB02E | #FF6B00 |
| Tulisan jenama | #FFB02E | #A84300 |
| Siap | #81C784 | #256B2A |
| Belum siap | #FFB59A | #A33A12 |
| Bahaya | #FF8A80 | #BA1A1A |

- Skrin selamat datang sahaja: ikon #963E08 dalam mod cerah (`WawasanWelcomeInk`), garis "Log masuk" #C4A070 (`WawasanWelcomeEdge`).
- Skrin mengambil warna daripada `MaterialTheme.colorScheme` dan `WawasanTheme.colors`, tidak menulis kod warna sendiri.
- Isi jenama hanya untuk mengisi butang dan pilihan. Untuk tulisan dan ikon, guna tulisan jenama.
- Merah hanya untuk memadam, menamatkan, membatalkan dan ralat.

## 3. Tulisan (`ui/theme/Type.kt`)

| Gaya | Saiz / baris | Untuk |
|---|---|---|
| `headlineLarge` | 28 / 36 | Tajuk halaman utama |
| `headlineMedium` | 24 / 32 | Tajuk halaman di bawah halaman lain |
| `titleLarge` | 20 / 28 | Tajuk bahagian |
| `titleMedium` | 16 / 24 | Tajuk baris |
| `titleSmall` | 14 / 20 | Cip, segmen, baris padat |
| `bodyLarge` | 16 / 24 | Teks dalam kotak isi |
| `bodyMedium` | 14 / 20 | Teks badan |
| `bodySmall` | 13 / 18 | Keterangan |
| `labelLarge` | 15 / 20 | Butang |
| `labelMedium` | 12 / 16 | Status dan tag |

Angka yang penting guna `figure()`, empat saiz sahaja. Nombor RW dan QT guna `asCode()`.

| Angka | Saiz |
|---|---|
| `SMALL` | 16 |
| `MEDIUM` | 24 |
| `LARGE` | 32 |
| `HERO` | 52 |

### Tarikh, masa dan perkataan

- Satu bentuk tarikh di skrin, sama seperti Pu: "14 Jan 27" (`SHORT_DAY`), hari boleh berada di depannya. Dengan masa: "14 Jan 27 · 2:30 PM" (`formatMoment`). Senarai hari terdekat boleh tinggalkan tahun ("14 Jan").
- Masa sentiasa "2:30 PM" (`formatTime`, `malaysiaClock`). Widget kekal 24 jam kerana ruangnya sempit.
- DD/MM/YYYY hanya untuk dokumen dan surat.
- Satu nama untuk satu benda, dalam dua bahasa: PIC, Payment Advice, konsolidasi (BM), majlis, e-mel (BM) dan email (English).

## 4. Jarak dan bucu

- Semua jarak gandaan 4dp. Lazimnya: 4 dan 8 dalam satu kumpulan, 12 antara baris, 16 dalam kad, 20 di tepi halaman, 24 antara bahagian.
- Bucu: 8, 12, 16, 24, 32 (`WawasanShapes`), dan 28 di atas bar bawah dan helaian (`WawasanSheetShape`). Butang dan cip bulat penuh.
- Baris dengan tajuk dan nilai guna `EndsRow`, supaya nilai turun ke bawah bila tulisan besar.

## 5. Komponen dan keadaannya (`core/designsystem`)

| Komponen | Keadaan yang wajib |
|---|---|
| `Button`, `SoftButton` | Sedia, ditekan, mati, sibuk, siap (`ActionStep`) |
| `WawasanField`, `WawasanSearch` | Kosong, berisi, sedang ditaip, salah dengan sebab |
| `WawasanChip`, `WawasanSegments` | Dipilih, biasa |
| `WawasanSwitch` | Hidup, tutup, mati |
| `BusyMark` | Menunggu; dengan nama bila tiada teks di sebelahnya |
| `StatusWord` | Lima nada; warna sentiasa bersama perkataan |
| `ErrorNotice` | Dengan atau tanpa "Cuba lagi" |
| `ConfirmDialog` | Biasa, bahaya |

Setiap halaman yang mengambil data ada empat keadaan: memuatkan (`SkeletonCards`), kosong, gagal, berisi.

- Tindakan yang memadam atau menamatkan sesuatu bertanya dahulu.
- "Siap" keluar hanya selepas server mengesahkan.
- Apa yang ditaip tidak hilang bila sesuatu gagal.

## 6. Gerakan (`WawasanMotion`)

| Token | Masa | Untuk |
|---|---|---|
| `INSTANT` | 80 ms | Sesuatu keluar |
| `QUICK` | 160 ms | Warna, tanda, bahagian kecil |
| `STANDARD` | 300 ms | Bahagian, halaman, helaian |
| `LARGE` | 480 ms | Sesuatu yang bergerak atau membesar merentas halaman |
| `GRAND` | 900 ms | Satu detik istimewa, sekali |
| `LOOP` | 1400 ms | Satu pusingan menunggu atau rider bergerak |
| `AMBIENT` | 4000 ms | Cahaya perlahan yang tidak meminta perhatian |

- `settle()` untuk tekan, tanda dan hidangan dipilih. `celebrate()` hanya untuk tempahan yang dihantar.
- Gerakan menunjukkan dari mana sesuatu datang atau apa yang berubah. Kalau tidak, jangan gerakkan.
- Pembuka (`feature/opener`) ialah satu-satunya gerakan yang lebih panjang daripada `GRAND`: lebih kurang 3.7 saat, sekali sehari, dan satu sentuhan menghabiskannya. Halaman dimuatkan di bawahnya pada masa yang sama. Bulatan dilukis, diisi, huruf ditulis, warna masuk, kemudian pandangan zum masuk ke dalam ikon dan keluar di halaman depan (Noh, 30 Dis 2026). Bentuk huruf dan warna datang daripada fail ikon; `raw/icon_strokes.txt` hanya menyimpan jalan pen. Skrin pembuka Android kosong, supaya ikon tidak nampak siap sebelum dilukis.
- Setiap perubahan mesti jelas tanpa gerakan. Gerakan berhenti bila animasi telefon ditutup.
- Tiada bunyi, kecuali pembuka: bunyi pensel daripada video Noh (`raw/opener_pencil`), diam bila telefon senyap atau bergetar atau bila ditutup dalam Tetapan, dan berhenti bila disentuh. Getar hanya bila sesuatu siap atau dipilih.

## 7. Kebolehcapaian

- Kontras tulisan sekurang-kurangnya 4.5:1 dalam dua tema (`ContrastTest`).
- Semua yang boleh ditekan ada nama dan jenis kawalan. Kawasan sentuh 48dp; yang kelihatan tidak kurang daripada 32dp.
- Pada telefon kecil (320dp), tablet, tulisan 150% dan 200%: tiada perkataan pecah, tiada butang atau tajuk terpotong, tiada apa di luar skrin.
- Nama dalam baris boleh dipendekkan hanya jika halaman di belakangnya menunjukkan nama penuh.
- Ralat dan hasil dibaca TalkBack bila ia muncul (`announced()`).
- Semakan automatik tidak menggantikan TalkBack sebenar. Ciri baharu yang besar didengar sekali di telefon.

## 8. Banding gambar

1. Setiap skrin baharu ada gambar gelap dan cerah. Halaman utama juga masuk `EveryScreenSizeTest`.
2. **Banding gambar memberi amaran sahaja** (Noh, 25 Dis 2026, mulai 1.34.0: "Ya, amaran sahaja"). Gambar yang lain atau belum ada rujukan tidak menggagalkan ujian dan tidak menahan versi. Amaran dan gambarnya ada pada larian GitHub (ringkasan dan fail `screens-changed`). Semua semakan lain, termasuk harga, order, invois dan TalkBack, tetap menahan versi.
3. Baca amaran itu sebelum menggabungkan. Bila rupa berubah tanpa disengajakan: baiki kod. Jangan luluskan gambar.
4. Bila perubahan memang diminta dan sesi boleh menjalankan ujian sendiri: jalankan `./gradlew :app:testDebugUnitTest -Pscreens=approve`. Gambar "sebelum | sekarang" keluar dalam `app/build/screens-changed`.
5. Gambar baharu menjadi rujukan selepas Noh setuju dengan rupanya, dan dicatat dalam jadual di bawah. Versi tidak menunggunya: Noh melihat skrin sendiri dalam app.
6. GitHub tidak boleh meluluskan gambar.
7. Peta, adegan 3D dan widget sebenar dilihat di telefon; banding gambar tidak menjaganya.

| Versi | Gambar | Diluluskan |
|---|---|---|
| 1.23.3 | Semua gambar, dibuat selepas perubahan 1.23.2 dan 1.23.3 | Noh, 24 Dis 2026 |
| 1.23.4 | `13A`, `13B` (nota belum disimpan, nota berubah), gelap dan cerah | Noh, 24 Dis 2026 |
| 1.24.0 | `00A`, `00B`, `00C` (pembuka: berus, huruf, siap) | Noh, 24 Dis 2026 (contoh bergerak) |
| 1.24.1 | Semua halaman dengan panel emas, tema gelap (panel bara). Tajuk widget juga, 25 Dis 2026 | Noh, 24 Dis 2026 |
| 1.25.0 | Utama admin: tempahan terdekat, status penghantaran hari ini, jumlah belum dibayar | Noh, 25 Dis 2026 |
| 1.25.1 | Kad hidangan `2-hidangan-*`, `saiz/*-hidangan` | Noh, 25 Dis 2026 (gambar contoh) |
| 1.26.0 | Kad terurai `2-hidangan-terurai*` (kad dan nama sahaja; bahan 3D dilihat dalam gambar emulator `16-dish-*`) | Noh, 24 Dis 2026 (contoh bergerak Nasi Lemak Ayam Goreng) |
| 1.26.1 | Menu dan kad `2-menu*`, `2-hidangan-*`: hanya gambar Soto Ayam berubah (kini ada kacang) | Noh, 24 Dis 2026 (gambar daripada Noh sendiri) |
| 1.26.2 | Buka dan tutup kad, Daging Masak Merah dalam 3D: gambar rujukan tidak berubah (gerakan dan bahan 3D dilihat dalam gambar emulator `16-dish-*`) | Noh, 25 Dis 2026 (contoh bergerak Daging Masak Merah) |
| 1.26.2 | Tetapan `3A-*`, `3B-*`, `saiz/*-tetapan`: hanya "PakHub versi" menjadi "Wawasan✘Order versi" | Noh, 25 Dis 2026 ("PakHub tu nama pada repo je") |
| 1.26.2 | Pratonton tempahan `8-pratonton*`; Semak `4-semak*` tanpa butang 3D; Menu dan kad `2-*`: ikon mata pada butang pratonton | Diminta Noh, 25 Dis 2026 ("gantikan konten order preview"); gambar siap dihantar dan dipersetujui Noh, 25 Dis 2026, bersama butang "Lokasi saya" pada peta |
| 1.31.0 | Semua yang disiapkan sebagai 1.28.0 hingga 1.30.0: batal dan caj `34-*`, `35*`; peti mesej dan loceng `32-*`, `33-*`, `saiz/*-mesej`; cadangan syarikat `36-*` (kod sahaja); PDF kolektor `37-*`; profil `15-*`, `saiz/*-profil`; Lagi `18-*`, `1C-*`; borang `3-butiran`, `7-kalendar`; butiran tempahan `21-*`, `22-*`, `25-*`, `26-*`, `29-*` hingga `31-*`; Utama `19-*`, `saiz/*-utama-*`. Bantuan kekal seperti 1.27.0 | Noh, 25 Dis 2026 ("Setuju") |
| 1.31.0 | Menu dan kad `2-*`: Mee Kari tanpa kerang; tiada Laksa Johor dalam Sarapan, sama seperti Pu | Noh, 25 Dis 2026 ("Setuju") |
| 1.31.0 | Hantar mesej: `1P-*` hingga `1U-*`, `saiz/*-hantar-mesej`; `23-tempahan-lagi-*` (satu baris baharu di atas). Diringkaskan selepas teguran Noh: satu ayat pendek, mesej lama terlipat. Saiz lain ialah skrin yang sama | Noh, 25 Dis 2026 ("Setuju", untuk versi ringkas) |
| 1.32.0 | Pilih tempat majlis: `41-peta-*`, `42-majlis-*`, `3-butiran` (jalur peta), `saiz/*-peta-*`, `saiz/*-majlis-di-mana`; seluruh bangunan menyala dan papan nama di atas bumbung (dilihat dalam gambar emulator `14-venue-*`). `1-majlis` tanpa notis 60 pax; `7-kalendar` hanya borang di belakangnya berubah | Noh, 25 Dis 2026 ("Setuju", gambar emulator dua tema) |
| 1.33.0 | Kuih ikut pcs: `2-menu-kuih*`, `4-semak-kuih`, `saiz/*-menu-kuih`. Tajuk langkah 1 borang menjadi "Order" dalam dua bahasa: `1-majlis` | Noh, 25 Dis 2026 ("Keluarkan", helaian lama di sebelah baharu; "Order dua-dua") |
| 1.34.0 | E-mel kewangan: `15A-*`, `15B-*`, `15-profil*`, `saiz/*-profil`; borang `3-butiran*`, `3P-*` hingga `3R-*`; `10A-harga-emel-kewangan`; butiran tempahan `22-*`; semak invois `29A-*`, `29B-*`. Kotak biasa dalam semua keadaan; hanya ikon "Disahkan" menyala hijau neon | Noh, 25 Dis 2026 ("Keluarkan", helaian lama di sebelah baharu; "kekalkan icon menyala sahaja") |
| 1.35.0 | Ingatan bayaran 30 hari: `17B-*`, `29C-*`, `29D-*` | Noh, 25 Dis 2026 ("Ya keluarkan dengan ayat itu sekali", helaian gambar). Fail rujukan belum disimpan, jadi larian memberi amaran |
| Selepas 1.35.221 | Selamat datang `16-*`, `1F-*`, `saiz/*-selamat-datang` (dinding, logo kecil, dua ikon biasa, batik lembut) | Noh, 29 Dis 2026 ("Nak A lah", gambar contoh) |
| Selepas 1.35.221 | Selamat datang `16-*`, `1F-*`, `saiz/*-selamat-datang`: hanya "Katering halal di Putrajaya sejak 1986" menjadi "Est. Since 1986" (ayat lama tidak benar) | Noh, 2 Jan 2027 ("betulkan teks 1986 di skrin welcome app") |

## 9. Sebelum ciri baharu dianggap siap

- [ ] Komponen datang dari `core/designsystem`. Komponen baharu dialu-alukan dan masuk ke situ dan ke dalam `StandardTest`, bukan dalam skrin.
- [ ] Empat keadaan halaman ada, dan setiap kegagalan ada jalan keluar.
- [ ] Senario buruk diuji, bukan senario biasa sahaja: rangkaian terputus, app ditutup, dua peranti serentak, server lambat atau tidak menjawab. Contoh: `CalendarNotesTest`.
- [ ] Butang baharu masuk `ButtonsTest`, teks dalam BM dan English.
- [ ] Gambar dua tema dilihat oleh sesi yang membuatnya, dan amaran banding gambar dibaca. Noh melihat skrin dalam app; versi tidak menunggu gambarnya diluluskan.
- [ ] GitHub hijau pada commit terakhir, termasuk telefon maya.
- [ ] Perkara yang hanya boleh diuji di telefon ditulis dengan jelas, bukan dianggap siap.

Mutu yang kekal berubah hanya bila Noh sebut dengan jelas. Rupa berubah bila Noh minta. Ubah kod, dokumen ini dan gambar dalam commit yang sama.
