package com.sefifa.recu;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Petites aides pour construire l'interface. */
public final class Ui {
    private Ui() {}

    public static final int BRAND = Color.rgb(11, 94, 126);
    public static final int ACCENT = Color.rgb(11, 138, 110);
    public static final int DARK = Color.rgb(25, 30, 36);
    public static final int GREY = Color.rgb(100, 108, 116);

    private static final ExecutorService BG = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static TextView text(Context c, String s, float sp, boolean bold, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static TextView label(Context c, String s) {
        TextView t = text(c, s, 13, true, GREY);
        t.setPadding(0, dp(c, 10), 0, dp(c, 3));
        return t;
    }

    /** Bouton plein (principal) ou contour (secondaire). */
    public static Button button(Context c, String s, boolean primary) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(primary ? Color.WHITE : BRAND);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(c, 10));
        if (primary) bg.setColor(BRAND);
        else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dp(c, 2), BRAND);
        }
        b.setBackground(bg);
        b.setMinHeight(dp(c, 46));
        b.setMinimumHeight(dp(c, 46));
        b.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        b.setStateListAnimator(null);
        return b;
    }

    public static LinearLayout.LayoutParams fullWidth(Context c, int topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, topMarginDp);
        return lp;
    }

    /** En-tête de l'application : SEFIFA en gras, Sêhomi Fish Farm en petit. */
    public static View brandHeader(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView t = text(c, "SEFIFA", 28, true, BRAND);
        t.setLetterSpacing(0.12f);
        t.setGravity(Gravity.CENTER);
        TextView s = text(c, "Sêhomi Fish Farm", 13, false, GREY);
        s.setGravity(Gravity.CENTER);
        l.addView(t);
        l.addView(s);
        return l;
    }

    public interface Job<T> {
        T run() throws Exception;
    }

    public interface Done<T> {
        void done(T result);
    }

    /** Exécute un travail en arrière-plan puis revient sur l'écran. */
    public static <T> void async(Activity a, Job<T> job, Done<T> done) {
        BG.execute(() -> {
            T res;
            Exception err;
            try {
                res = job.run();
                err = null;
            } catch (Exception e) {
                res = null;
                err = e;
            }
            final T r = res;
            final Exception e2 = err;
            MAIN.post(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (e2 != null) {
                    new AlertDialog.Builder(a)
                            .setTitle("Erreur")
                            .setMessage("Une erreur est survenue : " + e2.getMessage())
                            .setPositiveButton("OK", null)
                            .show();
                } else {
                    done.done(r);
                }
            });
        });
    }
}
