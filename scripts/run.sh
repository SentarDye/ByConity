#!/usr/bin/env bash
# 开发期直接运行：必须通过 --module-path 加载项目内 JavaFX SDK，否则会报“缺少 JavaFX 运行时组件”
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [[ -z "${JAVA_HOME:-}" || ! -x "$JAVA_HOME/bin/java.exe" ]]; then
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
[[ -n "$JFX_HOME" ]] || { echo "错误：未找到 JavaFX SDK（.tools/javafx-sdk）" >&2; exit 1; }

if [[ ! -f "$ROOT/build/classes/com/byconity/assistant/Main.class" ]]; then
  bash "$ROOT/scripts/build.sh"
fi

exec "$JDK/bin/java.exe" \
  --module-path "$(cygpath -m "$JFX_HOME/lib")" \
  --add-modules javafx.controls \
  -cp "$(cygpath -m "$ROOT/build/classes");$(cygpath -m "$ROOT/build/resource")" \
  com.byconity.assistant.Main "$@"
