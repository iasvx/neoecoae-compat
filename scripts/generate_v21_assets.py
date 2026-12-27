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

# Refined Concept 2D soft low-contrast luxury palette for Mega Workstation
M_WHITE        = (244, 245, 249, 255)
M_PORCELAIN    = (231, 233, 239, 255)
M_PORCELAIN_2  = (224, 227, 234, 255)
M_CERAMIC_SH   = (211, 214, 224, 255)
M_SILVER_HI    = (196, 200, 213, 255)
M_SILVER       = (176, 181, 198, 255)
M_SLATE_LT     = (150, 156, 176, 255)
M_SLATE_MID    = (122, 128, 152, 255)
M_SLATE_DARK   = (94, 100, 124, 255)
M_INDIGO_SOFT  = (70, 75, 100, 255)
M_GLASS_HI     = (52, 57, 84, 255)
M_GLASS_BG     = (42, 46, 70, 255)
M_LAV_MUTE     = (120, 104, 172, 255)
M_LAV_SOFT     = (164, 132, 220, 255)
M_LAV_BRIGHT   = (204, 168, 248, 255)
M_LAV_GLOW     = (232, 208, 255, 255)
M_ICE_MUTE     = (84, 138, 184, 255)
M_ICE_SOFT     = (114, 190, 234, 255)
M_ICE_BRIGHT   = (164, 230, 255, 255)
M_ICE_GLOW     = (224, 248, 255, 255)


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
            px[ix, iy] = ECO_STEEL_DARK
            px[jx, iy] = ECO_SILVER
            px[ix, jy] = ECO_SILVER
            px[jx, jy] = ECO_SILVER_HI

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
# MEGA WORKSTATION (5x3x3): Clean, Serene ECO Ceramic-Silver + Solid Indigo Trim
# Zero noisy dashes or busy grid lines; clear recessed docking around Superconducting Core!
# ---------------------------------------------------------------------------

