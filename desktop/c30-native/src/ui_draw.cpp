#include "ui.h"

#include <windows.h>
#include <objbase.h>
#include <gdiplus.h>

#include <algorithm>
#include <cmath>
#include <string>
#include <vector>

#include "theme.h"

using namespace theme;

namespace {

void drawImageFit(Graphics& g, Gdiplus::Bitmap* bitmap, const RectF& box) {
    if (!bitmap) return;
    const float iw = static_cast<float>(bitmap->GetWidth());
    const float ih = static_cast<float>(bitmap->GetHeight());
    if (iw <= 0 || ih <= 0) return;
    const float k = std::min(box.Width / iw, box.Height / ih);
    const float w = iw * k;
    const float h = ih * k;
    g.SetInterpolationMode(Gdiplus::InterpolationModeHighQualityBicubic);
    g.DrawImage(bitmap, RectF(box.X + (box.Width - w) * 0.5f, box.Y + (box.Height - h) * 0.5f, w, h));
}

std::wstring shortStatus(const Snapshot& snap) {
    switch (snap.link) {
    case LinkState::Connected:
        return snap.probed ? L"Connected" : L"Connected \u00B7 reading features\u2026";
    case LinkState::Connecting:
        return L"Opening the control channel\u2026";
    case LinkState::Unavailable:
        return L"Bluetooth connected \u00B7 control channel busy";
    case LinkState::Disconnected:
    default:
        return snap.devicePresent ? L"Waiting for the earbuds\u2026" : L"Looking for paired C30\u2026";
    }
}

Color statusColor(const Snapshot& snap) {
    switch (snap.link) {
    case LinkState::Connected: return kGood;
    case LinkState::Connecting: return kAmberRing;
    case LinkState::Unavailable: return kRedRing;
    default: return kSubtle;
    }
}

std::wstring signedDb(int value) {
    if (value > 0) return L"+" + std::to_wstring(value);
    return std::to_wstring(value);
}

void drawPillButton(Graphics& g, const RectF& r, const std::wstring& text, bool primary, bool enabled, bool hovered) {
    Color fill;
    Color ink;
    if (primary) {
        fill = enabled ? (hovered ? kAccentHover : kAccent) : alpha(kAccent, 90);
        ink = kOnAccent;
    } else {
        fill = hovered && enabled ? Color(255, 0xE3, 0xE8, 0xF1) : Color(255, 0xF0, 0xF2, 0xF6);
        ink = enabled ? kInk : kSubtle;
    }
    fillRound(g, r, std::min(r.Height / 2, 14.0f), fill);
    textIn(g, text, r, 12.5f, ink, true, StringAlignmentCenter);
}

} // namespace

void AppUi::paintMain(HDC target, const RECT& client) {
    const int width = client.right - client.left;
    const int height = client.bottom - client.top;
    if (width <= 0 || height <= 0) return;

    HDC memory = CreateCompatibleDC(target);
    HBITMAP bitmap = CreateCompatibleBitmap(target, width, height);
    HGDIOBJ old = SelectObject(memory, bitmap);
    {
        Graphics g(memory);
        g.SetSmoothingMode(Gdiplus::SmoothingModeAntiAlias);
        g.SetPixelOffsetMode(Gdiplus::PixelOffsetModeHighQuality);
        g.SetTextRenderingHint(Gdiplus::TextRenderingHintClearTypeGridFit);
        g.SetCompositingQuality(Gdiplus::CompositingQualityHighQuality);
        g.Clear(kBg);
        g.ScaleTransform(scale_, scale_);

        const Snapshot snap = engine_.snapshot();
        hits_.clear();
        hitOffsetY_ = 0;
        drawMain(g, snap);
    }
    BitBlt(target, 0, 0, width, height, memory, 0, 0, SRCCOPY);
    SelectObject(memory, old);
    DeleteObject(bitmap);
    DeleteDC(memory);
}

