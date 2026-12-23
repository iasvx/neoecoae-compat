import math
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "neoecoae_compat" / "textures"
BLOCK_DIR = ROOT / "block"
CTM_DIR = BLOCK_DIR / "ctm"
GUI_DIR = ROOT / "gui"
CTM_DIR.mkdir(parents=True, exist_ok=True)
GUI_DIR.mkdir(parents=True, exist_ok=True)

# ---------------------------------------------------------------------------
# Authentic NeoECOAE Color Palette (sampled directly from neoecoae textures)
# ---------------------------------------------------------------------------
ECO_WHITE      = (242, 242, 242, 255)  # #F2F2F2 ceramic highlight rim
ECO_CERAMIC_HI = (232, 232, 234, 255)  # #E8E8EA bright satin ceramic
ECO_CERAMIC    = (222, 223, 227, 255)  # #DEDFE3 main ECO ceramic plate
ECO_CERAMIC_SH = (213, 214, 220, 255)  # #D5D6DC subtle ceramic shade
ECO_SILVER_HI  = (191, 193, 205, 255)  # #BFC1CD light aluminum
ECO_SILVER     = (179, 182, 198, 255)  # #B3B6C6 recessed aluminum panel
ECO_STEEL_MID  = (154, 159, 180, 255)  # #9A9FB4 cool steel-lavender trim
ECO_STEEL_DARK = (135, 143, 165, 255)  # #878FA5 structural groove
ECO_STEEL_DEEP = (120, 126, 151, 255)  # #787E97 deep bevel

ECO_INDIGO_MID = (77, 77, 103, 255)    # #4D4D67 recessed tech panel highlight
ECO_INDIGO     = (65, 63, 84, 255)     # #413F54 main recessed ECO tech bay
ECO_INDIGO_DK  = (46, 45, 64, 255)     # #2E2D40 deep tech shadow
ECO_NAVY_HI    = (38, 43, 84, 255)     # #262B54 ECO LCD glass light stripe
ECO_NAVY       = (33, 32, 64, 255)     # #212040 ECO LCD glass dark stripe

ECO_BLUE       = (51, 127, 240, 255)   # #337FF0 ECO normal / input blue
ECO_CYAN       = (60, 171, 255, 255)   # #3CABFF ECO bright cyan
ECO_CYAN_HI    = (140, 222, 255, 255)  # #8CDEFF ECO cyan highlight
ECO_ORANGE     = (229, 138, 46, 255)   # #E58A2E ECO output amber
ECO_ORANGE_HI  = (242, 186, 73, 255)   # #F2BA49 ECO output highlight

ECO_L9_VIOLET  = (156, 94, 232, 255)   # #9C5EE8 ECO L9 core purple
ECO_L9_PINK    = (216, 134, 255, 255)  # #D886FF ECO L9 core highlight
ECO_L9_WHITE   = (245, 224, 255, 255)  # #F5E0FF ECO L9 peak glow


def clamp(v):
    return max(0, min(255, int(v)))


def shade(rgba, delta):
    return (clamp(rgba[0] + delta), clamp(rgba[1] + delta), clamp(rgba[2] + delta), 255)


def blend(c1, c2, t):
    return (
        clamp(c1[0] * (1.0 - t) + c2[0] * t),
        clamp(c1[1] * (1.0 - t) + c2[1] * t),
        clamp(c1[2] * (1.0 - t) + c2[2] * t),
        255,
    )


# ---------------------------------------------------------------------------
# COMPACT WORKSTATION (2x2x2): Authentic ECO Satin Ceramic-White Sister Unit
# ---------------------------------------------------------------------------

