# Pelan PakHub: Wawasan Hub sebagai app Android native

**Matlamat:** app yang berfungsi sama seperti APK Wawasan Hub (repo `Nohkeyra/Pu`), ditulis penuh dalam Kotlin dan Jetpack Compose.

**Cara:** PakHub guna server Render dan projek Firebase yang sama. Tiada logik server disalin. Semua tulisan data melalui API server, tidak terus ke Firestore. `AGENTS.md` dalam Pu kekal sebagai rujukan peraturan perniagaan.

**Rujukan skrin dan peraturan:** Pu versi 1.3.443 (`debbbfe`, 21 Disember 2026).

## Status

| Fungsi Pu | PakHub |
|---|---|
| Log masuk Google | Siap, belum diuji di telefon |
| Log masuk, daftar dan lupa kata laluan dengan e-mel | Siap |
| Log masuk dengan kod 6 digit melalui e-mel, tanpa kata laluan; Google di atas, kata laluan di sebalik pautan, sama seperti Pu. Tetamu yang tekan hantar log masuk, kemudian terus kembali ke tempahannya. E-mel belum sah dan padam akaun tanpa kata laluan juga guna kod (1.27.0) | Siap, belum diuji di telefon; perlu server Pu dengan `/api/auth/email-code` |
| Senarai order, PDF invois dan sebut harga | Siap |
| Pembatalan sama seperti Pu: admin yang putuskan (batal tanpa caj, batal dengan caj, atau teruskan tempahan), pelanggan nampak amaran kos dan boleh minta sehingga 10 jam sebelum majlis, selepas itu telefon. Tolak tempahan dengan atau tanpa sebab; pelanggan nampak sebabnya. Ingatkan restoran juga untuk tempahan Diluluskan. Ambil sendiri tidak minta alamat. E-mel PETRONAS Collector hanya selepas admin sahkan, boleh lampir PDF. E-mel invois yang gagal keluar di Utama admin (1.28.0) | Siap, belum diuji di telefon; perlu server Pu dengan PR 232 dan 233 |
| Tukar status, tanda bayar, peringkat penghantaran | Siap |
| Peti mesej pelanggan: loceng di Utama dengan bilangan mesej baharu, senarai yang sama seperti Pu daripada server (`/api/inbox`) (1.30.0) | Siap, belum diuji di telefon; perlu server Pu dengan PR 235 |
| Hantar mesej kepada pelanggan (1.31.0): dalam tempahan admin, **Lagi > Hantar mesej**. Tulis, semak, hantar; mesej pergi sebagai notifikasi dan kekal dalam peti mesej, dan pelanggan membalas di WhatsApp restoran. Bukan sembang dua hala. Server (`/api/admin/orders/{id}/messages`) yang menentukan penerima. Kunci mesej kekal bersama ayatnya, jadi hantar semula selepas tiada jawapan tidak sampai dua kali | Siap, belum diuji di telefon; perlu server Pu dengan mesej tempahan |
| E-mel dan WhatsApp invois, Payment Advice | Siap |
| E-mel kewangan (1.34.0): pelanggan pejabat isi sekali sahaja e-mel bahagian kewangan, dalam borang atau profil. Server Pu menghantar satu permintaan, dan pihak kewangan tekan Terima atau Tolak. Selepas diterima, ikon "Disahkan" menyala hijau neon (kotaknya kekal biasa) dan invois ke sana, salinan kepada pelanggan. Sebelum itu invois ke pelanggan seperti biasa. Satu nilai yang sama dengan Pu; hanya server menulisnya (`POST /api/finance-email`), app ini hanya membaca jawapannya (`FinanceOffice`, sama dengan `src/lib/financeEmailApproval.ts`). Tidak dikaitkan dengan log masuk dan tidak dicetak pada invois | Siap, belum diuji di telefon; perlu server Pu dengan e-mel kewangan |
| Ingatan bayaran (1.35.0): invois yang belum dibayar 30 hari muncul di Utama admin, dan butiran tempahannya ada satu baris untuk membuka e-mel ingatan yang sudah siap. **Admin yang menekan hantar**, tiada yang dihantar sendiri. Peraturan yang sama dengan Pu (`PaymentReminder`, `src/lib/paymentReminder.ts`); server menyemak sekali lagi sebelum e-mel keluar, jadi pelanggan yang sudah bayar tidak diingatkan | Siap, belum diuji di telefon; perlu server Pu dengan ingatan bayaran |
| Tempahan 4 langkah, simpan draf, hantar semula | Siap, belum diuji di telefon |
| Borang, profil dan bantuan sama seperti Pu: senarai 135 syarikat PETRONAS (kod hanya untuk nama rasmi yang tepat, nama yang hampir sama ditanya), alamat bil terisi bila pilih syarikat dan disimpan ke profil, tempah semula menyimpan hidangan yang sudah tiada sebagai teks, Attn (nama ketua; pelanggan ialah PIC) dan lokasi utama dalam profil, WhatsApp dalam Lagi. Alamat, telefon dan waktu operasi sengaja tiada dalam Bantuan: sudah ada di laman web (Noh, 25 Dis 2026). Tarikh sehingga 31 Dis 2027, tarikh lepas dimalapkan. Masalah pada borang disebut sekali, di sebelah medannya. Butiran tempahan menunjukkan set box atau bufet, pax setiap waktu dan jabatan (1.29.0) | Siap, belum diuji di telefon |
| Pelanggan minta batal, ingatkan restoran | Siap, belum diuji di telefon |
| Tetapkan harga dan bil (keluarkan RW) | Siap, belum diuji di telefon |
| Invois konsolidasi, mod bil setiap klien | Siap, belum diuji di telefon |
| Versi invois: tarikh, jumlah dan PDF setiap versi (1.11.0) | Siap, belum diuji di telefon |
| Eksport beberapa invois dalam satu PDF | Tidak dibina berasingan: server Pu hanya memberi PDF ini untuk tempahan dalam satu invois konsolidasi, dan PDF yang sama terbuka daripada mana-mana satu tempahan itu |
| Urus menu | Siap, belum diuji di telefon |
| Kalendar dan nota | Siap, belum diuji di telefon |
| Push notification | Siap, belum diuji di telefon |
| Profil boleh diubah, ulang order, padam akaun | Siap, belum diuji di telefon |
| Tetamu boleh lihat menu, cap jari, hantar semula e-mel pengesahan | Siap, belum diuji di telefon |
| Peta lokasi, jejak rider, mod "Dalam perjalanan" | Siap, belum diuji di telefon |
| "Dalam perjalanan" berkelompok (hidangan sama, 60 minit berikutnya), tambah 4 jam kongsi lokasi (juga dari notifikasi), tukar tempahan yang dikongsi, telefon dan WhatsApp pelanggan (1.10.0) | Siap, belum diuji di telefon |
| Widget skrin utama: Order! Order!, Respond dan Set Price seperti Pu, ikut tema dan bahasa app. Tekan baris buka tempahan dalam app. Pelanggan nampak Order! Order! sahaja (1.7.0) | Siap, belum diuji di telefon |
| Tetapan setiap widget (tekan lama, ikon pensel): gaya Pejal atau Kaca, kelegapan, baris kedua, waktu, samakan semua (1.8.0) | Siap, belum diuji di telefon |
| Gaya widget Kaca kabur: kertas dinding dikaburkan di belakang tempahan (1.9.0). Tiada dalam Pu; Noh minta | Siap, belum diuji di telefon |
| Batik, jawi, gerakan, kunci dan widget lebih selamat | Siap, belum diuji di telefon |
| Batik kain penuh: kepala "Lagi", skrin kunci, selamat datang, tempahan dihantar, hujung Utama admin. Bunga batik vektor dibuang atas permintaan Noh (1.23.1). Batik bunga raya yang malap dibuang; gantinya baris hidangan "Teringin yang mana?" di Utama pelanggan | Siap, belum diuji di telefon |
| Kemasan reka bentuk 1.5.0: kontras tema cerah, satu gaya butang dan tajuk, jarak kad, pautan sebaris, satu format RM, satu perkataan setiap status | Siap, belum diuji di telefon |
| Paparan diringkaskan 1.5.1: butiran tempahan satu baris satu maklumat, kad Dokumen, Urus menu, Lagi, kalendar dan langkah tempahan lebih rapat, sasaran jari kekal 48dp | Siap, belum diuji di telefon |
| Suis cerah/gelap di kanan atas setiap halaman (1.5.2) | Siap, belum diuji di telefon |
| Lokasi tersimpan dalam Tempah langkah 3 dan Profil, senarai yang sama dengan web (1.6.0) | Siap, belum diuji di telefon |
| Butang "Lokasi saya" pada peta tempahan, seperti Pu (1.26.2). Dulu tertinggal; Noh yang perasan (25 Dis 2026) | Siap, belum diuji di telefon |
| Pilih tempat majlis (1.32.0): jalur peta dalam borang yang mengecil jadi peta kecil selepas dipilih, helaian "Majlis di mana?" (carian, lokasi tersimpan, guna ayat sendiri), peta papan tanda: kecil = pilih daripada 5 tempat bernama berdekatan, besar = letak sendiri. **Beza dari Pu:** nama tempat boleh diubah tanpa membuang pin; carian tidak mengubah borang sehingga satu tempat dipilih. Nama tempat datang daripada peta (OpenStreetMap), jadi tempat yang tiada di situ perlu ditaip | Siap, belum diuji di telefon |
| Notis minimum 60 pax (1.32.0): keluar sebaik sahaja Sabtu, Ahad atau cuti umum dipilih dan bilangan kurang, bukan sentiasa di langkah 1. **Beza dari Pu** (Pu sentiasa menunjukkannya), pilihan Noh, 25 Dis 2026. Peraturannya sama | Siap |
| Audit dengan app demo berdata rekaan di Revyl dan emulator (1.26.2, 25 Dis 2026). Dibetulkan: tab Lagi terpotong bila telefon melintang, nombor lama tidak diganti bila menaip, tempahan tanpa internet dikata "mungkin sampai", nama lama pada halaman log masuk, "1 orders", perkataan teknikal di Semakan server, tulisan TalkBack rosak dalam Inggeris | Siap. Log masuk Google, notifikasi, cap jari, GPS rider, widget dan bil sebenar tidak dapat diaudit begitu |
| Tempah semula di Utama pelanggan; Dokumen ikut tarikh; angka menunggu pada ikon Dokumen (admin) (1.6.0) | Siap, belum diuji di telefon |
| Leret kad Dokumen: kanan WhatsApp, kiri bayaran, sentiasa minta sahkan (admin) (1.6.0) | Siap, belum diuji di telefon |
| Kad hidangan tunjuk gambar dan nama sahaja; tekan lama untuk keterangan (1.6.1) | Siap, belum diuji di telefon |
| Skrin selamat datang | Siap, belum diuji di telefon |
| APK lebih kecil: kod dan gambar yang tidak dipakai dibuang masa APK dibina (R8, 1.18.0). JSON dibaca oleh kod yang dijana sahaja; `ApiAdaptersTest` semak setiap jenis | Siap, belum diuji di telefon |
| Audit setiap fail (1.18.0): admin kekal admin bila server lambat atau skrin berpusing; log keluar semua peranti kemas telefon hanya selepas server sahkan; padam akaun turut buang PDF, makluman dan kongsi lokasi; simpan profil tidak lagi tersangkut tanpa internet; pemapar PDF selamat bila halaman ditukar laju; Dokumen kekal di tempatnya bila kembali; notifikasi rider ikut bahasa app; masalah e-mel invois ditunjuk kepada admin seperti Pu | Siap, belum diuji di telefon |
| Selepas log keluar, salinan data Firestore dalam telefon dipadam bila app dibuka semula (`SignedOutCache`) | Siap, belum diuji di telefon |
| Kemas kini dalam app (1.22.0): tawaran versi baru bila app dibuka, sekali bagi setiap versi; "Semak" di Tetapan; muat turun disemak, kemudian pemasang Android dibuka; versi terlalu lama wajib dikemas kini. APK di repo awam `Nohkeyra/Wawasan-order` | Siap, belum diuji di telefon |
| Halaman admin "Updates" Pu (terbit versi) | Tidak dibina: bina di `main` menerbitkan sendiri, nota versi dalam `release.json` |
| Cuaca pada masa penghantaran, satu baris dalam helaian tempahan (1.22.0): 9 hari ke depan, hanya untuk penghantaran yang belum sampai. **Tiada di Pu.** Data MET Norway (`api.met.no`, percuma juga untuk perniagaan, tanpa kunci); koordinat dibundarkan ke kira-kira 1 km | Siap, belum diuji di telefon |
| Peta 3D (1.22.0): bangunan naik ikut ketinggian, boleh pusing dan condong. Gelap = tona arang, jalan putih atau kelabu, rider kuning; cerah = krim, jalan putih, rider oren. **Sengaja lain dari Pu**, pilihan Noh (24 Dis 2026). Enjin MapLibre, data OpenFreeMap (percuma, tanpa kunci); warna di `OrderMap.kt`, bentuk di `assets/map/style.json`. Butang Lokasi saya dan peta dicuba dalam emulator dengan GPS tiruan (25 Dis 2026); GPS sebenar hanya telefon boleh mengesahkannya | Siap, belum diuji di telefon |
| Konflik harga: harga yang server tolak kerana tempahan sudah berubah; di "Perlu tindakan" (1.13.0) | Siap, belum diuji di telefon |
| Baiki gambar menu, cuba semula kerja gagal (1.13.0) | Siap, belum diuji di telefon |
| Reset menu | Tidak dibina: Pu sendiri tiada fungsi ini |
| Pilihan makluman pelanggan: status, bil, keputusan pembatalan (1.12.0) | Siap, belum diuji di telefon |
| Bantuan: soalan lazim, terma, dasar privasi, lesen, WhatsApp restoran (1.12.0) | Siap, belum diuji di telefon |
| Analitik penggunaan, dan bahagiannya dalam dasar privasi | Tidak dibina: PakHub tidak merekod cara app digunakan, jadi tiada apa yang perlu dimatikan |
| Pratonton tempahan: satu kad bagi setiap hidangan, sama seperti kad menu; hidangan terurai bila berhenti dan bercantum bila mula bergerak; leret, atau tekan gambar kecil di bawah. Dalam Semak, tekan hidangan itu sendiri (1.26.2) | Siap, belum diuji di telefon |
| Kotak kraft, mangkuk kertas, meja penuh dan dewan 3D (`KraftLunchBox3D` dalam Pu) | **Dibuang atas permintaan Noh (25 Dis 2026)**; diganti pratonton di atas. Kod lama ada dalam sejarah git sebelum 1.26.2 |
| Tekan lama ikon app: admin Order menunggu, Kalendar, Tempah; pelanggan Tempah, Dokumen; tetamu Tempah (1.15.0) | Siap, belum diuji di telefon |
| Pasang widget dari menu Lagi (1.15.0) | Siap, belum diuji di telefon |
| Bar kemajuan penghantaran pada skrin kunci pelanggan: OTW, kemudian sampai (1.16.0) | Siap, belum diuji di telefon |
| Delivered automatik pada 50 m, atau manual dengan butang; pilihan rider pada telefon itu (1.16.0). Tiada dalam Pu | Siap, belum diuji di telefon |
| Butang admin bertukar jadi tanda siap selepas server sahkan; cahaya di tepi kad tempahan yang OTW; gelang dan kilau bila tempahan dihantar atau invois keluar (1.17.0) | Siap, belum diuji di telefon |
| Dokumen: carian dan penapis melekat di atas bila skrol, kaca kabur pada Android 12+ (1.17.0) | Siap, belum diuji di telefon |
| Dokumen: lima penapis menjadi satu dropdown di sebelah carian; kiraan ada dalam senarainya dan butangnya emas bila senarai ditapis (1.40.2). Rupa sahaja, pilihan Noh, 2 Jan 2027 | Siap, belum diuji di telefon |
| Utama pelanggan: invois belum bayar, juga selepas majlis; "Hantar resit" membuka WhatsApp restoran dengan nombor invois (1.41.0). Belum ada dalam Pu | Siap, belum diuji di telefon |
| Senarai dapur hari ini dan esok: jumlah setiap hidangan daripada tempahan yang diluluskan, boleh dikongsi sebagai teks (1.41.0). Belum ada dalam Pu | Siap, belum diuji di telefon |
| Invois belum dibayar ikut syarikat, dengan umur dan penyata teks; PDF rasmi kekal dari server (1.41.0). Belum ada dalam Pu | Siap, belum diuji di telefon |
| Skrin harga: harga lepas client dan hidangan sama, set nasi dengan air RM 20, atau harga menu bagi satu hidangan, diisi dengan satu tekan; julat pasaran 2026 sebagai rujukan (1.42.0, `docs/HARGA-PASARAN.md`). Belum ada dalam Pu | Siap, belum diuji di telefon |
| Padam dan sorok selamat (1.43.0, sama seperti Pu): kalendar pelanggan hanya "Ada tempahan" atau "Kosong", tanpa nota; pelanggan sorok selepas dibayar sahaja; admin tidak boleh padam invois belum dibayar; "Tempahan dipadam" di Lagi dengan butang Pulihkan; tempahan yang dibuang restoran berlabel "Dibuang" dengan penjelasan; "Jejak" hanya selepas makanan bertolak; "Lagi" dalam order dikumpulkan. Pulihkan dan sekatan di pelayan perlukan Pu versi sama | Siap, belum diuji di telefon |
| "Luluskan" terus pada helaian tempahan baharu; peralihan status yang sama seperti Pu (1.41.0) | Siap, belum diuji di telefon |
| Lembaran tempahan: satu langkah seterusnya, ikon untuk yang selalu guna, selebihnya dalam "Lagi"; OTW pada hari lain minta sahkan dahulu (1.19.0). Semua fungsi lama kekal, disemak `ButtonsTest` | Siap, belum diuji di telefon |
| Tekan lama hidangan: gambar membesar dari kad ke halamannya, dan boleh terus dipilih (1.19.0) | Siap, belum diuji di telefon |
| Pustaka Android, Compose, Firebase, Glance dan log masuk Google dinaik taraf (1.19.0) | Siap, belum diuji di telefon |
| Hidangan yang dipilih terbang ke butang pratonton (1.20.0) | Siap, belum diuji di telefon |
| Garis OTW bergerak pada bar kemajuan pelanggan, dengan ikon motor (1.20.0) | Siap, belum diuji di telefon |
| Peta rider seperti Pu: pin rider, majlis dan restoran berlainan, laluan jalan raya; alamat tanpa titik dicari sendiri (1.20.0) | Siap, belum diuji di telefon |
| Jejak rider (30 Dis 2026): laluan diambil dari pelayan (openrouteservice bila kunci dipasang), butang untuk nampak semula semua pin, pelanggan ada butang WhatsApp restoran. Bangunan 3D dilukis ikut bahagian sebenar (`hide_3d`) dan tinggi sebenar | Siap, belum diuji di telefon |
| Tetapan dalam satu halaman, juga untuk tetamu ("Bantuan dan tetapan" di bawah "Log masuk" pada skrin selamat datang): tema, bahasa, saiz tulisan, notifikasi, kunci app, getaran, bunyi pembuka, skrin kekal menyala, skrin penuh, uji notifikasi, kosongkan fail sementara. "Lagi" tinggal menu dan akaun (1.21.0) | Siap, belum diuji di telefon |
| Ikon bahasa dan tema di skrin selamat datang (Tetapan di teks bawahnya), dan ikon bahasa dan tema di skrin log masuk (1.21.0) | Siap, belum diuji di telefon |
| "Ikut sistem" untuk tema dan bahasa di Tetapan, sama seperti Pu. Bahasa ikut telefon secara asal; tema asal kekal gelap | Siap, belum diuji di telefon |
| Apa yang ditaip tidak hilang (1.21.1): borang hidangan kekal terbuka sehingga server menyimpannya, dan menu semasa disemak bila jawapan tidak pasti supaya hidangan tidak masuk dua kali; Profil kekal bila telefon dipusing; Profil tidak boleh disimpan sebelum ia dimuatkan; halaman harga, penghantaran dan versi invois memberitahu bila order sudah tiada | Siap, belum diuji di telefon |
| Rupa baru (1.23.0): Utama pelanggan dan admin, Menu, Semak tempahan (satu tiket), Dokumen, Kalendar, Penghantaran dan Harga; satu gaya kotak, cip, suis dan bar bawah untuk semua skrin (`core/designsystem`); tebal fon sebenar | Siap, belum diuji di telefon |
| Kemasan 1.23.1: kepala halaman tanpa bunga; di hujung halaman, atas bar navigasi, lukisan kisah Noh dari hujung ke hujung (terima order, bungkus, hantar, sampai), satu warna dan pudar, selepas kandungan; "Tempahan menunggu" paling besar dalam "Perlu tindakan"; "Tempahan akan datang" di Utama pelanggan keluar hanya bila ada | Siap, belum diuji di telefon |
| Fasa 1, interaksi (1.23.2): semua tindakan padam bertanya dahulu (`ConfirmDialog`, perkataan merah); semua ralat satu rupa dan dibaca TalkBack (`ErrorNotice`); padam, sorok, tolak dan ubah order memberitahu hasilnya; nota sendiri berada dalam kotak nota seperti Pu, kerana server simpan satu nota seorang sehari; pilihan segmen emas penuh; "Mohon batal" merah; "Payment advice" jadi "Makluman bayaran" | Siap, belum diuji di telefon |
| Fasa 2, ukuran (1.23.3): semua jarak gandaan 4dp; angka empat saiz sahaja (`FigureSize`: 16, 24, 32, 52); tajuk tiga aras (halaman, bahagian, baris); kod satu gaya (`asCode()`). `DesignGridTest` menghalang nilai lain masuk semula | Siap, belum diuji di telefon |
| Fasa 3, penjaga rupa (1.23.3): setiap skrin dibanding dengan gambar yang diluluskan (`app/src/test/screens`), dua tema; halaman utama juga pada telefon kecil, tablet, tulisan 150% dan 200% (`EveryScreenSizeTest`); setiap skrin diperiksa seperti TalkBack membacanya: nama, jenis kawalan, perkataan terpotong, saiz sentuh (`assertReadable`). Ini semakan automatik; TalkBack sebenar belum diuji dengan telinga di telefon | Siap, gambar diluluskan Noh 24 Dis 2026 |
| Standard reka bentuk (1.23.3): `docs/STANDARD-REKA-BENTUK.md`, dijaga `StandardTest`; galeri semua komponen dalam semua keadaan (`standard-gelap.jpg`, `standard-cerah.jpg`); masa gerakan tujuh token (`WawasanMotion`); butang yang sibuk kini ada nama untuk TalkBack (`BusyMark`) | Siap |
| Nota kalendar dilindungi (1.23.4): teks yang ditaip kekal di telefon sampai server mengesahkannya, walaupun app ditutup; nota terkini disemak sebelum simpan dan padam, dan pengguna memilih bila peranti lain sudah menukarnya; jawapan server yang hilang disemak semula. Lubang yang tinggal: dua peranti menulis dalam saat yang sama, hanya server boleh menutupnya | Siap, belum diuji di telefon |
| Ikon app baharu (1.23.4): lukisan Noh, huruf R, P, W, U daripada nama kedai, hitam atas kuning, dengan warna-warni dalam ruang huruf; ikut warna tema Android 13 ke atas | Siap, belum diuji di telefon |
| Pembuka (1.24.0, dibuat semula 30 Dis 2026): bulatan dan ikon dilukis dengan bunyi pensel semasa app dibuka dengan ikonnya, sekali sehari, kemudian zum masuk ke halaman depan; senyap bila telefon senyap atau bergetar, atau bila "Bunyi pembuka" ditutup dalam Tetapan; sentuh untuk langkau; tiada bila datang dari notifikasi, widget atau tekan lama, dan bila animasi telefon ditutup. Pu tiada: ia ciri app native | Siap, belum diuji di telefon |
| Panel bara (1.24.1): dalam tema gelap, panel emas dan tajuk widget berakhir dengan merah bara. Rupa sahaja, tiada fungsi berubah | Siap, belum diuji di telefon |
| Utama admin (1.25.0): tempahan menunggu yang terdekat, status penghantaran untuk acara hari ini, jumlah belum dibayar lebih jelas. Tempahan yang belum diberi harga kekal tunjuk status asalnya. Tarikh "hari ini" dibaca semula bila app dibuka kembali | Siap, belum diuji di telefon |
| Kad hidangan (1.25.1): tekan lama membuka kad sebesar isinya di atas menu, bukan satu halaman. Tutup dengan X, sentuh di luar atau butang kembali | Siap, belum diuji di telefon |
| Kad terurai 3D (1.26.0): tujuh gambar (Nasi Lemak Ayam Goreng, Nasi Campur, Soto Ayam, Asam Pedas, Kari Kambing, Kuih-Muih, dan Daging Masak Merah sejak 1.26.2) terurai kepada bahannya bila kad dibuka, nama bahan di kiri dan kanan. Sejak 1.26.2 bahan bercantum semula bila kad ditutup (0.38 saat), kemudian hidangan terbang balik ke menu; tutup dua kali untuk terus tutup. Seret dan pusing dibuang atas cadangan Noh; ketik pada hidangan untuk cantum atau urai kekal. Kuah dan sos kekal dalam mangkuk atau pinggan. Hidangan lain ditambah berperingkat, 8 hingga 10 setiap versi. Bahan dan tempatnya dibuat oleh `tools/dish_pieces`; nama bahan perlu disahkan Noh. Sejak 1.26.1 enam gambar itu dan Daging Masak Merah ialah gambar baharu daripada Noh: Asam Pedas tanpa tomato, Soto dengan kacang, Daging Masak Merah dengan lada benggala. Gambar dimasukkan dengan `tools/dish_pieces/bring_in.py` | Siap, belum diuji di telefon |
| Gambar terbuka Google AI Studio (1.37.0): semua 73 hidangan dan minuman, gambar dan gerakan sama seperti Pu (`assets/dishes/exploded`). Lain dari Pu: tiada seret dengan jari, kerana Noh membuangnya daripada PakHub; gambar condong mengikut telefon sahaja | Siap, belum diuji di telefon |
| Gambar hidangan baharu (1.38.0): gambar menu sama dengan gambar terbuka; 14 hidangan dengan bahan yang meninggalkan pinggan, dan 10 minuman bergelas daripada gambar Noh sendiri (`exploded/plates.json`, dalam fail gambar hidangan itu sendiri), fail dan gerakan sama seperti Pu | Siap, belum diuji di telefon |
| Gambar dari laman web diambil semula selepas setiap kemas kini app (1.38.1, `webPicture`): telefon tidak lagi menyimpan gambar minuman yang lama | Siap, belum diuji di telefon |
| Bangunan Putrajaya ikut bentuk dan tinggi sebenar (1.39.0): jubin dibina dalam Pu (`scripts/map/`) dan diambil dari laman web, lapisan `putrajaya`; sama dalam Pu | Siap, belum diuji di telefon |
| Gambar terurai bersih dalam tema cerah (1.39.1): sisa latar gelap di celah bihun, nasi, tepung dan air dibuang daripada 63 gambar, fail sama seperti Pu | Siap, belum diuji di telefon |
| Gambar hidangan sendiri (1.40.0): dalam Urus menu, admin pilih satu gambar menegak berlatar biru `#0047FF`; server Pu memotongnya (`POST /api/admin/menu/pictures`), app menunjukkannya atas latar cerah dan gelap, garisan di atas pinggan boleh digerakkan dan bahan alahan ditanda. Kad hidangan itu terurai tanpa versi baru, sebab alamat gambar membawa semuanya (`UploadedPicture.kt`, sama seperti `uploadedPicture.ts` Pu). Air, ais dan kaca tidak bersih atas latar biru | Siap, belum diuji di telefon |
| Gambar hidangan sendiri, pembaikan (1.40.1): gambar yang lambat sampai tidak masuk ke borang lain; gambar dan alahan dihantar hanya bila diubah, jadi tukar harga tidak memadam perubahan telefon lain; borang kembali jika Android menutup app semasa memilih gambar; jawapan tanpa gambar dan pratonton yang gagal kini diberitahu; foto besar yang condong ditegakkan (`DishPictureUploadTest`). Belum dilindungi: dua telefon mengubah gambar hidangan yang sama serentak, yang terakhir menang; gambar yang siap dimuat naik tetapi borangnya ditutup kekal di server | Siap, belum diuji di telefon |
| Kuih dikira ikut pcs (1.33.0): kotak Kuih Muih Campur yang dipilih bertanya "− 2 pcs per pax +" (1 hingga 10). Nombor itu ditulis bersama nama hidangan, "Kuih Muih Campur (4 pcs per pax)", dalam Semak, butiran, sebut harga, invois, e-mel, kalendar dan tempah semula, sama seperti Pu. Hidangan mana yang dikira begini ditentukan oleh `pricePcs` dalam menu server, atau menu dalam app selagi server belum menghantarnya; nama dihantar siap dengan nombor, jadi server lama pun menulisnya. Harga tetap ditetapkan admin | Siap, belum diuji di telefon |
| Senget telefon pada kad hidangan lain: gambar bergerak lebih daripada kad (1.26.0). Tiada bila animasi telefon ditutup | Siap, belum diuji di telefon |
| Anggaran minit rider sampai (1.23.0): masa jalan ditambah 30% untuk trafik, hanya bila rider berkongsi lokasi. Pu pun tunjuk (30 Dis 2026). Pelanggan tiada butang telefon atau mesej kepada rider (pilihan Noh) | Siap, belum diuji di telefon |
| Bunyi "thock" bila menekan, warna aksen admin | Tidak dibina: keputusan Noh, 24 Dis 2026 |
| Segerak tempahan luar talian dalam Tetapan | Tidak dibina: PakHub tidak menyimpan tempahan yang belum dihantar; ia tinggal dalam draf sehingga server menjawab |
| Mod pembangun | Tidak dibina: alat untuk membaiki halaman web. "Kesihatan sistem" kekal |
| Eksport, diagnostik admin | Siap, belum diuji di telefon |
| Kesihatan sistem (sama seperti Pu): semakan server dan telefon, e-mel dan notifikasi ujian, kerja tertunggak, ralat app; server semak sendiri setiap 6 jam dan beritahu admin; crash dihantar ke Crashlytics dan server (30 Dis 2026) | Siap, belum diuji di telefon |
| Diagnostik app (sama seperti Pu): sesiapa yang log masuk boleh uji 11 perkara dari Tetapan; guest pun boleh uji (31 Dis 2026): 9 perkara tanpa akaun termasuk servis log masuk, yang perlu akaun ditulis "Perlu log masuk", dan keputusan disalin, tidak dihantar; laporan dihantar sendiri kepada admin dan dicuba semula tanpa salinan berganda; admin lihat "Laporan pengguna" dalam Kesihatan sistem. Perlukan server Pu yang baharu (30 Dis 2026) | Siap, belum diuji di telefon |
| Ujian aliran order (seperti `e2e-real/` Pu): kod app sendiri pada salinan server Pu dan emulator Firebase, dari daftar dengan kod e-mel sampai dibayar dan dibatalkan; `OrderFlowTest`, `tools/order_flow.sh`, job `order-flow` yang menahan penerbitan APK. Skrin, login Google, senarai order langsung, notifikasi, widget, GPS rider, e-mel dan kalendar sebenar tidak diliputi (30 Dis 2026) | Siap |
| Semakan kesihatan 23 Dis: senarai order admin tanpa had 400; tindakan tanpa jawapan server ditunjuk "mungkin dah berjaya, semak order dulu"; OkHttp tak ulang tulisan sendiri; butang WhatsApp kini betul-betul buka WhatsApp dengan mesej invois (dulu app kata "dihantar" tapi tiada apa dibuka); ralat dalam BM/English biasa; CI gagal tanpa kunci tandatangan | Siap, belum diuji di telefon |
| Nama di bawah ikon "Wawasan✘Order" (`launcher_name`); dalam app kekal "Restoran Wawasan" | Siap, belum diuji di telefon |