void AppUi::drawMain(Graphics& g, const Snapshot& snap) {
    drawHeader(g, snap);
    drawTabs(g);

    const float viewHeight = kWinH - kContentTop;
    const Gdiplus::GraphicsState saved = g.Save();
    g.SetClip(RectF(0, kContentTop, kWinW, viewHeight));
    g.TranslateTransform(0, -scrollY_);
    hitOffsetY_ = scrollY_;

    float contentEnd = kWinH;
    switch (tab_) {
    case 0: contentEnd = drawHome(g, snap, viewHeight); break;
    case 1: contentEnd = drawSound(g, snap, viewHeight); break;
    case 2: contentEnd = drawControls(g, snap, viewHeight); break;
    case 3: contentEnd = drawDevice(g, snap, viewHeight); break;
    default: break;
    }
    hitOffsetY_ = 0;
    g.Restore(saved);

    maxScroll_ = std::max(0.0f, contentEnd - kWinH);
    if (scrollY_ > maxScroll_) {
        scrollY_ = maxScroll_;
        refreshMain();
    }

    if (tab_ == 2 && menuGesture_ != 0) drawGestureMenu(g);
    drawScrollbar(g, contentEnd, viewHeight);

    if (!gestureNotice_.empty()) {
        const std::wstring& text = gestureNotice_;
        const float w = std::min(kWinW - 40.0f, measureText(g, text, 12.0f, false) + 36.0f);
        const RectF toast((kWinW - w) * 0.5f, kWinH - 58.0f, w, 34.0f);
        fillRound(g, toast, 17.0f, Color(242, 0x1F, 0x24, 0x30));
        textIn(g, text, toast, 12.0f, kOnAccent, false, StringAlignmentCenter);
    }
}

void AppUi::drawHeader(Graphics& g, const Snapshot& snap) {
    if (imageLogo_) {
        drawImageFit(g, imageLogo_.get(), RectF(16, 12, 38, 38));
    } else {
        fillRound(g, RectF(16, 12, 38, 38), 12, kAccent);
    }

    textAt(g, L"SOUNDPEATS C30", 62.0f, 9.0f, 16.5f, kInk, true);

    const float dotY = 43.0f;
    fillCircle(g, 67.0f, dotY, 4.0f, statusColor(snap));
    textIn(g, shortStatus(snap), RectF(77.0f, 31.0f, kWinW - 77.0f - 94.0f, 24.0f), 11.5f, kMuted, false,
           StringAlignmentNear);

    auto hovered = [&](HitType t, int id) {
        return hoverKey_ == ((static_cast<long long>(t) << 40) | (static_cast<long long>(id & 0xFFFFF) << 20));
    };

    const HitType types[2] = {HitType::Minimize, HitType::Close};
    const RectF rects[2] = {RectF(kWinW - 86.0f, 14.0f, 32.0f, 32.0f), RectF(kWinW - 48.0f, 14.0f, 32.0f, 32.0f)};
    for (int i = 0; i < 2; ++i) {
        const bool hover = hovered(types[i], 0);
        if (hover) {
            fillCircle(g, rects[i].X + 16.0f, rects[i].Y + 16.0f, 16.0f,
                       i == 1 ? Color(255, 0xFA, 0xDE, 0xDC) : Color(255, 0xE8, 0xEB, 0xF1));
        }
        const float cx = rects[i].X + 16.0f;
        const float cy = rects[i].Y + 16.0f;
        Pen pen(i == 1 && hover ? kRedRing : kMuted, 1.6f);
        pen.SetStartCap(Gdiplus::LineCapRound);
        pen.SetEndCap(Gdiplus::LineCapRound);
        if (i == 0) {
            g.DrawLine(&pen, cx - 5.5f, cy, cx + 5.5f, cy);
        } else {
            g.DrawLine(&pen, cx - 5.0f, cy - 5.0f, cx + 5.0f, cy + 5.0f);
            g.DrawLine(&pen, cx + 5.0f, cy - 5.0f, cx - 5.0f, cy + 5.0f);
        }
        addHit(types[i], 0, 0, rects[i].X, rects[i].Y, rects[i].Width, rects[i].Height, true);
    }
}

