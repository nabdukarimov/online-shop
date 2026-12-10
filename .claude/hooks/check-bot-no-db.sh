#!/usr/bin/env bash
# PostToolUse (Write|Edit|MultiEdit): bot bazaga to'g'ridan-to'g'ri ulanmasligi kerak (CLAUDE.md).
source "$(dirname "$0")/_lib.sh"

file="$(json '.tool_input.file_path')"
[ -z "$file" ] || [ ! -f "$file" ] && exit 0
case "$(rel_path "$file")" in bot/*) ;; *) exit 0 ;; esac

if grep -nEi 'jdbc:|postgres(ql)?://|spring-boot-starter-data-jpa|spring-boot-starter-jdbc|org\.postgresql|DB_(HOST|URL|PASSWORD)|SPRING_DATASOURCE' "$file" >/dev/null; then
  block "BLOKLANDI MAZMUNI: $(rel_path "$file") — bot bazaga to'g'ridan-to'g'ri ulanyapti. CLAUDE.md qoidasi: bot faqat backend API orqali ishlaydi. Bazaga ulanishni olib tashlab, backend endpointini chaqiring."
fi
exit 0
