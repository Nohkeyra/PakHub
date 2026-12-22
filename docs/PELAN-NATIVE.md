# Pelan PakHub: Wawasan Hub sebagai app Android native

**Matlamat:** app yang berfungsi sama seperti APK Wawasan Hub (repo `Nohkeyra/Pu`), ditulis penuh dalam Kotlin dan Jetpack Compose.

**Cara:** PakHub guna server Render dan projek Firebase yang sama. Tiada logik server disalin. Semua tulisan data melalui API server, tidak terus ke Firestore. `AGENTS.md` dalam Pu kekal sebagai rujukan peraturan perniagaan.

**Rujukan skrin dan peraturan:** Pu versi 1.3.443 (`debbbfe`, 21 Disember 2026).

## Status

| Fungsi Pu | PakHub |
|---|---|
| Log masuk Google | Siap |
| Log masuk, daftar dan lupa kata laluan dengan e-mel | Siap |
| Senarai order, PDF invois dan sebut harga | Siap |
| Tukar status, tanda bayar, peringkat penghantaran | Siap |
| E-mel dan WhatsApp invois, Payment Advice | Siap |
| Tempahan 4 langkah, simpan draf, hantar semula | Fasa 1 |
| Pelanggan minta batal, ingatkan restoran | Fasa 1 |
| Tetapkan harga dan bil (keluarkan RW) | Fasa 2 |
| Invois disatukan, mod bil setiap klien | Fasa 2 |
| Urus menu | Fasa 2 |
| Kalendar dan nota | Fasa 3 |
| Push notification | Fasa 3 |
| Profil boleh diubah, ulang order, padam akaun | Fasa 3 |
| Tetamu boleh lihat menu, cap jari, hantar semula e-mel pengesahan | Fasa 3 |
| Peta lokasi, jejak rider, mod "Dalam perjalanan" | Fasa 4 |
| Widget skrin utama | Fasa 4 |
| Skrin selamat datang, animasi, app update | Fasa 4 |
| Eksport, diagnostik admin | Fasa 4 |

## Peraturan yang mesti kekal sama

- Bufet minimum 20 pax. Hujung minggu dan cuti umum Putrajaya minimum 60 pax. 30 pax ke atas perlu notis 12 jam.
- Masa sentiasa Asia/Kuala_Lumpur.
- Nombor RW dan QT datang dari server sahaja. App tidak pernah mereka nombor.
- Peringkat penghantaran tidak menyentuh bil.
- Setiap teks ada versi BM dan English.

## Data yang disalin dari Pu

Bila fail asal berubah, fail PakHub perlu dikemas kini juga:

| Pu | PakHub |
|---|---|
| `src/constants/malaysiaHolidays.ts` | `domain/booking/MalaysiaHolidays.kt` |
| `src/constants/companies.ts` | `domain/booking/SavedCompanies.kt` |
| `src/constants/menu.ts` | `assets/default_menu.json` (sandaran bila server tidak menjawab) |
| `public/assets/dishes/cutouts` | `assets/dishes/cutouts` |

`BookingPolicyTest` membandingkan peraturan tarikh dengan jawapan kod Pu untuk setiap hari 2026 dan 2027.
