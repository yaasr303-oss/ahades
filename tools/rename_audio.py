# يعيد تسمية ملفات الصوت داخل مجلد إلى s001.mp3 و s002.mp3 ... بترتيب الأسماء (ترتيب طبيعي للأرقام)
# الاستخدام:  python rename_audio.py  "مسار_المجلد"
import os, re, sys

folder = sys.argv[1] if len(sys.argv) > 1 else "."
files = [f for f in os.listdir(folder) if f.lower().endswith((".mp3", ".m4a", ".ogg", ".wav"))]
files.sort(key=lambda s: [int(t) if t.isdigit() else t for t in re.split(r"(\d+)", s)])
for i, f in enumerate(files, 1):
    ext = os.path.splitext(f)[1].lower()
    new = "s%03d%s" % (i, ext)
    os.rename(os.path.join(folder, f), os.path.join(folder, new))
    print(f, "->", new)
print("تم. انسخ الملفات إلى app/src/main/res/raw/")
