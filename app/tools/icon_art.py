#!/usr/bin/env python3
"""Draws the Prism app icon layers (432x432 = 108dp @4x): background, foreground, monochrome."""
import math, sys
from PIL import Image, ImageDraw, ImageFilter, ImageChops
import numpy as np

S = 4          # supersample
N = 432 * S
OUT = sys.argv[1]

def P(x, y): return (x * S, y * S)

def gradient(c0, c1, angle_deg):
    a = math.radians(angle_deg)
    yy, xx = np.mgrid[0:N, 0:N].astype(np.float32)
    t = ((xx - N / 2) * math.cos(a) + (yy - N / 2) * math.sin(a)) / N + 0.5
    t = np.clip(t, 0, 1)[..., None]
    c0 = np.array(c0, np.float32); c1 = np.array(c1, np.float32)
    return Image.fromarray((c0 * (1 - t) + c1 * t).astype(np.uint8), "RGB").convert("RGBA")

def gradient_stops(stops, angle_deg, pts):
    """stops: [(t, (r,g,b)), ...] along the given direction, spanning the extent of pts."""
    a = math.radians(angle_deg)
    ca, sa = math.cos(a), math.sin(a)
    proj = [(x * S) * ca + (y * S) * sa for x, y in pts]
    lo, hi = min(proj), max(proj)
    yy, xx = np.mgrid[0:N, 0:N].astype(np.float32)
    t = np.clip((xx * ca + yy * sa - lo) / (hi - lo), 0, 1)
    out = np.zeros((N, N, 3), np.float32)
    ts = [x[0] for x in stops]
    for ch in range(3):
        out[..., ch] = np.interp(t, ts, [x[1][ch] for x in stops])
    return Image.fromarray(out.astype(np.uint8), "RGB").convert("RGBA")

def radial(cx, cy, r, color, alpha):
    yy, xx = np.mgrid[0:N, 0:N].astype(np.float32)
    d = np.sqrt((xx - cx * S) ** 2 + (yy - cy * S) ** 2) / (r * S)
    a = np.clip(1 - d, 0, 1) ** 2 * alpha
    arr = np.zeros((N, N, 4), np.uint8)
    arr[..., 0], arr[..., 1], arr[..., 2] = color
    arr[..., 3] = (a * 255).astype(np.uint8)
    return Image.fromarray(arr, "RGBA")

def rounded(mask, px):
    m = mask.filter(ImageFilter.GaussianBlur(px * S))
    return m.point(lambda v: 255 if v > 128 else 0).filter(ImageFilter.GaussianBlur(0.8 * S))

T, L, R = (216, 104), (110, 288), (322, 288)
C = ((T[0] + L[0] + R[0]) / 3.0, (T[1] + L[1] + R[1]) / 3.0)

def poly_mask(pts):
    m = Image.new("L", (N, N), 0)
    ImageDraw.Draw(m).polygon([P(*p) for p in pts], fill=255)
    return m

def tri_mask():
    return rounded(poly_mask([T, L, R]), 9)

# one continuous spectrum across the whole prism; facets differ only in light and shade
SPECTRUM = [(0.00, (84, 230, 255)), (0.28, (74, 132, 255)), (0.52, (150, 100, 255)),
            (0.76, (255, 92, 190)), (1.00, (255, 160, 96))]
SHADE = [([T, L, C], (255, 255, 255), 0.14), ([T, R, C], (255, 255, 255), 0.0), ([L, R, C], (10, 8, 40), 0.18)]

