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

std::wstring shortConnectionStatus(const Snapshot& snap) {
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

void drawSoftPill(Graphics& g, const RectF& r, const std::wstring& text, bool enabled, bool hovered,
                  const Color& textColor = kInk) {
    const Color fill = hovered && enabled ? Color(255, 0xE1, 0xE8, 0xF7) : Color(255, 0xF0, 0xF2, 0xF6);
    fillRound(g, r, std::min(r.Height * 0.5f, 15.0f), fill);
    textIn(g, text, r, 11.5f, enabled ? textColor : alpha(kSubtle, 180), true, StringAlignmentCenter);
}

} // namespace

void AppUi::drawToggleRow(Graphics& g, float x, float y, float w, float h, const wchar_t* label,
                          const wchar_t* detail, int controlId, bool on, bool enabled, bool showToggle,
                          const wchar_t* actionLabel) {
    const bool hovered = hoverKey_ == ((static_cast<long long>(HitType::Toggle) << 40) |
                                       (static_cast<long long>(controlId & 0xFFFFF) << 20));
    const Color titleColor = enabled ? kInk : kSubtle;
    const Color detailColor = enabled ? kMuted : alpha(kSubtle, 190);
    if (detail && detail[0] != L'\0') {
        textAt(g, label, x, y + 6.0f, 13.0f, titleColor);
        textIn(g, detail, RectF(x, y + 24.0f, w - 58.0f, 17.0f), 11.0f, detailColor);
    } else {
        textIn(g, label, RectF(x, y, w - 58.0f, h), 13.0f, titleColor);
    }
    if (showToggle) {
        drawSwitch(g, x + w - 42.0f, y + (h - 24.0f) * 0.5f, on, enabled, hovered && enabled);
        addHit(HitType::Toggle, controlId, 0, x - 2.0f, y, w + 4.0f, h, enabled);
    } else if (actionLabel) {
        const float bw = std::max(64.0f, measureText(g, actionLabel, 11.5f, true) + 30.0f);
        const RectF pill(x + w - bw, y + (h - 30.0f) * 0.5f, bw, 30.0f);
        drawSoftPill(g, pill, actionLabel, enabled, hovered && enabled, kAccent);
    }
}

float AppUi::drawControls(Graphics& g, const Snapshot& snap, float) {
    float y = kContentTop + 10.0f;
    y = drawTouchCard(g, snap, y);
    y = drawGesturesCard(g, snap, y);

    const c30::State& st = snap.state;
    const bool findLeft = st.supported[c30::CMD_FIND_LEFT];
    const bool findRight = st.supported[c30::CMD_FIND_RIGHT];
    if (findLeft || findRight) {
        const bool connected = snap.link == LinkState::Connected;
        const float x = 16.0f;
        const float w = kWinW - 32.0f;
        const float innerX = x + 16.0f;
        const float innerW = w - 32.0f;
        const float buttonTop = y + 44.0f;
        const float buttonH = 46.0f;
        const float h = 44.0f + buttonH + 15.0f;
        theme::drawCard(g, RectF(x, y, w, h), 18.0f);
        textAt(g, L"Find earbuds", innerX, y + 13.0f, 14.0f, kInk, true);

        auto hovered = [&](HitType t) {
            return hoverKey_ == (static_cast<long long>(t) << 40);
        };
        const float gap = 10.0f;
        const float bw = findLeft && findRight ? (innerW - gap) * 0.5f : innerW;
        float bx = innerX;
        if (findLeft) {
            const bool ringing = st.findLeft == 1;
            const std::wstring text = ringing ? L"Stop left beep" : L"Find left";
            const RectF r(bx, buttonTop, bw, buttonH);
            const bool hover = hovered(HitType::FindLeft);
            Color fill = ringing ? kAccent : (hover && connected ? Color(255, 0xE1, 0xE8, 0xF7) : Color(255, 0xF0, 0xF2, 0xF6));
            if (!connected) fill = alpha(fill, 120);
            fillRound(g, r, 14.0f, fill);
            textIn(g, text, r, 12.5f, ringing ? kOnAccent : (connected ? kInk : kSubtle), true, StringAlignmentCenter);
            addHit(HitType::FindLeft, 0, 0, r.X, r.Y, r.Width, r.Height, connected);
            bx += bw + gap;
        }
        if (findRight) {
            const bool ringing = st.findRight == 1;
            const std::wstring text = ringing ? L"Stop right beep" : L"Find right";
            const RectF r(bx, buttonTop, bw, buttonH);
            const bool hover = hovered(HitType::FindRight);
            Color fill = ringing ? kAccent : (hover && connected ? Color(255, 0xE1, 0xE8, 0xF7) : Color(255, 0xF0, 0xF2, 0xF6));
            if (!connected) fill = alpha(fill, 120);
            fillRound(g, r, 14.0f, fill);
            textIn(g, text, r, 12.5f, ringing ? kOnAccent : (connected ? kInk : kSubtle), true, StringAlignmentCenter);
            addHit(HitType::FindRight, 0, 0, r.X, r.Y, r.Width, r.Height, connected);
        }
        y += h + 12.0f;
    }

    if (!st.supported[c30::CMD_TOUCH_DISABLED] && !st.supported[c30::CMD_CUSTOM_KEYS] && !findLeft && !findRight) {
        const float x = 16.0f;
        const float w = kWinW - 32.0f;
        const float h = 72.0f;
        theme::drawCard(g, RectF(x, y, w, h), 18.0f);
        textIn(g, snap.probed ? L"No C30 control features were reported." : L"Reading the earbuds' features\u2026",
               RectF(x, y, w, h), 12.5f, kMuted, false, StringAlignmentCenter);
        y += h + 12.0f;
    }
    return y + 14.0f;
}