void AppUi::drawTabs(Graphics& g) {
    const RectF bar(16.0f, kTabsY, kWinW - 32.0f, kTabsH);
    fillRound(g, bar, 12.0f, Color(255, 0xEC, 0xEE, 0xF2));
    static const wchar_t* kNames[4] = {L"Home", L"Sound", L"Controls", L"Device"};
    const float pad = 3.0f;
    const float tabW = (bar.Width - pad * 2.0f) / 4.0f;
    const float tabH = bar.Height - pad * 2.0f;
    for (int i = 0; i < 4; ++i) {
        const RectF r(bar.X + pad + i * tabW, bar.Y + pad, tabW, tabH);
        const bool selected = tab_ == i;
        const bool hover = hoverKey_ == ((static_cast<long long>(HitType::Tab) << 40) |
                                         (static_cast<long long>(i & 0xFFFFF) << 20));
        if (selected) {
            fillRound(g, r, 9.0f, kCard);
            strokeRound(g, RectF(r.X + 0.5f, r.Y + 0.5f, r.Width - 1.0f, r.Height - 1.0f), 9.0f,
                        Color(255, 0xE1, 0xE4, 0xEA));
        } else if (hover) {
            fillRound(g, r, 9.0f, Color(255, 0xF5, 0xF6, 0xF9));
        }
        textIn(g, kNames[i], r, 12.5f, selected ? kInk : kMuted, selected, StringAlignmentCenter);
        addHit(HitType::Tab, i, 0, r.X, r.Y, r.Width, r.Height, true);
    }
}

// ---- Home -----------------------------------------------------------------

float AppUi::drawHome(Graphics& g, const Snapshot& snap, float) {
    float y = kContentTop + 10.0f;
    y = drawStatusCard(g, snap, y);
    y = drawNoiseCard(g, snap, y);
    y = drawQuickTogglesCard(g, snap, y);

    const RectF button(16.0f, y, kWinW - 32.0f, 42.0f);
    const bool hover = hoverKey_ == ((static_cast<long long>(HitType::ShowPopup) << 40));
    theme::drawCard(g, button, 14.0f, hover ? Color(255, 0xF0, 0xF4, 0xFD) : kCard, kBorder);
    textIn(g, L"Show connection popup", button, 13.0f, kAccent, true, StringAlignmentCenter);
    addHit(HitType::ShowPopup, 0, 0, button.X, button.Y, button.Width, button.Height, true);
    return y + 42.0f + 14.0f;
}

float AppUi::drawStatusCard(Graphics& g, const Snapshot& snap, float y) {
    const float x = 16.0f;
    const float w = kWinW - 32.0f;
    const float h = 190.0f;
    theme::drawCard(g, RectF(x, y, w, h), 18.0f);

    textAt(g, L"SOUNDPEATS C30", x + 16.0f, y + 12.0f, 14.0f, kInk, true);

    const std::wstring status = shortStatus(snap);
    const Color color = statusColor(snap);
    const float pillW = measureText(g, status, 11.0f, true) + 28.0f;
    const RectF pill(x + w - 16.0f - pillW, y + 11.0f, pillW, 24.0f);
    fillRound(g, pill, 12.0f, alpha(color, 26));
    fillCircle(g, pill.X + 11.0f, pill.Y + 12.0f, 3.5f, color);
    textIn(g, status, RectF(pill.X + 18.0f, pill.Y, pill.Width - 20.0f, pill.Height), 11.0f, color, true,
           StringAlignmentNear);

    const bool connected = snap.link == LinkState::Connected;
    const c30::State& st = snap.state;
    const float innerX = x + 16.0f;
    const float innerW = w - 32.0f;
    const float unit = innerW / 3.55f;
    const float widths[3] = {unit, unit, unit * 1.55f};
    Gdiplus::Bitmap* images[3] = {imageLeft_.get(), imageRight_.get(), imageCase_.get()};
    const int values[3] = {st.batteryLeft, st.batteryRight, st.batteryCase};
    const wchar_t* labels[3] = {L"Left", L"Right", L"Case"};

    float cellX = innerX;
    for (int i = 0; i < 3; ++i) {
        const RectF artBox(cellX, y + 46.0f, widths[i], 58.0f);
        drawImageFit(g, images[i], artBox);
        const float cx = cellX + widths[i] * 0.5f;
        const float cy = y + 133.0f;
        drawBatteryRing(g, cx, cy, 22.0f, values[i], connected, 3.0f);
        if (connected) {
            const std::wstring value = values[i] >= 0 ? std::to_wstring(values[i]) + L"%" : L"\u2014";
            textIn(g, value, RectF(cx - 26.0f, cy - 10.0f, 52.0f, 20.0f), 11.0f, kInk, true, StringAlignmentCenter);
        }
        textIn(g, labels[i], RectF(cx - widths[i] * 0.5f, y + 158.0f, widths[i], 16.0f), 11.0f, kMuted, false,
               StringAlignmentCenter);
        cellX += widths[i];
    }
    return y + h + 12.0f;
}

