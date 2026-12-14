package com.example.portalwedding;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

public class BookingChatActivity extends AppCompatActivity {

    private static final String ADMIN_WA_PHONE = "6289620897843";

    String bookingId, packageName, eventDate, customerName, customerPhone, currentRole, currentName;
    ArrayList<JSONObject> messageList = new ArrayList<>();
    ChatAdapter adapter;
    ListView listView;
    EditText etChatMessage;
    Handler autoRefreshHandler = new Handler(Looper.getMainLooper());
    Runnable refreshRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking_chat);

        SharedPreferences prefs = getSharedPreferences("PortalWeddingPrefs", MODE_PRIVATE);

        bookingId = getIntent().getStringExtra("booking_id");
        packageName = getIntent().getStringExtra("package_name");
        eventDate = getIntent().getStringExtra("event_date");
        customerName = getIntent().getStringExtra("customer_name");
        customerPhone = getIntent().getStringExtra("customer_phone");

        // Prioritaskan role dari Intent, lalu LoginActivity, lalu SharedPreferences
        String intentRole = getIntent().getStringExtra("role");
        if (intentRole == null || intentRole.isEmpty()) {
            intentRole = getIntent().getStringExtra("sender_role");
        }
        if (intentRole != null && !intentRole.isEmpty()) {
            currentRole = intentRole;
        } else if (LoginActivity.CURRENT_USER_ROLE != null && !LoginActivity.CURRENT_USER_ROLE.isEmpty()) {
            currentRole = LoginActivity.CURRENT_USER_ROLE.toUpperCase();
        } else {
            currentRole = prefs.getString("role", "CUSTOMER");
        }

        // Ambil nama pengirim asli agar tidak muncul sebagai "User"
        if ("ADMIN".equalsIgnoreCase(currentRole) || "VENDOR".equalsIgnoreCase(currentRole)) {
            currentRole = "ADMIN";
            currentName = "Admin WO";
        } else {
            currentRole = "CUSTOMER";
            if (LoginActivity.CURRENT_USER_NAME != null && !LoginActivity.CURRENT_USER_NAME.trim().isEmpty()) {
                currentName = LoginActivity.CURRENT_USER_NAME.trim();
            } else if (customerName != null && !customerName.trim().isEmpty()) {
                currentName = customerName.trim();
            } else {
                currentName = prefs.getString("full_name", "Customer");
            }
        }

        TextView tvTitle = findViewById(R.id.tvChatTitle);
        TextView tvSub = findViewById(R.id.tvChatSubtitle);
        etChatMessage = findViewById(R.id.etChatMessage);

        if ("ADMIN".equalsIgnoreCase(currentRole)) {
            tvTitle.setText("Chat Pemesan: " + (customerName != null && !customerName.isEmpty() ? customerName : "Customer"));
        } else {
            tvTitle.setText("Diskusi dengan Admin WO");
        }
        tvSub.setText(bookingId + " • " + packageName);

        findViewById(R.id.btnBackChat).setOnClickListener(v -> finish());
        findViewById(R.id.btnOpenWhatsApp).setOnClickListener(v -> openWhatsAppChat());
        findViewById(R.id.btnSendChat).setOnClickListener(v -> sendMessage());

        listView = findViewById(R.id.listViewChat);
        adapter = new ChatAdapter();
        listView.setAdapter(adapter);

        loadMessages();

        // Auto refresh pesan setiap 3 detik
        refreshRunnable = new Runnable() {
            @Override
            public void run() {
                loadMessages();
                autoRefreshHandler.postDelayed(this, 3000);
            }
        };
        autoRefreshHandler.postDelayed(refreshRunnable, 3000);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        autoRefreshHandler.removeCallbacks(refreshRunnable);
    }

    private void openWhatsAppChat() {
        try {
            String targetPhone;
            String templateText;

            if ("ADMIN".equalsIgnoreCase(currentRole)) {
                targetPhone = formatPhoneTo62(customerPhone);
                templateText = "Halo Kak " + (customerName != null ? customerName : "") +
                        ", kami dari *Portal Wedding* ingin mendiskusikan detail pesanan *" + packageName +
                        "* (" + bookingId + ") untuk tanggal *" + eventDate + "*.";
            } else {
                targetPhone = ADMIN_WA_PHONE;
                templateText = "Halo Admin *Portal Wedding*, saya *" + currentName +
                        "* ingin berdiskusi mengenai pesanan saya *" + packageName +
                        "* (" + bookingId + ") untuk tanggal *" + eventDate + "*.";
            }

            String url = "https://api.whatsapp.com/send?phone=" + targetPhone +
                    "&text=" + URLEncoder.encode(templateText, "UTF-8");
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "WhatsApp tidak terpasang di perangkat ini", Toast.LENGTH_SHORT).show();
        }
    }

    private String formatPhoneTo62(String raw) {
        if (raw == null || raw.trim().isEmpty()) return ADMIN_WA_PHONE;
        String clean = raw.replaceAll("[^0-9]", "");
        if (clean.startsWith("0")) {
            clean = "62" + clean.substring(1);
        }
        return clean;
    }

    private void loadMessages() {
        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "chat.php?booking_id=" + bookingId);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONArray arr = new JSONObject(sb.toString()).getJSONArray("data");
                if (arr.length() != messageList.size()) {
                    messageList.clear();
                    for (int i = 0; i < arr.length(); i++) messageList.add(arr.getJSONObject(i));
                    runOnUiThread(() -> {
                        adapter.notifyDataSetChanged();
                        if (!messageList.isEmpty()) {
                            listView.setSelection(messageList.size() - 1);
                        }
                    });
                }
            } catch (Exception e) { e.printStackTrace(); }
        }).start();
    }

    private void sendMessage() {
        String text = etChatMessage.getText().toString().trim();
        if (text.isEmpty()) return;
        etChatMessage.setText("");

        new Thread(() -> {
            try {
                URL url = new URL(MainActivity.BASE_URL + "chat.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                JSONObject body = new JSONObject();
                body.put("booking_id", bookingId);
                body.put("sender_role", currentRole);
                body.put("sender_name", currentName);
                body.put("message_text", text);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                if (conn.getResponseCode() == 200) {
                    runOnUiThread(this::loadMessages);
                }
            } catch (Exception e) { e.printStackTrace(); }
        }).start();
    }

    class ChatAdapter extends BaseAdapter {
        @Override public int getCount() { return messageList.size(); }
        @Override public Object getItem(int i) { return messageList.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(BookingChatActivity.this)
                        .inflate(R.layout.item_chat_message, parent, false);
            }
            LinearLayout container = convertView.findViewById(R.id.layoutBubbleContainer);
            LinearLayout box = convertView.findViewById(R.id.layoutBubbleBox);
            TextView tvSender = convertView.findViewById(R.id.tvChatSender);
            TextView tvText = convertView.findViewById(R.id.tvChatText);
            TextView tvTime = convertView.findViewById(R.id.tvChatTime);

            try {
                JSONObject obj = messageList.get(position);
                String role = obj.getString("sender_role");
                String name = obj.optString("sender_name", "");
                if (name.isEmpty() || "User".equalsIgnoreCase(name)) {
                    name = "ADMIN".equalsIgnoreCase(role) ? "Admin WO" : (customerName != null ? customerName : "Customer");
                }
                String msg = obj.getString("message_text");
                String time = obj.optString("created_at", "");
                if (time.length() >= 16) time = time.substring(11, 16);

                boolean isMe = role.equalsIgnoreCase(currentRole);
                container.setGravity(isMe ? Gravity.END : Gravity.START);

                if (isMe) {
                    box.setBackgroundColor(Color.parseColor("#6B1D2F"));
                    tvSender.setText("Anda (" + name + ")");
                    tvSender.setTextColor(Color.parseColor("#F8DCE2"));
                    tvText.setTextColor(Color.parseColor("#FFFFFF"));
                    tvTime.setTextColor(Color.parseColor("#E0C4CA"));
                } else {
                    box.setBackgroundResource(R.drawable.bg_card_wedding);
                    tvSender.setText(name + " (" + role + ")");
                    tvSender.setTextColor(Color.parseColor("#6B1D2F"));
                    tvText.setTextColor(Color.parseColor("#2B1B1E"));
                    tvTime.setTextColor(Color.parseColor("#888888"));
                }
                tvText.setText(msg);
                tvTime.setText(time);
            } catch (Exception e) { e.printStackTrace(); }
            return convertView;
        }
    }
}