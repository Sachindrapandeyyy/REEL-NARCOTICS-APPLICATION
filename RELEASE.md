# Android distribution

The signed direct APK uses package `com.zenith.focus`. Google Play and preview builds disable self-updates. Production checks [the public manifest](https://reel-narcotics.vercel.app/latest/update.json) on foreground entry and accepts only a higher version code. Android prompts before installation.

## Publish

1. Check the live manifest and GitHub release. Increase both `versionCode` and `versionName` in `app/build.gradle`. Use a fresh version higher than both channels. Edit `ci/release-notes.txt` with one change per line.
2. Run the tests in [README](README.md), commit to main and push the matching tag, for example `git push origin HEAD:refs/heads/main refs/tags/v3.1.0`. A branch push alone only runs CI.
3. Android Release tests both distributions. It restores the signing key from GitHub Actions secrets, builds the direct variant and verifies the package, version code, installer permission and production certificate before uploading anything.
4. The packager publishes the APK and schema 1 manifest to GitHub Releases. Vercel Blob provides a second copy when configured. Check the release assets and the public manifest after publication. The [website repository](https://github.com/Sachindrapandeyyy/REEL-NARCOTICS) maintains the fallback APK, website and screenshots.
5. Compare the file size and SHA-256 of the download with the manifest. Use `apksigner verify --print-certs` to confirm the production SHA-256 certificate fingerprint `9dc4f5de70debcc1e0e897dd521361553688af427da7953bf0566834a3fcdd12`. Test an upgrade from an older signed installation.

## Signing

Configure `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD` as repository secrets. `BLOB_READ_WRITE_TOKEN` is optional. Keep all keys, credentials, environment files and local signing material outside version control. Local builds without signing credentials use a development key and cannot upgrade production installations.

## Recovery

Keep published versioned files unchanged. To restore earlier behavior, revert the faulty code and ship a new signed build with a higher version code. Lowering the manifest version cannot downgrade existing installations.
