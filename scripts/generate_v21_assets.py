import math
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "neoecoae_compat" / "textures"
BLOCK_DIR = ROOT / "block"
CTM_DIR = BLOCK_DIR / "ctm"
GUI_DIR = ROOT / "gui"
CTM_DIR.mkdir(parents=True, exist_ok=True)
GUI_DIR.mkdir(parents=True, exist_ok=True)


def clamp(v):
    return max(0, min(255, int(v)))


def shade(rgb, delta):
    return (clamp(rgb[0] + delta), clamp(rgb[1] + delta), clamp(rgb[2] + delta), 255)


def blend(c1, c2, t):
    return (
        clamp(c1[0] * (1.0 - t) + c2[0] * t),
        clamp(c1[1] * (1.0 - t) + c2[1] * t),
        clamp(c1[2] * (1.0 - t) + c2[2] * t),
        255,
    )


# ---------------------------------------------------------------------------
# COMPACT WORKSTATION (2x2x2): Aerospace Light Titanium + Emerald-Mint ECO Trim
# ---------------------------------------------------------------------------

def make_compact_ctm_tile(mask: int) -> Image.Image:
    up = bool(mask & 1)
    right = bool(mask & 2)
    down = bool(mask & 4)
    left = bool(mask & 8)

    base = (176, 186, 202)
    border = (96, 108, 128)
    accent = (44, 224, 166)
    accent_hi = (158, 255, 224)

    img = Image.new("RGBA", (16, 16), (*base, 255))
    px = img.load()

    # Machined brushed titanium plating with subtle horizontal panel lines
    for y in range(16):
        for x in range(16):
            grain = ((x * 5 + y * 11) % 5) * 2 - 4
            if y in (5, 10):
                grain -= 8
            elif y in (6, 11):
                grain += 5
            if x in (7, 8) and (up or down):
                grain -= 5
            if y in (7, 8) and (left or right):
                grain -= 5
            px[x, y] = shade(base, grain)

    # Subtle internal seam channel between connected tiles
    seam_dark = shade(base, -26)
    seam_hi = shade(base, +16)
    if up:
        for y in range(0, 6):
            px[7, y] = seam_dark
            px[8, y] = seam_hi
    if down:
        for y in range(10, 16):
            px[7, y] = seam_dark
            px[8, y] = seam_hi
    if left:
        for x in range(0, 6):
            px[x, 7] = seam_dark
            px[x, 8] = seam_hi
    if right:
        for x in range(10, 16):
            px[x, 7] = seam_dark
            px[x, 8] = seam_hi

    dark_border = shade(border, -32)
    light_bevel = shade(border, +26)
    glow = (*accent, 255)

    x0 = 0 if left else 2
    x1 = 15 if right else 13
    y0 = 0 if up else 2
    y1 = 15 if down else 13

    if not up:
        for x in range(16):
            px[x, 0] = dark_border
            px[x, 1] = light_bevel
            if x0 <= x <= x1:
                px[x, 2] = accent_hi if (x % 6 == 3) else glow
    if not down:
        for x in range(16):
            px[x, 15] = dark_border
            px[x, 14] = shade(border, -14)
            if x0 <= x <= x1:
                px[x, 13] = accent_hi if (x % 6 == 3) else glow
    if not left:
        for y in range(16):
            px[0, y] = dark_border
            px[1, y] = light_bevel
            if y0 <= y <= y1:
                px[2, y] = accent_hi if (y % 6 == 3) else glow
    if not right:
        for y in range(16):
            px[15, y] = dark_border
            px[14, y] = shade(border, -14)
            if y0 <= y <= y1:
                px[13, y] = accent_hi if (y % 6 == 3) else glow

    # Outer 90-degree corners: reinforced dark steel corner clamp + bright emerald node
    for cond, cx, cy, nx, ny in [
        (not up and not left, 0, 0, 2, 2),
        (not up and not right, 14, 0, 13, 2),
        (not down and not left, 0, 14, 2, 13),
        (not down and not right, 14, 14, 13, 13),
    ]:
        if cond:
            px[cx, cy] = dark_border
            px[cx + 1, cy] = shade(border, -8)
            px[cx, cy + 1] = shade(border, -8)
            px[cx + 1, cy + 1] = dark_border
            px[nx, ny] = accent_hi

    # Inner 2x2 hub corners: when two perpendicular edges connect (like the 4 tiles of a 2x2 top/side face),
    # draw a clean recessed dark-slate + emerald quadrant at the shared vertex so all 4 tiles form
    # ONE symmetrical 6x6 central vent/power hub in the middle of every 2x2 face!
    hub_frame = (56, 66, 84, 255)
    hub_core = (28, 36, 48, 255)
    for cond, ox, oy in [
        (up and left, 0, 0),
        (up and right, 13, 0),
        (down and left, 0, 13),
        (down and right, 13, 13),
    ]:
        if cond:
            for dy in range(3):
                for dx in range(3):
                    gx, gy = ox + dx, oy + dy
                    # Distance from the shared vertex corner
                    vx = gx if ox == 0 else (15 - gx)
                    vy = gy if oy == 0 else (15 - gy)
                    if vx == 0 and vy == 0:
                        px[gx, gy] = accent_hi
                    elif vx <= 1 and vy <= 1:
                        px[gx, gy] = glow if (vx + vy == 1) else hub_core
                    elif vx + vy <= 3:
                        px[gx, gy] = hub_frame

    return img


