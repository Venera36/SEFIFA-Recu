# SEFIFA Reçu

Application Android (en français) de reçus pour **SEFIFA – Sêhomi Fish Farm**.

## Fonctions

- Saisie du **nom du client**, de l'**article** (Tilapia par défaut, Crevettes, Poisson-chat), du **prix par kg**, de la **quantité en kg** et du **nombre de poissons** (Tilapia et Poisson-chat).
- Calcul automatique du **total** en CFA.
- Prix par défaut : Tilapia 2.500 CFA/kg ; Crevettes et Poisson-chat 0 CFA/kg. Le prix saisi est mémorisé pour chaque article.
- Chaque reçu validé est **enregistré automatiquement** (historique) et copié dans la Galerie (Images › SEFIFA Reçus).
- Reçu avec **SEFIFA** en gros, *Sêhomi Fish Farm* en dessous, et un **QR code** en bas.
- Partage du reçu en **JPEG** (WhatsApp, e-mail, Bluetooth…).
- Chaque rapport PDF commence par une synthèse : **nombre de reçus, nombre de clients, kg vendus, poissons vendus, montant total**.
- **Rapport du jour en photo (JPEG)** depuis l'écran principal (idéal pour WhatsApp) ; en PDF depuis l'historique.
- **Rapport mensuel en PDF** : totaux par article, **comparaison avec le mois précédent**, graphique des 6 derniers mois, détail par jour.
- **Rapport annuel en PDF** : totaux par article, comparaison avec l'année précédente, graphique par mois, détail par mois.
- Un reçu enregistré ne peut pas être modifié (message : contacter l'administrateur).
- Suppression : ouvrir le reçu › menu ⋮ › « Supprimer ce reçu… » › **motif obligatoire** › taper SUPPRIMER.
- Les reçus supprimés ne sont pas effacés : ils sont conservés dans « Reçus supprimés » (menu ⋮) avec la date et le motif, marqués ANNULÉ, et listés à part dans les rapports PDF. Ce registre ne peut pas être vidé ; chaque reçu supprimé ne peut être retiré définitivement qu'**un an** après sa suppression.

Android 7.0 ou plus récent. Aucune connexion Internet nécessaire.

## Obtenir l'APK signé (GitHub Actions)

1. Dans le dépôt GitHub : **Settings › Secrets and variables › Actions › New repository secret**, ajoutez :
   - `KEYSTORE_BASE64` – contenu du fichier `KEYSTORE_BASE64.txt`
   - `KEYSTORE_PASSWORD` – mot de passe du keystore
   - `KEY_ALIAS` – `sefifa`
   - `KEY_PASSWORD` – mot de passe de la clé (identique)
2. Envoyez le code sur la branche `main`. Le workflow **Construire l'APK signé** se lance tout seul.
3. L'APK signé apparaît dans **Releases** (`SEFIFA-Recu-v1.0.N.apk`) et dans l'onglet **Actions**.

Chaque construction augmente automatiquement le numéro de version : la nouvelle APK s'installe par-dessus l'ancienne sans perdre les reçus, **à condition d'utiliser toujours la même clé de signature**. Gardez le fichier `.jks` et son mot de passe en lieu sûr (hors du dépôt).

## Construire sur un PC (facultatif)

Android Studio, ou en ligne de commande avec un fichier `keystore.properties` à la racine (non publié) :

```
storeFile=sefifa-release.jks
storePassword=...
keyAlias=sefifa
keyPassword=...
```

puis `./gradlew assembleRelease`.

## Modifier les articles ou les prix par défaut

Fichier `app/src/main/java/com/sefifa/recu/Products.java`.