## Peraturan yang mesti kekal sama

- Bufet minimum 20 pax. Hujung minggu dan cuti umum Putrajaya minimum 60 pax. 30 pax ke atas perlu notis 12 jam.
- Masa sentiasa Asia/Kuala_Lumpur.
- Nombor RW dan QT datang dari server sahaja. App tidak pernah mereka nombor.
- Peringkat penghantaran tidak menyentuh bil.
- Setiap tulisan admin hantar `Idempotency-Key` dan guna kunci yang sama bila diulang selepas tiada jawapan. Server Pu hanya baca kunci ini untuk tempahan baharu; untuk tindakan admin, kunci diabaikan sehingga server belajar membacanya.
- Skrin tidak pernah tunjuk teks mentah server atau sistem; `failureText` tukar ralat kepada ayat biasa.
- Setiap teks ada versi BM dan English.

## Data yang disalin dari Pu

Bila fail asal berubah, fail PakHub perlu dikemas kini juga:

| Pu | PakHub |
|---|---|
| `src/constants/malaysiaHolidays.ts` | `domain/booking/MalaysiaHolidays.kt` |
| `src/constants/companies.ts` | `domain/booking/SavedCompanies.kt` |
| `src/constants/menu.ts` | `assets/default_menu.json` (sandaran bila server tidak menjawab) |
| `KraftLunchBox3D.tsx`, `cartonFoodLiner.ts` (dalam `src/components/order`) | `feature/boxpreview` |
| `usesPaperBowl` dalam `cateringTableLayout.ts` | `domain/booking/BoxPacking.kt` |
| `public/assets/dishes/cutouts` | `assets/dishes/cutouts` |

