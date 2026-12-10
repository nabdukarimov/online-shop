# Agent Office

Claude Code agentlarini (`.claude/agents/`) brauzerda jonli kuzatish: har agent o'z xonasida, hozirgi qadami, hook bloklari, faoliyat lentasi va `SKILL.md` bosqichlari boardi.

Bu loyiha funksiyasi emas — dasturchi uchun yordamchi vosita.

## Ishga tushirish

Claude Code **o'z kompyuteringizda** ishlashi kerak (hook'lar `localhost` ga yuboradi).

```bash
java tools/agent-office/AgentOffice.java
```

Brauzerda: <http://localhost:4555>. Keyin shu papkada Claude Code'ni ishga tushiring va ish bering.

- Port: `OFFICE_PORT` (standart `4555`), hook'lar ham shu o'zgaruvchini o'qiydi.
- Talablar: JDK 21 (alohida kutubxona yo'q), `curl`, `jq` (hook'lar uchun).
- Server faqat `127.0.0.1` ga bog'lanadi.

## Qanday ishlaydi

| Manba | Nima yuboradi |
|---|---|
| `.claude/settings.json` | `UserPromptSubmit`, `PreToolUse`, `SubagentStart`, `SubagentStop`, `Stop` → `office-notify.sh` |
| har agentning `hooks:` bloki | `PreToolUse` → `office-notify.sh <agent-nomi>` (chaqiruv qaysi agentniki ekanini aniq aytadi) |
| `.claude/hooks/_lib.sh` → `block()` | hook amalni bloklaganda sababi |

`AgentOffice.java` hodisalarni o'zgartirmasdan saqlaydi (oxirgi 2000 ta) va `/stream` (SSE) orqali uzatadi; holatni `index.html` hisoblaydi.
Server ishlamasa, hook'lar jim o'tadi — Claude Code ishiga ta'sir qilmaydi.
