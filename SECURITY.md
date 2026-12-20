# Security Policy

## Scope

Tandem handles sensitive data paths: notifications, call state, health metrics,
and a BLE command channel between a watch and a phone. Please treat
vulnerabilities seriously.

## Reporting

**Do not open public issues for security reports.** Email the maintainer at
security@evoveo.tech (or use GitHub's private vulnerability reporting on this
repository) with:

- What you found and how to reproduce it
- Impact (what an attacker could do)
- Suggested mitigation, if any

We aim to acknowledge reports within 7 days.

## What we look for in contributions

- No credentials, keys, or tokens in source or history.
- BLE payloads must be length-checked before parsing (see `AttributeAssembler`
  and `HealthPacket` for the existing defensive style).
- The GATT command channel must not be expanded to privileged actions
  (payments, account changes) without an explicit design discussion.
- R8/minified builds must not log sensitive payloads — check logcat on a
  release build before shipping.
