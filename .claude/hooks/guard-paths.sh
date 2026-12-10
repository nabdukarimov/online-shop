#!/usr/bin/env bash
# PreToolUse (Write|Edit|MultiEdit): agent faqat o'ziga ruxsat etilgan yo'llarga yozadi.
# Ishlatish: guard-paths.sh 'backend/*' 'docker-compose.yml' ...
source "$(dirname "$0")/_lib.sh"

file="$(json '.tool_input.file_path')"
[ -z "$file" ] && exit 0
rel="$(rel_path "$file")"

# Maxfiy kalitlar faqat foydalanuvchining o'zi yaratadigan .env faylida turadi.
case "$(basename "$rel")" in
  .env|.env.*)
    [ "$(basename "$rel")" != ".env.example" ] && \
      block "BLOKLANDI: '$rel' — haqiqiy .env faylini agent yozmaydi. Namunani .env.example ga yozing."
    ;;
esac

for pattern in "$@"; do
  # shellcheck disable=SC2053
  [[ "$rel" == $pattern ]] && exit 0
done

block "BLOKLANDI: '$rel' bu agentning hududi emas. Ruxsat etilgan: $*. Boshqa papka kerak bo'lsa, tegishli agentga topshiring."
