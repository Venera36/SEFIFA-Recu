package com.sefifa.recu;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Historique des reçus, rapports PDF journaliers et mensuels. */
public class HistoryActivity extends BaseActivity {

    private final List<Object> items = new ArrayList<>(); // String (jour) ou Receipt
    private final java.util.Map<String, long[]> dayTotals = new java.util.HashMap<>();
    private Adapter adapter;
    private TextView empty;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Historique et rapports");
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);

        int pad = Ui.dp(this, 12);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(247, 249, 250));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(pad, pad, pad, Ui.dp(this, 6));

        Button daily = Ui.button(this, "Rapport d'un jour (PDF)", false);
        daily.setOnClickListener(v -> pickDay());
        top.addView(daily, Ui.fullWidth(this, 0));

        Button monthly = Ui.button(this, "Rapport mensuel + comparaison (PDF)", true);
        monthly.setOnClickListener(v -> pickMonth());
        top.addView(monthly, Ui.fullWidth(this, 8));

        Button yearly = Ui.button(this, "Rapport annuel + comparaison (PDF)", false);
        yearly.setOnClickListener(v -> pickYear());
        top.addView(yearly, Ui.fullWidth(this, 8));

        TextView hint = Ui.text(this, "Touchez un reçu pour l'ouvrir. Touchez une date pour partager le PDF du jour.", 13, false, Ui.GREY);
        hint.setPadding(0, Ui.dp(this, 10), 0, 0);
        top.addView(hint);
        root.addView(top);

        empty = Ui.text(this, "Aucun reçu enregistré pour le moment.", 16, false, Ui.GREY);
        empty.setPadding(pad, pad, pad, pad);
        empty.setVisibility(View.GONE);
        root.addView(empty);

        ListView list = new ListView(this);
        list.setDividerHeight(0);
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            Object o = items.get(pos);
            if (o instanceof Receipt) {
                Intent i = new Intent(this, ReceiptActivity.class);
                i.putExtra(ReceiptActivity.EXTRA_ID, ((Receipt) o).id);
                startActivity(i);
            } else {
                shareDay((String) o);
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void load() {
        Ui.async(this, () -> Db.get(this).all(), all -> {
            items.clear();
            dayTotals.clear();
            String current = null;
            for (Receipt r : all) {
                long[] t = dayTotals.get(r.day);
                if (t == null) dayTotals.put(r.day, t = new long[2]);
                t[0]++;
                t[1] += r.total;
                if (!r.day.equals(current)) {
                    current = r.day;
                    items.add(r.day);
                }
                items.add(r);
            }
            empty.setVisibility(all.isEmpty() ? View.VISIBLE : View.GONE);
            adapter.notifyDataSetChanged();
        });
    }

    private void pickDay() {
        Calendar c = Calendar.getInstance();
        DatePickerDialog d = new DatePickerDialog(this, (v, y, m, day) -> {
            String key = String.format(Locale.ROOT, "%04d-%02d-%02d", y, m + 1, day);
            shareDay(key);
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        d.getDatePicker().setMaxDate(System.currentTimeMillis());
        d.show();
    }

    private void shareDay(String day) {
        Ui.async(this, () -> PdfReports.daily(this, day), f ->
                Files.share(this, f, "application/pdf", "Rapport SEFIFA du " + Fmt.shortDay(day)));
    }

    private void pickMonth() {
        Ui.async(this, () -> Db.get(this).months(), months -> {
            String thisMonth = Fmt.monthKey(System.currentTimeMillis());
            if (!months.contains(thisMonth)) months.add(0, thisMonth);
            String[] labels = new String[months.size()];
            for (int i = 0; i < labels.length; i++) labels[i] = Fmt.monthName(months.get(i));
            new AlertDialog.Builder(this)
                    .setTitle("Choisir le mois")
                    .setItems(labels, (dlg, which) -> shareMonth(months.get(which)))
                    .setNegativeButton("Annuler", null)
                    .show();
        });
    }

    private void pickYear() {
        Ui.async(this, () -> Db.get(this).years(), years -> {
            String thisYear = Fmt.monthKey(System.currentTimeMillis()).substring(0, 4);
            if (!years.contains(thisYear)) years.add(0, thisYear);
            String[] labels = years.toArray(new String[0]);
            new AlertDialog.Builder(this)
                    .setTitle("Choisir l'année")
                    .setItems(labels, (dlg, which) -> shareYear(years.get(which)))
                    .setNegativeButton("Annuler", null)
                    .show();
        });
    }

    private void shareYear(String y) {
        Ui.async(this, () -> PdfReports.yearly(this, y), f ->
                Files.share(this, f, "application/pdf", "Rapport annuel SEFIFA – " + y));
    }

    private void shareMonth(String ym) {
        Ui.async(this, () -> PdfReports.monthly(this, ym), f ->
                Files.share(this, f, "application/pdf", "Rapport mensuel SEFIFA – " + Fmt.monthName(ym)));
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int p) { return items.get(p); }
        @Override public long getItemId(int p) { return p; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int p) { return items.get(p) instanceof Receipt ? 1 : 0; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            Object o = items.get(pos);
            int pad = Ui.dp(HistoryActivity.this, 14);
            if (o instanceof String) {
                TextView t = convert instanceof TextView ? (TextView) convert
                        : Ui.text(HistoryActivity.this, "", 15, true, Color.WHITE);
                String day = (String) o;
                long[] s = dayTotals.get(day);
                t.setText(Fmt.longDay(day) + "\n" + s[0] + " reçu(s) – " + Fmt.money(s[1]) + "   ·   PDF ➜");
                t.setBackgroundColor(Ui.BRAND);
                t.setPadding(pad, Ui.dp(HistoryActivity.this, 10), pad, Ui.dp(HistoryActivity.this, 10));
                return t;
            }
            Receipt r = (Receipt) o;
            LinearLayout row;
            TextView a, b;
            if (convert instanceof LinearLayout) {
                row = (LinearLayout) convert;
                a = (TextView) row.getChildAt(0);
                b = (TextView) row.getChildAt(1);
            } else {
                row = new LinearLayout(HistoryActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setBackgroundColor(Color.WHITE);
                row.setPadding(pad, Ui.dp(HistoryActivity.this, 10), pad, Ui.dp(HistoryActivity.this, 10));
                a = Ui.text(HistoryActivity.this, "", 16, true, Ui.DARK);
                b = Ui.text(HistoryActivity.this, "", 14, false, Ui.GREY);
                row.addView(a);
                row.addView(b);
            }
            a.setText(r.client + "  –  " + Fmt.money(r.total));
            b.setText(Fmt.time(r.ts) + " · N° " + r.number + " · " + r.product + " · "
                    + Fmt.kg(r.qty) + " kg" + (r.pieces > 0 ? " (" + r.pieces + " poissons)" : "")
                    + " × " + Fmt.money(r.price));
            return row;
        }
    }
}
