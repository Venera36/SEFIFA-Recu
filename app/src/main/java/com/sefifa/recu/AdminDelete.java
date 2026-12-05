package com.sefifa.recu;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Suppression d'un reçu, réservée à l'administrateur.
 * Depuis un reçu ouvert : menu ⋮ › « Supprimer ce reçu… » ›
 * 1) indiquer le motif, 2) taper SUPPRIMER.
 * Le reçu est conservé dans « Reçus supprimés » ; retrait définitif possible après un an.
 */
public final class AdminDelete {
    private AdminDelete() {}

    private static final String WORD = "SUPPRIMER";

    public static void confirm(Activity a, Receipt r, Runnable onDeleted) {
        int p = Ui.dp(a, 18);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p, p, p, Ui.dp(a, 16));

        TextView title = Ui.text(a, "Supprimer le reçu N° " + r.number + " ?", 17, true, Ui.DARK);
        box.addView(title);

        TextView details = Ui.text(a, Fmt.dateTime(r.ts) + "\n" + r.client + " – " + r.product
                + " – " + Fmt.kg(r.qty) + " kg\nTotal : " + Fmt.money(r.total), 15, false, Ui.GREY);
        details.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
        box.addView(details);

        EditText reason = field(a, "Motif de la suppression (obligatoire)");
        reason.setSingleLine(false);
        reason.setMaxLines(3);
        reason.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        box.addView(reason, Ui.fullWidth(a, 0));

        TextView warn = Ui.text(a, "⚠ Le reçu sera conservé dans « Reçus supprimés » avec ce motif, "
                + "hors des totaux. Retrait définitif possible seulement après un an.", 13, false,
                Color.rgb(160, 60, 0));
        warn.setPadding(0, Ui.dp(a, 8), 0, 0);
        box.addView(warn);

        TextView ask = Ui.text(a, "Pour confirmer, tapez " + WORD + " :", 14, true, Ui.DARK);
        ask.setPadding(0, Ui.dp(a, 10), 0, 0);
        box.addView(ask);
        EditText word = field(a, WORD);
        word.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        box.addView(word, Ui.fullWidth(a, 0));

        // Boutons dans la fenêtre (jamais collés à la barre de navigation)
        LinearLayout buttons = new LinearLayout(a);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        Button cancel = Ui.button(a, "Annuler", false);
        Button ok = Ui.button(a, "Supprimer", true);
        LinearLayout.LayoutParams lpc = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams lpo = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lpo.leftMargin = Ui.dp(a, 12);
        buttons.addView(cancel, lpc);
        buttons.addView(ok, lpo);
        LinearLayout.LayoutParams blp = Ui.fullWidth(a, 18);
        blp.bottomMargin = Ui.dp(a, 8);
        box.addView(buttons, blp);

        ScrollView sv = new ScrollView(a);
        sv.addView(box);

        AlertDialog dlg = new AlertDialog.Builder(a).setView(sv).create();

        Runnable refresh = () -> {
            boolean enabled = cleanReason(reason).length() >= 3
                    && WORD.equals(word.getText().toString().trim().toUpperCase(Fmt.FR));
            ok.setEnabled(enabled);
            ok.setAlpha(enabled ? 1f : 0.4f);
            if (ok.getBackground() instanceof android.graphics.drawable.GradientDrawable) {
                ((android.graphics.drawable.GradientDrawable) ok.getBackground()).setColor(Color.rgb(198, 40, 40));
            }
        };
        TextWatcher w = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
            public void onTextChanged(CharSequence s, int x, int y, int z) {}
            public void afterTextChanged(Editable e) { refresh.run(); }
        };
        reason.addTextChangedListener(w);
        word.addTextChangedListener(w);
        refresh.run();

        cancel.setOnClickListener(v -> dlg.dismiss());
        ok.setOnClickListener(v -> {
            String motif = cleanReason(reason);
            dlg.dismiss();
            Ui.async(a, () -> Db.get(a).softDelete(r.id, motif), done -> {
                Toast.makeText(a, done ? "Reçu N° " + r.number + " supprimé (conservé dans « Reçus supprimés »)"
                        : "Ce reçu était déjà supprimé", Toast.LENGTH_LONG).show();
                if (onDeleted != null) onDeleted.run();
            });
        });
        dlg.show();
    }

    private static String cleanReason(EditText e) {
        return e.getText().toString().trim().replaceAll("\\s+", " ");
    }

    /** Retrait définitif d'un reçu supprimé (seulement après un an). */
    public static void purge(Activity a, Receipt r, Runnable onDone) {
        long from = Db.purgeAllowedFrom(r.deletedAt);
        if (System.currentTimeMillis() < from) {
            new AlertDialog.Builder(a)
                    .setTitle("Retrait impossible pour le moment")
                    .setMessage("Ce reçu a été supprimé le " + Fmt.dateTime(r.deletedAt) + ".\n\n"
                            + "Un reçu supprimé doit être conservé pendant un an. Il pourra être retiré "
                            + "définitivement à partir du " + Fmt.dateTime(from) + ".")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        EditText word = field(a, WORD);
        word.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        AlertDialog dlg = new AlertDialog.Builder(a)
                .setTitle("Retirer définitivement le reçu N° " + r.number + " ?")
                .setMessage("Supprimé le " + Fmt.dateTime(r.deletedAt) + "\nMotif : " + r.deleteReason
                        + "\n\nCette action est irréversible. Pour confirmer, tapez " + WORD + " :")
                .setView(wrap(a, word))
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Retirer", null)
                .create();
        dlg.setOnShowListener(d -> {
            Button ok = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
            ok.setTextColor(Color.rgb(198, 40, 40));
            ok.setEnabled(false);
            word.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
                public void onTextChanged(CharSequence s, int x, int y, int z) {}
                public void afterTextChanged(Editable e) {
                    ok.setEnabled(WORD.equals(e.toString().trim().toUpperCase(Fmt.FR)));
                }
            });
            ok.setOnClickListener(v -> {
                dlg.dismiss();
                Ui.async(a, () -> Db.get(a).purge(r.id), done -> {
                    Toast.makeText(a, done ? "Reçu retiré définitivement" : "Retrait refusé",
                            Toast.LENGTH_LONG).show();
                    if (done && onDone != null) onDone.run();
                });
            });
        });
        dlg.show();
    }

    private static EditText field(Activity a, String hint) {
        EditText e = new EditText(a);
        e.setSingleLine(true);
        e.setHint(hint);
        return e;
    }

    private static LinearLayout wrap(Activity a, EditText e) {
        LinearLayout box = new LinearLayout(a);
        int p = Ui.dp(a, 20);
        box.setPadding(p, 0, p, 0);
        box.addView(e, Ui.fullWidth(a, 0));
        return box;
    }
}
