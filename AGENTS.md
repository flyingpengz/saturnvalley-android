# Working rules for this repo

The rules in `game/AGENTS.md` apply here too: feature branches, a commit after
every working step, no pull requests, no AI attribution in commits, and commits as
`flyingpengz <204625479+flyingpengz@users.noreply.github.com>`. The owner approves
merges into main and releases.

- Never commit a ROM, save, game pack, APK, signing key or password.
- Game changes go in the saturnvalley repo. Push them there first, then move the
  `game` submodule to that commit.
- Every release attaches SaturnValley-Android.apk and the Redux source ZIP
  (MaternalBound-Redux-ee106660-source.zip), which the GPL requires.
- Say plainly in release notes what has not run on a real device.

Read `handoff.md` for status and `BUILDING.md` for build steps.