# ---------------------------------------------------------------------------
# MEGA WORKSTATION (5x3x3): Deep Obsidian Titanium + Gold Clasps + Violet/Cyan
# ---------------------------------------------------------------------------

def make_mega_casing_ctm_tile(mask: int) -> Image.Image:
    up = bool(mask & 1)
    right = bool(mask & 2)
    down = bool(mask & 4)
    left = bool(mask & 8)

    base = (34, 38, 54)
    plate_hi = (52, 58, 82)
    plate_lo = (22, 25, 37)
    rim_dark = (14, 16, 26, 255)
    rim_metal = (86, 94, 126, 255)
    rim_shadow = (44, 49, 70, 255)

    violet = (166, 102, 255, 255)
    violet_hi = (224, 192, 255, 255)
    violet_dim = (92, 58, 152, 255)
    gold = (232, 184, 74, 255)
    gold_hi = (255, 238, 158, 255)
    gold_sh = (146, 106, 36, 255)
    cyan_dot = (88, 236, 255, 255)

    img = Image.new("RGBA", (16, 16), (*base, 255))
    px = img.load()

    # Aerospace obsidian-titanium armored texture with precision recessed panel grooves
    for y in range(16):
        for x in range(16):
            n = ((x * 7 + y * 13) % 5) - 2
            c = shade(base, n * 2)
            # Subtle chamfered internal armor sub-plate (4..11)
            if (x in (4, 11) and 4 <= y <= 11) or (y in (4, 11) and 4 <= x <= 11):
                c = (*plate_lo, 255)
            elif (x == 5 and 5 <= y <= 10) or (y == 5 and 5 <= x <= 10):
                c = (*plate_hi, 255)
            px[x, y] = c

    # Continuous quantum power conduits connecting adjacent Mega Casing blocks
    conduit_bg = (20, 22, 34, 255)
    if up:
        for y in range(0, 7):
            px[6, y] = conduit_bg
            px[9, y] = conduit_bg
            px[7, y] = violet_dim if y % 2 == 0 else (72, 46, 122, 255)
            px[8, y] = violet_dim if y % 2 == 1 else (72, 46, 122, 255)
    if down:
        for y in range(9, 16):
            px[6, y] = conduit_bg
            px[9, y] = conduit_bg
            px[7, y] = violet_dim if y % 2 == 0 else (72, 46, 122, 255)
            px[8, y] = violet_dim if y % 2 == 1 else (72, 46, 122, 255)
    if left:
        for x in range(0, 7):
            px[x, 6] = conduit_bg
            px[x, 9] = conduit_bg
            px[x, 7] = violet_dim if x % 2 == 0 else (72, 46, 122, 255)
            px[x, 8] = violet_dim if x % 2 == 1 else (72, 46, 122, 255)
    if right:
        for x in range(9, 16):
            px[x, 6] = conduit_bg
            px[x, 9] = conduit_bg
            px[x, 7] = violet_dim if x % 2 == 0 else (72, 46, 122, 255)
            px[x, 8] = violet_dim if x % 2 == 1 else (72, 46, 122, 255)

    # Subtle center junction emblem on interior tiles
    if up or down or left or right:
        px[7, 7] = (62, 68, 96, 255)
        px[8, 7] = (54, 60, 86, 255)
        px[7, 8] = (54, 60, 86, 255)
        px[8, 8] = (46, 52, 76, 255)

    x0 = 0 if left else 2
    x1 = 15 if right else 13
    y0 = 0 if up else 2
    y1 = 15 if down else 13

    # Outer armored trim + luminous quantum violet energy rail with bright nodes
    if not up:
        for x in range(16):
            px[x, 0] = rim_dark
            px[x, 1] = rim_metal
            if x0 <= x <= x1:
                px[x, 2] = violet_hi if (x in (7, 8)) else violet
                px[x, 3] = (24, 24, 38, 255)
    if not down:
        for x in range(16):
            px[x, 15] = rim_dark
            px[x, 14] = rim_shadow
            if x0 <= x <= x1:
                px[x, 13] = violet_hi if (x in (7, 8)) else violet
                px[x, 12] = (24, 24, 38, 255)
    if not left:
        for y in range(16):
            px[0, y] = rim_dark
            px[1, y] = rim_metal
            if y0 <= y <= y1:
                px[2, y] = violet_hi if (y in (7, 8)) else violet
                px[3, y] = (24, 24, 38, 255)
    if not right:
        for y in range(16):
            px[15, y] = rim_dark
            px[14, y] = rim_shadow
            if y0 <= y <= y1:
                px[13, y] = violet_hi if (y in (7, 8)) else violet
                px[12, y] = (24, 24, 38, 255)

    # Signature Quantum-Gold armor corner clasps + cryo-cyan stud at every outer 90-deg corner!
    for cond, ox, oy in [
        (not up and not left, 0, 0),
        (not up and not right, 13, 0),
        (not down and not left, 0, 13),
        (not down and not right, 13, 13),
    ]:
        if cond:
            # 3x3 corner bracket
            for dy in range(3):
                for dx in range(3):
                    gx, gy = ox + dx, oy + dy
                    vx = gx if ox == 0 else (15 - gx)
                    vy = gy if oy == 0 else (15 - gy)
                    if vx == 0 and vy == 0:
                        px[gx, gy] = rim_dark
                    elif (vx == 0 and vy <= 2) or (vy == 0 and vx <= 2):
                        px[gx, gy] = gold_sh
                    elif vx == 1 and vy == 1:
                        px[gx, gy] = gold_hi
                    elif (vx == 1 and vy == 2) or (vy == 1 and vx == 2):
                        px[gx, gy] = gold
                    elif vx == 2 and vy == 2:
                        px[gx, gy] = cyan_dot

    # Clean inner corner pixels when two adjacent edges connect
    for cond, cx, cy in [
        (up and left, 0, 0),
        (up and right, 15, 0),
        (down and left, 0, 15),
        (down and right, 15, 15),
    ]:
        if cond:
            px[cx, cy] = (28, 32, 46, 255)

    return img


