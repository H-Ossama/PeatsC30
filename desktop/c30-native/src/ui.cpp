#include "ui.h"

#include <windows.h>
#include <dwmapi.h>
#include <objbase.h>
#include <shellapi.h>

#include <gdiplus.h>

#include <algorithm>
#include <cmath>
#include <cstring>
#include <cwchar>

#include "resource.h"
#include "theme.h"

const wchar_t kMainWindowClass[] = L"PeatsC30MainWindow";
const wchar_t kPopupWindowClass[] = L"PeatsC30PopupWindow";

namespace {

AppUi* appFrom(HWND hwnd) {
    return reinterpret_cast<AppUi*>(GetWindowLongPtrW(hwnd, GWLP_USERDATA));
}

std::wstring batteryTip(const Snapshot& snap) {
    if (snap.link != LinkState::Connected) return snap.status.empty() ? L"Waiting for the earbuds" : snap.status;
    std::wstring tip = L"Connected";
    auto add = [&](const wchar_t* name, int value) {
        if (value < 0) return;
        tip += L" \u00B7 ";
        tip += name;
        tip += L" ";
        tip += std::to_wstring(value);
        tip += L"%";
    };
    add(L"L", snap.state.batteryLeft);
    add(L"R", snap.state.batteryRight);
    add(L"Case", snap.state.batteryCase);
    return tip;
}

} // namespace

AppUi::AppUi(Engine& engine, Settings& settings) : engine_(engine), settings_(settings) {}

AppUi::~AppUi() = default;

bool AppUi::create(HINSTANCE instance) {
    instance_ = instance;
    taskbarCreatedMsg_ = RegisterWindowMessageW(L"TaskbarCreated");
    loadAssets();
    if (!registerClasses()) return false;

    dpi_ = GetDpiForSystem();
    if (dpi_ == 0) dpi_ = 96;
    scale_ = static_cast<float>(dpi_) / 96.0f;
    const int w = static_cast<int>(std::lround(kWinW * scale_));
    const int h = static_cast<int>(std::lround(kWinH * scale_));

    RECT work{};
    SystemParametersInfoW(SPI_GETWORKAREA, 0, &work, 0);
    const int x = work.left + ((work.right - work.left) - w) / 2;
    const int y = work.top + ((work.bottom - work.top) - h) / 2;

    main_ = CreateWindowExW(WS_EX_APPWINDOW, kMainWindowClass, L"SOUNDPEATS C30",
                            WS_POPUP | WS_MINIMIZEBOX | WS_SYSMENU, x, y, w, h, nullptr, nullptr, instance_,
                            this);
    if (!main_) return false;

    // Rounded corners on Windows 11; ignored elsewhere.
    const DWORD corner = 2;
    DwmSetWindowAttribute(main_, 33 /* DWMWA_WINDOW_CORNER_PREFERENCE */, &corner, sizeof(corner));

    registerHotkeys();
    addTray();
    refreshMain();
    return true;
}

void AppUi::registerHotkeys() {
    if (!main_) return;
    unregisterHotkeys();
    hotkeyOpenOk_ = false;
    hotkeyPopupOk_ = false;
    if (settings_.hotkeyOpen.valid()) {
        hotkeyOpenOk_ = RegisterHotKey(main_, kHotkeyOpenId, settings_.hotkeyOpen.mods | MOD_NOREPEAT,
                                       settings_.hotkeyOpen.vk) != FALSE;
    }
    if (settings_.hotkeyPopup.valid()) {
        hotkeyPopupOk_ = RegisterHotKey(main_, kHotkeyPopupId, settings_.hotkeyPopup.mods | MOD_NOREPEAT,
                                        settings_.hotkeyPopup.vk) != FALSE;
    }
}

void AppUi::unregisterHotkeys() {
    if (!main_) return;
    UnregisterHotKey(main_, kHotkeyOpenId);
    UnregisterHotKey(main_, kHotkeyPopupId);
}

