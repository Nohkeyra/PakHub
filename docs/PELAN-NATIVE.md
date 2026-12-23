# Pelan PakHub: Wawasan Hub sebagai app Android native

**Matlamat:** app yang berfungsi sama seperti APK Wawasan Hub (repo `Nohkeyra/Pu`), ditulis penuh dalam Kotlin dan Jetpack Compose.

**Cara:** PakHub guna server Render dan projek Firebase yang sama. Tiada logik server disalin. Semua tulisan data melalui API server, tidak terus ke Firestore. `AGENTS.md` dalam Pu kekal sebagai rujukan peraturan perniagaan.

**Rujukan skrin dan peraturan:** Pu versi 1.3.443 (`debbbfe`, 21 Disember 2026).

## Status

| Fungsi Pu | PakHub |
|---|---|
| Log masuk Google | Siap, belum diuji di telefon |
| Log masuk, daftar dan lupa kata laluan dengan e-mel | Siap |
| Senarai order, PDF invois dan sebut harga | Siap |
| Tukar status, tanda bayar, peringkat penghantaran | Siap |
| E-mel dan WhatsApp invois, Payment Advice | Siap |
| Tempahan 4 langkah, simpan draf, hantar semula | Siap, belum diuji di telefon |
| Pelanggan minta batal, ingatkan restoran | Siap, belum diuji di telefon |
| Tetapkan harga dan bil (keluarkan RW) | Siap, belum diuji di telefon |
| Invois disatukan, mod bil setiap klien | Siap, belum diuji di telefon |
| Urus menu | Siap, belum diuji di telefon |
| Kalendar dan nota | Siap, belum diuji di telefon |
| Push notification | Siap, belum diuji di telefon |
| Profil boleh diubah, ulang order, padam akaun | Siap, belum diuji di telefon |
| Tetamu boleh lihat menu, cap jari, hantar semula e-mel pengesahan | Siap, belum diuji di telefon |
| Peta lokasi, jejak rider, mod "Dalam perjalanan" | Siap, belum diuji di telefon |
| Widget skrin utama | Siap, belum diuji di telefon |
| Batik, jawi, gerakan, kunci dan widget lebih selamat | Siap, belum diuji di telefon |
| Batik kain penuh: kepala "Lagi", skrin kunci, selamat datang, tempahan dihantar, hujung Utama admin, alas kotak. Bunga batik vektor di kepala skrin kekal. Batik bunga raya yang malap dibuang; gantinya baris hidangan "Teringin yang mana?" di Utama pelanggan | Siap, belum diuji di telefon |
| Kemasan reka bentuk 1.5.0: kontras tema cerah, satu gaya butang dan tajuk, jarak kad, pautan sebaris, satu format RM, satu perkataan setiap status | Siap, belum diuji di telefon |
| Paparan diringkaskan 1.5.1: butiran tempahan satu baris satu maklumat, kad Dokumen, Urus menu, Lagi, kalendar dan langkah tempahan lebih rapat, sasaran jari kekal 48dp | Siap, belum diuji di telefon |
| Skrin selamat datang | Siap, belum diuji di telefon |
| App update | Belum dibina; tempat simpan APK belum diputuskan |
| Reset menu, baiki gambar, semakan invois, tempahan bertindih, OTW berkelompok, cuba semula kerja gagal | Belum dibina |
| Lokasi disimpan, pilihan notifikasi, beberapa invois dalam satu PDF, dasar privasi | Belum dibina |
| Kotak kraft 3D dalam pratonton tempahan | Noh kata ok di telefon; kini atas alas batik, latar baharu belum dilihat di telefon |
| Mangkuk kertas dan meja penuh 3D | Belum dibina; tunggu keputusan kotak kraft |
| Panduan guna | Belum dibina |
| Eksport, diagnostik admin | Siap, belum diuji di telefon |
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
