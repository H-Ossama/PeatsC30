#include <windows.h>
#include <objbase.h>
#include <gdiplus.h>
#include <shellapi.h>

#include <string>

#include "engine.h"
#include "protocol.h"
#include "settings.h"
#include "ui.h"

namespace {

using SetProcessDpiAwarenessContextFn = BOOL(WINAPI*)(DPI_AWARENESS_CONTEXT);
using SetProcessDpiAwarenessFn = HRESULT(WINAPI*)(int);

void enableDpiAwareness() {
    HMODULE user32 = GetModuleHandleW(L"user32.dll");
    if (user32) {
        auto setContext = reinterpret_cast<SetProcessDpiAwarenessContextFn>(
            GetProcAddress(user32, "SetProcessDpiAwarenessContext"));
        if (setContext) {
            if (setContext(DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2)) return;
            if (setContext(DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE)) return;
        }
    }
    HMODULE shcore = LoadLibraryW(L"shcore.dll");
    if (shcore) {
        auto setAwareness = reinterpret_cast<SetProcessDpiAwarenessFn>(GetProcAddress(shcore, "SetProcessDpiAwareness"));
        if (setAwareness && SUCCEEDED(setAwareness(2))) return;
    }
    SetProcessDPIAware();
}

bool hasArg(const wchar_t* wanted) {
    int argc = 0;
    LPWSTR* argv = CommandLineToArgvW(GetCommandLineW(), &argc);
    if (!argv) return false;
    bool found = false;
    for (int i = 1; i < argc; ++i) {
        if (_wcsicmp(argv[i], wanted) == 0) {
            found = true;
            break;
        }
    }
    LocalFree(argv);
    return found;
}

} // namespace

int WINAPI wWinMain(HINSTANCE instance, HINSTANCE, PWSTR, int) {
    enableDpiAwareness();

    HANDLE mutex = CreateMutexW(nullptr, TRUE, L"Local\\PeatsC30NativeSingleInstance");
    if (mutex && GetLastError() == ERROR_ALREADY_EXISTS) {
        if (HWND existing = FindWindowW(kMainWindowClass, nullptr)) {
            PostMessageW(existing, hasArg(L"--exit") ? kMsgExit : kMsgShowMain, 0, 0);
        }
        CloseHandle(mutex);
        return 0;
    }
    if (hasArg(L"--exit")) {
        if (mutex) {
            ReleaseMutex(mutex);
            CloseHandle(mutex);
        }
        return 0;
    }

    Gdiplus::GdiplusStartupInput input;
    ULONG_PTR token = 0;
    if (Gdiplus::GdiplusStartup(&token, &input, nullptr) != Gdiplus::Ok) {
        if (mutex) CloseHandle(mutex);
        return 1;
    }

    int exitCode = 0;
    {
        Settings settings;
        settings.load();
        Engine engine;
        AppUi ui(engine, settings);
        if (!ui.create(instance)) {
            exitCode = 1;
        } else {
            engine.applyEq(settings.clampedEqMode(), settings.customGains);
            if (!engine.start(ui.mainWindow())) {
                MessageBoxW(nullptr, L"Could not start the Bluetooth worker.", L"SOUNDPEATS C30",
                            MB_ICONERROR | MB_OK);
                ui.shutdown();
                exitCode = 1;
            } else {
                if (!hasArg(L"--tray")) ui.showMain();
                MSG message{};
                while (GetMessageW(&message, nullptr, 0, 0) > 0) {
                    TranslateMessage(&message);
                    DispatchMessageW(&message);
                }
                engine.stop();
                ui.shutdown();
            }
        }
    }

    Gdiplus::GdiplusShutdown(token);
    if (mutex) {
        ReleaseMutex(mutex);
        CloseHandle(mutex);
    }
    return exitCode;
}