void AppUi::handleHotkeyCaptureKey(WPARAM vk) {
    if (captureHotkey_ == 0) return;
    const UINT key = static_cast<UINT>(vk);
    if (key == VK_ESCAPE) {
        captureHotkey_ = 0;
        hotkeyCaptureWarn_ = false;
        registerHotkeys();
        refreshMain();
        return;
    }
    // Wait for a non-modifier key; the modifier state is read when that key arrives.
    if (key == VK_CONTROL || key == VK_LCONTROL || key == VK_RCONTROL || key == VK_SHIFT ||
        key == VK_LSHIFT || key == VK_RSHIFT || key == VK_MENU || key == VK_LMENU || key == VK_RMENU ||
        key == VK_LWIN || key == VK_RWIN || key == VK_CAPITAL) {
        return;
    }
    if (key == VK_BACK) {
        finishHotkeyCapture(0);
        return;
    }
    UINT mods = 0;
    if (GetKeyState(VK_CONTROL) & 0x8000) mods |= MOD_CONTROL;
    if (GetKeyState(VK_MENU) & 0x8000) mods |= MOD_ALT;
    if (GetKeyState(VK_SHIFT) & 0x8000) mods |= MOD_SHIFT;
    if ((GetKeyState(VK_LWIN) & 0x8000) || (GetKeyState(VK_RWIN) & 0x8000)) mods |= MOD_WIN;
    if (!isSupportedHotkeyKey(key) || (mods == 0 && !(key >= VK_F1 && key <= VK_F24))) {
        hotkeyCaptureWarn_ = true;
        refreshMain();
        return;
    }
    finishHotkeyCapture(key);
}

void AppUi::finishHotkeyCapture(UINT vk) {
    if (captureHotkey_ == 0) return;
    hotkeyCaptureWarn_ = false;
    Hotkey value;
    if (vk != 0) {
        UINT mods = 0;
        if (GetKeyState(VK_CONTROL) & 0x8000) mods |= MOD_CONTROL;
        if (GetKeyState(VK_MENU) & 0x8000) mods |= MOD_ALT;
        if (GetKeyState(VK_SHIFT) & 0x8000) mods |= MOD_SHIFT;
        if ((GetKeyState(VK_LWIN) & 0x8000) || (GetKeyState(VK_RWIN) & 0x8000)) mods |= MOD_WIN;
        value = Hotkey{mods, vk};
    }
    if (captureHotkey_ == 1) settings_.hotkeyOpen = value;
    else settings_.hotkeyPopup = value;
    settings_.save();
    captureHotkey_ = 0;
    registerHotkeys();
    refreshMain();
}

bool AppUi::registerClasses() {
    WNDCLASSEXW wc{};
    wc.cbSize = sizeof(wc);
    wc.style = CS_DROPSHADOW | CS_DBLCLKS;
    wc.lpfnWndProc = &AppUi::mainProcStatic;
    wc.hInstance = instance_;
    wc.hIcon = iconBig_ ? iconBig_ : LoadIconW(nullptr, IDI_APPLICATION);
    wc.hIconSm = iconSmall_ ? iconSmall_ : wc.hIcon;
    wc.hCursor = LoadCursorW(nullptr, IDC_ARROW);
    wc.lpszClassName = kMainWindowClass;
    if (!RegisterClassExW(&wc)) return false;

    WNDCLASSEXW popup{};
    popup.cbSize = sizeof(popup);
    popup.style = CS_DBLCLKS;
    popup.lpfnWndProc = &AppUi::popupProcStatic;
    popup.hInstance = instance_;
    popup.hCursor = LoadCursorW(nullptr, IDC_ARROW);
    popup.lpszClassName = kPopupWindowClass;
    if (!RegisterClassExW(&popup)) return false;
    return true;
}

