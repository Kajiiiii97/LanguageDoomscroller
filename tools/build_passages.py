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
import words  # noqa: E402

errors = []
missing = {}


def align_readings(toks, reading):
    """The tokenizer sometimes picks a different reading than the passage (日本 as にっぽん,
    十分 as じゅうぶん). Where the sentence has a hand-written reading, take each word's
    reading from it, using the kana-only tokens between kanji words as anchors."""
    r = reading.replace(" ", "")
    pos, i = 0, 0
    while i < len(toks):
        t = toks[i]
        if not KANJI.search(t["surface"]):
            found = r.find(t["surface"], pos)
            if found == pos:
                pos += len(t["surface"])
            i += 1
            continue
        run = []
        while i < len(toks) and KANJI.search(toks[i]["surface"]):
            run.append(toks[i])
            i += 1
        guess = "".join(words.kata_to_hira(x["reading"]) for x in run)
        if r.startswith(guess, pos):
            pos += len(guess)
            continue
        if i < len(toks):
            min_len = sum(len(KANJI.findall(x["surface"])) for x in run)
            end = r.find(toks[i]["surface"], pos + min_len)
        else:
            end = len(r)
        if end < 0:
            continue
        span = r[pos:end]
        if len(run) == 1:
            run[0]["reading"] = span
        else:
            # keep the tokenizer's split where its readings line up, give the rest to the last word
            rest = span
            for x in run[:-1]:
                g = words.kata_to_hira(x["reading"])
                if rest.startswith(g):
                    rest = rest[len(g):]
                else:
                    break
            else:
                run[-1]["reading"] = rest
        pos = end


def tokenize(lang, pid, text, glossary, overrides, wordlist, index, reading=None, fixed_readings=None):
    """Turns a sentence into JSON tokens: plain strings for punctuation and spaces,
    [surface, word index] or [surface, word index, reading] for tappable words."""
    toks = words.segment_ja(text) if lang == "ja" else words.segment_de(text, overrides)
    if lang == "ja" and reading:
        align_readings(toks, reading)
    for t in toks:
        fix = (fixed_readings or {}).get(f"{pid}:{t['surface']}") or (fixed_readings or {}).get(t["surface"])
        if fix:
            t["reading"] = fix
            t["fixed"] = True
    if "".join(t["surface"] for t in toks) != text:
        errors.append(f"{pid}: word split lost text: {text}")
    out = []
    for t in toks:
        if t["kind"] != "word":
            out.append(t["surface"])
            continue
        key, meaning = words.meaning_for(glossary, pid, t, lang)
        if meaning is None:
            missing.setdefault(lang, set()).add(f"{t['base']}  ({t['surface']}, {pid})")
            out.append(t["surface"])
            continue
        key = key.split(":", 1)[1] if key.startswith(pid + ":") else key
        surf, base = t["surface"], t["base"]
        entry = {"m": meaning}
        shows_base = key.lower() == base.lower() and base.lower() != surf.lower()
        if lang == "de" and key.lower() != surf.lower() and key.lower() != base.lower():
            shows_base = True
            base = key
        if shows_base:
            entry["d"] = base
            if lang == "ja" and KANJI.search(base):
                entry["dr"] = words.ja_reading(base)
        sig = json.dumps(entry, ensure_ascii=False, sort_keys=True)
        if sig not in index:
            index[sig] = len(wordlist)
            wordlist.append(entry)
        tok = [surf, index[sig]]
        if lang == "ja" and KANJI.search(surf):
            tok.append(t["reading"] if t.get("fixed") else words.kata_to_hira(t["reading"]))
            if reading and tok[2] not in reading.replace(" ", ""):
                errors.append(f"{pid}: reading of {surf} ({tok[2]}) is not in the sentence reading")
        out.append(tok)
    return out


def build(lang):
    mod = __import__(f"passages_{lang}")
    glossary, overrides, fixed_readings = words.load_glossary(lang)
    out, ids = [], set()
    for p in mod.PASSAGES:
        pid = p["id"]
        if pid in ids:
            errors.append(f"{pid}: duplicate id")
        ids.add(pid)
        if p["level"] not in LEVELS:
            errors.append(f"{pid}: bad level {p['level']}")
        sentences, wordlist, index = [], [], {}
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
            item["k"] = tokenize(lang, pid, text, glossary, overrides, wordlist, index, reading, fixed_readings)
            sentences.append(item)
        questions = []
        for q, qe, opts in p["questions"]:
            if len(opts) != 4 or len(set(opts)) != 4:
                errors.append(f"{pid}: question needs 4 distinct options: {q}")
            questions.append({"q": q, "e": qe, "o": opts})
        out.append({
            "id": pid, "level": p["level"], "title": p["title"], "title_en": p["title_en"],
            "words": wordlist, "sentences": sentences, "questions": questions,
        })
    counts = {lv: sum(1 for p in out if p["level"] == lv) for lv in LEVELS}
    print(f"{lang}: {len(out)} passages, {sum(len(p['questions']) for p in out)} questions, {counts}")
    return out


os.makedirs(OUT, exist_ok=True)
data = {lang: build(lang) for lang in ("ja", "de")}
for lang, items in missing.items():
    errors.append(f"{lang}: {len(items)} words have no meaning in tools/glossary_{lang}.txt:")
    errors.extend("  " + w for w in sorted(items))
if errors:
    print("\n".join(errors))
    sys.exit(1)
for lang, items in data.items():
    with open(os.path.join(OUT, f"{lang}.json"), "w", encoding="utf-8") as f:
        json.dump(items, f, ensure_ascii=False, indent=1)
print("written to", os.path.normpath(OUT))
