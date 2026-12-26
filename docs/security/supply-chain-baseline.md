# Supply Chain Baseline

## Contract

Generated services must give teams a reasonable starting point for dependency and build-chain visibility.

The starter now includes:

- Dependabot coverage for Gradle, GitHub Actions, and Docker base images
- CycloneDX SBOM generation through the Gradle `check` lifecycle
- CI upload of test, coverage, and SBOM reports
- digest-pinned, non-root distroless Java runtime containers by default
- tag-gated image publishing for generated services

## What This Does Not Solve

This is not a full security program. It does not replace:

- threat modeling
- runtime vulnerability scanning
- container signing
- artifact attestation
- authorization design
- secrets management policy
- production admission controls

Pretending otherwise would be sloppy. This baseline improves visibility and default posture; platform security still needs explicit ownership.

## Dependency Graph and AI Updates

Runtime dependency submission covers all three API templates, the maintained
examples and both generated AI services. The Quarkus graphs and CycloneDX
XML report use `quarkusProdRuntimeClasspathConfiguration` for the packaged JVM
application. The AI dependency groups `mvc-jpa-ai-runtime` and `quarkus-ai-runtime`
omit file locations because their generated build directories are uncommitted.

Dependabot updates the committed API and example manifests. For an AI alert,
check `variants/<variant>/ai/gradle/ai.gradle` and the shared template build.
MVC pins the Spring AI BOM in the AI script. Quarkus aligns the LangChain4j BOM
with `quarkusVersion` in `variants/quarkus/template/gradle.properties`.
Regenerate the affected variant with `--purpose ai`, resolve its runtime dependencies
and run its tests to verify the fix. Keep generated services out of Dependabot's
configured directories.
Submitted Gradle dependency alerts do not always support automatic security PRs;
see the [Gradle dependency submission FAQ](https://github.com/gradle/actions/blob/main/docs/dependency-submission-faq.md#how-can-i-use-dependabot-security-updates-to-generate-a-pr-to-update-my-vulnerable-dependencies).

## Scanner Policy

Repository CodeQL analysis uses a separate manual build for each Gradle project.
See [CodeQL analysis](codeql.md) for its coverage and the switch from GitHub's
default setup to the checked-in advanced workflow.

Do not add a mutable third-party scanner action casually. In March 2026, the Trivy GitHub Action ecosystem was compromised through force-pushed tags and malicious releases. That incident is a useful warning: security tooling can become the attack path.

If a vulnerability scanner is added to generated workflows, require:

- pinned action references or an internally approved action mirror
- documented update ownership
- no broad write permissions
- no secret exposure on pull-request workflows
- generated starter validation before rollout

## Required Evidence

Before a release:

- `./gradlew check` must generate SBOM output for each generated starter.
- Generated CI must upload SBOM and coverage reports.
- Dockerfiles must keep the digest-pinned distroless base and explicit non-root user.
- Generated application images must pass packaged-container smoke tests.
- Dependabot must cover Gradle, GitHub Actions, and Docker files.

## Runtime Exceptions

Distroless is the default, not a blind mandate. A service may use another approved runtime when it genuinely requires OS packages, native libraries, fonts, shell execution, or unsupported diagnostics.

An exception must document the missing capability, owner, compensating controls, patching policy, and dedicated container smoke coverage. Convenience and habitual `docker exec` debugging are not sufficient reasons.
