#!/usr/bin/env python3
"""Small Sokoban solver / generator used while preparing the game levels.

Not shipped in the APK.  The game itself only needs the generated levels.json.
"""
from __future__ import annotations

import argparse
import json
import random
import time
from collections import deque
from pathlib import Path

DIRS = [(-1, 0, "U"), (0, -1, "L"), (0, 1, "R"), (1, 0, "D")]


class Board:
    def __init__(self, rows):
        rows = [r.rstrip("\r\n") for r in rows if r.strip("\r\n") != ""]
        self.h = len(rows)
        self.w = max(len(r) for r in rows)
        rows = [r.ljust(self.w) for r in rows]
        self.rows = rows
        self.floor = []
        self.index = {}
        self.walls = set()
        self.targets = set()
        self.boxes = set()
        self.player = None
        for r, line in enumerate(rows):
            for c, ch in enumerate(line):
                if ch == "#":
                    self.walls.add((r, c))
                else:
                    self.index[(r, c)] = len(self.floor)
                    self.floor.append((r, c))
                    if ch in ".*+":
                        self.targets.add((r, c))
                    if ch in "$*":
                        self.boxes.add((r, c))
                    if ch in "@+":
                        self.player = (r, c)
        self.n = len(self.floor)
        self.neighbors = [[-1] * 4 for _ in range(self.n)]
        for i, (r, c) in enumerate(self.floor):
            for d, (dr, dc, _) in enumerate(DIRS):
                self.neighbors[i][d] = self.index.get((r + dr, c + dc), -1)
        self.boxmask = sum(1 << self.index[p] for p in self.boxes)
        self.goalmask = sum(1 << self.index[p] for p in self.targets)
        self.start_player = self.index[self.player]
        self.dead = self._dead_squares()
        self.deadmask = sum(1 << i for i in self.dead)

    def _dead_squares(self):
        dead = set()
        for i, (r, c) in enumerate(self.floor):
            if (r, c) in self.targets:
                continue
            up = (r - 1, c) in self.walls
            down = (r + 1, c) in self.walls
            left = (r, c - 1) in self.walls
            right = (r, c + 1) in self.walls
            if (up or down) and (left or right):
                dead.add(i)
        return dead

    def reachable(self, start, boxes):
        seen = 1 << start
        stack = [start]
        while stack:
            p = stack.pop()
            for n in self.neighbors[p]:
                if n >= 0 and not (seen >> n) & 1 and not (boxes >> n) & 1:
                    seen |= 1 << n
                    stack.append(n)
        return seen

    def validate(self):
        issues = []
        if len(self.targets) != len(self.boxes):
            issues.append("box/target count mismatch")
        if not self.targets:
            issues.append("no targets")
        if self.player is None:
            issues.append("no player")
        # All floor should be connected and every row/col must be enclosed by walls.
        if self.n:
            reach = self.reachable(self.start_player, 0)
            if reach.bit_count() != self.n:
                issues.append("floor is not connected")
        for r, c in self.floor:
            if r == 0 or c == 0 or r == self.h - 1 or c == self.w - 1:
                issues.append("floor touches map edge")
                break
        return issues

    def solved(self, boxes):
        return boxes == self.goalmask

    def push_search(self, cap=120000, want_path=False):
        """Minimum pushes, using reachable-region canonicalisation."""
        start_boxes = self.boxmask
        if start_boxes & self.deadmask:
            return None
        start_reach = self.reachable(self.start_player, start_boxes)
        start_key = (start_boxes, (start_reach & -start_reach).bit_length() - 1)
        queue = deque([(start_boxes, start_reach, 0)])
        seen = {start_key}
        parent = {} if want_path else None
        states = 1
        while queue:
            boxes, reach, pushes = queue.popleft()
            if self.solved(boxes):
                if not want_path:
                    return {"pushes": pushes, "states": states}
                path = []
                actions = []
                key = (boxes, (reach & -reach).bit_length() - 1)
                while key in parent:
                    prev, d, pushed_box = parent[key]
                    path.append(DIRS[d][2])
                    actions.append((DIRS[d][2], pushed_box))
                    key = prev
                path.reverse()
                actions.reverse()
                return {"pushes": pushes, "states": states, "push_path": path,
                        "push_actions": actions}
            # Every reachable player cell can be the pushing position.
            rem = reach
            while rem:
                lsb = rem & -rem
                p = lsb.bit_length() - 1
                rem ^= lsb
                for d in range(4):
                    b = self.neighbors[p][d]
                    if b < 0 or not (boxes >> b) & 1:
                        continue
                    n = self.neighbors[b][d]
                    if n < 0 or (boxes >> n) & 1 or ((self.deadmask >> n) & 1):
                        continue
                    nb = boxes ^ (1 << b) ^ (1 << n)
                    nr = self.reachable(b, nb)
                    minp = (nr & -nr).bit_length() - 1
                    key = (nb, minp)
                    if key in seen:
                        continue
                    seen.add(key)
                    if want_path:
                        parent[key] = ((boxes, (reach & -reach).bit_length() - 1), d, b)
                    if self.solved(nb):
                        if not want_path:
                            return {"pushes": pushes + 1, "states": states + 1}
                        path = []
                        actions = []
                        k = key
                        while k in parent:
                            prev, dd, pushed_box = parent[k]
                            path.append(DIRS[dd][2])
                            actions.append((DIRS[dd][2], pushed_box))
                            k = prev
                        path.reverse()
                        actions.reverse()
                        return {"pushes": pushes + 1, "states": states + 1,
                                "push_path": path, "push_actions": actions}
                    queue.append((nb, nr, pushes + 1))
                    states += 1
                    if states > cap:
                        return None
        return None

    def player_path(self, start, goal, boxes):
        """Shortest walking-only path between two cells for the canonical push plan."""
        if start == goal:
            return ""
        prev = {start: (None, "")}
        queue = deque([start])
        while queue:
            r, c = queue.popleft()
            for dr, dc, ch in DIRS:
                q = (r + dr, c + dc)
                if q in prev or q in boxes or q in self.walls:
                    continue
                prev[q] = ((r, c), ch)
                if q == goal:
                    out = []
                    cur = q
                    while prev[cur][0] is not None:
                        p, move = prev[cur]
                        out.append(move)
                        cur = p
                    return "".join(reversed(out))
                queue.append(q)
        return None

    def moves_from_push_actions(self, actions):
        """Expand a push-optimal plan into the complete UDLR walking sequence."""
        boxes = set(self.boxes)
        player = self.player
        out = []
        for ch, box_idx in actions:
            d = next(i for i, item in enumerate(DIRS) if item[2] == ch)
            dr, dc, _ = DIRS[d]
            br, bc = self.floor[box_idx]
            if (br, bc) not in boxes:
                raise ValueError("push plan references a missing box")
            behind = (br - dr, bc - dc)
            beyond = (br + dr, bc + dc)
            if beyond in boxes or beyond in self.walls or behind in boxes or behind in self.walls:
                raise ValueError("invalid push plan")
            walk = self.player_path(player, behind, boxes)
            if walk is None:
                raise ValueError("push plan asks for an unreachable stand")
            out.append(walk)
            out.append(ch)
            boxes.remove((br, bc))
            boxes.add(beyond)
            player = (br, bc)
        return "".join(out)

    def verify_moves(self, moves):
        """Return True iff the UDLR sequence solves the board without illegal moves."""
        boxes = set(self.boxes)
        p = self.player
        delta = {"U": (-1, 0), "D": (1, 0), "L": (0, -1), "R": (0, 1)}
        pushes = 0
        for ch in moves:
            dr, dc = delta[ch]
            nxt = (p[0] + dr, p[1] + dc)
            if nxt in self.walls:
                return False
            if nxt in boxes:
                nn = (nxt[0] + dr, nxt[1] + dc)
                if nn in self.walls or nn in boxes:
                    return False
                boxes.remove(nxt)
                boxes.add(nn)
                pushes += 1
            p = nxt
        return boxes == self.targets and p not in boxes, pushes

    def move_search(self, cap=700000):
        """Minimum individual player moves, returning a directly playable UDLR string."""
        pbits = max(1, (self.n - 1).bit_length())
        pmask = (1 << pbits) - 1
        start = (self.boxmask << pbits) | self.start_player
        queue = deque([start])
        parent = {start: (None, "")}
        states = 1
        while queue:
            state = queue.popleft()
            boxes = state >> pbits
            p = state & pmask
            for d in range(4):
                n = self.neighbors[p][d]
                if n < 0:
                    continue
                nb = boxes
                if (boxes >> n) & 1:
                    nn = self.neighbors[n][d]
                    if nn < 0 or (boxes >> nn) & 1 or (self.deadmask >> nn) & 1:
                        continue
                    nb = boxes ^ (1 << n) ^ (1 << nn)
                ns = (nb << pbits) | n
                if ns in parent:
                    continue
                parent[ns] = (state, DIRS[d][2])
                states += 1
                if self.solved(nb):
                    path = []
                    cur = ns
                    while parent[cur][0] is not None:
                        prev, ch = parent[cur]
                        path.append(ch)
                        cur = prev
                    path.reverse()
                    moves = "".join(path)
                    return {"moves": moves, "move_count": len(moves),
                            "pushes": self.count_pushes(moves), "states": states}
                queue.append(ns)
                if states > cap:
                    return None
        return None

    def count_pushes(self, moves):
        boxes = set(self.boxes)
        p = self.player
        pushes = 0
        delta = {"U": (-1, 0), "D": (1, 0), "L": (0, -1), "R": (0, 1)}
        for ch in moves:
            dr, dc = delta[ch]
            nxt = (p[0] + dr, p[1] + dc)
            if nxt in boxes:
                boxes.remove(nxt)
                boxes.add((nxt[0] + dr, nxt[1] + dc))
                pushes += 1
            p = nxt
        return pushes


