package com.example.portalwedding;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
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

public class AdminDashboardActivity extends AppCompatActivity {

    ArrayList<JSONObject> allBookings = new ArrayList<>();
    ArrayList<JSONObject> filteredBookings = new ArrayList<>();
    AdminBookingAdapter adapter;
    TextView tvRingkasanOrder, tvCardTotalPaket, tvStatPaket, tvStatPesanan, tvStatApproved;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        tvRingkasanOrder = findViewById(R.id.tvRingkasanOrder);
        tvCardTotalPaket = findViewById(R.id.tvCardTotalPaket);
        tvStatPaket = findViewById(R.id.tvStatPaket);
        tvStatPesanan = findViewById(R.id.tvStatPesanan);
        tvStatApproved = findViewById(R.id.tvStatApproved);

        findViewById(R.id.btnAdminProfile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        findViewById(R.id.btnAdminLogout).setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });

        findViewById(R.id.cardTambahPaket).setOnClickListener(v ->
                startActivity(new Intent(this, AddEditPackageActivity.class)));
        findViewById(R.id.cardTotalPesanan).setOnClickListener(v -> showSummaryReportDialog());
        findViewById(R.id.cardKelolaPaket).setOnClickListener(v -> showManagePackagesDialog());
        findViewById(R.id.cardLihatKatalog).setOnClickListener(v ->
                startActivity(new Intent(this, MainActivity.class)));
        findViewById(R.id.cardKelolaPesanan).setOnClickListener(v ->
                Toast.makeText(this, "Ketuk tombol Chat atau kartu pesanan di bawah untuk ACC", Toast.LENGTH_SHORT).show());
        findViewById(R.id.cardLaporan).setOnClickListener(v -> showSummaryReportDialog());

        findViewById(R.id.navAdminVendor).setOnClickListener(v -> showManagePackagesDialog());
        findViewById(R.id.navAdminPesanan).setOnClickListener(v -> showSummaryReportDialog());

        EditText etSearch = findViewById(R.id.etAdminSearch);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterBookings(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        ListView listView = findViewById(R.id.listViewAdminBookings);
        adapter = new AdminBookingAdapter();
        listView.setAdapter(adapter);

        loadAllBookings();
        loadPackageCount();

        listView.setOnItemClickListener((parent, view, position, id) ->
                showVerifyDialog(filteredBookings.get(position)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadAllBookings();
        loadPackageCount();
    }

    private void filterBookings(String keyword) {
        filteredBookings.clear();
        String q = keyword.toLowerCase().trim();
        for (JSONObject obj : allBookings) {
            String id = obj.optString("booking_id", "").toLowerCase();
            String pkg = obj.optString("package_name", "").toLowerCase();
            String cust = obj.optString("customer_name", "").toLowerCase();
            if (q.isEmpty() || id.contains(q) || pkg.contains(q) || cust.contains(q)) {
                filteredBookings.add(obj);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void openAdminChatRoom(JSONObject booking) {
        String singleRoomId = resolveCustomerSingleRoomId(booking);
        Intent intent = new Intent(this, BookingChatActivity.class);
        intent.putExtra("booking_id", singleRoomId);
        intent.putExtra("package_name", booking.optString("package_name"));
        intent.putExtra("event_date", booking.optString("event_date"));
        intent.putExtra("customer_name", booking.optString("customer_name"));
        intent.putExtra("customer_phone", booking.optString("customer_phone"));
        intent.putExtra("sender_role", "ADMIN");
        intent.putExtra("role", "ADMIN");
        startActivity(intent);
    }

    private void showPaymentProofDialog(JSONObject booking) {
        String bookingId = booking.optString("booking_id");
        String custName = booking.optString("customer_name", "Customer");
        String proofPath = booking.optString("payment_proof", "");

        if (proofPath.isEmpty()) {
            Toast.makeText(this, "Pemesan belum mengunggah bukti transfer", Toast.LENGTH_SHORT).show();
            return;
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(45, 35, 45, 20);
        layout.setBackgroundColor(Color.WHITE);

        TextView tvInfo = new TextView(this);
        tvInfo.setText("Bukti Transfer • " + bookingId + " (" + custName + ")\nTotal: " + booking.optString("price_formatted", ""));
        tvInfo.setTextSize(13f);
        tvInfo.setTextColor(Color.parseColor("#2B1B1E"));
        tvInfo.setPadding(0, 0, 0, 20);
        layout.addView(tvInfo);

        ImageView ivProof = new ImageView(this);
        ivProof.setAdjustViewBounds(true);
        ivProof.setMaxHeight(950);
        ivProof.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ivProof.setBackgroundColor(Color.parseColor("#F5F0F1"));
        layout.addView(ivProof);

        TextView tvLoading = new TextView(this);
        tvLoading.setText("Memuat foto bukti bayar...");
        tvLoading.setTextSize(12f);
        tvLoading.setTextColor(Color.GRAY);
        tvLoading.setPadding(0, 12, 0, 0);
        layout.addView(tvLoading);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Verifikasi Pembayaran DP")
                .setView(layout)
                .setPositiveButton("✅ Verifikasi Sah (PAID_DP)", (d, w) -> updateBookingStatus(bookingId, "PAID_DP"))
                .setNeutralButton("❌ Tolak Bukti", (d, w) -> updateBookingStatus(bookingId, "APPROVED"))
                .setNegativeButton("Tutup", null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.parseColor("#2E7D32"));

        new Thread(() -> {
            try {
                String fullUrl = MainActivity.BASE_URL + proofPath;
                HttpURLConnection conn = (HttpURLConnection) new URL(fullUrl).openConnection();
                conn.setDoInput(true);
                conn.connect();
                InputStream is = conn.getInputStream();
                Bitmap bmp = BitmapFactory.decodeStream(is);
                is.close();

                runOnUiThread(() -> {
                    if (bmp != null) {
                        ivProof.setImageBitmap(bmp);
                        tvLoading.setVisibility(View.GONE);
                    } else {
                        tvLoading.setText("Gagal memuat gambar bukti transfer.");
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> tvLoading.setText("Error memuat foto: " + e.getMessage()));
            }
        }).start();
    }

    class AdminBookingAdapter extends BaseAdapter {
        @Override public int getCount() { return filteredBookings.size(); }
        @Override public Object getItem(int i) { return filteredBookings.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(AdminDashboardActivity.this)
                        .inflate(R.layout.item_booking, parent, false);

                if (convertView instanceof ViewGroup) {
                    float density = getResources().getDisplayMetrics().density;

                    Button btnChat = new Button(AdminDashboardActivity.this);
                    btnChat.setTag("btn_admin_direct_chat");
                    btnChat.setText("💬 Buka Room Chat Pemesan");
                    btnChat.setTextColor(Color.WHITE);
                    btnChat.setTextSize(12f);
                    btnChat.setTypeface(null, Typeface.BOLD);
                    btnChat.setBackgroundColor(Color.parseColor("#6B1D2F"));
                    btnChat.setFocusable(false);
                    btnChat.setFocusableInTouchMode(false);

                    LinearLayout.LayoutParams lpChat = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, (int) (38 * density));
                    lpChat.topMargin = (int) (10 * density);
                    btnChat.setLayoutParams(lpChat);

                    Button btnProof = new Button(AdminDashboardActivity.this);
                    btnProof.setTag("btn_admin_view_proof");
                    btnProof.setText("👁️ Lihat Bukti Transfer DP");
                    btnProof.setTextColor(Color.WHITE);
                    btnProof.setTextSize(12f);
                    btnProof.setTypeface(null, Typeface.BOLD);
                    btnProof.setBackgroundColor(Color.parseColor("#2E7D32"));
                    btnProof.setFocusable(false);
                    btnProof.setFocusableInTouchMode(false);

                    LinearLayout.LayoutParams lpProof = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, (int) (38 * density));
                    lpProof.topMargin = (int) (8 * density);
                    btnProof.setLayoutParams(lpProof);

                    ((ViewGroup) convertView).addView(btnChat);
                    ((ViewGroup) convertView).addView(btnProof);
                }
            }

            TextView tvId = convertView.findViewById(R.id.tvItemBookingId);
            TextView tvStatus = convertView.findViewById(R.id.tvItemStatus);
            TextView tvPkg = convertView.findViewById(R.id.tvItemPackageName);
            TextView tvDateVenue = convertView.findViewById(R.id.tvItemDateVenue);
            TextView tvPrice = convertView.findViewById(R.id.tvItemPrice);
            Button btnChat = convertView.findViewWithTag("btn_admin_direct_chat");
            Button btnProof = convertView.findViewWithTag("btn_admin_view_proof");

            try {
                JSONObject obj = filteredBookings.get(position);
                String status = obj.optString("booking_status", "PENDING");
                String proof = obj.optString("payment_proof", "");

                tvId.setText(obj.getString("booking_id") + " • " + obj.optString("customer_name", "Customer"));
                // Persingkat teks status panjang agar tidak terpotong di badge XML
                if ("WAITING_VERIFICATION".equalsIgnoreCase(status)) {
                    tvStatus.setText("CEK DP");
                } else {
                    tvStatus.setText(status);
                }
                tvPkg.setText(obj.getString("package_name"));
                tvDateVenue.setText("Tgl: " + obj.getString("event_date") + " • " + obj.getString("venue_location"));
                tvPrice.setText(obj.getString("price_formatted"));

                if (btnChat != null) {
                    btnChat.setOnClickListener(v -> openAdminChatRoom(obj));
                }
                if (btnProof != null) {
                    if (!proof.isEmpty()) {
                        btnProof.setVisibility(View.VISIBLE);
                        if ("PAID_DP".equalsIgnoreCase(status)) {
                            btnProof.setText("✅ Bukti DP Terverifikasi (Lihat Foto)");
                            btnProof.setBackgroundColor(Color.parseColor("#2E7D32"));
                        } else {
                            btnProof.setText("👁️ Lihat & Verifikasi Bukti Transfer DP");
                            btnProof.setBackgroundColor(Color.parseColor("#B26A00"));
                        }
                        btnProof.setOnClickListener(v -> showPaymentProofDialog(obj));
                    } else {
                        btnProof.setVisibility(View.GONE);
                    }
                }
            } catch (Exception e) { e.printStackTrace(); }
            return convertView;
        }
    }

    private void loadPackageCount() {
        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "packages.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONArray arr = new JSONObject(sb.toString()).getJSONArray("data");
                int count = arr.length();
                runOnUiThread(() -> {
                    tvCardTotalPaket.setText("Total Paket (" + count + ")");
                    tvStatPaket.setText(String.valueOf(count));
                });
            } catch (Exception e) { e.printStackTrace(); }
        }).start();
    }

    private void loadAllBookings() {
        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "bookings.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONArray arr = new JSONObject(sb.toString()).getJSONArray("data");
                allBookings.clear();
                int approvedCount = 0;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    allBookings.add(obj);
                    String st = obj.optString("booking_status");
                    if ("APPROVED".equalsIgnoreCase(st) || "PAID_DP".equalsIgnoreCase(st)) {
                        approvedCount++;
                    }
                }
                int finalApproved = approvedCount;
                runOnUiThread(() -> {
                    filterBookings("");
                    tvRingkasanOrder.setText("Total Pesanan (" + allBookings.size() + ")");
                    tvStatPesanan.setText(String.valueOf(allBookings.size()));
                    tvStatApproved.setText(String.valueOf(finalApproved));
                });
            } catch (Exception e) { e.printStackTrace(); }
        }).start();
    }

    private void showSummaryReportDialog() {
        int approved = 0, pending = 0, rejected = 0;
        long totalRevenue = 0;

        for (JSONObject obj : allBookings) {
            String st = obj.optString("booking_status", "");
            long price = obj.optLong("price", 0);
            if ("APPROVED".equalsIgnoreCase(st) || "PAID_DP".equalsIgnoreCase(st)) {
                approved++;
                totalRevenue += price;
            } else if ("REJECTED".equalsIgnoreCase(st)) {
                rejected++;
            } else {
                pending++;
            }
        }

        String formattedRevenue = "Rp " + String.format("%,d", totalRevenue).replace(',', '.');

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(Color.parseColor("#FFFFFF"));
        layout.setPadding(60, 50, 60, 30);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("📊 Laporan Keuangan");
        tvTitle.setTextSize(19);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.parseColor("#6B1D2F"));
        layout.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText("Ringkasan transaksi Portal Wedding");
        tvSub.setTextSize(12.5f);
        tvSub.setTextColor(Color.parseColor("#777777"));
        tvSub.setPadding(0, 6, 0, 28);
        layout.addView(tvSub);

        TextView tvRev = new TextView(this);
        tvRev.setText("Total Pendapatan (Approved / DP):\n" + formattedRevenue);
        tvRev.setTextSize(15);
        tvRev.setTypeface(null, Typeface.BOLD);
        tvRev.setTextColor(Color.parseColor("#6B1D2F"));
        tvRev.setBackgroundColor(Color.parseColor("#FAF5F6"));
        tvRev.setPadding(32, 24, 32, 24);
        layout.addView(tvRev);

        TextView tvDetail = new TextView(this);
        tvDetail.setText("\n• Total Pesanan Masuk : " + allBookings.size() + " pesanan"
                + "\n• Disetujui / DP Sah   : " + approved + " pesanan"
                + "\n• Menunggu / Cek DP    : " + pending + " pesanan"
                + "\n• Ditolak (Rejected)      : " + rejected + " pesanan");
        tvDetail.setTextSize(13.5f);
        tvDetail.setLineSpacing(10f, 1f);
        tvDetail.setTextColor(Color.parseColor("#2B1B1E"));
        layout.addView(tvDetail);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(layout)
                .setPositiveButton("Tutup", null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.parseColor("#6B1D2F"));
    }

    private String resolveCustomerSingleRoomId(JSONObject selectedBooking) {
        String targetUserId = selectedBooking.optString("user_id", "");
        String targetCustName = selectedBooking.optString("customer_name", "");

        for (JSONObject b : allBookings) {
            if (!targetUserId.isEmpty() && targetUserId.equals(b.optString("user_id", ""))) {
                return b.optString("booking_id");
            }
            if (!targetCustName.isEmpty() && targetCustName.equalsIgnoreCase(b.optString("customer_name", ""))) {
                return b.optString("booking_id");
            }
        }
        return selectedBooking.optString("booking_id");
    }

    private void showVerifyDialog(JSONObject booking) {
        String bookingId = booking.optString("booking_id");
        String[] actions = {
                "💬 Chat / Deal dengan Pemesan",
                "👁️ Lihat Bukti Transfer DP",
                "✅ Setujui Pesanan (APPROVED)",
                "💰 Verifikasi DP Sah (PAID_DP)",
                "❌ Tolak Pesanan (REJECTED)"
        };
        new AlertDialog.Builder(this)
                .setTitle("Kelola Pesanan " + bookingId)
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        openAdminChatRoom(booking);
                    } else if (which == 1) {
                        showPaymentProofDialog(booking);
                    } else if (which == 2) {
                        updateBookingStatus(bookingId, "APPROVED");
                    } else if (which == 3) {
                        updateBookingStatus(bookingId, "PAID_DP");
                    } else {
                        updateBookingStatus(bookingId, "REJECTED");
                    }
                }).show();
    }

    private void updateBookingStatus(String bookingId, String status) {
        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "bookings.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("PUT");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                JSONObject body = new JSONObject();
                body.put("booking_id", bookingId);
                body.put("booking_status", status);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                if (conn.getResponseCode() == 200) {
                    runOnUiThread(() -> {
                        Toast.makeText(this, "Status diubah ke " + status, Toast.LENGTH_SHORT).show();
                        loadAllBookings();
                    });
                }
            } catch (Exception e) { e.printStackTrace(); }
        }).start();
    }

    private void showManagePackagesDialog() {
        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "packages.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONArray arr = new JSONObject(sb.toString()).getJSONArray("data");
                String[] names = new String[arr.length()];
                JSONObject[] items = new JSONObject[arr.length()];

                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    items[i] = obj;
                    names[i] = obj.getString("package_name") + " (" + obj.getString("price_formatted") + ")";
                }

                runOnUiThread(() -> new AlertDialog.Builder(this)
                        .setTitle("Pilih Paket (Edit / Hapus)")
                        .setItems(names, (d, which) -> showPackageActionDialog(items[which]))
                        .setNegativeButton("Tutup", null)
                        .show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void showPackageActionDialog(JSONObject pkg) {
        String[] actions = {"Edit Paket Ini", "Hapus Paket Ini"};
        try {
            String pkgName = pkg.getString("package_name");
            String pkgId = pkg.getString("package_id");
            new AlertDialog.Builder(this)
                    .setTitle(pkgName)
                    .setItems(actions, (d, which) -> {
                        if (which == 0) {
                            Intent intent = new Intent(this, AddEditPackageActivity.class);
                            intent.putExtra("edit_package_json", pkg.toString());
                            startActivity(intent);
                        } else {
                            deletePackage(pkgId);
                        }
                    }).show();
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void deletePackage(String packageId) {
        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "packages.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("DELETE");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                JSONObject body = new JSONObject();
                body.put("package_id", packageId);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                if (conn.getResponseCode() == 200) {
                    runOnUiThread(() -> {
                        Toast.makeText(this, "Paket berhasil dihapus!", Toast.LENGTH_SHORT).show();
                        loadPackageCount();
                    });
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Gagal menghapus: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }
}