def make_compact_ctm_tile(mask: int) -> Image.Image:
    up = bool(mask & 1)
    right = bool(mask & 2)
    down = bool(mask & 4)
    left = bool(mask & 8)

    img = Image.new("RGBA", (16, 16), ECO_CERAMIC)
    px = img.load()

    # Clean matte ECO ceramic plate with subtle aluminum panel texture (matching working_station/casing.png)
    for y in range(16):
        for x in range(16):
            if (x == 0 and left) or (x == 15 and right) or (y == 0 and up) or (y == 15 and down):
                px[x, y] = ECO_CERAMIC_SH
            elif (x + y) % 7 == 0:
                px[x, y] = ECO_CERAMIC_HI
            elif (x * 3 + y * 5) % 11 == 0:
                px[x, y] = ECO_CERAMIC_SH
            else:
                px[x, y] = ECO_CERAMIC

    # Subtle internal ECO silver seam lines where tiles connect
    if up:
        for y in range(0, 6):
            px[7, y] = ECO_SILVER
            px[8, y] = ECO_CERAMIC_HI
    if down:
        for y in range(10, 16):
            px[7, y] = ECO_SILVER
            px[8, y] = ECO_CERAMIC_HI
    if left:
        for x in range(0, 6):
            px[x, 7] = ECO_SILVER
            px[x, 8] = ECO_CERAMIC_HI
    if right:
        for x in range(10, 16):
            px[x, 7] = ECO_SILVER
            px[x, 8] = ECO_CERAMIC_HI

    # Authentic ECO outer porcelain-white rim (px 0) + crisp steel-lavender recessed groove (px 1) + silver bevel (px 2)
    x0 = 0 if left else 1
    x1 = 15 if right else 14
    y0 = 0 if up else 1
    y1 = 15 if down else 14

    if not up:
        for x in range(16):
            px[x, 0] = ECO_WHITE
            if x0 <= x <= x1:
                px[x, 1] = ECO_STEEL_DARK
                px[x, 2] = ECO_SILVER if (2 <= x <= 13 or (left and x < 2) or (right and x > 13)) else ECO_STEEL_DARK
    if not down:
        for x in range(16):
            px[x, 15] = ECO_CERAMIC_SH
            if x0 <= x <= x1:
                px[x, 14] = ECO_STEEL_DEEP
                px[x, 13] = ECO_SILVER if (2 <= x <= 13 or (left and x < 2) or (right and x > 13)) else ECO_STEEL_DEEP
    if not left:
        for y in range(16):
            px[0, y] = ECO_WHITE
            if y0 <= y <= y1:
                px[1, y] = ECO_STEEL_DARK
                px[2, y] = ECO_SILVER if (2 <= y <= 13 or (up and y < 2) or (down and y > 13)) else ECO_STEEL_DARK
    if not right:
        for y in range(16):
            px[15, y] = ECO_CERAMIC_SH
            if y0 <= y <= y1:
                px[14, y] = ECO_STEEL_DEEP
                px[13, y] = ECO_SILVER if (2 <= y <= 13 or (up and y < 2) or (down and y > 13)) else ECO_STEEL_DEEP

    # Authentic ECO corner tabs (like working_station/casing.png soft silver corner blocks + crisp inner corner)
    for cond, ox, oy in [
        (not up and not left, 0, 0),
        (not up and not right, 13, 0),
        (not down and not left, 0, 13),
        (not down and not right, 13, 13),
    ]:
        if cond:
            cx = 0 if ox == 0 else 15
            cy = 0 if oy == 0 else 15
            ix = 1 if ox == 0 else 14
            iy = 1 if oy == 0 else 14
            jx = 2 if ox == 0 else 13
            jy = 2 if oy == 0 else 13
            px[cx, cy] = ECO_SILVER
            px[ix, cy] = ECO_WHITE
            px[cx, iy] = ECO_WHITE
            px[ix, iy] = ECO_INDIGO
            px[jx, iy] = ECO_STEEL_DARK
            px[ix, jy] = ECO_STEEL_DARK
            px[jx, jy] = ECO_CYAN

    # Centered ECO dark-indigo concentric hub where 4 blocks meet in the middle of any 2x2 face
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
                    vx = gx if ox == 0 else (15 - gx)
                    vy = gy if oy == 0 else (15 - gy)
                    if vx == 0 and vy == 0:
                        px[gx, gy] = ECO_CYAN
                    elif vx <= 1 and vy <= 1:
                        px[gx, gy] = ECO_WHITE if (vx + vy == 1) else ECO_INDIGO
                    elif vx <= 2 and vy <= 2:
                        px[gx, gy] = ECO_INDIGO if (vx + vy <= 3) else ECO_STEEL_DARK

    return img


# ---------------------------------------------------------------------------
# MEGA WORKSTATION (5x3x3): Authentic ECO Ceramic-Silver + Dark Indigo Tech Chassis
# Inspired directly by ECO controller_formed.png & L9 Black-Tungsten Multiblocks
# ---------------------------------------------------------------------------

