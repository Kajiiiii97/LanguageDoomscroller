"""Validates the passages in tools/passages_*.py and writes app/src/main/assets/passages/*.json."""
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "app", "src", "main", "assets", "passages")
KANJI = re.compile(r"[\u4e00-\u9fff々]")
LEVELS = ["A1", "A2", "B1", "B2", "C1"]

sys.path.insert(0, HERE)
errors = []


def build(lang):
    mod = __import__(f"passages_{lang}")
    out, ids = [], set()
    for p in mod.PASSAGES:
        pid = p["id"]
        if pid in ids:
            errors.append(f"{pid}: duplicate id")
        ids.add(pid)
        if p["level"] not in LEVELS:
            errors.append(f"{pid}: bad level {p['level']}")
        sentences = []
        for s in p["sentences"]:
            text, en = s[0], s[1]
            reading = s[2] if len(s) > 2 else None
            if reading == text:
                reading = None
            if lang == "ja" and KANJI.search(text) and not reading:
                errors.append(f"{pid}: kanji without reading: {text}")
            if reading and KANJI.search(reading):
                errors.append(f"{pid}: reading still has kanji: {reading}")
            item = {"t": text, "e": en}
            if reading:
                item["r"] = reading
            sentences.append(item)
        questions = []
        for q, qe, opts in p["questions"]:
            if len(opts) != 4 or len(set(opts)) != 4:
                errors.append(f"{pid}: question needs 4 distinct options: {q}")
            questions.append({"q": q, "e": qe, "o": opts})
        out.append({
            "id": pid, "level": p["level"], "title": p["title"], "title_en": p["title_en"],
            "sentences": sentences, "questions": questions,
        })
    counts = {lv: sum(1 for p in out if p["level"] == lv) for lv in LEVELS}
    print(f"{lang}: {len(out)} passages, {sum(len(p['questions']) for p in out)} questions, {counts}")
    return out


os.makedirs(OUT, exist_ok=True)
data = {lang: build(lang) for lang in ("ja", "de")}
if errors:
    print("\n".join(errors))
    sys.exit(1)
for lang, items in data.items():
    with open(os.path.join(OUT, f"{lang}.json"), "w", encoding="utf-8") as f:
        json.dump(items, f, ensure_ascii=False, indent=1)
print("written to", os.path.normpath(OUT))
