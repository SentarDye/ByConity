#!/usr/bin/env bash
# ByConity辅助 离线编译脚本（仅使用本机 JDK 26 与项目内 .tools/javafx-sdk）
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

# 1. 使用 JAVA_HOME 指向的 JDK，不自动下载/切换 JDK，也不限制版本
if [[ -z "${JAVA_HOME:-}" || ! -x "$JAVA_HOME/bin/javac.exe" ]]; then
  echo "错误：未找到 JDK，请设置 JAVA_HOME 指向 JDK 安装目录。" >&2
  exit 1
fi
JDK="$JAVA_HOME"
JAVA_VER="$("$JDK/bin/java.exe" -version 2>&1 | head -n 1)"
echo "[1/4] 使用 JDK: $JDK ($JAVA_VER)"

# 2. 查找项目内 JavaFX SDK
JFX_HOME=""
for d in "$ROOT"/.tools/javafx-sdk/*/; do
  if [[ -f "$d/lib/javafx.controls.jar" ]]; then
    JFX_HOME="${d%/}"
    break
  fi
done
if [[ -z "$JFX_HOME" ]]; then
  echo "错误：未找到 JavaFX SDK，请检查 $ROOT/.tools/javafx-sdk/" >&2
  exit 1
fi
JFX_LIB="$JFX_HOME/lib"
echo "[2/4] 使用 JavaFX SDK: $JFX_HOME"

# 3. 编译
OUT="$ROOT/build/classes"
NATIVE="$ROOT/build/resource"
rm -rf "$OUT" "$NATIVE"
mkdir -p "$OUT" "$NATIVE"

JFX_LIB_WIN="$(cygpath -m "$JFX_LIB")"
OUT_WIN="$(cygpath -m "$OUT")"
NATIVE_WIN="$(cygpath -m "$NATIVE")"
CP="$JFX_LIB_WIN/*"
mapfile -t SOURCES < <(find "$ROOT/src/main/java" -name "*.java" | sort)
echo "[3/4] 编译 ${#SOURCES[@]} 个 Java 源文件..."
"$JDK/bin/javac.exe" --release 26 -encoding UTF-8 -cp "$CP" -d "$OUT_WIN" "${SOURCES[@]}"

# 4. 复制资源并打包 jar
cp -r "$ROOT/src/main/resources/." "$NATIVE/"
"$JDK/bin/jar.exe" --create --file "$(cygpath -m "$ROOT/build/ByConityAssistant.jar")" -C "$OUT_WIN" . -C "$NATIVE_WIN" .
echo "[4/4] 已生成: $ROOT/build/ByConityAssistant.jar"
