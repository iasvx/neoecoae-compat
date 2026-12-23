import math
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "neoecoae_compat" / "textures"
CTM_DIR = ROOT / "block" / "ctm"
GUI_DIR = ROOT / "gui"
CTM_DIR.mkdir(parents=True, exist_ok=True)
GUI_DIR.mkdir(parents=True, exist_ok=True)


def clamp(v):
    return max(0, min(255, int(v)))


def shade(rgb, delta):
    return (clamp(rgb[0] + delta), clamp(rgb[1] + delta), clamp(rgb[2] + delta), 255)


def make_ctm_tile(mask: int, base_rgb, border_rgb, accent_rgb, inner_pattern="panel"):
    up = bool(mask & 1)
    right = bool(mask & 2)
    down = bool(mask & 4)
    left = bool(mask & 8)

    img = Image.new("RGBA", (16, 16), (*base_rgb, 255))
    px = img.load()

    for y in range(16):
        for x in range(16):
            if inner_pattern == "core":
                cx, cy = abs(x - 7.5), abs(y - 7.5)
                dist = math.hypot(cx, cy)
                if x in (7, 8) or y in (7, 8):
                    px[x, y] = (*accent_rgb, 255)
                elif dist < 4.5:
                    t = 1.0 - dist / 4.5
                    px[x, y] = (
                        clamp(base_rgb[0] * (1 - t) + accent_rgb[0] * t),
                        clamp(base_rgb[1] * (1 - t) + accent_rgb[1] * t),
                        clamp(base_rgb[2] * (1 - t) + accent_rgb[2] * t),
                        255,
                    )
                else:
                    n = ((x * 5 + y * 3) % 4) * 3 - 4
                    px[x, y] = shade(base_rgb, n)
            else:
                n = ((x * 7 + y * 13) % 5) * 2 - 4
                if y in (4, 11) and x % 4 == 0:
                    n -= 6
                px[x, y] = shade(base_rgb, n)

    if inner_pattern == "mega":
        if up:
            for y in range(0, 8):
                px[7, y] = shade(accent_rgb, -35)
                px[8, y] = shade(accent_rgb, -35)
        if down:
            for y in range(8, 16):
                px[7, y] = shade(accent_rgb, -35)
                px[8, y] = shade(accent_rgb, -35)
        if left:
            for x in range(0, 8):
                px[x, 7] = shade(accent_rgb, -35)
                px[x, 8] = shade(accent_rgb, -35)
        if right:
            for x in range(8, 16):
                px[x, 7] = shade(accent_rgb, -35)
                px[x, 8] = shade(accent_rgb, -35)

    dark_border = shade(border_rgb, -28)
    light_bevel = shade(border_rgb, +24)
    glow = (*accent_rgb, 255)

    x0 = 0 if left else 2
    x1 = 15 if right else 13
    y0 = 0 if up else 2
    y1 = 15 if down else 13
    if not up:
        for x in range(16):
            px[x, 0] = dark_border
            px[x, 1] = light_bevel
            if x0 <= x <= x1:
                px[x, 2] = glow
    if not down:
        for x in range(16):
            px[x, 15] = dark_border
            px[x, 14] = shade(border_rgb, -12)
            if x0 <= x <= x1:
                px[x, 13] = glow
    if not left:
        for y in range(16):
            px[0, y] = dark_border
            px[1, y] = light_bevel
            if y0 <= y <= y1:
                px[2, y] = glow
    if not right:
        for y in range(16):
            px[15, y] = dark_border
            px[14, y] = shade(border_rgb, -12)
            if y0 <= y <= y1:
                px[13, y] = glow

    corners = [
        (not up and not left, 0, 0),
        (not up and not right, 14, 0),
        (not down and not left, 0, 14),
        (not down and not right, 14, 14),
    ]
    for cond, cx, cy in corners:
        if cond:
            px[cx, cy] = dark_border
            px[cx + 1, cy] = dark_border
            px[cx, cy + 1] = dark_border
            px[cx + 1, cy + 1] = glow

    if up and left:
        px[0, 0] = shade(base_rgb, -6)
    if up and right:
        px[15, 0] = shade(base_rgb, -6)
    if down and left:
        px[0, 15] = shade(base_rgb, -6)
    if down and right:
        px[15, 15] = shade(base_rgb, -6)

    return img


