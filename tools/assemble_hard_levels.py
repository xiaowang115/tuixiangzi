#!/usr/bin/env python3
"""Pick 48 verified Boxoban hard levels, name them, and assemble the 72-level pack."""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from level_tools import Board  # noqa: E402
from boxoban_collect import load_levels  # noqa: E402

CHAPTERS_EXTRA = [
    {"title": "第四章  棋逢对手", "tag": "高阶"},
    {"title": "第五章  机关算尽", "tag": "高阶"},
    {"title": "第六章  千回百转", "tag": "高难"},
    {"title": "第七章  登峰造极", "tag": "高难"},
    {"title": "第八章  出神入化", "tag": "大师"},
    {"title": "第九章  天外有天", "tag": "宗师"},
]

NAMES = [
    ["长夜将明", "雾锁重楼", "峰峦叠嶂", "曲水流觞", "柳暗花明", "千钧一发", "惊涛拍岸", "云开见日"],
    ["金锁连环", "暗门重重", "九曲回廊", "一线生机", "进退维谷", "左右逢源", "运筹帷幄", "拨云见日"],
    ["重门深锁", "镜里观花", "水月镜花", "虚室生白", "方寸之间", "咫尺天涯", "斗转星移", "百转千回"],
    ["山重水复", "悬崖勒马", "背水一战", "破釜沉舟", "登高望远", "绝处逢生", "风起云涌", "气吞山河"],
    ["天人合一", "大道至简", "大巧若拙", "明心见性", "拈花一笑", "行云流水", "返璞归真", "超凡入圣"],
    ["星汉灿烂", "沧海桑田", "日月同辉", "万象归一", "无极而生", "太虚之境", "永恒之门", "传说之巅"],
]

NEW_COUNT = 48


def canonical(rows):
    """Smallest of the 8 rotations/reflections, used only to drop duplicate layouts."""
    variants = []
    grid = [list(r) for r in rows]
    for flip in (False, True):
        g = [row[::-1] for row in grid] if flip else grid
        for _ in range(4):
            variants.append("\n".join("".join(row) for row in g))
            g = [list(row) for row in zip(*g[::-1])]
    return min(variants)