float AppUi::drawTouchCard(Graphics& g, const Snapshot& snap, float y) {
    const c30::State& st = snap.state;
    if (!st.supported[c30::CMD_TOUCH_DISABLED]) return y;
    const bool connected = snap.link == LinkState::Connected;
    const float x = 16.0f;
    const float w = kWinW - 32.0f;
    const float innerX = x + 16.0f;
    const float innerW = w - 32.0f;
    const float rowTop = y + 40.0f;
    const float rowH = 48.0f;
    const float h = rowTop + rowH + 8.0f - y;
    theme::drawCard(g, RectF(x, y, w, h), 18.0f);
    textAt(g, L"Touch controls", innerX, y + 13.0f, 14.0f, kInk, true);
    drawToggleRow(g, innerX, rowTop, innerW, rowH, L"Disable touch controls",
                  L"Ignore taps and holds on the earbuds", CTL_TOUCH, st.touchDisabled == 1, connected);
    return y + h + 12.0f;
}

float AppUi::drawGesturesCard(Graphics& g, const Snapshot& snap, float y) {
    const c30::State& st = snap.state;
    if (!st.supported[c30::CMD_CUSTOM_KEYS]) return y;
    const bool connected = snap.link == LinkState::Connected;
    const float x = 16.0f;
    const float w = kWinW - 32.0f;
    const float innerX = x + 16.0f;
    const float innerW = w - 32.0f;
    const float rowH = 44.0f;
    const float rowsTop = y + 60.0f;
    const float h = 60.0f + 8.0f * rowH + 8.0f;
    theme::drawCard(g, RectF(x, y, w, h), 18.0f);
    textAt(g, L"Custom controls", innerX, y + 13.0f, 14.0f, kInk, true);
    textIn(g, L"Choose what each earbud gesture does.", RectF(innerX, y + 34.0f, innerW, 16.0f), 11.0f, kMuted);

    auto hovered = [&](HitType t, int id, int aux = 0) {
        return hoverKey_ == ((static_cast<long long>(t) << 40) | (static_cast<long long>(id & 0xFFFFF) << 20) |
                             static_cast<long long>(aux & 0xFFFFF));
    };

    const std::wstring resetLabel = resetArmed_ ? L"Tap to confirm" : L"Reset";
    const float resetW = measureText(g, resetLabel, 11.5f, true) + 30.0f;
    const RectF resetRect(innerX + innerW - resetW, y + 9.0f, resetW, 28.0f);
    drawSoftPill(g, resetRect, resetLabel, connected, hovered(HitType::ResetGestures, 0), kAccent);
    addHit(HitType::ResetGestures, 0, 0, resetRect.X, resetRect.Y, resetRect.Width, resetRect.Height, connected);

    for (int gesture = 1; gesture <= 8; ++gesture) {
        const float rowY = rowsTop + (gesture - 1) * rowH;
        if (gesture > 1) {
            Pen divider(kDivider, 1.0f);
            g.DrawLine(&divider, innerX, rowY, innerX + innerW, rowY);
        }
        textIn(g, c30::gestureName(gesture), RectF(innerX, rowY, innerW - 168.0f, rowH), 12.5f,
               connected ? kInk : kSubtle);
        const int action = st.keyAction[gesture];
        const std::wstring label = action >= 0 ? c30::actionName(action) : L"\u2014";
        const RectF pill(innerX + innerW - 160.0f, rowY + (rowH - 30.0f) * 0.5f, 160.0f, 30.0f);
        const bool activeMenu = menuGesture_ == gesture;
        const bool hover = hovered(HitType::GesturePill, gesture);
        const Color fill = activeMenu || hover ? Color(255, 0xE4, 0xEC, 0xFC) : Color(255, 0xF1, 0xF3, 0xF6);
        fillRound(g, pill, 15.0f, connected ? fill : alpha(fill, 130));
        textIn(g, label, RectF(pill.X + 12.0f, pill.Y, pill.Width - 38.0f, pill.Height), 11.5f,
               connected ? kInk : kSubtle);
        drawChevron(g, pill.X + pill.Width - 17.0f, pill.Y + pill.Height * 0.5f, 10.0f,
                    connected ? kMuted : alpha(kSubtle, 160), activeMenu);
        addHit(HitType::GesturePill, gesture, 0, pill.X, pill.Y, pill.Width, pill.Height, connected);

        if (activeMenu) {
            menuW_ = 184.0f;
            menuH_ = 9.0f * 34.0f + 10.0f;
            const float pillWindowY = pill.Y - scrollY_;
            const float pillRight = pill.X + pill.Width;
            menuX_ = std::clamp(pillRight - menuW_, 8.0f, kWinW - 8.0f - menuW_);
            float my = pillWindowY + 34.0f;
            if (my + menuH_ > kWinH - 8.0f) my = pillWindowY - menuH_ - 4.0f;
            menuY_ = std::clamp(my, kTabsY, kWinH - 8.0f - menuH_);
        }
    }
    return y + h + 12.0f;
}