def make_functional_overlays():
    """
    Transparent 16x16 cutout overlays drawn ONLY in the center area (3..12) so the
    underlying seamless CTM outer border & continuous glow strip remain 100% intact!
    """
    # 1. Compact Controller Screen (idle & working)
    for working in (False, True):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        d.rectangle([3, 3, 12, 12], fill=(38, 44, 58, 255))
        d.rectangle([4, 4, 11, 11], fill=(20, 26, 36, 255))
        accent = (82, 255, 186, 255) if working else (44, 178, 134, 255)
        d.rectangle([5, 5, 10, 6], fill=accent)
        d.rectangle([5, 8, 8, 9], fill=(120, 224, 255, 255) if working else (72, 124, 148, 255))
        d.point((10, 9), fill=(255, 210, 80, 255) if working else (90, 100, 116, 255))
        d.rectangle([5, 10, 10, 10], fill=(42, 82, 92, 255))
        name = "overlay_compact_controller_working.png" if working else "overlay_compact_controller_idle.png"
        img.save(CTM_DIR / name)

    # 2. Mega Controller Quantum Core Monitor (idle & working)
    for working in (False, True):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        d.rectangle([3, 3, 12, 12], fill=(24, 24, 38, 255))
        d.rectangle([4, 4, 11, 11], fill=(16, 14, 28, 255))
        ring = (204, 126, 255, 255) if working else (142, 82, 218, 255)
        core = (112, 244, 255, 255) if working else (72, 174, 224, 255)
        d.rectangle([5, 5, 10, 10], outline=ring)
        d.rectangle([6, 6, 9, 9], fill=core)
        d.rectangle([7, 7, 8, 8], fill=(245, 252, 255, 255) if working else (190, 232, 255, 255))
        name = "overlay_mega_controller_working.png" if working else "overlay_mega_controller_idle.png"
        img.save(CTM_DIR / name)

    # 3. Compact & Mega Pattern Bus AE2 Faceplate Overlays
    for is_mega in (False, True):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        frame = (44, 46, 64, 255) if is_mega else (92, 102, 118, 255)
        inner = (26, 28, 42, 255) if is_mega else (42, 48, 62, 255)
        glow = (176, 112, 255, 255) if is_mega else (64, 222, 172, 255)
        d.rectangle([3, 3, 12, 12], fill=frame)
        d.rectangle([4, 4, 11, 11], fill=inner)
        # 4 AE2 Fluix/Quantum connector pins + center pattern grid
        for px_c, py_c in [(5, 5), (10, 5), (5, 10), (10, 10)]:
            d.point((px_c, py_c), fill=glow)
        d.rectangle([6, 6, 9, 9], fill=(104, 216, 255, 255))
        d.rectangle([7, 7, 8, 8], fill=(235, 248, 255, 255))
        name = "overlay_mega_interface.png" if is_mega else "overlay_compact_interface.png"
        img.save(CTM_DIR / name)

    # 4. Input Hatch (Blue Coolant Port) & Output Hatch (Amber/Orange Hot Coolant Port)
    for is_input in (True, False):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        rim = (52, 62, 82, 255)
        inner = (20, 26, 38, 255)
        port_color = (56, 186, 255, 255) if is_input else (255, 152, 56, 255)
        port_hi = (168, 232, 255, 255) if is_input else (255, 218, 148, 255)
        d.rectangle([4, 4, 11, 11], fill=rim)
        d.rectangle([5, 5, 10, 10], fill=inner)
        d.rectangle([6, 6, 9, 9], fill=port_color)
        d.rectangle([7, 7, 8, 8], fill=port_hi)
        # Arrow chevrons indicating in/out
        if is_input:
            d.line([(7, 4), (8, 4)], fill=port_hi)
        else:
            d.line([(7, 11), (8, 11)], fill=port_hi)
        name = "overlay_input_hatch.png" if is_input else "overlay_output_hatch.png"
        img.save(CTM_DIR / name)

    # 5. Smart Cooling Module Vent & Thermometer Cutout Overlay (when embedded in Compact/Mega CTM hull)
    sc = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sc)
    sd.rectangle([3, 3, 12, 12], fill=(40, 52, 72, 255))
    sd.rectangle([4, 4, 11, 11], fill=(18, 28, 44, 255))
    # Crisp cyan cryo-snowflake / cooling fins
    ice = (96, 232, 255, 255)
    ice_hi = (210, 248, 255, 255)
    sd.line([(7, 5), (7, 10)], fill=ice)
    sd.line([(8, 5), (8, 10)], fill=ice)
    sd.line([(5, 7), (10, 7)], fill=ice)
    sd.line([(5, 8), (10, 8)], fill=ice)
    for px_c, py_c in [(5, 5), (10, 5), (5, 10), (10, 10)]:
        sd.point((px_c, py_c), fill=ice)
    sd.rectangle([7, 7, 8, 8], fill=ice_hi)
    sc.save(CTM_DIR / "overlay_smart_cooling.png")