def to_map_text(boxes_mask, goals_mask, player, neighbors, n):
    raise NotImplementedError


def rows_from_state(h, w, walls, boxes, goals, player):
    out = []
    for r in range(h):
        line = []
        for c in range(w):
            if (r, c) in walls:
                ch = "#"
            else:
                ch = " "
                if (r, c) in goals:
                    ch = "."
                if (r, c) in boxes:
                    ch = "*" if (r, c) in goals else "$"
                if (r, c) == player:
                    ch = "+" if (r, c) in goals else "@"
            line.append(ch)
        out.append("".join(line).rstrip())
    return out


def render_map(board, boxes=None, player=None):
    boxes = board.boxes if boxes is None else boxes
    player = board.player if player is None else player
    return rows_from_state(board.h, board.w, board.walls, boxes, board.targets, player)


def is_connected_floor(h, w, walls):
    floor = [(r, c) for r in range(h) for c in range(w) if (r, c) not in walls]
    if not floor:
        return False, floor
    seen = {floor[0]}
    stack = [floor[0]]
    while stack:
        r, c = stack.pop()
        for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            q = (r + dr, c + dc)
            if q in walls or q in seen:
                continue
            if not (0 <= q[0] < h and 0 <= q[1] < w):
                continue
            seen.add(q)
            stack.append(q)
    return len(seen) == len(floor), floor