void AppUi::drawGestureMenu(Graphics& g) {
    if (menuGesture_ == 0 || menuW_ <= 0.0f) return;
    const float x = menuX_;
    const float y = menuY_;
    const float w = menuW_;
    const float h = menuH_;
    fillRound(g, RectF(x - 2.0f, y + 4.0f, w + 4.0f, h), 16.0f, Color(20, 0, 0, 0));
    fillRound(g, RectF(x, y + 2.0f, w, h), 16.0f, Color(16, 0, 0, 0));
    fillRound(g, RectF(x, y, w, h), 14.0f, kCard);
    strokeRound(g, RectF(x + 0.5f, y + 0.5f, w - 1.0f, h - 1.0f), 14.0f, kBorder);

    const Snapshot snap = engine_.snapshot();
    const int current = snap.state.keyAction[menuGesture_];
    for (int action = 0; action <= 8; ++action) {
        const float itemY = y + 5.0f + action * 34.0f;
        const RectF item(x + 5.0f, itemY, w - 10.0f, 34.0f);
        const bool selected = current == action;
        const bool hover = hoverKey_ == ((static_cast<long long>(HitType::GestureMenuItem) << 40) |
                                         (static_cast<long long>(menuGesture_ & 0xFFFFF) << 20) |
                                         static_cast<long long>(action & 0xFFFFF));
        if (selected) fillRound(g, item, 10.0f, Color(255, 0xE8, 0xEF, 0xFD));
        else if (hover) fillRound(g, item, 10.0f, Color(255, 0xF3, 0xF5, 0xF8));
        textIn(g, c30::actionName(action), RectF(item.X + 10.0f, item.Y, item.Width - 36.0f, item.Height), 12.5f,
               selected ? kAccent : kInk, selected);
        if (selected) drawCheck(g, item.X + item.Width - 17.0f, item.Y + item.Height * 0.5f, 12.0f, kAccent);
        addHit(HitType::GestureMenuItem, menuGesture_, action, item.X, item.Y, item.Width, item.Height, true);
    }
}

