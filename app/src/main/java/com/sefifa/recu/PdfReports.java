package com.sefifa.recu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.text.TextPaint;
import android.text.TextUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Rapports PDF : journalier (liste des reçus) et mensuel (résumé + comparaison). */
public final class PdfReports {
    private PdfReports() {}

    // ---------------------------------------------------------------- Journalier

    public static File daily(Context ctx, String day) throws Exception {
        List<Receipt> list = Db.get(ctx).forDay(day);
        Doc d = new Doc("SEFIFA – Rapport journalier du " + Fmt.shortDay(day));
        d.header("Rapport journalier", Fmt.longDay(day));

        float[] w = {0.15f, 0.09f, 0.25f, 0.15f, 0.10f, 0.12f, 0.14f};
        boolean[] right = {false, false, false, false, true, true, true};
        d.section("Reçus de la journée");
        if (list.isEmpty()) {
            d.text("Aucun reçu enregistré pour cette journée.");
        } else {
            d.row(new String[]{"N° reçu", "Heure", "Client", "Article", "Qté (kg)", "Prix/kg", "Montant"}, w, right, true, true);
            for (int i = 0; i < list.size(); i++) {
                Receipt r = list.get(i);
                d.row(new String[]{r.number, Fmt.time(r.ts), r.client, r.product, Fmt.kg(r.qty),
                        Fmt.number(r.price), Fmt.number(r.total)}, w, right, false, i % 2 == 1);
            }
        }

        d.space(10);
        d.section("Totaux par article");
        productTotals(d, list);

        d.space(10);
        long total = 0;
        for (Receipt r : list) total += r.total;
        d.bigTotal("TOTAL DE LA JOURNÉE", Fmt.money(total), list.size() + " reçu(s)");

        deletedSection(d, Db.get(ctx).deletedForDay(day), "Reçus supprimés de cette journée (non comptés)");

        File f = new File(ShareProvider.dir(ctx), "Rapport_SEFIFA_" + day + ".pdf");
        d.save(f);
        return f;
    }

    // ---------------------------------------------------------------- Mensuel

