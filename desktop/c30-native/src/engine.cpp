#include "engine.h"

#include <winsock2.h>
#include <ws2bth.h>
#include <windows.h>
#include <bluetoothapis.h>

#include <algorithm>
#include <chrono>
#include <cstdio>
#include <cwchar>
#include <deque>

namespace {

constexpr int kConnectTimeoutMs = 3500;
constexpr wchar_t kC30Name[] = L"SOUNDPEATS C30";

struct FoundDevice {
    uint64_t address = 0;
    std::wstring name;
    bool connected = false;
};

std::wstring trimName(const std::wstring& value) {
    size_t first = 0;
    while (first < value.size() && iswspace(value[first])) ++first;
    size_t last = value.size();
    while (last > first && iswspace(value[last - 1])) --last;
    return value.substr(first, last - first);
}

bool isC30Name(const std::wstring& value) {
    const std::wstring trimmed = trimName(value);
    return _wcsicmp(trimmed.c_str(), kC30Name) == 0;
}

std::wstring formatAddress(uint64_t address) {
    wchar_t buffer[32] = {};
    swprintf_s(buffer, L"%02X:%02X:%02X:%02X:%02X:%02X",
               static_cast<unsigned>((address >> 40) & 0xFF), static_cast<unsigned>((address >> 32) & 0xFF),
               static_cast<unsigned>((address >> 24) & 0xFF), static_cast<unsigned>((address >> 16) & 0xFF),
               static_cast<unsigned>((address >> 8) & 0xFF), static_cast<unsigned>(address & 0xFF));
    return buffer;
}

GUID sppGuid() {
    GUID guid = {0x00001101, 0x0000, 0x1000, {0x80, 0x00, 0x00, 0x80, 0x5F, 0x9B, 0x34, 0xFB}};
    return guid;
}

bool findC30(FoundDevice& out) {
    BLUETOOTH_DEVICE_SEARCH_PARAMS params{};
    params.dwSize = sizeof(params);
    params.fReturnAuthenticated = TRUE;
    params.fReturnRemembered = TRUE;
    params.fReturnUnknown = FALSE;
    params.fReturnConnected = TRUE;
    params.fIssueInquiry = FALSE;
    params.cTimeoutMultiplier = 0;
    params.hRadio = nullptr;

    BLUETOOTH_DEVICE_INFO info{};
    info.dwSize = sizeof(info);
    HBLUETOOTH_DEVICE_FIND handle = BluetoothFindFirstDevice(&params, &info);
    if (!handle) return false;

    bool found = false;
    do {
        if (isC30Name(info.szName)) {
            const bool connected = info.fConnected != FALSE;
            if (!found || (connected && !out.connected)) {
                out.address = info.Address.ullLong;
                out.name = trimName(info.szName);
                out.connected = connected;
                found = true;
            }
        }
        info.dwSize = sizeof(info);
    } while (BluetoothFindNextDevice(handle, &info));
    BluetoothFindDeviceClose(handle);
    return found;
}

bool queryC30(uint64_t address, bool& connected, std::wstring* name) {
    BLUETOOTH_DEVICE_INFO info{};
    info.dwSize = sizeof(info);
    info.Address.ullLong = address;
    if (BluetoothGetDeviceInfo(nullptr, &info) != ERROR_SUCCESS) return false;
    connected = info.fConnected != FALSE;
    if (name) *name = trimName(info.szName);
    return true;
}

SOCKET openOne(uint64_t address, bool directChannel, int timeoutMs, int* errorOut, const std::atomic<bool>& stop) {
    SOCKET s = socket(AF_BTH, SOCK_STREAM, BTHPROTO_RFCOMM);
    if (s == INVALID_SOCKET) {
        if (errorOut) *errorOut = WSAGetLastError();
        return INVALID_SOCKET;
    }

    u_long nonBlocking = 1;
    ioctlsocket(s, FIONBIO, &nonBlocking);

    SOCKADDR_BTH target{};
    target.addressFamily = AF_BTH;
    target.btAddr = address;
    if (directChannel) {
        target.port = 1;
    } else {
        target.serviceClassId = sppGuid();
        target.port = 0;
    }

    const int result = connect(s, reinterpret_cast<const sockaddr*>(&target), sizeof(target));
    if (result == 0) return s;

    int error = WSAGetLastError();
    if (error != WSAEWOULDBLOCK && error != WSAEINPROGRESS) {
        if (errorOut) *errorOut = error;
        closesocket(s);
        return INVALID_SOCKET;
    }

    const ULONGLONG deadline = GetTickCount64() + static_cast<ULONGLONG>(timeoutMs);
    while (GetTickCount64() < deadline && !stop.load()) {
        fd_set writeSet;
        fd_set exceptSet;
        FD_ZERO(&writeSet);
        FD_ZERO(&exceptSet);
        FD_SET(s, &writeSet);
        FD_SET(s, &exceptSet);
        timeval tv{0, 100000};
        const int selected = select(0, nullptr, &writeSet, &exceptSet, &tv);
        if (selected > 0) {
            int soError = 0;
            int length = sizeof(soError);
            getsockopt(s, SOL_SOCKET, SO_ERROR, reinterpret_cast<char*>(&soError), &length);
            if (FD_ISSET(s, &writeSet) && !FD_ISSET(s, &exceptSet) && soError == 0) return s;
            if (errorOut) *errorOut = soError != 0 ? soError : WSAECONNREFUSED;
            closesocket(s);
            return INVALID_SOCKET;
        }
        if (selected == SOCKET_ERROR) {
            if (errorOut) *errorOut = WSAGetLastError();
            closesocket(s);
            return INVALID_SOCKET;
        }
    }

    if (errorOut) *errorOut = WSAETIMEDOUT;
    closesocket(s);
    return INVALID_SOCKET;
}

SOCKET openRfcomm(uint64_t address, int* errorOut, const std::atomic<bool>& stop) {
    int firstError = 0;
    SOCKET s = openOne(address, false, kConnectTimeoutMs, &firstError, stop);
    if (s != INVALID_SOCKET) return s;
    if (stop.load()) return INVALID_SOCKET;

    // Some stacks lose the SPP service record; Android falls back to RFCOMM channel 1.
    int secondError = 0;
    s = openOne(address, true, kConnectTimeoutMs, &secondError, stop);
    if (s == INVALID_SOCKET && errorOut) *errorOut = secondError != 0 ? secondError : firstError;
    return s;
}

bool sendAll(SOCKET s, const std::vector<uint8_t>& bytes) {
    size_t sent = 0;
    int stalls = 0;
    while (sent < bytes.size()) {
        const int n = send(s, reinterpret_cast<const char*>(bytes.data() + sent), static_cast<int>(bytes.size() - sent), 0);
        if (n > 0) {
            sent += static_cast<size_t>(n);
            continue;
        }
        const int error = WSAGetLastError();
        if (error == WSAEWOULDBLOCK) {
            fd_set writeSet;
            FD_ZERO(&writeSet);
            FD_SET(s, &writeSet);
            timeval tv{0, 100000};
            const int selected = select(0, nullptr, &writeSet, nullptr, &tv);
            if (selected > 0) continue;
            if (selected == 0 && ++stalls < 20) continue;
        }
        return false;
    }
    return true;
}

} // namespace

