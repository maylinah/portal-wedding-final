package com.example.portalwedding;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class LoginActivity extends AppCompatActivity {

    public static String CURRENT_USER_ID = "USR-001";
    public static String CURRENT_USER_ROLE = "client";
    public static String CURRENT_USER_NAME = "Alya";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        EditText etEmail = findViewById(R.id.etLoginEmail);
        EditText etPass = findViewById(R.id.etLoginPassword);
        Button btnLogin = findViewById(R.id.btnLogin);
        Button btnFillCustomer = findViewById(R.id.btnFillCustomer);
        Button btnFillAdmin = findViewById(R.id.btnFillAdmin);

        findViewById(R.id.tvGoToRegister).setOnClickListener(v ->
                startActivity(new Intent(LoginActivity.this, RegisterActivity.class)));

        btnFillCustomer.setOnClickListener(v -> {
            etEmail.setText("alya@email.com");
            etPass.setText("hash_password_123");
        });

        btnFillAdmin.setOnClickListener(v -> {
            etEmail.setText("admin@portalwedding.com");
            etPass.setText("admin123");
        });

        btnLogin.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();
            String password = etPass.getText().toString().trim();

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Email dan password wajib diisi!", Toast.LENGTH_SHORT).show();
                return;
            }

            new Thread(() -> {
                try {
                    URL url = new URL(MainActivity.BASE_URL + "login.php");
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("POST");
                    conn.setRequestProperty("Content-Type", "application/json");
                    conn.setConnectTimeout(5000);
                    conn.setDoOutput(true);

                    JSONObject body = new JSONObject();
                    body.put("email", email);
                    body.put("password", password);

                    OutputStream os = conn.getOutputStream();
                    os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                    os.close();

                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    reader.close();

                    JSONObject res = new JSONObject(sb.toString());
                    if ("success".equals(res.getString("status"))) {
                        JSONObject user = res.getJSONObject("user");
                        CURRENT_USER_ID = user.getString("user_id");
                        CURRENT_USER_ROLE = user.getString("role");
                        CURRENT_USER_NAME = user.getString("full_name");

                        runOnUiThread(() -> {
                            Toast.makeText(this, "Selamat datang, " + CURRENT_USER_NAME, Toast.LENGTH_SHORT).show();
                            if ("admin".equals(CURRENT_USER_ROLE) || "vendor".equals(CURRENT_USER_ROLE)) {
                                startActivity(new Intent(this, AdminDashboardActivity.class));
                            } else {
                                startActivity(new Intent(this, MainActivity.class));
                            }
                            finish();
                        });
                    } else {
                        String msg = res.getString("message");
                        runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
                    }
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "Koneksi gagal: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            }).start();
        });
    }
}