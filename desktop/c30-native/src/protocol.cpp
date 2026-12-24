#include "protocol.h"

#include <windows.h>

#include <algorithm>
#include <cstdlib>
#include <cwchar>

namespace c30 {
namespace {

struct EqBandDef {
    int hz;
    int q4096;
    int gain100;
};

struct EqPresetDef {
    const char* name;
    EqBandDef bands[kEqBands];
};

#include "eq_data.inc"

const CmdSpec kSpecs[CMD_COUNT] = {
    {CMD_FIRMWARE, 0x0309, 0x0000, ValueKind::Text},
    {CMD_BATTERY_LEFT, 0x0306, 0x0000, ValueKind::Percent},
    {CMD_BATTERY_RIGHT, 0x0307, 0x0000, ValueKind::Percent},
    {CMD_BATTERY_CASE, 0x0323, 0x0000, ValueKind::Percent},
    {CMD_ANC_MODE, 0x0310, 0x0311, ValueKind::Enum},
    {CMD_ANC_LEVEL, 0x0324, 0x0325, ValueKind::LevelList},
    {CMD_ENV_ADAPTIVE, 0x0364, 0x0365, ValueKind::Switch},
    {CMD_GAME_MODE, 0x030E, 0x030F, ValueKind::Switch},
    {CMD_MULTIPOINT, 0x0314, 0x0315, ValueKind::Switch},
    {CMD_LDAC, 0x0338, 0x0339, ValueKind::Switch},
    {CMD_TOUCH_DISABLED, 0x0312, 0x0313, ValueKind::Switch},
    {CMD_CUSTOM_KEYS, 0x03AA, 0x03AB, ValueKind::KeyMap},
    {CMD_PROMPT_VOLUME, 0x0319, 0x0320, ValueKind::Percent},
    {CMD_MOVIE_MODE, 0x0327, 0x0328, ValueKind::Switch},
    {CMD_WATER_DRAIN, 0x0350, 0x033E, ValueKind::Switch},
    {CMD_FIND_LEFT, 0x034A, 0x033A, ValueKind::Switch},
    {CMD_FIND_RIGHT, 0x034B, 0x033B, ValueKind::Switch},
    {CMD_RESET_CUSTOM_KEYS, 0x0000, 0x03AC, ValueKind::Action},
};

void appendU16(std::vector<uint8_t>& out, int value) {
    out.push_back(static_cast<uint8_t>((value >> 8) & 0xFF));
    out.push_back(static_cast<uint8_t>(value & 0xFF));
}

// Mirrors EqLayout.db(): dB x 100 is first rounded to 0.6 units, then to the nearest unit.
int scaledDbUnits(int hundredths) {
    const long long magnitude = (static_cast<long long>(std::llabs(hundredths)) * 6 + 5) / 10;
    return (hundredths < 0 ? -1 : 1) * static_cast<int>(magnitude);
}

bool allPrintable(const uint8_t* p, size_t n) {
    for (size_t i = 0; i < n; ++i) {
        if (p[i] < 0x20 || p[i] > 0x7E) return false;
    }
    return true;
}

int dedupeKey(uint16_t getCommand) {
    for (int i = 0; i < CMD_COUNT; ++i) {
        if (kSpecs[i].get == getCommand && getCommand != 0) return i;
    }
    return -1;
}

} // namespace

const CmdSpec& spec(CmdId id) { return kSpecs[static_cast<int>(id)]; }

int cmdFromGet(uint16_t getCommand) {
    const int index = dedupeKey(getCommand);
    return index < 0 ? -1 : kSpecs[index].id;
}

Frame makeFrame(uint16_t command, std::vector<uint8_t> payload, uint16_t vendor) {
    Frame frame;
    frame.vendor = vendor;
    frame.command = command;
    frame.payload = std::move(payload);
    return frame;
}

std::vector<uint8_t> serializeFrame(const Frame& frame) {
    std::vector<uint8_t> out;
    out.reserve(8 + frame.payload.size());
    out.push_back(0xFF);
    out.push_back(0x04);
    out.push_back(0x00);
    out.push_back(static_cast<uint8_t>(std::min<size_t>(frame.payload.size(), 255)));
    appendU16(out, frame.vendor);
    appendU16(out, frame.command);
    out.insert(out.end(), frame.payload.begin(), frame.payload.end());
    return out;
}

std::vector<Frame> onConnectProbes() {
    static const CmdId kProbeOrder[] = {
        CMD_FIRMWARE, CMD_BATTERY_LEFT, CMD_BATTERY_RIGHT, CMD_BATTERY_CASE,
        CMD_ANC_MODE, CMD_ANC_LEVEL, CMD_ENV_ADAPTIVE, CMD_GAME_MODE,
        CMD_MULTIPOINT, CMD_LDAC, CMD_TOUCH_DISABLED, CMD_CUSTOM_KEYS,
        CMD_PROMPT_VOLUME, CMD_MOVIE_MODE, CMD_WATER_DRAIN, CMD_FIND_LEFT, CMD_FIND_RIGHT,
    };
    std::vector<Frame> frames;
    frames.reserve(std::size(kProbeOrder));
    for (CmdId id : kProbeOrder) frames.push_back(makeFrame(spec(id).get));
    return frames;
}

int decodeReply(uint16_t vendor, uint16_t command, const uint8_t* p, size_t n, State& s) {
    if (vendor != kVendorMain || (command & 0x8000) == 0) return -1;
    const int index = dedupeKey(static_cast<uint16_t>(command & 0x7FFF));
    if (index < 0) return -1;
    const CmdSpec& cs = kSpecs[index];

    auto single = [&](int& value) -> bool {
        if (n < 2 || p[0] != 0x00) return false;
        value = (p[1] == 0xFF) ? -1 : static_cast<int>(p[1]);
        return true;
    };

    switch (cs.kind) {
    case ValueKind::Text: {
        if (n == 0) return -1;
        std::string text;
        if (p[0] == 0x00) {
            text.assign(reinterpret_cast<const char*>(p + 1), n - 1);
        } else if (allPrintable(p, n)) {
            // The C30 sends its firmware text without the status byte.
            text.assign(reinterpret_cast<const char*>(p), n);
        } else {
            return -1;
        }
        if (text.empty()) return -1;
        s.firmwareRaw = text;
        s.supported[cs.id] = true;
        return cs.id;
    }
    case ValueKind::Percent: {
        int value = -1;
        if (!single(value)) return -1;
        if (value > 100) value = -1;
        switch (cs.id) {
        case CMD_BATTERY_LEFT: s.batteryLeft = value; break;
        case CMD_BATTERY_RIGHT: s.batteryRight = value; break;
        case CMD_BATTERY_CASE: s.batteryCase = value; break;
        case CMD_PROMPT_VOLUME: s.promptVolume = value; break;
        default: break;
        }
        s.supported[cs.id] = true;
        return cs.id;
    }
    case ValueKind::Enum: {
        int value = -1;
        if (!single(value)) return -1;
        if (cs.id == CMD_ANC_MODE) s.ancMode = value;
        s.supported[cs.id] = true;
        return cs.id;
    }
    case ValueKind::Switch: {
        if (n < 2 || p[0] != 0x00) return -1;
        const int value = (p[1] == 0x01) ? 1 : 0;
        switch (cs.id) {
        case CMD_ENV_ADAPTIVE: s.envAdaptive = value; break;
        case CMD_GAME_MODE: s.gameMode = value; break;
        case CMD_MULTIPOINT: s.multipoint = value; break;
        case CMD_LDAC: s.ldac = value; break;
        case CMD_TOUCH_DISABLED: s.touchDisabled = value; break;
        case CMD_MOVIE_MODE: s.movieMode = value; break;
        case CMD_WATER_DRAIN: s.waterDrain = value; break;
        case CMD_FIND_LEFT: s.findLeft = value; break;
        case CMD_FIND_RIGHT: s.findRight = value; break;
        default: break;
        }
        s.supported[cs.id] = true;
        return cs.id;
    }
    case ValueKind::LevelList: {
        size_t offset = 0;
        if (n % 2 == 1) {
            if (p[0] != 0x00) return -1;
            offset = 1;
        }
        s.ancLevels.clear();
        for (size_t i = offset; i + 1 < n; i += 2) {
            s.ancLevels.push_back(Level{static_cast<int>(p[i]), p[i + 1] == 0x01});
        }
        s.supported[cs.id] = true;
        return cs.id;
    }
    case ValueKind::KeyMap: {
        size_t offset = 0;
        if (n % 2 == 1) {
            if (p[0] != 0x00) return -1;
            offset = 1;
        }
        std::fill(std::begin(s.keyAction), std::end(s.keyAction), -1);
        for (size_t i = offset; i + 1 < n; i += 2) {
            const int gesture = p[i];
            if (gesture >= 1 && gesture <= 8) s.keyAction[gesture] = p[i + 1];
        }
        s.supported[cs.id] = true;
        return cs.id;
    }
    case ValueKind::Action:
        return -1;
    }
    return -1;
}

std::wstring utf8ToWide(const std::string& text) {
    if (text.empty()) return {};
    const int needed = MultiByteToWideChar(CP_UTF8, 0, text.c_str(), static_cast<int>(text.size()), nullptr, 0);
    std::wstring out(static_cast<size_t>(needed), L'\0');
    MultiByteToWideChar(CP_UTF8, 0, text.c_str(), static_cast<int>(text.size()), out.data(), needed);
    return out;
}

std::wstring firmwareVersion(const std::string& raw) {
    std::string text = raw;
    const size_t pos = text.find_last_of('_');
    if (pos != std::string::npos) text = text.substr(pos + 1);
    if (!text.empty() && (text[0] == 'v' || text[0] == 'V')) text.erase(text.begin());
    return utf8ToWide(text);
}

const wchar_t* sceneName(int code) {
    switch (code) {
    case 0x11:
    case 0x15: return L"Adaptive";
    case 0x12: return L"Indoor";
    case 0x13: return L"Outdoor";
    case 0x14: return L"Traffic";
    case 0x16: return L"Wind";
    default: break;
    }
    static thread_local wchar_t buffer[32];
    if (code >= 1 && code <= 5) swprintf_s(buffer, L"Level %d", code);
    else swprintf_s(buffer, L"Scene 0x%02X", code);
    return buffer;
}

const wchar_t* gestureName(int gesture) {
    switch (gesture) {
    case 1: return L"Tap \u00B7 Left";
    case 2: return L"Tap \u00B7 Right";
    case 3: return L"Double tap \u00B7 Left";
    case 4: return L"Double tap \u00B7 Right";
    case 5: return L"Triple tap \u00B7 Left";
    case 6: return L"Triple tap \u00B7 Right";
    case 7: return L"Press and hold \u00B7 Left";
    case 8: return L"Press and hold \u00B7 Right";
    default: return L"Gesture";
    }
}

const wchar_t* actionName(int action) {
    static const wchar_t* kActions[] = {
        L"Nothing", L"Volume up", L"Volume down", L"Play or pause", L"Game mode",
        L"Previous track", L"Next track", L"Noise control", L"Voice assistant",
    };
    if (action >= 0 && action < static_cast<int>(std::size(kActions))) return kActions[action];
    static thread_local wchar_t buffer[32];
    swprintf_s(buffer, L"Action 0x%02X", action);
    return buffer;
}

std::wstring eqPresetName(int index) {
    if (index == kEqCustomMode) return L"Custom";
    if (index < 0 || index >= kEqPresetCount) return L"Classic";
    return utf8ToWide(kEqPresets[index].name);
}

std::vector<uint8_t> eqBandPayload(int count, int index, int hz, int q4096, int gain100) {
    std::vector<uint8_t> payload;
    payload.reserve(10);
    payload.push_back(static_cast<uint8_t>(count));
    payload.push_back(static_cast<uint8_t>(index));
    appendU16(payload, scaledDbUnits(kEqMasterGain100));
    appendU16(payload, hz * 3);
    appendU16(payload, scaledDbUnits(gain100));
    appendU16(payload, q4096);
    return payload;
}

void appendEqFrames(std::vector<Frame>& out, int eqMode, const std::array<int, kEqBands>& customGains) {
    if (eqMode < 0 || eqMode > kEqCustomMode) eqMode = 0;
    if (eqMode < kEqPresetCount) {
        const EqPresetDef& preset = kEqPresets[eqMode];
        for (int i = 0; i < kEqBands; ++i) {
            const EqBandDef& band = preset.bands[i];
            out.push_back(makeFrame(kCmdEq, eqBandPayload(kEqBands, i + 1, band.hz, band.q4096, band.gain100), kVendorEq));
        }
        return;
    }
    for (int i = 0; i < kEqBands; ++i) {
        const EqBandDef& band = kEqBaseBands[i];
        const int userDb = std::clamp(customGains[i], -kEqUserRangeDb, kEqUserRangeDb);
        out.push_back(makeFrame(kCmdEq, eqBandPayload(kEqBands, i + 1, band.hz, band.q4096, band.gain100 + userDb * 100), kVendorEq));
    }
}

} // namespace c30
