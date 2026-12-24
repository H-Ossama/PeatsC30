#include "settings.h"

#include <windows.h>

#include <algorithm>
#include <cwctype>
#include <vector>

namespace {

constexpr wchar_t kRunKey[] = L"Software\\Microsoft\\Windows\\CurrentVersion\\Run";
constexpr wchar_t kRunValue[] = L"PeatsC30";

struct KeyEntry {
    UINT vk;
    const wchar_t* name;
};

const KeyEntry kNamedKeys[] = {
    {VK_SPACE, L"Space"},       {VK_TAB, L"Tab"},          {VK_RETURN, L"Enter"},
    {VK_ESCAPE, L"Esc"},        {VK_INSERT, L"Insert"},    {VK_DELETE, L"Delete"},
    {VK_HOME, L"Home"},         {VK_END, L"End"},          {VK_PRIOR, L"PageUp"},
    {VK_NEXT, L"PageDown"},     {VK_LEFT, L"Left"},        {VK_RIGHT, L"Right"},
    {VK_UP, L"Up"},             {VK_DOWN, L"Down"},        {VK_OEM_1, L";"},
    {VK_OEM_PLUS, L"Equals"},   {VK_OEM_COMMA, L"Comma"},  {VK_OEM_MINUS, L"Minus"},
    {VK_OEM_PERIOD, L"Period"}, {VK_OEM_2, L"Slash"},      {VK_OEM_3, L"Backtick"},
    {VK_OEM_4, L"BracketLeft"}, {VK_OEM_5, L"Backslash"},  {VK_OEM_6, L"BracketRight"},
    {VK_OEM_7, L"Quote"},       {VK_PAUSE, L"Pause"},      {VK_SNAPSHOT, L"PrintScreen"},
};

std::wstring lowerTrimmed(const std::wstring& value) {
    size_t first = 0;
    while (first < value.size() && iswspace(value[first])) ++first;
    size_t last = value.size();
    while (last > first && iswspace(value[last - 1])) --last;
    std::wstring out = value.substr(first, last - first);
    for (wchar_t& c : out) c = static_cast<wchar_t>(towlower(c));
    return out;
}

std::wstring baseKeyName(UINT vk) {
    if ((vk >= 'A' && vk <= 'Z') || (vk >= '0' && vk <= '9')) return std::wstring(1, static_cast<wchar_t>(vk));
    if (vk >= VK_F1 && vk <= VK_F24) return L"F" + std::to_wstring(vk - VK_F1 + 1);
    for (const KeyEntry& entry : kNamedKeys) {
        if (entry.vk == vk) return entry.name;
    }
    return {};
}

UINT parseBaseKey(const std::wstring& token) {
    if (token.size() == 1) {
        const wchar_t c = static_cast<wchar_t>(towupper(token[0]));
        if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) return static_cast<UINT>(c);
    }
    if (token.size() >= 2 && token[0] == L'f') {
        bool digits = true;
        int number = 0;
        for (size_t i = 1; i < token.size(); ++i) {
            if (token[i] < L'0' || token[i] > L'9') {
                digits = false;
                break;
            }
            number = std::min(number * 10 + (token[i] - L'0'), 99);
        }
        if (digits && number >= 1 && number <= 24) return static_cast<UINT>(VK_F1 + number - 1);
    }
    for (const KeyEntry& entry : kNamedKeys) {
        if (lowerTrimmed(entry.name) == token) return entry.vk;
    }
    if (token == L"return") return VK_RETURN;
    if (token == L"escape") return VK_ESCAPE;
    if (token == L"backspace") return VK_BACK;
    if (token == L"del") return VK_DELETE;
    if (token == L"ins") return VK_INSERT;
    if (token == L"pgup") return VK_PRIOR;
    if (token == L"pgdn") return VK_NEXT;
    if (token == L"equals" || token == L"=") return VK_OEM_PLUS;
    if (token == L"minus" || token == L"-") return VK_OEM_MINUS;
    if (token == L"comma" || token == L",") return VK_OEM_COMMA;
    if (token == L"period" || token == L".") return VK_OEM_PERIOD;
    if (token == L"slash" || token == L"/") return VK_OEM_2;
    if (token == L"backtick" || token == L"`") return VK_OEM_3;
    return 0;
}

std::wstring appDataDirectory() {
    wchar_t buffer[MAX_PATH * 2] = {};
    const DWORD length = GetEnvironmentVariableW(L"APPDATA", buffer, static_cast<DWORD>(std::size(buffer)));
    if (length == 0 || length >= std::size(buffer)) return L".";
    std::wstring dir(buffer, length);
    dir += L"\\PeatsC30";
    CreateDirectoryW(dir.c_str(), nullptr);
    return dir;
}

} // namespace

