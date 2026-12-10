#!/usr/bin/env bash
# Hook skriptlari uchun umumiy yordamchilar.
# Hook stdin orqali JSON oladi: {"tool_name": ..., "tool_input": {...}, ...}
# Chiqish kodi 2 = amal bloklanadi, stderr matni Claude'ga qaytadi.

if ! command -v jq >/dev/null 2>&1; then
  echo "[hook] jq o'rnatilmagan — tekshiruv o'tkazib yuborildi. jq o'rnating." >&2
  exit 0
fi

HOOK_INPUT="$(cat)"
PROJECT_DIR="${CLAUDE_PROJECT_DIR:-$(pwd)}"

json() { printf '%s' "$HOOK_INPUT" | jq -r "$1 // empty"; }

# Fayl yo'lini loyiha ildiziga nisbatan qaytaradi.
rel_path() {
  local p="$1"
  case "$p" in
    "$PROJECT_DIR"/*) p="${p#"$PROJECT_DIR"/}" ;;
  esac
  printf '%s' "${p#./}"
}

# Bloklash: sababni Claude'ga qaytaradi va (server ishlasa) Agent Office'ga ham yuboradi.
block() {
  echo "$1" >&2
  if command -v curl >/dev/null 2>&1; then
    jq -cn --arg m "$1" --argjson h "${HOOK_INPUT:-{\}}" '{message: $m, hook: $h}' 2>/dev/null \
      | curl -s -m 1 -o /dev/null -X POST -H 'Content-Type: application/json' --data-binary @- \
        "http://127.0.0.1:${OFFICE_PORT:-4555}/event?agent=${OFFICE_AGENT:-auto}&kind=block" 2>/dev/null
  fi
  exit 2
}