bool AppUi::loadAssets() {
    if (iconBig_) DestroyIcon(iconBig_);
    if (iconSmall_) DestroyIcon(iconSmall_);
    iconSmall_ = nullptr;
    iconBig_ = nullptr;
    iconSmall_ = static_cast<HICON>(LoadImageW(instance_, MAKEINTRESOURCEW(IDI_APP), IMAGE_ICON,
                                               GetSystemMetrics(SM_CXSMICON), GetSystemMetrics(SM_CYSMICON),
                                               LR_DEFAULTCOLOR));
    iconBig_ = static_cast<HICON>(LoadImageW(instance_, MAKEINTRESOURCEW(IDI_APP), IMAGE_ICON,
                                             GetSystemMetrics(SM_CXICON), GetSystemMetrics(SM_CYICON),
                                             LR_DEFAULTCOLOR));

    auto loadPng = [this](int resourceId) -> std::unique_ptr<Gdiplus::Bitmap> {
        HRSRC resource = FindResourceW(instance_, MAKEINTRESOURCEW(resourceId), RT_RCDATA);
        if (!resource) return nullptr;
        const DWORD size = SizeofResource(instance_, resource);
        const void* data = LockResource(LoadResource(instance_, resource));
        if (!data || size == 0) return nullptr;
        HGLOBAL memory = GlobalAlloc(GMEM_MOVEABLE, size);
        if (!memory) return nullptr;
        void* target = GlobalLock(memory);
        std::memcpy(target, data, size);
        GlobalUnlock(memory);
        IStream* stream = nullptr;
        if (FAILED(CreateStreamOnHGlobal(memory, TRUE, &stream)) || !stream) {
            GlobalFree(memory);
            return nullptr;
        }
        auto bitmap = std::make_unique<Gdiplus::Bitmap>(stream, FALSE);
        stream->Release();
        if (bitmap->GetLastStatus() != Gdiplus::Ok) return nullptr;
        return bitmap;
    };

    imageLeft_ = loadPng(IDR_LEFT);
    imageRight_ = loadPng(IDR_RIGHT);
    imageCase_ = loadPng(IDR_CASE);
    imageLogo_ = loadPng(IDR_LOGO);
    return imageLeft_ && imageRight_ && imageCase_;
}

void AppUi::shutdown() {
    exiting_ = true;
    unregisterHotkeys();
    if (main_) {
        KillTimer(main_, kTimerNotice);
        KillTimer(main_, kTimerReset);
    }
    hidePopup();
    removeTray();
    if (popup_) {
        DestroyWindow(popup_);
        popup_ = nullptr;
    }
    if (main_) {
        DestroyWindow(main_);
        main_ = nullptr;
    }
    imageLeft_.reset();
    imageRight_.reset();
    imageCase_.reset();
    imageLogo_.reset();
    if (iconSmall_) {
        DestroyIcon(iconSmall_);
        iconSmall_ = nullptr;
    }
    if (iconBig_) {
        DestroyIcon(iconBig_);
        iconBig_ = nullptr;
    }
}

// ---- Tray -----------------------------------------------------------------

void AppUi::addTray() {
    if (!main_ || trayAdded_) return;
    tray_ = {};
    tray_.cbSize = sizeof(tray_);
    tray_.hWnd = main_;
    tray_.uID = 1;
    tray_.uFlags = NIF_MESSAGE | NIF_ICON | NIF_TIP | NIF_SHOWTIP;
    tray_.uCallbackMessage = kMsgTray;
    tray_.hIcon = iconSmall_ ? iconSmall_ : LoadIconW(nullptr, IDI_APPLICATION);
    wcscpy_s(tray_.szTip, L"SOUNDPEATS C30");
    Shell_NotifyIconW(NIM_ADD, &tray_);
    tray_.uVersion = NOTIFYICON_VERSION_4;
    Shell_NotifyIconW(NIM_SETVERSION, &tray_);
    trayAdded_ = true;
    updateTrayTip();
}

void AppUi::removeTray() {
    if (!trayAdded_ || !tray_.hWnd) return;
    Shell_NotifyIconW(NIM_DELETE, &tray_);
    trayAdded_ = false;
}

void AppUi::updateTrayTip() {
    if (!trayAdded_) return;
    std::wstring tip = L"SOUNDPEATS C30 \u2014 " + batteryTip(engine_.snapshot());
    if (tip == lastTrayTip_) return;
    lastTrayTip_ = tip;
    wcsncpy_s(tray_.szTip, tip.c_str(), _TRUNCATE);
    tray_.uFlags = NIF_TIP | NIF_SHOWTIP;
    Shell_NotifyIconW(NIM_MODIFY, &tray_);
}

