// GDI+ drawing helpers and the C30 colour palette shared by the windows.
#pragma once

#ifndef NOMINMAX
#define NOMINMAX
#endif

#include <windows.h>
#include <objbase.h>
#include <gdiplus.h>

#include <algorithm>
#include <cmath>
#include <string>

namespace theme {

using Gdiplus::Color;
using Gdiplus::Font;
using Gdiplus::FontFamily;
using Gdiplus::FontStyle;
using Gdiplus::FontStyleBold;
using Gdiplus::FontStyleItalic;
using Gdiplus::FontStyleRegular;
using Gdiplus::Graphics;
using Gdiplus::GraphicsPath;
using Gdiplus::Pen;
using Gdiplus::PointF;
using Gdiplus::RectF;
using Gdiplus::SolidBrush;
using Gdiplus::StringAlignment;
using Gdiplus::StringAlignmentCenter;
using Gdiplus::StringAlignmentFar;
using Gdiplus::StringAlignmentNear;
using Gdiplus::StringFormat;
using Gdiplus::StringFormatFlagsNoWrap;
using Gdiplus::StringTrimmingEllipsisCharacter;
using Gdiplus::UnitPixel;

inline const Color kBg(255, 0xFA, 0xFA, 0xFC);
inline const Color kCard(255, 255, 255, 255);
inline const Color kBorder(255, 0xE1, 0xE4, 0xEA);
inline const Color kInk(255, 0x18, 0x1A, 0x1F);
inline const Color kMuted(255, 0x55, 0x5B, 0x66);
inline const Color kSubtle(255, 0x8B, 0x92, 0x9E);
inline const Color kAccent(255, 0x28, 0x69, 0xED);
inline const Color kAccentHover(255, 0x1E, 0x5B, 0xDA);
inline const Color kAccentSoft(255, 0xE4, 0xEC, 0xFC);
inline const Color kOnAccent(255, 255, 255, 255);
inline const Color kTrack(255, 0xE9, 0xE9, 0xEC);
inline const Color kTrackLight(255, 0xEE, 0xF0, 0xF4);
inline const Color kDivider(255, 0xEE, 0xF0, 0xF4);
inline const Color kGood(255, 0x24, 0x9B, 0x55);
inline const Color kGreenRing(255, 0x24, 0x9B, 0x55);
inline const Color kAmberRing(255, 0xC8, 0x7D, 0x14);
inline const Color kRedRing(255, 0xDA, 0x41, 0x41);
inline const Color kPopupSurface(255, 0xE9, 0xE9, 0xEC);
inline const Color kPopupTile(255, 255, 255, 255);

inline Color alpha(const Color& c, BYTE a) {
    return Color(a, c.GetR(), c.GetG(), c.GetB());
}

inline Font makeFont(float size, bool bold = false, bool italic = false) {
    INT style = bold ? FontStyleBold : FontStyleRegular;
    if (italic) style |= FontStyleItalic;
    return Font(L"Segoe UI", size, style, UnitPixel);
}

inline void buildRoundPath(GraphicsPath& path, const RectF& r, float radius) {
    const float d = std::min(std::min(radius, r.Width / 2), r.Height / 2) * 2.0f;
    if (d <= 0.5f) {
        path.AddRectangle(r);
        return;
    }
    path.AddArc(r.X, r.Y, d, d, 180, 90);
    path.AddArc(r.X + r.Width - d, r.Y, d, d, 270, 90);
    path.AddArc(r.X + r.Width - d, r.Y + r.Height - d, d, d, 0, 90);
    path.AddArc(r.X, r.Y + r.Height - d, d, d, 90, 90);
    path.CloseFigure();
}

inline void fillRound(Graphics& g, const RectF& r, float radius, const Color& color) {
    SolidBrush brush(color);
    GraphicsPath path;
    buildRoundPath(path, r, radius);
    g.FillPath(&brush, &path);
}

inline void strokeRound(Graphics& g, const RectF& r, float radius, const Color& color, float width = 1.0f) {
    Pen pen(color, width);
    GraphicsPath path;
    buildRoundPath(path, r, radius);
    g.DrawPath(&pen, &path);
}

inline void fillCircle(Graphics& g, float cx, float cy, float r, const Color& color) {
    SolidBrush brush(color);
    g.FillEllipse(&brush, cx - r, cy - r, r * 2, r * 2);
}

inline float measureText(Graphics& g, const std::wstring& s, float size, bool bold = false) {
    Font font = makeFont(size, bold);
    StringFormat fmt;
    fmt.SetFormatFlags(StringFormatFlagsNoWrap | Gdiplus::StringFormatFlagsMeasureTrailingSpaces);
    RectF box;
    g.MeasureString(s.c_str(), static_cast<INT>(s.size()), &font, PointF(0, 0), &fmt, &box);
    return box.Width;
}

inline void textAt(Graphics& g, const std::wstring& s, float x, float y, float size, const Color& color,
                   bool bold = false) {
    Font font = makeFont(size, bold);
    SolidBrush brush(color);
    g.DrawString(s.c_str(), static_cast<INT>(s.size()), &font, PointF(x, y), &brush);
}

inline void textIn(Graphics& g, const std::wstring& s, const RectF& r, float size, const Color& color,
                   bool bold = false, StringAlignment align = StringAlignmentNear,
                   StringAlignment valign = StringAlignmentCenter) {
    Font font = makeFont(size, bold);
    SolidBrush brush(color);
    StringFormat fmt;
    fmt.SetAlignment(align);
    fmt.SetLineAlignment(valign);
    fmt.SetFormatFlags(StringFormatFlagsNoWrap);
    fmt.SetTrimming(StringTrimmingEllipsisCharacter);
    g.DrawString(s.c_str(), static_cast<INT>(s.size()), &font, r, &fmt, &brush);
}

inline void drawCard(Graphics& g, const RectF& r, float radius = 18.0f, const Color& fill = kCard,
                     const Color& border = kBorder) {
    fillRound(g, r, radius, fill);
    strokeRound(g, RectF(r.X + 0.5f, r.Y + 0.5f, r.Width - 1.0f, r.Height - 1.0f), radius, border, 1.0f);
}

inline void drawSwitch(Graphics& g, float x, float y, bool on, bool enabled, bool hovered) {
    const float w = 42.0f;
    const float h = 24.0f;
    Color base = on ? kAccent : Color(255, 0xD3, 0xD8, 0xE0);
    if (hovered && enabled) base = on ? kAccentHover : Color(255, 0xC4, 0xCA, 0xD4);
    if (!enabled) base = alpha(base, 100);
    fillRound(g, RectF(x, y, w, h), h / 2, base);
    const float knob = on ? x + w - 3.0f - 18.0f : x + 3.0f;
    SolidBrush brush(enabled ? Color(255, 255, 255, 255) : Color(180, 255, 255, 255));
    g.FillEllipse(&brush, knob, y + 3.0f, 18.0f, 18.0f);
}

inline void drawChevron(Graphics& g, float cx, float cy, float size, const Color& color, bool up = false) {
    Pen pen(color, 1.7f);
    pen.SetStartCap(Gdiplus::LineCapRound);
    pen.SetEndCap(Gdiplus::LineCapRound);
    const float dir = up ? -1.0f : 1.0f;
    const float h = size * 0.32f * dir;
    g.DrawLine(&pen, cx - size * 0.42f, cy - h, cx, cy + h);
    g.DrawLine(&pen, cx, cy + h, cx + size * 0.42f, cy - h);
}

inline void drawCheck(Graphics& g, float cx, float cy, float size, const Color& color) {
    Pen pen(color, 2.0f);
    pen.SetStartCap(Gdiplus::LineCapRound);
    pen.SetEndCap(Gdiplus::LineCapRound);
    g.DrawLine(&pen, cx - size * 0.42f, cy + size * 0.02f, cx - size * 0.12f, cy + size * 0.32f);
    g.DrawLine(&pen, cx - size * 0.12f, cy + size * 0.32f, cx + size * 0.45f, cy - size * 0.30f);
}

inline void drawBatteryRing(Graphics& g, float cx, float cy, float radius, int value, bool connected,
                            float stroke = 3.0f) {
    if (connected) {
        Pen track(alpha(kMuted, 85), stroke);
        g.DrawEllipse(&track, cx - radius, cy - radius, radius * 2.0f, radius * 2.0f);
        if (value >= 0) {
            const int v = std::clamp(value, 0, 100);
            const Color color = v <= 20 ? kRedRing : (v <= 50 ? kAmberRing : kGreenRing);
            const float sweep = v * 3.6f;
            if (sweep >= 359.9f) {
                Pen ring(color, stroke);
                g.DrawEllipse(&ring, cx - radius, cy - radius, radius * 2.0f, radius * 2.0f);
            } else if (sweep > 0.5f) {
                Pen ring(color, stroke);
                ring.SetStartCap(Gdiplus::LineCapRound);
                ring.SetEndCap(Gdiplus::LineCapRound);
                g.DrawArc(&ring, cx - radius, cy - radius, radius * 2.0f, radius * 2.0f, -90.0f, sweep);
            }
        }
    } else {
        const float r = radius * 0.85f;
        PointF pts[6] = {
            {cx - r * 0.65f, cy - r * 0.65f}, {cx + r * 0.60f, cy + r * 0.45f},
            {cx, cy + r}, {cx, cy - r},
            {cx + r * 0.60f, cy - r * 0.45f}, {cx - r * 0.65f, cy + r * 0.65f},
        };
        GraphicsPath path;
        path.AddLines(pts, 6);
        Pen glyph(alpha(kMuted, 220), std::max(1.6f, stroke * 0.7f));
        glyph.SetLineJoin(Gdiplus::LineJoinRound);
        g.DrawPath(&glyph, &path);
        Pen slash(kRedRing, std::max(1.8f, stroke * 0.7f));
        slash.SetStartCap(Gdiplus::LineCapRound);
        slash.SetEndCap(Gdiplus::LineCapRound);
        g.DrawLine(&slash, cx - r, cy - r, cx + r, cy + r);
    }
}

inline void drawModeGlyph(Graphics& g, int mode, float cx, float cy, float size, const Color& color) {
    Pen pen(color, std::max(1.6f, size / 12.0f));
    pen.SetStartCap(Gdiplus::LineCapRound);
    pen.SetEndCap(Gdiplus::LineCapRound);
    if (mode == 0) {
        const float half = size * 0.26f;
        g.DrawLine(&pen, cx - half, cy, cx + half, cy);
        return;
    }
    static const float kAnc[] = {0.35f, 0.70f, 1.00f, 0.70f, 0.35f};
    static const float kAmbient[] = {0.80f, 0.40f, 0.95f, 0.40f, 0.80f};
    const float* bars = mode == 1 ? kAnc : kAmbient;
    for (int i = 0; i < 5; ++i) {
        const float bx = cx - size * 0.5f + size * (0.18f + i * 0.16f);
        const float half = size * bars[i] * 0.5f;
        g.DrawLine(&pen, bx, cy - half, bx, cy + half);
    }
}

} // namespace theme