def random_walls(rng, w, h, nwalls, style=0):
    walls = {(r, c) for r in range(h) for c in range(w)
             if r == 0 or c == 0 or r == h - 1 or c == w - 1}
    inner = [(r, c) for r in range(1, h - 1) for c in range(1, w - 1)]
    if nwalls <= 0:
        return walls
    for _ in range(nwalls):
        if style == 1 and rng.random() < 0.65:
            # Add a short straight segment, which feels deliberately built.
            start = rng.choice(inner)
            horizontal = rng.random() < 0.5
            length = rng.randint(2, 3)
            seg = []
            for k in range(length):
                q = (start[0], start[1] + k) if horizontal else (start[0] + k, start[1])
                if 1 <= q[0] < h - 1 and 1 <= q[1] < w - 1:
                    seg.append(q)
            walls.update(seg)
        else:
            walls.add(rng.choice(inner))
    return walls


def generate_candidate(rng, w, h, nwalls, nboxes, style, cap, min_pushes):
    walls = random_walls(rng, w, h, nwalls, style)
    ok, floor = is_connected_floor(h, w, walls)
    if not ok or len(floor) < nboxes * 3 + 5:
        return None
    for _attempt in range(30):
        chosen = rng.sample(floor, nboxes * 2 + 1)
        goals = set(chosen[:nboxes])
        boxes = set(chosen[nboxes:nboxes * 2])
        player = chosen[-1]
        rows = rows_from_state(h, w, walls, boxes, goals, player)
        b = Board(rows)
        if b.validate():
            continue
        if b.boxmask & b.deadmask:
            continue
        res = b.push_search(cap=cap)
        if not res or res["pushes"] < min_pushes:
            continue
        # A prime try, but require the smaller move search to stay fast.
        mv = b.move_search(cap=350000)
        if not mv:
            continue
        return {
            "rows": rows,
            "cols": w,
            "lines": h,
            "boxes": nboxes,
            "min_pushes": res["pushes"],
            "min_moves": mv["move_count"],
            "solution": mv["moves"],
            "floor": len(floor),
            "walls": nwalls,
            "push_states": res["states"],
            "move_states": mv["states"],
        }
    return None