def make_mega_core_ctm_tile(mask: int) -> Image.Image:
    """
    Superconducting Matrix Core 16-state CTM:
    Forms a continuous radiant cyan-plasma chamber across the 3-wide front core strip
    directly beneath the elevated Mega Controller, plus side vents and top spine!
    """
    up = bool(mask & 1)
    right = bool(mask & 2)
    down = bool(mask & 4)
    left = bool(mask & 8)

    deep = (12, 24, 46)
    mid_cyan = (28, 168, 248)
    bright_cyan = (128, 242, 255)
    white_core = (232, 253, 255)
    rim_dark = (14, 18, 30, 255)
    rim_steel = (64, 78, 114, 255)
    gold = (232, 184, 74, 255)
    gold_hi = (255, 236, 156, 255)

    img = Image.new("RGBA", (16, 16), (*deep, 255))
    px = img.load()

    # Radial/banded superconducting plasma glow inside containment glass
    for y in range(16):
        for x in range(16):
            dy = abs(y - 7.5)
            dx = abs(x - 7.5)
            # Horizontal plasma beam when connected left/right (3-wide front & top core chamber!)
            if left or right:
                t = max(0.0, 1.0 - dy / 5.2)
                ripple = 0.08 * math.sin((x + y) * 0.9)
                t = max(0.0, min(1.0, t + ripple))
            else:
                dist = math.hypot(dx, dy)
                t = max(0.0, 1.0 - dist / 6.2)

            if t > 0.82:
                c = blend(bright_cyan, white_core, (t - 0.82) / 0.18)
            elif t > 0.42:
                c = blend(mid_cyan, bright_cyan, (t - 0.42) / 0.40)
            else:
                c = blend(deep, mid_cyan, t / 0.42)
            px[x, y] = c

    # Vertical superconducting coils / ribs (recessed dark magnetic containment bars)
    for x in (3, 12):
        if not (x == 3 and left) and not (x == 12 and right):
            for y in range(2, 14):
                px[x, y] = (24, 34, 58, 255)
    # Subtle glass specular lines
    for x in range(2, 14):
        if not left and x < 3:
            continue
        if not right and x > 12:
            continue
        if x % 4 == 0:
            px[x, 4] = blend(px[x, 4], white_core, 0.35)
            px[x, 11] = blend(px[x, 11], deep, 0.35)

    # Outer containment frame with gold magnetic clamps
    if not up:
        for x in range(16):
            px[x, 0] = rim_dark
            px[x, 1] = gold if (x in (5, 6, 9, 10)) else rim_steel
            px[x, 2] = (20, 32, 56, 255)
    if not down:
        for x in range(16):
            px[x, 15] = rim_dark
            px[x, 14] = gold if (x in (5, 6, 9, 10)) else (44, 54, 82, 255)
            px[x, 13] = (20, 32, 56, 255)
    if not left:
        for y in range(16):
            px[0, y] = rim_dark
            px[1, y] = gold if (y in (5, 6, 9, 10)) else rim_steel
            px[2, y] = (20, 32, 56, 255)
    if not right:
        for y in range(16):
            px[15, y] = rim_dark
            px[14, y] = gold if (y in (5, 6, 9, 10)) else (44, 54, 82, 255)
            px[13, y] = (20, 32, 56, 255)

    # Gold corner clamps on outer core corners
    for cond, cx, cy in [
        (not up and not left, 1, 1),
        (not up and not right, 14, 1),
        (not down and not left, 1, 14),
        (not down and not right, 14, 14),
    ]:
        if cond:
            px[cx, cy] = gold_hi

    return img


