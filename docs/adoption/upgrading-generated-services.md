# Upgrading a generated service

A generated service is an independent application. Its owner maintains both its
dependencies and the copied starter files. Dependabot can propose dependency,
action, and image updates; it does not synchronize application code, build logic,
workflows, scripts, or Helm templates. Review the starter's release notes and port
the changes relevant to your service.

## Establish the baseline

Keep the generated `STARTER.md` in the application's repository. It records the
upstream repository, source commit, version, working-tree state, variant and
generation command. Generation contract 2 also records purpose (`api` or `ai`),
MCP (`off`) and model integration (`none` or `ollama`). Older records without
those fields mean API purpose, MCP off and no model integration.

New records include `Framework: spring-boot` or `Framework: quarkus` under the
same contract. Earlier `mvc-jpa` and `webflux-r2dbc` records imply Spring Boot.
The record describes the original scaffold. It does not track the application's
current version or which starter updates have been applied. Use the original
variant when comparing scaffolds. Switching frameworks is a separate application
migration.

Use the recorded full commit as the old baseline. A release version is derived
from a clean checkout of an exact release tag. `unreleased` may mean
the checkout has no matching release tag; a shallow clone without tags can also
cause this. Fetch the relevant tags before generation if you need the release
label. A `modified` working tree is not reproducible from its commit alone: retain
its changes or establish another baseline. Plugin packages retain this source
information in a build-time `STARTER_SOURCE` stamp, so generation from their
installed cache does not require Git metadata. The plugin's own version is
separate from the starter release version. Git-backed plugin installations use
the Git metadata retained in their installed copy when available. A marketplace
branch name or plugin version alone does not establish a source commit. Other archives without Git metadata
or this stamp record `unknown`; preserve their original release reference and
generation options yourself.

Claude Code can omit Git metadata from its installed cache. Its skill can pass
the full source commit from an installation record that matches the exact cache
path and plugin version, using `--source-commit`. This identifies the baseline;
source version and working-tree state remain `unknown` without Git or a packaged
stamp. The installation record does not prove that cached files are unchanged.

Older services without `STARTER.md` need a baseline established from their own
creation records, commits, or retained scaffold. Create an origin record from that
evidence before adding upgrade notes. Do not guess a release from the current
dependency versions. Without a reliable baseline, review proposed changes
individually against the application rather than treating a generated diff as its
complete upgrade history.

## Compare two disposable scaffolds

Start with a clean application working tree and create an upgrade branch, retaining
a committed checkpoint of your application changes. Choose an available target
release or full commit after reviewing its release notes; a commit from `dev` is
unreleased work. The placeholders below are references you must replace, not
example releases.

For commits available only in a fork or local repository, use that source instead
of the upstream URL below. In Bash, prepare separate checkouts outside the application:

```bash
old_ref='<full source commit from STARTER.md>'
target_ref='<chosen release tag or full commit>'
upgrade_dir=$(mktemp -d "${TMPDIR:-/tmp}/starter-upgrade.XXXXXX")
git clone https://github.com/dtkmn/java-seedworks.git "$upgrade_dir/starter"
git -C "$upgrade_dir/starter" worktree add --detach "$upgrade_dir/old-source" "$old_ref"
git -C "$upgrade_dir/starter" worktree add --detach "$upgrade_dir/new-source" "$target_ref"
git -C "$upgrade_dir/new-source" rev-parse HEAD
```

Record the printed target commit for the application upgrade. Use **identical
original generation options** for both scaffolds, including the variant, purpose,
names, package, and both ports. Copy these values from the command in `STARTER.md`; the
following values are only an example:

```bash
generation_options=(
  --variant mvc-jpa
  --service-name customer-profile
  --group-id tech.company.platform
  --artifact-id customer-profile
  --package-name tech.company.platform.customerprofile
  --app-port 8080
  --management-port 8081
)
(cd "$upgrade_dir/old-source" && ./scripts/init-service.sh "${generation_options[@]}" --output-dir "$upgrade_dir/old-service")
(cd "$upgrade_dir/new-source" && ./scripts/init-service.sh "${generation_options[@]}" --output-dir "$upgrade_dir/new-service")
git diff --no-index -- "$upgrade_dir/old-service" "$upgrade_dir/new-service"
```

Read each source checkout's prerequisites before generation. The historical
`v1.0.0` generator uses Perl; newer generator changes do not alter that old tag.
Use flags understood by both source checkouts. Older generators without
`--purpose` produce API output by default, so omit that flag when comparing an
older API scaffold. An AI scaffold needs an AI-capable baseline or its retained
original source; comparing an old API sample with a new AI sample does not
describe an ordinary application upgrade.
The two output directories must be new disposable paths, never the application
directory. `git diff --no-index` exits with `1` when it finds differences; that is
expected. Compare individual files or subdirectories the same way to narrow the
review. `STARTER.md` differences describe the two origins and are not application
changes to apply.

## Port and verify selected changes

Review the old-to-new scaffold diff alongside your application's current files.
Port selected changes on the upgrade branch and reconcile them with your own
code and configuration. Do not replace the application directory wholesale.
For a wrapper update, keep `gradlew`, `gradlew.bat`, and `gradle/wrapper/` aligned.
Keep service-specific Helm values, credentials, and deployment settings intact.
Never replace or replay already-applied Flyway migrations; express necessary
database changes in new migrations appropriate to your application's schema.

Changing an existing service from API to AI purpose is an intentional application
change. Adapt the classification, authorized business lookups, identity and tests
to the existing domain; do not overwrite it with the generated Order sample or
its fresh-database migrations. Experimental AI output supports host/local Compose
and does not supply a Helm deployment to replace an application's existing one.

Start Docker, then run `./gradlew check bootJar` for Spring Boot or
`./gradlew check quarkusBuild` for Quarkus from the application directory.
Exercise any changed Compose, container or Helm assets with the application's
own configuration. Run the old and upgraded builds in turn against **the same
disposable PostgreSQL database**. Keep it running between builds. Quarkus Dev
Services can create a fresh database on restart.

- **Customer API** — Create a customer before upgrading. Read it back by ID
  after the upgrade and verify that a new write succeeds.
- **Order support** — The sample orders are read-only. Before and after the
  upgrade, check that caller A can read order 1001 and caller B receives 404
  for it. With inference disabled, a valid authenticated assistant request
  should return 503.

Exercise a local customization and check that existing Flyway versions and
checksums are unchanged.

Before deploying a schema change, rehearse recovery on a disposable database.
Rolling back the image does not undo Flyway migrations. Use the previous image
only if it works with the resulting schema. If a migration fails, stop the
rollout, inspect the schema and Flyway history, and follow the service's tested
recovery procedure.

Run smoke tests separately. Current Spring API scripts create a fresh Compose
project. Older scripts may run `down -v` on the active project. Give them a
unique disposable project and check for `COMPOSE_PROJECT_NAME` overrides in the
shell and `.env`. The generated Spring Compose files now require
`POSTGRES_PASSWORD`. If you used the old default, rotate it in PostgreSQL and
provide the new password to both the application and Flyway.

Append an upgrade note to the application's `STARTER.md` with the target commit or
release, the areas adopted, any deferred changes, and the validation performed.
Preserve the original origin and generation command. A partial upgrade must not
claim the whole application now matches the target starter. Keep these notes with
the reviewed application commit so the next upgrade can avoid reapplying changes.

Remove the temporary comparison directory once the review is complete. Generated
comparison scaffolds and local trial logs do not belong in the application's
committed source.
