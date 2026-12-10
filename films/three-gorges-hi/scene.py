"""How the Three Gorges Dam was built: a vertical (9:16) cinematic film on the blueprint look.

One camera travels DOWN one tall board: the finished dam, then each construction step in order.
Times come from the Hindi voiceover: doc.L(i) line start, doc.W(i, "word") when a spoken word lands.
World units: 4K px at zoom 1. In a 1080x1920 frame, zoom 1 shows 3840 x 6827 world px.
"""
from engine import HILITE, MUSTARD, WHITE, BigText, Card, Counter, Film, PenMark, Print, Route, Stamp

GOLD = MUSTARD
CARD = dict(w=3300, rgb=(244, 241, 232), text_rgb=(24, 28, 40), accent=GOLD, title_size=170, body_size=140)


def card(film, x, y, h, t, title, lines):
    return film.add(Card(x, y, CARD["w"], h, t, title=title, lines=lines, rgb=CARD["rgb"], text_rgb=CARD["text_rgb"],
                         accent=CARD["accent"], title_size=CARD["title_size"], body_size=CARD["body_size"]))


def build_film(doc):
    L, E, W = doc.L, doc.E, doc.W
    film = Film(doc.duration, fps=30, look="blueprint")
    shot, cue = film.shot, film.cue

    # ============================================================ 1-3  the finished dam
    film.add(BigText("THREE GORGES DAM", 0, -2350, 380, L(1) - 0.1, rgb=WHITE, type_on=0.6))
    film.add(Print("P01", 0, -250, 3300, rot=-1.0, t_in=L(1) + 0.15, label="YANGTZE RIVER · CHINA", label_t=L(1) + 0.9))
    film.add(Counter(-900, 2550, 560, 2335, W(2, "सवा") - 0.1, dur=1.0, suffix=" M", caption="LONG"))
    film.add(Counter(950, 2550, 560, 185, W(2, "एक") - 0.1, dur=0.9, suffix=" M", caption="TALL"))
    film.add(Stamp("HOW?", 0, 3750, size=460, rot=-7, t_in=W(3, "कैसे") - 0.05))

    shot(0.0, 0, -1500, 0.85, -0.8)
    shot(L(1) + 0.7, 0, -450, 1.05, -0.4)
    shot(E(1) + 0.1, 0, 200, 1.0, 0.0)
    shot(W(2, "सवा") + 0.2, -300, 2300, 1.2, 0.3)
    shot(E(2), 0, 2500, 1.15, 0.0)
    shot(L(3) + 0.3, 0, 3200, 1.0, -0.3)
    shot(W(3, "कैसे") + 0.25, 0, 3650, 1.3, 0.4)

    # ============================================================ 4-6  step 1: give the river a new path
    film.add(BigText("1994", 0, 6900, 820, L(4) - 0.05, rgb=GOLD, hit=0.6))
    film.add(BigText("STEP 1", 0, 7350, 260, L(4) + 0.4, rgb=WHITE, grunge=False))
    card(film, 0, 8550, 1500, L(4) + 0.9, "NEW PATH FOR THE RIVER", ["Island turned into a long wall", "New channel dug beside it"])
    film.add(Counter(0, 10250, 680, 300, W(5, "तीन") - 0.1, dur=0.9, suffix=" M", caption="WIDE NEW CHANNEL"))
    film.add(Route((0, 10450), (0, 11350), t_in=E(5) + 0.1, dur=0.6, bend=0.1, width=26, rgb=GOLD))
    film.add(BigText("NOV 1997", 0, 11650, 420, W(6, "नवंबर") - 0.05, rgb=WHITE, bar=HILITE, bar_h=0.92))
    film.add(Print("P02", 0, 13500, 3300, rot=1.2, t_in=L(6) + 0.5))
    film.add(Stamp("RIVER CLOSED", 0, 13550, size=330, rot=-8, t_in=W(6, "बंद") - 0.05))

    shot(L(4) + 0.2, 0, 6600, 0.9, 0.0)                       # whip down to the year
    shot(L(4) + 0.9, 0, 7600, 0.95, -0.3)
    shot(E(4) + 0.1, 0, 8500, 1.1, 0.0)
    shot(L(5) + 0.6, 0, 8800, 1.08, 0.3)
    shot(W(5, "तीन") + 0.2, 0, 10200, 1.3, 0.0)
    shot(L(6) + 0.2, 0, 11800, 1.0, -0.3)
    shot(W(6, "बंद") + 0.2, 0, 13400, 1.08, 0.4)
    shot(E(6) + 0.2, 0, 13500, 1.12, 0.6)

    # ============================================================ 7-8  step 2: cofferdams, drain the river bed
    film.add(BigText("STEP 2", 0, 16700, 260, L(7) - 0.05, rgb=WHITE, grunge=False))
    card(film, 0, 17900, 1500, L(7) + 0.3, "COFFERDAMS", ["Two giant temporary walls", "Built across the river"])
    card(film, 0, 19900, 1300, L(8) + 0.1, "PUMP THE WATER OUT", ["The river bed becomes dry land"])
    film.add(Stamp("DRY", 1000, 20250, size=380, rot=9, t_in=W(8, "सूखी") - 0.05))
    film.add(PenMark("underline", 0, 18270, 2600, 40, t_in=W(7, "कॉफ़रडैम") - 0.2, dur=0.5, width=30, rgb=GOLD))

    shot(L(7) + 0.2, 0, 17000, 0.95, -0.3)
    shot(W(7, "कॉफ़रडैम"), 0, 17900, 1.15, 0.0)
    shot(L(8) + 0.4, 0, 19700, 1.1, 0.3)
    shot(W(8, "सूखी") + 0.2, 300, 20000, 1.25, 0.5)

    # ============================================================ 9-11  step 3: concrete, block on block
    film.add(BigText("STEP 3", 0, 22900, 260, L(9) - 0.05, rgb=WHITE, grunge=False))
    film.add(BigText("CONCRETE", 0, 23500, 520, L(9) + 0.2, rgb=GOLD))
    film.add(Print("P03", 0, 25500, 3300, rot=-1.3, t_in=L(9) + 0.6, label="TOWER BELT CRANES", label_t=W(9, "क्रेनें")))
    film.add(Counter(0, 28200, 470, 27200000, W(10, "दो") - 0.1, dur=1.3, caption="CUBIC METRES OF CONCRETE"))
    film.add(Counter(0, 29900, 520, 463000, W(11, "चार") - 0.1, dur=1.1, suffix=" T", caption="TONNES OF STEEL"))

    shot(L(9) + 0.2, 0, 23200, 0.95, 0.0)
    shot(L(9) + 1.0, 0, 25200, 1.0, -0.4)
    shot(W(9, "क्रेनें") + 0.2, 0, 25500, 1.12, -0.2)
    shot(L(10) + 0.2, 0, 27900, 1.15, 0.2)
    shot(E(10), 0, 28100, 1.25, 0.3)
    shot(L(11) + 0.2, 0, 29700, 1.2, -0.2)

    # ============================================================ 12-13  the dam is done, power on
    film.add(BigText("2006", 0, 32900, 820, L(12) - 0.05, rgb=GOLD, hit=0.6))
    film.add(Stamp("COFFERDAM BLASTED", 0, 33900, size=300, rot=-6, t_in=W(12, "धमाके") - 0.05))
    film.shake(W(12, "धमाके"), amp=26, dur=0.5)
    cue("boom", W(12, "धमाके"), 0.8)
    film.add(BigText("2012", 0, 35500, 520, W(13, "दो") - 0.05, rgb=WHITE))
    film.add(Counter(-950, 37000, 560, 32, W(13, "बत्तीस") - 0.1, dur=0.7, caption="TURBINES"))
    film.add(Counter(950, 37000, 560, 22500, W(13, "टरबाइन") - 0.05, dur=1.0, suffix=" MW", caption="OF POWER"))

    shot(L(12) + 0.2, 0, 32700, 0.95, 0.0)
    shot(W(12, "धमाके") + 0.15, 0, 33700, 1.2, -0.5)
    shot(L(13) + 0.3, 0, 35600, 1.0, 0.2)
    shot(W(13, "बत्तीस") + 0.2, 0, 36800, 1.15, 0.0)

    # ============================================================ 14  pull back over the whole build
    film.add(BigText("HOW IT WAS BUILT", 0, 39200, 420, L(14) + 0.4, rgb=GOLD))
    shot(L(14) + 0.5, 0, 34000, 0.45, 0.0)
    shot(E(14) - 0.6, 0, 22000, 0.22, 0.0, radius=30000, strength=0.1)
    shot(film.duration, 0, 19000, 0.19, 0.0, radius=30000, strength=0.05)

    film.fade_in, film.fade_out = 0.6, 1.8
    return film