void AppUi::showTrayMenu() {
    HMENU menu = CreatePopupMenu();
    if (!menu) return;
    const std::wstring openItem =
        L"Open C30 controls" + (settings_.hotkeyOpen.valid() ? L"\t" + formatHotkey(settings_.hotkeyOpen) : L"");
    const std::wstring popupItem =
        L"Show connection popup" + (settings_.hotkeyPopup.valid() ? L"\t" + formatHotkey(settings_.hotkeyPopup) : L"");
    AppendMenuW(menu, MF_STRING, 1, openItem.c_str());
    AppendMenuW(menu, MF_STRING, 2, popupItem.c_str());
    AppendMenuW(menu, MF_SEPARATOR, 0, nullptr);
    AppendMenuW(menu, MF_STRING | (settings_.autoPopup ? MF_CHECKED : 0), 3, L"Show popup on connect");
    AppendMenuW(menu, MF_STRING | (isAutoStartEnabled() ? MF_CHECKED : 0), 4, L"Start with Windows");
    AppendMenuW(menu, MF_SEPARATOR, 0, nullptr);
    AppendMenuW(menu, MF_STRING, 5, L"Exit");
    SetForegroundWindow(main_);
    POINT pt{};
    GetCursorPos(&pt);
    const int command = TrackPopupMenuEx(menu, TPM_RIGHTBUTTON | TPM_RETURNCMD | TPM_NONOTIFY, pt.x, pt.y, main_, nullptr);
    DestroyMenu(menu);
    if (main_) PostMessageW(main_, WM_NULL, 0, 0);
    if (command) handleTrayCommand(command);
}

void AppUi::handleTrayCommand(int command) {
    switch (command) {
    case 1: showMain(); break;
    case 2: showPopup(true); break;
    case 3:
        settings_.autoPopup = !settings_.autoPopup;
        settings_.save();
        refreshMain();
        break;
    case 4:
        setAutoStart(!isAutoStartEnabled());
        refreshMain();
        break;
    case 5: requestExit(); break;
    default: break;
    }
}

// ---- Window state ---------------------------------------------------------

void AppUi::showMain() {
    if (!main_ || exiting_) return;
    hidePopup();
    refreshMain();
    ShowWindow(main_, SW_SHOWNORMAL);
    SetForegroundWindow(main_);
    InvalidateRect(main_, nullptr, FALSE);
}

void AppUi::hideMain() {
    if (main_) ShowWindow(main_, SW_HIDE);
}

void AppUi::refreshMain() {
    if (main_ && !exiting_) InvalidateRect(main_, nullptr, FALSE);
}

void AppUi::onEngineState() {
    updateTrayTip();
    refreshMain();
    if (popupVisible_) renderPopup();
}

void AppUi::onEngineConnected() {
    if (!settings_.autoPopup || exiting_) return;
    if (main_ && IsWindowVisible(main_)) return;
    showPopup(false);
}

void AppUi::requestExit() {
    if (exiting_) return;
    exiting_ = true;
    if (main_) DestroyWindow(main_);
}

bool AppUi::canSend() const {
    return engine_.snapshot().link == LinkState::Connected;
}

void AppUi::showNotice(const std::wstring& text, UINT milliseconds) {
    gestureNotice_ = text;
    if (main_) {
        SetTimer(main_, kTimerNotice, milliseconds, nullptr);
        InvalidateRect(main_, nullptr, FALSE);
    }
}

// ---- Messages -------------------------------------------------------------

LRESULT CALLBACK AppUi::mainProcStatic(HWND hwnd, UINT msg, WPARAM wParam, LPARAM lParam) {
    if (msg == WM_NCCREATE) {
        auto* cs = reinterpret_cast<CREATESTRUCTW*>(lParam);
        SetWindowLongPtrW(hwnd, GWLP_USERDATA, reinterpret_cast<LONG_PTR>(cs->lpCreateParams));
        return DefWindowProcW(hwnd, msg, wParam, lParam);
    }
    AppUi* app = appFrom(hwnd);
    if (!app) return DefWindowProcW(hwnd, msg, wParam, lParam);
    return app->mainMessage(msg, wParam, lParam);
}

