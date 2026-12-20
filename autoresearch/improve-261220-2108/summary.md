# autoresearch:improve — summary

- **Goal:** discover features to bring to Tandem (Galaxy Watch ↔ iPhone bridge)
- **ICP:** Galaxy+iPhone owners; Apple-ecosystem users on Galaxy hardware
- **Iterations:** 25 (deep run; saturation: new searches confirming known items)
- **Insights:** 25 logged — 19 new, 6 extensions, 0 duplicates logged
- **Categories covered:** 5/5 (ICP, competitors, market, UX, revenue)
- **PRDs generated:** 16 (8 must-have, 4 nice-to-have, 4 moonshot)

## Headline findings
1. `reference/galaxios/classic/` already contains MAP/PBAP (Obex, MessageSender,
   Phonebook) — real message replies + contacts without the Shortcuts hack.
2. iOS 26 background-execution fix is worldwide (not EU): companion survives
   force-quit + auto-reconnect — the #1 reliability unlock.
3. EU `AccessoryNotifications` (iOS 26.3+) + Wi-Fi Aware (iOS 26) open replies,
   images, Live Activities, and high-bandwidth watch↔phone links.
4. Siri over HFP (AT+BVRA) and outbound dialing (ATD) are documented and
   verified — voice assistant + dialer parity achievable today.
5. Samsung Health Sensor SDK → sleep stages/HRV/SpO2 → HealthKit writes all
   supported — premium-gated by competitors, free for us.

## Output
- `improvement-plan.md` — tiered + ranked feature plan
- `prd-*.md` — 16 PRDs with MoSCoW, acceptance criteria, risks, open questions
- `research-findings.md` — evidence + citations
- `results.tsv` — iteration log
- `handoff.json` — terminal emitter (no downstream chain)
