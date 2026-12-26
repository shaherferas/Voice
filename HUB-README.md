# IntellectualHub • Stage 1
Built on the GPL-licensed Voice audiobook player. All upstream attribution and license files remain. This fork changes the Android package to com.shaherferas.intellectualhub and keeps playback in the original Voice activity. The learning home adds course CRUD, flashcards, skills and study sessions; the Connect tab exports/imports the new learning records as JSON.

## Migration
Copy your own audiobook folders to shared Android storage, then add those folders from the audiobook library. Smart AudioBook Player's private settings and playback offsets are not accessible to this app; use Voice's playback controls to resume the correct chapter. The original audiobook library and settings have their existing Voice features. Only the new learning records are covered by the new learning backup.

## Link the vault
Open Connect → Choose vault folder and select the Obsidian vault root (not its .obsidian folder). The writer produces _LifeHub/IntellectualHub/Index.md and linked record notes plus learning-v1.json. A scan runs every 30 seconds while the app process is alive; select Sync now after a change. The most recent 250 records are included. Course links open the browser; Coursera progress is manual, no scraping or account access. Install ReaderHub and choose the same vault there and in LifeHub.

Generated notes are managed by the writer; put your own notes elsewhere. If a generated file is edited or an app is reinstalled without its sync preferences, the writer refuses to overwrite a conflicting note. Move the conflicted file out of the managed directory and sync again. Removed records disappear from the index and summary; prior note files are retained for safety. Disconnect stops future updates but does not erase the exported files.

## Build
GitHub Actions → IntellectualHub Android; download the preview APK artifact once the build succeeds. No emulator tests or release signing are required. Debug builds are previews; do not uninstall an existing build with data unless you have a backup. APK update signing must be made stable before long-term production use.
