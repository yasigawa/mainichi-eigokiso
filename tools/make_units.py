"""tools/src/*.txt（手で書いた例文と解説）から、app/src/main/assets/units/uNN.json を作る。
使い方: python tools/make_units.py

書き方（1行に1つ、| で区切る）
# 番号 題名 / @ ひとこと / = 説明画面の題（次の行が本文、> が例文）
S段階 英文|訳|穴にする語:誤答,..|解説|noord か 別の正しい語順   → 穴うめ・意味(2方向)・並べかえ・聞き取り
K段階 元の文|指示|正解|誤答;..|訳|解説      書きかえ
M段階 まちがった文|正解|誤答;..|訳|解説     間違い探し
U段階 質問|正解|誤答;..|訳|解説             受け答え
W 語,語                                    つづり（意味は words.txt から）
L 語|訳|穴:誤答|聞き取りの誤答|解説（単元2） / X 英文|訳（単元3）
IDは「単元-種類-行の順番」。成績の目印なので、新しい行はそのなかまの最後に足し、途中の行を消したり入れかえたりしない。
"""
import json, re, random, sys, pathlib
ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/assets/units"
NAMES = "I I'm Ken Emi Tom Mike Brown Ms. Mr. Kyoto Nara Japan English Japanese Sunday Saturday Friday December May July Shiro TV".split()
FRONT = [r"every (?:day|week)", "yesterday", r"last \w+", "two days ago", "now", "after school", "before dinner",
         r"at (?:six|seven)", r"on \w+day", "in summer", "at home", "then", "here", "today"]

def words_ja():
    d = {}
    for l in (ROOT / "app/src/main/assets/words.txt").read_text("utf-8").splitlines():
        if "=" in l and l[0] not in "#[":
            e, j = l.split("=", 1); d[e] = j
    return d

def low(en):
    w = en.split(" ")
    if w[0] not in NAMES: w[0] = w[0][0].lower() + w[0][1:]
    return " ".join(w)

def cap(s): return s[0].upper() + s[1:]

def norm(en):
    s = en.lower().replace("’", "'")
    for a, b in [("can't", "can"), ("cannot", "can"), ("n't", " not"), ("i'm", "i am"), ("'re", " are"), ("it's", "it is")]: s = s.replace(a, b)
    return re.sub(r"[^a-z ]", "", s)

def similar(rnd, me, pool, key, n=3):
    """me と似ている順に、訳も英文も重ならない文を選ぶ"""
    mw = set(norm(me[0]).split())
    def score(p):
        w = set(norm(p[0]).split()); return len(mw & w) / len(mw | w) + 0.6 * len(set(me[1]) & set(p[1])) / len(set(me[1]) | set(p[1])) + rnd.random() * 0.08
    out, seen = [], {norm(me[0]), me[1]}
    for p in sorted(pool, key=score, reverse=True):
        if norm(p[0]) in seen or p[1] in seen: continue
        seen |= {norm(p[0]), p[1]}; out.append(p[key])
        if len(out) == n: return out
    raise SystemExit(f"似た文が足りない: {me}")

def orders(en, extra):
    """正しい語順をすべて返す。先頭は en そのもの（文頭も小文字、終わりのしるしなし）"""
    base = low(en[:-1]); out = [base]
    if en.endswith(".") and not re.match(r"(let's|don't|please|open|look|listen|wash|be) ", base):
        for f in FRONT:
            m = re.fullmatch(rf"(.*) ({f})", base)
            if m: out.append(f"{m[2]} {m[1]}"); break
    if base.startswith("please "): out.append(base[7:] + " please")
    m = re.match(r"(\w+) and (\w+) (.*)", base)
    if m: out.append(f"{m[2]} and {m[1]} {m[3]}")
    m = re.fullmatch(r"(his name) is (\w+)", base)
    if m: out.append(f"{m[2]} is {m[1]}")
    return out + ([extra] if extra else [])

def spell(word, ja, rnd):
    near = {"a": "eu", "e": "ia", "i": "ey", "o": "ua", "u": "ao", "c": "ks", "k": "c", "s": "zc", "l": "r", "r": "l", "b": "vd", "v": "b", "f": "h", "g": "j", "m": "n", "n": "m", "t": "d", "h": "f", "y": "i"}
    cand = sorted({x for ch in word.lower() for x in near.get(ch, "")} - set(word.lower())); rnd.shuffle(cand)
    return cand[:3 if len(word) > 5 else 2]

