"""Membuat ikon World of Daxia (adaptive icon + ikon lama) dengan Pillow.
Jalankan:  python3 design/make_icon.py   (hasil ke app/src/main/res/mipmap-*)"""
import math, random, os
from PIL import Image, ImageDraw, ImageFilter, ImageChops

S = 2048  # kanvas kerja (diperkecil ke 1024 untuk kualitas tepi halus)

def lerp(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

def background():
    im = Image.new("RGB", (S, S))
    d = ImageDraw.Draw(im)
    stops = [(0, (14, 8, 38)), (.38, (52, 24, 104)), (.66, (140, 52, 128)), (.84, (232, 108, 112)), (1, (255, 176, 110))]
    for y in range(S):
        t = y / (S - 1)
        for i in range(len(stops) - 1):
            if stops[i][0] <= t <= stops[i + 1][0]:
                u = (t - stops[i][0]) / (stops[i + 1][0] - stops[i][0])
                d.line([(0, y), (S, y)], fill=lerp(stops[i][1], stops[i + 1][1], u))
                break
    im = im.convert("RGBA")
    rnd = random.Random(7)
    st = Image.new("RGBA", (S, S), (0, 0, 0, 0)); sd = ImageDraw.Draw(st)
    for _ in range(90):
        x, y = rnd.randint(0, S), rnd.randint(0, int(S * .55))
        r = rnd.choice([3, 4, 5, 7]); a = rnd.randint(140, 255)
        sd.ellipse([x - r, y - r, x + r, y + r], fill=(255, 240, 210, a))
    im = Image.alpha_composite(im, st.filter(ImageFilter.GaussianBlur(1.2)))
    # bukit & desa (siluet)
    hill = Image.new("RGBA", (S, S), (0, 0, 0, 0)); hd = ImageDraw.Draw(hill)
    def ridge(base, amp, ph, col):
        pts = [(0, S)]
        for x in range(0, S + 16, 16):
            pts.append((x, base + amp * math.sin(x / S * 5.2 + ph) + amp * .5 * math.sin(x / S * 11 + ph * 2)))
        pts.append((S, S)); hd.polygon(pts, fill=col)
    ridge(S * .74, 70, 0.4, (70, 34, 120, 255))
    ridge(S * .82, 60, 2.1, (40, 20, 84, 255))
    ridge(S * .90, 40, 4.0, (22, 12, 52, 255))
    im = Image.alpha_composite(im, hill)
    hs = Image.new("RGBA", (S, S), (0, 0, 0, 0)); hd = ImageDraw.Draw(hs)
    for cx, w, h, y0 in [(430, 190, 130, 1700), (730, 150, 110, 1740), (1010, 210, 150, 1720), (1330, 160, 120, 1745), (1600, 190, 135, 1705)]:
        hd.rectangle([cx - w // 2, y0 - h, cx + w // 2, y0 + 400], fill=(16, 9, 40, 255))
        hd.polygon([(cx - w // 2 - 14, y0 - h), (cx, y0 - h - int(w * .5)), (cx + w // 2 + 14, y0 - h)], fill=(16, 9, 40, 255))
        ww = int(w * .22)
        hd.rectangle([cx - ww // 2, y0 - h + 34, cx + ww // 2, y0 - h + 34 + ww], fill=(255, 196, 92, 255))
    glow = hs.filter(ImageFilter.GaussianBlur(10))
    im = Image.alpha_composite(im, hs)
    return im

def crystal():
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    cx, cy = S // 2, int(S * .42)
    H, W = 960, 640
    top = (cx, cy - H // 2); bot = (cx, cy + H // 2)
    ul = (cx - W // 2, cy - H * .12); ur = (cx + W // 2, cy - H * .12)
    ll = (cx - W * .36, cy + H * .06); lr = (cx + W * .36, cy + H * .06)
    mid_t = (cx, cy - H * .10)
    # aura
    aura = Image.new("RGBA", (S, S), (0, 0, 0, 0)); ad = ImageDraw.Draw(aura)
    for r, a in [(760, 40), (600, 70), (460, 110)]:
        ad.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(255, 190, 80, a))
    im = Image.alpha_composite(im, aura.filter(ImageFilter.GaussianBlur(120)))
    # sinar
    rays = Image.new("RGBA", (S, S), (0, 0, 0, 0)); rd = ImageDraw.Draw(rays)
    for k in range(10):
        ang = math.radians(-90 + (k - 4.5) * 17)
        L = 1000
        p1 = (cx + math.cos(ang - .05) * L, cy + math.sin(ang - .05) * L)
        p2 = (cx + math.cos(ang + .05) * L, cy + math.sin(ang + .05) * L)
        rd.polygon([(cx, cy), p1, p2], fill=(255, 220, 140, 34))
    im = Image.alpha_composite(im, rays.filter(ImageFilter.GaussianBlur(14)))
    shape = Image.new("RGBA", (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(shape)
    faces = [
        ([top, ul, mid_t], (255, 244, 176)),
        ([top, mid_t, ur], (255, 214, 96)),
        ([ul, mid_t, (cx, cy + H * .02), ll], (255, 200, 72)),
        ([ur, mid_t, (cx, cy + H * .02), lr], (236, 158, 36)),
        ([ll, (cx, cy + H * .02), bot], (232, 150, 34)),
        ([lr, (cx, cy + H * .02), bot], (176, 94, 18)),
    ]
    for pts, col in faces:
        d.polygon(pts, fill=col + (255,))
    # gradasi halus di atas faset
    gr = Image.new("RGBA", (S, S), (0, 0, 0, 0)); gd = ImageDraw.Draw(gr)
    for y in range(int(top[1]), int(bot[1])):
        t = (y - top[1]) / (bot[1] - top[1])
        gd.line([(0, y), (S, y)], fill=(255, 255, 255, int(70 * (1 - t))) if t < .5 else (60, 20, 0, int(80 * (t - .5) * 2)))
    mask = shape.split()[3]
    gr.putalpha(ImageChops.multiply(gr.split()[3], mask))
    shape = Image.alpha_composite(shape, gr)
    # garis tepi faset
    ed = ImageDraw.Draw(shape)
    line = (120, 58, 8, 200)
    for a, b in [(top, ul), (top, ur), (ul, ll), (ur, lr), (ll, bot), (lr, bot), (top, mid_t), (ul, mid_t), (ur, mid_t), (mid_t, (cx, cy + H * .02)), (ll, (cx, cy + H * .02)), (lr, (cx, cy + H * .02)), ((cx, cy + H * .02), bot)]:
        ed.line([a, b], fill=line, width=9)
    ed.polygon([top, ur, lr, bot, ll, ul], outline=(90, 40, 6, 255))
    ed.line([top, ur, lr, bot, ll, ul, top], fill=(90, 40, 6, 255), width=14, joint="curve")
    # kilau
    sp = Image.new("RGBA", (S, S), (0, 0, 0, 0)); spd = ImageDraw.Draw(sp)
    spd.polygon([(cx - 210, cy - 250), (cx - 150, cy - 300), (cx - 90, cy - 150), (cx - 150, cy - 110)], fill=(255, 255, 255, 120))
    spd.ellipse([cx - 70, cy - 330, cx - 30, cy - 290], fill=(255, 255, 255, 200))
    shape = Image.alpha_composite(shape, sp.filter(ImageFilter.GaussianBlur(5)))
    im = Image.alpha_composite(im, shape)
    # bintang kilau 4 sudut
    st = Image.new("RGBA", (S, S), (0, 0, 0, 0)); sd = ImageDraw.Draw(st)
    def star(x, y, r, a=255):
        sd.polygon([(x, y - r), (x + r * .16, y - r * .16), (x + r, y), (x + r * .16, y + r * .16), (x, y + r), (x - r * .16, y + r * .16), (x - r, y), (x - r * .16, y - r * .16)], fill=(255, 250, 220, a))
    star(cx + 400, cy - 330, 110); star(cx - 430, cy + 120, 76, 230); star(cx + 330, cy + 330, 60, 210)
    im = Image.alpha_composite(im, st.filter(ImageFilter.GaussianBlur(1.2)))
    return im

def down(im, n): return im.resize((n, n), Image.LANCZOS)

def mask_shape(n, kind):
    m = Image.new("L", (n * 4, n * 4), 0); d = ImageDraw.Draw(m)
    if kind == "round": d.ellipse([0, 0, n * 4 - 1, n * 4 - 1], fill=255)
    else: d.rounded_rectangle([0, 0, n * 4 - 1, n * 4 - 1], radius=int(n * 4 * .22), fill=255)
    return m.resize((n, n), Image.LANCZOS)

if __name__ == "__main__":
    here = os.path.dirname(os.path.abspath(__file__))
    res = os.path.join(here, "..", "app", "src", "main", "res")
    bg, fg = background(), crystal()
    full = Image.alpha_composite(bg, fg)
    down(full, 1024).save(os.path.join(here, "icon-v3.4-preview.png"))
    # ikon toko / README 512
    down(full, 512).save(os.path.join(here, "icon-v3.4-512.png"))
    dens = {"mdpi": (48, 108), "hdpi": (72, 162), "xhdpi": (96, 216), "xxhdpi": (144, 324), "xxxhdpi": (192, 432)}
    for name, (leg, ad) in dens.items():
        d = os.path.join(res, f"mipmap-{name}"); os.makedirs(d, exist_ok=True)
        down(fg, ad).save(os.path.join(d, "ic_launcher_foreground.png"))
        down(bg, ad).convert("RGB").save(os.path.join(d, "ic_launcher_background.png"))
        # ikon lama: komposisi penuh dipotong ke area aman, supaya kristal tidak terlalu kecil
        crop = full.crop((int(S * .12), int(S * .12), int(S * .88), int(S * .88)))
        for kind, fn in [("square", "ic_launcher.png"), ("round", "ic_launcher_round.png")]:
            ic = down(crop, leg); out = Image.new("RGBA", (leg, leg), (0, 0, 0, 0)); out.paste(ic, (0, 0), mask_shape(leg, kind))
            out.save(os.path.join(d, fn))
    os.makedirs(os.path.join(res, "mipmap-anydpi-v26"), exist_ok=True)
    for fn in ["ic_launcher.xml", "ic_launcher_round.xml"]:
        open(os.path.join(res, "mipmap-anydpi-v26", fn), "w").write(
            '<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
            '    <background android:drawable="@mipmap/ic_launcher_background" />\n'
            '    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n</adaptive-icon>\n')
    print("ikon selesai")
