package com.example.portalwedding;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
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
import java.util.Calendar;
import java.util.Locale;

public class DetailActivity extends AppCompatActivity {

    String packageId = "PKG-001";
    JSONObject currentPkgObj = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        findViewById(R.id.btnBackDetail).setOnClickListener(v -> finish());

        ImageView ivDetailImage = findViewById(R.id.ivDetailImage);
        TextView tvCategory = findViewById(R.id.tvDetailCategory);
        TextView tvName = findViewById(R.id.tvDetailName);
        TextView tvVendor = findViewById(R.id.tvDetailVendor);
        TextView tvPrice = findViewById(R.id.tvDetailPrice);
        TextView tvFacilities = findViewById(R.id.tvDetailFacilities);

        EditText etTanggal = findViewById(R.id.etTanggal);
        EditText etTamu = findViewById(R.id.etTamu);
        EditText etLokasi = findViewById(R.id.etLokasi);
        Button btnBooking = findViewById(R.id.btnAjukanBooking);

        // Paksa warna teks gelap & tombol Maroon agar kontras meskipun HP dalam Dark Mode
        int darkText = Color.parseColor("#251B1E");
        int hintText = Color.parseColor("#7A6A6E");
        etTanggal.setTextColor(darkText);
        etTanggal.setHintTextColor(hintText);
        etTamu.setTextColor(darkText);
        etTamu.setHintTextColor(hintText);
        etLokasi.setTextColor(darkText);
        etLokasi.setHintTextColor(hintText);

        // Pasang kalender klik otomatis format YYYY-MM-DD
        setupDatePicker(etTanggal);

        btnBooking.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#6B1D2F")));
        btnBooking.setTextColor(Color.WHITE);

        boolean isAdmin = "admin".equals(LoginActivity.CURRENT_USER_ROLE)
                || "vendor".equals(LoginActivity.CURRENT_USER_ROLE);

        if (isAdmin) {
            View formCard = (View) btnBooking.getParent();
            formCard.setVisibility(View.GONE);
        }

        try {
            String rawJson = getIntent().getStringExtra("package_json");
            if (rawJson != null) {
                currentPkgObj = new JSONObject(rawJson);
                packageId = currentPkgObj.optString("package_id", "PKG-001");
                String pkgName = currentPkgObj.optString("package_name", "");

                String combinedKey = packageId + " "
                        + currentPkgObj.optString("image_name", "") + " "
                        + pkgName;
                ivDetailImage.setImageResource(MainActivity.getPackageImageRes(combinedKey));

                tvCategory.setText(currentPkgObj.optString("category", "PAKET").toUpperCase());
                tvName.setText(pkgName);
                tvVendor.setText(currentPkgObj.optString("vendor_name", "Vendor WO") + " • " + currentPkgObj.optString("location", "Jakarta"));
                tvPrice.setText(currentPkgObj.optString("price_formatted", "Rp 35 Jt"));

                String facRaw = currentPkgObj.optString("facilities", "[]");
                JSONArray facArr = new JSONArray(facRaw);
                StringBuilder facSb = new StringBuilder();
                for (int i = 0; i < facArr.length(); i++) {
                    facSb.append("• ").append(facArr.getString(i)).append("\n");
                }
                tvFacilities.setText(facSb.toString().trim());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Tambah Tombol "+ Keranjang Paket" & "Lihat Keranjang" (Ala Shopee)
        if (!isAdmin && currentPkgObj != null && btnBooking.getParent() instanceof ViewGroup) {
            ViewGroup parentLayout = (ViewGroup) btnBooking.getParent();
            int idx = parentLayout.indexOfChild(btnBooking);
            float density = getResources().getDisplayMetrics().density;

            Button btnAddCart = new Button(this);
            btnAddCart.setText("+ Tambah ke Keranjang Paket 🛒");
            btnAddCart.setTextColor(Color.parseColor("#6B1D2F"));
            btnAddCart.setTypeface(null, android.graphics.Typeface.BOLD);
            btnAddCart.setBackgroundResource(R.drawable.bg_pill_blush);
            btnAddCart.setBackgroundTintList(null);

            LinearLayout.LayoutParams lpAdd = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) (48 * density));
            lpAdd.bottomMargin = (int) (8 * density);
            btnAddCart.setLayoutParams(lpAdd);

            Button btnOpenCart = new Button(this);
            btnOpenCart.setText("Lihat Keranjang & Checkout (" + CartManager.getCount() + ")");
            btnOpenCart.setTextColor(Color.parseColor("#6B1D2F"));
            btnOpenCart.setTextSize(12f);
            btnOpenCart.setBackgroundResource(R.drawable.bg_input_rounded);
            btnOpenCart.setBackgroundTintList(null);

            LinearLayout.LayoutParams lpOpen = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) (42 * density));
            lpOpen.bottomMargin = (int) (10 * density);
            btnOpenCart.setLayoutParams(lpOpen);

            parentLayout.addView(btnAddCart, idx);
            parentLayout.addView(btnOpenCart, idx + 1);

            btnAddCart.setOnClickListener(v -> {
                boolean added = CartManager.addToCart(currentPkgObj);
                btnOpenCart.setText("Lihat Keranjang & Checkout (" + CartManager.getCount() + ")");
                if (added) {
                    Toast.makeText(this, "Masuk keranjang! (" + CartManager.getCount() + " paket dipilih)", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Paket ini sudah ada di keranjang!", Toast.LENGTH_SHORT).show();
                }
            });

            btnOpenCart.setOnClickListener(v -> startActivity(new Intent(this, CartActivity.class)));
        }

        btnBooking.setOnClickListener(v -> {
            if (isAdmin) return;

            String tgl = etTanggal.getText().toString().trim();
            String tamu = etTamu.getText().toString().trim();
            String lokasi = etLokasi.getText().toString().trim();

            if (tgl.isEmpty() || tamu.isEmpty() || lokasi.isEmpty()) {
                Toast.makeText(this, "Pilih tanggal acara, jumlah tamu, dan lokasi!", Toast.LENGTH_SHORT).show();
                return;
            }

            new Thread(() -> {
                try {
                    URL url = new URL(MainActivity.BASE_URL + "bookings.php");
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("POST");
                    conn.setRequestProperty("Content-Type", "application/json");
                    conn.setDoOutput(true);

                    JSONObject body = new JSONObject();
                    body.put("user_id", LoginActivity.CURRENT_USER_ID);
                    body.put("package_id", packageId);
                    body.put("event_date", tgl);
                    body.put("guest_estimate", Integer.parseInt(tamu));
                    body.put("venue_location", lokasi);

                    OutputStream os = conn.getOutputStream();
                    os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                    os.close();

                    int code = conn.getResponseCode();
                    InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
                    BufferedReader br = new BufferedReader(new InputStreamReader(is));
                    StringBuilder resp = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) resp.append(line);
                    br.close();

                    String serverMsg = resp.toString();
                    if (code >= 200 && code < 300) {
                        runOnUiThread(() -> {
                            Toast.makeText(this, "Pemesanan berhasil diajukan!", Toast.LENGTH_SHORT).show();
                            startActivity(new Intent(this, BookingListActivity.class));
                            finish();
                        });
                    } else {
                        runOnUiThread(() -> Toast.makeText(this, "Gagal (" + code + "): " + serverMsg, Toast.LENGTH_LONG).show());
                    }
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "Gagal: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            }).start();
        });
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
            picker.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
            picker.show();
        });
    }
}