`BookingPolicyTest` membandingkan peraturan tarikh dengan jawapan kod Pu untuk setiap hari 2026 dan 2027.

## Izin Android (disemak 24 Dis 2026)

| Izin | Untuk apa | Bila ditanya | Kalau ditolak |
|---|---|---|---|
| Internet, status rangkaian | Pelayan, Firestore, peta, cuaca, laluan jalan raya (melalui pelayan, seperti Pu) | Tidak ditanya | – |
| Notifikasi (dan notifikasi hidup, Android 16) | Status tempahan, bar penghantaran, tempahan baru | Bila suis Notifikasi dihidupkan (Android 13+) | Notis dan butang ke tetapan Android |
| Lokasi tepat dan anggaran | Kongsi lokasi rider; peta tempahan (senarai tempat berdekatan) | Bila rider mula berkongsi, atau bila butang "Lokasi saya" ditekan. Jika sudah dibenarkan, peta tempahan mencarinya sendiri semasa dibuka | Notis dan butang ke tetapan Android; peta masih boleh digerakkan sendiri |
| Servis latar depan (lokasi) | Lokasi rider terus dihantar bila skrin padam | Tidak ditanya | – |
| Kekal berjalan walaupun penjimat bateri | Lokasi rider tidak diputuskan oleh penjimat bateri | Sekali sahaja, bila rider pertama kali mula berkongsi (semua jenama). Penjimat bateri milik jenama sendiri tidak dikawal olehnya | Perkongsian tetap berjalan; boleh diubah di tetapan app Android |
| Cap jari | Kunci app | Bila suis kunci dihidupkan | Kunci kekal tutup |
| Pasang app | Pasang versi baru PakHub | Android sendiri bertanya kali pertama | Versi lama terus dipakai |
| Akses semua fail | Baca kertas dinding untuk widget Kaca kabur (Android 11+) | Hanya bila gaya itu dipilih | Widget guna gaya Kaca biasa |

Firebase dan WorkManager menambah sendiri: terima mesej, jaga telefon berjaga sekejap, mula semula selepas but.
Tidak perlu: kamera, galeri, kenalan, telefon, getar. Kongsi PDF dan CSV guna fail dalam app.
Google Play menyekat "Akses semua fail" dan app yang memasang kemas kini sendiri; buang gaya Kaca kabur dan kemas kini dalam app jika app masuk Play Store.
