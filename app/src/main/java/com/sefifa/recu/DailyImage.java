package com.sefifa.recu;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Map;

/** Rapport du jour sous forme d'image JPEG (facile à partager sur WhatsApp). */
public final class DailyImage {
    private DailyImage() {}

    private static final int W = 900, PAD = 44;
    private static final int BRAND = Color.rgb(11, 94, 126);
    private static final int DARK = Color.rgb(25, 30, 36);
    private static final int GREY = Color.rgb(100, 108, 116);
    private static final int LIGHT = Color.rgb(226, 238, 243);
    private static final int RED = Color.rgb(198, 40, 40);
    private static final int ROW_H = 92;

    public static File write(Context ctx, String day) throws Exception {
        Db db = Db.get(ctx);
        List<Receipt> list = db.forDay(day);
        List<Receipt> deleted = db.deletedForDay(day);
        PdfReports.Stats st = PdfReports.Stats.of(list);
        Map<String, long[]> prods = PdfReports.byProduct(list);

        // Motifs des reçus supprimés : mise en page pour connaître la hauteur
        StaticLayout[] reasons = new StaticLayout[deleted.size()];
        int deletedH = 0;
        for (int i = 0; i < deleted.size(); i++) {
            String m = "Motif : " + deleted.get(i).deleteReason;
            reasons[i] = StaticLayout.Builder.obtain(m, 0, m.length(), paint(24, false, RED), W - 2 * PAD)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
            deletedH += 44 + reasons[i].getHeight() + 22;
        }

        int h = 250                                     // en-tête
                + 300                                   // synthèse
                + 70 + Math.max(1, list.size()) * ROW_H // reçus
                + 70 + (prods.size() + 2) * 54          // totaux par article
                + (deleted.isEmpty() ? 0 : 80 + deletedH)
                + 90;                                   // pied
        Bitmap b = Bitmap.createBitmap(W, h, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(b);
        c.drawColor(Color.WHITE);

        // En-tête
        float y = 96;
        TextPaint title = paint(72, true, BRAND);
        title.setLetterSpacing(0.12f);
        center(c, "SEFIFA", title, y);
        y += 44;
        center(c, "Sêhomi Fish Farm", paint(28, false, GREY), y);
        y += 56;
        center(c, "Rapport du " + Fmt.longDay(day), paint(32, true, DARK), y);
        y += 26;
        line(c, y, BRAND, 4);
        y += 24;

        // Synthèse : 3 + 2 cases
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(LIGHT);
        float gap = 14, cw3 = (W - 2 * PAD - 2 * gap) / 3f, cw2 = (W - 2 * PAD - gap) / 2f, th = 124;
        tile(c, fill, PAD, y, cw3, th, String.valueOf(st.receipts), "Reçus", DARK);
        tile(c, fill, PAD + cw3 + gap, y, cw3, th, String.valueOf(st.clients), "Clients", DARK);
        tile(c, fill, PAD + 2 * (cw3 + gap), y, cw3, th, Fmt.kg(st.kg), "Kg vendus", DARK);
        y += th + gap;
        tile(c, fill, PAD, y, cw2, th, Fmt.number(st.fish), "Poissons vendus", DARK);
        tile(c, fill, PAD + cw2 + gap, y, cw2, th, Fmt.money(st.total), "Montant total", BRAND);
        y += th + 24;

        // Liste des reçus
        y += 40;
        c.drawText("Reçus de la journée", PAD, y, paint(30, true, BRAND));
        y += 30;
        if (list.isEmpty()) {
            y += 40;
            c.drawText("Aucun reçu enregistré pour cette journée.", PAD, y, paint(26, false, GREY));
            y += ROW_H - 40;
        } else {
            TextPaint p1 = paint(28, true, DARK), amt = paint(28, true, DARK), p2 = paint(23, false, GREY);
            for (Receipt r : list) {
                String a = Fmt.money(r.total);
                float aw = amt.measureText(a);
                String l1 = "N° " + r.number.substring(r.number.length() - 3) + " · " + Fmt.time(r.ts) + " · " + r.client;
                l1 = TextUtils.ellipsize(l1, p1, W - 2 * PAD - aw - 20, TextUtils.TruncateAt.END).toString();
                c.drawText(l1, PAD, y + 38, p1);
                c.drawText(a, W - PAD - aw, y + 38, amt);
                String l2 = r.product + " · " + Fmt.kg(r.qty) + " kg"
                        + (r.pieces > 0 ? " · " + r.pieces + " poissons" : "")
                        + " · " + Fmt.money(r.price) + "/kg";
                l2 = TextUtils.ellipsize(l2, p2, W - 2 * PAD, TextUtils.TruncateAt.END).toString();
                c.drawText(l2, PAD, y + 72, p2);
                line(c, y + ROW_H - 2, Color.rgb(215, 220, 225), 2);
                y += ROW_H;
            }
        }

        // Totaux par article
        y += 50;
        c.drawText("Totaux par article", PAD, y, paint(30, true, BRAND));
        y += 20;
        float[] cols = {0.34f, 0.14f, 0.16f, 0.36f}; // Article | Kg | Poissons | Montant
        y = tableRow(c, y, cols, new String[]{"Article", "Kg", "Poissons", "Montant"}, true, true);
        long g = 0, f = 0, t = 0;
        int i = 0;
        for (Map.Entry<String, long[]> e : prods.entrySet()) {
            long[] s = e.getValue();
            String fish = Products.isCounted(e.getKey()) ? Fmt.number(s[3]) : "–";
            y = tableRow(c, y, cols, new String[]{e.getKey(), Fmt.kg(s[0] / 1000.0), fish, Fmt.money(s[1])},
                    false, i++ % 2 == 1);
            g += s[0];
            f += s[3];
            t += s[1];
        }
        y = tableRow(c, y, cols, new String[]{"TOTAL", Fmt.kg(g / 1000.0), Fmt.number(f), Fmt.money(t)}, true, true);

        // Reçus supprimés
        if (!deleted.isEmpty()) {
            y += 60;
            c.drawText("Reçus supprimés (non comptés)", PAD, y, paint(28, true, RED));
            y += 20;
            TextPaint dp = paint(25, true, DARK);
            for (int k = 0; k < deleted.size(); k++) {
                Receipt r = deleted.get(k);
                y += 38;
                String l = TextUtils.ellipsize("N° " + r.number + " · " + r.client + " · " + Fmt.money(r.total),
                        dp, W - 2 * PAD, TextUtils.TruncateAt.END).toString();
                c.drawText(l, PAD, y, dp);
                y += 10;
                c.save();
                c.translate(PAD, y);
                reasons[k].draw(c);
                c.restore();
                y += reasons[k].getHeight() + 18;
            }
        }

        // Pied
        y += 50;
        center(c, "Généré le " + Fmt.now() + " – SEFIFA Reçu", paint(22, false, GREY), y);
        y += 30;

        Bitmap out = Bitmap.createBitmap(b, 0, 0, W, Math.min((int) y, h));
        File file = new File(ShareProvider.dir(ctx), "Rapport_SEFIFA_" + day + ".jpg");
        try (FileOutputStream os = new FileOutputStream(file)) {
            out.compress(Bitmap.CompressFormat.JPEG, 92, os);
        }
        if (out != b) out.recycle();
        b.recycle();
        return file;
    }

    private static float tableRow(Canvas c, float y, float[] cols, String[] cells, boolean bold, boolean shade) {
        float rh = 54;
        if (shade) {
            Paint p = new Paint();
            p.setColor(bold ? LIGHT : Color.rgb(246, 248, 249));
            c.drawRect(PAD, y, W - PAD, y + rh, p);
        }
        TextPaint tp = paint(25, bold, DARK);
        float x = PAD, cw = W - 2 * PAD;
        for (int i = 0; i < cells.length; i++) {
            float w = cols[i] * cw;
            String s = TextUtils.ellipsize(cells[i], tp, w - 16, TextUtils.TruncateAt.END).toString();
            float tx = i == 0 ? x + 10 : x + w - 10 - tp.measureText(s);
            c.drawText(s, tx, y + 36, tp);
            x += w;
        }
        return y + rh;
    }

    private static void tile(Canvas c, Paint fill, float x, float y, float w, float h,
                             String value, String label, int color) {
        c.drawRoundRect(new RectF(x, y, x + w, y + h), 16, 16, fill);
        TextPaint v = paint(value.length() > 9 ? 36 : 44, true, color);
        String s = TextUtils.ellipsize(value, v, w - 16, TextUtils.TruncateAt.END).toString();
        c.drawText(s, x + (w - v.measureText(s)) / 2f, y + 64, v);
        TextPaint l = paint(22, false, GREY);
        c.drawText(label, x + (w - l.measureText(label)) / 2f, y + 102, l);
    }

    private static void center(Canvas c, String s, Paint p, float y) {
        c.drawText(s, (W - p.measureText(s)) / 2f, y, p);
    }

    private static void line(Canvas c, float y, int color, float width) {
        Paint p = new Paint();
        p.setColor(color);
        p.setStrokeWidth(width);
        c.drawLine(PAD, y, W - PAD, y, p);
    }

    private static TextPaint paint(float size, boolean bold, int color) {
        return ReceiptRenderer.paint(size, bold, color);
    }
}
