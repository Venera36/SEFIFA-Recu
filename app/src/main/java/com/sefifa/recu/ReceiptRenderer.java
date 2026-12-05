package com.sefifa.recu;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
import java.util.Map;

/** Dessine le reçu sous forme d'image (utilisée pour l'aperçu et le JPEG). */
public final class ReceiptRenderer {
    private ReceiptRenderer() {}

    private static final int W = 800;
    private static final int PAD = 56;
    private static final int DARK = Color.rgb(20, 28, 36);
    private static final int GREY = Color.rgb(96, 104, 112);
    private static final int BRAND = Color.rgb(11, 94, 126);
    private static final int RED = Color.rgb(198, 40, 40);

    public static Bitmap render(Receipt r) {
        Bitmap big = Bitmap.createBitmap(W, 2600, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(big);
        c.drawColor(Color.WHITE);

        TextPaint title = paint(84, true, BRAND);
        title.setLetterSpacing(0.12f);
        TextPaint subtitle = paint(30, false, GREY);
        TextPaint label = paint(28, false, GREY);
        TextPaint value = paint(32, false, DARK);
        TextPaint valueBold = paint(32, true, DARK);
        TextPaint totalLabel = paint(36, true, DARK);
        TextPaint totalValue = paint(46, true, BRAND);
        TextPaint small = paint(24, false, GREY);

        float y = 120;
        centered(c, "SEFIFA", title, y);
        y += 48;
        centered(c, "Sêhomi Fish Farm", subtitle, y);
        y += 44;
        dashed(c, y);
        y += 64;

        centered(c, "REÇU N° " + r.number, paint(34, true, DARK), y);
        y += 44;
        centered(c, Fmt.dateTime(r.ts), label, y);
        y += 48;
        dashed(c, y);
        y += 60;

        y = row(c, "Client", r.client, label, valueBold, y);
        y = row(c, "Article", r.product, label, valueBold, y);
        y = row(c, "Quantité", Fmt.kg(r.qty) + " kg", label, value, y);
        if (r.pieces > 0) y = row(c, "Nombre de poissons", String.valueOf(r.pieces), label, value, y);
        y = row(c, "Prix par kg", Fmt.money(r.price), label, value, y);
        y += 4;
        dashed(c, y);
        y += 72;

        c.drawText("TOTAL", PAD, y, totalLabel);
        String tot = Fmt.money(r.total);
        c.drawText(tot, W - PAD - totalValue.measureText(tot), y, totalValue);
        y += 40;
        dashed(c, y);
        y += 40;

        int qrSize = 340;
        Bitmap qr = qr(r.qrText(), qrSize);
        if (qr != null) {
            c.drawBitmap(qr, (W - qrSize) / 2f, y, null);
            y += qrSize + 30;
        }
        centered(c, "Scannez pour voir les détails du reçu", small, y);
        y += 52;
        if (r.isDeleted()) {
            TextPaint red = paint(28, true, RED);
            centered(c, "REÇU ANNULÉ le " + Fmt.dateTime(r.deletedAt), red, y);
            y += 40;
            StaticLayout sl = StaticLayout.Builder.obtain("Motif : " + r.deleteReason, 0,
                    ("Motif : " + r.deleteReason).length(), paint(26, false, RED), W - PAD * 2)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).build();
            c.save();
            c.translate(PAD, y - 26);
            sl.draw(c);
            c.restore();
            y += sl.getHeight() + 30;
        } else {
            centered(c, "Merci pour votre achat !", paint(30, true, DARK), y);
            y += 60;
        }

        if (r.isDeleted()) stamp(c, y);
        Bitmap out = Bitmap.createBitmap(big, 0, 0, W, Math.min((int) y, big.getHeight()));
        if (out != big) big.recycle();
        return out;
    }

    /** Tampon rouge « ANNULÉ » en diagonale. */
    private static void stamp(Canvas c, float height) {
        Paint p = paint(150, true, RED);
        p.setAlpha(110);
        Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
        box.setStyle(Paint.Style.STROKE);
        box.setStrokeWidth(10);
        box.setColor(RED);
        box.setAlpha(110);
        String t = "ANNULÉ";
        float tw = p.measureText(t);
        c.save();
        c.rotate(-28, W / 2f, height * 0.42f);
        c.drawText(t, (W - tw) / 2f, height * 0.42f + 50, p);
        c.drawRoundRect(new RectF((W - tw) / 2f - 30, height * 0.42f - 95,
                (W + tw) / 2f + 30, height * 0.42f + 90), 24, 24, box);
        c.restore();
    }

    private static float row(Canvas c, String k, String v, TextPaint kp, TextPaint vp, float y) {
        c.drawText(k, PAD, y, kp);
        float maxW = W - PAD * 2 - kp.measureText(k) - 30;
        String shown = TextUtils.ellipsize(v, vp, maxW, TextUtils.TruncateAt.END).toString();
        c.drawText(shown, W - PAD - vp.measureText(shown), y, vp);
        return y + 58;
    }

    private static void centered(Canvas c, String s, Paint p, float y) {
        c.drawText(s, (W - p.measureText(s)) / 2f, y, p);
    }

    private static void dashed(Canvas c, float y) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.rgb(180, 186, 192));
        p.setStrokeWidth(3);
        p.setStyle(Paint.Style.STROKE);
        p.setPathEffect(new DashPathEffect(new float[]{14, 10}, 0));
        c.drawLine(PAD, y, W - PAD, y, p);
    }

    static TextPaint paint(float size, boolean bold, int color) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setTypeface(bold ? Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) : Typeface.SANS_SERIF);
        return p;
    }

    /** Génère un QR code (noir sur blanc) de la taille demandée. */
    public static Bitmap qr(String text, int size) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 1);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
            int w = m.getWidth(), h = m.getHeight();
            int[] px = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    px[y * w + x] = m.get(x, y) ? Color.BLACK : Color.WHITE;
                }
            }
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            b.setPixels(px, 0, w, 0, 0, w, h);
            if (w != size || h != size) {
                Bitmap s = Bitmap.createScaledBitmap(b, size, size, false);
                b.recycle();
                return s;
            }
            return b;
        } catch (Exception e) {
            return null;
        }
    }
}
