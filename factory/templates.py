"""Reusable animation templates.

Each template is a Manim Scene that fills exactly `duration` seconds, so the
picture always matches Ryan's narration for that scene. Scripts choose a
template by name and pass simple params (short labels, numbers), which keeps
the graphics consistently good instead of generating fresh animation code
for every reel.
"""
import random
import textwrap

from manim import (
    BOLD, DOWN, LEFT, RIGHT, UL, UP, DEGREES, ORIGIN,
    AnimationGroup, Arc, Arrow, Circle, Create, FadeIn, FadeOut, GrowArrow,
    GrowFromCenter, Indicate, LaggedStart, Line, RoundedRectangle, Scene,
    SurroundingRectangle, Text, ValueTracker, VGroup, Write, always_redraw,
    there_and_back,
)

from .style import AMBER, BG, BLUE, FONT, GREEN, GRID, MUTED, PURPLE, RED, TEXT


# ---------- helpers ----------

def wrap(s, width):
    return "\n".join(textwrap.wrap(str(s), width=width)) or str(s)


def txt(s, size=48, color=TEXT, bold=False, width=None, max_w=8.2):
    t = Text(wrap(s, width) if width else str(s), font=FONT, font_size=size,
             color=color, weight=BOLD if bold else "NORMAL", line_spacing=0.9)
    if t.width > max_w:
        t.scale_to_fit_width(max_w)
    return t


def chip(label, color, size=40, pad=0.25, max_w=3.8):
    t = txt(label, size=size, color=TEXT, bold=True, max_w=max_w)
    box = RoundedRectangle(width=t.width + 2 * pad, height=t.height + 2 * pad,
                           corner_radius=0.18, stroke_color=color, stroke_width=4,
                           fill_color=color, fill_opacity=0.25)
    return VGroup(box, t.move_to(box))


# ---------- base ----------

class ReelScene(Scene):
    def __init__(self, params=None, duration=5.0, day=1, **kwargs):
        self.p = params or {}
        self.total = float(duration)
        self.day = day
        self.spent = 0.0
        super().__init__(**kwargs)

    def setup(self):
        self.camera.background_color = BG
        badge = txt(f"DAY {self.day}", size=30, color=AMBER, bold=True)
        frame = SurroundingRectangle(badge, buff=0.15, corner_radius=0.1,
                                     color=AMBER, stroke_width=2)
        self.add(VGroup(frame, badge).to_corner(UL, buff=0.45))

    # play() that keeps track of time and never overruns the narration
    def go(self, *anims, rt=1.0, **kw):
        left = self.total - self.spent - 0.1
        if left <= 0.05:
            return
        rt = max(0.05, min(rt, left))
        self.play(*anims, run_time=rt, **kw)
        self.spent += rt

    def hold(self, seconds):
        seconds = min(seconds, self.total - self.spent)
        if seconds > 0.02:
            self.wait(seconds)
            self.spent += seconds

    def construct(self):
        self.build()
        self.hold(self.total - self.spent)

    def build(self):
        raise NotImplementedError


# ---------- templates ----------

class Hook(ReelScene):
    """params: headline, sub (optional)"""
    def build(self):
        D = self.total
        head = txt(self.p["headline"], size=92, bold=True, width=14).move_to(UP * 2.6)
        self.go(Write(head), rt=min(1.4, D * 0.35))
        if self.p.get("sub"):
            sub = txt(self.p["sub"], size=52, color=AMBER, width=24).next_to(head, DOWN, buff=0.7)
            self.go(FadeIn(sub, shift=UP * 0.4), rt=0.6)
        self.go(head.animate.scale(1.06), rt=0.8, rate_func=there_and_back)