    public static File monthly(Context ctx, String ym) throws Exception {
        Db db = Db.get(ctx);
        List<Receipt> list = db.forMonth(ym);
        String prevYm = Fmt.addMonths(ym, -1);
        List<Receipt> prev = db.forMonth(prevYm);

        Doc d = new Doc("SEFIFA – Rapport mensuel " + Fmt.monthName(ym));
        d.header("Rapport mensuel", Fmt.monthName(ym));

        long total = 0;
        double kg = 0;
        for (Receipt r : list) {
            total += r.total;
            kg += r.qty;
        }
        d.bigTotal("CHIFFRE D'AFFAIRES DU MOIS", Fmt.money(total),
                list.size() + " reçu(s) – " + Fmt.kg(kg) + " kg vendus");

        d.space(6);
        d.section("Totaux par article");
        productTotals(d, list);

        // Comparaison avec le mois précédent
        d.space(10);
        d.section("Comparaison avec " + Fmt.monthName(prevYm));
        float[] cw = {0.31f, 0.20f, 0.20f, 0.17f, 0.12f};
        boolean[] cr = {false, true, true, true, true};
        d.row(new String[]{"", Fmt.monthName(ym), Fmt.monthName(prevYm), "Écart", "%"}, cw, cr, true, true);
        long pTotal = 0;
        double pKg = 0;
        for (Receipt r : prev) {
            pTotal += r.total;
            pKg += r.qty;
        }
        compRow(d, "Chiffre d'affaires (CFA)", total, pTotal, false, cw, cr, false);
        compRow(d, "Quantité vendue (kg)", kg, pKg, true, cw, cr, true);
        compRow(d, "Nombre de reçus", list.size(), prev.size(), false, cw, cr, false);
        Map<String, long[]> cur = byProduct(list), old = byProduct(prev);
        int i = 1;
        for (String p : allProducts(cur, old)) {
            long a = cur.containsKey(p) ? cur.get(p)[1] : 0;
            long b = old.containsKey(p) ? old.get(p)[1] : 0;
            compRow(d, p + " (CFA)", a, b, false, cw, cr, i++ % 2 == 0);
        }

        // Graphique sur 6 mois
        d.space(14);
        d.section("Évolution du chiffre d'affaires (6 derniers mois)");
        String[] labels = new String[6];
        long[] values = new long[6];
        for (int k = 0; k < 6; k++) {
            String m = Fmt.addMonths(ym, k - 5);
            labels[k] = Fmt.monthShort(m);
            values[k] = (long) db.summary(m + "-%")[2];
        }
        d.barChart(labels, values);

        // Détail par jour
        d.space(10);
        d.section("Détail par jour");
        TreeMap<String, double[]> days = new TreeMap<>();
        for (Receipt r : list) {
            double[] s = days.get(r.day);
            if (s == null) days.put(r.day, s = new double[3]);
            s[0]++;
            s[1] += r.qty;
            s[2] += r.total;
        }
        float[] dw = {0.40f, 0.18f, 0.18f, 0.24f};
        boolean[] dr = {false, true, true, true};
        if (days.isEmpty()) {
            d.text("Aucun reçu enregistré ce mois-ci.");
        } else {
            d.row(new String[]{"Date", "Reçus", "Qté (kg)", "Montant (CFA)"}, dw, dr, true, true);
            int j = 0;
            for (Map.Entry<String, double[]> e : days.entrySet()) {
                double[] s = e.getValue();
                d.row(new String[]{Fmt.longDay(e.getKey()), String.valueOf((long) s[0]), Fmt.kg(s[1]),
                        Fmt.number((long) s[2])}, dw, dr, false, j++ % 2 == 1);
            }
            d.row(new String[]{"TOTAL", String.valueOf(list.size()), Fmt.kg(kg), Fmt.number(total)}, dw, dr, true, true);
        }

        deletedSection(d, db.deletedForMonth(ym), "Reçus supprimés ce mois-ci (non comptés)");

        File f = new File(ShareProvider.dir(ctx), "Rapport_mensuel_SEFIFA_" + ym + ".pdf");
        d.save(f);
        return f;
    }

    // ---------------------------------------------------------------- Aides

    private static void deletedSection(Doc d, List<Receipt> del, String title) {
        if (del.isEmpty()) return;
        d.space(14);
        d.section(title);
        float[] w = {0.20f, 0.36f, 0.18f, 0.26f};
        boolean[] right = {false, false, true, false};
        d.row(new String[]{"N° reçu", "Client", "Montant (CFA)", "Supprimé le"}, w, right, true, true);
        for (Receipt r : del) {
            d.row(new String[]{r.number, r.client, Fmt.number(r.total), Fmt.dateTime(r.deletedAt)},
                    w, right, false, false);
            d.wrapped("Motif : " + r.deleteReason);
        }
    }

    /** Par article : [quantité en grammes, montant CFA, nombre de reçus] */
    private static Map<String, long[]> byProduct(List<Receipt> list) {
        Map<String, long[]> m = new LinkedHashMap<>();
        for (String p : Products.LABELS) m.put(p, new long[3]);
        for (Receipt r : list) {
            long[] s = m.get(r.product);
            if (s == null) m.put(r.product, s = new long[3]);
            s[0] += Math.round(r.qty * 1000);
            s[1] += r.total;
            s[2]++;
        }
        return m;
    }

