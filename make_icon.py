#!/usr/bin/env python3
"""用 Pillow 生成一套 PNG 启动图标（可选，仓库默认用矢量 drawable/ic_launcher.xml）。

用法：python3 make_icon.py
产物：app/res/mipmap-*/ic_launcher.png，以及根目录 icon_512.png 预览图。
注：若要改用位图图标，记得把 AndroidManifest.xml 里的 android:icon 改成 @mipmap/ic_launcher。
"""
import os

from PIL import Image, ImageDraw

SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
BASE = 1024  # 超采样画布
ROOT = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(ROOT, "app", "res")


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def build(size):
    s = BASE
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))

    # 背景渐变
    grad = Image.new("RGB", (1, s))
    top = (58, 107, 255)
    bot = (122, 92, 255)
    for y in range(s):
        grad.putpixel((0, y), lerp(top, bot, y / float(s - 1)))
    grad = grad.resize((s, s))

    mask = Image.new("L", (s, s), 0)
    d = ImageDraw.Draw(mask)
    r = int(s * 0.235)
    d.rounded_rectangle([0, 0, s - 1, s - 1], radius=r, fill=255)
    img.paste(grad, (0, 0), mask)

    d = ImageDraw.Draw(img)

    # 高光弧
    d.ellipse([-int(s * 0.28), -int(s * 0.34), int(s * 0.62), int(s * 0.26)],
              fill=(255, 255, 255, 26))

    # 钥匙：圆环 + 柄 + 齿
    cx, cy = int(s * 0.38), int(s * 0.40)
    ring_out = int(s * 0.155)
    ring_in = int(s * 0.070)
    d.ellipse([cx - ring_out, cy - ring_out, cx + ring_out, cy + ring_out], fill=(255, 255, 255, 255))
    d.ellipse([cx - ring_in, cy - ring_in, cx + ring_in, cy + ring_in], fill=(90, 100, 235, 255))

    shaft_w = int(s * 0.058)
    x0 = cx + int(ring_out * 0.72)
    y0 = cy - int(shaft_w / 2)
    d.rounded_rectangle([x0, y0, int(s * 0.79), y0 + shaft_w], radius=int(shaft_w / 2),
                        fill=(255, 255, 255, 255))
    # 齿
    tooth_w = int(s * 0.042)
    d.rounded_rectangle([int(s * 0.70), y0 + shaft_w - 2, int(s * 0.70) + tooth_w, y0 + shaft_w + int(s * 0.075)],
                        radius=int(tooth_w / 2.6), fill=(255, 255, 255, 255))
    d.rounded_rectangle([int(s * 0.755), y0 + shaft_w - 2, int(s * 0.755) + tooth_w, y0 + shaft_w + int(s * 0.050)],
                        radius=int(tooth_w / 2.6), fill=(255, 255, 255, 255))

    # 右上角对话点
    bx, by = int(s * 0.735), int(s * 0.245)
    br = int(s * 0.075)
    d.ellipse([bx - br, by - br, bx + br, by + br], fill=(255, 255, 255, 235))
    d.ellipse([bx - int(br * 0.36), by - int(br * 0.36), bx + int(br * 0.36), by + int(br * 0.36)],
              fill=(90, 100, 235, 255))

    return img.resize((size, size), Image.LANCZOS)


for name, px in SIZES.items():
    folder = os.path.join(OUT, "mipmap-" + name)
    os.makedirs(folder, exist_ok=True)
    build(px).save(os.path.join(folder, "ic_launcher.png"))
    print("ok", folder, px)

build(512).save(os.path.join(ROOT, "icon_512.png"))
print("preview saved")