def main():
    all_levels = load_levels()
    merged = {}
    for name in "abcde":
        path = ROOT / "tools" / f"boxoban_eval_{name}.json"
        if not path.exists():
            print("missing", path)
            continue
        for rec in json.loads(path.read_text(encoding="utf-8")):
            if rec.get("verified") and isinstance(rec.get("pushes"), int):
                merged[rec["index"]] = rec
    print("verified evaluated levels:", len(merged))
    candidates = []
    seen = set()
    for index, rec in merged.items():
        rows = all_levels[index]["rows"]
        sig = canonical(rows)
        if sig in seen:
            continue
        seen.add(sig)
        item = dict(rec)
        item["rows"] = rows
        item["canonical"] = sig
        candidates.append(item)
    candidates.sort(key=lambda r: (r["pushes"], r["moves"], r.get("states", 0)), reverse=True)
    if len(candidates) < NEW_COUNT:
        raise SystemExit("Not enough evaluated levels yet: " + str(len(candidates)))
    chosen = candidates[:NEW_COUNT]
    chosen.sort(key=lambda r: (r["pushes"], r["moves"], r.get("states", 0)))

    board_cache = {}
    for rec in chosen:
        index = rec["index"]
        if index not in board_cache:
            board_cache[index] = Board(all_levels[index]["rows"])
        b = board_cache[index]
        ok = b.verify_moves(rec["solution"])
        if not (ok and ok[0]):
            raise SystemExit(f"Solution verification failed for Boxoban index {index}")
        if ok[1] != rec["pushes"]:
            raise SystemExit(f"Push count mismatch for Boxoban index {index}: {ok[1]} vs {rec['pushes']}")
        if len(rec["solution"]) != rec["moves"]:
            raise SystemExit("Move count mismatch for " + str(index))

    old_levels = json.loads((ROOT / "tools" / "levels_v110.json").read_text(encoding="utf-8"))
    old_vectors = json.loads((ROOT / "tools" / "test_vectors_v110.json").read_text(encoding="utf-8"))
    out = {
        "version": 2,
        "chapters": old_levels["chapters"] + CHAPTERS_EXTRA,
        "levels": list(old_levels["levels"]),
    }
    vectors = list(old_vectors)
    selection = []
    for k, rec in enumerate(chosen):
        idx0 = len(old_levels["levels"]) + k
        chapter = idx0 // 8
        name = NAMES[chapter - 3][idx0 % 8]
        rows = rec["rows"]
        out["levels"].append({
            "id": idx0 + 1, "name": name, "chapter": chapter, "cols": 10, "rows": 10,
            "boxes": 4, "parMoves": rec["moves"], "parPushes": rec["pushes"], "map": rows,
            "source": {"dataset": "Boxoban hard", "file": rec["file"], "number": rec["num"],
                       "index": rec["index"]},
        })
        vectors.append({
            "id": idx0 + 1, "name": name, "solution": rec["solution"],
            "optimalMoves": rec["moves"], "optimalPushes": rec["pushes"],
            "par2": math.ceil(rec["moves"] * 1.4),
            "source": "boxoban-hard", "boxobanIndex": rec["index"], "baseline": True,
        })
        selection.append({
            "id": idx0 + 1, "name": name, "chapter": chapter, "boxobanIndex": rec["index"],
            "file": rec["file"], "num": rec["num"], "pushes": rec["pushes"],
            "moves": rec["moves"], "states": rec.get("states"), "rows": rows,
            "solution": rec["solution"],
        })
    if len(out["levels"]) != 72 or len({l["name"] for l in out["levels"]}) != 72:
        raise SystemExit("Unexpected level count or duplicate names")

    assets = ROOT / "app" / "src" / "main" / "assets"
    (assets / "levels.json").write_text(json.dumps(out, ensure_ascii=False, indent=1), encoding="utf-8")
    (ROOT / "tools" / "test_vectors.json").write_text(json.dumps(vectors, ensure_ascii=False, indent=2), encoding="utf-8")
    (ROOT / "tools" / "selected_hard_levels.json").write_text(json.dumps(selection, ensure_ascii=False, indent=2), encoding="utf-8")
    (ROOT / "tools" / "boxoban_eval_merged.json").write_text(json.dumps(list(merged.values()), ensure_ascii=False), encoding="utf-8")

    lic = ROOT / "app" / "src" / "main" / "assets" / "licenses"
    lic.mkdir(parents=True, exist_ok=True)
    (lic / "boxoban_LICENSE.txt").write_bytes((ROOT / "sources" / "boxoban" / "hard" / "LICENSE").read_bytes())
    (lic / "boxoban_NOTICE.txt").write_text(
        "Boxoban levels - selected hard subset\n"
        "Source: https://github.com/google-deepmind/boxoban-levels\n"
        "Dataset citation: Arthur Guez et al., \"An investigation of Model-free planning: boxoban levels\", 2018.\n"
        "License: Apache License, Version 2.0 (see boxoban_LICENSE.txt).\n"
        "Game pack: 48 levels selected from the 'hard' split, layouts unchanged. Reference solutions and\n"
        "minimum push counts were re-computed locally for difficulty ordering and star goals.\n",
        encoding="utf-8",
    )

    print(f"\nSelected {len(chosen)} of {len(merged)} verified hard levels.")
    for entry in selection:
        print(f"L{entry['id']:02d} {entry['name']} <- Boxoban {entry['file']}#{entry['num']} "
              f"(index {entry['boxobanIndex']}): pushes={entry['pushes']} moves={entry['moves']} states={entry['states']}")
    ps = [x["pushes"] for x in chosen]
    ms = [x["moves"] for x in chosen]
    print(f"pushes {min(ps)}..{max(ps)}  moves {min(ms)}..{max(ms)}")
    print("wrote levels.json, test_vectors.json, selected_hard_levels.json, licenses")


if __name__ == "__main__":
    main()