class Statement(ReelScene):
    """params: headline, lines (list, optional), accent (blue|purple|amber|green|red)"""
    def build(self):
        D = self.total
        color = {"blue": BLUE, "purple": PURPLE, "amber": AMBER, "green": GREEN,
                 "red": RED}.get(self.p.get("accent", "amber"), AMBER)
        head = txt(self.p["headline"], size=72, bold=True, width=16, color=color).move_to(UP * 4.6)
        self.go(Write(head), rt=min(1.2, D * 0.25))
        lines = self.p.get("lines", [])[:4]
        if lines:
            items = VGroup(*[chip(l, color, size=40, max_w=7.4) for l in lines])
            items.arrange(DOWN, buff=0.45).next_to(head, DOWN, buff=0.8)
            slot = max(0.4, (D - self.spent - 0.5) / len(items))
            for it in items:
                self.go(FadeIn(it, shift=RIGHT * 0.4), rt=min(0.6, slot))
                self.hold(slot - 0.6)


class Flow(ReelScene):
    """Inputs fly into the model, an output comes out.
    params: inputs (list of short labels), box, output"""
    def build(self):
        D = self.total
        labels = self.p.get("inputs", [])[:6]
        ins = VGroup(*[chip(l, BLUE, size=34, max_w=3.6) for l in labels])
        ins.arrange_in_grid(rows=2 if len(ins) > 3 else 1, buff=0.3).move_to(UP * 5.3)
        if ins.width > 8.4:
            ins.scale_to_fit_width(8.4)
        model = RoundedRectangle(width=5.2, height=2.2, corner_radius=0.3, stroke_color=PURPLE,
                                 stroke_width=6, fill_color=PURPLE, fill_opacity=0.2).move_to(UP * 1.6)
        mlabel = txt(self.p.get("box", "AI"), size=56, bold=True, max_w=4.6).move_to(model)
        out = chip(self.p.get("output", "?"), AMBER, size=46, max_w=8).move_to(DOWN * 2.2)
        arrow = Arrow(model.get_bottom(), out.get_top(), buff=0.15, color=AMBER, stroke_width=8)

        self.go(LaggedStart(*[FadeIn(i, shift=DOWN * 0.3) for i in ins], lag_ratio=0.25), rt=min(1.4, D * 0.2))
        self.go(Create(model), Write(mlabel), rt=0.8)
        self.go(LaggedStart(*[i.animate.move_to(model).scale(0.2).set_opacity(0) for i in ins],
                            lag_ratio=0.2), rt=min(2.0, D * 0.25))
        self.go(Indicate(model, color=PURPLE, scale_factor=1.08), rt=0.7)
        self.go(GrowArrow(arrow), rt=0.5)
        self.go(GrowFromCenter(out), rt=0.6)
        self.go(Indicate(out, color=AMBER), rt=0.8)


class Steps(ReelScene):
    """Three (or up to 4) numbered steps, revealed evenly across the narration.
    params: steps (list)"""
    def build(self):
        D = self.total
        steps = self.p["steps"][:4]
        cards = VGroup()
        for n, s in enumerate(steps, 1):
            num = Circle(radius=0.45, color=PURPLE, fill_color=PURPLE, fill_opacity=0.9)
            num_t = txt(str(n), size=44, bold=True).move_to(num)
            label = txt(s, size=44, bold=True, max_w=6.2)
            row = VGroup(VGroup(num, num_t), label).arrange(RIGHT, buff=0.45)
            box = RoundedRectangle(width=8.4, height=row.height + 0.6, corner_radius=0.25,
                                   stroke_color=GRID, stroke_width=3, fill_color=GRID, fill_opacity=0.6)
            row.move_to(box).align_to(box, LEFT).shift(RIGHT * 0.35)
            cards.add(VGroup(box, row))
        cards.arrange(DOWN, buff=0.45).move_to(UP * 2.4)
        slot = (D - 0.2) / len(cards)
        for i, c in enumerate(cards):
            anims = [FadeIn(c, shift=UP * 0.4)]
            if i > 0:
                anims.append(cards[i - 1].animate.set_opacity(0.45))
            self.go(*anims, rt=min(0.6, slot))
            self.hold(slot - 0.6)


