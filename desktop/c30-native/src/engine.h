// Background Bluetooth/RFCOMM engine. The UI thread never blocks on Bluetooth.
#pragma once

#include <windows.h>

#include <array>
#include <atomic>
#include <condition_variable>
#include <deque>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

#include "protocol.h"

enum class LinkState {
    Disconnected, // earbuds are not connected at the Windows Bluetooth level
    Connecting,   // opening the RFCOMM control channel
    Unavailable,  // Bluetooth connected, but the control channel could not be opened
    Connected,    // control channel open
};

struct Snapshot {
    LinkState link = LinkState::Disconnected;
    bool devicePresent = false;
    bool btConnected = false;
    bool probed = false;
    std::wstring deviceName = L"SOUNDPEATS C30";
    std::wstring address;
    std::wstring status;
    c30::State state;
};

class Engine {
public:
    static constexpr UINT kMsgState = WM_APP + 1;      // posted when the snapshot changes
    static constexpr UINT kMsgConnected = WM_APP + 2;  // posted when the earbuds newly connect

    Engine() = default;
    ~Engine();
    Engine(const Engine&) = delete;
    Engine& operator=(const Engine&) = delete;

    bool start(HWND notifyWindow);
    void stop();

    Snapshot snapshot() const;

    // UI commands. Safe to call from the UI thread at any time.
    void reconnect();
    void sendSetting(c30::CmdId target, std::vector<uint8_t> payload);
    void sendCustomKey(int gesture, int action);
    void resetCustomKeys();
    void applyEq(int mode, const std::array<int, c30::kEqBands>& gains);

private:
    struct Request {
        bool isEq = false;
        bool optimistic = false;
        c30::CmdId cmd = c30::CMD_COUNT;
        std::vector<uint8_t> payload;
        std::vector<c30::Frame> frames;
    };

    void run();
    bool waitInterruptible(int milliseconds);
    void postState();
    bool setLinkLocked(LinkState link, bool devicePresent, bool btConnected, const std::wstring& status, const std::wstring& address);
    void drainRequests(std::deque<c30::Frame>& outQueue, unsigned long long readbackAt[], bool readbackArmed[]);
    void applyOptimisticLocked(c30::CmdId cmd, const std::vector<uint8_t>& payload);
    void scheduleReadbacks(std::deque<c30::Frame>& outQueue, unsigned long long readbackAt[], bool readbackArmed[]);

    HWND notify_ = nullptr;
    HANDLE wakeEvent_ = nullptr;
    std::thread thread_;

    std::atomic<bool> stop_{false};
    std::atomic<bool> reconnectRequested_{false};

    mutable std::mutex mutex_;
    std::condition_variable cv_;

    std::vector<Request> pending_;
    int eqMode_ = 0;
    std::array<int, c30::kEqBands> eqGains_{};

    LinkState link_ = LinkState::Disconnected;
    bool devicePresent_ = false;
    bool btConnected_ = false;
    bool probed_ = false;
    std::wstring deviceName_ = L"SOUNDPEATS C30";
    std::wstring address_;
    std::wstring status_;
    c30::State state_;
};