float AppUi::drawNoiseCard(Graphics& g, const Snapshot& snap, float y) {
    const c30::State& st = snap.state;
    if (!st.supported[c30::CMD_ANC_MODE]) return y;

    const bool connected = snap.link == LinkState::Connected;
    const float x = 16.0f;
    const float w = kWinW - 32.0f;
    const float innerX = x + 16.0f;
    const float innerW = w - 32.0f;
    const float tileTop = y + 43.0f;
    const float tileH = 64.0f;
    const float gap = 8.0f;
    const float tileW = (innerW - gap * 2.0f) / 3.0f;

    const bool showScenes = connected && st.ancMode == 1 && !st.ancLevels.empty();
    struct SceneLayout {
        const c30::Level* level;
        float width;
        float x;
        float rowY;
    };
    std::vector<SceneLayout> scenes;
    float sceneHeight = 0.0f;
    if (showScenes) {
        float cursorX = innerX;
        float row = tileTop + tileH + 12.0f + 20.0f;
        for (const c30::Level& level : st.ancLevels) {
            const std::wstring name = c30::sceneName(level.code);
            const float cw = std::max(48.0f, measureText(g, name, 12.0f, level.active) + 28.0f);
            if (cursorX > innerX && cursorX + cw > innerX + innerW) {
                cursorX = innerX;
                row += 30.0f + 8.0f;
            }
            scenes.push_back(SceneLayout{&level, cw, cursorX, row});
            cursorX += cw + 8.0f;
        }
        if (!scenes.empty()) sceneHeight = (scenes.back().rowY + 30.0f) - (tileTop + tileH);
    }
    const float h = 14.0f + 20.0f + 9.0f + tileH + sceneHeight + 14.0f;
    theme::drawCard(g, RectF(x, y, w, h), 18.0f);
    textAt(g, L"Noise control", innerX, y + 13.0f, 14.0f, kInk, true);

    struct ModeDef {
        int mode;
        const wchar_t* label;
    };
    static const ModeDef kModes[3] = {{0, L"Off"}, {2, L"Ambient"}, {1, L"ANC"}};
    auto hovered = [&](HitType t, int id) {
        return hoverKey_ == ((static_cast<long long>(t) << 40) | (static_cast<long long>(id & 0xFFFFF) << 20));
    };

    for (int i = 0; i < 3; ++i) {
        const RectF tile(innerX + i * (tileW + gap), tileTop, tileW, tileH);
        const bool selected = connected && st.ancMode == kModes[i].mode;
        const bool hover = connected && hovered(HitType::Mode, kModes[i].mode);
        Color fill = Color(255, 0xF1, 0xF3, 0xF6);
        if (selected) fill = kAccent;
        else if (hover) fill = Color(255, 0xE7, 0xEB, 0xF2);
        if (!connected) fill = alpha(fill, 140);
        fillRound(g, tile, 16.0f, fill);
        const Color ink = !connected ? alpha(selected ? kOnAccent : kInk, 110) : (selected ? kOnAccent : kInk);
        drawModeGlyph(g, kModes[i].mode, tile.X + tile.Width * 0.5f, tile.Y + 23.0f, 24.0f, ink);
        textIn(g, kModes[i].label, RectF(tile.X, tile.Y + 38.0f, tile.Width, 20.0f), 12.0f, ink, true,
               StringAlignmentCenter);
        addHit(HitType::Mode, kModes[i].mode, 0, tile.X, tile.Y, tile.Width, tile.Height, connected);
    }

    if (showScenes) {
        textAt(g, L"Scene", innerX, tileTop + tileH + 12.0f, 11.0f, kMuted, true);
        for (const SceneLayout& layout : scenes) {
            const RectF chip(layout.x, layout.rowY, layout.width, 30.0f);
            const bool active = layout.level->active;
            const bool hover = hovered(HitType::Scene, layout.level->code);
            const Color fill = active ? kAccent : (hover ? Color(255, 0xE4, 0xE9, 0xF1) : Color(255, 0xF1, 0xF3, 0xF6));
            fillRound(g, chip, 15.0f, fill);
            textIn(g, c30::sceneName(layout.level->code), chip, 12.0f, active ? kOnAccent : kInk, active,
                   StringAlignmentCenter);
            addHit(HitType::Scene, layout.level->code, 0, chip.X, chip.Y, chip.Width, chip.Height, connected);
        }
    }
    return y + h + 12.0f;
}

