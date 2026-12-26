# Releasing

1. Record changes in [CHANGELOG.md](CHANGELOG.md). Run the deterministic tests
   and both model-free smoke tests from [README.md](README.md).
2. Evaluate prompt or model changes separately with `./gradlew ollamaTest`.
3. Promote a passing `dev` commit to `main`. To publish a development image,
   push a semantic version tag such as `v1.0.0` for a commit on `main`.

The `v*` tag workflow verifies ancestry and reruns CI before publishing to
GHCR. The image is intended for local use with synthetic orders and fresh
runtime credentials. Keep `.env` outside source control and the image.