def make_mega_casing_ctm_tile(mask: int) -> Image.Image:
    """
    Concept 2D Mega Casing: Soft low-contrast satin porcelain monolith with smooth silver bevel
    and a calm continuous lavender-to-ice-cyan L9 pinstripe around outer borders.
    """
    up = bool(mask & 1)
    right = bool(mask & 2)
    down = bool(mask & 4)
    left = bool(mask & 8)

    img = Image.new("RGBA", (16, 16), M_PORCELAIN)
    px = img.load()

    # Subtle low-contrast satin porcelain weave
    for y in range(16):
        for x in range(16):
            px[x, y] = M_PORCELAIN if ((x // 2) + (y // 2)) % 2 == 0 else M_PORCELAIN_2

    # Whisper-soft internal panel seam on connected edges
    if up:
        for x in range(16): px[x, 0] = (220, 223, 232, 255)
    if left:
        for y in range(16): px[0, y] = (220, 223, 232, 255)

    # Subtle machined recess on standalone unformed block (mask == 0)
    if mask == 0:
        for i in range(5, 11):
            px[i, 5] = M_WHITE
            px[5, i] = M_WHITE
            px[i, 10] = M_CERAMIC_SH
            px[10, i] = M_CERAMIC_SH

    x0 = 0 if left else 2
    x1 = 15 if right else 13
    y0 = 0 if up else 2
    y1 = 15 if down else 13

    # Clean porcelain rim + subtle neutral LED channel at px 2 (lit dynamically by MegaWorkstationRenderer!)
    if not up:
        for x in range(16):
            px[x, 0] = M_WHITE
            px[x, 1] = M_SILVER_HI
            if x0 <= x <= x1:
                px[x, 2] = M_SLATE_LT
                px[x, 3] = M_CERAMIC_SH
    if not down:
        for x in range(16):
            px[x, 15] = M_SILVER
            px[x, 14] = M_SILVER_HI
            if x0 <= x <= x1:
                px[x, 13] = M_SLATE_LT
                px[x, 12] = M_CERAMIC_SH
    if not left:
        for y in range(16):
            px[0, y] = M_WHITE
            px[1, y] = M_SILVER_HI
            if y0 <= y <= y1:
                px[2, y] = M_SLATE_LT
                px[3, y] = M_CERAMIC_SH
    if not right:
        for y in range(16):
            px[15, y] = M_SILVER
            px[14, y] = M_SILVER_HI
            if y0 <= y <= y1:
                px[13, y] = M_SLATE_LT
                px[12, y] = M_CERAMIC_SH

    # Smooth chamfered silver corners matching the px 2 recessed light channel
    for cond, ox, oy in [
        (not up and not left, 0, 0),
        (not up and not right, 1, 0),
        (not down and not left, 0, 1),
        (not down and not right, 1, 1),
    ]:
        if cond:
            xs = [0, 1, 2, 3] if ox == 0 else [15, 14, 13, 12]
            ys = [0, 1, 2, 3] if oy == 0 else [15, 14, 13, 12]
            px[xs[0], ys[0]] = M_SILVER
            px[xs[1], ys[1]] = M_SILVER_HI
            px[xs[2], ys[2]] = M_SLATE_MID
            px[xs[3], ys[2]] = M_CERAMIC_SH
            px[xs[2], ys[3]] = M_CERAMIC_SH

    return img


def _build_flowing_core_stream_tile() -> Image.Image:
    """Seamlessly tileable 16x16 rightward-flowing quantum plasma & diamond crystal stream."""
    tile = Image.new("RGBA", (16, 16), M_GLASS_BG)
    px = tile.load()

    # Twilight-indigo glass with rightward chevron striations
    for y in range(16):
        for x in range(16):
            dist_mid = abs(y - 7.5)
            chev = (x - int(dist_mid * 0.9)) % 8
            px[x, y] = M_GLASS_HI if chev in (0, 1) else M_GLASS_BG

    # Dual continuous lavender/ice quantum flux rails
    for x in range(16):
        flow = 0.5 + 0.5 * math.sin((x / 16.0) * 2.0 * math.pi)
        px[x, 4]  = blend(M_GLASS_BG, M_LAV_MUTE, 0.25 + 0.30 * flow)
        px[x, 5]  = blend(M_LAV_MUTE, M_LAV_BRIGHT, 0.30 + 0.55 * flow)
        px[x, 6]  = blend(M_LAV_SOFT, M_LAV_GLOW, 0.25 + 0.65 * flow)
        px[x, 7]  = blend(M_INDIGO_SOFT, M_ICE_BRIGHT, 0.25 + 0.55 * flow)
        px[x, 8]  = blend(M_INDIGO_SOFT, M_ICE_BRIGHT, 0.25 + 0.55 * flow)
        px[x, 9]  = blend(M_ICE_SOFT, M_ICE_GLOW, 0.25 + 0.65 * flow)
        px[x, 10] = blend(M_ICE_MUTE, M_ICE_BRIGHT, 0.30 + 0.55 * flow)
        px[x, 11] = blend(M_GLASS_BG, M_ICE_MUTE, 0.25 + 0.30 * flow)

    # Rightward directional energy chevrons `>>` between diamond nodes
    for ox, col in [(0, M_ICE_BRIGHT), (1, M_LAV_BRIGHT), (2, M_ICE_SOFT)]:
        px[(ox + 0) % 16, 5]  = blend(px[(ox + 0) % 16, 5], col, 0.65)
        px[(ox + 1) % 16, 6]  = blend(px[(ox + 1) % 16, 6], M_ICE_GLOW, 0.80)
        px[(ox + 2) % 16, 7]  = blend(px[(ox + 2) % 16, 7], M_WHITE, 0.75)
        px[(ox + 2) % 16, 8]  = blend(px[(ox + 2) % 16, 8], M_WHITE, 0.75)
        px[(ox + 1) % 16, 9]  = blend(px[(ox + 1) % 16, 9], M_ICE_GLOW, 0.80)
        px[(ox + 0) % 16, 10] = blend(px[(ox + 0) % 16, 10], col, 0.65)

    # Sculpted diamond crystal node centered at x = 8..9
    for dy in range(-3, 4):
        span = 3 - abs(dy)
        for dx in range(-span, span + 1):
            dist = abs(dx) + abs(dy)
            if dist == 0:   c = M_WHITE
            elif dist == 1: c = M_ICE_GLOW
            elif dist == 2: c = M_LAV_BRIGHT
            else:           c = M_LAV_SOFT
            px[(8 + dx) % 16, 7 + dy] = c
            px[(9 + dx) % 16, 8 + dy] = c

    return tile


def _build_static_core_glass_tile() -> Image.Image:
    """Calm deep twilight-indigo recessed glass interior for formed Mega Core (BER draws live temperature-colored flow)."""
    tile = Image.new("RGBA", (16, 16), M_GLASS_BG)
    px = tile.load()
    for y in range(16):
        for x in range(16):
            dist_mid = abs(y - 7.5)
            chev = (x - int(dist_mid * 0.9)) % 8
            px[x, y] = M_GLASS_HI if chev in (0, 1) else M_GLASS_BG
    # Ultra-subtle neutral frost guide rail so static previews (JEI / GuideME) still read as a glass core window
    for x in range(16):
        flow = 0.5 + 0.5 * math.sin((x / 16.0) * 2.0 * math.pi)
        px[x, 6] = blend(px[x, 6], M_SLATE_LT, 0.16 + 0.10 * flow)
        px[x, 7] = blend(px[x, 7], M_SILVER_HI, 0.22 + 0.12 * flow)
        px[x, 8] = blend(px[x, 8], M_SILVER_HI, 0.22 + 0.12 * flow)
        px[x, 9] = blend(px[x, 9], M_SLATE_LT, 0.16 + 0.10 * flow)
    return tile


_MEGA_FLOW_STREAM = _build_flowing_core_stream_tile()
_MEGA_STATIC_GLASS = _build_static_core_glass_tile()


def make_mega_core_ctm_tile(mask: int, scroll_x: int = 0, formed_glass_only: bool = False) -> Image.Image:
    """
    Concept 2D Superconducting Matrix Core 16-state CTM:
    Stationary smooth slate/silver window bezel framing either the calm twilight glass
    (formed_glass_only=True, paired with live temperature-reactive BER flow) or the
    full standalone crystal tile (unformed inventory icon).
    """
    up = bool(mask & 1)
    right = bool(mask & 2)
    down = bool(mask & 4)
    left = bool(mask & 8)

    img = Image.new("RGBA", (16, 16), M_GLASS_BG)
    src = (_MEGA_STATIC_GLASS if formed_glass_only else _MEGA_FLOW_STREAM).load()
    px = img.load()

    for y in range(16):
        for x in range(16):
            px[x, y] = src[(x - scroll_x) % 16, y]

    # Stationary monotonic slate bevel meeting Mega Casing dock collar smoothly
    if not up:
        for x in range(16):
            px[x, 0] = M_SLATE_MID
            px[x, 1] = M_SLATE_DARK
            px[x, 2] = M_INDIGO_SOFT
        px[7, 0] = M_SILVER_HI; px[8, 0] = M_SILVER_HI
        px[7, 1] = M_SLATE_LT;  px[8, 1] = M_SLATE_LT
    if not down:
        for x in range(16):
            px[x, 15] = M_SLATE_MID
            px[x, 14] = M_SLATE_DARK
            px[x, 13] = M_INDIGO_SOFT
        px[7, 15] = M_SILVER_HI; px[8, 15] = M_SILVER_HI
        px[7, 14] = M_SLATE_LT;  px[8, 14] = M_SLATE_LT
    if not left:
        for y in range(16):
            px[0, y] = M_SLATE_MID
            px[1, y] = M_SLATE_DARK
            px[2, y] = M_INDIGO_SOFT
    if not right:
        for y in range(16):
            px[15, y] = M_SLATE_MID
            px[14, y] = M_SLATE_DARK
            px[13, y] = M_INDIGO_SOFT

    return img


def make_mega_flow_emissive_masks():
    """
    Generates pure-white alpha emissive masks for MegaWorkstationRenderer:
    - mega_core_flow_stream.png (32x16 seamless tile): flowing plasma rails, chevrons >>, and diamond crystals
    - mega_core_flow_specular.png (32x16 seamless tile): crisp white-hot inner diamond & chevron specular cores
    - mega_controller_visor_glow.png (16x16): panoramic visor core, top crest bar, chin pips & conduit
    - mega_controller_top_glow.png (16x16): top dorsal crest, prism core & rear conduit
    """
    W, H = 32, 16
    stream = Image.new("RGBA", (W, H), (255, 255, 255, 0))
    spec = Image.new("RGBA", (W, H), (255, 255, 255, 0))
    spx = stream.load()
    hpx = spec.load()

    def set_max(grid, x, y, a):
        if 0 <= y < H:
            xx = x % W
            cur = grid[xx, y][3]
            if a > cur:
                grid[xx, y] = (255, 255, 255, clamp(a))

    # 1. Soft undulating twin plasma flux rails across full 32px period
    for x in range(W):
        wave1 = 0.5 + 0.5 * math.sin((x / W) * 2.0 * math.pi)
        wave2 = 0.5 + 0.5 * math.sin((x / W) * 4.0 * math.pi + 0.8)
        for y in range(2, 14):
            dist = abs(y - 7.5)
            if dist <= 5.5:
                band = max(0.0, 1.0 - dist / 5.5)
                base_a = (28 + 52 * band * band) * (0.65 + 0.35 * wave1)
                set_max(spx, x, y, base_a)
        # Upper & lower crisp flux ribbons (y = 5, 6, 9, 10)
        set_max(spx, x, 5, 95 + 75 * wave1)
        set_max(spx, x, 6, 130 + 80 * wave2)
        set_max(spx, x, 7, 110 + 70 * wave1)
        set_max(spx, x, 8, 110 + 70 * wave1)
        set_max(spx, x, 9, 130 + 80 * wave2)
        set_max(spx, x, 10, 95 + 75 * wave1)

    # 2. Directional rightward energy chevrons `>>` (at x = 1, 15, 19)
    for ox in (1, 15, 19):
        set_max(spx, ox + 0, 4, 140)
        set_max(spx, ox + 1, 5, 195)
        set_max(spx, ox + 2, 6, 230)
        set_max(spx, ox + 3, 7, 250)
        set_max(spx, ox + 3, 8, 250)
        set_max(spx, ox + 2, 9, 230)
        set_max(spx, ox + 1, 10, 195)
        set_max(spx, ox + 0, 11, 140)
        set_max(hpx, ox + 3, 7, 200)
        set_max(hpx, ox + 3, 8, 200)
        set_max(hpx, ox + 2, 6, 110)
        set_max(hpx, ox + 2, 9, 110)

    # 3. Primary sculpted diamond crystal node centered at x = 9..10
    for dy in range(-4, 5):
        span = 4 - abs(dy)
        for dx in range(-span, span + 1):
            dist = abs(dx) + abs(dy)
            a = 255 if dist <= 1 else (225 if dist == 2 else (165 if dist == 3 else 95))
            set_max(spx, 9 + dx, 7 + dy, a)
            set_max(spx, 10 + dx, 8 + dy, a)
            if dist <= 1:
                set_max(hpx, 9 + dx, 7 + dy, 255 if dist == 0 else 165)
                set_max(hpx, 10 + dx, 8 + dy, 255 if dist == 0 else 165)

    # 4. Secondary harmonic crystal pulse centered at x = 26..27
    for dy in range(-3, 4):
        span = 3 - abs(dy)
        for dx in range(-span, span + 1):
            dist = abs(dx) + abs(dy)
            a = 240 if dist <= 1 else (195 if dist == 2 else 125)
            set_max(spx, 26 + dx, 7 + dy, a)
            set_max(spx, 27 + dx, 8 + dy, a)
            if dist <= 1:
                set_max(hpx, 26 + dx, 7 + dy, 220 if dist == 0 else 130)
                set_max(hpx, 27 + dx, 8 + dy, 220 if dist == 0 else 130)

    stream.save(CTM_DIR / "mega_core_flow_stream.png")
    spec.save(CTM_DIR / "mega_core_flow_specular.png")

    # 5. Mega Controller front panoramic visor emissive mask (pure white + alpha)
    visor = Image.new("RGBA", (16, 16), (255, 255, 255, 0))
    vd = ImageDraw.Draw(visor)
    vd.line([(5, 0), (10, 0)], fill=(255, 255, 255, 210))
    vd.line([(6, 1), (9, 1)], fill=(255, 255, 255, 240))
    vd.rectangle([4, 6, 11, 10], outline=(255, 255, 255, 190))
    vd.rectangle([5, 7, 10, 9], fill=(255, 255, 255, 145))
    vd.rectangle([6, 7, 9, 9], fill=(255, 255, 255, 235))
    vd.rectangle([7, 8, 8, 8], fill=(255, 255, 255, 255))
    for cx in (3, 5, 10, 12):
        vd.point((cx, 12), fill=(255, 255, 255, 215))
    vd.rectangle([7, 13, 8, 15], fill=(255, 255, 255, 225))
    visor.save(CTM_DIR / "mega_controller_visor_glow.png")

    # 6. Mega Controller top dorsal bridge emissive mask (NORTH canonical: front at y=0, core conduit at y=15)
    top_glow = Image.new("RGBA", (16, 16), (255, 255, 255, 0))
    td = ImageDraw.Draw(top_glow)
    td.line([(5, 0), (10, 0)], fill=(255, 255, 255, 210))
    td.line([(6, 1), (9, 1)], fill=(255, 255, 255, 240))
    td.rectangle([6, 3, 9, 5], fill=(255, 255, 255, 220))
    td.line([(7, 4), (8, 4)], fill=(255, 255, 255, 255))
    td.rectangle([7, 7, 8, 15], fill=(255, 255, 255, 225))
    top_glow.save(CTM_DIR / "mega_controller_top_glow.png")

    # 7. Crisp pure-white luminous strip texture for outer 5x3x3 chassis pinstripe & core docking rims
    trim_glow = Image.new("RGBA", (16, 16), (255, 255, 255, 255))
    trim_glow.save(CTM_DIR / "mega_trim_glow.png")

    # 8. Crisp high-contrast seamless 48x48 pixel-art snowflake overlay for active/smart cooling on porcelain casings
    # Uses subtle glacier-blue shading (darker sapphire tips + luminous ice centers) so flakes pop cleanly on white porcelain!
    S = 48
    snow = Image.new("RGBA", (S, S), (255, 255, 255, 0))
    snpx = snow.load()

    def put_snow(x, y, rgb, a):
        xx, yy = x % S, y % S
        if a > snpx[xx, yy][3]:
            snpx[xx, yy] = (rgb[0], rgb[1], rgb[2], clamp(a))

    ICE_CORE = (210, 245, 255)   # bright frost highlight center
    ICE_ARM  = (115, 200, 255)   # rich sky-ice crystal arms
    ICE_TIP  = (62, 138, 224)    # high-contrast glacier sapphire tips/outline

    def draw_flake_5(cx, cy):
        put_snow(cx, cy, ICE_CORE, 255)
        for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
            put_snow(cx + dx, cy + dy, ICE_ARM, 235)
        for dx, dy in [(-2, 0), (2, 0), (0, -2), (0, 2)]:
            put_snow(cx + dx, cy + dy, ICE_TIP, 205)
        for dx, dy in [(-1, -1), (1, -1), (-1, 1), (1, 1)]:
            put_snow(cx + dx, cy + dy, ICE_TIP, 180)

    def draw_flake_3(cx, cy):
        put_snow(cx, cy, ICE_CORE, 245)
        for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
            put_snow(cx + dx, cy + dy, ICE_TIP, 200)

    # Richer, slightly denser snowflake field balanced across 48x48
    for cx, cy in [(7, 6), (25, 11), (41, 7), (15, 23), (34, 26), (8, 37), (27, 40), (43, 38)]:
        draw_flake_5(cx, cy)
    for cx, cy in [(17, 5), (34, 15), (4, 17), (23, 21), (44, 21), (12, 31), (37, 33), (19, 44), (36, 45), (3, 44)]:
        draw_flake_3(cx, cy)
    for cx, cy in [(12, 12), (30, 5), (46, 13), (9, 26), (28, 32), (42, 30), (18, 37), (2, 31), (32, 20), (21, 15), (45, 45), (14, 41)]:
        put_snow(cx, cy, ICE_TIP, 185)
    snow.save(CTM_DIR / "mega_frost_snowflakes.png")

    # 9. Crisp high-contrast seamless 48x48 pixel-art rising flame & ember overlay for preheating on lower casings
    flame = Image.new("RGBA", (S, S), (255, 255, 255, 0))
    flpx = flame.load()

    def put_flame(x, y, rgb, a):
        xx, yy = x % S, y % S
        if a > flpx[xx, yy][3]:
            flpx[xx, yy] = (rgb[0], rgb[1], rgb[2], clamp(a))

    FL_CORE = (255, 224, 135)   # bright solar-gold flame core
    FL_MID  = (255, 136, 42)    # vivid warm amber flame body
    FL_EDGE = (224, 72, 26)     # high-contrast deep ember-orange contour

    def draw_wisp(cx, cy):
        put_flame(cx, cy + 2, FL_EDGE, 225)
        put_flame(cx - 1, cy + 1, FL_EDGE, 205)
        put_flame(cx, cy + 1, FL_CORE, 255)
        put_flame(cx + 1, cy + 1, FL_EDGE, 205)
        put_flame(cx - 1, cy, FL_MID, 185)
        put_flame(cx, cy, FL_MID, 240)
        put_flame(cx + 1, cy, FL_EDGE, 175)
        put_flame(cx, cy - 1, FL_MID, 210)
        put_flame(cx + 1, cy - 2, FL_EDGE, 165)
        put_flame(cx, cy - 3, FL_EDGE, 125)

    def draw_mini_wisp(cx, cy):
        put_flame(cx, cy + 1, FL_EDGE, 215)
        put_flame(cx - 1, cy, FL_EDGE, 170)
        put_flame(cx, cy, FL_CORE, 245)
        put_flame(cx + 1, cy, FL_MID, 170)
        put_flame(cx, cy - 1, FL_MID, 195)
        put_flame(cx, cy - 2, FL_EDGE, 130)

    for cx, cy in [(8, 11), (26, 8), (41, 14), (17, 25), (34, 24), (9, 38), (27, 37), (43, 40)]:
        draw_wisp(cx, cy)
    for cx, cy in [(17, 7), (35, 12), (4, 24), (24, 19), (44, 27), (15, 34), (35, 34), (20, 44), (38, 45)]:
        draw_mini_wisp(cx, cy)
    for cx, cy in [(13, 15), (30, 17), (7, 19), (22, 31), (45, 19), (12, 29), (30, 43), (3, 34), (25, 45), (39, 29)]:
        put_flame(cx, cy, FL_EDGE, 195)
        put_flame(cx, cy - 1, FL_MID, 130)
    flame.save(CTM_DIR / "mega_preheat_flames.png")

    # 10. Compact Workstation emissive masks:
    # 10a. Seamless 16x16 horizontal energy waveform for Compact Controller LCD screen (x=4..11, y=4..11)
    c_wave = Image.new("RGBA", (16, 16), (255, 255, 255, 0))
    cwpx = c_wave.load()
    for x in range(16):
        pulse = 0.5 + 0.5 * math.sin((x / 16.0) * 2.0 * math.pi)
        cwpx[x, 5] = (255, 255, 255, clamp(85 + 165 * pulse))
        cwpx[x, 6] = (255, 255, 255, clamp(60 + 140 * pulse))
        pulse2 = 0.5 + 0.5 * math.sin(((x + 6) / 16.0) * 2.0 * math.pi)
        cwpx[x, 8] = (255, 255, 255, clamp(55 + 135 * pulse2))
        cwpx[x, 9] = (255, 255, 255, clamp(75 + 145 * pulse2))
        cwpx[x, 10] = (255, 255, 255, clamp(40 + 95 * pulse))
    c_wave.save(CTM_DIR / "compact_screen_wave.png")

    # 10b. Compact 2x2 face center hub diamond glow (16x16 centered soft glow cross)
    c_hub = Image.new("RGBA", (16, 16), (255, 255, 255, 0))
    chpx = c_hub.load()
    for y in range(16):
        for x in range(16):
            dist = abs(x - 7.5) + abs(y - 7.5)
            if dist <= 1.2:
                chpx[x, y] = (255, 255, 255, 250)
            elif dist <= 2.6:
                chpx[x, y] = (255, 255, 255, 165)
            elif dist <= 4.2:
                chpx[x, y] = (255, 255, 255, 75)
    c_hub.save(CTM_DIR / "compact_hub_glow.png")


def make_mega_core_working_anim(mask: int) -> Image.Image:
    """Creates a 16x256 vertical 16-frame animated strip scrolling continuously left -> right."""
    strip = Image.new("RGBA", (16, 16 * 16), (0, 0, 0, 0))
    for frame in range(16):
        strip.paste(make_mega_core_ctm_tile(mask, scroll_x=frame), (0, frame * 16))
    return strip


def make_mega_core_dock_overlays():
    """
    Smooth 3-px low-contrast neutral chamfered transition collar rendered on Mega Casings ONLY on edges
    directly touching a Mega Superconducting Core (dynamic temperature rim glow overlays the seam).
    """
    up_img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = up_img.load()
    for x in range(16):
        px[x, 0] = M_SLATE_LT
        px[x, 1] = M_SILVER_HI
        px[x, 2] = M_CERAMIC_SH

    up_img.save(CTM_DIR / "overlay_mega_dock_up.png")
    up_img.transpose(Image.ROTATE_270).save(CTM_DIR / "overlay_mega_dock_right.png")
    up_img.transpose(Image.ROTATE_180).save(CTM_DIR / "overlay_mega_dock_down.png")
    up_img.transpose(Image.ROTATE_90).save(CTM_DIR / "overlay_mega_dock_left.png")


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

    # 3. Mega Controller Wrap-Around Panoramic Visor (Front + Top seamless bridge!)
    # Formed overlays use clean neutral slate/glass recesses so MegaWorkstationRenderer's
    # live temperature-colored glow layer shines with pure, unmuddied color at every temperature.
    for working in (False, True):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = img.load()
        d = ImageDraw.Draw(img)
        d.rectangle([2, 0, 13, 3], fill=M_SLATE_MID)
        d.rectangle([3, 0, 12, 3], fill=M_SLATE_DARK)
        d.rectangle([4, 0, 11, 2], fill=M_INDIGO_SOFT)
        d.line([(5, 0), (10, 0)], fill=M_SLATE_LT)
        d.line([(6, 1), (9, 1)], fill=M_SILVER)

        d.rectangle([1, 3, 14, 14], fill=M_SLATE_MID)
        d.line([(1, 3), (14, 3)], fill=M_SILVER_HI)
        d.rectangle([2, 4, 13, 13], fill=M_INDIGO_SOFT)
        d.rectangle([3, 5, 12, 11], fill=M_GLASS_BG)
        d.rectangle([4, 6, 11, 10], outline=M_SLATE_DARK)
        d.rectangle([5, 7, 10, 9], fill=M_GLASS_HI)
        d.rectangle([6, 7, 9, 9], fill=M_SLATE_MID)

        px[3, 12] = M_SLATE_LT
        px[5, 12] = M_SLATE_LT
        px[10, 12] = M_SLATE_LT
        px[12, 12] = M_SLATE_LT
        d.line([(7, 13), (8, 13)], fill=M_SLATE_DARK)
        d.line([(7, 14), (8, 14)], fill=M_SLATE_DARK)
        d.line([(7, 15), (8, 15)], fill=M_SLATE_DARK)
        name = "overlay_mega_controller_working.png" if working else "overlay_mega_controller_idle.png"
        img.save(CTM_DIR / name)

        top_img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        td = ImageDraw.Draw(top_img)
        td.rectangle([2, 0, 13, 9], fill=M_SLATE_MID)
        td.rectangle([3, 0, 12, 8], fill=M_SLATE_DARK)
        td.rectangle([4, 0, 11, 7], fill=M_INDIGO_SOFT)
        td.rectangle([5, 2, 10, 6], fill=M_GLASS_BG)
        td.line([(5, 0), (10, 0)], fill=M_SLATE_LT)
        td.line([(6, 1), (9, 1)], fill=M_SILVER)
        td.rectangle([6, 3, 9, 5], fill=M_SLATE_MID)
        td.rectangle([5, 9, 10, 15], fill=M_SILVER_HI)
        td.rectangle([6, 9, 9, 15], fill=M_SLATE_MID)
        td.line([(7, 7), (7, 15)], fill=M_SLATE_DARK)
        td.line([(8, 7), (8, 15)], fill=M_SLATE_DARK)
        top_name = "overlay_mega_controller_top_working.png" if working else "overlay_mega_controller_top_idle.png"
        top_img.save(CTM_DIR / top_name)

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

    # Mega unformed blocks (keep crisp ice-cyan glow on standalone inventory icons!)
    m_base.save(BLOCK_DIR / "mega_casing.png")
    m_base.save(BLOCK_DIR / "mega_casing_port.png")
    m_core.save(BLOCK_DIR / "mega_core.png")
    def tint_mask(mask_name: str, rgb) -> Image.Image:
        src = Image.open(CTM_DIR / mask_name).convert("RGBA")
        out = Image.new("RGBA", src.size, (0, 0, 0, 0))
        sp, op = src.load(), out.load()
        for y in range(src.height):
            for x in range(src.width):
                a = sp[x, y][3]
                if a > 0:
                    op[x, y] = (rgb[0], rgb[1], rgb[2], a)
        return out
    mc_off = compose(m_base, "overlay_mega_controller_idle.png")
    mc_off.alpha_composite(tint_mask("mega_controller_visor_glow.png", (91, 200, 255)))
    mc_off.save(BLOCK_DIR / "mega_controller_off.png")
    mc_on = compose(m_base, "overlay_mega_controller_working.png")
    mc_on.alpha_composite(tint_mask("mega_controller_visor_glow.png", (185, 122, 255)))
    mc_on.save(BLOCK_DIR / "mega_controller_on.png")
    compose(m_base, "overlay_mega_interface.png").save(BLOCK_DIR / "mega_interface.png")
    compose(m_base, "overlay_input_hatch.png").save(BLOCK_DIR / "mega_input_hatch.png")
    compose(m_base, "overlay_output_hatch.png").save(BLOCK_DIR / "mega_output_hatch.png")


def generate_ctm_sets():
    mcmeta_text = '{\n  "animation": {\n    "frametime": 1\n  }\n}\n'
    for m in range(16):
        make_compact_ctm_tile(m).save(CTM_DIR / f"compact_casing_{m}.png")
        make_mega_casing_ctm_tile(m).save(CTM_DIR / f"mega_casing_{m}.png")
        make_mega_core_ctm_tile(m, scroll_x=0, formed_glass_only=True).save(CTM_DIR / f"mega_core_{m}.png")
        make_mega_core_working_anim(m).save(CTM_DIR / f"mega_core_working_{m}.png")
        (CTM_DIR / f"mega_core_working_{m}.png.mcmeta").write_text(mcmeta_text, encoding="utf-8")
    make_mega_flow_emissive_masks()
    make_mega_core_dock_overlays()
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
    y_off = 18 if is_mega else 0
    W, H = 248, 214 + y_off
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

    if is_mega:
        # Dynamic N+1 upgrade module bay (2x9 viewport + auto-scroll): draw clean PCB backplane; slots render live in UI!
        draw_bevel_box(draw, 6, 84, 166, 56, fill=(46, 50, 66, 255), tl=DARK_INNER_SH, br=HI)
        draw.line([(9, 107), (168, 107)], fill=ACCENT_DIM)
        draw.line([(9, 127), (168, 127)], fill=ACCENT_DIM)
        draw.line([(9, 117), (168, 117)], fill=(58, 63, 84, 255))
    else:
        draw_bevel_box(draw, 7, 84, 164, 38, fill=(46, 50, 66, 255), tl=DARK_INNER_SH, br=HI)
        draw.line([(10, 108), (167, 108)], fill=ACCENT_DIM)
        draw.line([(10, 111), (167, 111)], fill=(64, 70, 92, 255))
        draw.line([(24, 106), (78, 106)], fill=ACCENT)
        draw.line([(100, 106), (154, 106)], fill=ACCENT)
        draw_dark_slot(draw, 80, 100, ACCENT)

    draw_bevel_box(draw, 176, 26, 65, 48, fill=PANEL_MID, tl=SH, br=HI)

    # Right Mid Telemetry Strip (x = 176..241), height stretches by +y_off on Mega
    strip_h = 48 + y_off
    bar_bottom = 123 + y_off
    draw_bevel_box(draw, 177, 78, 10, strip_h, fill=(142, 148, 168, 255), tl=(74, 78, 98, 255), br=HI)
    draw.rectangle([179, 80, 184, bar_bottom], fill=(42, 46, 62, 255))
    for ty in range(84, bar_bottom - 1, 6):
        draw.line([(183, ty), (184, ty)], fill=(210, 214, 228, 255))

    draw_bevel_box(draw, 189, 78, 10, strip_h, fill=(142, 148, 168, 255), tl=(74, 78, 98, 255), br=HI)
    draw.rectangle([191, 80, 196, bar_bottom], fill=(32, 36, 54, 255))
    for ty in range(84, bar_bottom - 1, 6):
        draw.line([(195, ty), (196, ty)], fill=(190, 210, 240, 255))

    draw_bevel_box(draw, 201, 78, 18, strip_h, fill=(138, 144, 164, 255), tl=(74, 78, 98, 255), br=HI)
    for ty in range(84, bar_bottom + 1, 6):
        draw.line([(213, ty), (216, ty)], fill=(230, 232, 242, 255))

    draw_bevel_box(draw, 221, 78, 18, strip_h, fill=(138, 144, 164, 255), tl=(74, 78, 98, 255), br=HI)
    for ty in range(84, bar_bottom + 1, 6):
        draw.line([(233, ty), (236, ty)], fill=(230, 232, 242, 255))

    pin_y = 126 + y_off
    draw.rectangle([181, pin_y, 182, pin_y + 4], fill=SH)
    draw.rectangle([193, pin_y, 194, pin_y + 4], fill=SH)
    draw.rectangle([209, pin_y, 210, pin_y + 4], fill=SH)
    draw.rectangle([229, pin_y, 230, pin_y + 4], fill=SH)

    for row in range(3):
        for col in range(9):
            draw_ae_slot(draw, 7 + col * 18, 131 + y_off + row * 18)
    for col in range(9):
        draw_ae_slot(draw, 7 + col * 18, 189 + y_off)

    draw_bevel_box(draw, 176, 131 + y_off, 65, 76, fill=(142, 146, 166, 255), tl=(74, 78, 98, 255), br=HI)
    for idx in range(3):
        ry = 133 + y_off + idx * 24
        draw_bevel_box(draw, 178, ry, 55, 23, fill=(128, 132, 152, 255), tl=(86, 90, 110, 255), br=(176, 180, 198, 255))
    draw_bevel_box(draw, 235, 133 + y_off, 4, 71, fill=(72, 76, 94, 255), tl=(44, 46, 60, 255), br=(186, 190, 208, 255))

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
