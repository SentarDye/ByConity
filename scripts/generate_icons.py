#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
ByConity辅助 专属图标生成器（仅使用 Python 标准库，零外部依赖）

绘制内容：圆角渐变蓝底 + 字母 B（数据库双圆盘意象）+ 青色查询光点。
输出：src/main/resources/icons/byconity-{16,32,48,64,128,256}.png
      src/main/resources/icons/byconity.ico  (多尺寸 PNG 压缩 ICO)
      src/main/resources/icons/byconity-logo.svg (矢量源文件)

用法：python scripts/generate_icons.py
"""
import math
import os
import struct
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
ICON_DIR = os.path.abspath(os.path.join(HERE, "..", "src", "main", "resources", "icons"))
SIZES = [16, 32, 48, 64, 128, 256]
SS = 4  # 超采样倍数，用于抗锯齿


def clamp(v, lo=0.0, hi=1.0):
    return max(lo, min(hi, v))


def rounded_rect_sdf(x, y, x0, y0, x1, y1, r):
    cx = clamp(x, x0 + r, x1 - r)
    cy = clamp(y, y0 + r, y1 - r)
    dx, dy = x - cx, y - cy
    return math.hypot(dx, dy) - r


def circle_sdf(x, y, cx, cy, r):
    return math.hypot(x - cx, y - cy) - r


def seg_sdf(x, y, ax, ay, bx, by, half_w):
    vx, vy = bx - ax, by - ay
    wx, wy = x - ax, y - ay
    l2 = vx * vx + vy * vy
    t = clamp((wx * vx + wy * vy) / l2) if l2 > 0 else 0.0
    return math.hypot(x - (ax + t * vx), y - (ay + t * vy)) - half_w


def smooth(sd, aa=0.006):
    """返回覆盖率 0..1"""
    return clamp(0.5 - sd / aa)


def blend(dst, src, alpha):
    a = clamp(alpha)
    for i in range(3):
        dst[i] = dst[i] * (1 - a) + src[i] * a
    dst[3] = clamp(dst[3] + a * (1 - dst[3]))


def pixel_color(u, v):
    """u,v in [0,1], 返回 RGBA 0..1"""
    # 渐变底：深靛蓝 -> 亮蓝
    t = clamp((u * 0.35 + v * 0.65))
    bg = (
        0.12 + 0.06 * t,
        0.28 + 0.24 * t,
        0.72 + 0.22 * t,
    )
    # 圆角底板 (留 2% 边距以适配透明窗口)
    d = rounded_rect_sdf(u, v, 0.02, 0.02, 0.98, 0.98, 0.22)
    cov = smooth(d, 0.008)
    if cov <= 0:
        return (0, 0, 0, 0)
    col = [bg[0], bg[1], bg[2], cov]

    # 顶部高光斜带
    hl = smooth(seg_sdf(u, v, 0.08, 0.12, 0.92, 0.12, 0.03), 0.04)
    blend(col, (0.55, 0.78, 1.0), hl * 0.16 * cov)

    # 字母 B：竖笔画 + 上下两个半圆（数据库叠盘意象）
    white = (0.98, 0.99, 1.0)
    stem = smooth(seg_sdf(u, v, 0.30, 0.24, 0.30, 0.76, 0.052), 0.008)
    # 上碗：由外圆减去内圆，并裁切右半
    outer_top = smooth(circle_sdf(u, v, 0.51, 0.375, 0.145), 0.008)
    inner_top = smooth(circle_sdf(u, v, 0.51, 0.375, 0.070), 0.008)
    top_bowl = clamp(outer_top - inner_top) * (1 if u >= 0.30 else 0.0)
    # 下碗略大
    outer_bot = smooth(circle_sdf(u, v, 0.52, 0.635, 0.165), 0.008)
    inner_bot = smooth(circle_sdf(u, v, 0.52, 0.635, 0.082), 0.008)
    bot_bowl = clamp(outer_bot - inner_bot) * (1 if u >= 0.30 else 0.0)
    # 水平连接横杠
    bar = smooth(seg_sdf(u, v, 0.30, 0.505, 0.52, 0.505, 0.048), 0.008)
    b_cov = clamp(max(stem, top_bowl, bot_bowl, bar)) * cov
    blend(col, white, b_cov)

    # 青色查询光点（右下角）
    dot = smooth(circle_sdf(u, v, 0.78, 0.76, 0.068), 0.008)
    blend(col, (0.20, 0.92, 0.88), dot * cov)
    # 光点内小白色反光
    spark = smooth(circle_sdf(u, v, 0.765, 0.742, 0.022), 0.006)
    blend(col, (1.0, 1.0, 1.0), spark * cov)

    # 橙色小光标（左上角，代表查询/输入）
    cur = smooth(seg_sdf(u, v, 0.72, 0.24, 0.72, 0.40, 0.022), 0.008)
    blend(col, (1.0, 0.68, 0.24), cur * cov)

    return tuple(col)


def render(size):
    w = h = size * SS
    buf = bytearray(w * h * 4)
    for py in range(h):
        v = (py + 0.5) / h
        for px in range(w):
            u = (px + 0.5) / w
            r, g, b, a = pixel_color(u, v)
            idx = (py * w + px) * 4
            buf[idx] = int(round(clamp(r) * 255))
            buf[idx + 1] = int(round(clamp(g) * 255))
            buf[idx + 2] = int(round(clamp(b) * 255))
            buf[idx + 3] = int(round(clamp(a) * 255))
    # 下采样
    out = bytearray(size * size * 4)
    for y in range(size):
        for x in range(size):
            rs = gs = bs = as_ = 0
            for dy in range(SS):
                for dx in range(SS):
                    idx = ((y * SS + dy) * w + (x * SS + dx)) * 4
                    rs += buf[idx]
                    gs += buf[idx + 1]
                    bs += buf[idx + 2]
                    as_ += buf[idx + 3]
            n = SS * SS
            oidx = (y * size + x) * 4
            out[oidx] = rs // n
            out[oidx + 1] = gs // n
            out[oidx + 2] = bs // n
            out[oidx + 3] = as_ // n
    return bytes(out)


def png_chunk(tag, data):
    return (struct.pack(">I", len(data)) + tag + data +
            struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff))


def encode_png(size, rgba):
    raw = bytearray()
    stride = size * 4
    for y in range(size):
        raw.append(0)  # filter None
        raw.extend(rgba[y * stride:(y + 1) * stride])
    ihdr = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", ihdr) +
            png_chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + png_chunk(b"IEND", b""))


def encode_ico(png_map):
    # 标准 ICO：PNG 压缩图像数据（Windows Vista+）, 按尺寸升序
    ordered = sorted(png_map.keys())
    header = struct.pack("<HHH", 0, 1, len(ordered))
    offset = 6 + 16 * len(ordered)
    entries = b""
    data = b""
    for size in ordered:
        blob = png_map[size]
        w = size if size < 256 else 0
        h = size if size < 256 else 0
        entries += struct.pack("<BBBBHHII", w, h, 0, 0, 1, 32, len(blob), offset)
        data += blob
        offset += len(blob)
    return header + entries + data


SVG = '''<?xml version="1.0" encoding="UTF-8"?>
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256" width="256" height="256">
  <defs>
    <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0%" stop-color="#1F47B8"/>
      <stop offset="100%" stop-color="#2F7CF6"/>
    </linearGradient>
  </defs>
  <!-- 圆角底板 -->
  <rect x="5" y="5" width="246" height="246" rx="56" fill="url(#bg)"/>
  <path d="M36 32 H220" stroke="#8CC7FF" stroke-opacity="0.22" stroke-width="8" stroke-linecap="round"/>
  <!-- 字母 B（数据库双叠盘） -->
  <path d="M77 61 V195" stroke="#FAFDFF" stroke-width="27" stroke-linecap="round"/>
  <path d="M77 61 H129 C158 61 172 74 172 96 C172 117 158 129 129 129 H77"
        fill="none" stroke="#FAFDFF" stroke-width="26" stroke-linejoin="round" stroke-linecap="round"/>
  <path d="M77 129 H133 C165 129 182 144 182 166 C182 188 165 202 133 202 H77"
        fill="none" stroke="#FAFDFF" stroke-width="26" stroke-linejoin="round" stroke-linecap="round"/>
  <!-- 查询光点 -->
  <circle cx="200" cy="195" r="17" fill="#33EBE0"/>
  <circle cx="196" cy="190" r="5" fill="#FFFFFF"/>
  <!-- 查询光标 -->
  <rect x="184" y="61" width="11" height="42" rx="5.5" fill="#FFAD3D"/>
</svg>
'''


def main():
    os.makedirs(ICON_DIR, exist_ok=True)
    png_map = {}
    for size in SIZES:
        rgba = render(size)
        blob = encode_png(size, rgba)
        png_map[size] = blob
        path = os.path.join(ICON_DIR, "byconity-%d.png" % size)
        with open(path, "wb") as f:
            f.write(blob)
        print("generated", path, len(blob), "bytes")
    ico = encode_ico(png_map)
    ico_path = os.path.join(ICON_DIR, "byconity.ico")
    with open(ico_path, "wb") as f:
        f.write(ico)
    print("generated", ico_path, len(ico), "bytes")
    svg_path = os.path.join(ICON_DIR, "byconity-logo.svg")
    with open(svg_path, "w", encoding="utf-8") as f:
        f.write(SVG)
    print("generated", svg_path)


if __name__ == "__main__":
    main()
