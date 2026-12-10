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

block() { echo "$1" >&2; exit 2; }
