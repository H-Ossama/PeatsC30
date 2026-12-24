// SOUNDPEATS C30 wire protocol, state model and EQ encoding.
// Wire format and command numbers follow docs/soundpeats/PROTOCOL.md.
#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <string>
#include <vector>

namespace c30 {

constexpr uint16_t kVendorMain = 0x000A;
constexpr uint16_t kVendorEq = 0x001D;
constexpr uint16_t kCmdEq = 0x0E02;
constexpr int kEqPresetCount = 12;
constexpr int kEqCustomMode = 12;
constexpr int kEqBands = 9;
constexpr int kConnectingGapMs = 50;
constexpr int kReadBackMs = 2200;
constexpr int kEqUserRangeDb = 6;

enum CmdId : int {
    CMD_FIRMWARE = 0,
    CMD_BATTERY_LEFT,
    CMD_BATTERY_RIGHT,
    CMD_BATTERY_CASE,
    CMD_ANC_MODE,
    CMD_ANC_LEVEL,
    CMD_ENV_ADAPTIVE,
    CMD_GAME_MODE,
    CMD_MULTIPOINT,
    CMD_LDAC,
    CMD_TOUCH_DISABLED,
    CMD_CUSTOM_KEYS,
    CMD_PROMPT_VOLUME,
    CMD_MOVIE_MODE,
    CMD_WATER_DRAIN,
    CMD_FIND_LEFT,
    CMD_FIND_RIGHT,
    CMD_RESET_CUSTOM_KEYS,
    CMD_COUNT,
};

enum class ValueKind {
    Text,
    Percent,
    Enum,
    Switch,
    LevelList,
    KeyMap,
    Action,
};

struct CmdSpec {
    CmdId id;
    uint16_t get;   // 0 when there is no read
    uint16_t set;   // 0 when there is no write
    ValueKind kind;
};

const CmdSpec& spec(CmdId id);
int cmdFromGet(uint16_t getCommand);

struct Level {
    int code = 0;
    bool active = false;
};

struct State {
    bool supported[CMD_COUNT] = {};

    std::string firmwareRaw;
    int batteryLeft = -1;
    int batteryRight = -1;
    int batteryCase = -1;

    int ancMode = -1;          // 0 off, 1 ANC, 2 ambient
    std::vector<Level> ancLevels;

    int envAdaptive = -1;
    int gameMode = -1;
    int multipoint = -1;
    int ldac = -1;
    int touchDisabled = -1;
    int promptVolume = -1;
    int movieMode = -1;
    int waterDrain = -1;
    int findLeft = -1;
    int findRight = -1;

    int keyAction[9];          // gesture 1..8 -> action 0..8, -1 when unknown

    State() { std::fill(std::begin(keyAction), std::end(keyAction), -1); }
};

struct Frame {
    uint16_t vendor = kVendorMain;
    uint16_t command = 0;
    std::vector<uint8_t> payload;
};

Frame makeFrame(uint16_t command, std::vector<uint8_t> payload = {}, uint16_t vendor = kVendorMain);
std::vector<uint8_t> serializeFrame(const Frame& frame);

// The reads sent after opening the channel. Unsupported reads get no reply.
std::vector<Frame> onConnectProbes();

// Decodes a reply frame into state. Returns the command id that changed, or -1.
int decodeReply(uint16_t vendor, uint16_t command, const uint8_t* payload, size_t length, State& state);

// Incremental frame reassembler. Handles partial reads and several frames per read.
class FrameParser {
public:
    template <typename Fn>
    void feed(const uint8_t* data, size_t length, Fn onFrame) {
        buffer_.insert(buffer_.end(), data, data + length);
        size_t pos = 0;
        while (true) {
            while (pos < buffer_.size() && buffer_[pos] != 0xFF) ++pos;
            const size_t available = buffer_.size() - pos;
            if (available < 4) break;
            const uint8_t version = buffer_[pos + 1];
            if (version > 0x0F) { ++pos; continue; }
            const size_t payloadLength = buffer_[pos + 3];
            if (available < 8 + payloadLength) break;
            Frame frame;
            frame.vendor = static_cast<uint16_t>((buffer_[pos + 4] << 8) | buffer_[pos + 5]);
            frame.command = static_cast<uint16_t>((buffer_[pos + 6] << 8) | buffer_[pos + 7]);
            frame.payload.assign(buffer_.begin() + static_cast<std::ptrdiff_t>(pos + 8),
                                 buffer_.begin() + static_cast<std::ptrdiff_t>(pos + 8 + payloadLength));
            pos += 8 + payloadLength;
            onFrame(frame);
        }
        if (pos > 0) buffer_.erase(buffer_.begin(), buffer_.begin() + static_cast<std::ptrdiff_t>(pos));
        if (buffer_.size() > 8192) buffer_.clear();
    }

    void reset() { buffer_.clear(); }

private:
    std::vector<uint8_t> buffer_;
};

// ---- Labels ---------------------------------------------------------------

std::wstring utf8ToWide(const std::string& text);
std::wstring firmwareVersion(const std::string& raw);
const wchar_t* sceneName(int code);
const wchar_t* gestureName(int gesture);
const wchar_t* actionName(int action);

// ---- Equalizer ------------------------------------------------------------

std::wstring eqPresetName(int index); // 0..11, or "Custom" for 12
void appendEqFrames(std::vector<Frame>& out, int eqMode, const std::array<int, kEqBands>& customGains);
std::vector<uint8_t> eqBandPayload(int count, int index, int hz, int q4096, int gain100);

} // namespace c30