def make_mega_casing_ctm_tile(mask: int) -> Image.Image:
    up = bool(mask & 1)
    right = bool(mask & 2)
    down = bool(mask & 4)
    left = bool(mask & 8)

    img = Image.new("RGBA", (16, 16), ECO_SILVER_HI)
    px = img.load()

    # Main ECO light-silver ceramic armor face with subtle recessed steel-silver plate
    for y in range(16):
        for x in range(16):
            px[x, y] = ECO_CERAMIC if (3 <= x <= 12 and 3 <= y <= 12) else ECO_CERAMIC_SH
            if (x == 4 and 4 <= y <= 11) or (y == 4 and 4 <= x <= 11):
                px[x, y] = ECO_CERAMIC_HI
            elif (x == 11 and 4 <= y <= 11) or (y == 11 and 4 <= x <= 11):
                px[x, y] = ECO_SILVER

    # Recessed ECO Dark Indigo tech channel connecting adjacent blocks (just like controller_formed.png!)
    if up:
        for y in range(0, 7):
            px[6, y] = ECO_STEEL_DARK
            px[9, y] = ECO_STEEL_DARK
            px[7, y] = ECO_INDIGO
            px[8, y] = ECO_INDIGO_MID if y % 2 == 0 else ECO_INDIGO
    if down:
        for y in range(9, 16):
            px[6, y] = ECO_STEEL_DARK
            px[9, y] = ECO_STEEL_DARK
            px[7, y] = ECO_INDIGO
            px[8, y] = ECO_INDIGO_MID if y % 2 == 0 else ECO_INDIGO
    if left:
        for x in range(0, 7):
            px[x, 6] = ECO_STEEL_DARK
            px[x, 9] = ECO_STEEL_DARK
            px[x, 7] = ECO_INDIGO
            px[x, 8] = ECO_INDIGO_MID if x % 2 == 0 else ECO_INDIGO
    if right:
        for x in range(9, 16):
            px[x, 6] = ECO_STEEL_DARK
            px[x, 9] = ECO_STEEL_DARK
            px[x, 7] = ECO_INDIGO
            px[x, 8] = ECO_INDIGO_MID if x % 2 == 0 else ECO_INDIGO

    # Central ECO interlocking white-on-indigo square junction when 2+ edges connect
    if (up or down) and (left or right):
        for dy in range(6, 10):
            for dx in range(6, 10):
                px[dx, dy] = ECO_INDIGO
        px[7, 7] = ECO_SILVER_HI
        px[8, 7] = ECO_SILVER
        px[7, 8] = ECO_SILVER
        px[8, 8] = ECO_STEEL_MID

    # Outer ECO architectural frame:
    # px 0: Crisp ECO ceramic-white outer edge
    # px 1: Cool steel bevel (#878FA5)
    # px 2-3: Signature ECO dark-indigo recessed tech band (#413F54) with white interlocking chain-link ticks!
    x0 = 0 if left else 2
    x1 = 15 if right else 13
    y0 = 0 if up else 2
    y1 = 15 if down else 13

    if not up:
        for x in range(16):
            px[x, 0] = ECO_WHITE
            px[x, 1] = ECO_STEEL_DARK
            if x0 <= x <= x1:
                px[x, 2] = ECO_CERAMIC_HI if (x % 4 in (1, 2)) else ECO_INDIGO
                px[x, 3] = ECO_INDIGO_MID if (x % 4 == 0) else ECO_INDIGO
                px[x, 4] = ECO_STEEL_MID
    if not down:
        for x in range(16):
            px[x, 15] = ECO_SILVER
            px[x, 14] = ECO_STEEL_DEEP
            if x0 <= x <= x1:
                px[x, 13] = ECO_CERAMIC_HI if (x % 4 in (1, 2)) else ECO_INDIGO
                px[x, 12] = ECO_INDIGO_MID if (x % 4 == 0) else ECO_INDIGO
                px[x, 11] = ECO_STEEL_MID
    if not left:
        for y in range(16):
            px[0, y] = ECO_WHITE
            px[1, y] = ECO_STEEL_DARK
            if y0 <= y <= y1:
                px[2, y] = ECO_CERAMIC_HI if (y % 4 in (1, 2)) else ECO_INDIGO
                px[3, y] = ECO_INDIGO_MID if (y % 4 == 0) else ECO_INDIGO
                px[4, y] = ECO_STEEL_MID
    if not right:
        for y in range(16):
            px[15, y] = ECO_SILVER
            px[14, y] = ECO_STEEL_DEEP
            if y0 <= y <= y1:
                px[13, y] = ECO_CERAMIC_HI if (y % 4 in (1, 2)) else ECO_INDIGO
                px[12, y] = ECO_INDIGO_MID if (y % 4 == 0) else ECO_INDIGO
                px[11, y] = ECO_STEEL_MID

    # Signature ECO 45-degree chamfered corner anchor with subtle L9 Violet + ECO Cyan status jewel
    for cond, ox, oy in [
        (not up and not left, 0, 0),
        (not up and not right, 12, 0),
        (not down and not left, 0, 12),
        (not down and not right, 12, 12),
    ]:
        if cond:
            for dy in range(4):
                for dx in range(4):
                    gx, gy = ox + dx, oy + dy
                    vx = gx if ox == 0 else (15 - gx)
                    vy = gy if oy == 0 else (15 - gy)
                    if vx == 0 and vy == 0:
                        px[gx, gy] = ECO_STEEL_MID
                    elif (vx == 0 and vy <= 2) or (vy == 0 and vx <= 2):
                        px[gx, gy] = ECO_WHITE
                    elif vx == 1 and vy == 1:
                        px[gx, gy] = ECO_INDIGO_DK
                    elif (vx == 1 and vy <= 2) or (vy == 1 and vx <= 2):
                        px[gx, gy] = ECO_STEEL_DARK
                    elif vx == 2 and vy == 2:
                        px[gx, gy] = ECO_L9_PINK
                    elif (vx == 2 and vy == 3) or (vy == 2 and vx == 3):
                        px[gx, gy] = ECO_INDIGO
                    elif vx == 3 and vy == 3:
                        px[gx, gy] = ECO_CYAN

    # Clean connected inner corners
    for cond, cx, cy in [
        (up and left, 0, 0),
        (up and right, 15, 0),
        (down and left, 0, 15),
        (down and right, 15, 15),
    ]:
        if cond:
            px[cx, cy] = ECO_CERAMIC_SH

    return img