def build(block, ja):
    lines = block.strip("\n").split("\n"); no, title = lines[0][2:].split(" ", 1); no = int(no); u = f"u{no:02d}"
    rnd = random.Random(no); unit = dict(unit=no, title=title, sub="", pages=[], questions=[]); qs = unit["questions"]
    def add(kind, i, type_, step, question, jp, answer, wrong, sentence, expl, **kw):
        qs.append(dict(id=f"{u}-{kind}-{i}", unit=no, type=type_, step=int(step), question=question, ja=jp,
                       answer=answer if isinstance(answer, list) else [answer], wrong=wrong, sentence=sentence, explanation=expl, **kw))
    rec = {k: [] for k in "SKMULX"}; spells = []
    for l in lines[1:]:
        if l[0] == "@": unit["sub"] = l[2:]
        elif l[0] == "=": unit["pages"].append(dict(title=l[2:], body="", examples=[]))
        elif l[0] == ">": e, j = l[2:].split("|"); unit["pages"][-1]["examples"].append(dict(en=e, ja=j))
        elif l.startswith("W "): spells = l[2:].split(",")
        elif re.match(r"[SKMU][123] ", l): rec[l[0]].append([l[1]] + l[3:].split("|"))
        elif re.match(r"[LX] ", l): rec[l[0]].append(["1"] + l[2:].split("|"))
        else: unit["pages"][-1]["body"] += l
    pool = [(r[1], r[2]) for r in rec["S"]] + [(r[3], r[5]) for r in rec["K"]] + [(r[2], r[4]) for r in rec["M"]]
    for n, r in enumerate(rec["S"], 1):
        step, en, jp, cl, ex = r[:5]; opt = r[5] if len(r) > 5 else ""; i = f"{n:02d}"
        t, w = cl.split(":"); w = w.split(",")
        blank, c = re.subn(rf"(?<![\w']){re.escape(t)}(?![\w'])", "(　　)", en, count=1)
        if not c: raise SystemExit(f"穴の語がない: {en} / {t}")
        add("ana", i, "ANA", step, blank, jp, t, w, en, ex)
        add("imi", i, "IMI", step, en, en and jp, jp, similar(rnd, (en, jp), pool, 1), en, ex)
        add("eig", i, "IMI", step, jp, jp, en, similar(rnd, (en, jp), pool, 0), en, ex)
        k = n % 2; add("kik", i, "KIK", step, "", jp, (jp, en)[k], similar(rnd, (en, jp), pool, 1 - k), en, ex)
        if opt != "noord":
            os = orders(en, opt); cards = os[0].split(" ")
            dummy = next((low(x) if en.startswith(t) else x for x in w if " " not in x), None) if step == "3" else None
            if dummy and dummy not in cards: cards = cards + [dummy]
            add("ord", i, "ORD", step, jp, jp, os, [], en, ex, cards=cards)
    for n, (step, src, how, a, w, jp, ex) in enumerate(rec["K"], 1): add("kak", f"{n:02d}", "KAK", step, f"{src}\n→ {how}", jp, a, w.split(";"), a, ex)
    for n, (step, bad, a, w, jp, ex) in enumerate(rec["M"], 1): add("mac", f"{n:02d}", "MAC", step, bad, jp, a, w.split(";"), a, ex)
    for n, (step, q, a, w, jp, ex) in enumerate(rec["U"], 1): add("uke", f"{n:02d}", "UKE", step, q, jp, a, w.split(";"), f"{q} {a}", ex)
    for _, w, jp, cl, others, ex in rec["L"]:
        t, wr = cl.split(":"); add("ana", w, "ANA", 1, w.replace(t, "(　　)", 1), jp, t, wr.split(","), w, ex)
        add("kik", w, "KIK", 1, "", jp, w, others.split(","), w, ex)
    if no == 3: writing(rec["X"], add)
    if no == 1: letters(rnd, add)
    for w in spells: add("tsu", w, "TSU", 1 if len(w) <= 4 else 2 if len(w) <= 6 else 3, ja[w], ja[w], w, [], w, f"{w} は {'-'.join(w)} とつづります。", extra=spell(w, ja[w], rnd))
    return unit

