"""Nudge promo renderer, version 2: modern motion design (no zooming).

Every frame is drawn with Pillow from full-resolution screenshots.
Ideas used: kinetic headline words, 3D-tilted phones, a gliding mouse cursor with click ripples,
heart bursts, floating pop-out UI cards, a slanted colour wipe between scenes, and a two-person
sharing scene with a file flying between two phones.
"""
import math, random, sys, wave
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageChops

W, H = 1080, 1920
FPS = 30
P = 'C:/dev/demo-work/promo/'
SH = 'C:/dev/demo-work/shots/'
FB = 'C:/Windows/Fonts/segoeuib.ttf'
FR = 'C:/Windows/Fonts/segoeui.ttf'
FS = 'C:/Windows/Fonts/seguisb.ttf'
ACC = (139, 124, 255)
ACC_D = (108, 92, 231)
WHITE = (245, 245, 250)
MUTED = (170, 172, 190)
PINK = (255, 77, 125)


def font(p, s):
    return ImageFont.truetype(p, s)


def clamp(x, a=0.0, b=1.0):
    return max(a, min(b, x))


def eo3(x):
    x = clamp(x)
    return 1 - (1 - x) ** 3


def eio(x):
    x = clamp(x)
    return 3 * x * x - 2 * x * x * x


def eob(x):
    x = clamp(x)
    c1 = 1.70158
    c3 = c1 + 1
    return 1 + c3 * (x - 1) ** 3 + c1 * (x - 1) ** 2


def lerp(a, b, t):
    return a + (b - a) * t


def vo_len(i):
    w = wave.open(P + 'vo%d.wav' % i)
    return w.getnframes() / w.getframerate()


# ------------------------------------------------------------------ timeline
LEAD = 0.6
TAIL = 0.7
D = [vo_len(0) + 1.1] + [vo_len(i) + LEAD + TAIL for i in range(1, 6)] + [vo_len(6) + 1.8]
S = [0.0]
for _d in D[:-1]:
    S.append(S[-1] + _d)
TOTAL = S[-1] + D[-1]
WIPE = 0.62  # seconds the colour wipe takes; centred on every scene start


def scene_at(t):
    sc = 0
    for i in range(len(S)):
        if t >= S[i]:
            sc = i
    return sc


# ------------------------------------------------------------------ images
_full = {}


def full(name):
    if name not in _full:
        _full[name] = Image.open(SH + name + '.png').convert('RGB')
    return _full[name]


_scr = {}


def screen_img(name, sw):
    key = (name, sw)
    if key not in _scr:
        sh = round(sw * 2400 / 1080)
        _scr[key] = full(name).resize((sw, sh), Image.LANCZOS)
    return _scr[key]


def text_img(txt, fnt, color):
    """text on a transparent image; every word of one font shares the same baseline (anchor 'ls')."""
    asc, desc = fnt.getmetrics()
    d = ImageDraw.Draw(Image.new('RGBA', (10, 10)))
    b = d.textbbox((0, 0), txt, font=fnt, anchor='ls')
    w = int(b[2] - b[0])
    im = Image.new('RGBA', (w + 10, asc + desc + 8), (0, 0, 0, 0))
    ImageDraw.Draw(im).text((5 - b[0], asc + 4), txt, font=fnt, fill=color + (255,), anchor='ls')
    return im


def with_alpha(im, a):
    if a >= 0.999:
        return im
    if a <= 0.001:
        return None
    r = im.copy()
    r.putalpha(r.getchannel('A').point(lambda v: int(v * a)))
    return r


def paste_c(base, im, cx, cy):
    if im is None:
        return
    base.alpha_composite(im, (int(cx - im.width / 2), int(cy - im.height / 2)))


_cache = {}


def cached(key, fn):
    if key not in _cache:
        _cache[key] = fn()
    return _cache[key]


# ------------------------------------------------------------------ background
def vgrad(w, h, c0, c1):
    im = Image.new('RGB', (w, h))
    d = ImageDraw.Draw(im)
    for y in range(h):
        t = y / (h - 1)
        d.line((0, y, w, y), fill=tuple(int(c0[i] + (c1[i] - c0[i]) * t) for i in range(3)))
    return im


BG0 = vgrad(W, H, (24, 17, 54), (6, 7, 13)).convert('RGBA')


