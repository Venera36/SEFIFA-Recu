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
 * Accessible uniquement depuis le menu ⋮ de l'écran principal :
 * 1) saisir le numéro du reçu, 2) indiquer le motif, 3) taper SUPPRIMER.
 * Le reçu est conservé dans « Reçus supprimés » ; retrait définitif possible après un an.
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
                        } else if (r.isDeleted()) {
                            new AlertDialog.Builder(a)
                                    .setTitle("Reçu déjà supprimé")
                                    .setMessage("Le reçu N° " + r.number + " a déjà été supprimé le "
                                            + Fmt.dateTime(r.deletedAt) + ".\n\nMotif : " + r.deleteReason
                                            + "\n\nIl est consultable dans « Reçus supprimés ».")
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
        EditText reason = field(a, "Motif de la suppression (obligatoire)");
        reason.setSingleLine(false);
        reason.setMinLines(2);
        reason.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);

        TextView warn = Ui.text(a, "⚠ Attention : le reçu supprimé sera conservé dans « Reçus supprimés » "
                + "avec le motif indiqué ci-dessus. Il ne sera plus compté dans les totaux. "
                + "Il ne pourra être retiré définitivement qu'après un délai d'un an.", 14, false,
                Color.rgb(160, 60, 0));
        warn.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 4));

        TextView ask = Ui.text(a, "Pour confirmer, tapez " + WORD + " :", 14, true, Ui.DARK);
        ask.setPadding(0, Ui.dp(a, 8), 0, 0);
        EditText word = field(a, WORD);
        word.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(a, 20);
        box.setPadding(p, 0, p, 0);
        box.addView(reason, Ui.fullWidth(a, 0));
        box.addView(warn, Ui.fullWidth(a, 0));
        box.addView(ask, Ui.fullWidth(a, 0));
        box.addView(word, Ui.fullWidth(a, 0));
        ScrollView sv = new ScrollView(a);
        sv.addView(box);

        AlertDialog dlg = new AlertDialog.Builder(a)
                .setTitle("Supprimer le reçu N° " + r.number + " ?")
                .setMessage("Date : " + Fmt.dateTime(r.ts)
                        + "\nClient : " + r.client
                        + "\nArticle : " + r.product + " – " + Fmt.kg(r.qty) + " kg"
                        + "\nTotal : " + Fmt.money(r.total))
                .setView(sv)
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", null)
                .create();
        dlg.setOnShowListener(d -> {
            Button ok = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
            ok.setTextColor(Color.rgb(198, 40, 40));
            ok.setEnabled(false);
            TextWatcher w = new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
                public void onTextChanged(CharSequence s, int x, int y, int z) {}
                public void afterTextChanged(Editable e) {
                    ok.setEnabled(cleanReason(reason) .length() >= 3
                            && WORD.equals(word.getText().toString().trim().toUpperCase(Fmt.FR)));
                }
            };
            reason.addTextChangedListener(w);
            word.addTextChangedListener(w);
            ok.setOnClickListener(v -> {
                String motif = cleanReason(reason);
                dlg.dismiss();
                Ui.async(a, () -> Db.get(a).softDelete(r.id, motif), done -> {
                    Toast.makeText(a, done ? "Reçu N° " + r.number + " supprimé (conservé dans « Reçus supprimés »)"
                            : "Ce reçu était déjà supprimé", Toast.LENGTH_LONG).show();
                    if (onDeleted != null) onDeleted.run();
                });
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
