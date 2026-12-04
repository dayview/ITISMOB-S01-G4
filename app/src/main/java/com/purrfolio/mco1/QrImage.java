package com.purrfolio.mco1;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.io.ByteArrayOutputStream;
import java.util.EnumMap;
import java.util.Map;

/** 8.1: draws a Pet ID QR, and the printable tag image that is shared or saved. */
public final class QrImage {
    private QrImage() {}

    /** A square black-on-white QR, {@code size} pixels wide. */
    public static Bitmap qr(String text, int size) throws WriterException {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        // M survives a scratched or slightly bent collar tag and still fits a few hundred characters.
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 2);
        BitMatrix matrix = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
        int width = matrix.getWidth(), height = matrix.getHeight();
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++)
                pixels[y * width + x] = matrix.get(x, y) ? Color.BLACK : Color.WHITE;
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888);
    }

    /** A printable tag: "PURRFOLIO PET ID", the pet's name, the QR and a short note underneath. */
    public static Bitmap tag(String petName, Bitmap qr) {
        int width = qr.getWidth() + 120, top = 170, bottom = 110;
        Bitmap out = Bitmap.createBitmap(width, top + qr.getHeight() + bottom, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(Color.WHITE);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(Color.rgb(128, 81, 168));
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(34);
        canvas.drawText(PetIdQr.HEADER, width / 2f, 64, paint);
        paint.setColor(Color.rgb(41, 33, 48));
        paint.setTextSize(58);
        String name = petName == null || petName.trim().isEmpty() ? "My pet" : petName.trim();
        canvas.drawText(fit(name, paint, width - 60), width / 2f, 138, paint);
        canvas.drawBitmap(qr, 60, top, null);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setTextSize(30);
        paint.setColor(Color.rgb(114, 100, 125));
        canvas.drawText("Scan with any phone camera", width / 2f, top + qr.getHeight() + 62, paint);
        return out;
    }

    public static byte[] png(Bitmap bitmap) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        return out.toByteArray();
    }

    private static String fit(String text, Paint paint, float maxWidth) {
        if (paint.measureText(text) <= maxWidth) return text;
        String cut = text;
        while (cut.length() > 1 && paint.measureText(cut + "…") > maxWidth) cut = cut.substring(0, cut.length() - 1);
        return cut.trim() + "…";
    }
}