Engine::~Engine() {
    stop();
}

bool Engine::start(HWND notifyWindow) {
    if (thread_.joinable()) return true;
    notify_ = notifyWindow;
    stop_.store(false);
    reconnectRequested_.store(false);

    WSADATA wsa{};
    if (WSAStartup(MAKEWORD(2, 2), &wsa) != 0) return false;
    wakeEvent_ = CreateEventW(nullptr, FALSE, FALSE, nullptr);
    if (!wakeEvent_) {
        WSACleanup();
        return false;
    }
    thread_ = std::thread(&Engine::run, this);
    if (!thread_.joinable()) {
        CloseHandle(wakeEvent_);
        wakeEvent_ = nullptr;
        WSACleanup();
        return false;
    }
    return true;
}

void Engine::stop() {
    if (!thread_.joinable()) return;
    stop_.store(true);
    reconnectRequested_.store(true);
    cv_.notify_all();
    if (wakeEvent_) SetEvent(wakeEvent_);
    thread_.join();
    if (wakeEvent_) {
        CloseHandle(wakeEvent_);
        wakeEvent_ = nullptr;
    }
    WSACleanup();
}

Snapshot Engine::snapshot() const {
    Snapshot out;
    std::lock_guard<std::mutex> lock(mutex_);
    out.link = link_;
    out.devicePresent = devicePresent_;
    out.btConnected = btConnected_;
    out.probed = probed_;
    out.deviceName = deviceName_;
    out.address = address_;
    out.status = status_;
    out.state = state_;
    return out;
}