LRESULT AppUi::mainMessage(UINT msg, WPARAM wParam, LPARAM lParam) {
    if (taskbarCreatedMsg_ != 0 && msg == taskbarCreatedMsg_) {
        trayAdded_ = false;
        addTray();
        refreshMain();
        return 0;
    }
    switch (msg) {
    case WM_NCCREATE:
        return TRUE;
    case WM_NCHITTEST: {
        if (menuGesture_ != 0) return DefWindowProcW(main_, msg, wParam, lParam);
        POINT pt{static_cast<short>(LOWORD(lParam)), static_cast<short>(HIWORD(lParam))};
        ScreenToClient(main_, &pt);
        const float lx = pt.x / scale_;
        const float ly = pt.y / scale_;
        if (ly < 56.0f && lx < kWinW - 92.0f) return HTCAPTION;
        return HTCLIENT;
    }
    case WM_PAINT: {
        PAINTSTRUCT ps{};
        HDC dc = BeginPaint(main_, &ps);
        RECT rc{};
        GetClientRect(main_, &rc);
        paintMain(dc, rc);
        EndPaint(main_, &ps);
        return 0;
    }
    case WM_ERASEBKGND:
        return 1;
    case WM_SIZE:
        InvalidateRect(main_, nullptr, FALSE);
        return 0;
    case WM_DPICHANGED: {
        dpi_ = HIWORD(wParam);
        scale_ = static_cast<float>(dpi_) / 96.0f;
        const RECT* suggested = reinterpret_cast<RECT*>(lParam);
        const int w = static_cast<int>(std::lround(kWinW * scale_));
        const int h = static_cast<int>(std::lround(kWinH * scale_));
        SetWindowPos(main_, nullptr, suggested->left, suggested->top, w, h, SWP_NOZORDER | SWP_NOACTIVATE);
        InvalidateRect(main_, nullptr, FALSE);
        return 0;
    }
    case WM_MOUSEMOVE: {
        const float lx = static_cast<short>(LOWORD(lParam)) / scale_;
        const float ly = static_cast<short>(HIWORD(lParam)) / scale_;
        mouseMove(lx, ly);
        return 0;
    }
    case WM_MOUSELEAVE:
        mouseTracking_ = false;
        if (hoverKey_ != 0) {
            hoverKey_ = 0;
            InvalidateRect(main_, nullptr, FALSE);
        }
        return 0;
    case WM_LBUTTONDOWN: {
        SetFocus(main_);
        const float lx = static_cast<short>(LOWORD(lParam)) / scale_;
        const float ly = static_cast<short>(HIWORD(lParam)) / scale_;
        mouseDown(lx, ly);
        return 0;
    }
    case WM_LBUTTONUP: {
        const float lx = static_cast<short>(LOWORD(lParam)) / scale_;
        const float ly = static_cast<short>(HIWORD(lParam)) / scale_;
        mouseUp(lx, ly);
        return 0;
    }
    case WM_CAPTURECHANGED:
        if (dragKind_ != DragKind::None) endSliderDrag();
        return 0;
    case WM_MOUSEWHEEL:
        mouseWheel(GET_WHEEL_DELTA_WPARAM(wParam));
        return 0;
    case WM_KEYDOWN:
        if (captureHotkey_ != 0) {
            handleHotkeyCaptureKey(wParam);
            return 0;
        }
        if (wParam == VK_ESCAPE) {
            if (menuGesture_ != 0) {
                menuGesture_ = 0;
                refreshMain();
            } else if (popupVisible_) {
                hidePopup();
            } else {
                hideMain();
            }
            return 0;
        }
        break;
    case WM_SYSKEYDOWN:
        if (captureHotkey_ != 0) {
            handleHotkeyCaptureKey(wParam);
            return 0;
        }
        break;
    case WM_SYSCHAR:
        if (captureHotkey_ != 0) return 0;
        break;
    case WM_HOTKEY:
        if (wParam == kHotkeyOpenId) {
            showMain();
        } else if (wParam == kHotkeyPopupId) {
            showPopup(true);
        }
        return 0;
    case WM_TIMER:
        if (wParam == kTimerNotice) {
            KillTimer(main_, kTimerNotice);
            gestureNotice_.clear();
            refreshMain();
            return 0;
        }
        if (wParam == kTimerReset) {
            KillTimer(main_, kTimerReset);
            resetArmed_ = false;
            refreshMain();
            return 0;
        }
        break;
    case WM_ACTIVATE:
        if (LOWORD(wParam) == WA_INACTIVE) {
            if (menuGesture_ != 0) {
                menuGesture_ = 0;
                refreshMain();
            }
            if (captureHotkey_ != 0) {
                captureHotkey_ = 0;
                hotkeyCaptureWarn_ = false;
                registerHotkeys();
                refreshMain();
            }
        }
        return 0;
    case WM_CLOSE:
        hideMain();
        return 0;
    case WM_ENDSESSION:
        if (wParam) requestExit();
        return 0;
    case WM_DESTROY:
        removeTray();
        main_ = nullptr;
        PostQuitMessage(0);
        return 0;
    case Engine::kMsgState:
        onEngineState();
        return 0;
    case Engine::kMsgConnected:
        onEngineConnected();
        return 0;
    case kMsgShowMain:
        showMain();
        return 0;
    case kMsgExit:
        requestExit();
        return 0;
    case kMsgTray: {
        const UINT event = LOWORD(lParam);
        if (event == NIN_SELECT || event == NIN_KEYSELECT || event == WM_LBUTTONUP || event == WM_LBUTTONDBLCLK) {
            showMain();
        } else if (event == WM_CONTEXTMENU || event == WM_RBUTTONUP) {
            showTrayMenu();
        }
        return 0;
    }
    default:
        break;
    }
    return DefWindowProcW(main_, msg, wParam, lParam);
}

