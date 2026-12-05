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
import android.widget.Toast;

/**
 * Suppression d'un reçu, réservée à l'administrateur.
 * Accessible uniquement depuis le menu ⋮ de l'écran principal :
 * 1) saisir le numéro du reçu, 2) vérifier, 3) taper SUPPRIMER.
 */
public final class AdminDelete {
    private AdminDelete() {}

    private static final String WORD = "SUPPRIMER";

    public static void start(Activity a, Runnable onDeleted) {
        EditText input = field(a, "Ex. : 20261205-003");
        input.setInputType(InputType.TYPE_CLASS_PHONE); // chiffres et tiret

        new AlertDialog.Builder(a)
                .setTitle("Supprimer un reçu (administrateur)")
                .setMessage("Saisissez le numéro du reçu à supprimer.\n"
                        + "Il figure en haut du reçu (REÇU N° …).")
                .setView(wrap(a, input))
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Rechercher", (d, w) -> {
                    String n = normalize(input.getText().toString());
                    Ui.async(a, () -> Db.get(a).byNumber(n), r -> {
                        if (r == null) {
                            new AlertDialog.Builder(a)
                                    .setTitle("Reçu introuvable")
                                    .setMessage("Aucun reçu ne porte le numéro « " + n + " ».")
                                    .setPositiveButton("OK", null)
                                    .show();
                        } else {
                            confirm(a, r, onDeleted);
                        }
                    });
                })
                .show();
    }

    /** Accepte « 20261205-003 », « 20261205 003 » ou « 20261205003 ». */
    static String normalize(String s) {
        String digits = s.replaceAll("[^0-9]", "");
        if (digits.length() > 8) return digits.substring(0, 8) + "-" + digits.substring(8);
        return s.trim();
    }

    private static void confirm(Activity a, Receipt r, Runnable onDeleted) {
        EditText input = field(a, WORD);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);

        AlertDialog dlg = new AlertDialog.Builder(a)
                .setTitle("Supprimer le reçu N° " + r.number + " ?")
                .setMessage("Date : " + Fmt.dateTime(r.ts)
                        + "\nClient : " + r.client
                        + "\nArticle : " + r.product + " – " + Fmt.kg(r.qty) + " kg"
                        + "\nTotal : " + Fmt.money(r.total)
                        + "\n\nLe reçu sera définitivement retiré de l'historique et des rapports PDF."
                        + "\n\nPour confirmer, tapez " + WORD + " :")
                .setView(wrap(a, input))
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", null)
                .create();
        dlg.setOnShowListener(d -> {
            Button ok = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
            ok.setTextColor(Color.rgb(198, 40, 40));
            ok.setEnabled(false);
            input.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
                public void onTextChanged(CharSequence s, int x, int y, int z) {}
                public void afterTextChanged(Editable e) {
                    ok.setEnabled(WORD.equals(e.toString().trim().toUpperCase(Fmt.FR)));
                }
            });
            ok.setOnClickListener(v -> {
                dlg.dismiss();
                Ui.async(a, () -> {
                    Db.get(a).delete(r.id);
                    return true;
                }, done -> {
                    Toast.makeText(a, "Reçu N° " + r.number + " supprimé", Toast.LENGTH_LONG).show();
                    if (onDeleted != null) onDeleted.run();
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