# ---------------------------------------------------------------------------
# FUNCTIONAL OVERLAYS (Cutout 16x16, keeping CTM borders 0..2 / 13..15 intact)
# ---------------------------------------------------------------------------

def make_functional_overlays():
    # 1. Compact Controller Screen (idle & working)
    for working in (False, True):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        d.rectangle([3, 3, 12, 12], fill=(42, 50, 66, 255))
        d.rectangle([4, 4, 11, 11], fill=(16, 22, 34, 255))
        # Crisp metallic inner bezel highlight
        d.line([(3, 3), (12, 3)], fill=(122, 136, 158, 255))
        d.line([(3, 3), (3, 12)], fill=(122, 136, 158, 255))
        accent = (68, 255, 186, 255) if working else (44, 188, 144, 255)
        bar2 = (112, 232, 255, 255) if working else (68, 132, 162, 255)
        d.rectangle([5, 5, 10, 6], fill=accent)
        d.rectangle([5, 8, 8, 9], fill=bar2)
        d.point((10, 8), fill=(255, 214, 84, 255) if working else (92, 106, 124, 255))
        d.point((10, 9), fill=(88, 255, 180, 255) if working else (62, 74, 92, 255))
        d.rectangle([5, 10, 10, 10], fill=(34, 78, 92, 255))
        name = "overlay_compact_controller_working.png" if working else "overlay_compact_controller_idle.png"
        img.save(CTM_DIR / name)

    # 2. Compact Companion Front Overlays (left half of 2x2 front face -> balances Controller & Bus!)
    # Upper-left beside Controller: sleek intake cooling louver + matching emerald telemetry strip
    cu = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(cu)
    d.rectangle([3, 3, 12, 12], fill=(48, 56, 72, 255))
    d.line([(3, 3), (12, 3)], fill=(122, 136, 158, 255))
    d.line([(3, 3), (3, 12)], fill=(122, 136, 158, 255))
    d.rectangle([4, 4, 11, 11], fill=(22, 28, 40, 255))
    # Horizontal radiator slats + right-aligned emerald link bar pointing into Controller
    for ly in (5, 7, 9):
        d.line([(5, ly), (10, ly)], fill=(64, 78, 98, 255))
    d.line([(11, 5), (11, 6)], fill=(48, 224, 168, 255))
    d.line([(5, 11), (10, 11)], fill=(44, 166, 136, 255))
    cu.save(CTM_DIR / "overlay_compact_front_upper.png")

    # Lower-left beside Pattern Bus: recessed power-bus conduit bay + emerald/cyan indicator cells
    cl = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(cl)
    d.rectangle([3, 3, 12, 12], fill=(48, 56, 72, 255))
    d.line([(3, 3), (12, 3)], fill=(122, 136, 158, 255))
    d.line([(3, 3), (3, 12)], fill=(122, 136, 158, 255))
    d.rectangle([4, 4, 11, 11], fill=(26, 32, 46, 255))
    d.rectangle([5, 5, 10, 7], fill=(42, 54, 74, 255))
    d.rectangle([6, 6, 9, 6], fill=(56, 214, 168, 255))
    d.rectangle([5, 9, 10, 10], fill=(42, 54, 74, 255))
    d.line([(6, 9), (9, 9)], fill=(96, 206, 248, 255))
    cl.save(CTM_DIR / "overlay_compact_front_lower.png")

    # 3. Mega Controller Crown Command Console (idle & working) — sits at top-front-center (1, 2, 0)!
    for working in (False, True):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        # Heavy beveled titanium & gold-bracketed command visor
        d.rectangle([3, 3, 12, 12], fill=(26, 30, 44, 255))
        d.rectangle([4, 4, 11, 11], fill=(12, 14, 24, 255))
        # Gold corner visor brackets
        gold = (238, 192, 82, 255)
        for gx, gy in [(3, 3), (12, 3), (3, 12), (12, 12)]:
            d.point((gx, gy), fill=gold)
        # Dual vertical telemetry bars on left/right inside visor
        bar_col = (182, 114, 255, 255) if working else (112, 72, 172, 255)
        d.line([(4, 5), (4, 10)], fill=bar_col)
        d.line([(11, 5), (11, 10)], fill=bar_col)
        # Center quantum diamond core display
        outer_glow = (66, 224, 255, 255) if working else (46, 138, 192, 255)
        inner_glow = (238, 252, 255, 255) if working else (152, 218, 248, 255)
        d.rectangle([6, 5, 9, 10], fill=outer_glow)
        d.rectangle([5, 6, 10, 9], fill=outer_glow)
        d.rectangle([7, 6, 8, 9], fill=inner_glow)
        d.rectangle([6, 7, 9, 8], fill=inner_glow)
        if working:
            # Bright crown status LEDs
            d.point((6, 4), fill=(96, 255, 190, 255))
            d.point((9, 4), fill=(255, 224, 96, 255))
        else:
            d.point((6, 4), fill=(68, 94, 126, 255))
            d.point((9, 4), fill=(68, 94, 126, 255))
        name = "overlay_mega_controller_working.png" if working else "overlay_mega_controller_idle.png"
        img.save(CTM_DIR / name)

    # 4. Compact & Mega Pattern Bus Faceplates
    # Compact Interface
    ci = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(ci)
    d.rectangle([3, 3, 12, 12], fill=(54, 64, 82, 255))
    d.line([(3, 3), (12, 3)], fill=(128, 142, 164, 255))
    d.line([(3, 3), (3, 12)], fill=(128, 142, 164, 255))
    d.rectangle([4, 4, 11, 11], fill=(22, 28, 40, 255))
    for px_c, py_c in [(5, 5), (10, 5), (5, 10), (10, 10)]:
        d.point((px_c, py_c), fill=(56, 232, 174, 255))
    d.rectangle([6, 6, 9, 9], fill=(82, 212, 255, 255))
    d.rectangle([7, 7, 8, 8], fill=(236, 250, 255, 255))
    ci.save(CTM_DIR / "overlay_compact_interface.png")

    # Mega Interface (designed to look awesome both single AND stacked 2-high!)
    mi = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(mi)
    d.rectangle([3, 3, 12, 12], fill=(30, 34, 52, 255))
    d.rectangle([4, 4, 11, 11], fill=(14, 16, 28, 255))
    # Gold side connector pins
    for gy in (4, 11):
        d.point((3, gy), fill=(232, 184, 74, 255))
        d.point((12, gy), fill=(232, 184, 74, 255))
    # 2x2 AE2 Quantum Pattern Socket Grid
    for sx, sy in [(5, 5), (9, 5), (5, 9), (9, 9)]:
        d.rectangle([sx, sy, sx + 1, sy + 1], fill=(176, 112, 255, 255))
    # Glowing cyan central ME bus core + vertical bus rails
    d.line([(7, 4), (7, 11)], fill=(64, 198, 255, 255))
    d.line([(8, 4), (8, 11)], fill=(64, 198, 255, 255))
    d.rectangle([7, 7, 8, 8], fill=(238, 252, 255, 255))
    mi.save(CTM_DIR / "overlay_mega_interface.png")

    # 5. Input Hatch (Cyan Coolant Intake) & Output Hatch (Amber Exhaust)
    for is_input in (True, False):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        d.rectangle([3, 3, 12, 12], fill=(42, 50, 68, 255))
        d.line([(3, 3), (12, 3)], fill=(104, 116, 142, 255))
        d.line([(3, 3), (3, 12)], fill=(104, 116, 142, 255))
        d.rectangle([4, 4, 11, 11], fill=(16, 22, 34, 255))
        ring = (48, 188, 255, 255) if is_input else (255, 148, 46, 255)
        core = (176, 238, 255, 255) if is_input else (255, 224, 152, 255)
        d.rectangle([5, 5, 10, 10], outline=ring)
        d.rectangle([6, 6, 9, 9], fill=ring)
        d.rectangle([7, 7, 8, 8], fill=core)
        # Flow direction marker
        if is_input:
            d.line([(7, 4), (8, 4)], fill=core)
        else:
            d.line([(7, 11), (8, 11)], fill=core)
        name = "overlay_input_hatch.png" if is_input else "overlay_output_hatch.png"
        img.save(CTM_DIR / name)

    # 6. Smart Cooling Module Overlay (when embedded in Compact/Mega CTM hull)
    sc = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sc)
    sd.rectangle([3, 3, 12, 12], fill=(34, 46, 68, 255))
    sd.line([(3, 3), (12, 3)], fill=(96, 122, 158, 255))
    sd.rectangle([4, 4, 11, 11], fill=(14, 24, 42, 255))
    ice = (88, 232, 255, 255)
    ice_hi = (224, 252, 255, 255)
    sd.line([(7, 5), (7, 10)], fill=ice)
    sd.line([(8, 5), (8, 10)], fill=ice)
    sd.line([(5, 7), (10, 7)], fill=ice)
    sd.line([(5, 8), (10, 8)], fill=ice)
    for px_c, py_c in [(5, 5), (10, 5), (5, 10), (10, 10)]:
        sd.point((px_c, py_c), fill=ice)
    sd.rectangle([7, 7, 8, 8], fill=ice_hi)
    sc.save(CTM_DIR / "overlay_smart_cooling.png")


