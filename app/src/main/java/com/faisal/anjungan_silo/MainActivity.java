package com.faisal.anjungan_silo;

import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;

// SDK Printer
import net.posprinter.posprinterface.IMyBinder;
import net.posprinter.posprinterface.UiExecute;
import net.posprinter.posprinterface.ProcessData;
import net.posprinter.service.PosprinterService;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    TextView txtNomor, txtStatus;
    Button btnPrint, btnPilihPrinter;

    private static final String TAG = "DEBUG_APP";
    private static final String URL_API = "http://192.168.1.5:8000/api/cetak-antrian";

    // Daftar Dokter (dipersingkat agar muat di kertas 57mm)
    private static final String[] DAFTAR_DOKTER = {
            "Dr. Nelyan Mokoginta",
            "Dr. Akbar Patuti"
    };

    private String NAMA_DOKTER = "";

    public static IMyBinder binder;
    public static boolean ISCONNECT = false;

    private String PRINTER_MAC = "";
    boolean isServiceReady = false;
    BluetoothAdapter bluetoothAdapter;

    ServiceConnection conn = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
            binder = (IMyBinder) iBinder;
            isServiceReady = true;
            Log.e(TAG, "Service connected");
            runOnUiThread(() -> Toast.makeText(MainActivity.this, "Service siap!", Toast.LENGTH_SHORT).show());
        }

        @Override
        public void onServiceDisconnected(ComponentName componentName) {
            ISCONNECT = false;
            Log.e(TAG, "Service disconnected");
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        txtNomor = findViewById(R.id.txtNomor);
        txtStatus = findViewById(R.id.txtStatus);
        btnPrint = findViewById(R.id.btnPrint);
        btnPilihPrinter = findViewById(R.id.btnPilihPrinter);

        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();

        // Bind service printer
        Intent intent = new Intent(this, PosprinterService.class);
        bindService(intent, conn, BIND_AUTO_CREATE);

        btnPilihPrinter.setOnClickListener(v -> showBluetoothList());

        btnPrint.setOnClickListener(v -> {
            if (!isServiceReady) {
                Toast.makeText(this, "Service belum siap, tunggu sebentar...", Toast.LENGTH_SHORT).show();
                return;
            }

            if (PRINTER_MAC.isEmpty()) {
                showBluetoothList();
                return;
            }

            if (!ISCONNECT) {
                txtStatus.setText("🔵 Menghubungkan printer...");
                connectPrinterAndPrintAntrian();
            } else {
                showDokterPickerDialog();
            }
        });
    }

    // ================= LIST BLUETOOTH =================
    private void showBluetoothList() {
        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Bluetooth tidak tersedia!", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!bluetoothAdapter.isEnabled()) {
            bluetoothAdapter.enable();
        }

        Set<BluetoothDevice> pairedDevices = bluetoothAdapter.getBondedDevices();

        List<String> list = new ArrayList<>();
        List<String> macList = new ArrayList<>();

        for (BluetoothDevice device : pairedDevices) {
            list.add(device.getName() + "\n" + device.getAddress());
            macList.add(device.getAddress());
        }

        if (list.isEmpty()) {
            Toast.makeText(this, "Tidak ada device Bluetooth!", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Pilih Printer");

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, list);

        builder.setAdapter(adapter, (dialog, which) -> {
            PRINTER_MAC = macList.get(which);
            txtStatus.setText("🔵 Printer dipilih - Belum connect");
            Toast.makeText(this, "Printer dipilih: " + list.get(which).split("\n")[0], Toast.LENGTH_SHORT).show();
        });

        builder.show();
    }

    // ================= PILIH DOKTER =================
    private void showDokterPickerDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Pilih Dokter Tujuan");

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, DAFTAR_DOKTER);

        builder.setAdapter(adapter, (dialog, which) -> {
            NAMA_DOKTER = DAFTAR_DOKTER[which];
            txtStatus.setText("🟢 Dokter: " + NAMA_DOKTER);
            Toast.makeText(this, "Dokter dipilih: " + NAMA_DOKTER, Toast.LENGTH_SHORT).show();

            // Langsung print setelah pilih dokter
            getAntrianDanPrint();
        });

        builder.setNegativeButton("Batal", null);
        builder.show();
    }

    // ================= CONNECT PRINTER =================
    private void connectPrinter() {
        if (binder == null) {
            Toast.makeText(this, "Service belum siap!", Toast.LENGTH_SHORT).show();
            return;
        }

        txtNomor.setText("Menghubungkan printer...");

        binder.connectBtPort(PRINTER_MAC, new UiExecute() {
            @Override
            public void onsucess() {
                ISCONNECT = true;
                runOnUiThread(() -> {
                    txtNomor.setText("Printer terhubung!");
                    Toast.makeText(MainActivity.this, "✅ Connected", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onfailed() {
                ISCONNECT = false;
                runOnUiThread(() -> {
                    txtNomor.setText("Gagal konek!");
                    Toast.makeText(MainActivity.this, "❌ Gagal konek", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    // ================= CONNECT + PRINT ANTRIAN =================
    private void connectPrinterAndPrintAntrian() {
        if (binder == null) {
            Toast.makeText(this, "Service belum siap!", Toast.LENGTH_SHORT).show();
            return;
        }

        Log.e(TAG, "Auto-connect untuk print antrian");

        binder.connectBtPort(PRINTER_MAC, new UiExecute() {
            @Override
            public void onsucess() {
                ISCONNECT = true;
                runOnUiThread(() -> {
                    txtStatus.setText("🟢 Printer terhubung!");
                    btnPilihPrinter.setVisibility(Button.GONE);
                    Toast.makeText(MainActivity.this, "✅ Connected", Toast.LENGTH_SHORT).show();
                    showDokterPickerDialog();
                });
            }

            @Override
            public void onfailed() {
                ISCONNECT = false;
                runOnUiThread(() -> {
                    txtStatus.setText("🔴 Gagal connect!");
                    Toast.makeText(MainActivity.this, "❌ Gagal konek", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    // ================= API =================
    private void getAntrianDanPrint() {
        txtStatus.setText("⏳ Mengambil data antrian...");
        RequestQueue queue = Volley.newRequestQueue(this);

        JSONObject body = new JSONObject();
        try {
            body.put("nama_dokter", NAMA_DOKTER);
            Log.e(TAG, "Request antrian untuk dokter: " + NAMA_DOKTER);
        } catch (Exception e) {}

        JsonObjectRequest request = new JsonObjectRequest(Request.Method.POST, URL_API, body,
                response -> {
                    try {
                        JSONObject data = response.getJSONObject("data");
                        String nomor = data.getString("nomor_antrian");

                        txtNomor.setText(nomor);
                        txtStatus.setText("🖨️ Printing...");
                        printAntrian(nomor);

                    } catch (Exception e) {
                        txtStatus.setText("❌ Error parse data");
                        Log.e(TAG, "Error parse: " + e.getMessage());
                    }
                },
                error -> {
                    txtStatus.setText("❌ API Error");
                    Log.e(TAG, "API Error: " + error.getMessage());
                    Toast.makeText(this, "Gagal ambil data dari server", Toast.LENGTH_SHORT).show();
                }
        );

        queue.add(request);
    }

    // ================= PRINT ANTRIAN (TSC MODE) =================
    private void printAntrian(String nomor) {
        if (!ISCONNECT || binder == null) {
            Toast.makeText(this, "Printer belum connect!", Toast.LENGTH_SHORT).show();
            return;
        }

        Log.e(TAG, "Print antrian TSC untuk nomor: " + nomor);

        binder.writeDataByYouself(
                new UiExecute() {
                    @Override
                    public void onsucess() {
                        Log.e(TAG, "Print antrian BERHASIL dikirim");
                        runOnUiThread(() -> {
                            Toast.makeText(MainActivity.this, "✅ Print antrian OK", Toast.LENGTH_LONG).show();
                            txtStatus.setText("✅ Berhasil print!");
                        });
                    }

                    @Override
                    public void onfailed() {
                        Log.e(TAG, "Print antrian GAGAL");
                        runOnUiThread(() -> {
                            Toast.makeText(MainActivity.this, "❌ Print antrian gagal", Toast.LENGTH_LONG).show();
                            txtStatus.setText("❌ Gagal print!");
                        });
                    }
                },
                new ProcessData() {
                    @Override
                    public List<byte[]> processDataBeforeSend() {
                        List<byte[]> list = new ArrayList<>();

                        list.add(new byte[]{0x1B, 0x40});

                        list.add("SIZE 57 mm,120 mm\n".getBytes());
                        list.add("GAP 3 mm,0 mm\n".getBytes());
                        list.add("REFERENCE 0,0\n".getBytes());   // 🔥 WAJIB
                        list.add("OFFSET 0 mm\n".getBytes());     // 🔥 WAJIB
                        list.add("SPEED 4\n".getBytes());
                        list.add("DENSITY 10\n".getBytes());
                        list.add("DIRECTION 1\n".getBytes());
                        list.add("CLS\n".getBytes());

                        // HEADER
                        list.add("TEXT 70,20,\"2\",0,1,1,\"APOTEK ANUGRAH FARMA\"\n".getBytes());
                        list.add("TEXT 40,45,\"1\",0,1,1,\"====================================\"\n".getBytes());

                        // NOMOR
                        list.add("TEXT 90,75,\"2\",0,1,1,\"NOMOR ANTRIAN\"\n".getBytes());
                        list.add(("TEXT 75,110,\"4\",0,2,2,\"" + nomor + "\"\n").getBytes());



                        // DOKTER
                        list.add(("TEXT 40,190,\"2\",0,1,1,\"" + NAMA_DOKTER + "\"\n").getBytes());

                        // TANGGAL
                        String tanggalJam = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date());
                        list.add(("TEXT 40,220,\"2\",0,1,1,\"" + tanggalJam + "\"\n").getBytes());

                        // LOKET
                        list.add("TEXT 40,250,\"2\",0,1,1,\"Loket: 1\"\n".getBytes());

                        // GARIS 3
                        list.add("TEXT 40,280,\"1\",0,1,1,\"====================================\"\n".getBytes());

                        // FOOTER (NAIKKAN, JANGAN TERLALU BAWAH!)
                        list.add("TEXT 60,305,\"2\",0,1,1,\"Mohon Tunggu Antrian\"\n".getBytes());
                        list.add("TEXT 100,330,\"2\",0,1,1,\"Terima Kasih\"\n".getBytes());

                        list.add("PRINT 1,1\n".getBytes());

                        return list;
                    }
                }
        );
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (binder != null) {
            binder.disconnectCurrentPort(new UiExecute() {
                @Override public void onsucess() {}
                @Override public void onfailed() {}
            });
        }
        unbindService(conn);
    }
}