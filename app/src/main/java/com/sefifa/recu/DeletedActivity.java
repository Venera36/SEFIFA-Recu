package com.sefifa.recu;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Registre des reçus supprimés (avec motif). Ce registre ne peut pas être vidé :
 * chaque reçu ne peut être retiré définitivement qu'un an après sa suppression.
 */
public class DeletedActivity extends BaseActivity {

    private final List<Receipt> items = new ArrayList<>();
    private Adapter adapter;
    private TextView summary;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Reçus supprimés");
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);

        int pad = Ui.dp(this, 14);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(247, 249, 250));

        TextView info = Ui.text(this, "Les reçus supprimés sont conservés ici avec leur motif. "
                + "Ils ne sont plus comptés dans les totaux. Un reçu ne peut être retiré "
                + "définitivement qu'un an après sa suppression.", 13, false, Ui.GREY);
        info.setPadding(pad, pad, pad, Ui.dp(this, 4));
        root.addView(info);

        summary = Ui.text(this, "", 15, true, Ui.DARK);
        summary.setPadding(pad, Ui.dp(this, 6), pad, Ui.dp(this, 10));
        root.addView(summary);

        ListView list = new ListView(this);
        list.setDividerHeight(Ui.dp(this, 1));
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            Intent i = new Intent(this, ReceiptActivity.class);
            i.putExtra(ReceiptActivity.EXTRA_ID, items.get(pos).id);
            startActivity(i);
        });
        root.addView(list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.async(this, () -> Db.get(this).deletedAll(), all -> {
            items.clear();
            items.addAll(all);
            long t = 0;
            for (Receipt r : all) t += r.total;
            summary.setText(all.isEmpty() ? "Aucun reçu supprimé."
                    : all.size() + " reçu(s) supprimé(s) – " + Fmt.money(t));
            adapter.notifyDataSetChanged();
        });
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int p) { return items.get(p); }
        @Override public long getItemId(int p) { return items.get(p).id; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            Receipt r = items.get(pos);
            LinearLayout row;
            TextView a, b, c;
            if (convert instanceof LinearLayout) {
                row = (LinearLayout) convert;
                a = (TextView) row.getChildAt(0);
                b = (TextView) row.getChildAt(1);
                c = (TextView) row.getChildAt(2);
            } else {
                Activity ctx = DeletedActivity.this;
                row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setBackgroundColor(Color.WHITE);
                int p = Ui.dp(ctx, 14);
                row.setPadding(p, Ui.dp(ctx, 10), p, Ui.dp(ctx, 10));
                a = Ui.text(ctx, "", 16, true, Color.rgb(198, 40, 40));
                b = Ui.text(ctx, "", 14, false, Ui.GREY);
                c = Ui.text(ctx, "", 14, false, Ui.DARK);
                row.addView(a);
                row.addView(b);
                row.addView(c);
            }
            a.setText("N° " + r.number + " · " + r.client + " – " + Fmt.money(r.total));
            b.setText("Reçu du " + Fmt.dateTime(r.ts) + " · supprimé le " + Fmt.dateTime(r.deletedAt));
            c.setText("Motif : " + r.deleteReason);
            return row;
        }
    }
}