def generate_standalone_block_textures():
    """Keep unformed / inventory block textures 100% consistent with the redesigned CTM & overlays."""
    c_base = make_compact_ctm_tile(0)
    m_base = make_mega_casing_ctm_tile(0)
    m_core = make_mega_core_ctm_tile(0)

    def compose(base_img: Image.Image, overlay_name: str) -> Image.Image:
        out = base_img.copy()
        ov = Image.open(CTM_DIR / overlay_name).convert("RGBA")
        out.alpha_composite(ov)
        return out

    # Compact unformed blocks
    c_base.save(BLOCK_DIR / "compact_casing.png")
    c_base.save(BLOCK_DIR / "compact_casing_port.png")
    compose(c_base, "overlay_compact_controller_idle.png").save(BLOCK_DIR / "compact_controller_off.png")
    compose(c_base, "overlay_compact_controller_working.png").save(BLOCK_DIR / "compact_controller_on.png")
    compose(c_base, "overlay_compact_interface.png").save(BLOCK_DIR / "compact_interface.png")
    compose(c_base, "overlay_input_hatch.png").save(BLOCK_DIR / "compact_input_hatch.png")
    compose(c_base, "overlay_output_hatch.png").save(BLOCK_DIR / "compact_output_hatch.png")

    # Mega unformed blocks
    m_base.save(BLOCK_DIR / "mega_casing.png")
    m_base.save(BLOCK_DIR / "mega_casing_port.png")
    m_core.save(BLOCK_DIR / "mega_core.png")
    compose(m_base, "overlay_mega_controller_idle.png").save(BLOCK_DIR / "mega_controller_off.png")
    compose(m_base, "overlay_mega_controller_working.png").save(BLOCK_DIR / "mega_controller_on.png")
    compose(m_base, "overlay_mega_interface.png").save(BLOCK_DIR / "mega_interface.png")
    compose(m_base, "overlay_input_hatch.png").save(BLOCK_DIR / "mega_input_hatch.png")
    compose(m_base, "overlay_output_hatch.png").save(BLOCK_DIR / "mega_output_hatch.png")