float AppUi::drawQuickTogglesCard(Graphics& g, const Snapshot& snap, float y) {
    const c30::State& st = snap.state;
    struct RowDef {
        int control;
        const wchar_t* label;
        const wchar_t* detail;
        int value;
    };
    std::vector<RowDef> rows;
    if (st.supported[c30::CMD_GAME_MODE]) rows.push_back({CTL_GAME, L"Game mode", L"Lower latency for gaming", st.gameMode});
    if (st.supported[c30::CMD_MULTIPOINT]) rows.push_back({CTL_MULTIPOINT, L"Multipoint", L"Stay connected to two devices", st.multipoint});
    if (st.supported[c30::CMD_LDAC]) rows.push_back({CTL_LDAC, L"LDAC", L"High-quality audio when available", st.ldac});
    if (rows.empty()) return y;

    const bool connected = snap.link == LinkState::Connected;
    const float x = 16.0f;
    const float w = kWinW - 32.0f;
    const float innerX = x + 16.0f;
    const float innerW = w - 32.0f;
    const float rowsTop = y + 40.0f;
    const float rowH = 48.0f;
    const float h = 40.0f + rows.size() * rowH + 8.0f;
    theme::drawCard(g, RectF(x, y, w, h), 18.0f);
    textAt(g, L"Quick controls", innerX, y + 13.0f, 14.0f, kInk, true);

    for (size_t i = 0; i < rows.size(); ++i) {
        const float rowY = rowsTop + i * rowH;
        if (i > 0) {
            Pen divider(kDivider, 1.0f);
            g.DrawLine(&divider, innerX, rowY, innerX + innerW, rowY);
        }
        drawToggleRow(g, innerX, rowY, innerW, rowH, rows[i].label, rows[i].detail, rows[i].control,
                      rows[i].value == 1, connected);
    }
    return y + h + 12.0f;
}

// ---- Sound ----------------------------------------------------------------

float AppUi::drawSound(Graphics& g, const Snapshot& snap, float) {
    float y = kContentTop + 10.0f;
    y = drawEqCard(g, snap, y);
    y = drawExtrasCard(g, snap, y);

    const c30::State& st = snap.state;
    if (st.supported[c30::CMD_PROMPT_VOLUME]) {
        const bool connected = snap.link == LinkState::Connected;
        const float x = 16.0f;
        const float w = kWinW - 32.0f;
        const float innerX = x + 16.0f;
        const float innerW = w - 32.0f;
        const float h = 86.0f;
        theme::drawCard(g, RectF(x, y, w, h), 18.0f);
        textAt(g, L"Voice prompt volume", innerX, y + 13.0f, 14.0f, kInk, true);

        const bool dragging = dragKind_ == DragKind::PromptVolume;
        const int value = dragging ? dragValue_ : st.promptVolume;
        const std::wstring valueText = value >= 0 ? std::to_wstring(std::clamp(value, 0, 100)) + L"%" : L"\u2014";
        textIn(g, valueText, RectF(innerX + innerW - 80.0f, y + 11.0f, 80.0f, 20.0f), 13.0f,
               connected ? kAccent : kSubtle, true, StringAlignmentFar);

        const float trackX = innerX;
        const float trackY = y + 56.0f;
        const float trackW = innerW;
        fillRound(g, RectF(trackX, trackY - 3.0f, trackW, 6.0f), 3.0f, kTrack);
        const int shown = value >= 0 ? std::clamp(value, 0, 100) : 0;
        const float ratio = shown / 100.0f;
        if (ratio > 0.0f) {
            fillRound(g, RectF(trackX, trackY - 3.0f, std::max(6.0f, trackW * ratio), 6.0f), 3.0f,
                      connected ? kAccent : alpha(kAccent, 110));
        }
        const float knobX = trackX + trackW * ratio;
        fillCircle(g, knobX, trackY, 8.0f, kCard);
        Pen knob(connected ? kAccent : kSubtle, 2.5f);
        g.DrawEllipse(&knob, knobX - 8.0f, trackY - 8.0f, 16.0f, 16.0f);

        addHit(HitType::SliderPrompt, 0, 0, trackX - 6.0f, trackY - 14.0f, trackW + 12.0f, 28.0f, connected,
               trackX, trackW, 0, 100);
        y += h + 12.0f;
    }
    return y + 14.0f;
}