float AppUi::drawDevice(Graphics& g, const Snapshot& snap, float) {
    float y = kContentTop + 10.0f;
    y = drawConnectionCard(g, snap, y);
    y = drawMoreCard(g, snap, y);
    return y + 14.0f;
}

float AppUi::drawConnectionCard(Graphics& g, const Snapshot& snap, float y) {
    const float x = 16.0f;
    const float w = kWinW - 32.0f;
    const float innerX = x + 16.0f;
    const float innerW = w - 32.0f;
    const bool busy = snap.link == LinkState::Unavailable;
    const float infoTop = y + 42.0f;
    const float rowH = 24.0f;
    const float infoEnd = infoTop + 4.0f * rowH;
    const float noteTop = infoEnd + 4.0f;
    const float noteH = busy ? 48.0f : 0.0f;
    const float buttonsTop = (busy ? noteTop + noteH : infoEnd) + 12.0f;
    const float buttonH = 40.0f;
    const float h = buttonsTop + buttonH + 16.0f - y;
    theme::drawCard(g, RectF(x, y, w, h), 18.0f);
    textAt(g, L"Connection", innerX, y + 13.0f, 14.0f, kInk, true);

    const std::wstring firmware = snap.state.firmwareRaw.empty()
                                      ? L"\u2014"
                                      : L"v" + c30::firmwareVersion(snap.state.firmwareRaw);
    struct InfoRow {
        const wchar_t* key;
        std::wstring value;
    };
    const InfoRow rows[4] = {
        {L"Status", shortConnectionStatus(snap)},
        {L"Device", snap.deviceName.empty() ? L"SOUNDPEATS C30" : snap.deviceName},
        {L"Firmware", firmware},
        {L"Address", snap.address.empty() ? L"\u2014" : snap.address},
    };
    for (int i = 0; i < 4; ++i) {
        const float rowY = infoTop + i * rowH;
        textIn(g, rows[i].key, RectF(innerX, rowY, 80.0f, rowH), 11.5f, kMuted);
        textIn(g, rows[i].value, RectF(innerX + 82.0f, rowY, innerW - 82.0f, rowH), 12.0f, kInk);
    }
    if (busy) {
        const RectF note(innerX, noteTop, innerW, noteH);
        fillRound(g, note, 10.0f, Color(255, 0xFB, 0xEB, 0xEB));
        textIn(g, L"The control channel is busy. Close the phone app using", RectF(note.X + 10.0f, note.Y + 5.0f, note.Width - 20.0f, 18.0f), 11.0f, Color(255, 0x9F, 0x2C, 0x2C));
        textIn(g, L"the earbuds, then press Reconnect.", RectF(note.X + 10.0f, note.Y + 23.0f, note.Width - 20.0f, 18.0f), 11.0f, Color(255, 0x9F, 0x2C, 0x2C));
    }

    auto hovered = [&](HitType t) { return hoverKey_ == (static_cast<long long>(t) << 40); };
    const float gap = 10.0f;
    const float bw = (innerW - gap) * 0.5f;
    const RectF reconnect(innerX, buttonsTop, bw, buttonH);
    const bool reconnectHover = hovered(HitType::Reconnect);
    fillRound(g, reconnect, 14.0f, reconnectHover ? kAccentHover : kAccent);
    textIn(g, L"Reconnect", reconnect, 12.5f, kOnAccent, true, StringAlignmentCenter);
    addHit(HitType::Reconnect, 0, 0, reconnect.X, reconnect.Y, reconnect.Width, reconnect.Height, true);

    const RectF bluetooth(innerX + bw + gap, buttonsTop, bw, buttonH);
    const bool btHover = hovered(HitType::BluetoothSettings);
    fillRound(g, bluetooth, 14.0f, btHover ? Color(255, 0xE1, 0xE8, 0xF7) : Color(255, 0xF0, 0xF2, 0xF6));
    textIn(g, L"Bluetooth settings", bluetooth, 12.5f, kInk, true, StringAlignmentCenter);
    addHit(HitType::BluetoothSettings, 0, 0, bluetooth.X, bluetooth.Y, bluetooth.Width, bluetooth.Height, true);
    return y + h + 12.0f;
}