def generate_ctm_sets():
    for m in range(16):
        make_compact_ctm_tile(m).save(CTM_DIR / f"compact_casing_{m}.png")
        make_mega_casing_ctm_tile(m).save(CTM_DIR / f"mega_casing_{m}.png")
        make_mega_core_ctm_tile(m).save(CTM_DIR / f"mega_core_{m}.png")
    make_functional_overlays()
    generate_standalone_block_textures()


def draw_bevel_box(draw, x, y, w, h, fill, tl, br, outline=None):
    if outline is not None:
        draw.rectangle([x, y, x + w - 1, y + h - 1], fill=outline)
        x += 1; y += 1; w -= 2; h -= 2
    draw.rectangle([x, y, x + w - 1, y + h - 1], fill=fill)
    draw.line([(x, y), (x + w - 2, y)], fill=tl)
    draw.line([(x, y), (x, y + h - 2)], fill=tl)
    draw.line([(x + 1, y + h - 1), (x + w - 1, y + h - 1)], fill=br)
    draw.line([(x + w - 1, y + 1), (x + w - 1, y + h - 1)], fill=br)


def draw_ae_slot(draw, x, y):
    draw_bevel_box(draw, x, y, 18, 18, fill=(163, 165, 182, 255), tl=(92, 95, 116, 255), br=(242, 243, 250, 255))


