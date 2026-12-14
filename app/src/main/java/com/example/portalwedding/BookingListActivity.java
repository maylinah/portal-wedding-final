package com.example.portalwedding;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

public class BookingListActivity extends AppCompatActivity {

    ArrayList<JSONObject> bookingList = new ArrayList<>();
    BookingCardAdapter adapter;
    String pendingUploadBookingId = "";

    ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null && !pendingUploadBookingId.isEmpty()) {
                    uploadPaymentProof(pendingUploadBookingId, uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking_list);

        findViewById(R.id.btnBackBooking).setOnClickListener(v -> finish());

        ListView listView = findViewById(R.id.listViewBookings);
        adapter = new BookingCardAdapter();
        listView.setAdapter(adapter);

        loadBookings();

        listView.setOnItemClickListener((parent, view, position, id) -> {
            showActionDialog(bookingList.get(position));
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadBookings();
    }

    private void openChatRoom(JSONObject booking) {
        JSONObject mainRoom = bookingList.isEmpty() ? booking : bookingList.get(0);
        Intent intent = new Intent(this, BookingChatActivity.class);
        intent.putExtra("booking_id", mainRoom.optString("booking_id"));
        intent.putExtra("package_name", "Diskusi Semua Pesanan (" + bookingList.size() + " Paket)");
        intent.putExtra("event_date", booking.optString("event_date"));
        intent.putExtra("customer_name", booking.optString("customer_name"));
        intent.putExtra("customer_phone", booking.optString("customer_phone"));
        startActivity(intent);
    }

    private void startUploadFlow(String bookingId) {
        new AlertDialog.Builder(this)
                .setTitle("Pembayaran DP / Pelunasan")
                .setMessage("Silakan transfer DP minimal 30% ke rekening resmi:\n\n🏦 BCA: 8820-1192-44 (a.n. Portal Wedding Indonesia)\n\nSetelah transfer, pilih foto struk/bukti pembayaran dari galeri HP Anda.")
                .setPositiveButton("Pilih Foto Bukti Bayar", (d, w) -> {
                    pendingUploadBookingId = bookingId;
                    pickImageLauncher.launch("image/*");
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void uploadPaymentProof(String bookingId, Uri imageUri) {
        Toast.makeText(this, "Mengunggah bukti transfer...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                InputStream is = getContentResolver().openInputStream(imageUri);
                Bitmap original = BitmapFactory.decodeStream(is);
                if (is != null) is.close();

                // Perkecil resolusi agar upload cepat dan ringan
                int maxDim = 900;
                int w = original.getWidth();
                int h = original.getHeight();
                if (w > maxDim || h > maxDim) {
                    float scale = Math.min((float) maxDim / w, (float) maxDim / h);
                    original = Bitmap.createScaledBitmap(original, Math.round(w * scale), Math.round(h * scale), true);
                }

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                original.compress(Bitmap.CompressFormat.JPEG, 75, baos);
                String base64Img = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);

                URL url = new URL(MainActivity.BASE_URL + "bookings.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                JSONObject body = new JSONObject();
                body.put("action", "upload_proof");
                body.put("booking_id", bookingId);
                body.put("image_base64", base64Img);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                if (conn.getResponseCode() == 200) {
                    runOnUiThread(() -> {
                        Toast.makeText(this, "Bukti pembayaran berhasil diunggah!", Toast.LENGTH_LONG).show();
                        loadBookings();
                    });
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Gagal upload: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    class BookingCardAdapter extends BaseAdapter {
        @Override public int getCount() { return bookingList.size(); }
        @Override public Object getItem(int i) { return bookingList.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(BookingListActivity.this)
                        .inflate(R.layout.item_booking, parent, false);

                if (convertView instanceof ViewGroup) {
                    float density = getResources().getDisplayMetrics().density;

                    Button btnChat = new Button(BookingListActivity.this);
                    btnChat.setTag("btn_direct_chat");
                    btnChat.setText("💬 Chat & Negosiasi dengan Admin WO");
                    btnChat.setTextColor(Color.parseColor("#6B1D2F"));
                    btnChat.setTextSize(12f);
                    btnChat.setTypeface(null, android.graphics.Typeface.BOLD);
                    btnChat.setBackgroundResource(R.drawable.bg_pill_blush);
                    btnChat.setBackgroundTintList(null);
                    btnChat.setFocusable(false);
                    btnChat.setFocusableInTouchMode(false);

                    LinearLayout.LayoutParams lpChat = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, (int) (40 * density));
                    lpChat.topMargin = (int) (10 * density);
                    btnChat.setLayoutParams(lpChat);

                    Button btnPay = new Button(BookingListActivity.this);
                    btnPay.setTag("btn_upload_dp");
                    btnPay.setText("💳 Upload Bukti Transfer DP");
                    btnPay.setTextColor(Color.WHITE);
                    btnPay.setTextSize(12f);
                    btnPay.setTypeface(null, android.graphics.Typeface.BOLD);
                    btnPay.setBackgroundColor(Color.parseColor("#6B1D2F"));
                    btnPay.setFocusable(false);
                    btnPay.setFocusableInTouchMode(false);

                    LinearLayout.LayoutParams lpPay = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, (int) (40 * density));
                    lpPay.topMargin = (int) (8 * density);
                    btnPay.setLayoutParams(lpPay);

                    ((ViewGroup) convertView).addView(btnChat);
                    ((ViewGroup) convertView).addView(btnPay);
                }
            }

            TextView tvId = convertView.findViewById(R.id.tvItemBookingId);
            TextView tvStatus = convertView.findViewById(R.id.tvItemStatus);
            TextView tvPkg = convertView.findViewById(R.id.tvItemPackageName);
            TextView tvDateVenue = convertView.findViewById(R.id.tvItemDateVenue);
            TextView tvPrice = convertView.findViewById(R.id.tvItemPrice);
            Button btnChat = convertView.findViewWithTag("btn_direct_chat");
            Button btnPay = convertView.findViewWithTag("btn_upload_dp");

            try {
                JSONObject obj = bookingList.get(position);
                String status = obj.optString("booking_status", "PENDING");
                String proof = obj.optString("payment_proof", "");

                tvId.setText(obj.optString("booking_id", ""));
                tvStatus.setText(status);
                tvPkg.setText(obj.optString("package_name", ""));
                tvDateVenue.setText("Tgl: " + obj.optString("event_date", "-") + " • " + obj.optString("venue_location", "-"));
                tvPrice.setText(obj.optString("price_formatted", ""));

                if (btnChat != null) {
                    btnChat.setOnClickListener(v -> openChatRoom(obj));
                }
                if (btnPay != null) {
                    if ("PAID_DP".equalsIgnoreCase(status) || "LUNAS".equalsIgnoreCase(status)) {
                        btnPay.setText("✅ Pembayaran Terverifikasi");
                        btnPay.setBackgroundColor(Color.parseColor("#2E7D32"));
                    } else if (!proof.isEmpty()) {
                        btnPay.setText("⏳ Bukti Terkirim (Ganti Foto)");
                        btnPay.setBackgroundColor(Color.parseColor("#B26A00"));
                    } else {
                        btnPay.setText("💳 Upload Bukti Transfer DP");
                        btnPay.setBackgroundColor(Color.parseColor("#6B1D2F"));
                    }
                    btnPay.setOnClickListener(v -> startUploadFlow(obj.optString("booking_id")));
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
            return convertView;
        }
    }

    private void loadBookings() {
        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "bookings.php?user_id=" + LoginActivity.CURRENT_USER_ID);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(5000);
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONArray arr = new JSONObject(sb.toString()).getJSONArray("data");
                bookingList.clear();
                for (int i = 0; i < arr.length(); i++) {
                    bookingList.add(arr.getJSONObject(i));
                }
                runOnUiThread(() -> adapter.notifyDataSetChanged());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Gagal memuat data: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void showActionDialog(JSONObject booking) {
        String bookingId = booking.optString("booking_id");
        String[] options = {
                "💬 Chat / Deal dengan Admin WO",
                "💳 Upload Bukti Transfer DP",
                "📅 Ubah Tanggal Acara (Reschedule)",
                "❌ Batalkan Pemesanan"
        };
        new AlertDialog.Builder(this)
                .setTitle("Kelola Pesanan " + bookingId)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        openChatRoom(booking);
                    } else if (which == 1) {
                        startUploadFlow(bookingId);
                    } else if (which == 2) {
                        showRescheduleDialog(bookingId);
                    } else {
                        deleteBooking(bookingId);
                    }
                }).show();
    }

    private void showRescheduleDialog(String bookingId) {
        Calendar cal = Calendar.getInstance();
        DatePickerDialog picker = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    String newDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                    updateBookingDate(bookingId, newDate);
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        picker.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        picker.show();
    }

    private void updateBookingDate(String bookingId, String newDate) {
        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "bookings.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("PUT");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                JSONObject body = new JSONObject();
                body.put("booking_id", bookingId);
                body.put("event_date", newDate);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                if (conn.getResponseCode() == 200) {
                    runOnUiThread(() -> {
                        Toast.makeText(this, "Jadwal berhasil diubah!", Toast.LENGTH_SHORT).show();
                        loadBookings();
                    });
                }
            } catch (Exception e) { e.printStackTrace(); }
        }).start();
    }

    private void deleteBooking(String bookingId) {
        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "bookings.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("DELETE");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                JSONObject body = new JSONObject();
                body.put("booking_id", bookingId);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                if (conn.getResponseCode() == 200) {
                    runOnUiThread(() -> {
                        Toast.makeText(this, "Pesanan dibatalkan!", Toast.LENGTH_SHORT).show();
                        loadBookings();
                    });
                }
            } catch (Exception e) { e.printStackTrace(); }
        }).start();
    }
}