float AppUi::drawEqCard(Graphics& g, const Snapshot& snap, float y) {
    const bool connected = snap.link == LinkState::Connected;
    const bool custom = settings_.eqMode == c30::kEqCustomMode;
    const float x = 16.0f;
    const float w = kWinW - 32.0f;
    const float innerX = x + 16.0f;
    const float innerW = w - 32.0f;
    const float padX = 13.0f;
    const float chipH = 30.0f;
    const float gap = 6.0f;

    struct ChipLayout {
        int index;
        std::wstring name;
        float x;
        float y;
        float w;
    };
    std::vector<ChipLayout> chips;
    float cursorX = innerX;
    float rowY = y + 42.0f;
    for (int i = 0; i <= c30::kEqCustomMode; ++i) {
        const std::wstring name = c30::eqPresetName(i);
        const float cw = std::max(46.0f, measureText(g, name, 12.0f, false) + padX * 2.0f);
        if (cursorX > innerX && cursorX + cw > innerX + innerW + 0.5f) {
            cursorX = innerX;
            rowY += chipH + gap;
        }
        chips.push_back(ChipLayout{i, name, cursorX, rowY, cw});
        cursorX += cw + gap;
    }

    const float captionY = rowY + chipH + 8.0f;
    const float valuesY = captionY + 20.0f;
    const float trackTop = valuesY + 17.0f;
    const float trackH = 92.0f;
    const float freqY = trackTop + trackH + 7.0f;
    const float buttonY = freqY + 14.0f + 9.0f;
    const float buttonH = 38.0f;
    const float h = (custom ? buttonY + buttonH + 14.0f : freqY + 14.0f + 15.0f) - y;

    theme::drawCard(g, RectF(x, y, w, h), 18.0f);
    textAt(g, L"Equalizer", innerX, y + 13.0f, 14.0f, kInk, true);
    auto hovered = [&](HitType t, int id) {
        return hoverKey_ == ((static_cast<long long>(t) << 40) | (static_cast<long long>(id & 0xFFFFF) << 20));
    };

    for (const ChipLayout& chip : chips) {
        const RectF r(chip.x, chip.y, chip.w, chipH);
        const bool selected = settings_.eqMode == chip.index;
        const bool hover = hovered(HitType::Preset, chip.index);
        const Color fill = selected ? kAccent : (hover ? Color(255, 0xE4, 0xE9, 0xF1) : Color(255, 0xF1, 0xF3, 0xF6));
        fillRound(g, r, 15.0f, fill);
        textIn(g, chip.name, r, 12.0f, selected ? kOnAccent : kInk, selected, StringAlignmentCenter);
        addHit(HitType::Preset, chip.index, 0, r.X, r.Y, r.Width, r.Height, true);
    }

    textAt(g, L"C30 does not report its EQ. It is re-sent on every connect.", innerX, captionY, 10.5f, kSubtle);

    static const wchar_t* kFreqLabels[c30::kEqBands] = {L"20", L"160", L"300", L"800", L"1.8k", L"2.8k", L"5k", L"8k", L"16k"};
    const float colW = innerW / static_cast<float>(c30::kEqBands);
    const float centerY = trackTop + trackH * 0.5f;
    for (int i = 0; i < c30::kEqBands; ++i) {
        const float cx = innerX + colW * (static_cast<float>(i) + 0.5f);
        const bool draggingThis = dragKind_ == DragKind::EqBand && dragId_ == i;
        const int value = draggingThis ? dragValue_ : settings_.customGains[i];
        const Color valueColor = custom || draggingThis ? kInk : alpha(kMuted, 150);
        textIn(g, signedDb(value), RectF(cx - colW * 0.5f, valuesY, colW, 16.0f), 11.0f, valueColor, true,
               StringAlignmentCenter);

        fillRound(g, RectF(cx - 3.0f, trackTop, 6.0f, trackH), 3.0f, kTrack);
        Pen zero(alpha(kMuted, 90), 1.0f);
        g.DrawLine(&zero, cx - 8.0f, centerY, cx + 8.0f, centerY);

        const float valueY = centerY - (static_cast<float>(std::clamp(value, -6, 6)) / 6.0f) * (trackH * 0.5f - 8.0f);
        const Color active = custom || draggingThis ? kAccent : alpha(kSubtle, 150);
        if (std::fabs(valueY - centerY) > 1.0f) {
            const float top = std::min(valueY, centerY);
            const float height = std::max(4.0f, std::fabs(valueY - centerY));
            fillRound(g, RectF(cx - 3.0f, top, 6.0f, height), 3.0f, active);
        }
        fillCircle(g, cx, valueY, 8.0f, kCard);
        Pen knob(active, 2.5f);
        g.DrawEllipse(&knob, cx - 8.0f, valueY - 8.0f, 16.0f, 16.0f);

        textIn(g, kFreqLabels[i], RectF(cx - colW * 0.5f, freqY, colW, 14.0f), 10.5f, kMuted, false,
               StringAlignmentCenter);
        addHit(HitType::SliderEq, i, 0, cx - 20.0f, trackTop, 40.0f, trackH, true, 0, 0, -6, 6);
    }

    if (custom) {
        const RectF button(innerX, buttonY, innerW, buttonH);
        const bool hover = hovered(HitType::ApplyCustom, 0);
        drawPillButton(g, button, L"Send custom EQ to earbuds", true, connected, hover);
        addHit(HitType::ApplyCustom, 0, 0, button.X, button.Y, button.Width, button.Height, connected);
    }
    return y + h + 12.0f;
}

