# MADAR FAMILY QA packaging branch

This branch is created only to run the repository's release-branch Android APK packaging workflow for the online essay-submission candidate.

Source commit: `ed4b4a5c577756b85358f1c0e2b64e29e2a51221` (Family PR #55 head).

Important release boundary:
- This is a QA APK, not a production release.
- The shared Desktop/Familly essay-assessment database migration has not been applied to Production.
- Do not distribute this APK as a working online-essay release until the matching Desktop PR #20 migration is tested against a separate staging database and deployed in a coordinated rollout.
- The signing configuration is the repository's CI debug build unless the workflow explicitly reports otherwise.
