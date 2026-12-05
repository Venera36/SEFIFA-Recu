package com.sefifa.recu;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;

/**
 * Base de tous les écrans : limite l'agrandissement du texte (réglage « Taille de police »
 * du téléphone) pour que les écrans et fenêtres restent bien visibles.
 */
public class BaseActivity extends Activity {
    private static final float MAX_FONT_SCALE = 1.0f;

    @Override
    protected void attachBaseContext(Context base) {
        Configuration conf = new Configuration(base.getResources().getConfiguration());
        if (conf.fontScale > MAX_FONT_SCALE) {
            conf.fontScale = MAX_FONT_SCALE;
            base = base.createConfigurationContext(conf);
        }
        super.attachBaseContext(base);
    }
}
