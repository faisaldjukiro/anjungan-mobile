# Troubleshooting Printer ET-58TL

## ⚠️ PENTING: Flow Testing

Karena printer belum pasti keluar kertas, kita harus TEST dengan 2 mode:

### 1️⃣ **Test ESC/POS Mode** (Tombol ORANGE)

- Klik **"TEST Print (ESC/POS)"**
- Printer harusnya print text dan kertas keluar
- Kalau TIDAK ada yang keluar → coba TSC mode

### 2️⃣ **Test TSC Mode** (Tombol UNGU)

- Klik **"TEST Print (TSC Label)"**
- Ini khusus untuk label printer ET-58TL
- Kalau TIDAK ada yang keluar → cek hardware

---

## 🔴 Masalah: Printer bunyi tapi kertas tidak keluar

### ✅ SOLUSI BARU: 2 Mode Print

Aplikasi sekarang punya **3 tombol**:

| Tombol                     | Warna     | Fungsi                                          |
| -------------------------- | --------- | ----------------------------------------------- |
| **TEST Print (ESC/POS)**   | 🟠 Orange | Test dengan ESC/POS commands + aggressive feed  |
| **TEST Print (TSC Label)** | 🟣 Ungu   | Test dengan TSC commands (khusus label printer) |
| **Print Antrian**          | 🟢 Hijau  | Print nomor antrian dari API                    |

### 📋 Langkah Testing:

#### A. Connect Printer

1. Klik **"Pilih Printer"** (biru)
2. Pilih device Bluetooth ET-58TL
3. Tunggu sampai muncul "✅ Connected"

#### B. Test ESC/POS Mode

1. Klik **"TEST Print (ESC/POS)"** (orange)
2. **Cek kertas** - harusnya keluar sekarang
3. Kalau keluar → berarti printer support ESC/POS

#### C. Test TSC Mode (kalau ESC/POS gagal)

1. Klik **"TEST Print (TSC Label)"** (ungu)
2. **Cek kertas** - harusnya keluar
3. Kalau keluar → berarti printer butuh TSC commands

#### D. Kalau KEDUANYA tidak keluar

Cek hal berikut:

1. ✅ **Kertas terpasang?** - Buka printer, cek roll kertas
2. ✅ **Bluetooth connected?** - Cek di notifikasi Android
3. ✅ **Printer nyala?** - Cek lampu indicator
4. ✅ **Baterai cukup?** - Kalau battery low, printer tidak kuat feed
5. ✅ **Paper jam?** - Kertas nyangkut di dalam

---

## 🔧 ESC/POS Commands yang Digunakan

```java
// Initialize (3x biar pasti reset)
new byte[]{0x1B, 0x40}

// Feed 50 lines (BIAR KERTAS KELUAR!)
new byte[]{0x1B, 0x64, 0x32}

// Print text
toBytes("TEST PRINTER\n")

// Line feed 10x
new byte[]{0x0A}

// Cut paper
new byte[]{0x1D, 0x56, 0x01}
```

## 🏷️ TSC Commands yang Digunakan

```java
// Setup label
"SIZE 60 mm,40 mm\n"
"GAP 3 mm,0 mm\n"
"SPEED 4\n"
"DENSITY 8\n"

// Print text
"TEXT 100,50,\"3\",0,1,1,\"TEST PRINTER\"\n"

// Execute print
"PRINT 1,1\n"
```

---

## 🎯 Kesimpulan

**Kalau salah satu mode berhasil:**

- ✅ ESC/POS berhasil → Gunakan `testPrintEt58tl()` untuk print antrian
- ✅ TSC berhasil → Gunakan `testPrintTsc()` untuk print antrian

**Kalau keduanya gagal:**

- ❌ Kemungkinan masalah HARDWARE
- ❌ Cek kertas, baterai, atau service printer

---

## 📱 Cara Pakai di Android Studio

1. **Build & Run** project di Android Studio
2. **Connect** printer via Bluetooth
3. **Test** dengan tombol ORANGE dulu
4. **Kalau gagal**, test dengan tombol UNGU
5. **Lihat logcat** dengan filter `DEBUG_APP`

### Logcat yang Harus Muncul:

```
DEBUG_APP: Service siap!
DEBUG_APP: Service connected
DEBUG_APP: Printer terhubung!
DEBUG_APP: Test print ET-58TL dimulai - ESC/POS AGGRESSIVE
DEBUG_APP: Test print BERHASIL dikirim ke printer
```

Kalau ada error, screenshot logcat dan kirim ke saya!