def generate_ctm_sets():
    for m in range(16):
        make_ctm_tile(m, (176, 184, 198), (108, 118, 136), (54, 212, 160), "compact").save(
            CTM_DIR / f"compact_casing_{m}.png"
        )
        make_ctm_tile(m, (46, 48, 66), (82, 86, 114), (166, 98, 255), "mega").save(
            CTM_DIR / f"mega_casing_{m}.png"
        )
        make_ctm_tile(m, (28, 36, 62), (66, 84, 128), (86, 224, 255), "core").save(
            CTM_DIR / f"mega_core_{m}.png"
        )
    make_functional_overlays()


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

    # Outer ECO panel
    draw_bevel_box(draw, 0, 0, W, H, fill=BODY, tl=HI, br=SH, outline=OUTLINE)
    draw.line([(2, 2), (W - 4, 2)], fill=(230, 231, 240, 255))
    draw.line([(2, 2), (2, H - 4)], fill=(230, 231, 240, 255))

    # Top-left machined tier emblem
    draw_bevel_box(draw, 6, 5, 16, 16, fill=(138, 142, 162, 255), tl=(82, 86, 108, 255), br=(228, 230, 242, 255))
    draw.rectangle([9, 8, 18, 17], fill=(42, 46, 64, 255))
    draw.rectangle([11, 10, 16, 15], fill=ACCENT)
    draw.rectangle([13, 12, 14, 13], fill=(240, 250, 255, 255))

    # Stepped ECO header rail
    draw.line([(26, 20), (150, 20)], fill=SH)
    draw.line([(150, 20), (158, 12)], fill=SH)
    draw.line([(158, 12), (238, 12)], fill=SH)
    draw.line([(26, 21), (151, 21)], fill=HI)
    draw.line([(151, 21), (159, 13)], fill=HI)
    draw.line([(159, 13), (238, 13)], fill=HI)
    draw.line([(26, 19), (74, 19)], fill=ACCENT)

    # ---- Left Telemetry Display Screen (x=7, y=26, w=164, h=54) ----
    draw_bevel_box(draw, 7, 26, 164, 54, fill=DARK_SCREEN, tl=DARK_INNER_SH, br=HI)
    for sy in range(30, 78, 4):
        draw.line([(9, sy), (168, sy)], fill=(40, 44, 60, 255))
    draw.rectangle([8, 27, 169, 28], fill=ACCENT)

    # ECO-style Parallelism Occupancy Bar Track (x=12, y=54, w=154, h=10) with chevron texture
    draw_bevel_box(draw, 12, 54, 154, 10, fill=(26, 29, 44, 255), tl=(12, 14, 22, 255), br=(74, 78, 102, 255))
    for cx in range(15, 162, 6):
        draw.line([(cx, 56), (cx + 2, 58)], fill=(44, 49, 70, 255))
        draw.line([(cx + 2, 59), (cx, 61)], fill=(44, 49, 70, 255))

    # ---- Upgrade Module Bay (x=7, y=84, w=164, h=38) ----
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

    # ---- Right Top: Toggle Controls Panel (x=176, y=26, w=65, h=48) ----
    draw_bevel_box(draw, 176, 26, 65, 48, fill=PANEL_MID, tl=SH, br=HI)

    # ---- Right Mid: Thermometer + Dual Fluid Tanks (x=176, y=78, w=65, h=48) ----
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

    # ---- Bottom Left: Player Inventory (9x3 + 9x1) ----
    for row in range(3):
        for col in range(9):
            draw_ae_slot(draw, 7 + col * 18, 131 + row * 18)
    for col in range(9):
        draw_ae_slot(draw, 7 + col * 18, 189)

    # ---- Bottom Right: ECO 3-Row Scrollable Task Queue Viewport (x=176, y=131, w=65, h=76) ----
    draw_bevel_box(draw, 176, 131, 65, 76, fill=(142, 146, 166, 255), tl=(74, 78, 98, 255), br=HI)
    # 3 task row backgrounds (55px wide x 23px tall each at x=178, y=133/157/181)
    for idx in range(3):
        ry = 133 + idx * 24
        draw_bevel_box(draw, 178, ry, 55, 23, fill=(128, 132, 152, 255), tl=(86, 90, 110, 255), br=(176, 180, 198, 255))
    # Thin scrollbar track on right (x=235, y=133, w=4, h=71)
    draw_bevel_box(draw, 235, 133, 4, 71, fill=(72, 76, 94, 255), tl=(44, 46, 60, 255), br=(186, 190, 208, 255))

    img.save(GUI_DIR / filename)


