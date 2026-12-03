# Security policy

## Report privately

Please use GitHub's **Security → Report a vulnerability** for this repository when
available. If private reporting is not enabled, open an issue containing only a request
for a private contact channel—no exploit details, credentials, receipts or personal data.
Do not attach private exports or production signing material to a public issue.

Include the affected commit/version, platform, a minimal non-sensitive reproduction,
impact and any mitigation. This is a small independent project: no response-time SLA
or bug bounty is promised. Do not test against other people's data or devices.

## Supported scope

The current development branch and the most recent release are investigated on a
best-effort basis. Preview artifacts are not a promise of production security support.
There is no cloud account/backend in this project. See in-app privacy disclosures for
platform services; currency estimates are bundled and are not fetched online.

## Signing and data

- Production Android keys/passwords belong in offline backups/local ignored files
  or protected GitHub secrets. A lost or changed key can prevent in-place updates.
- Verify APK checksums and the established signing certificate. GitHub download
  location alone does not substitute for signature verification.
- Never uninstall an existing differently signed app as a migration shortcut.
- Exported archives are unencrypted readable copies, not implemented restore backups.
- The browser stores trips, days, rates, settings and receipt photos in IndexedDB when available. Records are
  local to that browser and can be cleared or evicted; IndexedDB is not a backup. If
  private browsing or browser policy blocks IndexedDB, this session falls back to
  memory and its records will not survive a reload.
