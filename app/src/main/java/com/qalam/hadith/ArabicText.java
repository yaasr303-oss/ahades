package com.qalam.hadith;

/** تطبيع النص العربي للبحث: إزالة التشكيل وتوحيد الهمزات والأرقام. */
public final class ArabicText {

    private ArabicText() {}

    public static String normalize(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= '\u064B' && c <= '\u065F') || c == '\u0670' || c == '\u0640') continue;
            if (c == '\u0623' || c == '\u0625' || c == '\u0622' || c == '\u0671') c = '\u0627';
            else if (c == '\u0649') c = '\u064A';
            else if (c == '\u0629') c = '\u0647';
            else if (c >= '\u0660' && c <= '\u0669') c = (char) ('0' + (c - '\u0660'));
            else if (c >= '\u06F0' && c <= '\u06F9') c = (char) ('0' + (c - '\u06F0'));
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString().trim();
    }

    public static boolean isNumber(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) return false;
        }
        return true;
    }
}
