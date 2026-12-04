# Continuous Integration

## Overview

- **Primary CI (GitHub Actions):** `.github/workflows/quality-gate.yml` runs on `main`/`master` pushes and pull requests using Temurin JDK 21 on `ubuntu-latest`.
- **Optional Secondary CI (Travis CI):** `.travis.yml` mirrors the exact same gate in a single `jammy` + `openjdk21` job on `master` pushes and pull requests.
  - **Unverified Status:** This Travis CI configuration has **not** been verified on Travis servers until a build is seen green on `app.travis-ci.com`.
  - **Credit Caveat:** Travis CI has no permanent free plan (new accounts receive a one-time 10,000-credit trial, ~1,000 Linux minutes), so `.travis.yml` runs a single Linux job only.
  - **iOS:** iOS targets require macOS/Xcode and cannot be built on Linux CI; iOS has not been verified by the author.

## Reproduce Locally

```bash
./scripts/ci/verify.sh
```

## Enabling Travis CI (Manual Steps)

1. Push the repository to GitHub and sign in to `https://app.travis-ci.com` with your GitHub account.
2. Enable the repository under Travis CI Settings.
3. Trigger a build on `master` (or open a pull request) and verify the job turns green before adding any badge.
