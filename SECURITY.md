# Security policy

## Reporting a vulnerability

Please report security issues privately through GitHub Security Advisories for
the public repository. Do not include passwords, API keys, journal content,
attachment URLs or device tokens in a public issue.

Include the affected release, a short description, reproduction steps and
whether the issue involves data exposure, data loss, signature verification,
sync conflicts or an untrusted model/tool boundary.

## Data guarantees

- Journal entries, media, drafts, memories and settings belong in the device's
  private application data, not in source control or release assets.
- Tokens and provider credentials must be stored in the platform keystore or
  credential manager and excluded from backups.
- Self-hosted sync servers listen on `127.0.0.1` by default. Opening a LAN or
  private-network address requires an explicit user action.
- Public releases are built from a clean tagged checkout and verified against
  their published checksum and signing certificate.
- The public edition must not ship personal defaults, including a maintainer
  server, bot, API key, location or sample journal entry.

## Supported releases

Security fixes are applied to the latest public release. When reporting an
issue, state the exact version and build number shown in About.