def blob(col, size, blur):
    im = Image.new('RGBA', (size + 2 * blur, size + 2 * blur), (0, 0, 0, 0))
    ImageDraw.Draw(im).ellipse((blur, blur, blur + size, blur + size), fill=col)
    return im.filter(ImageFilter.GaussianBlur(blur // 2))


BLOBS = [blob((90, 66, 220, 120), 620, 260), blob((40, 120, 255, 70), 520, 240), blob((200, 70, 220, 60), 480, 220)]
GRID = Image.new('RGBA', (W + 90, H + 90), (0, 0, 0, 0))
_gd = ImageDraw.Draw(GRID)
for _x in range(0, W + 90, 90):
    for _y in range(0, H + 90, 90):
        _gd.ellipse((_x - 2, _y - 2, _x + 2, _y + 2), fill=(255, 255, 255, 26))


def background(t):
    base = BG0.copy()
    for i, b in enumerate(BLOBS):
        cx = W / 2 + math.sin(t * 0.35 + i * 2.1) * 330
        cy = H * (0.28 + 0.22 * i) + math.cos(t * 0.28 + i * 1.7) * 260
        base.alpha_composite(b, (int(cx - b.width / 2), int(cy - b.height / 2)))
    off = int(t * 14) % 90
    base.alpha_composite(GRID.crop((off, off, off + W, off + H)))
    return base


# ------------------------------------------------------------------ phone assets
BZ = 12


def phone_body(pw):
    sw = pw - 2 * BZ
    sh = round(sw * 2400 / 1080)
    ph = sh + 2 * BZ
    key = ('body', pw)
    if key not in _cache:
        body = Image.new('RGBA', (pw, ph), (0, 0, 0, 0))
        r = int(pw * 0.115)
        ImageDraw.Draw(body).rounded_rectangle((0, 0, pw - 1, ph - 1), radius=r, fill=(14, 15, 22, 255),
                                               outline=(70, 72, 100, 255), width=3)
        mask = Image.new('L', (sw, sh), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, sw - 1, sh - 1), radius=int(r * 0.82), fill=255)
        sh_img = Image.new('RGBA', (pw + 220, ph + 260), (0, 0, 0, 0))
        ImageDraw.Draw(sh_img).rounded_rectangle((110, 130, 110 + pw, 130 + ph), radius=r + 6, fill=(0, 0, 0, 190))
        sh_img = sh_img.filter(ImageFilter.GaussianBlur(40))
        _cache[key] = (body, mask, sh_img, sw, sh, ph)
    return _cache[key]


def solve_perspective(dst, src):
    """coefficients for Image.transform(PERSPECTIVE): maps output (dst) points to source points."""
    A = []
    B = []
    for (x, y), (u, v) in zip(dst, src):
        A.append([x, y, 1, 0, 0, 0, -u * x, -u * y])
        B.append(u)
        A.append([0, 0, 0, x, y, 1, -v * x, -v * y])
        B.append(v)
    n = 8
    M = [A[i] + [B[i]] for i in range(n)]
    for c in range(n):
        piv = max(range(c, n), key=lambda r: abs(M[r][c]))
        M[c], M[piv] = M[piv], M[c]
        for r in range(n):
            if r != c:
                f = M[r][c] / M[c][c]
                for k in range(c, n + 1):
                    M[r][k] -= f * M[c][k]
    return [M[i][n] / M[i][i] for i in range(n)]


def tilt_layer(layer, yaw):
    """small fake 3D: rotate the phone around its vertical axis. yaw in -1..1."""
    w, h = layer.size
    if abs(yaw) < 0.004:
        return layer
    pad = 40
    ow, oh = w + 2 * pad, h + 2 * pad
    cx, cy = ow / 2, oh / 2
    sL = 1 + 0.05 * yaw
    sR = 1 - 0.05 * yaw
    cxs = 1 - 0.035 * abs(yaw)
    dst = [(cx - w / 2 * cxs, cy - h / 2 * sL), (cx + w / 2 * cxs, cy - h / 2 * sR),
           (cx + w / 2 * cxs, cy + h / 2 * sR), (cx - w / 2 * cxs, cy + h / 2 * sL)]
    src = [(pad, pad), (pad + w, pad), (pad + w, pad + h), (pad, pad + h)]
    co = solve_perspective(dst, src)
    big = Image.new('RGBA', (ow, oh), (0, 0, 0, 0))
    big.paste(layer, (pad, pad))
    return big.transform((ow, oh), Image.PERSPECTIVE, co, Image.BICUBIC)


# ------------------------------------------------------------------ cursor, hearts, ripples
def make_cursor(scale=1.0):
    pts = [(0, 0), (0, 40), (10, 31), (17, 47), (26, 43), (19, 28), (33, 28)]
    pts = [(x * 1.45 * scale, y * 1.45 * scale) for x, y in pts]
    im = Image.new('RGBA', (int(70 * scale) + 12, int(80 * scale) + 12), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    sh = [(x + 5, y + 6) for x, y in pts]
    d.polygon(sh, fill=(0, 0, 0, 90))
    d.polygon(pts, fill=(255, 255, 255, 255), outline=(20, 20, 30, 255))
    d.line(pts + [pts[0]], fill=(20, 20, 30, 255), width=3, joint='curve')
    return im


CURSOR = make_cursor()


def heart_points(cx, cy, size):
    pts = []
    for i in range(60):
        t = i / 60 * 2 * math.pi
        x = 16 * math.sin(t) ** 3
        y = -(13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t))
        pts.append((cx + x * size / 32, cy + y * size / 32))
    return pts


def draw_cursor_events(layer, events, t, sw, sh):
    """events: list of (t_click, src_x, src_y, burst). Draw cursor, click ripple and hearts on the screen layer."""
    od = ImageDraw.Draw(layer)
    for ev in events:
        tc, sx, sy = ev[0], ev[1], ev[2]
        burst = ev[3] if len(ev) > 3 else False
        px, py = sx * sw / 1080, sy * sh / 2400
        rt = t - tc
        if 0 <= rt < 0.9:
            e = eo3(rt / 0.75)
            r = 16 + 70 * e
            a = int(230 * (1 - clamp(rt / 0.85)))
            od.ellipse((px - r, py - r, px + r, py + r), outline=(255, 255, 255, a), width=5)
            r2 = 18 * (1 - 0.4 * clamp(rt / 0.25))
            od.ellipse((px - r2, py - r2, px + r2, py + r2), fill=(255, 255, 255, int(120 * (1 - clamp(rt / 0.5)))))
            if burst:
                rnd = random.Random(int(tc * 100))
                for k in range(10):
                    ang = rnd.random() * 2 * math.pi
                    dist = (60 + rnd.random() * 110) * eo3(rt / 0.8)
                    size = (30 + rnd.random() * 20) * (1 - 0.5 * clamp(rt / 0.9))
                    col = PINK if k % 3 else ACC
                    hx, hy = px + math.cos(ang) * dist, py + math.sin(ang) * dist - 40 * rt
                    pts = heart_points(hx, hy, size)
                    od.polygon(pts, fill=col + (int(255 * (1 - clamp((rt - 0.3) / 0.6))),))
        t_in = tc - 0.95
        t_out = tc + 0.75
        if t_in <= t <= t_out:
            if t < tc:
                p = eio((t - t_in) / 0.95)
                x0, y0 = sw * 0.95, sh * 0.82
                cx1, cy1 = sw * 0.35, sh * 0.95
                bx = (1 - p) ** 2 * x0 + 2 * (1 - p) * p * cx1 + p * p * px
                by = (1 - p) ** 2 * y0 + 2 * (1 - p) * p * cy1 + p * p * py
                sc = 1.0
                al = clamp((t - t_in) / 0.2)
            else:
                bx, by = px, py
                sc = 1.0 - 0.16 * math.sin(clamp(rt / 0.18) * math.pi) if rt < 0.18 else 1.0
                if rt > 0.3:
                    bx += 40 * eio((rt - 0.3) / 0.45)
                    by += 60 * eio((rt - 0.3) / 0.45)
                al = 1 - clamp((rt - 0.35) / 0.4)
            cur = CURSOR
            if sc < 0.999:
                cur = cur.resize((int(cur.width * sc), int(cur.height * sc)), Image.BILINEAR)
            cur = with_alpha(cur, al)
            if cur is not None:
                layer.alpha_composite(cur, (int(bx), int(by)))


# ------------------------------------------------------------------ screen sequences
def screen_frame(seq, t, sw):
    """seq: [(img, t_start, trans, dur)]; transitions slide/fade in the new screen."""
    sh = round(sw * 2400 / 1080)
    idx = 0
    for i, s in enumerate(seq):
        if t >= s[1]:
            idx = i
    img, t0, trans, dur = seq[idx]
    cur = screen_img(img, sw)
    if idx == 0 or t >= t0 + dur or trans == 'cut':
        return cur.copy()
    p = eio((t - t0) / dur)
    prev = screen_img(seq[idx - 1][0], sw)
    out = Image.new('RGB', (sw, sh))
    if trans == 'fade':
        return Image.blend(prev, cur, p)
    if trans == 'up':
        out.paste(prev, (0, -int(p * sh * 0.1)))
        out = Image.blend(out, Image.new('RGB', (sw, sh), (0, 0, 0)), 0.35 * p)
        out.paste(cur, (0, int((1 - p) * sh)))
        return out
    if trans == 'left':
        out.paste(prev, (-int(p * sw * 0.25), 0))
        out = Image.blend(out, Image.new('RGB', (sw, sh), (0, 0, 0)), 0.35 * p)
        out.paste(cur, (int((1 - p) * sw), 0))
        return out
    if trans == 'down':
        out.paste(prev, (0, int(p * sh * 0.1)))
        out.paste(cur, (0, -int((1 - p) * sh)))
        return out
    return cur.copy()


# ------------------------------------------------------------------ pop-out cards
def make_card(img, box, out_w, angle, label=None, radius=34):
    key = ('card', img, box, out_w, angle, label)

    def build():
        crop = full(img).crop(box)
        oh = round(crop.height * out_w / crop.width)
        crop = crop.resize((out_w, oh), Image.LANCZOS).convert('RGBA')
        mask = Image.new('L', crop.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, crop.width - 1, crop.height - 1), radius=radius, fill=255)
        card = Image.new('RGBA', (out_w + 60, oh + 60 + (40 if label else 0)), (0, 0, 0, 0))
        oy = 30 + (40 if label else 0)
        card.paste(crop, (30, oy), mask)
        ImageDraw.Draw(card).rounded_rectangle((30, oy, 30 + out_w - 1, oy + oh - 1), radius=radius,
                                               outline=(255, 255, 255, 70), width=2)
        if label:
            t = text_img(label, font(FB, 38), (255, 255, 255))
            pw, ph = t.width + 60, 76
            pill = Image.new('RGBA', (pw, ph), (0, 0, 0, 0))
            pd = ImageDraw.Draw(pill)
            pd.rounded_rectangle((0, 0, pw - 1, ph - 1), radius=38, fill=ACC_D + (255,), outline=(255, 255, 255, 120), width=2)
            pill.alpha_composite(t, ((pw - t.width) // 2, (ph - t.height) // 2 - 2))
            card.alpha_composite(pill, (30 + 24, 6))
        rot = card.rotate(angle, resample=Image.BICUBIC, expand=True)
        sh = Image.new('RGBA', (rot.width + 120, rot.height + 140), (0, 0, 0, 0))
        sh_mask = rot.getchannel('A').point(lambda v: 170 if v > 128 else 0)
        sh.paste((0, 0, 0, 255), (60, 90), sh_mask)
        sh = sh.filter(ImageFilter.GaussianBlur(26))
        sh.alpha_composite(rot, (60, 50))
        return sh

    return cached(key, build)


def draw_card(base, card, cx, cy, t, t_in, t_out, phase=0.0):
    p_in = (t - t_in) / 0.55
    p_out = (t - t_out) / 0.3
    if p_in <= 0 or p_out >= 1:
        return
    s = 0.55 + 0.45 * eob(p_in)
    al = eo3(p_in * 1.6) * (1 - eio(p_out))
    if p_out > 0:
        s *= 1 - 0.1 * eio(p_out)
    bob = math.sin(t * 2.2 + phase) * 9
    im = card
    if abs(s - 1) > 0.004:
        im = card.resize((max(2, int(card.width * s)), max(2, int(card.height * s))), Image.BILINEAR)
    im = with_alpha(im, clamp(al))
    paste_c(base, im, cx, cy + bob + (1 - eo3(p_in)) * 60)


# ------------------------------------------------------------------ text
def kinetic_headline(base, text, lt, delay=0.15):
    """words pop in one by one; *word* = accent colour. Wraps to 2 lines."""
    words = []
    for w in text.split(' '):
        acc = w.startswith('*') and w.endswith('*')
        w = w.strip('*')
        words.append((w, acc))
    space = 26
    size = 92
    for size in (92, 86, 80, 74, 68, 62):
        fnt = font(FB, size)
        imgs = [cached(('w', w, acc, size), lambda w=w, acc=acc, fnt=fnt: text_img(w, fnt, ACC if acc else WHITE)) for w, acc in words]
        if sum(i.width for i in imgs) + space * (len(imgs) - 1) <= 960:
            break
    lines = [list(range(len(imgs)))]
    y0 = 190 if len(lines) == 1 else 140
    n = 0
    for li, line in enumerate(lines):
        total = sum(imgs[i].width for i in line) + space * (len(line) - 1)
        x = W / 2 - total / 2
        for i in line:
            im = imgs[i]
            p = (lt - delay - n * 0.09) / 0.45
            n += 1
            if p > 0:
                s = 0.75 + 0.25 * eob(p)
                a = eo3(p * 2)
                if s < 0.999:
                    im2 = im.resize((max(2, int(im.width * s)), max(2, int(im.height * s))), Image.BILINEAR)
                else:
                    im2 = im
                im2 = with_alpha(im2, a)
                if im2 is not None:
                    paste_c(base, im2, x + im.width / 2, y0 + li * 105 + (1 - eo3(p)) * 40)
            x += im.width + space


def pill_img(txt):
    t = text_img(txt, font(FS, 44), WHITE)
    w = t.width + 90
    h = 88
    im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    ImageDraw.Draw(im).rounded_rectangle((0, 0, w - 1, h - 1), radius=44, fill=(30, 24, 70, 235),
                                         outline=ACC + (255,), width=3)
    im.alpha_composite(t, ((w - t.width) // 2, (h - t.height) // 2 - 2))
    return im


def draw_steps(base, steps, lt):
    for (a, b, txt) in steps:
        if a <= lt < b:
            pin = eo3((lt - a) / 0.35)
            pout = 1 - eio((lt - (b - 0.25)) / 0.25)
            im = with_alpha(cached(('pill', txt), lambda: pill_img(txt)), clamp(pin * pout))
            paste_c(base, im, W / 2, 1790 + (1 - pin) * 24)


# ------------------------------------------------------------------ scene definitions
SC = {}
SC[1] = dict(
    head='Picks made for *you*',
    steps=[(0.5, 3.0, 'Tap Like on any title'), (3.0, 6.2, '\u201cBecause you liked\u201d rows appear'),
           (6.2, 8.8, 'Every like adds a new row')],
    phones=[dict(x=540, w=620, y=330, enter=0.25, yaw=0.5,
                 seq=[('a_home', 0, 'cut', 0), ('c_picks', 2.55, 'up', 0.55), ('d_picks_scrolled', 5.3, 'left', 0.5),
                      ('f_two_rows', 6.9, 'up', 0.55)],
                 cursors=[(2.1, 210, 1233, True)])],
    cards=[dict(img='c_picks', box=(0, 1150, 1080, 1800), w=700, cx=410, cy=1330, ang=-4, label='Because you liked MobLand',
                t_in=3.4, t_out=6.9, ph=0.0),
           dict(img='f_two_rows', box=(0, 560, 1080, 1280), w=700, cx=650, cy=1250, ang=3, label='Because you liked Dexter',
                t_in=7.1, t_out=9.6, ph=1.5)])
SC[2] = dict(
    head='Collections *your* way',
    steps=[(0.5, 2.4, 'Open any title'), (2.4, 5.0, 'Add it to a collection, give it a name'),
           (5.0, 7.0, 'Added in one tap'), (7.0, 9.4, 'Your collections, with poster mosaics')],
    phones=[dict(x=540, w=620, y=330, enter=0.25, yaw=-0.5,
                 seq=[('g_detail', 0, 'cut', 0), ('h_sheet', 2.35, 'up', 0.5), ('i_name', 3.8, 'fade', 0.35),
                      ('j_created', 5.3, 'fade', 0.3), ('k_in_collection', 6.3, 'fade', 0.4),
                      ('l_collections', 7.0, 'left', 0.5)],
                 cursors=[(2.0, 540, 1210), (3.55, 540, 1917), (5.1, 823, 1466)])],
    cards=[dict(img='l_collections', box=(36, 410, 1044, 1010), w=720, cx=520, cy=1330, ang=-3,
                label='Sunday night \u00b7 Weekend binge', t_in=7.4, t_out=9.8, ph=0.4)])
SC[3] = dict(
    head='Never miss an *episode*',
    steps=[(0.5, 2.5, 'Like a show once'), (2.5, 4.9, 'Get alerted when a new episode drops'),
           (4.9, 6.6, 'NEW and Coming soon, at a glance')],
    phones=[dict(x=540, w=620, y=330, enter=0.25, yaw=0.5,
                 seq=[('e_second_like', 0, 'cut', 0), ('s_shade', 2.3, 'down', 0.55), ('t_liked', 4.7, 'fade', 0.5)],
                 cursors=[])],
    cards=[dict(img='s_shade', box=(36, 560, 1044, 870), w=840, cx=540, cy=1250, ang=2.5, label='New episode alert',
                t_in=2.9, t_out=4.9, ph=0.0),
           dict(img='t_liked', box=(36, 285, 1044, 1110), w=760, cx=470, cy=1240, ang=-3, label='NEW \u00b7 Coming soon',
                t_in=5.0, t_out=7.2, ph=1.0)])
SC[4] = dict(
    head='Right on your home screen',
    steps=[(0.6, 3.4, 'The widget lists your liked shows'), (3.4, 7.0, 'NEW or the date, at a glance')],
    phones=[dict(x=540, w=620, y=330, enter=0.25, yaw=-0.5,
                 seq=[('u_widget', 0, 'cut', 0)], cursors=[])],
    cards=[dict(img='u_widget', box=(45, 530, 1035, 1135), w=900, cx=540, cy=1180, ang=-2.5, label='New and upcoming',
                t_in=1.3, t_out=9.9, ph=0.7)])
SC[5] = dict(
    head='Share. Import. *Undo.*',
    steps=[(0.5, 3.7, 'Back up, or share with a friend'), (3.7, 6.3, 'Export your lists and collections'),
           (6.3, 9.0, 'They import it \u2013 choose what to add'), (9.0, 11.4, 'Changed your mind? Undo in one tap')],
    phones=[dict(x=290, w=470, y=620, enter=0.2, yaw=0.45, side='L',
                 seq=[('n_export2', 0, 'cut', 0), ('r_share', 4.05, 'up', 0.45)],
                 cursors=[(3.85, 540, 1848)]),
            dict(x=790, w=470, y=620, enter=0.45, yaw=-0.45, side='R',
                 seq=[('n_export', 0, 'cut', 0), ('p_import', 6.4, 'up', 0.5), ('q_complete', 8.0, 'fade', 0.35)],
                 cursors=[(6.25, 540, 540), (7.8, 540, 2232), (10.2, 285, 2232)])],
    cards=[])


# ------------------------------------------------------------------ phone drawing
def draw_phone(base, spec, lt):
    pw = spec['w']
    body, mask, shadow, sw, sh, ph = phone_body(pw)
    p = (lt - spec['enter']) / 0.9
    if p <= 0:
        return
    screen = screen_frame(spec['seq'], lt, sw)
    layer = screen.convert('RGBA')
    draw_cursor_events(layer, spec['cursors'], lt, sw, sh)
    b = body.copy()
    b.paste(layer.convert('RGB'), (BZ, BZ), mask)
    e = eob(p)
    side = spec.get('side')
    yaw = spec['yaw'] * math.sin(lt * 0.9 + 0.5) * 0.9 + spec['yaw'] * 0.4
    tl = tilt_layer(b, yaw)
    cx = spec['x']
    cy = spec['y'] + ph / 2
    off_y = (1 - e) * 900
    if side == 'L':
        cx += (1 - e) * -500
    elif side == 'R':
        cx += (1 - e) * 500
    sh_im = with_alpha(shadow, 0.9 * clamp(p * 1.2))
    if sh_im is not None:
        base.alpha_composite(sh_im, (int(cx - sh_im.width / 2), int(cy + off_y - sh_im.height / 2 + 28)))
    base.alpha_composite(tl, (int(cx - tl.width / 2), int(cy + off_y - tl.height / 2)))


# ------------------------------------------------------------------ people + file (scene 5)
def avatar(initial, c0):
    key = ('av', initial, c0)

    def build():
        s = 150
        im = Image.new('RGBA', (s + 20, s + 20), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        d.ellipse((10, 10, 10 + s, 10 + s), fill=c0 + (255,))
        d.ellipse((10 + s * 0.33, 10 + s * 0.2, 10 + s * 0.67, 10 + s * 0.54), fill=(255, 255, 255, 255))
        d.pieslice((10 + s * 0.17, 10 + s * 0.58, 10 + s * 0.83, 10 + s * 1.28), 180, 360, fill=(255, 255, 255, 255))
        m = Image.new('L', im.size, 0)
        ImageDraw.Draw(m).ellipse((10, 10, 10 + s, 10 + s), fill=255)
        out = Image.new('RGBA', im.size, (0, 0, 0, 0))
        out.paste(im, (0, 0), m)
        ImageDraw.Draw(out).ellipse((10, 10, 10 + s, 10 + s), outline=(255, 255, 255, 230), width=5)
        return out

    return cached(key, build)


def file_card():
    def build():
        w, h = 190, 240
        im = Image.new('RGBA', (w + 60, h + 60), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        d.rounded_rectangle((30, 30, 30 + w, 30 + h), radius=24, fill=(255, 255, 255, 255))
        d.polygon([(30 + w - 56, 30), (30 + w, 30 + 56), (30 + w - 56, 30 + 56)], fill=(214, 208, 255, 255))
        d.rounded_rectangle((52, 118, 30 + w - 22, 138), radius=8, fill=ACC_D + (255,))
        d.rounded_rectangle((52, 150, 30 + w - 60, 168), radius=8, fill=(210, 212, 230, 255))
        d.rounded_rectangle((52, 180, 30 + w - 40, 198), radius=8, fill=(210, 212, 230, 255))
        t = text_img('{ }', font(FB, 58), ACC_D)
        im.alpha_composite(t, (30 + (w - t.width) // 2, 50))
        t2 = text_img('nudge-export.json', font(FS, 24), (30, 24, 70))
        im.alpha_composite(t2, (30 + (w - t2.width) // 2, 30 + h - 38))
        sh = Image.new('RGBA', im.size, (0, 0, 0, 0))
        sh.paste((0, 0, 0, 160), (6, 14), im.getchannel('A').point(lambda v: 255 if v > 128 else 0))
        sh = sh.filter(ImageFilter.GaussianBlur(14))
        sh.alpha_composite(im)
        return sh

    return cached('file', build)


def mini_poster(box):
    crop = full('c_picks').crop(box).resize((104, 156), Image.LANCZOS).convert('RGBA')
    m = Image.new('L', crop.size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, 103, 155), radius=14, fill=255)
    out = Image.new('RGBA', (crop.width + 40, crop.height + 40), (0, 0, 0, 0))
    sh = Image.new('RGBA', out.size, (0, 0, 0, 0))
    sh.paste((0, 0, 0, 170), (24, 28), m)
    out.alpha_composite(sh.filter(ImageFilter.GaussianBlur(8)))
    out.paste(crop, (20, 20), m)
    ImageDraw.Draw(out).rounded_rectangle((20, 20, 123, 175), radius=14, outline=(255, 255, 255, 200), width=3)
    return out


def star(size, col):
    size = max(2, int(size))
    im = Image.new('RGBA', (size * 2 + 4, size * 2 + 4), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    c = size + 2
    d.polygon([(c, c - size), (c + size * 0.22, c - size * 0.22), (c + size, c), (c + size * 0.22, c + size * 0.22),
               (c, c + size), (c - size * 0.22, c + size * 0.22), (c - size, c), (c - size * 0.22, c - size * 0.22)], fill=col)
    return im


def sticker(base, lt, txt, cx, cy, t_in, t_out, col, ang):
    p = (lt - t_in) / 0.45
    if p <= 0 or lt > t_out:
        return

    def build():
        t = text_img(txt, font(FB, 42), (255, 255, 255))
        w, h = t.width + 64, 84
        im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
        ImageDraw.Draw(im).rounded_rectangle((0, 0, w - 1, h - 1), radius=42, fill=col + (255,), outline=(255, 255, 255, 160), width=3)
        im.alpha_composite(t, ((w - t.width) // 2, (h - t.height) // 2 - 2))
        return im

    im = cached(('stk', txt, col), build)
    s = 0.5 + 0.5 * eob(p)
    im = im.resize((max(2, int(im.width * s)), max(2, int(im.height * s))), Image.BILINEAR).rotate(ang, resample=Image.BICUBIC, expand=True)
    al = eo3(p * 2) * (1 - clamp((lt - (t_out - 0.3)) / 0.3))
    paste_c(base, with_alpha(im, al), cx, cy)


def draw_people_scene(base, lt):
    for nm, ini, x, c in (('You', 'Y', 290, (108, 92, 231)), ('A friend', 'F', 790, (235, 100, 130))):
        a = eo3((lt - 0.7) / 0.5)
        av = avatar(ini, c)
        s = 0.6 + 0.4 * eob((lt - 0.7) / 0.6)
        im = av.resize((int(av.width * s), int(av.height * s)), Image.BILINEAR)
        paste_c(base, with_alpha(im, a), x, 470 + (1 - a) * 30)
        t = cached(('nm', nm), lambda nm=nm: text_img(nm, font(FB, 40), WHITE))
        paste_c(base, with_alpha(t, a), x, 590 + (1 - a) * 20)
    a0 = eo3((lt - 1.0) / 0.8)
    if a0 > 0:
        d = ImageDraw.Draw(base)
        for i in range(0, 22):
            p = i / 21
            if p > a0:
                break
            x = lerp(380, 700, p)
            y = 470 - math.sin(p * math.pi) * 110
            d.ellipse((x - 5, y - 5, x + 5, y + 5), fill=ACC + (200,))
    t0, t1 = 4.4, 6.3
    if t0 <= lt <= t1 + 0.8:
        p = clamp((lt - t0) / (t1 - t0))
        e = eio(p)
        sx, sy = 330, 1000
        ex, ey = 760, 1050
        x = lerp(sx, ex, e)
        y = lerp(sy, ey, e) - math.sin(e * math.pi) * 520
        rot = -18 + 36 * e
        sc = 0.8 + 0.3 * math.sin(e * math.pi)
        if lt <= t1 + 0.2:
            for k in range(1, 9):
                pk = clamp(p - k * 0.035)
                ek = eio(pk)
                xk = lerp(sx, ex, ek)
                yk = lerp(sy, ey, ek) - math.sin(ek * math.pi) * 520
                paste_c(base, star(18 - k * 1.6, ACC + (int(220 - k * 24),)), xk, yk)
            for k, (nm, bx) in enumerate((('mini_dexter', (42, 1270, 378, 1775)), ('mini_mob', (42, 485, 378, 990)), ('mini_fargo', (410, 1270, 745, 1775)))):
                pk = clamp(p - 0.09 - k * 0.07)
                ek = eio(pk)
                xk = lerp(sx, ex, ek) + (k - 1) * 46
                yk = lerp(sy, ey, ek) - math.sin(ek * math.pi) * 520 + 70
                mi = cached(nm, lambda bx=bx: mini_poster(bx))
                mi = mi.rotate(-14 + 28 * ek + (k - 1) * 8, resample=Image.BICUBIC, expand=True)
                paste_c(base, with_alpha(mi, clamp((lt - t0) / 0.3) * (1 - clamp((lt - t1) / 0.2))), xk, yk)
            fc = file_card().rotate(rot, resample=Image.BICUBIC, expand=True)
            fc = fc.resize((int(fc.width * sc), int(fc.height * sc)), Image.BILINEAR)
            fin = clamp((lt - t0) / 0.2)
            fout = 1 - clamp((lt - t1) / 0.2)
            paste_c(base, with_alpha(fc, fin * fout), x, y)
        rt = lt - (t1 - 0.1)
        if 0 <= rt < 0.7:
            for k in range(8):
                ang = k / 8 * 2 * math.pi
                dist = 140 * eo3(rt / 0.6)
                paste_c(base, star(16 * (1 - rt / 0.8), (255, 255, 255, int(230 * (1 - rt / 0.7)))),
                        ex + math.cos(ang) * dist, ey - 40 + math.sin(ang) * dist)
    sticker(base, lt, '+2 titles \u00b7 1 collection', 790, 1655, 8.2, 10.4, (36, 160, 110), -3)
    sticker(base, lt, 'Undone \u2713', 790, 1655, 10.5, 12.2, (255, 120, 90), 3)


# ------------------------------------------------------------------ title / outro
LOGO = Image.open(P + 'logo.png').convert('RGBA')


def sparkles(base, t, seed, n=14):
    rnd = random.Random(seed)
    for i in range(n):
        x = rnd.random() * W
        y = rnd.random() * H
        ph = rnd.random() * 6
        a = 0.5 + 0.5 * math.sin(t * 2 + ph)
        paste_c(base, star(8 + rnd.random() * 10, (255, 255, 255, int(150 * a))), x + math.sin(t * 0.5 + ph) * 20, y - (t * 12 % 80))


def title_scene(base, t, lt, tag, outro=False):
    sparkles(base, t, 9 if outro else 3)
    for k in range(3):
        rp = ((lt * 0.9 - k * 0.33) % 1.0)
        if lt > 0.3:
            r = 210 + 380 * rp
            ring = Image.new('RGBA', (W, H), (0, 0, 0, 0))
            ImageDraw.Draw(ring).ellipse((W / 2 - r, 760 - r, W / 2 + r, 760 + r), outline=ACC + (int(110 * (1 - rp)),), width=4)
            base.alpha_composite(ring)
    s_ = max(eob(lt / 0.8), 0.01)
    lg = LOGO.resize((max(2, int(420 * s_ * 0.9)), max(2, int(420 * s_ * 0.9))), Image.LANCZOS)
    paste_c(base, with_alpha(lg, clamp(lt / 0.3)), W / 2, 760 + math.sin(lt * 1.6) * 8)
    letters = ['N', 'u', 'd', 'g', 'e']
    fnt = font(FB, 200)
    imgs = [cached(('L', c, i), lambda c=c, i=i: text_img(c, fnt, WHITE if i < 2 else ACC)) for i, c in enumerate(letters)]
    total = sum(i.width for i in imgs) + 6 * (len(imgs) - 1)
    x = W / 2 - total / 2
    for i, im in enumerate(imgs):
        p = (lt - 0.55 - i * 0.1) / 0.5
        if p > 0:
            im2 = with_alpha(im, eo3(p * 2))
            paste_c(base, im2, x + im.width / 2, 1090 - (1 - eob(p)) * 120)
        x += im.width + 6
    words = tag.split(' ')
    tf = font(FR, 54)
    wi = [cached(('tw', w), lambda w=w: text_img(w, tf, MUTED)) for w in words]
    tw = sum(i.width for i in wi) + 18 * (len(wi) - 1)
    x = W / 2 - tw / 2
    for i, im in enumerate(wi):
        p = (lt - 1.15 - i * 0.07) / 0.4
        if p > 0:
            paste_c(base, with_alpha(im, eo3(p * 2)), x + im.width / 2, 1290 + (1 - eo3(p)) * 26)
        x += im.width + 18


# ------------------------------------------------------------------ wipe
def wipe(base, t):
    for i in (1, 5):
        d = t - S[i]
        if -WIPE / 2 <= d <= WIPE / 2:
            p = (d + WIPE / 2) / WIPE
            slant = 420
            ov = Image.new('RGBA', (W, H), (0, 0, 0, 0))
            dr = ImageDraw.Draw(ov)
            span = W + slant
            if p < 0.5:
                xe = eio(p * 2) * span
                poly = [(-slant, 0), (xe, 0), (xe - slant, H), (-slant, H)]
                edge = [(xe - 26, 0), (xe, 0), (xe - slant, H), (xe - slant - 26, H)]
            else:
                xs = eio((p - 0.5) * 2) * span
                poly = [(xs, 0), (W + slant, 0), (W + slant, H), (xs - slant, H)]
                edge = [(xs - 26, 0), (xs, 0), (xs - slant, H), (xs - slant - 26, H)]
            dr.polygon(poly, fill=ACC_D + (255,))
            dr.polygon(edge, fill=(190, 180, 255, 255))
            base.alpha_composite(ov)
            return


# ------------------------------------------------------------------ frame
def render_scene(t, sc):
    """one scene drawn at time t (lt may be negative or past the end while a transition is running)."""
    lt = t - S[sc]
    base = background(t)
    if sc == 0 or sc == 6:
        tag = 'Never lose track of what to watch next' if sc == 0 else 'Your next episode, sorted.'
        title_scene(base, t, lt, tag, outro=(sc == 6))
        if sc == 6:
            fade = 1 - clamp((lt - (D[6] - 0.9)) / 0.8)
            if fade < 1:
                base = Image.blend(base, Image.new('RGBA', (W, H), (6, 7, 13, 255)), 1 - fade)
    else:
        spec = SC[sc]
        kinetic_headline(base, spec['head'], lt, delay=0.3)
        for ph in spec['phones']:
            draw_phone(base, ph, lt)
        for c in spec['cards']:
            card = make_card(c['img'], c['box'], c['w'], c['ang'], c.get('label'))
            draw_card(base, card, c['cx'], c['cy'], lt, c['t_in'], c['t_out'], c['ph'])
        if sc == 5:
            draw_people_scene(base, lt)
        draw_steps(base, spec['steps'], lt)
    return base


# transition used going INTO scene i. 'wipe' is the purple slanted swipe (used only twice).
TRANS = {1: 'wipe', 2: 'push', 3: 'iris', 4: 'slideup', 5: 'wipe', 6: 'flash'}
TDUR = {'push': 0.7, 'iris': 0.85, 'slideup': 0.7, 'flash': 0.6}
BLACK = (6, 7, 13)


def combine(A, B, p, kind):
    if kind == 'push':
        out = Image.new('RGB', (W, H), BLACK)
        out.paste(Image.blend(A, Image.new('RGB', (W, H), BLACK), 0.45 * p), (-int(p * W), 0))
        x = int((1 - p) * W)
        out.paste(B, (x, 0))
        d = ImageDraw.Draw(out)
        d.rectangle((x - 5, 0, x + 1, H), fill=ACC)
        return out
    if kind == 'iris':
        maxr = math.hypot(W, H) / 2 + 40
        r = p * maxr
        cx, cy = W / 2, 1000
        mask = Image.new('L', (W, H), 0)
        ImageDraw.Draw(mask).ellipse((cx - r, cy - r, cx + r, cy + r), fill=255)
        out = Image.composite(B, A, mask)
        if 0.02 < p < 0.97:
            d = ImageDraw.Draw(out)
            d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=ACC, width=10)
        return out
    if kind == 'slideup':
        out = Image.blend(A, Image.new('RGB', (W, H), BLACK), 0.5 * p)
        y = int((1 - p) * H)
        out.paste(B, (0, y))
        ImageDraw.Draw(out).rectangle((0, y - 6, W, y + 2), fill=ACC)
        return out
    # flash cut
    white = Image.new('RGB', (W, H), (236, 232, 255))
    if p < 0.5:
        return Image.blend(A, white, eo3(p * 2))
    return Image.blend(B, white, 1 - eo3((p - 0.5) * 2))


def frame(t):
    for i in range(1, 7):
        kind = TRANS[i]
        if kind == 'wipe':
            continue
        T = TDUR[kind]
        d = t - S[i]
        if -T / 2 <= d <= T / 2:
            p = eio((d + T / 2) / T)
            return combine(render_scene(t, i - 1).convert('RGB'), render_scene(t, i).convert('RGB'), p, kind)
    base = render_scene(t, scene_at(t))
    wipe(base, t)
    return base.convert('RGB')


if __name__ == '__main__':
    if len(sys.argv) > 1 and sys.argv[1] == 'test':
        for ts in [float(x) for x in sys.argv[2:]]:
            frame(ts).save(P + 'test_%05.1f.png' % ts)
        print('total', round(TOTAL, 2), [round(x, 2) for x in S])
