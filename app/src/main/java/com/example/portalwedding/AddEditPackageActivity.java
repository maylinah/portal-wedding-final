package com.example.portalwedding;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class AddEditPackageActivity extends AppCompatActivity {

    String selectedImage = "pkg_javanese";
    boolean isEditMode = false;
    String editPackageId = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_edit_package);

        findViewById(R.id.btnBackAddEdit).setOnClickListener(v -> finish());

        TextView tvTitle = findViewById(R.id.tvAddEditTitle);
        ImageView ivPreview = findViewById(R.id.ivPreviewPkg);
        EditText etName = findViewById(R.id.etFormPkgName);
        EditText etCat = findViewById(R.id.etFormPkgCat);
        EditText etLoc = findViewById(R.id.etFormPkgLoc);
        EditText etPrice = findViewById(R.id.etFormPkgPrice);
        EditText etFac = findViewById(R.id.etFormPkgFacilities);
        Button btnSave = findViewById(R.id.btnSimpanPaketForm);

        findViewById(R.id.btnPickJavanese).setOnClickListener(v -> {
            selectedImage = "pkg_javanese";
            ivPreview.setImageResource(R.drawable.pkg_javanese);
        });
        findViewById(R.id.btnPickGarden).setOnClickListener(v -> {
            selectedImage = "pkg_garden";
            ivPreview.setImageResource(R.drawable.pkg_garden);
        });
        findViewById(R.id.btnPickBallroom).setOnClickListener(v -> {
            selectedImage = "pkg_ballroom";
            ivPreview.setImageResource(R.drawable.pkg_ballroom);
        });

        // Cek apakah masuk dalam mode Edit Paket
        if (getIntent().hasExtra("edit_package_json")) {
            isEditMode = true;
            tvTitle.setText("Edit Paket Pernikahan");
            btnSave.setText("Update Paket");
            try {
                JSONObject pkg = new JSONObject(getIntent().getStringExtra("edit_package_json"));
                editPackageId = pkg.getString("package_id");
                selectedImage = pkg.optString("image_name", "pkg_javanese");
                ivPreview.setImageResource(MainActivity.getPackageImageRes(selectedImage));
                etName.setText(pkg.getString("package_name"));
                etCat.setText(pkg.getString("category"));
                etLoc.setText(pkg.getString("location"));
                etPrice.setText(pkg.getString("price"));

                JSONArray facArr = new JSONArray(pkg.getString("facilities"));
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < facArr.length(); i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(facArr.getString(i));
                }
                etFac.setText(sb.toString());
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        btnSave.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String cat = etCat.getText().toString().trim();
            String loc = etLoc.getText().toString().trim();
            String priceStr = etPrice.getText().toString().trim();
            String fac = etFac.getText().toString().trim();

            if (name.isEmpty() || cat.isEmpty() || loc.isEmpty() || priceStr.isEmpty()) {
                Toast.makeText(this, "Lengkapi semua data paket!", Toast.LENGTH_SHORT).show();
                return;
            }

            new Thread(() -> {
                try {
                    URL url = new URL(MainActivity.BASE_URL + "packages.php");
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod(isEditMode ? "PUT" : "POST");
                    conn.setRequestProperty("Content-Type", "application/json");
                    conn.setDoOutput(true);

                    JSONObject body = new JSONObject();
                    if (isEditMode) body.put("package_id", editPackageId);
                    body.put("package_name", name);
                    body.put("category", cat);
                    body.put("location", loc);
                    body.put("price", Integer.parseInt(priceStr));
                    body.put("capacity_pax", 300);
                    body.put("facilities", fac.isEmpty() ? "Dekorasi, Katering" : fac);
                    body.put("image_name", selectedImage);

                    OutputStream os = conn.getOutputStream();
                    os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                    os.close();

                    if (conn.getResponseCode() == 200) {
                        runOnUiThread(() -> {
                            Toast.makeText(this, isEditMode ? "Paket berhasil diperbarui!" : "Paket baru ditambahkan!", Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    }
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "Gagal menyimpan: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            }).start();
        });
    }
}