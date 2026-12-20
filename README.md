# Xiaomi Notes for the Xiaomi Pad 8 Pro (piano)

| | |
| --- | --- |
| Path | `vendor/xiaomi/piano-xiaomi-notes` |
| Optional | yes |
| Version | 3.3.4.4, HyperOS 4 Global OS4.0.1.0.XPYMIXM |

Stock Notes without a Xiaomi account.

| Local features to test | Disabled by the port |
| --- | --- |
| Handwriting, drawing, local notes | Account, cloud sync, AI |

`notes.mk` rebuilds the APK from `parts/`. A stock-signed Notes must be cleared before updating to this one.

```sh
python3 selfcheck.py
```

## Android file handling and backup

Open UTF-8 text or Markdown files up to 256 KiB, or a PNG, JPEG or WebP
image, from a file manager. **Choose another file** opens the Android
document picker. Notes passes the copy to its existing share screen.
The editor may apply additional length limits. The source stays unchanged.

The manifest uses Android Auto Backup without the MIUI backup agent.
Provider availability, quotas and app signing affect restoration. Verify
a disposable note, attachment and drawing after restore before relying on
backup. Keep separate exports before switching from stock Xiaomi Notes.
