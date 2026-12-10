#!/usr/bin/env bash
# Hook hodisasini lokal Agent Office serveriga yuboradi (tools/agent-office).
# Ishlatish: office-notify.sh [agent-nomi]   — agent nomisiz: "auto" (loyiha hook'i).
# Server ishlamasa jim o'tadi: hech qachon bloklamaydi va xato qaytarmaydi.
port="${OFFICE_PORT:-4555}"
agent="${1:-auto}"
command -v curl >/dev/null 2>&1 || exit 0
curl -s -m 1 -o /dev/null -X POST -H 'Content-Type: application/json' \
  --data-binary @- "http://127.0.0.1:${port}/event?agent=${agent}&kind=hook" 2>/dev/null
exit 0
