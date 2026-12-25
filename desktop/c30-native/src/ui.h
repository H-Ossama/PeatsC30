#pragma once

#include <windows.h>
#include <shellapi.h>

#include <array>
#include <memory>
#include <string>
#include <vector>

#include "engine.h"
#include "settings.h"

namespace Gdiplus {
class Bitmap;
class Graphics;
}

extern const wchar_t kMainWindowClass[];
extern const wchar_t kPopupWindowClass[];
constexpr UINT kMsgShowMain = WM_APP + 3; // another instance asks the first one to show its window
constexpr UINT kMsgExit = WM_APP + 4; // installer requests a graceful shutdown
constexpr UINT kMsgTray = WM_APP + 10;
constexpr UINT kTimerNotice = 1;
constexpr UINT kTimerReset = 2;
constexpr int kHotkeyOpenId = 1;
constexpr int kHotkeyPopupId = 2;

class AppUi {
public:
    AppUi(Engine& engine, Settings& settings);
    ~AppUi();

    bool create(HINSTANCE instance);
    void shutdown();

    HWND mainWindow() const { return main_; }
    void showMain();
    void hideMain();
    void showPopup(bool manual);
    void hidePopup();

private:
    static constexpr float kWinW = 420.0f;
    static constexpr float kWinH = 660.0f;
    static constexpr float kHeaderH = 62.0f;
    static constexpr float kTabsY = 64.0f;
    static constexpr float kTabsH = 36.0f;
    static constexpr float kContentTop = 112.0f;

    enum class HitType : int {
        None = 0,
        Tab,
        Minimize,
        Close,
        ShowPopup,
        Reconnect,
        BluetoothSettings,
        Mode,
        Scene,
        Toggle,
        Preset,
        ApplyCustom,
        SliderEq,
        SliderPrompt,
        ResetGestures,
        FindLeft,
        FindRight,
        GesturePill,
        GestureMenuItem,
        HotkeyOpen,
        HotkeyPopup,
    };

    enum ControlId : int {
        CTL_TOUCH = 1,
        CTL_GAME,
        CTL_MULTIPOINT,
        CTL_LDAC,
        CTL_ENV,
        CTL_MOVIE,
        CTL_WATER,
        CTL_AUTO_POPUP,
        CTL_AUTOSTART,
    };

    enum class PopupHitType : int {
        None = 0,
        Done,
        Mode,
        Reconnect,
    };

    enum class DragKind {
        None,
        EqBand,
        PromptVolume,
    };

    struct HitRegion {
        HitType type = HitType::None;
        int id = 0;
        int aux = 0;
        float x = 0;
        float y = 0;
        float w = 0;
        float h = 0;
        bool enabled = false;
        float trackX = 0;
        float trackW = 0;
        int minValue = 0;
        int maxValue = 100;
    };

    struct PopupHitRegion {
        PopupHitType type = PopupHitType::None;
        int id = 0;
        float x = 0;
        float y = 0;
        float w = 0;
        float h = 0;
        bool enabled = false;
    };

    // Window plumbing (ui.cpp)
    static LRESULT CALLBACK mainProcStatic(HWND hwnd, UINT msg, WPARAM wParam, LPARAM lParam);
    static LRESULT CALLBACK popupProcStatic(HWND hwnd, UINT msg, WPARAM wParam, LPARAM lParam);
    LRESULT mainMessage(UINT msg, WPARAM wParam, LPARAM lParam);
    LRESULT popupMessage(UINT msg, WPARAM wParam, LPARAM lParam);

    bool registerClasses();
    bool loadAssets();
    void addTray();
    void removeTray();
    void updateTrayTip();
    void showTrayMenu();
    void handleTrayCommand(int command);
    void refreshMain();
    void onEngineState();
    void onEngineConnected();
    void requestExit();
    bool canSend() const;
    void registerHotkeys();
    void unregisterHotkeys();
    void handleHotkeyCaptureKey(WPARAM vk);
    void finishHotkeyCapture(UINT vk);

    // Painting (ui_draw.cpp and ui_draw2.cpp)
    void paintMain(HDC target, const RECT& client);
    void drawMain(Gdiplus::Graphics& g, const Snapshot& snap);
    void drawHeader(Gdiplus::Graphics& g, const Snapshot& snap);
    void drawTabs(Gdiplus::Graphics& g);
    float drawHome(Gdiplus::Graphics& g, const Snapshot& snap, float viewHeight);
    float drawSound(Gdiplus::Graphics& g, const Snapshot& snap, float viewHeight);
    float drawControls(Gdiplus::Graphics& g, const Snapshot& snap, float viewHeight);
    float drawDevice(Gdiplus::Graphics& g, const Snapshot& snap, float viewHeight);

