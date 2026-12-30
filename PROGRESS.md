# KNEXS — PROGRESS

Baca file ini sampai habis sebelum mengubah kode. Kirim zip project + kalimat:
"Baca PROGRESS.md, lalu lanjutkan dari bagian Langkah berikutnya."

## Identitas
- Browser Android asli (bukan prototipe UI), Kotlin + Android WebView, package com.knexs.browser
- Tagline: "BROWSE BEYOND BOUNDARIES."
- minSdk 29, target/compile 34, tanpa library eksternal (View biasa, bukan Compose)
- Build lewat GitHub Actions (.github/workflows/build.yml), hosts.txt diunduh saat build

## Aturan kerja
- Bertahap per fase, jangan generate semua sekaligus
- Tanpa tombol/fitur palsu; jujur soal yang belum jalan atau belum dites
- Modular (engine, UI, downloader, blocker terpisah); jangan rewrite yang sudah jalan tanpa alasan
- Tanpa secret/API key di kode
- Spek awal minta skill "unslop", "huminize", "stop slop": file-nya tidak ada di repo
- Balasan ke user pakai bahasa Indonesia santai

## Keputusan UI
- Logo ular (ui/Viper.kt): di dalam app seluruhnya ikut warna tema; ikon launcher putih/abu/hitam
- Tema: Viper Teal, Matrix Green, Cyber Blue, Crimson Red, Tactical Yellow (Custom belum)
- Toolbar satu baris ala Chrome; posisi bisa Atas / Pinggir kiri / Bawah
- Gaya teknologi/cybersecurity, hindari tampilan generik AI

## Peta kode (app/src/main/java/com/knexs/browser)
- MainActivity.kt: toolbar, menu, tema, tab/bookmark/riwayat/media dialog
- browser/Tabs.kt: WebView, multi-tab, penahan popup/redirect, deteksi media
- core/Blocker.kt, core/Library.kt: blokir domain; bookmark + riwayat
- core/download/Downloader.kt: engine download; DownloadService.kt: foreground service + notifikasi
- ui/DownloadsDialog.kt, ui/IntroView.kt, ui/Viper.kt
- assets/home.html

## Spesifikasi ringkas per fase dan status
1. Inspeksi project — selesai
2. Fondasi, design system, tema, intro — sebagian. Kurang: tema custom; atur partikel/glow/shadow/level animasi/durasi intro
3. Browser inti (WebView, URL, navigasi, tab, homepage, guest) — sebagian besar. Kurang: tab switcher yang bagus, homepage/shortcut custom, halaman error, deteksi offline
4. Fitur lokal — sebagian. Kurang: incognito, tab baru ditutup, pilihan mesin pencari, mode desktop, find in page, reader mode, translate, share/copy URL, QR, izin situs, toggle JS per situs, cookie, hapus data, fullscreen video, halaman Settings
5. Download manager ala 1DM (fitur utama) — SEDANG JALAN
   - Sudah: multi-koneksi Range + fallback, jeda/lanjut, antrean, retry, kategori folder, deteksi media dasar
   - Sudah (terbaru): foreground service, notifikasi, batch URL, jeda/lanjut semua, atur koneksi/unduhan bersamaan/limit kecepatan, hanya Wi-Fi
   - Belum: M3U8/MPD (dengan pilihan kualitas), jadwal, prioritas, folder tujuan custom, konfirmasi timpa, cek integritas, monitor clipboard (opsional, harus izin), info MIME/ukuran di media scanner, halaman download per bagian (aktif/antre/selesai/gagal)
   - Dilarang: bypass DRM, login, paywall, atau stream yang dilindungi
6. Ad blocker — sebagian besar (v0.7): allowlist per situs, blocklist sendiri, statistik sesi, cosmetic dasar, ON/OFF tersimpan. Kurang: impor filter list custom (EasyList), update daftar dari app, statistik permanen
7. Web Inspector: DOM/CSS, console, network, storage, view source — belum
8. Tes jaringan: download/upload, ping, jitter, DNS, IP publik (manual, tidak di background) — belum
9. Security Center: HTTPS/sertifikat, mixed content, izin, privacy dashboard — belum
10. Akun KNEXS opsional (guest mode penuh, sync per kategori, hapus akun); butuh backend, jangan dipalsukan — belum
11. Player gambar/video/audio, screenshot, QR scanner, user-agent, DNS/proxy, import/export — belum
12. Testing, performa, rilis — belum

## Status verifikasi
- Perubahan logo, intro, toolbar, dan download service BELUM di-compile atau dites di HP
- v0.13–v0.17: BUILD SUKSES di GitHub Actions, tidak ada error compile (dikonfirmasi user)
- v0.17: user konfirmasi jalan di HP (beranda kasih feedback soal gap + urutan)
- v0.18: belum di-compile/dites ulang di HP setelah perubahan
- Belum tentu semua fitur sudah dicoba manual satu-satu di HP (menu Settings/Translate/Inspector/HackBar/beranda baru)

## Update v0.5
- APK v0.4 sudah jalan di HP user; laporan: video hasil download error
- Ditambah: HLS tanpa enkripsi (pilih resolusi, gabung audio), header asli request, tolak respons HTML, popup gaya panel bawah (ui/Style.kt)
- BELUM di-compile/dites. DASH (MPD), siaran langsung, dan stream terenkripsi tidak didukung

## Update v0.6
- User: logo, intro, toolbar OK; download video masih error di v0.5 (detail error belum diketahui)
- User: daftar download cukup video saja (tanpa item audio); audio di dalam video tetap digabung
- Ditambah: core/download/Scanner.kt, fallback 1 koneksi, "Salin detail error", home.html animasi interaktif. Belum di-compile/dites