// ---- Hit testing and mouse handling ---------------------------------------

void AppUi::addHit(HitType type, int id, int aux, float x, float y, float w, float h, bool enabled,
                   float trackX, float trackW, int minValue, int maxValue) {
    HitRegion hit;
    hit.type = type;
    hit.id = id;
    hit.aux = aux;
    hit.x = x;
    hit.y = y - hitOffsetY_;
    hit.w = w;
    hit.h = h;
    hit.enabled = enabled;
    hit.trackX = trackX;
    hit.trackW = trackW;
    hit.minValue = minValue;
    hit.maxValue = maxValue;
    hits_.push_back(hit);
}

const AppUi::HitRegion* AppUi::hitAt(float x, float y) const {
    for (auto it = hits_.rbegin(); it != hits_.rend(); ++it) {
        if (x >= it->x && x <= it->x + it->w && y >= it->y && y <= it->y + it->h) return &*it;
    }
    return nullptr;
}

long long AppUi::hitKey(const HitRegion& hit) {
    return (static_cast<long long>(hit.type) << 40) | (static_cast<long long>(hit.id & 0xFFFFF) << 20) |
           static_cast<long long>(hit.aux & 0xFFFFF);
}

void AppUi::updateHover(float lx, float ly) {
    const HitRegion* hit = hitAt(lx, ly);
    const long long key = (hit && hit->enabled) ? hitKey(*hit) : 0;
    if (key != hoverKey_) {
        hoverKey_ = key;
        refreshMain();
    }
    if (!mouseTracking_ && main_) {
        TRACKMOUSEEVENT tme{sizeof(tme), TME_LEAVE, main_, 0};
        TrackMouseEvent(&tme);
        mouseTracking_ = true;
    }
}

void AppUi::mouseMove(float lx, float ly) {
    if (dragKind_ != DragKind::None) {
        updateSliderDrag(lx, ly);
        return;
    }
    updateHover(lx, ly);
}

