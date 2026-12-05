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

    // ---------------------------------------------------------------- Statistiques

    /** Totaux d'une période : reçus, clients distincts, kg, poissons, montant. */
    static final class Stats {
        int receipts, clients, fish, missingFish;
        double kg;
        long total;

        static Stats of(List<Receipt> list) {
            Stats st = new Stats();
            java.util.HashSet<String> names = new java.util.HashSet<>();
            for (Receipt r : list) {
                st.receipts++;
                st.kg += r.qty;
                st.total += r.total;
                st.fish += r.pieces;
                if (r.pieces == 0 && Products.isCounted(r.product)) st.missingFish++;
                names.add(r.client.trim().toLowerCase(Fmt.FR));
            }
            st.clients = names.size();
            return st;
        }
    }

    /** Encadré de synthèse en haut de chaque rapport. */
    private static void summaryBox(Doc d, String title, Stats st) {
        d.summary(title, new String[]{"Reçus", "Clients", "Kg vendus", "Poissons vendus", "Montant total"},
                new String[]{String.valueOf(st.receipts), String.valueOf(st.clients), Fmt.kg(st.kg),
                        Fmt.number(st.fish), Fmt.money(st.total)});
        if (st.missingFish > 0) {
            d.note(st.missingFish + " reçu(s) de poissons enregistré(s) avant l'ajout du nombre de poissons "
                    + "ne sont pas comptés dans « Poissons vendus ».");
        }
    }

    // ---------------------------------------------------------------- Journalier

    public static File daily(Context ctx, String day) throws Exception {
        List<Receipt> list = Db.get(ctx).forDay(day);
        Doc d = new Doc("SEFIFA – Rapport journalier du " + Fmt.shortDay(day));
        d.header("Rapport journalier", Fmt.longDay(day));
        summaryBox(d, "SYNTHÈSE DE LA JOURNÉE", Stats.of(list));

        float[] w = {0.14f, 0.08f, 0.22f, 0.14f, 0.09f, 0.09f, 0.11f, 0.13f};
        boolean[] right = {false, false, false, false, true, true, true, true};
        d.space(8);
        d.section("Reçus de la journée");
        if (list.isEmpty()) {
            d.text("Aucun reçu enregistré pour cette journée.");
        } else {
            d.row(new String[]{"N° reçu", "Heure", "Client", "Article", "Kg", "Poissons", "Prix/kg", "Montant"}, w, right, true, true);
            for (int i = 0; i < list.size(); i++) {
                Receipt r = list.get(i);
                d.row(new String[]{r.number, Fmt.time(r.ts), r.client, r.product, Fmt.kg(r.qty), fish(r),
                        Fmt.number(r.price), Fmt.number(r.total)}, w, right, false, i % 2 == 1);
            }
        }

        d.space(10);
        d.section("Totaux par article");
        productTotals(d, list);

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
        summaryBox(d, "SYNTHÈSE DU MOIS", Stats.of(list));

        d.space(8);
        d.section("Totaux par article");
        productTotals(d, list);

        d.space(10);
        comparison(d, Fmt.monthName(ym), Fmt.monthName(prevYm), list, prev);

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
        TreeMap<String, List<Receipt>> days = new TreeMap<>();
        for (Receipt r : list) {
            List<Receipt> l = days.get(r.day);
            if (l == null) days.put(r.day, l = new java.util.ArrayList<>());
            l.add(r);
        }
        if (days.isEmpty()) {
            d.text("Aucun reçu enregistré ce mois-ci.");
        } else {
            periodTable(d, "Date", days, true, list);
        }

        deletedSection(d, db.deletedForMonth(ym), "Reçus supprimés ce mois-ci (non comptés)");

        File f = new File(ShareProvider.dir(ctx), "Rapport_mensuel_SEFIFA_" + ym + ".pdf");
        d.save(f);
        return f;
    }

    // ---------------------------------------------------------------- Annuel

    public static File yearly(Context ctx, String year) throws Exception {
        Db db = Db.get(ctx);
        List<Receipt> list = db.forMonth(year);            // motif « année-% »
        String prevYear = String.valueOf(Integer.parseInt(year) - 1);
        List<Receipt> prev = db.forMonth(prevYear);

        Doc d = new Doc("SEFIFA – Rapport annuel " + year);
        d.header("Rapport annuel", year);
        summaryBox(d, "SYNTHÈSE DE L'ANNÉE " + year, Stats.of(list));

        d.space(8);
        d.section("Totaux par article");
        productTotals(d, list);

        d.space(10);
        comparison(d, year, prevYear, list, prev);

        // Graphique par mois
        d.space(14);
        d.section("Chiffre d'affaires par mois (" + year + ")");
        String[] labels = new String[12];
        long[] values = new long[12];
        for (int k = 0; k < 12; k++) {
            String m = String.format(java.util.Locale.ROOT, "%s-%02d", year, k + 1);
            labels[k] = Fmt.monthShort(m).replace(" " + year.substring(2), "");
            values[k] = (long) db.summary(m + "-%")[2];
        }
        d.barChart(labels, values);

        // Détail par mois
        d.space(10);
        d.section("Détail par mois");
        TreeMap<String, List<Receipt>> months = new TreeMap<>();
        for (Receipt r : list) {
            String m = r.day.substring(0, 7);
            List<Receipt> l = months.get(m);
            if (l == null) months.put(m, l = new java.util.ArrayList<>());
            l.add(r);
        }
        if (months.isEmpty()) {
            d.text("Aucun reçu enregistré cette année.");
        } else {
            periodTable(d, "Mois", months, false, list);
        }

        deletedSection(d, db.deletedForMonth(year), "Reçus supprimés cette année (non comptés)");

        File f = new File(ShareProvider.dir(ctx), "Rapport_annuel_SEFIFA_" + year + ".pdf");
        d.save(f);
        return f;
    }

    // ---------------------------------------------------------------- Aides

    private static String fish(Receipt r) {
        if (r.pieces > 0) return String.valueOf(r.pieces);
        return Products.isCounted(r.product) ? "–" : "";
    }

    /** Tableau par jour (mensuel) ou par mois (annuel). */
    private static void periodTable(Doc d, String firstCol, TreeMap<String, List<Receipt>> groups,
                                    boolean days, List<Receipt> all) {
        float[] w = {0.30f, 0.11f, 0.11f, 0.13f, 0.14f, 0.21f};
        boolean[] right = {false, true, true, true, true, true};
        d.row(new String[]{firstCol, "Reçus", "Clients", "Kg", "Poissons", "Montant (CFA)"}, w, right, true, true);
        int j = 0;
        for (Map.Entry<String, List<Receipt>> e : groups.entrySet()) {
            Stats st = Stats.of(e.getValue());
            String label = days ? Fmt.longDay(e.getKey()) : Fmt.monthName(e.getKey());
            d.row(new String[]{label, String.valueOf(st.receipts), String.valueOf(st.clients), Fmt.kg(st.kg),
                    Fmt.number(st.fish), Fmt.number(st.total)}, w, right, false, j++ % 2 == 1);
        }
        Stats t = Stats.of(all);
        d.row(new String[]{"TOTAL", String.valueOf(t.receipts), String.valueOf(t.clients), Fmt.kg(t.kg),
                Fmt.number(t.fish), Fmt.number(t.total)}, w, right, true, true);
    }

    private static void comparison(Doc d, String curName, String prevName, List<Receipt> list, List<Receipt> prev) {
        d.section("Comparaison avec " + prevName);
        float[] cw = {0.31f, 0.20f, 0.20f, 0.17f, 0.12f};
        boolean[] cr = {false, true, true, true, true};
        d.row(new String[]{"", curName, prevName, "Écart", "%"}, cw, cr, true, true);
        Stats a = Stats.of(list), b = Stats.of(prev);
        compRow(d, "Chiffre d'affaires (CFA)", a.total, b.total, false, cw, cr, false);
        compRow(d, "Quantité vendue (kg)", a.kg, b.kg, true, cw, cr, true);
        compRow(d, "Poissons vendus", a.fish, b.fish, false, cw, cr, false);
        compRow(d, "Nombre de reçus", a.receipts, b.receipts, false, cw, cr, true);
        compRow(d, "Nombre de clients", a.clients, b.clients, false, cw, cr, false);
        Map<String, long[]> cur = byProduct(list), old = byProduct(prev);
        int i = 1;
        for (String p : allProducts(cur, old)) {
            long x = cur.containsKey(p) ? cur.get(p)[1] : 0;
            long y = old.containsKey(p) ? old.get(p)[1] : 0;
            compRow(d, p + " (CFA)", x, y, false, cw, cr, i++ % 2 == 0);
        }
    }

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

    /** Par article : [quantité en grammes, montant CFA, nombre de reçus, poissons] */
    private static Map<String, long[]> byProduct(List<Receipt> list) {
        Map<String, long[]> m = new LinkedHashMap<>();
        for (String p : Products.LABELS) m.put(p, new long[4]);
        for (Receipt r : list) {
            long[] s = m.get(r.product);
            if (s == null) m.put(r.product, s = new long[4]);
            s[0] += Math.round(r.qty * 1000);
            s[1] += r.total;
            s[2]++;
            s[3] += r.pieces;
        }
        return m;
    }

    private static List<String> allProducts(Map<String, long[]> a, Map<String, long[]> b) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>(a.keySet());
        for (String k : b.keySet()) if (!out.contains(k)) out.add(k);
        return out;
    }

    private static void productTotals(Doc d, List<Receipt> list) {
        float[] w = {0.30f, 0.13f, 0.17f, 0.16f, 0.24f};
        boolean[] right = {false, true, true, true, true};
        d.row(new String[]{"Article", "Reçus", "Kg", "Poissons", "Montant (CFA)"}, w, right, true, true);
        int i = 0;
        long cnt = 0, g = 0, t = 0, f = 0;
        for (Map.Entry<String, long[]> e : byProduct(list).entrySet()) {
            long[] s = e.getValue();
            String fishCell = Products.isCounted(e.getKey()) ? Fmt.number(s[3]) : "–";
            d.row(new String[]{e.getKey(), String.valueOf(s[2]), Fmt.kg(s[0] / 1000.0), fishCell, Fmt.number(s[1])},
                    w, right, false, i++ % 2 == 1);
            cnt += s[2];
            g += s[0];
            t += s[1];
            f += s[3];
        }
        d.row(new String[]{"TOTAL", String.valueOf(cnt), Fmt.kg(g / 1000.0), Fmt.number(f), Fmt.number(t)},
                w, right, true, true);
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

        /** Encadré de synthèse : 5 chiffres clés côte à côte. */
        void summary(String title, String[] labels, String[] values) {
            float h = 66;
            ensure(h + 10);
            y += 4;
            fill.setColor(Color.rgb(226, 238, 243));
            c.drawRect(M, y, W - M, y + h, fill);
            c.drawText(title, M + 10, y + 15, ReceiptRenderer.paint(9.5f, true, BRAND));
            float cw = (W - 2 * M) / (float) labels.length;
            TextPaint lab = ReceiptRenderer.paint(8f, false, GREY);
            for (int i = 0; i < labels.length; i++) {
                boolean last = i == labels.length - 1;
                TextPaint val = ReceiptRenderer.paint(last ? 13.5f : 15f, true, last ? BRAND : DARK);
                float cx = M + cw * i + cw / 2f;
                String v = TextUtils.ellipsize(values[i], val, cw - 6, TextUtils.TruncateAt.END).toString();
                c.drawText(v, cx - val.measureText(v) / 2f, y + 41, val);
                c.drawText(labels[i], cx - lab.measureText(labels[i]) / 2f, y + 56, lab);
            }
            y += h + 6;
        }

        void note(String s) {
            TextPaint p = ReceiptRenderer.paint(8f, false, GREY);
            android.text.StaticLayout sl = android.text.StaticLayout.Builder
                    .obtain(s, 0, s.length(), p, (int) (W - 2 * M)).build();
            ensure(sl.getHeight() + 6);
            c.save();
            c.translate(M, y);
            sl.draw(c);
            c.restore();
            y += sl.getHeight() + 4;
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
            float barW = slot * (values.length > 6 ? 0.62f : 0.55f);
            float base = y + chartH;
            c.drawLine(M, base, W - M, base, line);
            TextPaint lab = ReceiptRenderer.paint(8.5f, false, GREY);
            TextPaint val = ReceiptRenderer.paint(values.length > 6 ? 6f : 8f, true, DARK);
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
