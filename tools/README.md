# Repository tools

The project source is self-contained. The native Android app builds with the included Gradle wrapper.

The poster generator lives in posters/. It intentionally reads private download information from a local share.local.txt file and ignores generated output. Do not commit a real download URL or extraction code to a public repository.

The native release verification used the Gradle test task, APK signature verification and ZIP alignment checks. Release APKs are published separately as GitHub release assets.
