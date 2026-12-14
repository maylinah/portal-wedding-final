package com.example.portalwedding;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {

    public static final String BASE_URL = "http://10.161.224.45/portal_wedding_api/";

    ArrayList<JSONObject> allPackages = new ArrayList<>();
    ArrayList<JSONObject> filteredPackages = new ArrayList<>();
    PackageCardAdapter adapter;
    String selectedCategory = "ALL";
    String searchQuery = "";

    LinearLayout chipAll, chipDekorasiCat, chipKateringCat, chipFotografiCat, chipVenueCat;

    public static int getPackageImageRes(String keyOrText) {
        if (keyOrText == null) return R.drawable.pkg_javanese;
        String k = keyOrText.toLowerCase();

        // 3 Paket Utama (All-in-One & Dekorasi)
        if (k.contains("pkg-002") || (k.contains("garden") && !k.contains("venue") && !k.contains("secret"))) {
            return R.drawable.pkg_garden;
        }
        if (k.contains("pkg-003") || (k.contains("ballroom") && !k.contains("venue") && !k.contains("grand"))) {
            return R.drawable.pkg_ballroom;
        }

        // 3 Paket Katering
        if (k.contains("pkg-004") || k.contains("pkg_catering_buffet") || k.contains("buffet")) {
            return R.drawable.pkg_catering_buffet;
        }
        if (k.contains("pkg-007") || k.contains("pkg_catering_intimate") || (k.contains("intimate") && k.contains("katering"))) {
            return R.drawable.pkg_catering_intimate;
        }
        if (k.contains("pkg-008") || k.contains("pkg_catering_vip") || k.contains("vip") || k.contains("gala")) {
            return R.drawable.pkg_catering_vip;
        }

        // 3 Paket Fotografi
        if (k.contains("pkg-005") || k.contains("pkg_photo_cinematic") || k.contains("cinematic") || k.contains("prewedding")) {
            return R.drawable.pkg_photo_cinematic;
        }
        if (k.contains("pkg-009") || k.contains("pkg_photo_akad") || k.contains("akad") || k.contains("hemat")) {
            return R.drawable.pkg_photo_akad;
        }
        if (k.contains("pkg-010") || k.contains("pkg_photo_drone") || k.contains("drone") || k.contains("sde")) {
            return R.drawable.pkg_photo_drone;
        }

        // 3 Paket Venue
        if (k.contains("pkg-006") || k.contains("pkg_venue_ballroom") || k.contains("grand ballroom")) {
            return R.drawable.pkg_venue_ballroom;
        }
        if (k.contains("pkg-011") || k.contains("pkg_venue_garden") || k.contains("secret garden")) {
            return R.drawable.pkg_venue_garden;
        }
        if (k.contains("pkg-012") || k.contains("pkg_venue_joglo") || k.contains("joglo") || k.contains("pendopo")) {
            return R.drawable.pkg_venue_joglo;
        }

        return R.drawable.pkg_javanese;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        TextView tvGreeting = findViewById(R.id.tvHeaderGreeting);
        tvGreeting.setText("Halo, " + LoginActivity.CURRENT_USER_NAME + "!");

        GridView gridView = findViewById(R.id.gridViewPackages);
        EditText etSearch = findViewById(R.id.etSearchPackage);
        View bottomNav = findViewById(R.id.bottomNavCustomer);

        if ("admin".equals(LoginActivity.CURRENT_USER_ROLE) || "vendor".equals(LoginActivity.CURRENT_USER_ROLE)) {
            bottomNav.setVisibility(View.GONE);
        }

        findViewById(R.id.navBooking).setOnClickListener(v ->
                startActivity(new Intent(this, BookingListActivity.class)));

        findViewById(R.id.navProfile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        findViewById(R.id.navKatalog).setOnClickListener(v -> {
            selectCategory("ALL");
            Toast.makeText(this, "Menampilkan semua paket katalog", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.navFavorit).setOnClickListener(v ->
                startActivity(new Intent(this, CartActivity.class)));

        findViewById(R.id.tvSeeAllPackages).setOnClickListener(v -> selectCategory("ALL"));

        chipAll = findViewById(R.id.chipAll);
        chipDekorasiCat = findViewById(R.id.chipAllInOne);
        chipKateringCat = findViewById(R.id.chipDekorasi);
        chipFotografiCat = findViewById(R.id.chipFotografi);
        chipVenueCat = findViewById(R.id.chipVenue);

        chipAll.setOnClickListener(v -> selectCategory("ALL"));
        chipDekorasiCat.setOnClickListener(v -> selectCategory("Dekorasi"));
        chipKateringCat.setOnClickListener(v -> selectCategory("Katering"));
        chipFotografiCat.setOnClickListener(v -> selectCategory("Fotografi"));
        chipVenueCat.setOnClickListener(v -> selectCategory("Venue"));

        updateCategoryHighlight();

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s.toString().toLowerCase().trim();
                applyFilter();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        adapter = new PackageCardAdapter();
        gridView.setAdapter(adapter);

        gridView.setOnItemClickListener((parent, view, position, id) -> {
            Intent intent = new Intent(MainActivity.this, DetailActivity.class);
            intent.putExtra("package_json", filteredPackages.get(position).toString());
            startActivity(intent);
        });

        fetchPackagesFromServer();
    }

    private void selectCategory(String category) {
        selectedCategory = category;
        updateCategoryHighlight();
        applyFilter();
    }

    private void updateCategoryHighlight() {
        styleChip(chipAll, "ALL".equals(selectedCategory));
        styleChip(chipDekorasiCat, "Dekorasi".equals(selectedCategory));
        styleChip(chipKateringCat, "Katering".equals(selectedCategory));
        styleChip(chipFotografiCat, "Fotografi".equals(selectedCategory));
        styleChip(chipVenueCat, "Venue".equals(selectedCategory));
    }

    private void styleChip(LinearLayout chip, boolean active) {
        if (chip == null || chip.getChildCount() < 2) return;
        TextView iconBox = (TextView) chip.getChildAt(0);
        TextView label = (TextView) chip.getChildAt(1);
        if (active) {
            iconBox.setBackgroundResource(R.drawable.bg_btn_maroon);
            label.setTextColor(Color.parseColor("#6B1D2F"));
            label.setTypeface(null, android.graphics.Typeface.BOLD);
        } else {
            iconBox.setBackgroundResource(R.drawable.bg_pill_blush);
            label.setTextColor(Color.parseColor("#251B1E"));
            label.setTypeface(null, android.graphics.Typeface.NORMAL);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        fetchPackagesFromServer();
        LinearLayout navFav = findViewById(R.id.navFavorit);
        if (navFav != null && navFav.getChildCount() >= 2 && navFav.getChildAt(1) instanceof TextView) {
            int count = CartManager.getCount();
            ((TextView) navFav.getChildAt(1)).setText(count > 0 ? "Keranjang (" + count + ")" : "Keranjang");
        }
    }

    private void applyFilter() {
        filteredPackages.clear();
        for (JSONObject obj : allPackages) {
            try {
                String name = obj.optString("package_name", "").toLowerCase();
                String loc = obj.optString("location", "").toLowerCase();
                String cat = obj.optString("category", "").toLowerCase();

                boolean matchCat;
                if ("ALL".equals(selectedCategory)) {
                    matchCat = true;
                } else {
                    String qCat = selectedCategory.toLowerCase();
                    matchCat = cat.equals(qCat) || cat.contains(qCat);
                }

                boolean matchSearch = searchQuery.isEmpty() || name.contains(searchQuery) || loc.contains(searchQuery);

                if (matchCat && matchSearch) {
                    filteredPackages.add(obj);
                }
            } catch (Exception e) { e.printStackTrace(); }
        }
        adapter.notifyDataSetChanged();

        if (!allPackages.isEmpty() && filteredPackages.isEmpty()) {
            Toast.makeText(this, "Belum ada paket untuk kategori " + selectedCategory, Toast.LENGTH_SHORT).show();
        }
    }

    class PackageCardAdapter extends BaseAdapter {
        @Override public int getCount() { return filteredPackages.size(); }
        @Override public Object getItem(int i) { return filteredPackages.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(MainActivity.this)
                        .inflate(R.layout.item_package, parent, false);
            }
            ImageView ivImage = convertView.findViewById(R.id.ivPkgImage);
            TextView tvCat = convertView.findViewById(R.id.tvPkgCategory);
            TextView tvRating = convertView.findViewById(R.id.tvPkgRating);
            TextView tvName = convertView.findViewById(R.id.tvPkgName);
            TextView tvVendorLoc = convertView.findViewById(R.id.tvPkgVendorLoc);
            TextView tvPrice = convertView.findViewById(R.id.tvPkgPrice);

            try {
                JSONObject obj = filteredPackages.get(position);
                String combinedKey = obj.optString("package_id", "") + " "
                        + obj.optString("image_name", "") + " "
                        + obj.optString("package_name", "");

                ivImage.setImageResource(getPackageImageRes(combinedKey));
                tvCat.setText(obj.optString("category", "PAKET").toUpperCase());
                tvRating.setText("★★★★★ " + obj.optString("rating", "4.9"));
                tvName.setText(obj.optString("package_name", ""));
                tvVendorLoc.setText(obj.optString("vendor_name", "Vendor WO") + " • " + obj.optString("location", "Jakarta"));
                tvPrice.setText(obj.optString("price_formatted", "Rp 35 Jt"));
            } catch (Exception e) {
                e.printStackTrace();
            }
            return convertView;
        }
    }

    private void fetchPackagesFromServer() {
        new Thread(() -> {
            try {
                URL url = new URL(BASE_URL + "packages.php");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(5000);

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONArray arr = new JSONObject(sb.toString()).getJSONArray("data");
                allPackages.clear();
                for (int i = 0; i < arr.length(); i++) {
                    allPackages.add(arr.getJSONObject(i));
                }
                runOnUiThread(this::applyFilter);
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Gagal memuat katalog: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }
}