def draw_dark_slot(draw, x, y, accent):
    draw_bevel_box(draw, x, y, 18, 18, fill=(44, 48, 64, 255), tl=(18, 20, 30, 255), br=(86, 92, 118, 255))
    draw.point((x + 1, y + 1), fill=accent)
    draw.point((x + 16, y + 1), fill=accent)
    draw.point((x + 1, y + 16), fill=accent)
    draw.point((x + 16, y + 16), fill=accent)


def generate_gui_atlas(filename: str, is_mega: bool):
    W, H = 248, 214
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    OUTLINE = (62, 64, 84, 255)
    BODY = (198, 199, 212, 255)
    HI = (248, 249, 255, 255)
    SH = (122, 125, 146, 255)
    DARK_SCREEN = (34, 38, 52, 255)
    DARK_INNER_SH = (18, 20, 30, 255)
    PANEL_MID = (176, 178, 194, 255)
    ACCENT = (166, 98, 255, 255) if is_mega else (46, 202, 146, 255)
    ACCENT_DIM = (96, 62, 152, 255) if is_mega else (30, 126, 96, 255)

    draw_bevel_box(draw, 0, 0, W, H, fill=BODY, tl=HI, br=SH, outline=OUTLINE)
    draw.line([(2, 2), (W - 4, 2)], fill=(230, 231, 240, 255))
    draw.line([(2, 2), (2, H - 4)], fill=(230, 231, 240, 255))

    draw_bevel_box(draw, 6, 5, 16, 16, fill=(138, 142, 162, 255), tl=(82, 86, 108, 255), br=(228, 230, 242, 255))
    draw.rectangle([9, 8, 18, 17], fill=(42, 46, 64, 255))
    draw.rectangle([11, 10, 16, 15], fill=ACCENT)
    draw.rectangle([13, 12, 14, 13], fill=(240, 250, 255, 255))

    draw.line([(26, 20), (150, 20)], fill=SH)
    draw.line([(150, 20), (158, 12)], fill=SH)
    draw.line([(158, 12), (238, 12)], fill=SH)
    draw.line([(26, 21), (151, 21)], fill=HI)
    draw.line([(151, 21), (159, 13)], fill=HI)
    draw.line([(159, 13), (238, 13)], fill=HI)
    draw.line([(26, 19), (74, 19)], fill=ACCENT)

    draw_bevel_box(draw, 7, 26, 164, 54, fill=DARK_SCREEN, tl=DARK_INNER_SH, br=HI)
    for sy in range(30, 78, 4):
        draw.line([(9, sy), (168, sy)], fill=(40, 44, 60, 255))
    draw.rectangle([8, 27, 169, 28], fill=ACCENT)

    draw_bevel_box(draw, 12, 54, 154, 10, fill=(26, 29, 44, 255), tl=(12, 14, 22, 255), br=(74, 78, 102, 255))
    for cx in range(15, 162, 6):
        draw.line([(cx, 56), (cx + 2, 58)], fill=(44, 49, 70, 255))
        draw.line([(cx + 2, 59), (cx, 61)], fill=(44, 49, 70, 255))

    draw_bevel_box(draw, 7, 84, 164, 38, fill=(46, 50, 66, 255), tl=DARK_INNER_SH, br=HI)
    draw.line([(10, 108), (167, 108)], fill=ACCENT_DIM)
    draw.line([(10, 111), (167, 111)], fill=(64, 70, 92, 255))
    if is_mega:
        for i in range(6):
            draw_dark_slot(draw, 18 + i * 24, 100, ACCENT)
    else:
        draw.line([(24, 106), (78, 106)], fill=ACCENT)
        draw.line([(100, 106), (154, 106)], fill=ACCENT)
        draw_dark_slot(draw, 80, 100, ACCENT)

    draw_bevel_box(draw, 176, 26, 65, 48, fill=PANEL_MID, tl=SH, br=HI)

    draw_bevel_box(draw, 178, 78, 12, 48, fill=(142, 148, 168, 255), tl=(74, 78, 98, 255), br=HI)
    draw.rectangle([180, 80, 187, 123], fill=(42, 46, 62, 255))
    for ty in range(84, 122, 6):
        draw.line([(185, ty), (187, ty)], fill=(210, 214, 228, 255))
    draw_bevel_box(draw, 195, 78, 20, 48, fill=(138, 144, 164, 255), tl=(74, 78, 98, 255), br=HI)
    for ty in range(84, 124, 6):
        draw.line([(209, ty), (213, ty)], fill=(230, 232, 242, 255))
    draw_bevel_box(draw, 220, 78, 20, 48, fill=(138, 144, 164, 255), tl=(74, 78, 98, 255), br=HI)
    for ty in range(84, 124, 6):
        draw.line([(234, ty), (238, ty)], fill=(230, 232, 242, 255))

    draw.rectangle([183, 126, 185, 130], fill=SH)
    draw.rectangle([204, 126, 206, 130], fill=SH)
    draw.rectangle([229, 126, 231, 130], fill=SH)

    for row in range(3):
        for col in range(9):
            draw_ae_slot(draw, 7 + col * 18, 131 + row * 18)
    for col in range(9):
        draw_ae_slot(draw, 7 + col * 18, 189)

    draw_bevel_box(draw, 176, 131, 65, 76, fill=(142, 146, 166, 255), tl=(74, 78, 98, 255), br=HI)
    for idx in range(3):
        ry = 133 + idx * 24
        draw_bevel_box(draw, 178, ry, 55, 23, fill=(128, 132, 152, 255), tl=(86, 90, 110, 255), br=(176, 180, 198, 255))
    draw_bevel_box(draw, 235, 133, 4, 71, fill=(72, 76, 94, 255), tl=(44, 46, 60, 255), br=(186, 190, 208, 255))

    img.save(GUI_DIR / filename)