void AppUi::mouseDown(float lx, float ly) {
    if (dragKind_ != DragKind::None) return;

    if (menuGesture_ != 0) {
        const HitRegion* hit = hitAt(lx, ly);
        if (hit && hit->type == HitType::GestureMenuItem && hit->enabled) {
            engine_.sendCustomKey(hit->id, hit->aux);
        }
        menuGesture_ = 0;
        refreshMain();
        return;
    }

    if (captureHotkey_ != 0) {
        const HitRegion* hotkeyHit = hitAt(lx, ly);
        const bool onShortcut = hotkeyHit && (hotkeyHit->type == HitType::HotkeyOpen || hotkeyHit->type == HitType::HotkeyPopup) &&
                                hotkeyHit->enabled;
        if (!onShortcut) {
            captureHotkey_ = 0;
            hotkeyCaptureWarn_ = false;
            registerHotkeys();
            refreshMain();
            return;
        }
    }

    const HitRegion* hit = hitAt(lx, ly);
    if (!hit || !hit->enabled) return;

    switch (hit->type) {
    case HitType::Tab:
        if (tab_ != hit->id) {
            tab_ = hit->id;
            scrollY_ = 0;
            hoverKey_ = 0;
        }
        refreshMain();
        break;
    case HitType::Minimize:
        ShowWindow(main_, SW_MINIMIZE);
        break;
    case HitType::Close:
        hideMain();
        break;
    case HitType::ShowPopup:
        showPopup(true);
        break;
    case HitType::Reconnect:
        engine_.reconnect();
        showNotice(L"Reconnecting\u2026", 2500);
        break;
    case HitType::BluetoothSettings:
        if (reinterpret_cast<INT_PTR>(ShellExecuteW(nullptr, L"open", L"ms-settings:bluetooth", nullptr, nullptr,
                                                    SW_SHOWNORMAL)) <= 32) {
            ShellExecuteW(nullptr, L"open", L"control.exe", L"bthprops.cpl", nullptr, SW_SHOWNORMAL);
        }
        break;
    case HitType::Mode:
        handleMode(hit->id);
        break;
    case HitType::Scene:
        handleScene(hit->id);
        break;
    case HitType::Toggle:
        handleToggle(hit->id);
        break;
    case HitType::Preset:
        applyPreset(hit->id);
        break;
    case HitType::ApplyCustom:
        applyCustomCurve();
        break;
    case HitType::SliderEq:
    case HitType::SliderPrompt:
        beginSliderDrag(*hit, lx, ly);
        break;
    case HitType::ResetGestures:
        if (canSend()) {
            if (resetArmed_) {
                engine_.resetCustomKeys();
                resetArmed_ = false;
                if (main_) KillTimer(main_, kTimerReset);
                showNotice(L"Gesture controls reset to defaults.", 2500);
            } else {
                resetArmed_ = true;
                if (main_) SetTimer(main_, kTimerReset, 3000, nullptr);
                refreshMain();
            }
        }
        break;
    case HitType::FindLeft: {
        if (canSend()) {
            const int value = engine_.snapshot().state.findLeft == 1 ? 0 : 1;
            engine_.sendSetting(c30::CMD_FIND_LEFT, {static_cast<uint8_t>(value)});
            refreshMain();
        }
        break;
    }
    case HitType::FindRight: {
        if (canSend()) {
            const int value = engine_.snapshot().state.findRight == 1 ? 0 : 1;
            engine_.sendSetting(c30::CMD_FIND_RIGHT, {static_cast<uint8_t>(value)});
            refreshMain();
        }
        break;
    }
    case HitType::GesturePill:
        if (canSend()) {
            menuGesture_ = menuGesture_ == hit->id ? 0 : hit->id;
            refreshMain();
        }
        break;
    case HitType::HotkeyOpen:
        captureHotkey_ = 1;
        hotkeyCaptureWarn_ = false;
        unregisterHotkeys();
        refreshMain();
        break;
    case HitType::HotkeyPopup:
        captureHotkey_ = 2;
        hotkeyCaptureWarn_ = false;
        unregisterHotkeys();
        refreshMain();
        break;
    default:
        break;
    }
}

void AppUi::mouseUp(float lx, float ly) {
    if (dragKind_ != DragKind::None) {
        updateSliderDrag(lx, ly);
        endSliderDrag();
    }
}

void AppUi::mouseWheel(int delta) {
    if (menuGesture_ != 0) menuGesture_ = 0;
    const float step = 56.0f;
    const float next = std::clamp(scrollY_ - (static_cast<float>(delta) / static_cast<float>(WHEEL_DELTA)) * step, 0.0f,
                                  std::max(0.0f, maxScroll_));
    if (next != scrollY_) {
        scrollY_ = next;
        hoverKey_ = 0;
        refreshMain();
    }
}

// ---- Actions --------------------------------------------------------------

void AppUi::handleToggle(int controlId) {
    const Snapshot snap = engine_.snapshot();
    auto flip = [&](int current, c30::CmdId cmd) {
        if (!canSend()) return;
        engine_.sendSetting(cmd, {static_cast<uint8_t>(current == 1 ? 0 : 1)});
        refreshMain();
    };
    switch (controlId) {
    case CTL_TOUCH: flip(snap.state.touchDisabled, c30::CMD_TOUCH_DISABLED); break;
    case CTL_GAME: flip(snap.state.gameMode, c30::CMD_GAME_MODE); break;
    case CTL_MULTIPOINT: flip(snap.state.multipoint, c30::CMD_MULTIPOINT); break;
    case CTL_LDAC: flip(snap.state.ldac, c30::CMD_LDAC); break;
    case CTL_ENV: flip(snap.state.envAdaptive, c30::CMD_ENV_ADAPTIVE); break;
    case CTL_MOVIE: flip(snap.state.movieMode, c30::CMD_MOVIE_MODE); break;
    case CTL_WATER: flip(snap.state.waterDrain, c30::CMD_WATER_DRAIN); break;
    case CTL_AUTO_POPUP:
        settings_.autoPopup = !settings_.autoPopup;
        settings_.save();
        refreshMain();
        break;
    case CTL_AUTOSTART:
        setAutoStart(!isAutoStartEnabled());
        refreshMain();
        break;
    default: break;
    }
}