class Grid(ReelScene):
    """Things turn into numbers. params: label, rows, cols"""
    def build(self):
        D = self.total
        rows, cols = int(self.p.get("rows", 5)), int(self.p.get("cols", 5))
        label = txt(self.p.get("label", "Everything becomes numbers"), size=56, bold=True,
                    width=20, color=BLUE).move_to(UP * 5.6)
        rng = random.Random(self.p.get("seed", 7))
        cells = VGroup()
        for _ in range(rows * cols):
            sq = RoundedRectangle(width=1.35, height=0.95, corner_radius=0.12, stroke_color=BLUE,
                                  stroke_width=2, fill_color=BLUE, fill_opacity=0.12)
            n = txt(f"{rng.random():.2f}", size=30, color=TEXT).move_to(sq)
            cells.add(VGroup(sq, n))
        cells.arrange_in_grid(rows=rows, cols=cols, buff=0.12).move_to(UP * 1.4)
        if cells.width > 8.4:
            cells.scale_to_fit_width(8.4)
        self.go(Write(label), rt=0.8)
        self.go(LaggedStart(*[FadeIn(c, scale=0.6) for c in cells], lag_ratio=0.04), rt=min(2.5, D * 0.4))
        hot = rng.sample(range(len(cells)), k=max(3, len(cells) // 5))
        self.go(*[cells[i][0].animate.set_fill(AMBER, opacity=0.55).set_stroke(AMBER) for i in hot], rt=0.9)


class Network(ReelScene):
    """A neural network lighting up layer by layer. params: layers (e.g. [3,5,5,2]), label"""
    def build(self):
        D = self.total
        sizes = [max(1, min(7, int(n))) for n in self.p.get("layers", [3, 5, 5, 2])][:6]
        label = txt(self.p.get("label", "Finding the pattern"), size=56, bold=True,
                    width=20, color=PURPLE).move_to(UP * 5.8)
        xs = [-3.4 + i * (6.8 / max(1, len(sizes) - 1)) for i in range(len(sizes))]
        layers = []
        for x, n in zip(xs, sizes):
            col = VGroup(*[Circle(radius=0.32, color=BLUE, stroke_width=4, fill_color=BG, fill_opacity=1)
                           for _ in range(n)]).arrange(DOWN, buff=0.45)
            col.move_to([x, 1.6, 0])
            layers.append(col)
        edges = []
        for a, b in zip(layers, layers[1:]):
            edges.append(VGroup(*[Line(p.get_center(), q.get_center(), stroke_width=1.5, color=MUTED,
                                       stroke_opacity=0.5) for p in a for q in b]))
        self.go(Write(label), rt=0.7)
        self.go(*[Create(e) for e in edges], *[FadeIn(l) for l in layers], rt=min(1.6, D * 0.25))
        for e in edges:
            for l in e:
                l.set_z_index(-1)
        steps = len(layers)
        per = max(0.35, (self.total - self.spent - 0.6) / steps)
        for i, l in enumerate(layers):
            anims = [l.animate.set_fill(AMBER if i == steps - 1 else PURPLE, opacity=0.9)]
            if i < len(edges):
                anims.append(edges[i].animate.set_stroke(AMBER, opacity=0.9))
            self.go(*anims, rt=min(0.7, per))
            self.hold(per - 0.7)


class Dial(ReelScene):
    """A confidence meter counting up to a value. params: label, value (0-100), verdict"""
    def build(self):
        D = self.total
        value = max(0, min(100, float(self.p.get("value", 90))))
        label = txt(self.p.get("label", "How sure is the AI?"), size=56, bold=True,
                    width=20).move_to(UP * 5.6)
        center = UP * 1.7
        track = Arc(radius=2.6, start_angle=225 * DEGREES, angle=-270 * DEGREES,
                    color=GRID, stroke_width=26).shift(center)
        v = ValueTracker(0.1)
        fill = always_redraw(lambda: Arc(radius=2.6, start_angle=225 * DEGREES,
                                         angle=-270 * DEGREES * max(v.get_value(), 0.1) / 100,
                                         color=AMBER, stroke_width=26).shift(center))
        num = always_redraw(lambda: txt(f"{int(v.get_value())}%", size=110, bold=True,
                                        color=AMBER).move_to(center))
        self.go(Write(label), Create(track), rt=0.9)
        self.add(fill, num)
        self.hold(float(self.p.get("pause", 0.6)))  # dramatic pause before the reveal
        self.go(v.animate.set_value(value), rt=min(2.2, max(0.8, D * 0.35)))
        if self.p.get("verdict"):
            verdict = chip(self.p["verdict"], GREEN, size=52, max_w=7.5).move_to(DOWN * 1.9)
            self.go(GrowFromCenter(verdict), rt=0.6)


class Compare(ReelScene):
    """X vs Y. params: left {title, points[]}, right {title, points[]}"""
    def build(self):
        D = self.total
        L, R = self.p["left"], self.p["right"]
        lt = txt(L["title"], size=50, bold=True, color=BLUE, max_w=3.9).move_to([-2.2, 5.4, 0])
        rt_ = txt(R["title"], size=50, bold=True, color=PURPLE, max_w=3.9).move_to([2.2, 5.4, 0])
        vs = txt("vs", size=44, bold=True, color=AMBER).move_to([0, 5.4, 0])
        div = Line([0, 4.7, 0], [0, -2.8, 0], color=GRID, stroke_width=4)
        self.go(FadeIn(lt, shift=RIGHT * 0.3), FadeIn(rt_, shift=LEFT * 0.3), GrowFromCenter(vs), Create(div), rt=0.9)
        lp = [txt(p, size=36, width=14, max_w=3.8) for p in L.get("points", [])[:4]]
        rp = [txt(p, size=36, width=14, max_w=3.8) for p in R.get("points", [])[:4]]
        rows = max(len(lp), len(rp), 1)
        slot = max(0.4, (D - self.spent - 0.3) / rows)
        y = 3.9
        for i in range(rows):
            anims = []
            if i < len(lp):
                anims.append(FadeIn(lp[i].move_to([-2.2, y, 0]), shift=UP * 0.2))
            if i < len(rp):
                anims.append(FadeIn(rp[i].move_to([2.2, y, 0]), shift=UP * 0.2))
            self.go(*anims, rt=min(0.6, slot))
            self.hold(slot - 0.6)
            y -= 1.7


class Recap(ReelScene):
    """params: text, next (tomorrow's teaser)"""
    def build(self):
        D = self.total
        tick = txt("✓", size=120, bold=True, color=GREEN).move_to(UP * 5.2)
        main = txt(self.p["text"], size=66, bold=True, width=18).next_to(tick, DOWN, buff=0.5)
        self.go(GrowFromCenter(tick), rt=0.5)
        self.go(Write(main), rt=min(1.4, D * 0.35))
        if self.p.get("next"):
            nxt = chip(self.p["next"], AMBER, size=40, max_w=8.2).next_to(main, DOWN, buff=1.0)
            self.hold(max(0, D * 0.45 - self.spent))
            self.go(FadeIn(nxt, shift=UP * 0.4), rt=0.6)


class SSSEnd(ReelScene):
    """The signature end card: See it. Simplify it. Solve it. That's SSS."""
    def build(self):
        D = self.total
        words = [("See it.", BLUE), ("Simplify it.", PURPLE), ("Solve it.", AMBER)]
        lines = VGroup(*[txt(w, size=78, bold=True, color=c) for w, c in words]).arrange(DOWN, buff=0.5)
        lines.move_to(UP * 3.6)
        slot = max(0.35, (D * 0.6) / 3)
        for l in lines:
            self.go(FadeIn(l, shift=UP * 0.3), rt=min(0.45, slot))
            self.hold(slot - 0.45)
        ring = Circle(radius=1.15, color=TEXT, stroke_width=6).move_to(DOWN * 0.6)
        mark = txt("SSS", size=80, bold=True).move_to(ring)
        sig = txt("That's SSS.", size=54, bold=True, color=MUTED).next_to(ring, DOWN, buff=0.4)
        self.go(Create(ring), Write(mark), FadeIn(sig), rt=0.8)
        self.go(Indicate(VGroup(ring, mark), color=AMBER, scale_factor=1.1), rt=0.7)


TEMPLATES = {
    "hook": Hook,
    "statement": Statement,
    "flow": Flow,
    "steps": Steps,
    "grid": Grid,
    "network": Network,
    "dial": Dial,
    "compare": Compare,
    "recap": Recap,
    "sss_end": SSSEnd,
}