float AppUi::drawMoreCard(Graphics& g, const Snapshot& snap, float y) {
    (void)snap;
    const float x = 16.0f;
    const float w = kWinW - 32.0f;
    const float innerX = x + 16.0f;
    const float innerW = w - 32.0f;
    const float rowsTop = y + 40.0f;
    const float rowH = 48.0f;
    const float tallRows = 3.0f * rowH;
    const float h = 40.0f + tallRows + 8.0f;
    theme::drawCard(g, RectF(x, y, w, h), 18.0f);
    textAt(g, L"Application", innerX, y + 13.0f, 14.0f, kInk, true);

    drawToggleRow(g, innerX, rowsTop, innerW, rowH, L"Show popup on connect",
                  L"Open the popup when the C30 connects", CTL_AUTO_POPUP, settings_.autoPopup, true);

    Pen divider(kDivider, 1.0f);
    float rowY = rowsTop + rowH;
    g.DrawLine(&divider, innerX, rowY, innerX + innerW, rowY);
    drawToggleRow(g, innerX, rowY, innerW, rowH, L"Start with Windows",
                  L"Run quietly in the tray when you sign in", CTL_AUTOSTART, isAutoStartEnabled(), true);

    rowY += rowH;
    g.DrawLine(&divider, innerX, rowY, innerX + innerW, rowY);
    const bool showHover = hoverKey_ == (static_cast<long long>(HitType::ShowPopup) << 40);
    textAt(g, L"Connection popup", innerX, rowY + 6.0f, 13.0f, kInk);
    textIn(g, L"Preview the popup now", RectF(innerX, rowY + 24.0f, innerW - 90.0f, 17.0f), 11.0f, kMuted);
    const RectF showPill(innerX + innerW - 72.0f, rowY + (rowH - 30.0f) * 0.5f, 72.0f, 30.0f);
    drawSoftPill(g, showPill, L"Show", true, showHover, kAccent);
    addHit(HitType::ShowPopup, 0, 0, showPill.X, showPill.Y, showPill.Width, showPill.Height, true);

    y += h + 12.0f;

    // Global shortcuts card
    const float shortRowsTop = y + 40.0f;
    const float shortRowH = 48.0f;
    const float hintH = 20.0f;
    const float shortH = 40.0f + 2.0f * shortRowH + hintH + 6.0f;
    theme::drawCard(g, RectF(x, y, w, shortH), 18.0f);
    textAt(g, L"Global shortcuts", innerX, y + 13.0f, 14.0f, kInk, true);

    struct ShortcutRow {
        const wchar_t* label;
        const wchar_t* detail;
        HitType type;
        int captureId;
        const Hotkey* hotkey;
        bool registered;
    };
    const ShortcutRow shortcuts[2] = {
        {L"Open control window", L"Show the window from anywhere", HitType::HotkeyOpen, 1, &settings_.hotkeyOpen,
         hotkeyOpenOk_},
        {L"Connection popup", L"Show the popup from anywhere", HitType::HotkeyPopup, 2, &settings_.hotkeyPopup,
         hotkeyPopupOk_},
    };
    for (int i = 0; i < 2; ++i) {
        const ShortcutRow& row = shortcuts[i];
        const float shortRowY = shortRowsTop + i * shortRowH;
        if (i > 0) {
            Pen shortDivider(kDivider, 1.0f);
            g.DrawLine(&shortDivider, innerX, shortRowY, innerX + innerW, shortRowY);
        }
        const bool capturing = captureHotkey_ == row.captureId;
        const std::wstring text = capturing ? L"Press keys\u2026" : formatHotkey(*row.hotkey);
        const float pillW = std::clamp(measureText(g, text, 11.5f, true) + 28.0f, 96.0f, 168.0f);
        const RectF pill(innerX + innerW - pillW, shortRowY + (shortRowH - 30.0f) * 0.5f, pillW, 30.0f);
        const bool hover = hoverKey_ == (static_cast<long long>(row.type) << 40);
        Color fill = Color(255, 0xF0, 0xF2, 0xF6);
        Color textColor = kInk;
        if (capturing) {
            fill = kAccent;
            textColor = kOnAccent;
        } else if (hover) {
            fill = Color(255, 0xE1, 0xE8, 0xF7);
            textColor = kAccent;
        }
        fillRound(g, pill, 15.0f, fill);
        textIn(g, text, pill, 11.5f, textColor, true, StringAlignmentCenter);

        const float leftW = innerW - pillW - 12.0f;
        textAt(g, row.label, innerX, shortRowY + 6.0f, 13.0f, kInk);
        const bool failed = !capturing && row.hotkey->valid() && !row.registered;
        const wchar_t* detail = capturing ? (hotkeyCaptureWarn_ ? L"Hold Ctrl, Alt or Win and press a key"
                                                                : L"Press a key combination\u2026")
                                          : (failed ? L"In use by another app" : row.detail);
        textIn(g, detail, RectF(innerX, shortRowY + 24.0f, leftW, 17.0f), 11.0f,
               failed || (capturing && hotkeyCaptureWarn_) ? Color(255, 0x9F, 0x2C, 0x2C) : kMuted);
        addHit(row.type, 0, 0, pill.X, pill.Y, pill.Width, pill.Height, true);
    }
    const float hintY = shortRowsTop + 2.0f * shortRowH + 4.0f;
    textIn(g, L"Click a shortcut and press keys. Backspace clears, Esc cancels.", RectF(innerX, hintY, innerW, 16.0f),
           10.5f, kSubtle);
    y += shortH + 12.0f;

    const float aboutH = 94.0f;
    theme::drawCard(g, RectF(x, y, w, aboutH), 18.0f);
    textAt(g, L"Peats C30 for Windows", innerX, y + 13.0f, 13.5f, kInk, true);
    textAt(g, L"Version 1.0", innerX + innerW - 70.0f, y + 15.0f, 11.0f, kSubtle);
    textIn(g, L"A small native controller for SOUNDPEATS C30 earbuds.", RectF(innerX, y + 38.0f, innerW, 18.0f),
           11.5f, kMuted);
    textIn(g, L"No telemetry and no background services: it only lives in the tray.", RectF(innerX, y + 58.0f, innerW, 18.0f),
           11.5f, kMuted);
    return y + aboutH + 12.0f;
}

void AppUi::drawScrollbar(Graphics& g, float contentEnd, float viewHeight) {
    if (contentEnd <= kWinH || maxScroll_ <= 0.0f) return;
    const float trackX = kWinW - 6.0f;
    const float trackY = kContentTop + 6.0f;
    const float trackH = viewHeight - 12.0f;
    fillRound(g, RectF(trackX, trackY, 3.0f, trackH), 1.5f, alpha(kBorder, 120));
    const float visible = kWinH - kContentTop;
    const float thumbH = std::max(36.0f, trackH * (visible / contentEnd));
    const float travel = trackH - thumbH;
    const float ratio = std::clamp(scrollY_ / maxScroll_, 0.0f, 1.0f);
    fillRound(g, RectF(trackX, trackY + travel * ratio, 3.0f, thumbH), 1.5f,
              Color(255, 0xB9, 0xC0, 0xCC));
}
