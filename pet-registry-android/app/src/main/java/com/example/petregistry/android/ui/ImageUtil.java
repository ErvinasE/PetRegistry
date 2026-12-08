package com.example.petregistry.android.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import android.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Makes a phone picture small enough to upload: the server accepts JPEG or PNG up to 5 MB, and a camera
 * picture can be 10 MB or more. We shrink it so the long side is at most 1600 pixels and save it as JPEG.
 * (The work is done in the background thread of the caller, because decoding a big picture takes a moment.)
 */
public final class ImageUtil {

    private static final int MAX_SIDE = 1600;

    private ImageUtil() {
    }

    /** Reads the picture at "source", shrinks it, and writes a JPEG to "target". */
    public static void shrink(Context context, Uri source, File target) throws IOException {
        // 1st pass: only read the size
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = context.getContentResolver().openInputStream(source)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) {
            sample *= 2;
        }
        // 2nd pass: read the pixels, already smaller
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        Bitmap bitmap;
        try (InputStream in = context.getContentResolver().openInputStream(source)) {
            bitmap = BitmapFactory.decodeStream(in, null, options);
        }
        if (bitmap == null) {
            throw new IOException("Cannot read the picture");
        }
        bitmap = rotateIfNeeded(context, source, bitmap);
        try (FileOutputStream out = new FileOutputStream(target)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out);
        }
        bitmap.recycle();
    }

    /** Camera pictures are often stored sideways with a note (EXIF) "rotate me": apply the note. */
    private static Bitmap rotateIfNeeded(Context context, Uri source, Bitmap bitmap) {
        try (InputStream in = context.getContentResolver().openInputStream(source)) {
            if (in == null) {
                return bitmap;
            }
            int orientation = new ExifInterface(in).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            int degrees;
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    degrees = 90;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    degrees = 180;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    degrees = 270;
                    break;
                default:
                    return bitmap;
            }
            Matrix matrix = new Matrix();
            matrix.postRotate(degrees);
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        } catch (IOException | RuntimeException e) {
            return bitmap;
        }
    }
}
