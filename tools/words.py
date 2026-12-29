"""Splits passage sentences into tappable words and looks their meanings up in tools/glossary_*.txt.

Japanese is segmented with SudachiPy and the small pieces are glued back into learner-sized
words (行き+まし+た -> 行きました, base form 行く). German is split on letters and the base form
comes from simplemma, with overrides in the glossary file.

Glossary file format, one entry per line ("#" starts a comment):
    word = meaning                  meaning for a base form (or a whole surface form)
    passage-id:word = meaning       meaning only inside one passage
    form > base                     German only: fix what the lemmatizer gets wrong
    passage-id:word ~ reading       Japanese only: fix a reading the tokenizer gets wrong
"""
import os
import re

HERE = os.path.dirname(os.path.abspath(__file__))
KANJI = re.compile(r"[\u4e00-\u9fff々]")


def kata_to_hira(s):
    return "".join(chr(ord(c) - 0x60) if "\u30a1" <= c <= "\u30f6" else c for c in s)


def load_glossary(lang):
    meanings, overrides, readings = {}, {}, {}
    path = os.path.join(HERE, f"glossary_{lang}.txt")
    with open(path, encoding="utf-8") as f:
        for n, line in enumerate(f, 1):
            line = line.split("#", 1)[0].strip()
            if not line:
                continue
            if " = " in line:
                k, v = line.split(" = ", 1)
                meanings[k.strip()] = v.strip()
            elif " ~ " in line:
                k, v = line.split(" ~ ", 1)
                readings[k.strip()] = v.strip()
            elif " > " in line:
                k, v = line.split(" > ", 1)
                overrides[k.strip()] = v.strip()
            else:
                raise ValueError(f"{path}:{n}: can't read line: {line}")
    return meanings, overrides, readings


# ---------------------------------------------------------------- Japanese

_ja_tok = None


def _ja():
    global _ja_tok
    if _ja_tok is None:
        from sudachipy import dictionary
        _ja_tok = dictionary.Dictionary().create()
    return _ja_tok


def _ja_morphs(text):
    from sudachipy import tokenizer
    return _ja().tokenize(text, tokenizer.Tokenizer.SplitMode.C)


def ja_reading(text):
    return kata_to_hira("".join(m.reading_form() for m in _ja_morphs(text)))


AUX_AFTER_TE = {"いる", "居る", "しまう", "仕舞う", "おく", "置く", "みる", "見る", "くる", "来る",
                "いく", "行く", "ある", "有る", "もらう", "貰う", "くれる", "呉れる", "あげる", "上げる",
                "ない", "無い", "ほしい", "欲しい", "いただく", "頂く", "ください", "下さる"}
SURU = {"する", "為る", "できる", "出来る"}


# Endings split off a spaced beginner chunk: copula forms first, then particles.
TAILS = ["ではありません", "じゃありません", "でした", "です", "には", "では", "から", "まで", "より",
         "は", "が", "を", "に", "で", "と", "の", "へ", "も", "や", "か", "ね", "よ"]
KEEP_WHOLE = {"とても", "でも", "いつも", "なにも", "どこも", "だれも", "まだ", "もう", "それから",
              "そして", "だから", "ちょっと", "いっしょに", "ときどき", "よく", "すこし", "たくさん",
              "あまり", "ぜんぶ", "みんな", "いま", "なにか", "どこか", "これから"}


def segment_ja(text):
    """Kana-only beginner sentences are written with spaces between words, so those keep the
    author's word breaks. Everything else goes through the tokenizer."""
    if " " in text:
        out = []
        for piece in re.split(r"([ 、。！？「」・]+)", text):
            if not piece:
                continue
            if re.fullmatch(r"[ 、。！？「」・]+", piece):
                out.append({"surface": piece, "kind": "punct"})
                continue
            core, tail = piece, ""
            if piece not in KEEP_WHOLE:
                for suf in TAILS:
                    if piece.endswith(suf) and len(piece) > len(suf):
                        core, tail = piece[:-len(suf)], suf
                        break
            parts = [p for p in _segment_ja(core) if p["kind"] == "word"]
            if len(parts) == 1:
                out.append(parts[0])
            else:
                out.append({"surface": core, "base": core, "kind": "word", "reading": ja_reading(core)})
            if tail:
                out.append({"surface": tail, "base": tail, "kind": "word", "reading": tail})
        return out
    return _segment_ja(text)


