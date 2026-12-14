#!/usr/bin/env python3
"""Evaluate Boxoban 'hard' levels: push-optimal plan -> verified complete UDLR solution."""
import argparse
import json
import re
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from level_tools import Board  # noqa: E402


def load_levels():
    levels = []
    for fn in sorted((ROOT / "sources" / "boxoban" / "hard").glob("*.txt")):
        parts = re.split(r"; (\d+)\n", fn.read_text(encoding="ascii"))
        for i in range(1, len(parts), 2):
            rows = [r for r in parts[i + 1].split("\n") if r != ""][:10]
            if len(rows) == 10 and all(len(r) == 10 for r in rows):
                levels.append({"file": fn.name, "num": int(parts[i]), "rows": rows})
    return levels


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--start", type=int, default=0)
    ap.add_argument("--end", type=int, default=200)
    ap.add_argument("--cap", type=int, default=100000)
    ap.add_argument("--out", required=True)
    args = ap.parse_args()
    levels = load_levels()
    out_path = Path(args.out)
    existing = {}
    if out_path.exists():
        for rec in json.loads(out_path.read_text(encoding="utf-8")):
            existing[rec["index"]] = rec
    t0 = time.time()
    results = []
    for index in range(args.start, min(args.end, len(levels))):
        if index in existing:
            results.append(existing[index])
            continue
        item = levels[index]
        t = time.time()
        rec = {"index": index, "file": item["file"], "num": item["num"], "pushes": None}
        b = Board(item["rows"])
        rec["floor"] = b.n
        try:
            res = b.push_search(cap=args.cap, want_path=True)
            if res:
                moves = b.moves_from_push_actions(res["push_actions"])
                ok = b.verify_moves(moves)
                rec.update({
                    "pushes": res["pushes"], "moves": len(moves), "states": res["states"],
                    "verified": bool(ok and ok[0]), "solution": moves, "push_path": res["push_path"],
                })
        except Exception as e:
            rec["error"] = repr(e)
        rec["seconds"] = round(time.time() - t, 3)
        results.append(rec)
        if len(results) % 20 == 0:
            out_path.write_text(json.dumps(results, ensure_ascii=False), encoding="utf-8")
            solved = sum(1 for r in results if r.get("verified"))
            print(f"{len(results)} evaluated, {solved} solved, {time.time()-t0:.1f}s", flush=True)
    out_path.write_text(json.dumps(results, ensure_ascii=False), encoding="utf-8")
    solved = [r for r in results if r.get("verified")]
    solved.sort(key=lambda r: (-r["pushes"], -r["moves"]))
    print(f"Done {len(results)} in {time.time()-t0:.1f}s; solved={len(solved)}; top:")
    for r in solved[:8]:
        print(r["index"], r["file"], r["num"], "pushes", r["pushes"], "moves", r["moves"], "states", r["states"])


if __name__ == "__main__":
    main()