void Engine::reconnect() {
    reconnectRequested_.store(true);
    cv_.notify_all();
    if (wakeEvent_) SetEvent(wakeEvent_);
}

void Engine::sendSetting(c30::CmdId target, std::vector<uint8_t> payload) {
    Request request;
    request.cmd = target;
    request.optimistic = true;
    request.payload = std::move(payload);
    {
        std::lock_guard<std::mutex> lock(mutex_);
        pending_.push_back(std::move(request));
    }
    if (wakeEvent_) SetEvent(wakeEvent_);
}

void Engine::sendCustomKey(int gesture, int action) {
    Request request;
    request.cmd = c30::CMD_CUSTOM_KEYS;
    request.optimistic = true;
    request.payload = {static_cast<uint8_t>(gesture), static_cast<uint8_t>(action)};
    {
        std::lock_guard<std::mutex> lock(mutex_);
        pending_.push_back(std::move(request));
    }
    if (wakeEvent_) SetEvent(wakeEvent_);
}

void Engine::resetCustomKeys() {
    Request request;
    request.cmd = c30::CMD_RESET_CUSTOM_KEYS;
    request.optimistic = false;
    {
        std::lock_guard<std::mutex> lock(mutex_);
        pending_.push_back(std::move(request));
    }
    if (wakeEvent_) SetEvent(wakeEvent_);
}

void Engine::applyEq(int mode, const std::array<int, c30::kEqBands>& gains) {
    Request request;
    request.isEq = true;
    c30::appendEqFrames(request.frames, mode, gains);
    {
        std::lock_guard<std::mutex> lock(mutex_);
        eqMode_ = mode;
        eqGains_ = gains;
        pending_.push_back(std::move(request));
    }
    if (wakeEvent_) SetEvent(wakeEvent_);
}

void Engine::postState() {
    if (notify_) PostMessageW(notify_, kMsgState, 0, 0);
}

bool Engine::setLinkLocked(LinkState link, bool devicePresent, bool btConnected, const std::wstring& status, const std::wstring& address) {
    bool changed = link_ != link || devicePresent_ != devicePresent || btConnected_ != btConnected || status_ != status;
    if (!address.empty() && address_ != address) changed = true;
    link_ = link;
    devicePresent_ = devicePresent;
    btConnected_ = btConnected;
    status_ = status;
    if (!address.empty()) address_ = address;
    return changed;
}

bool Engine::waitInterruptible(int milliseconds) {
    std::unique_lock<std::mutex> lock(mutex_);
    cv_.wait_for(lock, std::chrono::milliseconds(milliseconds), [this] {
        return stop_.load() || reconnectRequested_.load();
    });
    return stop_.load();
}

