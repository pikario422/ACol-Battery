# K80 fork development

- This fork's install, update and debugging target is `cn.pikario422.acobattery` (ACol电池 K80). Do not switch back to the upstream application ID.
- Keep the isolated runtime directory `/data/adb/acol_battery_k80`, boot entry and IPC/notification identifiers consistent across Java, native code, shell scripts and frontend assets.
- Reuse the local signing key `signing/acol-local.p12`, alias `aco`, with `signing/password-local.txt`. Never commit or expose signing material. If unavailable, ask before creating a replacement key.
- Increment `versionCode` for a new release and update `versionName` in `src/main/AndroidManifest.xml`. Keep the mi badge on the adapted icon.
- `origin` is `https://github.com/pikario422/ACol-Battery.git`. Do not automatically merge upstream changes; handle upstream updates as a separate requested task.
- Java class namespaces remain `cn.astriafr.acobattery`; application ID and Java namespace deliberately differ. Preserve fully qualified manifest component names and the resource compiler's custom package.
