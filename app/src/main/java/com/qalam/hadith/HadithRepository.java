package com.qalam.hadith;

import android.content.Context;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** قائمة الأحاديث الاثنين والأربعين، وكل حديث له ملف صوت res/raw/sNNN.mp3 */
public final class HadithRepository {

    private static final String[] TITLES = {
        "إنما الأعمال بالنيات",
        "حديث جبريل",
        "بُني الإسلام على خمس",
        "خلق الإنسان في بطن أمه",
        "من أحدث في أمرنا",
        "الحلال بيّن والحرام بيّن",
        "الدين النصيحة",
        "أُمرت أن أقاتل الناس",
        "ما نهيتكم عنه فاجتنبوه",
        "إن الله طيب",
        "دع ما يريبك",
        "من حسن إسلام المرء",
        "لا يؤمن أحدكم",
        "لا يحل دم امرئ مسلم",
        "من كان يؤمن بالله واليوم الآخر",
        "لا تغضب",
        "إن الله كتب الإحسان",
        "اتق الله حيثما كنت",
        "احفظ الله يحفظك",
        "إذا لم تستحِ فاصنع ما شئت",
        "قل آمنت بالله ثم استقم",
        "أرأيت إذا صليت المكتوبات",
        "الطهور شطر الإيمان",
        "يا عبادي إني حرمت الظلم",
        "ذهب أهل الدثور بالأجور",
        "كل سلامى من الناس عليه صدقة",
        "البر حسن الخلق",
        "أوصيكم بتقوى الله",
        "ألا أدلك على أبواب الخير",
        "إن الله فرض فرائض",
        "ازهد في الدنيا",
        "لا ضرر ولا ضرار",
        "البينة على المدعي",
        "من رأى منكم منكرًا",
        "لا تحاسدوا",
        "من نفّس عن مؤمن كربة",
        "إن الله كتب الحسنات والسيئات",
        "من عادى لي وليًّا",
        "إن الله تجاوز عن أمتي",
        "كن في الدنيا كأنك غريب",
        "لا يؤمن أحدكم حتى يكون هواه تبعًا",
        "يا ابن آدم إنك ما دعوتني"
    };

    private static final String[] NARRATORS = {
        "عمر بن الخطاب",
        "عمر بن الخطاب",
        "عبد الله بن عمر",
        "ابن مسعود",
        "عائشة",
        "النعمان بن بشير",
        "تميم الداري",
        "عبد الله بن عمر",
        "أبو هريرة",
        "أبو هريرة",
        "الحسن بن علي",
        "أبو هريرة",
        "أنس بن مالك",
        "ابن مسعود",
        "أبو هريرة",
        "أبو هريرة",
        "شداد بن أوس",
        "أبو ذر ومعاذ بن جبل",
        "ابن عباس",
        "أبو مسعود البدري",
        "سفيان بن عبد الله",
        "جابر بن عبد الله",
        "أبو مالك الأشعري",
        "أبو ذر الغفاري",
        "أبو ذر الغفاري",
        "أبو هريرة",
        "النواس بن سمعان",
        "العرباض بن سارية",
        "معاذ بن جبل",
        "أبو ثعلبة الخشني",
        "سهل بن سعد",
        "أبو سعيد الخدري",
        "ابن عباس",
        "أبو سعيد الخدري",
        "أبو هريرة",
        "أبو هريرة",
        "ابن عباس",
        "أبو هريرة",
        "ابن عباس",
        "عبد الله بن عمر",
        "عبد الله بن عمرو بن العاص",
        "أنس بن مالك"
    };

    private HadithRepository() {}

    public static List<Hadith> load(Context context) {
        List<Hadith> list = new ArrayList<>();
        Map<Integer, String> texts = loadTexts(context);
        for (int i = 0; i < TITLES.length; i++) {
            int number = i + 1;
            String name = String.format(Locale.US, "s%03d", number);
            int res = context.getResources().getIdentifier(name, "raw", context.getPackageName());
            list.add(new Hadith(number, TITLES[i], NARRATORS[i], res, texts.get(number)));
        }
        return list;
    }

    /** يقرأ نصوص الأحاديث المشكّلة من assets/hadith_texts.txt (سطر لكل حديث: رقم ثم Tab ثم النص). */
    private static Map<Integer, String> loadTexts(Context context) {
        Map<Integer, String> map = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(context.getAssets().open("hadith_texts.txt"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                try {
                    map.put(Integer.parseInt(line.substring(0, tab).trim()), line.substring(tab + 1).trim());
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (IOException ignored) {
        }
        return map;
    }
}
