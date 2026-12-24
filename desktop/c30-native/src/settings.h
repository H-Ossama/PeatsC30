#pragma once

#include <windows.h>

#include <array>
#include <string>

#include "protocol.h"

// A global shortcut: modifier flags (MOD_CONTROL, MOD_ALT, MOD_SHIFT, MOD_WIN) plus a virtual key.
// A zero key means the shortcut is disabled.
struct Hotkey {
    UINT mods = 0;
    UINT vk = 0;
    bool valid() const { return vk != 0; }
    bool operator==(const Hotkey& other) const { return mods == other.mods && vk == other.vk; }
};

Hotkey parseHotkey(const std::wstring& text);
std::wstring formatHotkey(const Hotkey& hotkey);
bool isSupportedHotkeyKey(UINT vk);

struct Settings {
    bool autoPopup = true;
    int eqMode = 0;                  // 0..11 preset, 12 custom, -1 nothing applied yet
    std::array<int, c30::kEqBands> customGains{}; // dB offsets from the base curve, -6..+6
    Hotkey hotkeyOpen{MOD_CONTROL, '1'};
    Hotkey hotkeyPopup{MOD_CONTROL, '0'};

    void load();
    void save() const;
    static std::wstring filePath();

    int clampedEqMode() const;
};

std::wstring executablePath();
bool isAutoStartEnabled();
void setAutoStart(bool enabled);
