package com.sefifa.recu;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

/** Écran principal : saisie d'un nouveau reçu. */
public class MainActivity extends Activity {

    private EditText client, price, qty;
    private RadioGroup products;
    private TextView total, today;
    private int selected = 0;
    private boolean saving = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Nouveau reçu");

        int pad = Ui.dp(this, 18);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(Color.rgb(247, 249, 250));

        root.addView(Ui.brandHeader(this));

        // Client
        root.addView(Ui.label(this, "Nom du client"));
        client = field("Ex. : Mme Adjovi");
        client.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        client.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        root.addView(client);

        // Article
        root.addView(Ui.label(this, "Article"));
        products = new RadioGroup(this);
        products.setOrientation(RadioGroup.VERTICAL);
        for (int i = 0; i < Products.LABELS.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(1000 + i);
            rb.setText(Products.LABELS[i]);
            rb.setTextSize(18);
            rb.setTextColor(Ui.DARK);
            rb.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), 0, Ui.dp(this, 6));
            products.addView(rb);
        }
        root.addView(products);

        // Prix / kg
        root.addView(Ui.label(this, "Prix par kg (CFA)"));
        price = field("0");
        price.setInputType(InputType.TYPE_CLASS_NUMBER);
        root.addView(price);

        // Quantité
        root.addView(Ui.label(this, "Quantité (kg)"));
        qty = field("Ex. : 12,5");
        qty.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        qty.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        qty.setImeOptions(EditorInfo.IME_ACTION_DONE);
        root.addView(qty);

        // Total
        total = Ui.text(this, "", 26, true, Ui.BRAND);
        total.setGravity(Gravity.CENTER);
        total.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 16));
        GradientDrawable tb = new GradientDrawable();
        tb.setColor(Color.rgb(226, 238, 243));
        tb.setCornerRadius(Ui.dp(this, 12));
        total.setBackground(tb);
        root.addView(total, Ui.fullWidth(this, 18));

        Button save = Ui.button(this, "Valider et enregistrer le reçu", true);
        save.setOnClickListener(v -> validate());
        root.addView(save, Ui.fullWidth(this, 16));

        // Journée
        today = Ui.text(this, "", 15, false, Ui.GREY);
        today.setGravity(Gravity.CENTER);
        root.addView(today, Ui.fullWidth(this, 26));

        Button daily = Ui.button(this, "Partager le rapport du jour (PDF)", false);
        daily.setOnClickListener(v -> shareTodayPdf());
        root.addView(daily, Ui.fullWidth(this, 10));

        Button history = Ui.button(this, "Historique et rapports mensuels", false);
        history.setOnClickListener(v -> startActivity(new Intent(this, HistoryActivity.class)));
        root.addView(history, Ui.fullWidth(this, 10));

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(root);
        setContentView(sv);

        // Événements
        selected = Products.lastSelected(this);
        products.check(1000 + selected);
        price.setText(String.valueOf(Products.price(this, selected)));
        products.setOnCheckedChangeListener((g, id) -> {
            selected = id - 1000;
            Products.setLastSelected(this, selected);
            price.setText(String.valueOf(Products.price(this, selected)));
            updateTotal();
        });
        TextWatcher w = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) { updateTotal(); }
        };
        price.addTextChangedListener(w);
        qty.addTextChangedListener(w);
        updateTotal();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshToday();
    }

    private static final int MENU_HISTORY = 1, MENU_ADMIN_DELETE = 2, MENU_DELETED = 3;

    @Override
    public boolean onCreateOptionsMenu(android.view.Menu menu) {
        menu.add(android.view.Menu.NONE, MENU_HISTORY, 1, "Historique et rapports")
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        menu.add(android.view.Menu.NONE, MENU_DELETED, 2, "Reçus supprimés")
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        menu.add(android.view.Menu.NONE, MENU_ADMIN_DELETE, 3, "Supprimer un reçu (administrateur)…")
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(android.view.MenuItem item) {
        if (item.getItemId() == MENU_HISTORY) {
            startActivity(new Intent(this, HistoryActivity.class));
            return true;
        }
        if (item.getItemId() == MENU_DELETED) {
            startActivity(new Intent(this, DeletedActivity.class));
            return true;
        }
        if (item.getItemId() == MENU_ADMIN_DELETE) {
            AdminDelete.start(this, this::refreshToday);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(20);
        e.setSingleLine(true);
        e.setTextColor(Ui.DARK);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(Ui.dp(this, 10));
        bg.setStroke(Ui.dp(this, 1), Color.rgb(190, 198, 205));
        e.setBackground(bg);
        int p = Ui.dp(this, 12);
        e.setPadding(p, p, p, p);
        return e;
    }

    private long priceValue() {
        double d = Fmt.parse(price.getText().toString());
        return d < 0 ? -1 : Math.round(d);
    }

    private void updateTotal() {
        long p = priceValue();
        double q = Fmt.parse(qty.getText().toString());
        long t = (p >= 0 && q >= 0) ? Math.round(Math.round(q * 1000.0) / 1000.0 * p) : 0;
        total.setText("Total : " + Fmt.money(t));
    }

    private void refreshToday() {
        String day = Fmt.dayKey(System.currentTimeMillis());
        Ui.async(this, () -> Db.get(this).summary(day), s ->
                today.setText("Aujourd'hui : " + (long) s[0] + " reçu(s) – " + Fmt.money((long) s[2])));
    }

    private void validate() {
        if (saving) return;
        String name = client.getText().toString().trim().replaceAll("\\s+", " ");
        long p = priceValue();
        double q = Fmt.parse(qty.getText().toString());

        if (name.isEmpty()) {
            client.setError("Veuillez saisir le nom du client");
            client.requestFocus();
            return;
        }
        if (p <= 0) {
            price.setError("Veuillez saisir le prix par kg");
            price.requestFocus();
            return;
        }
        if (q <= 0) {
            qty.setError("Veuillez saisir la quantité en kg");
            qty.requestFocus();
            return;
        }
        q = Math.round(q * 1000.0) / 1000.0;
        long t = Math.round(q * p);
        final double fq = q;
        String product = Products.LABELS[selected];

        new AlertDialog.Builder(this)
                .setTitle("Confirmer le reçu")
                .setMessage("Client : " + name + "\nArticle : " + product
                        + "\nQuantité : " + Fmt.kg(q) + " kg\nPrix/kg : " + Fmt.money(p)
                        + "\n\nTotal : " + Fmt.money(t))
                .setNegativeButton("Modifier", null)
                .setPositiveButton("Enregistrer", (dlg, which) -> save(name, product, p, fq))
                .show();
    }

    private void save(String name, String product, long p, double q) {
        saving = true;
        Products.setPrice(this, selected, p); // mémorise le prix pour la prochaine fois
        Ui.async(this, () -> Db.get(this).insert(name, product, p, q), r -> {
            saving = false;
            client.setText("");
            qty.setText("");
            client.setError(null);
            qty.setError(null);
            Intent i = new Intent(this, ReceiptActivity.class);
            i.putExtra(ReceiptActivity.EXTRA_ID, r.id);
            i.putExtra(ReceiptActivity.EXTRA_NEW, true);
            startActivity(i);
        });
    }

    private void shareTodayPdf() {
        String day = Fmt.dayKey(System.currentTimeMillis());
        Ui.async(this, () -> PdfReports.daily(this, day), f ->
                Files.share(this, f, "application/pdf", "Rapport SEFIFA du " + Fmt.shortDay(day)));
    }
}