Hotkey parseHotkey(const std::wstring& text) {
    const std::wstring value = lowerTrimmed(text);
    if (value.empty() || value == L"none" || value == L"off" || value == L"disabled") return {};
    std::vector<std::wstring> tokens;
    size_t start = 0;
    while (start <= value.size()) {
        const size_t plus = value.find(L'+', start);
        if (plus == std::wstring::npos) {
            tokens.push_back(lowerTrimmed(value.substr(start)));
            break;
        }
        tokens.push_back(lowerTrimmed(value.substr(start, plus - start)));
        start = plus + 1;
    }
    if (tokens.empty() || tokens.back().empty()) return {};
    UINT mods = 0;
    for (size_t i = 0; i + 1 < tokens.size(); ++i) {
        const std::wstring& token = tokens[i];
        if (token == L"ctrl" || token == L"control") mods |= MOD_CONTROL;
        else if (token == L"alt") mods |= MOD_ALT;
        else if (token == L"shift") mods |= MOD_SHIFT;
        else if (token == L"win" || token == L"windows" || token == L"super") mods |= MOD_WIN;
        else return {};
    }
    const UINT vk = parseBaseKey(tokens.back());
    if (vk == 0 || !isSupportedHotkeyKey(vk)) return {};
    if (mods == 0 && !(vk >= VK_F1 && vk <= VK_F24)) return {};
    return Hotkey{mods, vk};
}

std::wstring formatHotkey(const Hotkey& hotkey) {
    if (!hotkey.valid()) return L"None";
    const std::wstring key = baseKeyName(hotkey.vk);
    if (key.empty()) return L"None";
    std::wstring out;
    auto add = [&](const wchar_t* part) {
        if (!out.empty()) out += L"+";
        out += part;
    };
    if (hotkey.mods & MOD_CONTROL) add(L"Ctrl");
    if (hotkey.mods & MOD_ALT) add(L"Alt");
    if (hotkey.mods & MOD_SHIFT) add(L"Shift");
    if (hotkey.mods & MOD_WIN) add(L"Win");
    add(key.c_str());
    return out;
}

bool isSupportedHotkeyKey(UINT vk) {
    return !baseKeyName(vk).empty();
}

std::wstring Settings::filePath() {
    return appDataDirectory() + L"\\settings.ini";
}

int Settings::clampedEqMode() const {
    return std::clamp(eqMode, -1, c30::kEqCustomMode);
}

void Settings::load() {
    const std::wstring path = filePath();
    autoPopup = GetPrivateProfileIntW(L"app", L"popupOnConnect", 1, path.c_str()) != 0;
    auto readHotkey = [&](const wchar_t* key, const wchar_t* fallback) {
        wchar_t buffer[128] = {};
        GetPrivateProfileStringW(L"app", key, fallback, buffer, static_cast<DWORD>(std::size(buffer)), path.c_str());
        return parseHotkey(buffer);
    };
    hotkeyOpen = readHotkey(L"hotkeyOpen", L"Ctrl+1");
    hotkeyPopup = readHotkey(L"hotkeyPopup", L"Ctrl+0");
    eqMode = std::clamp<int>(GetPrivateProfileIntW(L"eq", L"mode", 0, path.c_str()), 0, c30::kEqCustomMode);
    for (int i = 0; i < c30::kEqBands; ++i) {
        const std::wstring key = L"custom" + std::to_wstring(i + 1);
        customGains[i] = std::clamp<int>(GetPrivateProfileIntW(L"eq", key.c_str(), 0, path.c_str()), -c30::kEqUserRangeDb, c30::kEqUserRangeDb);
    }
}

void Settings::save() const {
    const std::wstring path = filePath();
    WritePrivateProfileStringW(L"app", L"popupOnConnect", autoPopup ? L"1" : L"0", path.c_str());
    WritePrivateProfileStringW(L"app", L"hotkeyOpen", formatHotkey(hotkeyOpen).c_str(), path.c_str());
    WritePrivateProfileStringW(L"app", L"hotkeyPopup", formatHotkey(hotkeyPopup).c_str(), path.c_str());
    WritePrivateProfileStringW(L"eq", L"mode", std::to_wstring(clampedEqMode()).c_str(), path.c_str());
    for (int i = 0; i < c30::kEqBands; ++i) {
        const std::wstring key = L"custom" + std::to_wstring(i + 1);
        const std::wstring value = std::to_wstring(std::clamp(customGains[i], -c30::kEqUserRangeDb, c30::kEqUserRangeDb));
        WritePrivateProfileStringW(L"eq", key.c_str(), value.c_str(), path.c_str());
    }
}

std::wstring executablePath() {
    std::vector<wchar_t> buffer(MAX_PATH);
    while (true) {
        const DWORD length = GetModuleFileNameW(nullptr, buffer.data(), static_cast<DWORD>(buffer.size()));
        if (length == 0) return {};
        if (length < buffer.size() - 1) return std::wstring(buffer.data(), length);
        buffer.resize(buffer.size() * 2);
    }
}

bool isAutoStartEnabled() {
    wchar_t buffer[MAX_PATH * 2] = {};
    DWORD size = sizeof(buffer);
    const LONG result = RegGetValueW(HKEY_CURRENT_USER, kRunKey, kRunValue, RRF_RT_REG_SZ, nullptr, buffer, &size);
    return result == ERROR_SUCCESS && buffer[0] != L'\0';
}

void setAutoStart(bool enabled) {
    HKEY key = nullptr;
    if (RegCreateKeyExW(HKEY_CURRENT_USER, kRunKey, 0, nullptr, 0, KEY_SET_VALUE, nullptr, &key, nullptr) != ERROR_SUCCESS) return;
    if (enabled) {
        const std::wstring command = L"\"" + executablePath() + L"\" --tray";
        RegSetValueExW(key, kRunValue, 0, REG_SZ, reinterpret_cast<const BYTE*>(command.c_str()),
                       static_cast<DWORD>((command.size() + 1) * sizeof(wchar_t)));
    } else {
        RegDeleteValueW(key, kRunValue);
    }
    RegCloseKey(key);
}
