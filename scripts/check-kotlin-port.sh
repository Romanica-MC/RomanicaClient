#!/usr/bin/env bash
set -euo pipefail

# Guard for issue #2: main sources are Kotlin; only thin Java mixin shims remain.
# Lombok must not be used or wired into the build.

fail=0

if grep -R -n "freefair.lombok\|plugin.lombok" --include='*.gradle' --include='*.gradle.kts' .; then
  echo "FAIL: Lombok plugin still referenced in Gradle build files" >&2
  fail=1
fi

if grep -R -nE "^[[:space:]]*@(Getter|Setter|Data|Builder|Slf4j|RequiredArgsConstructor|AllArgsConstructor|NoArgsConstructor|Value|Log)\b" --include='*.java' --include='*.kt' .; then
  echo "FAIL: Lombok annotations still present in sources" >&2
  fail=1
fi

# Main Java sources are allowed only as thin mixin shims.
while IFS= read -r -d '' f; do
  case "$f" in
    */src/main/java/*) ;;
    *) continue ;;
  esac
  case "$f" in
    */mixin/*.java|*/bridge/mixin/*/*.java) ;;
    *)
      echo "FAIL: non-shim Java main source: $f" >&2
      fail=1
      ;;
  esac
done < <(find . -path ./.git -prune -o -type f -name '*.java' -print0)

if [ "$fail" -ne 0 ]; then
  exit 1
fi

echo "Kotlin port checks passed"