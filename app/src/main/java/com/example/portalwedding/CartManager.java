package com.example.portalwedding;

import org.json.JSONObject;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Locale;

public class CartManager {
    private static final ArrayList<JSONObject> cartItems = new ArrayList<>();

    public static boolean addToCart(JSONObject pkg) {
        String newId = pkg.optString("package_id", "");
        for (JSONObject item : cartItems) {
            if (newId.equals(item.optString("package_id", ""))) {
                return false; // Sudah ada di keranjang
            }
        }
        cartItems.add(pkg);
        return true;
    }

    public static void removeAt(int index) {
        if (index >= 0 && index < cartItems.size()) {
            cartItems.remove(index);
        }
    }

    public static ArrayList<JSONObject> getItems() {
        return cartItems;
    }

    public static int getCount() {
        return cartItems.size();
    }

    public static void clear() {
        cartItems.clear();
    }

    public static long getTotalPrice() {
        long total = 0;
        for (JSONObject item : cartItems) {
            long raw = item.optLong("price", 0);
            if (raw == 0) {
                String fmt = item.optString("price_formatted", "").replaceAll("[^0-9]", "");
                if (!fmt.isEmpty()) {
                    long num = Long.parseLong(fmt);
                    raw = (num < 1000) ? num * 1_000_000L : num;
                }
            }
            total += raw;
        }
        return total;
    }

    public static String getFormattedTotal() {
        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        return "Rp " + nf.format(getTotalPrice());
    }
}