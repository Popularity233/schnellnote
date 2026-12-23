# Requirements distilled from the original brief

This summary separates the user's product requirements from implementation choices made during development. The source document was a Chinese brief titled "电子便签app.docx".

## User requirements

- Produce an Android APK for a simple paper-like electronic note app.
- Create, edit, search and personalize notes.
- A note has a title, an optional description and grouped checklist items.
- Each item has a pending or completed state, text and an editable quantity with minus and plus controls.
- Editing an item should move naturally to the next row.
- The app has search, notes and settings surfaces with a bottom navigation slider.
- Search scans note titles, descriptions and item text and displays the three result groups, including empty results.
- The notes surface shows creation date, latest edit date, completed/total progress and title. A note opens for editing.
- Settings should support appearance and preference customization.
- The app should run locally with strong privacy.

## Requirements added during design conversations

- Checking an item fills its current quantity to the target, such as 4/6 to 6/6. Unchecking restores the previous amount.
- Completed notes remain available and have equal search priority.
- Reuse a note across rounds. Reset progress to zero while retaining the latest structure, target values and units. Review timestamped full snapshots.
- Support weight, volume, length, count and custom units, including decimal quantities such as 400 g and 1.5 m.
- Keep saving the current progress separate from saving a historical round and resetting progress.
- Support Android 10 and newer, including adaptation beyond the owner's Samsung device.
- Offer a local encrypted backup and a home screen or lock screen widget. Lock-screen detail depends on the host system.
- Camera recognition and local learning may be added later, after the core app is stable.

## Decisions and limits

The current app uses Kotlin, Jetpack Compose and Room. It is offline and requests no Internet permission. Exported backup files are password-protected. The private database is not separately encrypted and there is no biometric app lock. Widget text can be visible on the home screen. Camera recognition is not implemented. See the English project README and the Chinese user guide for current behavior.
