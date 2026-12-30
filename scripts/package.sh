#!/usr/bin/env bash
# ByConity辅助 打包脚本：JDK 26 jlink + jpackage，无 --win-console，专属图标
# OpenJFX Windows SDK 不含 jmods，因此用本机 jmod 从模块化 jar 现场生成 jmods 并附带原生 DLL 后交给 jlink。
#
# 输出布局（release/）：
#   ByConity辅助.exe             免安装版主程序，双击直接启动应用（推荐）
#   app/  runtime/               免安装版运行所需目录
#   installer/ByConity辅助-安装器.exe  可选安装器（创建开始菜单/桌面快捷方式）
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

MODE="${1:-all}"   # all | app-image | exe | runtime

if [[ -z "${JAVA_HOME:-}" || ! -x "$JAVA_HOME/bin/jpackage.exe" ]]; then
  echo "错误：未找到 JDK，请设置 JAVA_HOME 指向 JDK 安装目录。" >&2
  exit 1
fi
JDK="$JAVA_HOME"

JFX_HOME=""
for d in "$ROOT"/.tools/javafx-sdk/*/; do
  if [[ -f "$d/lib/javafx.controls.jar" ]]; then
    JFX_HOME="${d%/}"
    break
  fi
done
[[ -n "$JFX_HOME" ]] || { echo "错误：未找到 JavaFX SDK" >&2; exit 1; }

if [[ ! -f "$ROOT/build/ByConityAssistant.jar" ]]; then
  bash "$ROOT/scripts/build.sh"
fi

# 1. 准备 JavaFX jmods
JMODS="$JFX_HOME/jmods"
if [[ ! -d "$JMODS" ]]; then
  JMODS="$ROOT/build/jfx-jmods"
  JFX_LIBS="$ROOT/build/jfx-libs"
  rm -rf "$JMODS" "$JFX_LIBS"
  mkdir -p "$JMODS" "$JFX_LIBS"
  # 仅复制 JavaFX 专属 DLL，排除 JDK 已提供的 UCRT/VC 运行库，避免 jlink 重复资源
  for f in "$JFX_HOME/bin/"*.dll; do
    n="$(basename "$f")"
    case "$n" in
      api-ms-win-*|ucrtbase.dll|vcruntime140*.dll|msvcp140*.dll) ;;
      *) cp "$f" "$JFX_LIBS/" ;;
    esac
  done
  "$JDK/bin/jmod.exe" create --class-path "$JFX_HOME/lib/javafx.base.jar" --compress zip-6 "$JMODS/javafx.base.jmod"
  "$JDK/bin/jmod.exe" create --class-path "$JFX_HOME/lib/javafx.graphics.jar" --libs "$JFX_LIBS" --compress zip-6 "$JMODS/javafx.graphics.jmod"
  "$JDK/bin/jmod.exe" create --class-path "$JFX_HOME/lib/javafx.controls.jar" --compress zip-6 "$JMODS/javafx.controls.jmod"
fi

# 2. jlink 精简运行时
RUNTIME="$ROOT/build/runtime"
echo "[1/3] 使用 jlink 生成精简运行时（含 JavaFX）..."
rm -rf "$RUNTIME"
"$JDK/bin/jlink.exe" --module-path "$(cygpath -m "$JMODS")" \
  --add-modules java.base,java.desktop,java.logging,java.prefs,java.net.http,jdk.crypto.ec,jdk.crypto.mscapi,javafx.base,javafx.graphics,javafx.controls \
  --output "$RUNTIME" --strip-debug --compress zip-6 --no-header-files --no-man-pages

if [[ "$MODE" == "runtime" ]]; then
  echo "仅生成运行时：$RUNTIME"
  exit 0
fi

APPDIR="$ROOT/build/appinput"
rm -rf "$APPDIR"
mkdir -p "$APPDIR"
cp "$ROOT/build/ByConityAssistant.jar" "$APPDIR/"

ICON="$ROOT/src/main/resources/icons/byconity.ico"
[[ -f "$ICON" ]] || { echo "错误：缺少专属图标 $ICON" >&2; exit 1; }

# WiX v3（用于 --type exe）加入 PATH；使用 POSIX 路径让 Git Bash 正确转换为 Windows PATH
if [[ -f "$ROOT/.tools/wix/candle.exe" && -f "$ROOT/.tools/wix/light.exe" ]]; then
  export PATH="$ROOT/.tools/wix:$PATH"
fi

COMMON=(
  --name "ByConity辅助"
  --app-version "1.0.0"
  --vendor "ByConityStudy"
  --description "ByConity SQL 离线学习辅助工具"
  --input "$(cygpath -m "$APPDIR")"
  --main-jar "ByConityAssistant.jar"
  --main-class "com.byconity.assistant.Main"
  --icon "$(cygpath -m "$ICON")"
  --runtime-image "$(cygpath -m "$RUNTIME")"
  --dest "$(cygpath -m "$ROOT/release")"
)

build_portable() {
  echo "[2/3] 生成免安装版（双击 release/ByConity辅助.exe 直接启动，无 --win-console）..."
  local tmp="$ROOT/build/portable-stage"
  TMP_STAGE="$tmp" python -c "import os,shutil; shutil.rmtree(os.environ['TMP_STAGE'], ignore_errors=True)"
  "$JDK/bin/jpackage.exe" --type app-image "${COMMON[@]}" --dest "$(cygpath -m "$tmp")"

  # 将 app-image 内容平铺到 release/ 根目录，使根目录 exe 成为可直接启动的应用
  RELEASE_DIR="$(cygpath -m "$ROOT/release")" STAGE_DIR="$(cygpath -m "$tmp/ByConity辅助")" python -c "
import os, shutil
rel, stage = os.environ['RELEASE_DIR'], os.environ['STAGE_DIR']
os.makedirs(rel, exist_ok=True)
for name in ('ByConity辅助.exe', 'app', 'runtime'):
    src = os.path.join(stage, name)
    dst = os.path.join(rel, name)
    if os.path.isdir(dst): shutil.rmtree(dst)
    elif os.path.exists(dst): os.remove(dst)
    if os.path.isdir(src): shutil.move(src, dst)
    else: shutil.move(src, dst)
shutil.rmtree(os.path.dirname(stage), ignore_errors=True)
"
}

build_installer() {
  echo "[2/3] 生成安装器（release/installer/ByConity辅助-安装器.exe，无 --win-console）..."
  local out="$ROOT/release/installer"
  mkdir -p "$out"
  "$JDK/bin/jpackage.exe" --type exe "${COMMON[@]}" --dest "$(cygpath -m "$out")" \
    --win-menu --win-shortcut --win-dir-chooser --win-per-user-install
  if [[ -f "$out/ByConity辅助-1.0.0.exe" ]]; then
    mv -f "$out/ByConity辅助-1.0.0.exe" "$out/ByConity辅助-安装器.exe"
  elif [[ -f "$out/ByConity辅助.exe" ]]; then
    mv -f "$out/ByConity辅助.exe" "$out/ByConity辅助-安装器.exe"
  fi
}

case "$MODE" in
  all|app-image) build_portable ;;
esac
case "$MODE" in
  all|exe) build_installer ;;
esac

echo "[3/3] 打包完成，输出目录：$ROOT/release"
ls -la "$ROOT/release"
ls -la "$ROOT/release/installer" 2>/dev/null || true
