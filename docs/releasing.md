<div align="center">
  <a href="../README.md"><img src="assets/icon.svg" alt="Margin" height="44"></a>
</div>

# Releasing

A release is a decision that a person makes. The workflow does the rest, and
it does nothing until a tag tells it to.

## Before a release

Every item has to be true, and not only probably true.

- CI is green on the commit that the tag will name.
- `versionCode` in `app/build.gradle.kts` is higher than in the last release.
  Android refuses an update with the same or a lower number.
- `versionName` in `app/build.gradle.kts` is the version of the release.
- [CHANGELOG.md](../CHANGELOG.md) has a section for the version, such as
  `## 1.0.1 (2026-12-20)`. The workflow makes the notes of the release from
  it.
- The repository has the four secrets of the release key:
  `MARGIN_KEYSTORE_BASE64`, `MARGIN_STORE_PASSWORD`, `MARGIN_KEY_PASSWORD`, and
  `MARGIN_KEY_ALIAS`. [INSTALL.md](INSTALL.md) tells how to set them.

## Cut a release

1. Set `versionCode` and `versionName` in `app/build.gradle.kts`, and add the
   section to `CHANGELOG.md`. Commit. The commit subject names no version
   number.
2. Push, and wait for CI to pass on that commit.
3. Tag the commit and push the tag:

       git tag -a v1.0.1 -m "Margin 1.0.1"
       git push origin v1.0.1

4. The `release` job builds the four APKs, checks that the release key signed
   each one, and makes the GitHub release with them.

## After a release

- Open the release page and check that it has four APKs.
- Install the arm64 APK over the old version on a phone. It must install as
  an update, with no removal first.
- The Download badge in the README shows the new version.

## If a release goes wrong

Delete the release and the tag on GitHub, fix the cause, and tag again:

    gh release delete v1.0.1 --yes --cleanup-tag
    git tag -d v1.0.1

Never reuse a `versionCode` that a phone has already installed.
