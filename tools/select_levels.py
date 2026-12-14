#!/usr/bin/env python3
"""Select the curated 24-level journey, re-verify every map and write runtime assets."""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from level_tools import Board  # noqa: E402

pools = {
    "easy": json.loads((ROOT / "tools" / "pool_easy.json").read_text(encoding="utf-8")),
    "medium": json.loads((ROOT / "tools" / "pool_medium.json").read_text(encoding="utf-8")),
    "hard": json.loads((ROOT / "tools" / "pool_hard.json").read_text(encoding="utf-8")),
    "hard2": json.loads((ROOT / "tools" / "pool_hard2.json").read_text(encoding="utf-8")),
}

# (pool, zero-based candidate id, display name). Difficulty rises chapter by chapter.
CHOSEN = [
    ("easy", 7, "初识木匣"),
    ("easy", 10, "双箱入室"),
    ("easy", 5, "廊下晨风"),
    ("easy", 2, "转角相逢"),
    ("easy", 3, "并肩归位"),
    ("easy", 9, "小院清欢"),
    ("easy", 8, "檐下微光"),
    ("easy", 11, "满载而归"),
    ("medium", 13, "三友相聚"),
    ("medium", 1, "屋脊之下"),
    ("medium", 5, "厅堂错落"),
    ("medium", 21, "半掩柴扉"),
    ("medium", 27, "错落有致"),
    ("medium", 12, "回环往复"),
    ("medium", 14, "庭院深深"),
    ("medium", 11, "窄巷寻踪"),
    ("hard2", 5, "四方来客"),
    ("hard", 3, "石阶错落"),
    ("hard", 4, "幽谷回廊"),
    ("hard2", 13, "满仓待发"),
    ("hard", 1, "峰回路转"),
    ("hard2", 2, "迷径寻光"),
    ("hard2", 3, "层楼叠影"),
    ("hard", 2, "万籁归仓"),
]

CHAPTERS = [
    {"title": "第一章  初识木匣", "tag": "入门"},
    {"title": "第二章  曲径通幽", "tag": "巧思"},
    {"title": "第三章  炉火纯青", "tag": "挑战"},
]

levels = []
test_vectors = []
for i, (pool_name, pid, name) in enumerate(CHOSEN):
    c = pools[pool_name][pid]
    rows = c["rows"]
    b = Board(rows)
    issues = b.validate()
    assert not issues, (i + 1, name, issues)
    push = b.push_search(cap=2_000_000)
    move = b.move_search(cap=2_000_000)
    assert push and move, (i + 1, name, "unsolved")
    assert move["move_count"] == c["min_moves"], (i + 1, name, "move mismatch", move["move_count"], c["min_moves"])
    assert push["pushes"] == c["min_pushes"], (i + 1, name, "push mismatch", push["pushes"], c["min_pushes"])
    assert len(move["moves"]) == move["move_count"]
    # Replay the recorded solution from scratch, ensuring the solver and parser agree.
    boxes = set(b.boxes)
    p = b.player
    delta = {"U": (-1, 0), "D": (1, 0), "L": (0, -1), "R": (0, 1)}
    for ch in move["moves"]:
        dr, dc = delta[ch]
        nxt = (p[0] + dr, p[1] + dc)
        assert nxt not in b.walls
        if nxt in boxes:
            nn = (nxt[0] + dr, nxt[1] + dc)
            assert nn not in b.walls and nn not in boxes
            boxes.remove(nxt)
            boxes.add(nn)
        p = nxt
    assert boxes == b.targets and p not in boxes
    levels.append({
        "id": i + 1,
        "name": name,
        "chapter": i // 8,
        "cols": b.w,
        "rows": b.h,
        "boxes": len(b.boxes),
        "parMoves": move["move_count"],
        "parPushes": push["pushes"],
        "map": rows,
    })
    test_vectors.append({
        "id": i + 1, "name": name, "solution": move["moves"],
        "optimalMoves": move["move_count"], "optimalPushes": push["pushes"],
        "par2": -(-move["move_count"] * 140 // 100),
    })
    print(f"L{i+1:02d} {name} [{b.w}x{b.h}] boxes={len(b.boxes)} parMoves={move['move_count']} parPushes={push['pushes']}  ✓")

assert len(levels) == 24 and len({l["name"] for l in levels}) == 24
payload = {"version": 1, "chapters": CHAPTERS, "levels": levels}
out = ROOT / "app" / "src" / "main" / "assets" / "levels.json"
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(json.dumps(payload, ensure_ascii=False, indent=1), encoding="utf-8")
(ROOT / "tools" / "test_vectors.json").write_text(json.dumps(test_vectors, ensure_ascii=False, indent=2), encoding="utf-8")
print(f"Wrote {out} with {len(levels)} verified levels.")