def foreground():
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    mask = tri_mask()
    sh = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    sh.putalpha(mask.filter(ImageFilter.GaussianBlur(12 * S)).point(lambda v: int(v * 0.5)))
    img = Image.alpha_composite(img, ImageChops.offset(sh, 0, 9 * S))
    # the spectrum, running bottom-left to top-right
    g = gradient_stops(SPECTRUM, -35, [T, L, R])
    g.putalpha(mask.point(lambda v: int(v * 0.92)))
    img = Image.alpha_composite(img, g)
    # soft inner glow toward the centre
    glow = radial(C[0], C[1] + 6, 125, (255, 255, 255), 0.30)
    glow.putalpha(ImageChops.multiply(glow.getchannel("A"), mask))
    img = Image.alpha_composite(img, glow)
    # facet light and shade
    for pts, col, amt in SHADE:
        if amt <= 0: continue
        fl = Image.new("RGBA", (N, N), col + (0,))
        fl.putalpha(ImageChops.multiply(poly_mask(pts), mask).point(lambda v, a=amt: int(v * a)))
        img = Image.alpha_composite(img, fl.filter(ImageFilter.GaussianBlur(1.5 * S)))
    # facet seams
    seams = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    sd = ImageDraw.Draw(seams)
    for v in (T, L, R):
        sd.line([P(*C), P(*v)], fill=(255, 255, 255, 110), width=int(2.6 * S))
    seams.putalpha(ImageChops.multiply(seams.getchannel("A"), mask))
    img = Image.alpha_composite(img, seams.filter(ImageFilter.GaussianBlur(0.7 * S)))
    # glassy sheen: bright top fading out
    yy = np.mgrid[0:N, 0:N][0].astype(np.float32) / N
    t = np.clip((yy - T[1] / 432.0) / ((L[1] - T[1]) / 432.0), 0, 1)
    sheen = np.zeros((N, N, 4), np.uint8)
    sheen[..., :3] = 255
    sheen[..., 3] = (np.clip(0.34 - 0.55 * t, 0, 1) * 255).astype(np.uint8)
    sheen = Image.fromarray(sheen, "RGBA")
    sheen.putalpha(ImageChops.multiply(sheen.getchannel("A"), mask))
    img = Image.alpha_composite(img, sheen)
    # glass rim: bright upper-left, faint lower-right
    edge = ImageChops.subtract(mask, mask.filter(ImageFilter.MinFilter(int(5 * S) | 1)))
    xx = np.mgrid[0:N, 0:N][1].astype(np.float32) / N
    yg = np.mgrid[0:N, 0:N][0].astype(np.float32) / N
    g = np.clip(1.2 - (xx + yg) * 0.9, 0.3, 1)
    rim = np.zeros((N, N, 4), np.uint8)
    rim[..., :3] = 255
    rim[..., 3] = (g * 255).astype(np.uint8)
    rim = Image.fromarray(rim, "RGBA")
    rim.putalpha(ImageChops.multiply(rim.getchannel("A"), edge))
    img = Image.alpha_composite(img, rim)
    return img.resize((432, 432), Image.LANCZOS)

def background():
    img = gradient((38, 34, 96), (8, 9, 22), 62)
    img = Image.alpha_composite(img, radial(300, 250, 200, (96, 70, 230), 0.55))
    img = Image.alpha_composite(img, radial(110, 90, 160, (70, 120, 255), 0.22))
    return img.resize((432, 432), Image.LANCZOS)

def mono():
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    m = tri_mask()
    outline = ImageChops.subtract(m, m.filter(ImageFilter.MinFilter(int(12 * S) | 1)))
    white = Image.new("RGBA", (N, N), (255, 255, 255, 255))
    white.putalpha(outline)
    img = Image.alpha_composite(img, white)
    d = ImageDraw.Draw(img)
    for v in (T, L, R):
        d.line([P(*C), P(*v)], fill=(255, 255, 255, 255), width=int(9 * S))
    return img.resize((432, 432), Image.LANCZOS)

background().save(OUT + "/prism_bg.png", optimize=True)
foreground().save(OUT + "/prism_fg.png", optimize=True)
mono().save(OUT + "/prism_mono.png", optimize=True)

# preview with a squircle-ish mask
bg, fg = background(), foreground()
comp = Image.alpha_composite(bg, fg)
m = Image.new("L", (432, 432), 0)
ImageDraw.Draw(m).rounded_rectangle((36, 36, 396, 396), radius=110, fill=255)
prev = Image.new("RGBA", (432, 432), (60, 60, 60, 255)); prev.paste(comp, (0, 0), m)
prev.save(OUT + "/../preview.png")