    float drawStatusCard(Gdiplus::Graphics& g, const Snapshot& snap, float y);
    float drawNoiseCard(Gdiplus::Graphics& g, const Snapshot& snap, float y);
    float drawQuickTogglesCard(Gdiplus::Graphics& g, const Snapshot& snap, float y);
    float drawEqCard(Gdiplus::Graphics& g, const Snapshot& snap, float y);
    float drawExtrasCard(Gdiplus::Graphics& g, const Snapshot& snap, float y);
    float drawTouchCard(Gdiplus::Graphics& g, const Snapshot& snap, float y);
    float drawGesturesCard(Gdiplus::Graphics& g, const Snapshot& snap, float y);
    float drawConnectionCard(Gdiplus::Graphics& g, const Snapshot& snap, float y);
    float drawMoreCard(Gdiplus::Graphics& g, const Snapshot& snap, float y);
    void drawToggleRow(Gdiplus::Graphics& g, float x, float y, float w, float h, const wchar_t* label,
                       const wchar_t* detail, int controlId, bool on, bool enabled, bool showToggle = true,
                       const wchar_t* actionLabel = nullptr);
    void drawGestureMenu(Gdiplus::Graphics& g);
    void drawScrollbar(Gdiplus::Graphics& g, float contentHeight, float viewHeight);

    // Layered popup (ui_popup.cpp)
    void renderPopup();
    void drawPopup(Gdiplus::Graphics& g, const Snapshot& snap);
    void popupMouseMove(float lx, float ly);
    void popupClick(float lx, float ly);

    // Hit testing and input (ui.cpp)
    void addHit(HitType type, int id, int aux, float x, float y, float w, float h, bool enabled,
                float trackX = 0, float trackW = 0, int minValue = 0, int maxValue = 100);
    const HitRegion* hitAt(float x, float y) const;
    static long long hitKey(const HitRegion& hit);
    void updateHover(float lx, float ly);
    void mouseDown(float lx, float ly);
    void mouseUp(float lx, float ly);
    void mouseMove(float lx, float ly);
    void mouseWheel(int delta);

    // Actions (ui.cpp)
    void handleToggle(int controlId);
    void handleMode(int mode);
    void handleScene(int code);
    void applyPreset(int preset);
    void applyCustomCurve();
    void beginSliderDrag(const HitRegion& hit, float lx, float ly);
    void updateSliderDrag(float lx, float ly);
    void endSliderDrag();
    void showNotice(const std::wstring& text, UINT milliseconds);

    HINSTANCE instance_ = nullptr;
    Engine& engine_;
    Settings& settings_;

    HWND main_ = nullptr;
    HWND popup_ = nullptr;
    HICON iconSmall_ = nullptr;
    HICON iconBig_ = nullptr;
    NOTIFYICONDATAW tray_{};
    bool trayAdded_ = false;
    bool exiting_ = false;
    UINT taskbarCreatedMsg_ = 0;
    std::wstring lastTrayTip_;

    std::unique_ptr<Gdiplus::Bitmap> imageLeft_;
    std::unique_ptr<Gdiplus::Bitmap> imageRight_;
    std::unique_ptr<Gdiplus::Bitmap> imageCase_;
    std::unique_ptr<Gdiplus::Bitmap> imageLogo_;

    UINT dpi_ = 96;
    float scale_ = 1.0f;
    int tab_ = 0;
    float scrollY_ = 0;
    float maxScroll_ = 0;
    float hitOffsetY_ = 0;
    std::vector<HitRegion> hits_;
    std::vector<PopupHitRegion> popupHits_;

    bool mouseTracking_ = false;
    long long hoverKey_ = 0;
    int popupHoverKey_ = -1;
    bool resetArmed_ = false;
    int captureHotkey_ = 0; // 0 none, 1 open app, 2 popup
    bool hotkeyCaptureWarn_ = false;
    bool hotkeyOpenOk_ = false;
    bool hotkeyPopupOk_ = false;
    int menuGesture_ = 0;
    float menuX_ = 0;
    float menuY_ = 0;
    float menuW_ = 0;
    float menuH_ = 0;
    std::wstring gestureNotice_;

    DragKind dragKind_ = DragKind::None;
    int dragId_ = 0;
    float dragX_ = 0;
    float dragY_ = 0;
    float dragW_ = 0;
    float dragH_ = 0;
    int dragMin_ = 0;
    int dragMax_ = 100;
    int dragValue_ = 0;
    bool eqDirty_ = false;

    bool popupVisible_ = false;
    float popupScale_ = 1.0f;
    float popupCardX_ = 0;
    float popupCardY_ = 0;
    float popupCardW_ = 0;
    float popupCardH_ = 0;
};
