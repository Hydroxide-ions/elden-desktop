package com.elden.desktop;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.view.View;
import android.widget.ImageView;

import java.io.InputStream;

/**
 * Semi-transparent panels (no blur). Every panel is a flat rounded rect of translucent white,
 * so the wallpaper stays at full brightness and only gets veiled a little.
 */
final class Glass {

    interface Listener {
        void onGlassReady();
    }

    private Glass() {
    }

    static Bitmap blurredBitmap() {
        return null;
    }

    static boolean hasBlur() {
        return false;
    }

    static void prepare(Context c) {
        // nothing to prepare any more
    }

    static void whenReady(Listener l) {
        if (l != null) l.onGlassReady();
    }

    /** Rounded translucent rect. `tint` already carries the design alpha. */
    /** Only the top corners are rounded (full-bleed sheets). */
    static void applyTop(View v, int radiusDp, int tint) {
        GradientDrawable d = new GradientDrawable();
        float r = v.getResources().getDisplayMetrics().density * radiusDp;
        d.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        d.setColor(tint);
        v.setBackground(d);
    }

    static void apply(View v, int radiusDp, int tint) {
        if (v == null) return;
        float r = Ui.dp(v.getContext(), radiusDp);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(r);
        g.setColor(tint);
        v.setBackground(g);
    }

    /** Paint the wallpaper onto a view (used by the secondary pages). */
    static void background(View v, boolean dark) {
        try {
            int idx = Prefs.wallIndex(v.getContext());
            int rid = (idx >= 0 && idx < Walls.count())
                    ? Walls.res(idx, dark)
                    : (dark ? R.drawable.wallpaper_dark : R.drawable.wallpaper);
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeResource(
                    v.getResources(), rid);
            android.graphics.drawable.BitmapDrawable d =
                    new android.graphics.drawable.BitmapDrawable(v.getResources(), bmp);
            d.setGravity(android.view.Gravity.FILL);
            v.setBackground(d);
        } catch (Throwable ignored) {
        }
    }

    static Drawable shape(Context c, int radiusDp, int tint) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(Ui.dp(c, radiusDp));
        g.setColor(tint);
        return g;
    }

    /** Wallpaper: sharp, native one never dimmed; imported one dimmed only in dark mode. */
    static final class Wall {
        private Wall() {
        }

        static void applyTo(ImageView iv, boolean dark, String uri) {
            if (iv == null) return;
            Context c = iv.getContext();
            if (uri != null && uri.length() > 0) {
                Bitmap b = decode(c, uri);
                if (b != null) {
                    iv.setImageBitmap(b);
                    if (dark) iv.setColorFilter(dim(0.55f));
                    else iv.clearColorFilter();
                    return;
                }
            }
            iv.clearColorFilter();
            int idx = Prefs.wallIndex(c);
            if (idx >= 0 && idx < Walls.count()) {
                iv.setImageResource(Walls.res(idx, dark));
            } else {
                iv.setImageResource(dark ? R.drawable.wallpaper_dark : R.drawable.wallpaper);
            }
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        }

        private static android.graphics.ColorFilter dim(float k) {
            ColorMatrix m = new ColorMatrix();
            m.setScale(k, k, k * 1.02f, 1f);
            return new ColorMatrixColorFilter(m);
        }

        private static Bitmap decode(Context c, String uri) {
            try {
                InputStream in = c.getContentResolver().openInputStream(Uri.parse(uri));
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeStream(in, null, o);
                if (in != null) in.close();
                int s = 1;
                while (o.outWidth / s > 1440) s *= 2;
                BitmapFactory.Options o2 = new BitmapFactory.Options();
                o2.inSampleSize = s;
                in = c.getContentResolver().openInputStream(Uri.parse(uri));
                Bitmap b = BitmapFactory.decodeStream(in, null, o2);
                if (in != null) in.close();
                return b;
            } catch (Throwable t) {
                return null;
            }
        }
    }
}