def generate_hatch_gui():
    """176x168 ECO-style Fluid Hatch GUI with tank frame, upgrade card slot, and player inventory."""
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

    # Header divider
    draw.line([(7, 19), (168, 19)], fill=SH)
    draw.line([(7, 20), (168, 20)], fill=HI)

    # Left fluid tank frame (x=14, y=25, w=24, h=52 -> inner 22x50 at 15,26)
    draw_bevel_box(draw, 14, 25, 24, 52, fill=(138, 144, 164, 255), tl=(74, 78, 98, 255), br=HI)
    for ty in range(31, 74, 6):
        draw.line([(32, ty), (36, ty)], fill=(230, 232, 242, 255))

    # Center control panel (x=44, y=25, w=94, h=52)
    draw_bevel_box(draw, 44, 25, 94, 52, fill=PANEL_MID, tl=SH, br=HI)

    # Right upgrade card slot panel (x=144, y=25, w=24, h=52)
    draw_bevel_box(draw, 144, 25, 24, 52, fill=PANEL_MID, tl=SH, br=HI)
    draw_ae_slot(draw, 147, 30)  # Upgrade card slot at (148, 31)
    draw_ae_slot(draw, 147, 52)  # Secondary ghost filter slot / indicator at (148, 53)

    # Player inventory (9x3 at x=7, y=85; hotbar at x=7, y=143)
    for row in range(3):
        for col in range(9):
            draw_ae_slot(draw, 7 + col * 18, 85 + row * 18)
    for col in range(9):
        draw_ae_slot(draw, 7 + col * 18, 143)

    img.save(GUI_DIR / "tiered_hatch_gui.png")


if __name__ == "__main__":
    generate_ctm_sets()
    generate_gui_atlas("tiered_workstation_compact.png", is_mega=False)
    generate_gui_atlas("tiered_workstation_mega.png", is_mega=True)
    generate_hatch_gui()
    print("Generated 48 CTM + 8 functional overlays + 2 controller GUI + 1 hatch GUI!")