def writing(rows, add):
    """わざとまちがえた文を作り、正しい書き方と、まちがいの理由を選ばせる"""
    why = dict(head="文の最初が小文字になっている", end="文の終わりのしるしがない", gap="単語の間があいていない", name="名前・国・曜日・I などが小文字になっている")
    ex = dict(head="文の最初の文字は大文字で書きます。", end="ふつうの文の終わりには「.」、たずねる文の終わりには「?」をつけます。",
              gap="単語と単語の間は、小文字1つ分くらいあけます。", name="I や、人の名前、国の名前、曜日、教科の English などは、いつも大文字で始めます。")
    for n, (_, en, jp) in enumerate(rows, 1):
        w = en[:-1].split(" "); bad = {}
        if w[0] not in NAMES: bad["head"] = low(en)
        bad["end"] = en[:-1]
        bad["gap"] = w[0] + " " + w[1] + "".join(w[2:]) + en[-1]
        k = next((i for i in range(len(w) - 1, 0, -1) if w[i] in NAMES), None)
        if k: bad["name"] = " ".join(w[:k] + [w[k].lower()] + w[k + 1:]) + en[-1]
        wrong = list(bad.values())
        if len(wrong) < 3: wrong.append(low(en).replace("I ", "i ", 1) if w[0] == "I" else en.upper())
        kinds = list(bad); main = kinds[n % len(kinds)]
        add("kak", f"{n:02d}", "KAK", 2, jp, jp, en, wrong[:3], en, ex[main], hint="正しい書き方はどれ？")
        for j, kd in enumerate((main, kinds[(n + 1) % len(kinds)])):
            add("mac", f"{n:02d}{'ab'[j]}", "MAC", 1, bad[kd], jp, why[kd], [v for k2, v in why.items() if k2 != kd], en, ex[kd], hint="どこがまちがっている？")
        add("ord", f"{n:02d}", "ORD", 2, jp, jp, orders(en, ""), [], en, "文の最初の文字は、書くときは大文字にします。", cards=low(en[:-1]).split(" "))

def letters(rnd, add):
    abc = "abcdefghijklmnopqrstuvwxyz"
    look = dict(a="oec", b="dpq", c="eoa", d="bpq", e="cao", f="tjl", g="qyj", h="nbk", i="jlt", j="igy", k="hxt", l="itf", m="nwu", n="mhu", o="ace",
                p="qbd", q="pgd", r="nvt", s="zce", t="fli", u="nvw", v="uwy", w="vmu", x="kyz", y="vgj", z="sxn")
    sound = ["bcdegptvz", "ahjk", "mn", "iy", "quw", "fslx", "o", "r"]
    for i, c in enumerate(abc):
        C, s = c.upper(), f"{c.upper()} {c}"
        note = {"b": "b の丸は、ぼうの右です。", "d": "d の丸は、ぼうの左です。", "p": "p は、ぼうが下にのびて、丸が右です。", "q": "q は、ぼうが下にのびて、丸が左です。"}.get(c, "")
        ex = f"{C} の小文字は {c} です。" + note
        add("kom", c, "IMI", 1, C, s, c, list(look[c]), s, ex, hint="小文字はどれ？", say=C)
        add("oom", c, "IMI", 1, c, s, C, list(look[c].upper()), s, ex, hint="大文字はどれ？", say=C)
        far = [x for x in abc if not any(c in g and x in g for g in sound)]
        add("kik", c, "KIK", 2, "", s, s, [f"{x.upper()} {x}" for x in rnd.sample(far, 3)], s, ex, say=C)
        if 1 < i < 25:
            add("ana", c, "ANA", 3, f"{abc[i-2]}　{abc[i-1]}　(　　)　{abc[i+1]}", s, c, [x for x in look[c] if x not in abc[i-2:i+2]][:3] , s, f"{abc[i-2]}、{abc[i-1]}、{c}、{abc[i+1]} の順番です。", hint="アルファベット順に入るのは？", say=C)

def main():
    ja = words_ja(); ja.setdefault("know", "知っている"); OUT.mkdir(parents=True, exist_ok=True); total = {}
    for f in ("a.txt", "b.txt"):
        for b in re.split(r"\n(?=# )", (ROOT / "tools/src" / f).read_text("utf-8").strip()):
            u = build(b, ja); total[u["unit"]] = u
            (OUT / f"u{u['unit']:02d}.json").write_text("{\n" + ",\n".join(
                [json.dumps(k) + ":" + json.dumps(u[k], ensure_ascii=False) for k in ("unit", "title", "sub")]
                + [json.dumps(k) + ":[\n" + ",\n".join(json.dumps(x, ensure_ascii=False) for x in u[k]) + "\n]" for k in ("pages", "questions")]) + "\n}\n", "utf-8")
    types = "ANA IMI ORD KAK MAC UKE KIK TSU".split(); print("単元", *types, "計", sep="\t")
    for n, u in sorted(total.items()):
        c = [sum(q["type"] == t for q in u["questions"]) for t in types]; print(n, *c, sum(c), sep="\t")
main()
