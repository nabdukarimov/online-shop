#!/usr/bin/env bash
# PreToolUse (Bash): commit/push va qaytarib bo'lmaydigan buyruqlarni bloklaydi.
# Ishlatish: guard-bash.sh [--read-only]
source "$(dirname "$0")/_lib.sh"

cmd="$(json '.tool_input.command')"
[ -z "$cmd" ] && exit 0

# CLAUDE.md: commit faqat foydalanuvchi so'raganda yoki tasdiqlaganda.
if printf '%s' "$cmd" | grep -Eq '(^|[;&|[:space:]])git[[:space:]]+(commit|push|reset[[:space:]]+--hard|clean|rebase|checkout[[:space:]]+--|restore)([[:space:]]|$)'; then
  block "BLOKLANDI: '$cmd' — commit/push va tarixni o'zgartirish faqat asosiy sessiyada, foydalanuvchi tasdig'i bilan qilinadi."
fi

if printf '%s' "$cmd" | grep -Eq 'rm[[:space:]]+-[a-zA-Z]*r[a-zA-Z]*f|rm[[:space:]]+-[a-zA-Z]*f[a-zA-Z]*r|docker[[:space:]]+(compose[[:space:]]+down[[:space:]].*-v|volume[[:space:]]+rm|system[[:space:]]+prune)|DROP[[:space:]]+(TABLE|DATABASE)'; then
  block "BLOKLANDI: '$cmd' — ma'lumot yoki fayllarni qaytarib bo'lmaydigan o'chirish. Kerak bo'lsa foydalanuvchidan so'rang."
fi

if [ "$1" = "--read-only" ]; then
  if printf '%s' "$cmd" | grep -Eq '(^|[;&|[:space:]])(rm|mv|cp|touch|mkdir|tee|sed[[:space:]]+-i|chmod|npm|pip|mvn|mvnw|gradle|flutter[[:space:]]+(pub|create)|docker)([[:space:]]|$)|>[^&]'; then
    block "BLOKLANDI: '$cmd' — bu agent faqat o'qiydi (git diff/log/show, ls, cat, grep)."
  fi
fi
exit 0
