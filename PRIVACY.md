# Reel Narcotics data and permissions

## Accessibility

The service processes accessible window information on the phone. This can include the app package, UI labels, selected controls, resource IDs and browser address-bar text. These can contain sensitive information. The service can request Back or Home when a rule matches.

The optional Freezer protection checks supported menus for this app during Focus and Nuclear sessions. It can be turned off in Settings. The operating system controls the Accessibility permission.

## Local storage

- App Lock uses the installed app list to display launchable apps and exclude protected functions. Saved rules include the selected package, label, mode and time.
- Preferences store the theme, session and habit settings, pledge, configured key hashes and PIN verification data. The PIN is stored as a salted hash.
- The local SQLite event table stores the timestamp, package, category, confidence and rule ID. The Insights screen displays local summaries. It has no CSV export or reset buttons in this version.
- The Preview build uses its own Android app storage. Removing the preview removes its local data.

## Battery settings

The app can check Android’s battery optimization status and open the system settings list. You decide whether to grant or revoke an exemption.

## Updates

The manifest declares internet and network-state permissions. The GitHub Direct build can contact the configured update service to check versions and download updates. The preview and Play Store variants disable the self-updater. Feed detection and rule evaluation run locally.
