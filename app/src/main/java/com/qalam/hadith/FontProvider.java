package com.qalam.hadith;

import android.content.Context;
import android.graphics.Typeface;

/**
 * خط نصوص الأحاديث. يبحث عن الخط الفاخر في assets/fonts/hadith_font.ttf (مثل Amiri)،
 * وإن لم يوجد يستخدم خط النظام ذا الطابع النسخي (serif).
 */
public final class FontProvider {

    private static Typeface reading;

    private FontProvider() {}

    public static synchronized Typeface reading(Context context) {
        if (reading == null) {
            try {
                reading = Typeface.createFromAsset(context.getAssets(), "fonts/hadith_font.ttf");
            } catch (RuntimeException e) {
                reading = Typeface.create("serif", Typeface.NORMAL);
            }
        }
        return reading;
    }
}
