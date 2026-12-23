# Suiji

**Suiji is an AI-generated Android checklist app for things you count more than once.** The project owner defined the requirements, selected the design and tested the app in daily use. OpenAI Codex generated the implementation, tests, interactive prototypes, and documentation. The app itself works offline and does not call an AI service.

<p align="center">
  <img src="docs/images/01-随记清单.png" width="31%" alt="Suiji home screen with reusable lists and a meal-prep example">
  <img src="docs/images/02-数量与单位.png" width="31%" alt="Tracking 150 out of 400 grams and toggling the item">
  <img src="docs/images/03-保存与重置.png" width="31%" alt="Separate controls for saving a snapshot and resetting progress">
</p>

The illustrations show the Simplified Chinese interface. The Android app requires Android 10 or newer.

## What makes a checklist reusable?

Imagine packing for a bike race. You have packed four of six energy gels. Check the row and Suiji records all six. Uncheck it and the count returns to four. After the race, keep the packing list and start the next trip with zero items packed.

| Action | What happens |
| --- | --- |
| Tap a count | Enter a quantity directly, or use the plus and minus controls. Long presses repeat. |
| Add a unit | Track grams, milliliters, meters or a custom unit with up to three decimal places. Changing a unit does not convert the quantity. |
| Save a round | Keep a dated snapshot of the list and its progress. The current list stays editable. |
| Reset progress | Clear counts while retaining the latest groups, items, targets and units. Save first if you want a snapshot. |
| Search | Find titles, descriptions and individual items. Completed and active lists have equal priority. |

The app saves progress as you work. You can browse a selected list from a home screen widget and customize colors, light or dark mode, corner radius, font and text size.

## How the project evolved

The first design started with a written brief and three visual directions. Five browser prototypes explored the interaction model before the first native build. Two milestones are preserved as Git tags.

- **v0.1.0** introduced grouped lists, reversible counts, search, local history, home screen widgets, and password-protected exports. A reset also saved the previous round.
- **v0.2.0** came from testing the first build with a grocery list. Buying 400 g of chicken required a unit, and keeping a record did not always mean starting over. This release added decimal quantities and units, separated save from reset, and retained compatibility with older notes and backups.

This repository reconstructs milestones from the retained prototypes and source archives. Its commit dates document the import. The project had no earlier Git history. The examples, requirements and development notes are curated for publication.

## Build and test

Open the repository root in Android Studio. Use JDK 17, Android SDK Platform 35 and Android Build Tools 34.0.0. The Gradle wrapper is included. The first build needs a connection to download dependencies and Robolectric test images.

```sh
# macOS or Linux
./gradlew testDebugUnitTest assembleDebug
```

```powershell
# Windows
.\gradlew.bat testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Debug builds use a different signing key from the distributed APK. Use a separate device or emulator for development. Back up your lists before uninstalling or clearing storage.

The archived native builds passed 17 and 29 automated test executions respectively. The suite covers counting, storage, backup integrity, widgets, and simulated UI interactions on Android 14 and 15. Launcher, lock screen and keyboard behavior still need testing on individual devices.

## Privacy and backups

Suiji requests no Internet permission and disables automatic system backups. Notes and history live in app-private Room storage. The database does not have a separate encryption layer or an app lock. Home screen widgets can reveal item names. When the system identifies a lock screen or an unknown widget host, Suiji shows overall progress only. Lock screen availability depends on the device.

Export notes and history to a password-protected `.sprint` file before changing phones. The password cannot be recovered. Imports add copies and leave existing lists untouched. App settings and search history are excluded. Camera recognition and on-device learning remain ideas for later work.

## Explore the repository

| Path | Contents |
| --- | --- |
| [Requirements](docs/REQUIREMENTS.md) | The original use cases, later feedback and acceptance criteria |
| [Development journal](docs/DEVELOPMENT.md) | Design decisions, debugging stories, and test coverage in Chinese |
| [Design prototypes](design/) | Five standalone HTML prototypes and browser tests |
| [Android implementation](app/src/main/java/cn/benji/checklist/) | Kotlin, Compose, Room, widgets and backup handling |
| [Native tests](app/src/test/java/cn/benji/checklist/) | Model, storage, migration, backup, UI and widget tests |
| [User guide](docs/USER_GUIDE.zh-CN.md) | Chinese instructions for version 0.2.0 |
| [Illustrations](docs/images/) and [poster generator](posters/) | Five public feature cards and code for all six layouts |
| [Packaging](tools/) | Local verification and packaging of source archives |
| [Third-party notices](docs/THIRD_PARTY.md) | Fonts, icons, and build tooling |

To follow one tap through the code, begin with `CheckLine` in `NoteUi.kt`, follow `Item.toggle()` in `Model.kt`, then look at `NotesModel` in `MainActivity.kt` and the Room DAO in `Store.kt`. The UI test `countUndoResetAndReview` exercises that path end to end.