void Engine::applyOptimisticLocked(c30::CmdId cmd, const std::vector<uint8_t>& payload) {
    if (payload.empty()) return;
    const int value = payload[0];
    switch (cmd) {
    case c30::CMD_ANC_MODE: state_.ancMode = value; break;
    case c30::CMD_ANC_LEVEL:
        for (c30::Level& level : state_.ancLevels) level.active = level.code == value;
        break;
    case c30::CMD_ENV_ADAPTIVE: state_.envAdaptive = value != 0 ? 1 : 0; break;
    case c30::CMD_GAME_MODE: state_.gameMode = value != 0 ? 1 : 0; break;
    case c30::CMD_MULTIPOINT: state_.multipoint = value != 0 ? 1 : 0; break;
    case c30::CMD_LDAC: state_.ldac = value != 0 ? 1 : 0; break;
    case c30::CMD_TOUCH_DISABLED: state_.touchDisabled = value != 0 ? 1 : 0; break;
    case c30::CMD_PROMPT_VOLUME: state_.promptVolume = std::clamp(value, 0, 100); break;
    case c30::CMD_MOVIE_MODE: state_.movieMode = value != 0 ? 1 : 0; break;
    case c30::CMD_WATER_DRAIN: state_.waterDrain = value != 0 ? 1 : 0; break;
    case c30::CMD_FIND_LEFT: state_.findLeft = value != 0 ? 1 : 0; break;
    case c30::CMD_FIND_RIGHT: state_.findRight = value != 0 ? 1 : 0; break;
    case c30::CMD_CUSTOM_KEYS:
        if (payload.size() >= 2 && payload[0] >= 1 && payload[0] <= 8) {
            state_.keyAction[payload[0]] = payload[1];
        }
        break;
    default:
        return;
    }
    state_.supported[cmd] = true;
}

void Engine::drainRequests(std::deque<c30::Frame>& outQueue, unsigned long long readbackAt[], bool readbackArmed[]) {
    std::vector<Request> requests;
    {
        std::lock_guard<std::mutex> lock(mutex_);
        requests.swap(pending_);
    }
    if (requests.empty()) return;

    for (const Request& request : requests) {
        if (request.isEq) {
            outQueue.insert(outQueue.end(), request.frames.begin(), request.frames.end());
            continue;
        }
        const c30::CmdSpec& cmdSpec = c30::spec(request.cmd);
        if (cmdSpec.set == 0) continue;

        if (request.optimistic) {
            {
                std::lock_guard<std::mutex> lock(mutex_);
                applyOptimisticLocked(request.cmd, request.payload);
            }
            postState();
        }
        outQueue.push_back(c30::makeFrame(cmdSpec.set, request.payload));

        int readBack = -1;
        if (request.cmd == c30::CMD_RESET_CUSTOM_KEYS) readBack = c30::CMD_CUSTOM_KEYS;
        else if (cmdSpec.get != 0) readBack = static_cast<int>(request.cmd);
        if (readBack >= 0) {
            readbackArmed[readBack] = true;
            readbackAt[readBack] = GetTickCount64() + c30::kReadBackMs;
        }
    }
}

void Engine::scheduleReadbacks(std::deque<c30::Frame>& outQueue, unsigned long long readbackAt[], bool readbackArmed[]) {
    const unsigned long long now = GetTickCount64();
    for (int i = 0; i < c30::CMD_COUNT; ++i) {
        if (!readbackArmed[i] || now < readbackAt[i]) continue;
        readbackArmed[i] = false;
        const uint16_t getCommand = c30::spec(static_cast<c30::CmdId>(i)).get;
        if (getCommand != 0) outQueue.push_back(c30::makeFrame(getCommand));
    }
}

