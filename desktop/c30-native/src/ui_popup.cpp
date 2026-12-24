#include "ui.h"

#include <windows.h>
#include <objbase.h>
#include <gdiplus.h>

#include <algorithm>
#include <cmath>
#include <string>

#include "theme.h"

using namespace theme;

namespace {

constexpr float kPopupWidth = 420.0f;
constexpr float kCardX = 12.0f;
constexpr float kCardY = 10.0f;
constexpr float kCardW = 396.0f;
constexpr float kContentX = 40.0f;
constexpr float kContentW = 340.0f;
constexpr float kContentRight = 380.0f;
constexpr float kTop = 32.0f;
constexpr float kArtTop = 112.0f;
constexpr float kArtHeight = 112.0f;
constexpr float kGaugeTop = 232.0f;
constexpr float kModesTop = 328.0f;
constexpr float kModesHeight = 68.0f;
constexpr float kReconnectTop = 404.0f;
constexpr float kReconnectHeight = 48.0f;

float popupCardHeight(bool connected) {
    return connected ? 414.0f : 470.0f;
}

void drawImageFitPopup(Graphics& g, Gdiplus::Bitmap* bitmap, const RectF& box) {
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

int popupKey(int type, int id) {
    return type * 1000 + id;
}

} // namespace

void AppUi::showPopup(bool manual) {
    (void)manual;
    if (!main_ || exiting_) return;
    if (!popup_) {
        popup_ = CreateWindowExW(WS_EX_LAYERED | WS_EX_TOPMOST | WS_EX_TOOLWINDOW | WS_EX_NOACTIVATE, kPopupWindowClass,
                                 L"SOUNDPEATS C30", WS_POPUP, 0, 0, 10, 10, nullptr, nullptr, instance_, this);
        if (!popup_) return;
    }
    const UINT dpi = main_ ? GetDpiForWindow(main_) : 96;
    popupScale_ = dpi > 0 ? static_cast<float>(dpi) / 96.0f : scale_;
    popupHoverKey_ = -1;
    popupVisible_ = true;
    renderPopup();
    ShowWindow(popup_, SW_SHOWNOACTIVATE);
    SetWindowPos(popup_, HWND_TOPMOST, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_NOACTIVATE);
}

void AppUi::hidePopup() {
    popupVisible_ = false;
    popupHoverKey_ = -1;
    popupHits_.clear();
    if (popup_) ShowWindow(popup_, SW_HIDE);
}

LRESULT CALLBACK AppUi::popupProcStatic(HWND hwnd, UINT msg, WPARAM wParam, LPARAM lParam) {
    if (msg == WM_NCCREATE) {
        auto* cs = reinterpret_cast<CREATESTRUCTW*>(lParam);
        SetWindowLongPtrW(hwnd, GWLP_USERDATA, reinterpret_cast<LONG_PTR>(cs->lpCreateParams));
        return DefWindowProcW(hwnd, msg, wParam, lParam);
    }
    AppUi* app = reinterpret_cast<AppUi*>(GetWindowLongPtrW(hwnd, GWLP_USERDATA));
    if (!app) return DefWindowProcW(hwnd, msg, wParam, lParam);
    return app->popupMessage(msg, wParam, lParam);
}

LRESULT AppUi::popupMessage(UINT msg, WPARAM wParam, LPARAM lParam) {
    switch (msg) {
    case WM_NCCREATE:
        return TRUE;
    case WM_MOUSEACTIVATE:
        return MA_NOACTIVATE;
    case WM_LBUTTONDOWN: {
        const float lx = static_cast<short>(LOWORD(lParam)) / popupScale_;
        const float ly = static_cast<short>(HIWORD(lParam)) / popupScale_;
        popupClick(lx, ly);
        return 0;
    }
    case WM_MOUSEMOVE: {
        const float lx = static_cast<short>(LOWORD(lParam)) / popupScale_;
        const float ly = static_cast<short>(HIWORD(lParam)) / popupScale_;
        popupMouseMove(lx, ly);
        if (popup_) {
            TRACKMOUSEEVENT tme{sizeof(tme), TME_LEAVE, popup_, 0};
            TrackMouseEvent(&tme);
        }
        return 0;
    }
    case WM_MOUSELEAVE:
        if (popupHoverKey_ != -1) {
            popupHoverKey_ = -1;
            if (popupVisible_) renderPopup();
        }
        return 0;
    case WM_PAINT: {
        PAINTSTRUCT ps{};
        BeginPaint(popup_, &ps);
        EndPaint(popup_, &ps);
        return 0;
    }
    case WM_ERASEBKGND:
        return 1;
    case WM_DESTROY:
        popup_ = nullptr;
        return 0;
    default:
        return DefWindowProcW(popup_, msg, wParam, lParam);
    }
}

void AppUi::renderPopup() {
    if (!popup_) return;
    const Snapshot snap = engine_.snapshot();
    const bool connected = snap.link == LinkState::Connected;
    const float cardH = popupCardHeight(connected);
    const float winW = kPopupWidth;
    const float winH = kCardY + cardH + 12.0f;

    const int pixW = std::max(1, static_cast<int>(std::lround(winW * popupScale_)));
    const int pixH = std::max(1, static_cast<int>(std::lround(winH * popupScale_)));

    Gdiplus::Bitmap bitmap(pixW, pixH, PixelFormat32bppPARGB);
    {
        Graphics g(&bitmap);
        g.SetSmoothingMode(Gdiplus::SmoothingModeAntiAlias);
        g.SetPixelOffsetMode(Gdiplus::PixelOffsetModeHighQuality);
        g.SetTextRenderingHint(Gdiplus::TextRenderingHintAntiAliasGridFit);
        g.SetCompositingQuality(Gdiplus::CompositingQualityHighQuality);
        g.Clear(Color(0, 0, 0, 0));
        g.ScaleTransform(popupScale_, popupScale_);
        popupHits_.clear();
        drawPopup(g, snap);
    }

    HBITMAP hBitmap = nullptr;
    if (bitmap.GetHBITMAP(Color(0, 0, 0, 0), &hBitmap) != Gdiplus::Ok || !hBitmap) return;

    HWND tray = FindWindowW(L"Shell_TrayWnd", nullptr);
    HMONITOR monitor = tray ? MonitorFromWindow(tray, MONITOR_DEFAULTTOPRIMARY)
                            : MonitorFromPoint(POINT{0, 0}, MONITOR_DEFAULTTOPRIMARY);
    MONITORINFO mi{sizeof(mi)};
    GetMonitorInfoW(monitor, &mi);
    const RECT& work = mi.rcWork;
    const int margin = static_cast<int>(std::lround(14.0f * popupScale_));
    const int x = work.right - pixW - margin;
    const int y = work.bottom - pixH - margin;

    HDC screen = GetDC(nullptr);
    HDC memory = CreateCompatibleDC(screen);
    HGDIOBJ old = SelectObject(memory, hBitmap);
    POINT dst{x, y};
    SIZE size{pixW, pixH};
    POINT src{0, 0};
    BLENDFUNCTION blend{AC_SRC_OVER, 0, 255, AC_SRC_ALPHA};
    UpdateLayeredWindow(popup_, screen, &dst, &size, memory, &src, 0, &blend, ULW_ALPHA);
    SelectObject(memory, old);
    DeleteDC(memory);
    ReleaseDC(nullptr, screen);
    DeleteObject(hBitmap);
}

void AppUi::drawPopup(Graphics& g, const Snapshot& snap) {
    const bool connected = snap.link == LinkState::Connected;
    const float cardH = popupCardHeight(connected);
    popupCardX_ = kCardX;
    popupCardY_ = kCardY;
    popupCardW_ = kCardW;
    popupCardH_ = cardH;

    fillRound(g, RectF(kCardX - 1.0f, kCardY + 4.0f, kCardW + 2.0f, cardH), 34.0f, Color(18, 0, 0, 0));
    fillRound(g, RectF(kCardX, kCardY + 2.0f, kCardW, cardH), 32.0f, Color(14, 0, 0, 0));
    fillRound(g, RectF(kCardX, kCardY, kCardW, cardH), 32.0f, kPopupSurface);

    auto hovered = [&](PopupHitType type, int id) {
        return popupHoverKey_ == popupKey(static_cast<int>(type), id);
    };
    auto addPopupHit = [&](PopupHitType type, int id, float x, float y, float w, float h, bool enabled) {
        PopupHitRegion hit;
        hit.type = type;
        hit.id = id;
        hit.x = x;
        hit.y = y;
        hit.w = w;
        hit.h = h;
        hit.enabled = enabled;
        popupHits_.push_back(hit);
    };

    // Header
    textIn(g, L"SOUNDPEATS C30", RectF(kContentX, kTop, kContentW - 74.0f, 44.0f), 23.0f, kInk, true);
    const RectF doneRect(kContentRight - 64.0f, kTop, 64.0f, 44.0f);
    const bool doneHover = hovered(PopupHitType::Done, 0);
    fillRound(g, doneRect, 22.0f, doneHover ? Color(255, 0xF5, 0xF6, 0xFA) : kPopupTile);
    textIn(g, L"Done", doneRect, 15.0f, kAccent, true, StringAlignmentCenter);
    addPopupHit(PopupHitType::Done, 0, doneRect.X, doneRect.Y, doneRect.Width, doneRect.Height, true);

    const wchar_t* connection = connected ? L"Connected"
                                          : (snap.link == LinkState::Connecting ? L"Connecting\u2026" : L"Disconnected");
    textAt(g, connection, kContentX, kTop + 44.0f, 14.0f, kMuted);

    // Artwork and battery rings
    const c30::State& st = snap.state;
    const float unit = kContentW / 3.55f;
    const float widths[3] = {unit, unit, unit * 1.55f};
    Gdiplus::Bitmap* images[3] = {imageLeft_.get(), imageRight_.get(), imageCase_.get()};
    const int values[3] = {st.batteryLeft, st.batteryRight, st.batteryCase};
    const wchar_t* labels[3] = {L"Left", L"Right", L"Case"};
    float cellX = kContentX;
    for (int i = 0; i < 3; ++i) {
        const RectF artBox(cellX, kArtTop, widths[i], kArtHeight);
        drawImageFitPopup(g, images[i], artBox);
        const float cx = cellX + widths[i] * 0.5f;
        const float cy = kGaugeTop + 14.0f;
        drawBatteryRing(g, cx, cy, 12.0f, values[i], connected, 3.0f);
        const std::wstring value = connected && values[i] >= 0 ? std::to_wstring(values[i]) + L"%" : L"\u2014";
        textIn(g, value, RectF(cx - 30.0f, kGaugeTop + 29.0f, 60.0f, 18.0f), 13.0f, kMuted, false,
               StringAlignmentCenter);
        textIn(g, labels[i], RectF(cx - widths[i] * 0.5f, kGaugeTop + 48.0f, widths[i], 18.0f), 13.0f, kMuted, false,
               StringAlignmentCenter);
        cellX += widths[i];
    }

    // Noise mode tiles
    struct ModeDef {
        int mode;
        const wchar_t* label;
    };
    static const ModeDef kModes[3] = {{0, L"Off"}, {2, L"Ambient"}, {1, L"ANC"}};
    const float itemW = (kContentW - 18.0f) / 3.0f;
    for (int i = 0; i < 3; ++i) {
        const RectF tile(kContentX + 3.0f + i * (itemW + 6.0f), kModesTop, itemW, kModesHeight);
        const bool selected = connected && st.ancMode == kModes[i].mode;
        const bool hover = connected && hovered(PopupHitType::Mode, kModes[i].mode);
        Color fill = kPopupTile;
        if (selected) fill = hover ? kAccentHover : kAccent;
        else if (hover) fill = Color(255, 0xF7, 0xF8, 0xFB);
        if (!connected) fill = alpha(fill, 128);
        fillRound(g, tile, 20.0f, fill);
        const Color ink = !connected ? alpha(selected ? kOnAccent : kInk, 100) : (selected ? kOnAccent : kInk);
        drawModeGlyph(g, kModes[i].mode, tile.X + tile.Width * 0.5f, tile.Y + 22.0f, 26.0f, ink);
        textIn(g, kModes[i].label, RectF(tile.X, tile.Y + 40.0f, tile.Width, 20.0f), 12.0f, ink, true,
               StringAlignmentCenter);
        addPopupHit(PopupHitType::Mode, kModes[i].mode, tile.X, tile.Y, tile.Width, tile.Height, connected);
    }

    if (!connected) {
        const RectF reconnect(kContentX, kReconnectTop, kContentW, kReconnectHeight);
        const bool hover = hovered(PopupHitType::Reconnect, 0);
        fillRound(g, reconnect, 22.0f, hover ? Color(255, 0xF5, 0xF7, 0xFB) : kPopupTile);
        textIn(g, L"Reconnect", reconnect, 15.0f, kAccent, true, StringAlignmentCenter);
        addPopupHit(PopupHitType::Reconnect, 0, reconnect.X, reconnect.Y, reconnect.Width, reconnect.Height, true);
    }
}

void AppUi::popupMouseMove(float lx, float ly) {
    int key = -1;
    for (auto it = popupHits_.rbegin(); it != popupHits_.rend(); ++it) {
        if (lx >= it->x && lx <= it->x + it->w && ly >= it->y && ly <= it->y + it->h) {
            if (it->enabled) key = popupKey(static_cast<int>(it->type), it->id);
            break;
        }
    }
    if (key != popupHoverKey_) {
        popupHoverKey_ = key;
        renderPopup();
    }
}

void AppUi::popupClick(float lx, float ly) {
    for (auto it = popupHits_.rbegin(); it != popupHits_.rend(); ++it) {
        if (lx < it->x || lx > it->x + it->w || ly < it->y || ly > it->y + it->h) continue;
        if (!it->enabled) return;
        switch (it->type) {
        case PopupHitType::Done:
            hidePopup();
            return;
        case PopupHitType::Mode:
            handleMode(it->id);
            renderPopup();
            return;
        case PopupHitType::Reconnect:
            engine_.reconnect();
            hidePopup();
            return;
        default:
            return;
        }
    }
}
