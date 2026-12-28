#!/usr/bin/env python3
"""Quick pre-flight static pack leak & duplicate checker (mirrors GuessabilityAuditor heuristics).

Usage:
    python scripts/check_static_pack.py app/src/main/assets/packs/pack_twk_nasionalisme_v2.json
"""
import json
import math
import re
import sys
from pathlib import Path

CONNECTORS = {"dan", "serta", "sambil", "lalu"}
ABSOLUTES = [
    "selalu", "tidak pernah", "semua", "seluruh", "pasti", "hanya", "mutlak",
    "sama sekali", "tanpa kecuali", "tidak ada", "selamanya",
]
NEGATIVE_VERBS = [
    "menolak", "mengabaikan", "membiarkan", "menunda", "menghindari", "membantah",
    "menyalahkan", "tidak mau", "melarang", "memarahi", "menyerahkan sepenuhnya",
    "memutuskan sendiri", "menyebarkan", "membocorkan", "menerima uang", "menerima hadiah",
    "tidak peduli", "menuntut", "memaksa",
]
TKP_KW = ["koordinasi", "lapor", "atasan", "inisiatif", "segera"]
WORD_SPLIT = re.compile(r"[^a-z0-9]+")


def norm(s: str) -> str:
    return WORD_SPLIT.sub(" ", s.lower()).strip()


def trigrams(s: str) -> set[str]:
    n = norm(s)
    if len(n) < 3:
        return set()
    return {n[i:i + 3] for i in range(len(n) - 2)}


def jaccard(a: set[str], b: set[str]) -> float:
    if not a or not b:
        return 0.0
    return len(a & b) / len(a | b)


def count_words(text: str, vocab: set[str]) -> int:
    return sum(1 for tok in norm(text).split() if tok in vocab)


def count_phrases(text: str, phrases: list[str]) -> int:
    nt = f" {norm(text)} "
    return sum(1 for p in phrases if f" {p} " in nt or (" " in p and p in nt))


def score_metric(qs, is_tkp, fn):
    total = 0.0
    for q in qs:
        opts = q["options"]
        vals = [(o, fn(q, o)) for o in opts]
        mx = max(v for _, v in vals)
        tied = [o for o, v in vals if abs(v - mx) < 1e-9]
        if is_tkp:
            total += sum(o["score"] for o in tied) / len(tied)
        else:
            top = max(o["score"] for o in opts)
            total += sum(1 for o in tied if o["score"] == top) / len(tied)
    return total / len(qs) if qs else 0.0


def audit_questions(qs, label):
    if not qs:
        return True
    is_tkp = all(q["category"] == "TKP" for q in qs)
    is_four_opt = all(len(q["options"]) <= 4 for q in qs)
    lim = 3.30 if is_tkp else (0.35 if is_four_opt else 0.30)
    metrics = {
        "LONGEST": score_metric(qs, is_tkp, lambda q, o: len(o["text"].strip())),
        "SHORTEST": score_metric(qs, is_tkp, lambda q, o: -len(o["text"].strip())),
        "MOST_CONN": score_metric(qs, is_tkp, lambda q, o: count_words(o["text"], CONNECTORS)),
        "AVOID_ABS": score_metric(qs, is_tkp, lambda q, o: -count_phrases(o["text"], ABSOLUTES)),
        "AVOID_NEG": score_metric(qs, is_tkp, lambda q, o: -count_phrases(o["text"], NEGATIVE_VERBS)),
        "SIM_STEM": score_metric(qs, is_tkp, lambda q, o: jaccard(trigrams(q["stem"]), trigrams(o["text"]))),
        "ELIM_LONG": score_metric(
            qs, is_tkp,
            lambda q, o: (
                (10000.0 if (
                    count_phrases(o["text"], ABSOLUTES) == 0
                    and count_phrases(o["text"], NEGATIVE_VERBS) == 0
                    and any(count_phrases(x["text"], ABSOLUTES) == 0 and count_phrases(x["text"], NEGATIVE_VERBS) == 0 for x in q["options"])
                ) else 0.0) + len(o["text"].strip())
            ),
        ),
    }
    if is_tkp:
        metrics["TKP_KW"] = score_metric(qs, is_tkp, lambda q, o: count_phrases(o["text"], TKP_KW))
    bad = {k: round(v, 3) for k, v in metrics.items() if v > lim + 1e-9}
    clf_ok = True
    clf_str = ""
    if len(qs) >= 10:
        clf_lim = 3.60 if is_tkp else 0.35
        clf_val = eval_nb_cv(qs, is_tkp, folds=5)
        clf_ok = clf_val <= clf_lim + 1e-9
        clf_str = f" clf={clf_val:.3f}(<={clf_lim:.2f})"
        if not clf_ok:
            bad["NB_CLF"] = round(clf_val, 3)
    status = "PASS" if (not bad and clf_ok) else f"FAIL {bad}"
    print(f"  {label} (n={len(qs)}, lim={lim}){clf_str}: {status}")
    return not bad and clf_ok


