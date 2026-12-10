#!/usr/bin/env bash
# Stop (subagent uchun SubagentStop): ish tugashidan oldin kod kompilyatsiya bo'lishini tekshiradi.
# Ishlatish: stop-build-check.sh backend|mobile|bot
source "$(dirname "$0")/_lib.sh"

# Hook ichidan qayta chaqirilgan bo'lsa — cheksiz aylanishning oldini olamiz.
[ "$(json '.stop_hook_active')" = "true" ] && exit 0

dir="$PROJECT_DIR/$1"
[ -d "$dir" ] || exit 0
cd "$dir" || exit 0

run() {
  local out
  if ! out="$("$@" 2>&1)"; then
    block "TEKSHIRUV O'TMADI ($1 / $*): oxirgi qatorlar:
$(printf '%s' "$out" | tail -n 30)
Xatoni tuzatib, keyin ishni yakunlang."
  fi
}

if [ -f pom.xml ]; then
  if [ -x ./mvnw ]; then run ./mvnw -q -DskipTests compile
  elif command -v mvn >/dev/null 2>&1; then run mvn -q -DskipTests compile; fi
elif [ -f build.gradle ] || [ -f build.gradle.kts ]; then
  [ -x ./gradlew ] && run ./gradlew -q compileJava
elif [ -f pubspec.yaml ] && command -v flutter >/dev/null 2>&1; then
  run flutter analyze --no-fatal-infos
fi
exit 0
