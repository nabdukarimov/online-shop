#!/usr/bin/env bash
# PostToolUse (Write|Edit|MultiEdit): kodga yozib qo'yilgan maxfiy kalitni topadi.
source "$(dirname "$0")/_lib.sh"

file="$(json '.tool_input.file_path')"
[ -z "$file" ] || [ ! -f "$file" ] && exit 0
case "$(basename "$file")" in .env.example) exit 0 ;; esac

if grep -nEi '([0-9]{8,10}:[A-Za-z0-9_-]{35})|((password|secret|jwt[_-]?secret|api[_-]?key|token)[[:space:]]*[:=][[:space:]]*["'"'"'][^"'"'"'$\{]{6,}["'"'"'])' "$file" >/dev/null; then
  lines="$(grep -nEi '([0-9]{8,10}:[A-Za-z0-9_-]{35})|((password|secret|jwt[_-]?secret|api[_-]?key|token)[[:space:]]*[:=][[:space:]]*["'"'"'][^"'"'"'$\{]{6,}["'"'"'])' "$file" | cut -d: -f1 | paste -sd, -)"
  block "OGOHLANTIRISH: $(rel_path "$file") (qatorlar: $lines) — maxfiy kalit kodga yozilganga o'xshaydi. Uni .env dan o'qing (env o'zgaruvchi), .env.example ga esa bo'sh namunani yozing."
fi
exit 0
