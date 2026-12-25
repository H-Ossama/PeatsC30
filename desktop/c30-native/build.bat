@echo off
setlocal
cd /d "%~dp0"

set "VCVARS=C:\Program Files (x86)\Microsoft Visual Studio\18\BuildTools\VC\Auxiliary\Build\vcvars64.bat"
if not exist "%VCVARS%" (
  echo Could not find vcvars64.bat at "%VCVARS%".
  exit /b 1
)
call "%VCVARS%" >nul
if errorlevel 1 exit /b 1

if not exist build mkdir build

echo [1/3] Generating resources...
rc /nologo /fo build\app.res src\app.rc
if errorlevel 1 exit /b 1

echo [2/3] Compiling and linking...
cl /nologo /std:c++20 /O2 /MT /EHsc /utf-8 /W4 /I src ^
  /DUNICODE /D_UNICODE /DNOMINMAX /DWIN32_LEAN_AND_MEAN /D_WIN32_WINNT=0x0A00 /DWINVER=0x0A00 ^
  /Fo:build\ /Fe:build\SoundBeatsC30.exe ^
  src\main.cpp src\protocol.cpp src\settings.cpp src\engine.cpp ^
  src\ui.cpp src\ui_draw.cpp src\ui_draw2.cpp src\ui_popup.cpp build\app.res ^
  /link /SUBSYSTEM:WINDOWS /OUT:build\SoundBeatsC30.exe ^
  user32.lib gdi32.lib gdiplus.lib shell32.lib advapi32.lib ole32.lib ^
  ws2_32.lib bthprops.lib dwmapi.lib
if errorlevel 1 exit /b 1

echo [3/3] Done: build\SoundBeatsC30.exe
dir /b build\SoundBeatsC30.exe

