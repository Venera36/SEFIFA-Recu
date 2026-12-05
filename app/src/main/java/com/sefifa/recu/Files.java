package com.sefifa.recu;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/** Écriture des fichiers JPEG, partage, et sauvegarde dans la Galerie. */
public final class Files {
    private Files() {}

    public static final String GALLERY_FOLDER = "SEFIFA Reçus";

    public static String jpegName(Receipt r) {
        return "Recu_SEFIFA_" + r.number + (r.isDeleted() ? "_ANNULE" : "") + ".jpg";
    }

    /** Écrit le reçu en JPEG dans le dossier de partage. */
    public static File writeJpeg(Context c, Receipt r, Bitmap b) throws Exception {
        File f = new File(ShareProvider.dir(c), jpegName(r));
        try (FileOutputStream out = new FileOutputStream(f)) {
            b.compress(Bitmap.CompressFormat.JPEG, 95, out);
        }
        return f;
    }

    /** Ouvre le menu de partage Android (WhatsApp, e-mail, Bluetooth...). */
    public static void share(Activity a, File f, String mime, String title) {
        Uri uri = ShareProvider.uriFor(f);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(mime);
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.putExtra(Intent.EXTRA_SUBJECT, title);
        send.setClipData(ClipData.newRawUri(title, uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            a.startActivity(Intent.createChooser(send, title));
        } catch (Exception e) {
            Toast.makeText(a, "Aucune application disponible pour partager.", Toast.LENGTH_LONG).show();
        }
    }

    /** Besoin d'une permission pour la Galerie ? (Android 9 et plus ancien seulement) */
    public static boolean galleryNeedsPermission(Context c) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                && c.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    /** Enregistre le reçu dans la Galerie (dossier Images/SEFIFA Reçus). */
    public static boolean saveToGallery(Context c, Receipt r, Bitmap b) {
        String name = jpegName(r);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentResolver cr = c.getContentResolver();
                Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                // Ne pas créer de doublon si déjà enregistré
                try (android.database.Cursor cur = cr.query(collection,
                        new String[]{MediaStore.Images.Media._ID},
                        MediaStore.Images.Media.DISPLAY_NAME + " = ? AND "
                                + MediaStore.Images.Media.RELATIVE_PATH + " LIKE ?",
                        new String[]{name, "%" + GALLERY_FOLDER + "%"}, null)) {
                    if (cur != null && cur.moveToFirst()) return true;
                } catch (Exception ignored) {
                }
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                v.put(MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/" + GALLERY_FOLDER);
                v.put(MediaStore.Images.Media.IS_PENDING, 1);
                Uri item = cr.insert(collection, v);
                if (item == null) return false;
                try (OutputStream out = cr.openOutputStream(item)) {
                    if (out == null) return false;
                    b.compress(Bitmap.CompressFormat.JPEG, 95, out);
                }
                v.clear();
                v.put(MediaStore.Images.Media.IS_PENDING, 0);
                cr.update(item, v, null, null);
                return true;
            } else {
                if (galleryNeedsPermission(c)) return false;
                File d = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_PICTURES), GALLERY_FOLDER);
                if (!d.exists() && !d.mkdirs()) return false;
                File f = new File(d, name);
                try (FileOutputStream out = new FileOutputStream(f)) {
                    b.compress(Bitmap.CompressFormat.JPEG, 95, out);
                }
                MediaScannerConnection.scanFile(c, new String[]{f.getAbsolutePath()},
                        new String[]{"image/jpeg"}, null);
                return true;
            }
        } catch (Exception e) {
            return false;
        }
    }
}
