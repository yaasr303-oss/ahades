package com.qalam.hadith;

/** نموذج بيانات حديث واحد. */
public final class Hadith {
    public final int number;
    public final String title;
    public final String narrator;
    public final String text;
    public final int rawRes;
    public final String searchKey;

    public Hadith(int number, String title, String narrator, int rawRes, String text) {
        this.number = number;
        this.title = title;
        this.narrator = narrator;
        this.text = text == null ? "" : text;
        this.rawRes = rawRes;
        this.searchKey = ArabicText.normalize(number + " " + title + " " + narrator + " " + this.text);
    }
}