    private static List<String> allProducts(Map<String, long[]> a, Map<String, long[]> b) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>(a.keySet());
        for (String k : b.keySet()) if (!out.contains(k)) out.add(k);
        return out;
    }

    private static void productTotals(Doc d, List<Receipt> list) {
        float[] w = {0.36f, 0.16f, 0.20f, 0.28f};
        boolean[] right = {false, true, true, true};
        d.row(new String[]{"Article", "Reçus", "Qté (kg)", "Montant (CFA)"}, w, right, true, true);
        int i = 0;
        long cnt = 0, g = 0, t = 0;
        for (Map.Entry<String, long[]> e : byProduct(list).entrySet()) {
            long[] s = e.getValue();
            d.row(new String[]{e.getKey(), String.valueOf(s[2]), Fmt.kg(s[0] / 1000.0), Fmt.number(s[1])},
                    w, right, false, i++ % 2 == 1);
            cnt += s[2];
            g += s[0];
            t += s[1];
        }
        d.row(new String[]{"TOTAL", String.valueOf(cnt), Fmt.kg(g / 1000.0), Fmt.number(t)}, w, right, true, true);
    }

    private static void compRow(Doc d, String label, double cur, double prev, boolean isKg,
                                float[] w, boolean[] right, boolean shade) {
        double diff = cur - prev;
        String sCur = isKg ? Fmt.kg(cur) : Fmt.number(Math.round(cur));
        String sPrev = isKg ? Fmt.kg(prev) : Fmt.number(Math.round(prev));
        String sDiff = (diff > 0 ? "+" : diff < 0 ? "−" : "")
                + (isKg ? Fmt.kg(Math.abs(diff)) : Fmt.number(Math.round(Math.abs(diff))));
        String pct;
        if (prev == 0) pct = cur == 0 ? "0 %" : "nouveau";
        else {
            double p = diff * 100.0 / prev;
            pct = (p > 0 ? "+" : p < 0 ? "−" : "") + Math.round(Math.abs(p)) + " %";
        }
        d.row(new String[]{label, sCur, sPrev, sDiff, pct}, w, right, false, shade);
    }

    // ---------------------------------------------------------------- Mise en page PDF (A4)

    static final class Doc {
        static final int W = 595, H = 842, M = 40;
        static final int BRAND = Color.rgb(11, 94, 126);
        static final int DARK = Color.rgb(25, 30, 36);
        static final int GREY = Color.rgb(110, 116, 122);

        final PdfDocument doc = new PdfDocument();
        final String footer;
        PdfDocument.Page page;
        Canvas c;
        float y;
        int pageNo = 0;

        final TextPaint body = ReceiptRenderer.paint(9.5f, false, DARK);
        final TextPaint bold = ReceiptRenderer.paint(9.5f, true, DARK);
        final TextPaint small = ReceiptRenderer.paint(8f, false, GREY);
        final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);

        Doc(String footer) {
            this.footer = footer;
            line.setColor(Color.rgb(200, 205, 210));
            line.setStrokeWidth(0.8f);
            newPage();
        }

        void newPage() {
            if (page != null) finishPage();
            pageNo++;
            page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, pageNo).create());
            c = page.getCanvas();
            y = M;
        }

        void finishPage() {
            c.drawLine(M, H - 32, W - M, H - 32, line);
            c.drawText(footer, M, H - 20, small);
            String p = "Page " + pageNo;
            c.drawText(p, W - M - small.measureText(p), H - 20, small);
            doc.finishPage(page);
        }

        void ensure(float h) {
            if (y + h > H - 48) newPage();
        }

        void space(float h) {
            y += h;
        }

        void header(String kind, String period) {
            TextPaint t = ReceiptRenderer.paint(30, true, BRAND);
            t.setLetterSpacing(0.12f);
            y += 28;
            center("SEFIFA", t);
            y += 16;
            center("Sêhomi Fish Farm", ReceiptRenderer.paint(11, false, GREY));
            y += 26;
            center(kind + " – " + period, ReceiptRenderer.paint(14, true, DARK));
            y += 14;
            center("Généré le " + Fmt.now(), small);
            y += 12;
            Paint thick = new Paint(line);
            thick.setColor(BRAND);
            thick.setStrokeWidth(1.5f);
            c.drawLine(M, y, W - M, y, thick);
            y += 18;
        }

        void center(String s, Paint p) {
            c.drawText(s, (W - p.measureText(s)) / 2f, y, p);
        }

        void section(String s) {
            ensure(60);
            y += 8;
            c.drawText(s, M, y, ReceiptRenderer.paint(12, true, BRAND));
            y += 10;
        }

        void text(String s) {
            ensure(18);
            y += 12;
            c.drawText(s, M, y, body);
            y += 6;
        }

        void row(String[] cells, float[] widths, boolean[] right, boolean isBold, boolean shade) {
            float h = 17;
            ensure(h);
            float x = M, cw = W - 2 * M;
            if (shade) {
                fill.setColor(isBold ? Color.rgb(226, 238, 243) : Color.rgb(246, 248, 249));
                c.drawRect(M, y, W - M, y + h, fill);
            }
            TextPaint p = isBold ? bold : body;
            for (int i = 0; i < cells.length; i++) {
                float colW = widths[i] * cw;
                String s = cells[i] == null ? "" : cells[i];
                s = TextUtils.ellipsize(s, p, colW - 8, TextUtils.TruncateAt.END).toString();
                float tx = right[i] ? x + colW - 4 - p.measureText(s) : x + 4;
                c.drawText(s, tx, y + 12, p);
                x += colW;
            }
            c.drawLine(M, y + h, W - M, y + h, line);
            y += h;
        }

        /** Texte sur plusieurs lignes (retour à la ligne automatique). */
        void wrapped(String s) {
            TextPaint p = ReceiptRenderer.paint(9f, false, Color.rgb(160, 40, 40));
            android.text.StaticLayout sl = android.text.StaticLayout.Builder
                    .obtain(s, 0, s.length(), p, (int) (W - 2 * M - 16)).build();
            ensure(sl.getHeight() + 8);
            c.save();
            c.translate(M + 8, y + 3);
            sl.draw(c);
            c.restore();
            y += sl.getHeight() + 6;
            c.drawLine(M, y, W - M, y, line);
        }

        void bigTotal(String label, String amount, String detail) {
            ensure(60);
            y += 6;
            fill.setColor(Color.rgb(226, 238, 243));
            c.drawRect(M, y, W - M, y + 48, fill);
            c.drawText(label, M + 12, y + 20, ReceiptRenderer.paint(11, true, DARK));
            c.drawText(detail, M + 12, y + 37, small);
            TextPaint big = ReceiptRenderer.paint(20, true, BRAND);
            c.drawText(amount, W - M - 12 - big.measureText(amount), y + 31, big);
            y += 56;
        }

        void barChart(String[] labels, long[] values) {
            float chartH = 140;
            ensure(chartH + 40);
            y += 10;
            long max = 1;
            for (long v : values) max = Math.max(max, v);
            float cw = W - 2 * M;
            float slot = cw / values.length;
            float barW = slot * 0.55f;
            float base = y + chartH;
            c.drawLine(M, base, W - M, base, line);
            TextPaint lab = ReceiptRenderer.paint(8.5f, false, GREY);
            TextPaint val = ReceiptRenderer.paint(8f, true, DARK);
            for (int i = 0; i < values.length; i++) {
                float h = (chartH - 18) * values[i] / (float) max;
                float x = M + i * slot + (slot - barW) / 2f;
                fill.setColor(i == values.length - 1 ? BRAND : Color.rgb(150, 190, 206));
                c.drawRect(x, base - h, x + barW, base, fill);
                String v = Fmt.number(values[i]);
                c.drawText(v, x + barW / 2f - val.measureText(v) / 2f, base - h - 4, val);
                c.drawText(labels[i], x + barW / 2f - lab.measureText(labels[i]) / 2f, base + 12, lab);
            }
            y = base + 20;
        }

        void save(File f) throws Exception {
            finishPage();
            try (FileOutputStream out = new FileOutputStream(f)) {
                doc.writeTo(out);
            } finally {
                doc.close();
            }
        }
    }
}