def nb_features(text: str) -> list[str]:
    words = [w for w in norm(text).split() if len(w) >= 2]
    feats = list(words)
    feats.append(f"__len_{len(text.strip()) // 15}")
    for i in range(len(words) - 1):
        feats.append(f"{words[i]}_{words[i + 1]}")
    return feats


def eval_nb_cv(qs, is_tkp: bool, folds: int = 5) -> float:
    total = 0.0
    count = 0
    for fold in range(folds):
        train = [q for i, q in enumerate(qs) if i % folds != fold]
        test = [q for i, q in enumerate(qs) if i % folds == fold]
        pos, neg = {}, {}
        pos_tot, neg_tot = 0, 0
        vocab = set()
        for q in train:
            top = max(o["score"] for o in q["options"])
            for o in q["options"]:
                if is_tkp:
                    w = {5: 2, 4: 1, 1: 2, 2: 1}.get(o["score"], 0)
                    is_pos = o["score"] >= 4
                else:
                    w = 1
                    is_pos = o["score"] >= top and o["score"] > 0
                if w == 0:
                    continue
                for tok in nb_features(o["text"]):
                    vocab.add(tok)
                    if is_pos:
                        pos[tok] = pos.get(tok, 0) + w
                        pos_tot += w
                    else:
                        neg[tok] = neg.get(tok, 0) + w
                        neg_tot += w
        v = max(len(vocab), 1)
        p_den, n_den = pos_tot + v, neg_tot + v
        for q in test:
            top = max(o["score"] for o in q["options"])
            best_o = max(
                q["options"],
                key=lambda o: sum(math.log(((pos.get(t, 0) + 1.0) / p_den) / ((neg.get(t, 0) + 1.0) / n_den)) for t in nb_features(o["text"])),
            )
            count += 1
            if is_tkp:
                total += best_o["score"]
            else:
                total += 1.0 if (best_o["score"] >= top and best_o["score"] > 0) else 0.0
    return total / count if count else 0.0


def main():
    args = sys.argv[1:]
    by_sub_global = "--by-sub" in args
    paths = [Path(p) for p in args if p != "--by-sub"]
    if not paths:
        print("Usage: python scripts/check_static_pack.py [--by-sub] <pack.json> [...]")
        return 2
    ok = True
    if by_sub_global:
        grouped = {}
        for p in paths:
            d = json.loads(p.read_text(encoding="utf-8"))
            for q in d.get("questions", []):
                if q.get("kind", "STATIC").upper() == "STATIC":
                    grouped.setdefault(q["subCategory"], []).append(q)
        print("[GLOBAL BY SUBCATEGORY]")
        for sub, items in sorted(grouped.items()):
            if not audit_questions(items, sub):
                ok = False
        return 0 if ok else 1
    for p in paths:
        d = json.loads(p.read_text(encoding="utf-8"))
        qs = [q for q in d.get("questions", []) if q.get("kind", "STATIC").upper() == "STATIC"]
        if not qs:
            continue
        by_sub = {}
        for q in qs:
            by_sub.setdefault(q["subCategory"], []).append(q)
        print(f"[{p.name}]")
        for sub, items in sorted(by_sub.items()):
            if not audit_questions(items, sub):
                ok = False
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
