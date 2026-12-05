package com.sefifa.recu;

import android.content.Context;
import android.content.SharedPreferences;

/** Articles vendus et leur prix par kg (modifiable, mémorisé sur le téléphone). */
public final class Products {
    private Products() {}

    public static final String[] KEYS = {"tilapia", "crevettes", "poisson_chat"};
    public static final String[] LABELS = {"Tilapia", "Crevettes", "Poisson-chat"};
    public static final long[] DEFAULT_PRICES = {2500, 0, 0};
    /** Articles pour lesquels on compte le nombre de poissons (pas les crevettes). */
    public static final boolean[] COUNTED = {true, false, true};

    public static boolean isCounted(String label) {
        for (int i = 0; i < LABELS.length; i++) if (LABELS[i].equals(label)) return COUNTED[i];
        return false;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("prix", Context.MODE_PRIVATE);
    }

    public static long price(Context c, int index) {
        return prefs(c).getLong("prix_" + KEYS[index], DEFAULT_PRICES[index]);
    }

    public static void setPrice(Context c, int index, long price) {
        prefs(c).edit().putLong("prix_" + KEYS[index], price).apply();
    }

    public static int lastSelected(Context c) {
        int i = prefs(c).getInt("dernier_article", 0);
        return (i >= 0 && i < KEYS.length) ? i : 0;
    }

    public static void setLastSelected(Context c, int index) {
        prefs(c).edit().putInt("dernier_article", index).apply();
    }
}
