#!/bin/sh
# Cross-builds Lumen-Setup.exe on Linux with MinGW. Run from the lumen folder:
#   sh installer/build-on-linux.sh
# Needs: mingw-w64, nsis, and Rust's x86_64-pc-windows-gnu target.
set -eu
T=x86_64-pc-windows-gnu
export CC_x86_64_pc_windows_gnu=x86_64-w64-mingw32-gcc-posix
export CXX_x86_64_pc_windows_gnu=x86_64-w64-mingw32-g++-posix
export CARGO_TARGET_X86_64_PC_WINDOWS_GNU_LINKER=x86_64-w64-mingw32-gcc-posix
cargo build --release --locked --target $T

R=target/$T/release
D=../dist/Lumen
rm -rf "$D"
mkdir -p "$D"
cp $R/ytm-rs.exe "$D/lumen.exe"
cp "$(find $R/build -path '*webview2-com-sys*/out/x64/WebView2Loader.dll' | head -n1)" "$D/"
for dll in libstdc++-6.dll libgcc_s_seh-1.dll libwinpthread-1.dll; do
    src=$($CXX_x86_64_pc_windows_gnu -print-file-name=$dll)
    [ -f "$src" ] || src=/usr/x86_64-w64-mingw32/lib/$dll
    cp "$src" "$D/"
    x86_64-w64-mingw32-strip "$D/$dll"
done
cp LICENSE "$D/LICENSE.txt"
cp NOTICE "$D/NOTICE.txt"
makensis -V2 installer/lumen.nsi
