package com.sefifa.recu;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Base de données locale des reçus. */
public class Db extends SQLiteOpenHelper {
    private static Db instance;

    public static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    private Db(Context c) {
        super(c, "sefifa.db", null, 3);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE receipts ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "number TEXT NOT NULL,"
                + "day TEXT NOT NULL,"
                + "seq INTEGER NOT NULL,"
                + "ts INTEGER NOT NULL,"
                + "client TEXT NOT NULL,"
                + "product TEXT NOT NULL,"
                + "price INTEGER NOT NULL,"
                + "qty REAL NOT NULL,"
                + "total INTEGER NOT NULL,"
                + "deleted_at INTEGER,"
                + "delete_reason TEXT,"
                + "pieces INTEGER)");
        db.execSQL("CREATE INDEX idx_receipts_day ON receipts(day)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        if (oldV < 2) {
            // Version 2 : reçus supprimés conservés avec leur motif
            db.execSQL("ALTER TABLE receipts ADD COLUMN deleted_at INTEGER");
            db.execSQL("ALTER TABLE receipts ADD COLUMN delete_reason TEXT");
        }
        if (oldV < 3) {
            // Version 3 : nombre de poissons vendus
            db.execSQL("ALTER TABLE receipts ADD COLUMN pieces INTEGER");
        }
    }

    /** Crée et enregistre un nouveau reçu. */
    public synchronized Receipt insert(String client, String product, long price, double qty, int pieces) {
        SQLiteDatabase db = getWritableDatabase();
        Receipt r = new Receipt();
        r.ts = System.currentTimeMillis();
        r.day = Fmt.dayKey(r.ts);
        r.client = client;
        r.product = product;
        r.price = price;
        r.pieces = Math.max(0, pieces);
        r.qty = Math.round(qty * 1000.0) / 1000.0;
        r.total = Math.round(r.qty * price);

        db.beginTransaction();
        try {
            int seq = 1;
            try (Cursor c = db.rawQuery("SELECT MAX(seq) FROM receipts WHERE day = ?", new String[]{r.day})) {
                if (c.moveToFirst() && !c.isNull(0)) seq = c.getInt(0) + 1;
            }
            r.seq = seq;
            r.number = r.day.replace("-", "") + "-" + String.format(Locale.ROOT, "%03d", seq);

            ContentValues v = new ContentValues();
            v.put("number", r.number);
            v.put("day", r.day);
            v.put("seq", r.seq);
            v.put("ts", r.ts);
            v.put("client", r.client);
            v.put("product", r.product);
            v.put("price", r.price);
            v.put("qty", r.qty);
            v.put("total", r.total);
            if (r.pieces > 0) v.put("pieces", r.pieces);
            r.id = db.insertOrThrow("receipts", null, v);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return r;
    }

    public Receipt byId(long id) {
        List<Receipt> l = query("id = ?", new String[]{String.valueOf(id)}, "id");
        return l.isEmpty() ? null : l.get(0);
    }

    public Receipt byNumber(String number) {
        List<Receipt> l = query("number = ?", new String[]{number}, "id");
        return l.isEmpty() ? null : l.get(0);
    }

    public List<Receipt> forDay(String day) {
        return query("day = ? AND deleted_at IS NULL", new String[]{day}, "ts ASC, id ASC");
    }

    public List<Receipt> forMonth(String ym) {
        return query("day LIKE ? AND deleted_at IS NULL", new String[]{ym + "-%"}, "ts ASC, id ASC");
    }

    public List<Receipt> all() {
        return query("deleted_at IS NULL", null, "ts DESC, id DESC");
    }

    // ------------------------------------------------ Reçus supprimés

    /** Suppression : le reçu est conservé dans « Reçus supprimés » avec son motif. */
    public boolean softDelete(long id, String reason) {
        ContentValues v = new ContentValues();
        v.put("deleted_at", System.currentTimeMillis());
        v.put("delete_reason", reason);
        return getWritableDatabase().update("receipts", v, "id = ? AND deleted_at IS NULL",
                new String[]{String.valueOf(id)}) == 1;
    }

    /** Date à partir de laquelle un reçu supprimé peut être retiré définitivement (1 an). */
    public static long purgeAllowedFrom(long deletedAt) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(deletedAt);
        c.add(java.util.Calendar.YEAR, 1);
        return c.getTimeInMillis();
    }

    /** Retrait définitif, uniquement si le reçu est supprimé depuis au moins un an. */
    public boolean purge(long id) {
        Receipt r = byId(id);
        if (r == null || !r.isDeleted()) return false;
        if (System.currentTimeMillis() < purgeAllowedFrom(r.deletedAt)) return false;
        return getWritableDatabase().delete("receipts", "id = ? AND deleted_at IS NOT NULL",
                new String[]{String.valueOf(id)}) == 1;
    }

    public List<Receipt> deletedAll() {
        return query("deleted_at IS NOT NULL", null, "deleted_at DESC, id DESC");
    }

    public List<Receipt> deletedForDay(String day) {
        return query("day = ? AND deleted_at IS NOT NULL", new String[]{day}, "ts ASC, id ASC");
    }

    public List<Receipt> deletedForMonth(String ym) {
        return query("day LIKE ? AND deleted_at IS NOT NULL", new String[]{ym + "-%"}, "ts ASC, id ASC");
    }

    /** Mois ayant des reçus, du plus récent au plus ancien ("yyyy-MM"). */
    public List<String> months() {
        List<String> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT DISTINCT substr(day, 1, 7) AS m FROM receipts WHERE deleted_at IS NULL ORDER BY m DESC", null)) {
            while (c.moveToNext()) out.add(c.getString(0));
        }
        return out;
    }

    /** Années ayant des reçus, de la plus récente à la plus ancienne ("yyyy"). */
    public List<String> years() {
        List<String> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT DISTINCT substr(day, 1, 4) AS y FROM receipts WHERE deleted_at IS NULL ORDER BY y DESC", null)) {
            while (c.moveToNext()) out.add(c.getString(0));
        }
        return out;
    }

    /** Résumé : [nombre de reçus, total kg, total CFA] pour les jours correspondant au motif LIKE. */
    public double[] summary(String dayLike) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*), COALESCE(SUM(qty), 0), COALESCE(SUM(total), 0) FROM receipts WHERE day LIKE ? AND deleted_at IS NULL",
                new String[]{dayLike})) {
            if (c.moveToFirst()) return new double[]{c.getLong(0), c.getDouble(1), c.getLong(2)};
        }
        return new double[]{0, 0, 0};
    }

    private List<Receipt> query(String where, String[] args, String order) {
        List<Receipt> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("receipts", null, where, args, null, null, order)) {
            while (c.moveToNext()) {
                Receipt r = new Receipt();
                r.id = c.getLong(c.getColumnIndexOrThrow("id"));
                r.number = c.getString(c.getColumnIndexOrThrow("number"));
                r.day = c.getString(c.getColumnIndexOrThrow("day"));
                r.seq = c.getInt(c.getColumnIndexOrThrow("seq"));
                r.ts = c.getLong(c.getColumnIndexOrThrow("ts"));
                r.client = c.getString(c.getColumnIndexOrThrow("client"));
                r.product = c.getString(c.getColumnIndexOrThrow("product"));
                r.price = c.getLong(c.getColumnIndexOrThrow("price"));
                r.qty = c.getDouble(c.getColumnIndexOrThrow("qty"));
                r.total = c.getLong(c.getColumnIndexOrThrow("total"));
                int di = c.getColumnIndexOrThrow("deleted_at");
                r.deletedAt = c.isNull(di) ? 0 : c.getLong(di);
                r.deleteReason = c.getString(c.getColumnIndexOrThrow("delete_reason"));
                int pi = c.getColumnIndexOrThrow("pieces");
                r.pieces = c.isNull(pi) ? 0 : c.getInt(pi);
                out.add(r);
            }
        }
        return out;
    }
}
