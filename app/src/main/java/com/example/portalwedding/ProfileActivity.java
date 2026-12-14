package com.example.portalwedding;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class ProfileActivity extends AppCompatActivity {

    TextView tvFullName, tvEmail;
    String currentName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        findViewById(R.id.btnBackProfile).setOnClickListener(v -> finish());

        tvFullName = findViewById(R.id.tvProfileFullName);
        tvEmail = findViewById(R.id.tvProfileEmail);
        Button btnLogout = findViewById(R.id.btnLogoutProfile);

        // Tampilkan nama default sementara dari sesi login
        currentName = LoginActivity.CURRENT_USER_NAME;
        tvFullName.setText(currentName);

        loadProfile();

        // 1. Edit Profil -> Munculkan Dialog Ubah Nama
        findViewById(R.id.menuEditProfil).setOnClickListener(v -> showEditNameDialog());

        // 2. Riwayat Pemesanan -> Buka BookingListActivity
        findViewById(R.id.menuRiwayatPemesanan).setOnClickListener(v ->
                startActivity(new Intent(this, BookingListActivity.class)));

        // 3. Metode Pembayaran
        findViewById(R.id.menuMetodePembayaran).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Metode Pembayaran")
                        .setMessage("• Transfer Bank (BCA / Mandiri / BNI)\n• Virtual Account & QRIS\n• Pembayaran DP 30% setelah status pesanan APPROVED oleh Admin WO.")
                        .setPositiveButton("Tutup", null)
                        .show());

        // 4. Tentang Aplikasi
        findViewById(R.id.menuTentangAplikasi).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Tentang Portal Wedding")
                        .setMessage("Portal Wedding v1.0\nPlatform pemesanan paket pernikahan, dekorasi, katering, dan konsultasi langsung bersama Wedding Organizer terpercaya.")
                        .setPositiveButton("Tutup", null)
                        .show());

        // 5. Syarat & Ketentuan
        findViewById(R.id.menuSyaratKetentuan).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Syarat & Ketentuan")
                        .setMessage("1. Pengajuan jadwal acara akan diverifikasi maksimal 1x24 jam.\n2. Negosiasi detail fasilitas dilakukan melalui ruang chat resmi dengan Admin WO.\n3. Pembatalan H-30 dikenakan biaya administrasi sesuai kesepakatan vendor.")
                        .setPositiveButton("Mengerti", null)
                        .show());

        // 6. Logout (Baik dari baris menu maupun tombol Maroon bawah)
        findViewById(R.id.menuLogoutRow).setOnClickListener(v -> doLogout());
        btnLogout.setOnClickListener(v -> doLogout());
    }

    private void doLogout() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void showEditNameDialog() {
        EditText input = new EditText(this);
        input.setText(currentName);
        input.setPadding(48, 32, 48, 32);

        new AlertDialog.Builder(this)
                .setTitle("Edit Profil")
                .setMessage("Masukkan nama lengkap baru:")
                .setView(input)
                .setPositiveButton("Simpan", (d, w) -> {
                    String newName = input.getText().toString().trim();
                    if (!newName.isEmpty()) {
                        updateProfile(newName);
                    } else {
                        Toast.makeText(this, "Nama tidak boleh kosong!", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void loadProfile() {
        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "profile.php?user_id=" + LoginActivity.CURRENT_USER_ID);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONObject data = new JSONObject(sb.toString()).getJSONObject("data");
                runOnUiThread(() -> {
                    try {
                        currentName = data.getString("full_name");
                        tvFullName.setText(currentName);
                        tvEmail.setText(data.getString("email") + " • " + data.getString("role").toUpperCase());
                    } catch (Exception e) { e.printStackTrace(); }
                });
            } catch (Exception e) { e.printStackTrace(); }
        }).start();
    }

    private void updateProfile(String newName) {
        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "profile.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("PUT");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                JSONObject body = new JSONObject();
                body.put("user_id", LoginActivity.CURRENT_USER_ID);
                body.put("full_name", newName);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                if (conn.getResponseCode() == 200) {
                    runOnUiThread(() -> {
                        currentName = newName;
                        LoginActivity.CURRENT_USER_NAME = newName;
                        tvFullName.setText(newName);
                        Toast.makeText(this, "Profil berhasil diperbarui!", Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Gagal: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }
}