def candidate_key(c):
    return (c["min_pushes"], c["min_moves"])


def generate_pool(seed, specs, target_count, cap, min_pushes, duration_s):
    rng = random.Random(seed)
    start = time.time()
    pool = []
    tries = 0
    per_spec = {i: 0 for i in range(len(specs))}
    while len(pool) < target_count and time.time() - start < duration_s:
        i = tries % len(specs)
        tries += 1
        spec = specs[i]
        w, h, walls_lo, walls_hi, boxes = spec
        nwalls = rng.randint(walls_lo, walls_hi)
        style = 1 if rng.random() < 0.6 else 0
        c = generate_candidate(rng, w, h, nwalls, boxes, style, cap, min_pushes)
        if c:
            sig = "\n".join(c["rows"])
            if not any("\n".join(p["rows"]) == sig for p in pool):
                c["spec"] = spec
                c["id"] = len(pool)
                c["seed"] = seed
                pool.append(c)
                per_spec[i] += 1
                print(f"[{len(pool):02d}] {w}x{h} walls={len([ch for row in c['rows'] for ch in row if ch=='#'])} "
                      f"boxes={boxes} pushes={c['min_pushes']} moves={c['min_moves']} states={c['push_states']}/{c['move_states']}")
        if tries % 100 == 0:
            print(f"  ... {tries} tries, {len(pool)} kept, {time.time()-start:.1f}s", flush=True)
    print(f"Done: {len(pool)} candidates in {tries} tries / {time.time()-start:.1f}s")
    return pool


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)
    g = sub.add_parser("generate")
    g.add_argument("--out", required=True)
    g.add_argument("--seed", type=int, default=1)
    g.add_argument("--count", type=int, default=12)
    g.add_argument("--duration", type=int, default=60)
    g.add_argument("--cap", type=int, default=120000)
    g.add_argument("--min-pushes", type=int, default=4)
    g.add_argument("--specs", required=True,
                   help="semicolon separated w,h,wallsLo,wallsHi,boxes")
    args = ap.parse_args()
    if args.cmd == "generate":
        specs = []
        for item in args.specs.split(";"):
            nums = tuple(int(x) for x in item.split(","))
            assert len(nums) == 5
            specs.append(nums)
        pool = generate_pool(args.seed, specs, args.count, args.cap, args.min_pushes, args.duration)
        Path(args.out).write_text(json.dumps(pool, ensure_ascii=False, indent=2), encoding="utf-8")