def make_mega_core_ctm_tile(mask: int) -> Image.Image:
    """
    Superconducting Matrix Core 16-state CTM inspired directly by ECO's L9 Parallel Core
    (crafting/core/parallel_core_north_formed.png + parallel_core_light_c_on.png)!
    Deep dark-indigo housing framed in ECO silver-steel, containing ECO's signature
    interlocking cross/ring lattice glowing in L9 Violet-Lavender & Superconducting Cyan!
    """
    up = bool(mask & 1)
    right = bool(mask & 2)
    down = bool(mask & 4)
    left = bool(mask & 8)

    img = Image.new("RGBA", (16, 16), ECO_NAVY)
    px = img.load()

    # Diagonal ECO indigo-navy glass backing
    for y in range(16):
        for x in range(16):
            stripe = ((x + y) // 2) % 2
            px[x, y] = ECO_NAVY_HI if stripe == 0 else ECO_NAVY

    # Horizontal / vertical superconducting flux busbars linking adjacent core blocks
    if left or right:
        x_start = 0 if left else 3
        x_end = 15 if right else 12
        for x in range(x_start, x_end + 1):
            px[x, 6] = ECO_INDIGO_MID
            px[x, 9] = ECO_INDIGO_MID
            px[x, 7] = ECO_BLUE
            px[x, 8] = ECO_CYAN

    if up or down:
        y_start = 0 if up else 3
        y_end = 15 if down else 12
        for y in range(y_start, y_end + 1):
            px[6, y] = ECO_INDIGO_MID
            px[9, y] = ECO_INDIGO_MID
            px[7, y] = ECO_BLUE
            px[8, y] = ECO_CYAN

    # Authentic ECO interlocking cross / ring parallel-core emblem right in the center (4..11)
    # Outer white-lavender geometric cross outline + luminous L9 violet-pink interlocking core
    d = ImageDraw.Draw(img)
    # Recessed dark backing behind emblem
    d.rectangle([5, 3, 10, 12], fill=ECO_INDIGO_DK)
    d.rectangle([3, 5, 12, 10], fill=ECO_INDIGO_DK)
    # Interlocking vertical & horizontal luminous L9 rings (straight from parallel_core_light_c_on.png!)
    d.rectangle([6, 4, 9, 11], outline=ECO_L9_VIOLET)
    d.rectangle([4, 6, 11, 9], outline=ECO_L9_PINK)
    # Over-under weave highlights at intersection points
    px[6, 6] = ECO_L9_WHITE
    px[9, 9] = ECO_L9_WHITE
    px[9, 6] = ECO_CYAN_HI
    px[6, 9] = ECO_CYAN_HI
    # Bright cyan-white superconducting center heart
    px[7, 7] = ECO_CYAN_HI
    px[8, 7] = ECO_L9_WHITE
    px[7, 8] = ECO_L9_WHITE
    px[8, 8] = ECO_CYAN_HI

    # Clean ECO ceramic-steel containment frame on non-connected edges
    if not up:
        for x in range(16):
            px[x, 0] = ECO_STEEL_DARK
            px[x, 1] = ECO_SILVER_HI if (3 <= x <= 12) else ECO_INDIGO
            px[x, 2] = ECO_INDIGO
    if not down:
        for x in range(16):
            px[x, 15] = ECO_STEEL_DEEP
            px[x, 14] = ECO_SILVER if (3 <= x <= 12) else ECO_INDIGO
            px[x, 13] = ECO_INDIGO
    if not left:
        for y in range(16):
            px[0, y] = ECO_STEEL_DARK
            px[1, y] = ECO_SILVER_HI if (3 <= y <= 12) else ECO_INDIGO
            px[2, y] = ECO_INDIGO
    if not right:
        for y in range(16):
            px[15, y] = ECO_STEEL_DEEP
            px[14, y] = ECO_SILVER if (3 <= y <= 12) else ECO_INDIGO
            px[13, y] = ECO_INDIGO

    # Crisp white corner brackets on outer core corners
    for cond, cx, cy in [
        (not up and not left, 1, 1),
        (not up and not right, 14, 1),
        (not down and not left, 1, 14),
        (not down and not right, 14, 14),
    ]:
        if cond:
            px[cx, cy] = ECO_WHITE

    return img


# ---------------------------------------------------------------------------
# FUNCTIONAL OVERLAYS (Authentic ECO Screens, Pattern Buses & 4-Arrow Hatches)
# ---------------------------------------------------------------------------

def draw_eco_diagonal_screen(img: Image.Image, x0, y0, x1, y1):
    px = img.load()
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            px[x, y] = ECO_NAVY_HI if ((x + y) // 2) % 2 == 0 else ECO_NAVY


def make_functional_overlays():
    # 1. Compact Controller Screen (authentic ECO diagonal indigo LCD + cyan readout)
    for working in (False, True):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        d.rectangle([3, 3, 12, 12], fill=ECO_STEEL_DARK)
        d.line([(3, 3), (12, 3)], fill=ECO_WHITE)
        d.line([(3, 3), (3, 12)], fill=ECO_WHITE)
        d.rectangle([4, 4, 11, 11], fill=ECO_INDIGO)
        draw_eco_diagonal_screen(img, 4, 4, 11, 11)
        # ECO-style telemetry bars
        bar_main = ECO_CYAN_HI if working else ECO_BLUE
        bar_sub  = ECO_CYAN if working else ECO_INDIGO_MID
        d.rectangle([5, 5, 10, 6], fill=bar_main)
        d.rectangle([5, 8, 8, 9], fill=bar_sub)
        d.point((10, 8), fill=ECO_WHITE if working else ECO_STEEL_MID)
        d.point((10, 9), fill=ECO_CYAN_HI if working else ECO_INDIGO_MID)
        d.line([(5, 10), (10, 10)], fill=ECO_BLUE if working else ECO_INDIGO_MID)
        name = "overlay_compact_controller_working.png" if working else "overlay_compact_controller_idle.png"
        img.save(CTM_DIR / name)

    # 2. Compact Companion Front Overlays (left half of 2x2 front -> authentic ECO circuit column from controller_formed.png!)
    # Upper-left beside Controller: vertical ECO white-on-indigo interlocking circuit rail + right horizontal link
    cu = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(cu)
    d.rectangle([3, 3, 12, 12], fill=ECO_STEEL_DARK)
    d.line([(3, 3), (12, 3)], fill=ECO_WHITE)
    d.line([(3, 3), (3, 12)], fill=ECO_WHITE)
    d.rectangle([4, 4, 11, 11], fill=ECO_INDIGO)
    # White geometric ECO chain-link traces (matching controller_formed.png left/right pillars!)
    d.rectangle([5, 5, 10, 7], outline=ECO_CERAMIC_HI)
    d.rectangle([5, 9, 10, 10], fill=ECO_INDIGO_MID)
    d.line([(6, 6), (9, 6)], fill=ECO_CYAN)
    d.line([(6, 9), (9, 9)], fill=ECO_WHITE)
    cu.save(CTM_DIR / "overlay_compact_front_upper.png")

    # Lower-left beside Pattern Bus: ECO recessed dark-indigo bus duct + 2 square link sockets
    cl = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(cl)
    d.rectangle([3, 3, 12, 12], fill=ECO_STEEL_DARK)
    d.line([(3, 3), (12, 3)], fill=ECO_WHITE)
    d.line([(3, 3), (3, 12)], fill=ECO_WHITE)
    d.rectangle([4, 4, 11, 11], fill=ECO_INDIGO)
    d.rectangle([5, 5, 7, 7], outline=ECO_CERAMIC_HI)
    d.rectangle([8, 8, 10, 10], outline=ECO_CERAMIC_HI)
    d.point((6, 6), fill=ECO_BLUE)
    d.point((9, 9), fill=ECO_CYAN)
    d.point((9, 6), fill=ECO_STEEL_MID)
    d.point((6, 9), fill=ECO_STEEL_MID)
    cl.save(CTM_DIR / "overlay_compact_front_lower.png")

    # 3. Mega Controller Crown Command Screen (authentic ECO indigo diagonal LCD + cyan/L9 telemetry!)
    for working in (False, True):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        # Clean ceramic-white & steel bezel
        d.rectangle([3, 3, 12, 12], fill=ECO_STEEL_DARK)
        d.line([(3, 3), (12, 3)], fill=ECO_WHITE)
        d.line([(3, 3), (3, 12)], fill=ECO_WHITE)
        draw_eco_diagonal_screen(img, 4, 4, 11, 11)
        # Corner white pixel tabs (classic ECO screen corners)
        for gx, gy in [(4, 4), (11, 4), (4, 11), (11, 11)]:
            d.point((gx, gy), fill=ECO_SILVER)
        # Center ECO-style interlocking diamond/square waveform
        c_outer = ECO_L9_PINK if working else ECO_L9_VIOLET
        c_inner = ECO_CYAN_HI if working else ECO_BLUE
        d.rectangle([5, 5, 10, 10], outline=c_outer)
        d.rectangle([6, 6, 9, 9], fill=c_inner)
        d.rectangle([7, 7, 8, 8], fill=ECO_WHITE if working else ECO_CYAN)
        if working:
            d.line([(5, 4), (10, 4)], fill=ECO_CYAN_HI)
            d.line([(5, 11), (10, 11)], fill=ECO_L9_PINK)
        name = "overlay_mega_controller_working.png" if working else "overlay_mega_controller_idle.png"
        img.save(CTM_DIR / name)

    # 4. Compact & Mega Pattern Bus Faceplates (authentic ECO pattern_bus_formed.png notched white microchip!)
    for is_mega in (False, True):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        d.rectangle([3, 3, 12, 12], fill=ECO_INDIGO)
        d.line([(3, 3), (12, 3)], fill=ECO_STEEL_DARK)
        d.line([(3, 3), (3, 12)], fill=ECO_STEEL_DARK)
        # Protruding microchip pins (authentic ECO pattern_bus_formed silhouette!)
        pin_col = ECO_CERAMIC_HI
        for px_c, py_c in [(6, 4), (9, 4), (6, 11), (9, 11), (4, 6), (4, 9), (11, 6), (11, 9)]:
            d.point((px_c, py_c), fill=pin_col)
        # White square microchip body
        d.rectangle([5, 5, 10, 10], fill=ECO_WHITE)
        d.rectangle([6, 6, 9, 9], fill=ECO_INDIGO)
        # Central square core (blue for Compact, L9 violet-cyan for Mega)
        core_col = ECO_L9_PINK if is_mega else ECO_CYAN
        d.rectangle([7, 7, 8, 8], fill=core_col)
        if is_mega:
            # Subtle vertical link pads so stacked twin Mega Pattern Buses visually connect!
            d.line([(7, 3), (8, 3)], fill=ECO_CYAN)
            d.line([(7, 12), (8, 12)], fill=ECO_CYAN)
        name = "overlay_mega_interface.png" if is_mega else "overlay_compact_interface.png"
        img.save(CTM_DIR / name)

    # 5. Authentic ECO Input Hatch (4-way Blue Chevrons) & Output Hatch (4-way Orange Chevrons)
    # Directly modeled on neoecoae/textures/block/working_station/input_hatch.png & output_hatch.png!
    for is_input in (True, False):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        c_main = ECO_BLUE if is_input else ECO_ORANGE
        c_hi   = ECO_CYAN if is_input else ECO_ORANGE_HI
        # Recessed ECO steel port frame (3..12)
        d.rectangle([4, 4, 11, 11], fill=ECO_STEEL_DARK)
        d.rectangle([5, 5, 10, 10], fill=ECO_CERAMIC_SH)
        d.rectangle([6, 6, 9, 9], fill=ECO_SILVER)
        d.rectangle([7, 7, 8, 8], fill=ECO_INDIGO)
        # Iconic ECO 4-way directional arrows around the center port!
        # Top arrow
        d.line([(6, 3), (9, 3)], fill=c_main)
        d.line([(7, 4), (8, 4)], fill=c_hi)
        # Bottom arrow
        d.line([(6, 12), (9, 12)], fill=c_main)
        d.line([(7, 11), (8, 11)], fill=c_hi)
        # Left arrow
        d.line([(3, 6), (3, 9)], fill=c_main)
        d.line([(4, 7), (4, 8)], fill=c_hi)
        # Right arrow
        d.line([(12, 6), (12, 9)], fill=c_main)
        d.line([(11, 7), (11, 8)], fill=c_hi)
        name = "overlay_input_hatch.png" if is_input else "overlay_output_hatch.png"
        img.save(CTM_DIR / name)

    # 6. Smart Cooling Module Overlay (authentic ECO cooling_controller dark navy screen + cryo readout)
    sc = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sc)
    sd.rectangle([3, 3, 12, 12], fill=ECO_INDIGO)
    sd.rectangle([4, 4, 11, 11], fill=ECO_SILVER)
    draw_eco_diagonal_screen(sc, 5, 5, 10, 10)
    sd.line([(7, 6), (7, 9)], fill=ECO_CYAN)
    sd.line([(8, 6), (8, 9)], fill=ECO_CYAN)
    sd.line([(6, 7), (9, 7)], fill=ECO_CYAN)
    sd.line([(6, 8), (9, 8)], fill=ECO_CYAN)
    sd.rectangle([7, 7, 8, 8], fill=ECO_WHITE)
    sc.save(CTM_DIR / "overlay_smart_cooling.png")


def generate_standalone_block_textures():
    """Keep unformed / inventory block textures 100% consistent with the ECO-style CTM & overlays."""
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
    ACCENT = ECO_L9_VIOLET if is_mega else ECO_CYAN
    ACCENT_DIM = (96, 62, 152, 255) if is_mega else (42, 96, 162, 255)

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

    draw_bevel_box(draw, 14, 25, 24, 52, fill=(138, 144, 164, 255), tl=(74, 78, 98, 255), br=HI)
    for ty in range(31, 74, 6):
        draw.line([(32, ty), (36, ty)], fill=(230, 232, 242, 255))

    draw_bevel_box(draw, 44, 25, 94, 52, fill=PANEL_MID, tl=SH, br=HI)

    draw_bevel_box(draw, 144, 25, 24, 52, fill=PANEL_MID, tl=SH, br=HI)
    if dual_right_slots:
        draw_ae_slot(draw, 147, 30)
        draw_ae_slot(draw, 147, 52)
    else:
        draw_ae_slot(draw, 147, 42)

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
    print("Generated authentic NeoECOAE-styled Compact & Mega textures!")