## Update v0.7 (belum di-compile/dites)
- Download video masih error menurut user; sengaja ditunda ke akhir
- Fase 6 ditambah (core/Blocker.kt, ui/BlockerDialog.kt); home.html: teks neon, lampu kedip ala horor

## Update v0.8
- home.html: lampu neon dua tabung berkedip acak (referensi GIF dari user), tanpa tombol on/off; mati otomatis kalau animasi sistem dimatikan

## Update v0.9
- Kedip di home.html satu per satu dengan urutan acak (lampu, logo, teks)

## Update v0.10 (belum di-compile/dites)
- Nama app: KNEXS (package tetap)
- Efek per tema di home.html dan intro (ui/IntroFx.kt): ular, hujan kode, sirkuit, tebasan/retak, radar
- Fase 7 sebagian: ui/Inspector.kt (source, network, storage). Belum: console, edit DOM/CSS

## Update v0.11 (belum di-compile/dites)
- Inspector layar penuh (assets/inspector.html + ui/Inspector.kt): pohon DOM, pohon file + penampil kode, console, network, storage
- Belum: edit DOM/CSS live, tangkap log console halaman

## Update v0.12 (belum di-compile/dites)
- Tools baru: HackBar (ui/HackBar.kt + assets/hackbar.html), dari menu
  - Encode/Decode: URL, Base64, Hex, HTML entity
  - Hash: MD5, SHA-1, SHA-256
  - Payload: marker XSS/SQLi/path traversal/SSTI/command injection (deteksi doang, bukan exploit siap pakai) + tombol "Uji di URL" yang ganti parameter URL lalu muat ulang
  - Params: lihat dan ubah parameter query URL aktif, atau tambah parameter baru, lalu muat ulang
  - Catatan: buat tes situs sendiri / yang ada izinnya

## Update v0.13 (belum di-compile/dites)
- Menu titik 3 dirapikan ala Chrome: isinya cuma tools (Download, Bookmark, Riwayat, Pemblokir iklan, Reload/Maju, Inspector, HackBar, Translate), paling bawah ada "⚙ Settings"
- Settings sekarang layar penuh (ui/SettingsView.kt), bukan popup: Tampilan (Tema, Posisi toolbar, Intro), Bahasa (English/Indonesia), Tentang (Versi, Lisensi)
- Bahasa: Strings.kt, default English. BARU mencakup toolbar + menu + Settings. Dialog lain (Download, Pemblokir iklan, Bookmark/Riwayat list, Inspector, HackBar) masih bahasa Indonesia saja, belum ikut setting bahasa
- Tools baru: Translate halaman (ui/Translate.kt) — suntik widget Website Translator Google tanpa API key, pilih bahasa tujuan atau isi kode sendiri. Butuh internet; situs dengan CSP ketat bisa menolak widgetnya

## Update v0.16 (belum di-compile/dites)
- Beranda dirombak ngikutin referensi (screenshot browser Brave) yang user kasih:
  - Kartu **Status Privasi**: Pelacak & Iklan Diblokir (hitungan asli dari pemblokir, sesi berjalan), Perkiraan Data Dihemat & Est. Penghematan Waktu (dua ini PERKIRAAN pakai asumsi kasar ~15KB & ~50ms per item diblokir, bukan ukuran asli — gampang dikira akurat padahal cuma estimasi gaya Brave)
  - Kartu **Sering Dikunjungi**: diganti dari sebelumnya cuma logo bulat polos jadi logo + nama domain di bawahnya (balik ikut referensi terbaru, beda dari permintaan "cuma logo" sebelumnya)
  - Bagian "Data terpakai" (TrafficStats rx/tx) v0.15 DIHAPUS, diganti kartu Status Privasi di atas
- Trending tetap ada di bawah, nggak diubah

## Update v0.17 (belum di-compile/dites)
- Beranda: tambah baris tanggal (format panjang, ikut locale HP) di atas kolom cari, rata tengah
- Trending: teksnya sekarang rata tengah
- Sering Dikunjungi: barisnya nggak bisa discroll lagi — kalau logonya kebanyakan buat satu baris, sekarang wrap ke baris baru (bukan scroll), dan rata tengah

## Update v0.18 (belum di-compile/dites)
- User konfirmasi v0.17 jalan di HP, tapi beranda-nya kasih feedback (screenshot): gap kosong kejauhan sebelum kartu, dan urutannya nggak pas
- Perbaikan:
  - `.hero` nggak lagi dipaksa min-height:88vh (itu penyebab gap kosong raksasa) — sekarang cuma padding atas 18vh (pas buat ngasih ruang lampu neon) + padding bawah kecil, tinggi ngikutin isi aslinya
  - Urutan beranda sekarang: tanggal → logo+tagline+cari → kartu Sering Dikunjungi → kartu Status Privasi
  - Trending/RSS berita DIHAPUS TOTAL sesuai permintaan: core/Trending.kt dihapus, pemanggilannya di MainActivity.kt & Tabs.kt dicabut, markup+CSS+JS di home.html juga dibuang
- Belum dites ulang di HP setelah perubahan ini

## Langkah berikutnya
1. Build v0.18, cek beranda (gap, urutan, Trending sudah tidak ada) + Settings/Translate/Inspector/HackBar yang belum pernah dicoba manual
2. Lanjut Fase 4 yang tertinggal (incognito, mode desktop, find in page, mesin pencari)
3. Perluas Strings.kt ke dialog lain (Download, Pemblokir iklan, Inspector, HackBar) biar ikut bahasa
4. Di akhir: perbaiki download video (minta "Salin detail error" dari user), jadwal dan prioritas