void Engine::run() {
    c30::FrameParser parser;
    FoundDevice found;
    bool haveDevice = false;
    bool wereBtConnected = false;
    bool popupShown = false;

    while (!stop_.load()) {
        const bool forced = reconnectRequested_.exchange(false);

        if (haveDevice) {
            bool connected = false;
            std::wstring name;
            if (!queryC30(found.address, connected, &name)) {
                haveDevice = false;
                continue;
            }
            found.connected = connected;
            if (!name.empty()) found.name = name;
        } else {
            FoundDevice candidate;
            if (findC30(candidate)) {
                found = candidate;
                haveDevice = true;
            } else {
                bool changed = false;
                {
                    std::lock_guard<std::mutex> lock(mutex_);
                    changed = setLinkLocked(LinkState::Disconnected, false, false,
                                            L"Looking for paired SOUNDPEATS C30\u2026", L"");
                }
                if (changed) postState();
                if (!forced) waitInterruptible(2200);
                continue;
            }
        }

        if (!found.connected) {
            wereBtConnected = false;
            popupShown = false;
            bool changed = false;
            {
                std::lock_guard<std::mutex> lock(mutex_);
                changed = setLinkLocked(LinkState::Disconnected, true, false,
                                        L"Waiting for the earbuds to connect\u2026", formatAddress(found.address));
            }
            if (changed) postState();
            if (!forced) waitInterruptible(900);
            continue;
        }

        if (!wereBtConnected) {
            wereBtConnected = true;
            popupShown = false;
        }

        const std::wstring addressText = formatAddress(found.address);
        if (!popupShown) {
            popupShown = true;
            {
                std::lock_guard<std::mutex> lock(mutex_);
                link_ = LinkState::Connecting;
                devicePresent_ = true;
                btConnected_ = true;
                deviceName_ = found.name.empty() ? kC30Name : found.name;
                address_ = addressText;
                status_ = L"Opening the control channel\u2026";
            }
            postState();
            if (notify_) PostMessageW(notify_, kMsgConnected, 0, 0);
        } else {
            bool changed = false;
            {
                std::lock_guard<std::mutex> lock(mutex_);
                changed = setLinkLocked(LinkState::Connecting, true, true,
                                        L"Opening the control channel\u2026", addressText);
            }
            if (changed) postState();
        }

        int openError = 0;
        SOCKET socket = openRfcomm(found.address, &openError, stop_);
        if (stop_.load()) {
            if (socket != INVALID_SOCKET) closesocket(socket);
            break;
        }
        if (socket == INVALID_SOCKET) {
            bool changed = false;
            {
                std::lock_guard<std::mutex> lock(mutex_);
                changed = setLinkLocked(LinkState::Unavailable, true, true,
                                        L"Bluetooth is connected, but the control channel is busy. If your phone is using the earbuds, close its app.",
                                        addressText);
            }
            if (changed) postState();
            if (!forced) waitInterruptible(1800);
            continue;
        }

        int startEqMode = 0;
        std::array<int, c30::kEqBands> startEqGains{};
        {
            std::lock_guard<std::mutex> lock(mutex_);
            state_ = c30::State{};
            link_ = LinkState::Connected;
            devicePresent_ = true;
            btConnected_ = true;
            deviceName_ = found.name.empty() ? kC30Name : found.name;
            address_ = addressText;
            probed_ = false;
            status_ = L"Connected";
            startEqMode = eqMode_;
            startEqGains = eqGains_;
            pending_.clear();
        }
        postState();

        parser.reset();
        std::deque<c30::Frame> outQueue;
        for (c30::Frame& frame : c30::onConnectProbes()) outQueue.push_back(std::move(frame));
        if (startEqMode >= 0) {
            std::vector<c30::Frame> eqFrames;
            c30::appendEqFrames(eqFrames, startEqMode, startEqGains);
            outQueue.insert(outQueue.end(), eqFrames.begin(), eqFrames.end());
        }

        unsigned long long readbackAt[c30::CMD_COUNT] = {};
        bool readbackArmed[c30::CMD_COUNT] = {};
        unsigned long long nextSendAt = 0;
        const unsigned long long probeDoneAt = GetTickCount64() +
                                               static_cast<unsigned long long>(outQueue.size()) * c30::kConnectingGapMs + 900;
        bool probedLocal = false;

        WSAEVENT socketEvent = WSACreateEvent();
        bool linkOpen = socketEvent != WSA_INVALID_EVENT;
        if (linkOpen && WSAEventSelect(socket, socketEvent, FD_READ | FD_CLOSE) == SOCKET_ERROR) linkOpen = false;

        while (linkOpen && !stop_.load()) {
            if (reconnectRequested_.exchange(false)) break;

            drainRequests(outQueue, readbackAt, readbackArmed);
            unsigned long long now = GetTickCount64();
            scheduleReadbacks(outQueue, readbackAt, readbackArmed);

            if (!probedLocal && now >= probeDoneAt) {
                probedLocal = true;
                {
                    std::lock_guard<std::mutex> lock(mutex_);
                    probed_ = true;
                }
                postState();
            }

            if (!outQueue.empty() && now >= nextSendAt) {
                const std::vector<uint8_t> bytes = c30::serializeFrame(outQueue.front());
                if (!sendAll(socket, bytes)) {
                    linkOpen = false;
                    break;
                }
                outQueue.pop_front();
                nextSendAt = GetTickCount64() + c30::kConnectingGapMs;
            }

            now = GetTickCount64();
            DWORD timeout = INFINITE;
            if (!outQueue.empty()) {
                const unsigned long long remaining = nextSendAt > now ? nextSendAt - now : 0;
                timeout = static_cast<DWORD>(std::min<unsigned long long>(remaining, 60000));
            } else if (!probedLocal) {
                const unsigned long long remaining = probeDoneAt > now ? probeDoneAt - now : 0;
                timeout = static_cast<DWORD>(std::min<unsigned long long>(remaining, 60000));
            }
            for (int i = 0; i < c30::CMD_COUNT; ++i) {
                if (!readbackArmed[i]) continue;
                const unsigned long long remaining = readbackAt[i] > now ? readbackAt[i] - now : 0;
                const DWORD candidate = static_cast<DWORD>(std::min<unsigned long long>(remaining, 60000));
                if (timeout == INFINITE || candidate < timeout) timeout = candidate;
            }

            HANDLE handles[2] = {wakeEvent_, socketEvent};
            const DWORD waited = WaitForMultipleObjects(2, handles, FALSE, timeout);
            if (waited == WAIT_OBJECT_0) {
                continue;
            }
            if (waited == WAIT_TIMEOUT) {
                continue;
            }
            if (waited != WAIT_OBJECT_0 + 1) {
                linkOpen = false;
                break;
            }

            WSANETWORKEVENTS networkEvents{};
            if (WSAEnumNetworkEvents(socket, socketEvent, &networkEvents) == SOCKET_ERROR) {
                linkOpen = false;
                break;
            }
            bool closed = (networkEvents.lNetworkEvents & FD_CLOSE) != 0;
            if ((networkEvents.lNetworkEvents & FD_READ) != 0) {
                while (true) {
                    uint8_t buffer[1024];
                    const int received = recv(socket, reinterpret_cast<char*>(buffer), sizeof(buffer), 0);
                    if (received > 0) {
                        parser.feed(buffer, static_cast<size_t>(received), [&](const c30::Frame& frame) {
                            bool changed = false;
                            {
                                std::lock_guard<std::mutex> lock(mutex_);
                                const int id = c30::decodeReply(frame.vendor, frame.command, frame.payload.data(),
                                                                frame.payload.size(), state_);
                                if (id >= 0) {
                                    changed = true;
                                    if (id < c30::CMD_COUNT) readbackArmed[id] = false;
                                }
                            }
                            if (changed) postState();
                        });
                        continue;
                    }
                    if (received == 0) {
                        closed = true;
                        break;
                    }
                    const int error = WSAGetLastError();
                    if (error == WSAEWOULDBLOCK) break;
                    closed = true;
                    break;
                }
            }
            if (closed) {
                linkOpen = false;
                break;
            }
        }

        if (socketEvent != WSA_INVALID_EVENT) {
            WSAEventSelect(socket, nullptr, 0);
            WSACloseEvent(socketEvent);
        }
        closesocket(socket);
        if (stop_.load()) break;

        {
            std::lock_guard<std::mutex> lock(mutex_);
            link_ = LinkState::Unavailable;
            probed_ = true;
            status_ = L"The control channel closed. Reconnecting\u2026";
        }
        postState();
        waitInterruptible(350);
    }
}
