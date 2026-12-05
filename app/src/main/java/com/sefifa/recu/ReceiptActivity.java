package com.sefifa.recu;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

/** Affiche un reçu enregistré et permet de le partager en JPEG. */
public class ReceiptActivity extends BaseActivity {
    public static final String EXTRA_ID = "id";
    public static final String EXTRA_NEW = "nouveau";
    private static final int REQ_STORAGE = 7;

    private Receipt receipt;
    private Bitmap bitmap;
    private ImageView image;
    private Button gallery, again;
    private android.widget.TextView banner;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Reçu");
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);

        int pad = Ui.dp(this, 12);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(Color.rgb(232, 236, 239));

        banner = Ui.text(this, "", 14, true, Color.WHITE);
        banner.setBackgroundColor(Color.rgb(198, 40, 40));
        banner.setPadding(pad, pad, pad, pad);
        banner.setVisibility(android.view.View.GONE);
        LinearLayout.LayoutParams blp = Ui.fullWidth(this, 0);
        blp.bottomMargin = Ui.dp(this, 12);
        root.addView(banner, blp);

        image = new ImageView(this);
        image.setAdjustViewBounds(true);
        image.setBackgroundColor(Color.WHITE);
        image.setElevation(Ui.dp(this, 3));
        root.addView(image, Ui.fullWidth(this, 0));

        Button share = Ui.button(this, "Partager le reçu (JPEG)", true);
        share.setOnClickListener(v -> shareJpeg());
        root.addView(share, Ui.fullWidth(this, 14));

        gallery = Ui.button(this, "Enregistrer dans la Galerie", false);
        gallery.setOnClickListener(v -> saveGallery(true));
        root.addView(gallery, Ui.fullWidth(this, 8));

        again = Ui.button(this, "Nouveau reçu", false);
        again.setOnClickListener(v -> finish());
        root.addView(again, Ui.fullWidth(this, 8));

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
            if (receipt.isDeleted()) {
                setTitle("Reçu supprimé N° " + receipt.number);
                banner.setText("REÇU SUPPRIMÉ le " + Fmt.dateTime(receipt.deletedAt)
                        + "\nMotif : " + receipt.deleteReason
                        + "\nRetrait définitif possible à partir du "
                        + Fmt.dateTime(Db.purgeAllowedFrom(receipt.deletedAt)) + ".");
                banner.setVisibility(android.view.View.VISIBLE);
                gallery.setVisibility(android.view.View.GONE);
                again.setVisibility(android.view.View.GONE);
            }
            invalidateOptionsMenu();
            if (isNew && !receipt.isDeleted()) {
                Toast.makeText(this, "Reçu enregistré", Toast.LENGTH_SHORT).show();
                // Copie automatique dans la Galerie (sauvegarde en photo)
                saveGallery(false);
            }
        });
    }

    private static final int MENU_EDIT = 1, MENU_PURGE = 2, MENU_DELETE = 3;

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(Menu.NONE, MENU_EDIT, 1, "Modifier ce reçu")
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        if (receipt != null && !receipt.isDeleted()) {
            menu.add(Menu.NONE, MENU_DELETE, 3, "Supprimer ce reçu…")
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        }
        if (receipt != null && receipt.isDeleted()) {
            menu.add(Menu.NONE, MENU_PURGE, 2, "Retirer définitivement…")
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        if (item.getItemId() == MENU_DELETE && receipt != null) {
            AdminDelete.confirm(this, receipt, this::finish);
            return true;
        }
        if (item.getItemId() == MENU_PURGE && receipt != null) {
            AdminDelete.purge(this, receipt, this::finish);
            return true;
        }
        if (item.getItemId() == MENU_EDIT) {
            // Un reçu enregistré ne peut jamais être modifié.
            new AlertDialog.Builder(this)
                    .setTitle("Modification impossible")
                    .setMessage("Un reçu enregistré ne peut pas être modifié.\n\n"
                            + "Pour toute correction, veuillez contacter l'administrateur.")
                    .setPositiveButton("OK", null)
                    .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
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
