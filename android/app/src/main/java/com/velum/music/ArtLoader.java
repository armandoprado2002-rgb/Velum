package com.velum.music;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;

/** Carátula para la notificación: usa la caché de la app y, si no está, la lee del archivo o de la carpeta. */
final class ArtLoader {
    private ArtLoader() { }

    static Bitmap load(Context ctx, String uri, String cover, int size) {
        if (uri != null && !uri.isEmpty()) {
            Bitmap b = fromCache(ctx, cacheBase(uri), new int[]{720, 640, 240});
            if (b != null) return b;
            b = embedded(ctx, Uri.parse(uri), size);
            if (b != null) return b;
        }
        if (cover != null && !cover.isEmpty()) {
            Bitmap b = fromCache(ctx, "img_" + Integer.toHexString(cover.hashCode()) + "_" + cover.length(), new int[]{720, 240});
            if (b != null) return b;
            try (InputStream in = ctx.getContentResolver().openInputStream(Uri.parse(cover))) {
                if (in != null) return decodeScaled(readAll(in, 20 * 1024 * 1024), size);
            } catch (Exception ignored) { }
        }
        return null;
    }

    // Mismo nombre que usa MainActivity para guardar las carátulas reducidas
    static String cacheBase(String uri) {
        return Integer.toHexString(uri.hashCode()) + "_" + uri.length() + "_v2";
    }

    private static Bitmap fromCache(Context ctx, String base, int[] sizes) {
        File dir = new File(ctx.getCacheDir(), "art");
        for (int s : sizes) {
            File f = new File(dir, base + "_" + s + ".jpg");
            if (f.exists()) {
                Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (b != null) return b;
            }
        }
        return null;
    }

    private static Bitmap embedded(Context ctx, Uri uri, int size) {
        byte[] pic = null;
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(ctx, uri);
            pic = r.getEmbeddedPicture();
        } catch (Exception ignored) {
        } finally {
            try { r.release(); } catch (Exception ignored) { }
        }
        Bitmap b = pic == null ? null : decodeScaled(pic, size);
        if (b != null) return b;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            byte[] id3 = in == null ? null : Id3Art.read(in);
            return id3 == null ? null : decodeScaled(id3, size);
        } catch (Exception e) {
            return null;
        }
    }

    static byte[] readAll(InputStream in, int max) throws java.io.IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n, total = 0;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > max) throw new java.io.IOException("demasiado grande");
            bo.write(buf, 0, n);
        }
        return bo.toByteArray();
    }

    static Bitmap decodeScaled(byte[] data, int max) {
        if (data == null || data.length == 0) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (o.outWidth <= 0 || o.outHeight <= 0) return null;
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= max) sample *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (b == null) return null;
        int big = Math.max(b.getWidth(), b.getHeight());
        if (big <= max) return b;
        float k = (float) max / big;
        Bitmap s = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * k), Math.round(b.getHeight() * k), true);
        if (s != b) b.recycle();
        return s;
    }
}