void AppUi::handleMode(int mode) {
    if (!canSend()) return;
    engine_.sendSetting(c30::CMD_ANC_MODE, {static_cast<uint8_t>(mode)});
    refreshMain();
}

void AppUi::handleScene(int code) {
    if (!canSend()) return;
    engine_.sendSetting(c30::CMD_ANC_LEVEL, {static_cast<uint8_t>(code)});
    refreshMain();
}

void AppUi::applyPreset(int preset) {
    settings_.eqMode = preset;
    settings_.save();
    engine_.applyEq(preset, settings_.customGains);
    eqDirty_ = false;
    if (!canSend()) showNotice(L"EQ saved. It will be sent when the earbuds connect.", 3000);
    refreshMain();
}

void AppUi::applyCustomCurve() {
    settings_.eqMode = c30::kEqCustomMode;
    settings_.save();
    engine_.applyEq(c30::kEqCustomMode, settings_.customGains);
    eqDirty_ = false;
    if (!canSend()) showNotice(L"EQ saved. It will be sent when the earbuds connect.", 3000);
    refreshMain();
}

void AppUi::beginSliderDrag(const HitRegion& hit, float lx, float ly) {
    if (hit.type == HitType::SliderEq) {
        if (hit.id < 0 || hit.id >= c30::kEqBands) return;
        if (settings_.eqMode != c30::kEqCustomMode) {
            settings_.eqMode = c30::kEqCustomMode;
            settings_.save();
        }
        dragKind_ = DragKind::EqBand;
        dragId_ = hit.id;
        dragX_ = hit.x;
        dragY_ = hit.y;
        dragW_ = hit.w;
        dragH_ = hit.h;
        dragMin_ = hit.minValue;
        dragMax_ = hit.maxValue;
        dragValue_ = settings_.customGains[hit.id];
        SetCapture(main_);
        updateSliderDrag(lx, ly);
    } else if (hit.type == HitType::SliderPrompt) {
        const Snapshot snap = engine_.snapshot();
        dragKind_ = DragKind::PromptVolume;
        dragId_ = 0;
        dragX_ = hit.trackX;
        dragY_ = hit.y;
        dragW_ = hit.trackW;
        dragH_ = hit.h;
        dragMin_ = hit.minValue;
        dragMax_ = hit.maxValue;
        dragValue_ = snap.state.promptVolume < 0 ? 48 : snap.state.promptVolume;
        SetCapture(main_);
        updateSliderDrag(lx, ly);
    }
}

void AppUi::updateSliderDrag(float lx, float ly) {
    if (dragKind_ == DragKind::EqBand) {
        const float ratio = dragH_ > 1.0f ? 1.0f - (ly - dragY_) / dragH_ : 0.0f;
        const float clamped = std::clamp(ratio, 0.0f, 1.0f);
        const int value = std::clamp(
            dragMin_ + static_cast<int>(std::lround(clamped * static_cast<float>(dragMax_ - dragMin_))), dragMin_,
            dragMax_);
        if (value != dragValue_ || settings_.customGains[dragId_] != value) {
            dragValue_ = value;
            settings_.customGains[dragId_] = value;
            eqDirty_ = true;
            refreshMain();
        }
    } else if (dragKind_ == DragKind::PromptVolume) {
        const float ratio = dragW_ > 1.0f ? (lx - dragX_) / dragW_ : 0.0f;
        const float clamped = std::clamp(ratio, 0.0f, 1.0f);
        const int value = std::clamp(
            dragMin_ + static_cast<int>(std::lround(clamped * static_cast<float>(dragMax_ - dragMin_))), dragMin_,
            dragMax_);
        if (value != dragValue_) {
            dragValue_ = value;
            refreshMain();
        }
    }
}

void AppUi::endSliderDrag() {
    const DragKind kind = dragKind_;
    const int value = dragValue_;
    dragKind_ = DragKind::None;
    dragId_ = 0;
    if (main_ && GetCapture() == main_) ReleaseCapture();
    if (kind == DragKind::EqBand) {
        applyCustomCurve();
    } else if (kind == DragKind::PromptVolume) {
        if (canSend()) {
            engine_.sendSetting(c30::CMD_PROMPT_VOLUME, {static_cast<uint8_t>(std::clamp(value, 0, 100))});
        }
        refreshMain();
    }
}
