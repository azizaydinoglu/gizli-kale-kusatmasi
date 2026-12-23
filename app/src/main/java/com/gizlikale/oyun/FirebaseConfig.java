package com.gizlikale.oyun;

import android.content.Context;
import android.content.SharedPreferences;

public class FirebaseConfig {
    // Mevcut Firebase Realtime Database — 3. oyun kendi "/gizli_kale_rooms" yolunu kullanir!
    public static final String DEFAULT_FIREBASE_URL =
            "https://udemyegitim2-24b6d-default-rtdb.firebaseio.com";
    public static final String ROOT_NODE = "gizli_kale_rooms";

    private static final String PREFS_NAME = "gizli_kale_prefs";
    private static final String KEY_FIREBASE_URL = "firebase_url";
    private static final String KEY_PLAYER_ID = "player_id";
    private static final String KEY_PLAYER_NAME = "player_name";
    private static final String KEY_PLAYER_AVATAR = "player_avatar";

    public static String getBaseUrl(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return cleanUrl(prefs.getString(KEY_FIREBASE_URL, DEFAULT_FIREBASE_URL));
    }

    public static String cleanUrl(String url) {
        if (url == null) return "";
        String t = url.trim();
        while (t.endsWith("/")) t = t.substring(0, t.length() - 1);
        return t;
    }

    public static String getOrCreatePlayerId(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String id = prefs.getString(KEY_PLAYER_ID, null);
        if (id == null || id.isEmpty()) {
            id = "k_" + Long.toHexString(System.currentTimeMillis()) + "_" + (int) (Math.random() * 9000 + 1000);
            prefs.edit().putString(KEY_PLAYER_ID, id).apply();
        }
        return id;
    }

    public static String getSavedName(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_PLAYER_NAME, "");
    }

    public static void saveName(Context context, String name) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_PLAYER_NAME, name).apply();
    }

    public static int getSavedAvatarIndex(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt(KEY_PLAYER_AVATAR, 0);
    }

    public static void saveAvatarIndex(Context context, int index) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putInt(KEY_PLAYER_AVATAR, index).apply();
    }
}
