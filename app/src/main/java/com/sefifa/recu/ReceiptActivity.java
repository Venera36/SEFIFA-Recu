package com.sefifa.recu;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

/** Affiche un reçu enregistré et permet de le partager en JPEG. */
public class ReceiptActivity extends Activity {
    public static final String EXTRA_ID = "id";
    public static final String EXTRA_NEW = "nouveau";
    private static final int REQ_STORAGE = 7;

    private Receipt receipt;
    private Bitmap bitmap;
    private ImageView image;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Reçu");
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);

        int pad = Ui.dp(this, 16);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(Color.rgb(232, 236, 239));

        image = new ImageView(this);
        image.setAdjustViewBounds(true);
        image.setBackgroundColor(Color.WHITE);
        image.setElevation(Ui.dp(this, 3));
        root.addView(image, Ui.fullWidth(this, 0));

        Button share = Ui.button(this, "Partager le reçu (JPEG)", true);
        share.setOnClickListener(v -> shareJpeg());
        root.addView(share, Ui.fullWidth(this, 18));

        Button gallery = Ui.button(this, "Enregistrer dans la Galerie", false);
        gallery.setOnClickListener(v -> saveGallery(true));
        root.addView(gallery, Ui.fullWidth(this, 10));

        Button again = Ui.button(this, "Nouveau reçu", false);
        again.setOnClickListener(v -> finish());
        root.addView(again, Ui.fullWidth(this, 10));

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);

        long id = getIntent().getLongExtra(EXTRA_ID, -1);
        boolean isNew = getIntent().getBooleanExtra(EXTRA_NEW, false) && state == null;
        Ui.async(this, () -> {
            Receipt r = Db.get(this).byId(id);
            if (r == null) throw new Exception("Reçu introuvable");
            Bitmap b = ReceiptRenderer.render(r);
            return new Object[]{r, b};
        }, res -> {
            receipt = (Receipt) res[0];
            bitmap = (Bitmap) res[1];
            setTitle("Reçu N° " + receipt.number);
            image.setImageBitmap(bitmap);
            if (isNew) {
                Toast.makeText(this, "Reçu enregistré", Toast.LENGTH_SHORT).show();
                // Copie automatique dans la Galerie (sauvegarde en photo)
                saveGallery(false);
            }
        });
    }

    private static final int MENU_DELETE = 1;

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Caché dans le menu « ⋮ » (jamais affiché comme bouton)
        menu.add(Menu.NONE, MENU_DELETE, Menu.NONE, "Supprimer ce reçu…")
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        if (item.getItemId() == MENU_DELETE) {
            confirmDelete();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /** Suppression protégée : il faut taper SUPPRIMER pour confirmer. */
    private void confirmDelete() {
        if (receipt == null) return;
        final String word = "SUPPRIMER";
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(word);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        LinearLayout box = new LinearLayout(this);
        int p = Ui.dp(this, 20);
        box.setPadding(p, 0, p, 0);
        box.addView(input, Ui.fullWidth(this, 0));

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Supprimer le reçu N° " + receipt.number + " ?")
                .setMessage(receipt.client + " – " + Fmt.money(receipt.total)
                        + "\n\nLe reçu sera définitivement retiré de l'historique et des rapports PDF."
                        + "\n\nPour confirmer, tapez " + word + " :")
                .setView(box)
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", null)
                .create();
        dlg.setOnShowListener(d -> {
            Button ok = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
            ok.setTextColor(Color.rgb(198, 40, 40));
            ok.setEnabled(false);
            input.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b, int c) {}
                public void afterTextChanged(Editable e) {
                    ok.setEnabled(word.equals(e.toString().trim().toUpperCase(Fmt.FR)));
                }
            });
            ok.setOnClickListener(v -> {
                dlg.dismiss();
                long id = receipt.id;
                Ui.async(this, () -> {
                    Db.get(this).delete(id);
                    return true;
                }, done -> {
                    Toast.makeText(this, "Reçu supprimé", Toast.LENGTH_SHORT).show();
                    finish();
                });
            });
        });
        dlg.show();
    }

    private void shareJpeg() {
        if (receipt == null) return;
        Ui.async(this, () -> Files.writeJpeg(this, receipt, bitmap), f ->
                Files.share(this, f, "image/jpeg", "Reçu SEFIFA N° " + receipt.number));
    }

    private void saveGallery(boolean showResult) {
        if (receipt == null) return;
        if (Files.galleryNeedsPermission(this)) {
            if (showResult || !getSharedPreferences("prix", MODE_PRIVATE).getBoolean("perm_demandee", false)) {
                getSharedPreferences("prix", MODE_PRIVATE).edit().putBoolean("perm_demandee", true).apply();
                requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
            }
            return;
        }
        Ui.async(this, () -> Files.saveToGallery(this, receipt, bitmap), ok -> {
            if (showResult || !ok) {
                Toast.makeText(this, ok ? "Enregistré dans la Galerie (" + Files.GALLERY_FOLDER + ")"
                        : "Impossible d'enregistrer dans la Galerie", Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_STORAGE && !Files.galleryNeedsPermission(this)) saveGallery(true);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        image.setImageDrawable(null);
    }
}
