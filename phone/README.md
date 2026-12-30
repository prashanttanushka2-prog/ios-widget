# Motu for phone

The phone side of Motu, made for the Galaxy Z Fold 8 Ultra: a moving scene, voice, lists shared with the Portal, reminders, commute, music and links.

- `web/` is the page. Run `python3 phone/build.py` after changing it, and `node phone/web/parse.test.js` to check spoken commands.
- `app/` is the Android side.
- Lists are shared with the Portal over home Wi-Fi through its Phone remote (address and PIN). Settings can be copied from the Portal's encrypted backup.
- Fonts: Libre Caslon Display and Outfit (SIL Open Font License).
