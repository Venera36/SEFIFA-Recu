package com.sefifa.recu;

/** Un reçu enregistré. */
public class Receipt {
    public long id;
    public String number;   // ex. 20261205-003
    public String day;      // yyyy-MM-dd
    public int seq;
    public long ts;         // date et heure (millisecondes)
    public String client;
    public String product;  // libellé de l'article (ex. Tilapia)
    public long price;      // prix par kg en CFA
    public double qty;      // quantité en kg
    public int pieces;      // nombre de poissons (0 = non renseigné / crevettes)
    public long total;      // montant total en CFA
    public long deletedAt;  // 0 = actif ; sinon date de suppression
    public String deleteReason;

    public boolean isDeleted() {
        return deletedAt > 0;
    }

    /** Texte encodé dans le QR code du reçu. */
    public String qrText() {
        return "SEFIFA - Sêhomi Fish Farm\n"
                + "Reçu N° " + number + "\n"
                + "Date : " + Fmt.dateTime(ts) + "\n"
                + "Client : " + client + "\n"
                + "Article : " + product + "\n"
                + "Quantité : " + Fmt.kg(qty) + " kg\n"
                + (pieces > 0 ? "Nombre de poissons : " + pieces + "\n" : "")
                + "Prix/kg : " + Fmt.money(price) + "\n"
                + "Total : " + Fmt.money(total);
    }
}