def generate_hatch_gui(filename: str, dual_right_slots: bool):
    """176x168 ECO-style Fluid Hatch GUI (Input Hatch has 2 right slots; Output Hatch has 1 centered slot)."""
    W, H = 176, 168
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    OUTLINE = (62, 64, 84, 255)
    BODY = (198, 199, 212, 255)
    HI = (248, 249, 255, 255)
    SH = (122, 125, 146, 255)
    PANEL_MID = (176, 178, 194, 255)

    draw_bevel_box(draw, 0, 0, W, H, fill=BODY, tl=HI, br=SH, outline=OUTLINE)
    draw.line([(2, 2), (W - 4, 2)], fill=(230, 231, 240, 255))
    draw.line([(2, 2), (2, H - 4)], fill=(230, 231, 240, 255))

    draw.line([(7, 19), (168, 19)], fill=SH)
    draw.line([(7, 20), (168, 20)], fill=HI)

    # Left fluid tank frame
    draw_bevel_box(draw, 14, 25, 24, 52, fill=(138, 144, 164, 255), tl=(74, 78, 98, 255), br=HI)
    for ty in range(31, 74, 6):
        draw.line([(32, ty), (36, ty)], fill=(230, 232, 242, 255))

    # Center control panel
    draw_bevel_box(draw, 44, 25, 94, 52, fill=PANEL_MID, tl=SH, br=HI)

    # Right slot panel
    draw_bevel_box(draw, 144, 25, 24, 52, fill=PANEL_MID, tl=SH, br=HI)
    if dual_right_slots:
        draw_ae_slot(draw, 147, 30)  # Upgrade card slot at (148, 31)
        draw_ae_slot(draw, 147, 52)  # Marked coolant filter slot at (148, 53)
    else:
        draw_ae_slot(draw, 147, 42)  # Centered single Void Card slot at (148, 43)

    for row in range(3):
        for col in range(9):
            draw_ae_slot(draw, 7 + col * 18, 85 + row * 18)
    for col in range(9):
        draw_ae_slot(draw, 7 + col * 18, 143)

    img.save(GUI_DIR / filename)


if __name__ == "__main__":
    generate_ctm_sets()
    generate_gui_atlas("tiered_workstation_compact.png", is_mega=False)
    generate_gui_atlas("tiered_workstation_mega.png", is_mega=True)
    generate_hatch_gui("tiered_hatch_gui.png", dual_right_slots=True)
    generate_hatch_gui("tiered_output_hatch_gui.png", dual_right_slots=False)
    print("Generated redesigned Compact & Mega CTM, overlays, standalone blocks, and Input/Output hatch GUIs!")