float AppUi::drawExtrasCard(Graphics& g, const Snapshot& snap, float y) {
    const c30::State& st = snap.state;
    struct RowDef {
        int control;
        const wchar_t* label;
        const wchar_t* detail;
        int value;
    };
    std::vector<RowDef> rows;
    if (st.supported[c30::CMD_ENV_ADAPTIVE]) rows.push_back({CTL_ENV, L"Environment adaptive", L"Adjust noise control to your surroundings", st.envAdaptive});
    if (st.supported[c30::CMD_MOVIE_MODE]) rows.push_back({CTL_MOVIE, L"Movie mode", L"Boost dialogue and effects", st.movieMode});
    if (st.supported[c30::CMD_WATER_DRAIN]) rows.push_back({CTL_WATER, L"Water drain", L"Play a tone to clear water from the drivers", st.waterDrain});
    if (rows.empty()) return y;

    const bool connected = snap.link == LinkState::Connected;
    const float x = 16.0f;
    const float w = kWinW - 32.0f;
    const float innerX = x + 16.0f;
    const float innerW = w - 32.0f;
    const float rowsTop = y + 40.0f;
    const float rowH = 48.0f;
    const float h = 40.0f + rows.size() * rowH + 8.0f;
    theme::drawCard(g, RectF(x, y, w, h), 18.0f);
    textAt(g, L"Sound features", innerX, y + 13.0f, 14.0f, kInk, true);

    for (size_t i = 0; i < rows.size(); ++i) {
        const float rowY = rowsTop + i * rowH;
        if (i > 0) {
            Pen divider(kDivider, 1.0f);
            g.DrawLine(&divider, innerX, rowY, innerX + innerW, rowY);
        }
        drawToggleRow(g, innerX, rowY, innerW, rowH, rows[i].label, rows[i].detail, rows[i].control,
                      rows[i].value == 1, connected);
    }
    return y + h + 12.0f;
}
