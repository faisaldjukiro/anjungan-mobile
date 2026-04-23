package com.faisal.anjungan_silo;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.animation.OvershootInterpolator;
import android.view.animation.ScaleAnimation;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;

import net.posprinter.posprinterface.IMyBinder;
import net.posprinter.posprinterface.UiExecute;
import net.posprinter.service.PosprinterService;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends AppCompatActivity {

    TextView txtNomor, txtStatus;
    Button btnPrint, btnPilihPrinter;
    CardView headerCard, nomorCard;
    ProgressBar progressIcon;
    View iconBg, indicatorPrinter;

    private static final String TAG = "DEBUG_APP";
    private static final String URL_API = "http://192.168.100.51:8000/api/cetak-antrian";

    private static final int REQ_BT_ENABLE = 100;
    private static final int REQ_PERMISSION = 200;

    private static final String[] DAFTAR_DOKTER = {
            "Dr. Nelyan Mokoginta",
            "Dr. Akbar Patuti"
    };

    private String NAMA_DOKTER = "";
    private String JENIS_ANTRIAN = "";

    public static IMyBinder binder;
    public static boolean ISCONNECT = false;

    private String PRINTER_MAC = "";
    boolean isServiceReady = false;
    BluetoothAdapter bluetoothAdapter;

    private Animation fadeIn, slideUp, pulse;
    private Vibrator vibrator;

    // ================= SERVICE =================
    ServiceConnection conn = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            binder = (IMyBinder) service;
            isServiceReady = true;
            Log.d(TAG, "Service connected");
            updateStatusWithAnimation("Service siap", "#4CAF50");
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            ISCONNECT = false;
            Log.e(TAG, "Service disconnected");

            runOnUiThread(() -> {
                btnPilihPrinter.setVisibility(View.VISIBLE); // 🔥 tampil lagi
                updateStatusWithAnimation("Service terputus", "#F44336");
            });
        }
    };

    // ================= ON CREATE =================
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        initAnimations();
        loadAnimations();

        vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();

        // Permission
        requestBtPermission();

        // Bind printer service
        bindService(new Intent(this, PosprinterService.class), conn, BIND_AUTO_CREATE);

        setupClickListeners();
    }

    private void initViews() {
        txtNomor = findViewById(R.id.txtNomor);
        txtStatus = findViewById(R.id.txtStatus);
        btnPrint = findViewById(R.id.btnPrint);
        btnPilihPrinter = findViewById(R.id.btnPilihPrinter);
        headerCard = findViewById(R.id.headerCard);
        nomorCard = findViewById(R.id.nomorCard);
        progressIcon = findViewById(R.id.progressIcon);
        iconBg = findViewById(R.id.iconBg);
        indicatorPrinter = findViewById(R.id.indicatorPrinter);
    }

    private void initAnimations() {
        fadeIn = AnimationUtils.loadAnimation(this, android.R.anim.fade_in);
        slideUp = AnimationUtils.loadAnimation(this, android.R.anim.slide_in_left);
        pulse = new ScaleAnimation(
                1f, 1.05f, 1f, 1.05f,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f
        );
        pulse.setDuration(800);
        pulse.setRepeatCount(Animation.INFINITE);
        pulse.setRepeatMode(Animation.REVERSE);
        pulse.setInterpolator(new AccelerateDecelerateInterpolator());
    }

    private void loadAnimations() {
        // Animasi fade in untuk header
        headerCard.startAnimation(fadeIn);

        // Animasi slide up untuk card nomor
        nomorCard.setTranslationY(100);
        nomorCard.setAlpha(0);
        nomorCard.animate()
                .translationY(0)
                .alpha(1)
                .setDuration(600)
                .setInterpolator(new OvershootInterpolator())
                .start();

        // Animasi untuk tombol
        btnPilihPrinter.setVisibility(View.VISIBLE);
        btnPilihPrinter.setAlpha(0);
        btnPilihPrinter.animate()
                .alpha(1)
                .setDuration(500)
                .setStartDelay(200)
                .start();

        btnPrint.setTranslationX(50);
        btnPrint.setAlpha(0);
        btnPrint.animate()
                .translationX(0)
                .alpha(1)
                .setDuration(500)
                .setStartDelay(300)
                .start();
    }

    private void setupClickListeners() {
        btnPilihPrinter.setOnClickListener(v -> {
            animateButton(v);
            showBluetoothList();
        });

        btnPrint.setOnClickListener(v -> {
            animateButton(v);
            handlePrintAction();
        });
    }

    private void animateButton(View button) {
        button.animate()
                .scaleX(0.95f)
                .scaleY(0.95f)
                .setDuration(100)
                .withEndAction(() -> button.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(100)
                        .start())
                .start();
    }

    private void handlePrintAction() {
        if (!isServiceReady) {
            showErrorDialog("Service belum siap", "Silakan tunggu beberapa saat");
            return;
        }

        if (PRINTER_MAC.isEmpty()) {
            showBluetoothList();
            return;
        }

        if (!ISCONNECT) {
            connectPrinter();
        } else {
            showJenisAntrianDialog();
        }
    }

    private void showErrorDialog(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private void updateStatusWithAnimation(String status, String colorHex) {
        runOnUiThread(() -> {
            txtStatus.setText(status);
            txtStatus.animate()
                    .alpha(0)
                    .setDuration(200)
                    .withEndAction(() -> {
                        txtStatus.setText(status);
                        txtStatus.animate().alpha(1).setDuration(200).start();
                    })
                    .start();

            // Update indicator color
            GradientDrawable drawable = (GradientDrawable) indicatorPrinter.getBackground();
            drawable.setColor(Color.parseColor(colorHex));

            // Pulse animation on indicator
            indicatorPrinter.animate()
                    .scaleX(1.3f)
                    .scaleY(1.3f)
                    .setDuration(300)
                    .withEndAction(() -> indicatorPrinter.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(300)
                            .start())
                    .start();
        });
    }

    private void showLoading(boolean show) {
        runOnUiThread(() -> {
            if (show) {
                iconBg.setVisibility(View.GONE);
                progressIcon.setVisibility(View.VISIBLE);
                txtNomor.setText("---");
                txtNomor.animate().alpha(0.5f).start();
            } else {
                progressIcon.setVisibility(View.GONE);
                iconBg.setVisibility(View.VISIBLE);
                txtNomor.animate().alpha(1f).start();
            }
        });
    }

    private void showSuccessAnimation() {
        // Animasi sukses untuk nomor antrian
        txtNomor.animate()
                .scaleX(1.2f)
                .scaleY(1.2f)
                .setDuration(300)
                .setInterpolator(new OvershootInterpolator())
                .withEndAction(() -> txtNomor.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(300)
                        .start())
                .start();

        // Vibrasi jika ada
        try {
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    vibrator.vibrate(200);
                }
            }
        } catch (Exception e) {
            Log.e("VIBRATE_ERROR", e.getMessage());
        }
    }

    // ================= PERMISSION =================
    private void requestBtPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            requestPermissions(new String[]{
                    android.Manifest.permission.BLUETOOTH_CONNECT,
                    android.Manifest.permission.BLUETOOTH_SCAN
            }, REQ_PERMISSION);
        }
    }

    private boolean checkBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
                    == getPackageManager().PERMISSION_GRANTED;
        }
        return true;
    }

    // ================= PILIH JENIS =================
    private void showJenisAntrianDialog() {
        String[] pilihan = {"📋 Registrasi", "👨‍⚕️ Poli / Dokter"};

        new AlertDialog.Builder(this)
                .setTitle("Pilih Layanan")
                .setItems(pilihan, (dialog, which) -> {
                    if (which == 0) {
                        JENIS_ANTRIAN = "REGISTRASI";
                        getAntrianDanPrint();
                    } else {
                        JENIS_ANTRIAN = "DOKTER";
                        showDokterPickerDialog();
                    }
                })
                .show();
    }

    // ================= PILIH DOKTER =================
    private void showDokterPickerDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Pilih Dokter")
                .setItems(DAFTAR_DOKTER, (dialog, which) -> {
                    NAMA_DOKTER = DAFTAR_DOKTER[which];
                    getAntrianDanPrint();
                })
                .show();
    }

    // ================= BLUETOOTH LIST =================
    private void showBluetoothList() {
        if (!checkBluetoothPermission()) {
            toast("Izin Bluetooth belum diberikan");
            return;
        }

        if (bluetoothAdapter == null) {
            toast("Bluetooth tidak tersedia");
            return;
        }

        if (!bluetoothAdapter.isEnabled()) {
            startActivityForResult(
                    new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),
                    REQ_BT_ENABLE
            );
            return;
        }

        Set<BluetoothDevice> pairedDevices = bluetoothAdapter.getBondedDevices();

        if (pairedDevices.isEmpty()) {
            toast("Tidak ada device terhubung");
            return;
        }

        List<String> list = new ArrayList<>();
        List<String> macList = new ArrayList<>();

        for (BluetoothDevice d : pairedDevices) {
            list.add("🖨️ " + d.getName() + "\n📡 " + d.getAddress());
            macList.add(d.getAddress());
        }

        new AlertDialog.Builder(this)
                .setTitle("📱 Pilih Printer Bluetooth")
                .setItems(list.toArray(new String[0]), (dialog, which) -> {
                    PRINTER_MAC = macList.get(which);
                    updateStatusWithAnimation("Printer siap digunakan", "#4CAF50");
                    toast("Printer berhasil dipilih");
                })
                .show();
    }

    // ================= CONNECT =================
    private void connectPrinter() {
        if (!checkBluetoothPermission()) {
            toast("Izin Bluetooth belum diberikan");
            return;
        }

        if (binder == null) {
            toast("Service belum siap");
            return;
        }

        updateStatusWithAnimation("Menghubungkan...", "#FF9800");
        showLoading(true);

        binder.connectBtPort(PRINTER_MAC, new UiExecute() {
            @Override
            public void onsucess() {
                ISCONNECT = true;
                runOnUiThread(() -> {
                    showLoading(false);
                    updateStatusWithAnimation("Printer terhubung ✓", "#4CAF50");
                    btnPilihPrinter.setVisibility(View.GONE);
                    showJenisAntrianDialog();
                });
            }

            @Override
            public void onfailed() {
                ISCONNECT = false;
                runOnUiThread(() -> {
                    btnPilihPrinter.setVisibility(View.VISIBLE);
                    showLoading(false);
                    updateStatusWithAnimation("Gagal konek printer", "#F44336");
                    toast("Koneksi printer gagal, coba lagi");
                });
            }
        });
    }

    // ================= API =================
    private void getAntrianDanPrint() {
        showLoading(true);

        RequestQueue queue = Volley.newRequestQueue(this);
        JSONObject body = new JSONObject();

        try {
            body.put("jenis", JENIS_ANTRIAN);
            if (JENIS_ANTRIAN.equals("DOKTER")) {
                body.put("nama_dokter", NAMA_DOKTER);
            }
        } catch (Exception ignored) {}

        JsonObjectRequest req = new JsonObjectRequest(Request.Method.POST, URL_API, body,
                res -> {
                    Log.d("API_RESPONSE", res.toString());

                    try {
                        // cek success dulu
                        boolean success = res.optBoolean("success", false);

                        if (!success) {
                            showLoading(false);
                            String message = res.optString("message", "Server error");
                            updateStatusWithAnimation("Gagal", "#F44336");
                            toast(message);
                            return;
                        }

                        // cek data
                        JSONObject data = res.optJSONObject("data");

                        if (data != null) {
                            String nomor = data.optString("nomor_antrian", "---");

                            txtNomor.setText(nomor);
                            showSuccessAnimation();
                            printAntrian(nomor);
                        } else {
                            showLoading(false);
                            updateStatusWithAnimation("Data kosong", "#F44336");
                            toast("Data tidak ditemukan");
                        }

                    } catch (Exception e) {
                        showLoading(false);
                        updateStatusWithAnimation("Error parsing", "#F44336");
                        toast("Gagal memproses data");
                        Log.e("PARSE_ERROR", e.getMessage());
                    }
                },
                err -> {
                    showLoading(false);

                    if (err.networkResponse != null) {
                        String responseBody = new String(err.networkResponse.data);
                        Log.e("API_ERROR", responseBody);

                        updateStatusWithAnimation("Server error", "#F44336");
                        toast("Error: " + responseBody);
                    } else {
                        updateStatusWithAnimation("Gagal koneksi", "#F44336");
                        toast("Tidak terhubung ke server");
                    }
                }
        );

        queue.add(req);
    }

    // ================= PRINT =================
    private void printAntrian(String nomor) {
        if (!ISCONNECT || binder == null) {
            updateStatusWithAnimation("Printer tidak tersedia", "#F44336");
            return;
        }

        binder.writeDataByYouself(
                new UiExecute() {
                    @Override
                    public void onsucess() {
                        runOnUiThread(() -> {
                            showLoading(false);
                            updateStatusWithAnimation("Cetak antrian sukses ✓", "#4CAF50");
                            toast("Antrian berhasil dicetak");
                        });
                    }

                    @Override
                    public void onfailed() {
                        runOnUiThread(() -> {
                            showLoading(false);
                            updateStatusWithAnimation("Cetak gagal", "#F44336");
                            toast("Gagal mencetak antrian");
                        });
                    }
                },
                () -> {

                    List<byte[]> list = new ArrayList<>();

                    list.add(new byte[]{0x1B, 0x40});

                    // ================= SETUP =================
                    list.add("SIZE 57 mm,120 mm\n".getBytes());
                    list.add("GAP 3 mm,0 mm\n".getBytes());
                    list.add("REFERENCE 0,0\n".getBytes());
                    list.add("OFFSET 0 mm\n".getBytes());
                    list.add("SPEED 4\n".getBytes());
                    list.add("DENSITY 10\n".getBytes());
                    list.add("DIRECTION 1\n".getBytes());
                    list.add("CLS\n".getBytes());

                    // ================= MAPPING =================
                    String prefix = "";
                    String loket = "";

                    if (JENIS_ANTRIAN.equals("REGISTRASI")) {
                        prefix = "R";
                        loket = "1";
                    } else if (JENIS_ANTRIAN.equals("DOKTER")) {

                        if (NAMA_DOKTER.contains("Dr. Nelyan Mokoginta")) {
                            prefix = "N";
                            loket = "2";
                        } else if (NAMA_DOKTER.contains("Dr. Akbar Patuti")) {
                            prefix = "A";
                            loket = "3";
                        }
                    }

                    String nomorFinal = nomor;

                    // ================= HEADER =================
                    list.add("TEXT 40,15,\"2\",0,1,1,\"APOTEK ANUGRAH FARMA\"\n".getBytes());
                    list.add("LINE 20,45,360,45,2\n".getBytes());

                    // ================= JUDUL =================
                    list.add("TEXT 90,60,\"2\",0,1,1,\"NOMOR ANTRIAN\"\n".getBytes());

                    // ================= NOMOR =================
                    list.add(("TEXT 70,100,\"4\",0,2,2,\"" + nomorFinal + "\"\n").getBytes());

                    // ================= GARIS =================
                    list.add("LINE 20,170,360,170,2\n".getBytes());

                    // ================= INFO =================
                    String tanggalJam = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date());

                    if (JENIS_ANTRIAN.equals("DOKTER") && !NAMA_DOKTER.isEmpty()) {
                        list.add(("TEXT 40,185,\"2\",0,1,1,\"Dokter: " + NAMA_DOKTER + "\"\n").getBytes());
                    } else {
                        list.add(("TEXT 40,185,\"2\",0,1,1,\"Layanan: " + JENIS_ANTRIAN + "\"\n").getBytes());
                    }

                    list.add(("TEXT 40,210,\"2\",0,1,1,\"" + tanggalJam + "\"\n").getBytes());

                    // ================= LOKET =================
                    list.add(("TEXT 40,235,\"2\",0,1,1,\"Loket: " + loket + "\"\n").getBytes());

                    // ================= GARIS =================
                    list.add("LINE 20,265,360,265,2\n".getBytes());

                    // ================= FOOTER =================
                    list.add("TEXT 50,285,\"2\",0,1,1,\"Mohon Tunggu Antrian\"\n".getBytes());

                    // ================= PRINT =================
                    list.add("PRINT 1,1\n".getBytes());

                    return list;
                }
        );
    }
    // ================= RESULT =================
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_BT_ENABLE) {
            if (resultCode == RESULT_OK) {
                showBluetoothList();
            } else {
                toast("Bluetooth harus diaktifkan");
                updateStatusWithAnimation("Bluetooth tidak aktif", "#F44336");
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (code == REQ_PERMISSION) {
            if (r.length > 0 && r[0] == getPackageManager().PERMISSION_GRANTED) {
                toast("Izin diberikan");
            } else {
                toast("Izin diperlukan untuk bluetooth");
            }
        }
    }

    // ================= UTIL =================
    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (binder != null) {
            binder.disconnectCurrentPort(null);
        }
        unbindService(conn);
    }
}