def _segment_ja(text):
    """Returns a list of groups: dict(surface, base, kind) where kind is 'word' or 'punct'."""
    groups = []
    for m in _ja_morphs(text):
        pos = m.part_of_speech()
        surf, lemma = m.surface(), m.dictionary_form()
        p0, p1 = pos[0], pos[1]
        g = groups[-1] if groups else None
        last = g["morphs"][-1] if g else None
        lp = last.part_of_speech() if last else None

        if p0 in ("補助記号", "空白") or not surf.strip():
            groups.append({"morphs": [m], "kind": "punct"})
            continue

        attach = False
        if g and g["kind"] == "word":
            if lp[0] == "接頭辞":
                attach = True
            elif p0 == "接尾辞":
                attach = True
            elif p0 == "動詞" and lemma in ("過ぎる", "すぎる") and lp[0] in ("動詞", "形容詞"):
                attach = True
            elif p0 == "助動詞" and surf == "で" and last.surface() == "の" and len(g["morphs"]) == 1:
                g["base"] = "ので"
                attach = True
            elif p0 == "助動詞" and lp[0] in ("動詞", "形容詞", "助動詞"):
                attach = True
            elif p0 == "助詞" and p1 == "接続助詞" and surf in ("て", "で") and lp[0] in ("動詞", "形容詞", "助動詞"):
                attach = True
            elif p0 in ("動詞", "形容詞") and lemma in AUX_AFTER_TE and last.surface() in ("て", "で") \
                    and lp[1] == "接続助詞":
                attach = True
            elif p0 == "動詞" and lemma in SURU and lp[0] == "名詞" and "サ変可能" in lp[2]:
                attach = True
            elif p0 == "名詞" and ("助数詞" in pos[3] or p1 == "数詞") and lp[1] == "数詞":
                attach = True
        if attach:
            g["morphs"].append(m)
        else:
            groups.append({"morphs": [m], "kind": "word"})

    out = []
    for g in groups:
        ms = g["morphs"]
        surface = "".join(x.surface() for x in ms)
        if g["kind"] == "punct":
            out.append({"surface": surface, "kind": "punct"})
            continue
        head = ms[0]
        if "base" in g:
            base = g["base"]
        elif head.part_of_speech()[0] == "接頭辞" and len(ms) > 1:
            base = head.surface() + ms[1].dictionary_form()
        elif len(ms) > 1 and ms[1].dictionary_form() in SURU and ms[1].part_of_speech()[0] == "動詞":
            base = head.surface() + "する"
        elif head.part_of_speech()[1] == "数詞":
            base = surface
        else:
            base = head.dictionary_form()
            if base == "為る":
                base = "する"
        out.append({"surface": surface, "base": base, "kind": "word",
                    "pref_base": head.part_of_speech()[0] == "助動詞",
                    "reading": kata_to_hira("".join(x.reading_form() for x in ms))})
    return out


# ---------------------------------------------------------------- German

DE_WORD = re.compile(r"[A-Za-zÄÖÜäöüß]+(?:-[A-Za-zÄÖÜäöüß]+)*")


def segment_de(text, overrides):
    import simplemma
    out, pos = [], 0
    for m in DE_WORD.finditer(text):
        if m.start() > pos:
            out.append({"surface": text[pos:m.start()], "kind": "punct"})
        w = m.group(0)
        base = overrides.get(w) or overrides.get(w.lower()) or simplemma.lemmatize(w, lang="de")
        out.append({"surface": w, "base": base, "kind": "word"})
        pos = m.end()
    if pos < len(text):
        out.append({"surface": text[pos:], "kind": "punct"})
    return out


def meaning_for(meanings, pid, token, lang):
    """Looks up the most specific entry: passage override, then surface, then base form."""
    surf, base = token["surface"], token["base"]
    keys = [f"{pid}:{surf}", f"{pid}:{base}", surf, base]
    if token.get("pref_base"):
        keys = [f"{pid}:{base}", f"{pid}:{surf}", base, surf]
    if lang == "de":
        keys += [surf.lower(), base.lower(), base.capitalize(), surf.capitalize()]
    for k in keys:
        if k in meanings:
            return k, meanings[k]
    return None, None
