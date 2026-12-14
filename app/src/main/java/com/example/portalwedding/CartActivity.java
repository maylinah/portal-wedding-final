package com.example.portalwedding;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

public class CartActivity extends AppCompatActivity {

    LinearLayout containerItems, cardForm;
    TextView tvEmpty, tvTotal;
    Button btnCheckout;
    EditText etTanggal, etTamu, etLokasi;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cart);

        findViewById(R.id.btnBackCart).setOnClickListener(v -> finish());

        containerItems = findViewById(R.id.containerCartItems);
        cardForm = findViewById(R.id.cardCheckoutForm);
        tvEmpty = findViewById(R.id.tvEmptyCart);
        tvTotal = findViewById(R.id.tvCartTotal);
        btnCheckout = findViewById(R.id.btnCheckoutAll);
        etTanggal = findViewById(R.id.etCartTanggal);
        etTamu = findViewById(R.id.etCartTamu);
        etLokasi = findViewById(R.id.etCartLokasi);

        int darkText = Color.parseColor("#251B1E");
        int hintText = Color.parseColor("#7A6A6E");
        etTanggal.setTextColor(darkText);
        etTanggal.setHintTextColor(hintText);
        etTamu.setTextColor(darkText);
        etTamu.setHintTextColor(hintText);
        etLokasi.setTextColor(darkText);
        etLokasi.setHintTextColor(hintText);

        // Pasang kalender klik otomatis format YYYY-MM-DD agar tidak pernah salah ketik
        setupDatePicker(etTanggal);

        btnCheckout.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#6B1D2F")));
        btnCheckout.setTextColor(Color.WHITE);

        renderCart();

        btnCheckout.setOnClickListener(v -> processCheckoutAll());
    }

    private void setupDatePicker(EditText target) {
        target.setFocusable(false);
        target.setClickable(true);
        target.setHint("Ketuk untuk pilih tanggal acara");
        target.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            DatePickerDialog picker = new DatePickerDialog(
                    this,
                    (view, year, month, dayOfMonth) -> {
                        String formatted = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                        target.setText(formatted);
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
            );
            // Minimal pilih tanggal mulai hari ini
            picker.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
            picker.show();
        });
    }

    private void renderCart() {
        containerItems.removeAllViews();
        ArrayList<JSONObject> items = CartManager.getItems();

        if (items.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            cardForm.setVisibility(View.GONE);
            tvTotal.setText("Rp 0");
            btnCheckout.setText("Checkout (0)");
            btnCheckout.setEnabled(false);
            return;
        }

        tvEmpty.setVisibility(View.GONE);
        cardForm.setVisibility(View.VISIBLE);
        btnCheckout.setEnabled(true);

        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            JSONObject pkg = items.get(i);
            View row = LayoutInflater.from(this).inflate(R.layout.item_cart, containerItems, false);

            ImageView iv = row.findViewById(R.id.ivCartImg);
            TextView tvCat = row.findViewById(R.id.tvCartCat);
            TextView tvName = row.findViewById(R.id.tvCartName);
            TextView tvPrice = row.findViewById(R.id.tvCartPrice);
            TextView btnDel = row.findViewById(R.id.btnRemoveCart);

            String key = pkg.optString("package_id", "") + " " + pkg.optString("image_name", "") + " " + pkg.optString("package_name", "");
            iv.setImageResource(MainActivity.getPackageImageRes(key));
            tvCat.setText(pkg.optString("category", "PAKET").toUpperCase());
            tvName.setText(pkg.optString("package_name", ""));
            tvPrice.setText(pkg.optString("price_formatted", ""));

            btnDel.setOnClickListener(v -> {
                CartManager.removeAt(index);
                renderCart();
            });

            containerItems.addView(row);
        }

        tvTotal.setText(CartManager.getFormattedTotal());
        btnCheckout.setText("Checkout (" + items.size() + ")");
    }

    private void processCheckoutAll() {
        String tgl = etTanggal.getText().toString().trim();
        String tamu = etTamu.getText().toString().trim();
        String lokasi = etLokasi.getText().toString().trim();

        if (tgl.isEmpty() || tamu.isEmpty() || lokasi.isEmpty()) {
            Toast.makeText(this, "Pilih tanggal acara, jumlah tamu, dan lokasi!", Toast.LENGTH_SHORT).show();
            return;
        }

        btnCheckout.setEnabled(false);
        btnCheckout.setText("Memproses...");

        new Thread(() -> {
            ArrayList<JSONObject> items = new ArrayList<>(CartManager.getItems());
            if (items.isEmpty()) return;

            StringBuilder daftarNamaPaket = new StringBuilder();
            StringBuilder ringkasanChat = new StringBuilder();
            long totalHarga = 0;

            for (int i = 0; i < items.size(); i++) {
                JSONObject pkg = items.get(i);
                String nama = pkg.optString("package_name", "Paket");
                long harga = pkg.optLong("price", 0);
                totalHarga += harga;

                if (i > 0) daftarNamaPaket.append(" + ");
                daftarNamaPaket.append(nama);

                ringkasanChat.append("\n• ").append(nama)
                        .append(" (").append(pkg.optString("price_formatted", "")).append(")");
            }

            final String gabunganPaket = daftarNamaPaket.toString();
            final String totalHargaStr = "Rp " + String.format("%,d", totalHarga).replace(',', '.');
            final int jumlahPaket = items.size();

            try {
                URL url = new URL(MainActivity.BASE_URL + "bookings.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                JSONObject body = new JSONObject();
                body.put("user_id", LoginActivity.CURRENT_USER_ID);
                body.put("package_id", items.get(0).optString("package_id", "PKG-001"));
                body.put("package_name", gabunganPaket);
                body.put("price", totalHarga);
                body.put("price_formatted", totalHargaStr);
                body.put("event_date", tgl);
                body.put("guest_estimate", Integer.parseInt(tamu));
                body.put("venue_location", lokasi);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    String masterBookingId = fetchSingleRoomBookingId();
                    String autoMsg = "🛍️ CHECKOUT PESANAN GABUNGAN (" + jumlahPaket + " Paket)"
                            + ringkasanChat
                            + "\n\n📅 Tanggal: " + tgl
                            + "\n👥 Tamu: " + tamu + " pax"
                            + "\n📍 Lokasi: " + lokasi
                            + "\n💰 Total Keseluruhan: " + totalHargaStr
                            + "\n\nHalo Admin WO, mohon konfirmasi jadwal & paket di atas ya!";

                    sendAutoOrderSummaryToChat(masterBookingId, autoMsg);

                    runOnUiThread(() -> {
                        CartManager.clear();
                        Toast.makeText(this, "Checkout berhasil menjadi 1 Invoice!", Toast.LENGTH_SHORT).show();
                        Intent chatIntent = new Intent(this, BookingChatActivity.class);
                        chatIntent.putExtra("booking_id", masterBookingId);
                        chatIntent.putExtra("package_name", gabunganPaket);
                        chatIntent.putExtra("event_date", tgl);
                        chatIntent.putExtra("customer_name", LoginActivity.CURRENT_USER_NAME);
                        startActivity(chatIntent);
                        finish();
                    });
                } else {
                    String err = "HTTP " + code;
                    InputStream es = conn.getErrorStream();
                    if (es != null) {
                        BufferedReader br = new BufferedReader(new InputStreamReader(es));
                        err = br.readLine();
                        br.close();
                    }
                    final String finalErr = err;
                    runOnUiThread(() -> {
                        btnCheckout.setEnabled(true);
                        btnCheckout.setText("Checkout (" + CartManager.getCount() + ")");
                        Toast.makeText(this, "Checkout gagal: " + finalErr, Toast.LENGTH_LONG).show();
                    });
                }
            } catch (Exception e) {
                runOnUiThread(() -> {
                    btnCheckout.setEnabled(true);
                    btnCheckout.setText("Checkout (" + CartManager.getCount() + ")");
                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private String fetchSingleRoomBookingId() {
        try {
            URL url = new URL(MainActivity.BASE_URL + "bookings.php?user_id=" + LoginActivity.CURRENT_USER_ID);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();

            JSONArray arr = new JSONObject(sb.toString()).getJSONArray("data");
            if (arr.length() > 0) {
                return arr.getJSONObject(0).optString("booking_id", "BKG-001");
            }
        } catch (Exception ignored) {}
        return "BKG-001";
    }

    private void sendAutoOrderSummaryToChat(String roomBookingId, String messageText) {
        try {
            URL url = new URL(MainActivity.BASE_URL + "chat.php");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);

            JSONObject body = new JSONObject();
            body.put("booking_id", roomBookingId);
            body.put("sender_role", "CUSTOMER");
            body.put("sender_name", LoginActivity.CURRENT_USER_NAME);
            body.put("message_text", messageText);

            OutputStream os = conn.getOutputStream();
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            os.close();
            conn.getResponseCode();
        } catch (Exception ignored) {}
    }
}