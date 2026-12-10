#!/usr/bin/env bash
# PostToolUse (Write|Edit|MultiEdit): token SharedPreferences'da saqlanmasligi kerak.
source "$(dirname "$0")/_lib.sh"

file="$(json '.tool_input.file_path')"
[ -z "$file" ] || [ ! -f "$file" ] && exit 0
case "$file" in *.dart) ;; *) exit 0 ;; esac

if grep -Eq 'SharedPreferences' "$file" && grep -Eqi 'token' "$file"; then
  block "OGOHLANTIRISH: $(rel_path "$file") — token SharedPreferences'da saqlanayotganga o'xshaydi. Token faqat flutter_secure_storage orqali saqlanadi (US-4.12)."
fi
exit 0
