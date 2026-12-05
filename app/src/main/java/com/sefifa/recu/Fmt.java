package com.sefifa.recu;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Mise en forme des montants, quantités et dates (en français). */
public final class Fmt {
    private Fmt() {}

    public static final Locale FR = Locale.FRANCE;

    private static DecimalFormatSymbols symbols() {
        DecimalFormatSymbols s = new DecimalFormatSymbols(FR);
        s.setGroupingSeparator('.');
        s.setDecimalSeparator(',');
        return s;
    }

    /** 2500 -> "2.500 CFA" */
    public static String money(long v) {
        return number(v) + " CFA";
    }

    /** 2500 -> "2.500" */
    public static String number(long v) {
        return new DecimalFormat("#,##0", symbols()).format(v);
    }

    /** 12.5 -> "12,5" */
    public static String kg(double v) {
        DecimalFormat f = new DecimalFormat("0.###", symbols());
        f.setGroupingUsed(false);
        return f.format(v);
    }

    /** Accepte "12,5" ou "12.5". Retourne -1 si invalide. */
    public static double parse(String s) {
        if (s == null) return -1;
        s = s.trim().replace(" ", "").replace(',', '.');
        if (s.isEmpty()) return -1;
        // N'autoriser qu'un seul séparateur décimal
        int first = s.indexOf('.');
        if (first >= 0 && s.indexOf('.', first + 1) >= 0) return -1;
        try {
            double d = Double.parseDouble(s);
            return (Double.isNaN(d) || Double.isInfinite(d) || d < 0) ? -1 : d;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static String dayKey(long ts) {
        return new SimpleDateFormat("yyyy-MM-dd", FR).format(new Date(ts));
    }

    public static String dateTime(long ts) {
        return new SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", FR).format(new Date(ts));
    }

    public static String time(long ts) {
        return new SimpleDateFormat("HH:mm", FR).format(new Date(ts));
    }

    public static String now() {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", FR).format(new Date());
    }

    /** "2026-12-05" -> "Samedi 5 décembre 2026" */
    public static String longDay(String dayKey) {
        Calendar c = parseDay(dayKey);
        return cap(new SimpleDateFormat("EEEE d MMMM yyyy", FR).format(c.getTime()));
    }

    /** "2026-12-05" -> "05/12/2026" */
    public static String shortDay(String dayKey) {
        Calendar c = parseDay(dayKey);
        return new SimpleDateFormat("dd/MM/yyyy", FR).format(c.getTime());
    }

    /** "2026-12" -> "Décembre 2026" */
    public static String monthName(String ym) {
        Calendar c = parseMonth(ym);
        return cap(new SimpleDateFormat("MMMM yyyy", FR).format(c.getTime()));
    }

    /** "2026-12" -> "déc. 26" (pour le graphique) */
    public static String monthShort(String ym) {
        Calendar c = parseMonth(ym);
        return new SimpleDateFormat("MMM yy", FR).format(c.getTime());
    }

    /** Décale un mois "yyyy-MM" de delta mois. */
    public static String addMonths(String ym, int delta) {
        Calendar c = parseMonth(ym);
        c.add(Calendar.MONTH, delta);
        return new SimpleDateFormat("yyyy-MM", FR).format(c.getTime());
    }

    public static String monthKey(long ts) {
        return new SimpleDateFormat("yyyy-MM", FR).format(new Date(ts));
    }

    static Calendar parseDay(String key) {
        Calendar c = Calendar.getInstance();
        c.clear();
        String[] p = key.split("-");
        c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]), 12, 0);
        return c;
    }

    static Calendar parseMonth(String ym) {
        Calendar c = Calendar.getInstance();
        c.clear();
        String[] p = ym.split("-");
        c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, 1, 12, 0);
        return c;
    }

    static String cap(String s) {
        if (s == null || s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase(FR) + s.substring(1);
    }
}
