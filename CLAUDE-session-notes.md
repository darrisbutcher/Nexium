# How we work on Nexium (notes for a new Claude session)

Nexium is a Fabric Minecraft mod (Minecraft 26.3, mod id `nexium`, Java 25). Put this file in the repo root of another
session (or paste it in) so it knows how tests and screenshots are set up, how the owner likes questions asked, and what
the usual workflow is. The repo's own `CLAUDE.md` holds the owner's standing rules; this file adds how they are carried out.

## 1. The three kinds of test

| Kind | Where | Run with | Notes |
|---|---|---|---|
| Unit tests | `src/test` | `./gradlew test` | JUnit 5, no game |
| Game tests | `src/gametest/java/net/nexium/gametest/*GameTest.java` | `./gradlew runGameTest` | A headless server; Fabric API game tests. About 800 of them |
| Client game tests | `src/gametest/java/net/nexium/gametest/client/*ClientTest.java` | `./gradlew runClientGameTest` | A **real game client** on a virtual display. Takes screenshots |

`./gradlew build --no-daemon` runs the unit tests and every (server) game test. Run it before every push. Run gradle
one command at a time, never two at once.

### Adding a test
- Game tests are registered in `src/gametest/resources/fabric.mod.json`. A new client test must be added to the
  `nexium-client-test` entrypoint list there, or it never runs.
- `ShardedClientTests` is the single `fabric-client-gametest` entrypoint. It runs the tests listed under
  `nexium-client-test`.
- Make a test player with `TestPlayers.inLevel(...)` (not the deprecated `makeMockServerPlayerInLevel`).
- Hard-coded counts (recipes, advancements) live in a few tests: when you add or remove content, update them.
- Never skip or disable a test to get green. Find the cause.

## 2. Running client tests and getting screenshots

Run **only the client test that covers your change**, not the whole suite (CI runs all of them on the pull request):

```bash
NEXIUM_ONLY=SomeClientTest xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew runClientGameTest --no-daemon
```

- `NEXIUM_ONLY` takes **one** test class name (`GearClientTest`, `TerminalClientTest`, ...).
- `NEXIUM_SHARD=i/n` runs every n-th test starting at i; CI uses `0/5` to `4/5`, five jobs side by side. Shard 0 is
  the one that most often needs checking when you add a client test, because shards are `position % 5` in the
  entrypoint list.
- `xvfb-run` supplies the virtual display. `build.gradle` sets `useXvfb.set(false)` for `runClientGameTest` so Loom
  doesn't open a second one.
- The cloud environment sets `SDL_VIDEO_FORCE_EGL=1`, so the game draws with OpenGL on Mesa's software driver
  (llvmpipe). Mesa's Vulkan driver (lavapipe) is the fallback; it once crashed on the first frame in a world.
- A run takes about 45 s for one test once the Gradle cache is warm; the first run in a fresh container is longer,
  because Minecraft's assets (about 480 MB) have to be downloaded.

**Screenshots**: a client test calls `ctx.takeScreenshot("some_name")`. The files land in
`build/run/clientGameTest/screenshots`. Look at them with the Read tool (it shows images). Logs are in
`build/run/clientGameTest/logs/latest.log`; the line `Using graphics backend OpenGL` confirms the renderer.

### Visual changes: show first, then wait
For any visual change (textures, screens, GUI layout):
1. Render a preview or screenshot of it.
2. Show it to the owner (send the image file).
3. **Wait for approval** before adding it to the mod.

## 3. CI

`.github/workflows/build.yml`:
- **Pull request**: `build` job (`./gradlew build`) plus `client-test` in five shards. Every client test runs.
- **Push to main**: builds the jar only (`./gradlew build resolveTestDependencies -x test -x runGameTest`), then the
  `release` job. The tests are not run a second time.
- **Gradle cache**: main saves `gradle-Linux-<hash>` (libraries, Minecraft jars and assets) and
  `gradle-wrapper-<hash>` (Gradle itself); pull requests only restore them. A pull request that changes a build file
  falls back to main's newest cache. `resolveTestDependencies` in `build.gradle` is what fills the cache with the test
  libraries and Minecraft's assets, so keep it covering whatever CI downloads.
- A CI job gets **at most one re-run**. "Flake" is not a root cause: read the log. A Maven Central `429 Too Many
  Requests` shows up as "Plugin ... was not found" for `foojay-resolver-convention`; it happens when a job starts with
  no cache.
- Merging a new `mod_version` publishes a GitHub Release automatically.

## 4. The workflow, start to finish

1. Make the change. Run `./gradlew build --no-daemon`, and the one client test that covers it (section 2).
2. Commit. Push to the session branch only (never to another branch without permission).
3. Open a pull request into `main`. **Do not ask first.**
4. Subscribe to the PR's activity and set one safety-net reminder about 50 minutes out.
5. When `build` and all five `client-test` jobs are green, **squash-merge it. Do not ask first.**
6. Delete the reminder, unsubscribe, reset the branch to main
   (`git fetch origin main && git checkout -B <branch> origin/main`, then push).
7. After a CI-related merge, check that main's build did what was intended (for example that a cache was saved).

Stop and tell the owner only when something blocks this: a failing check that isn't a quick fix, a merge conflict,
review comments, or a merge GitHub refuses.

### GitHub access in the cloud sessions
- Use `gh api` REST calls. GraphQL and `gh pr` are refused. The GitHub MCP tools are retired, except the PR
  subscribe/unsubscribe ones.
- The repository moved: the git remote still says `storage-nexus-`, but PRs, CI and releases go through
  `darrisbutcher/Nexium` in the API.
- The Actions cache API is blocked from the session (so caches can't be listed or deleted from there).
- Posting a PR comment may be refused. If so, report to the owner in chat instead.
- GitHub deletes the remote branch after a merge, so a plain `git push` recreates it.

### Versions
**Always ask the owner which version a change goes to before bumping `mod_version`.** They don't want it climbing
fast, and several changes can share one version. A CI-only or test-only change needs no bump. When a change does ship:
raise `mod_version` in `gradle.properties` and add its `## <version>` section to `CHANGELOG.md`.

### Deliverables
Don't send the mod's `.jar` unless the owner asks for it.

## 5. How the owner likes questions asked

- **Ask, don't assume.** If a choice changes what you build and the owner hasn't decided it, ask. ("Ask questions as
  needed, please do not assume.") Don't ask about things with an obvious default, and never ask for a decision they
  already made.
- **Put the question last.** Finish with the question in its own paragraph, so it is the last thing they read and they
  can see exactly what they would be approving. Name the action and its target in plain words.
- **Offer a recommendation and its reason**, with the alternatives in a line or two each. Don't list every option.
- **One decision per question**, and say what each answer leads to (a cost, a risk, a size).
- Version, visual approval and anything that touches shared state (a release, a force-push, deleting something) are
  always asked.
- Once they say go ("merge it when it's green", "add it to 175"), do exactly that. Don't re-ask.

## 6. How to report

- Say what happened and what it means, in plain words, with the numbers (times, sizes, counts).
- Say what you verified and how, and what you did **not** verify. If a check failed, say so with the cause.
- Link pull requests with their full URL. Give full absolute paths for files you want them to open.
- Keep it short. No recap of obvious steps; tables only for real comparisons.

## 7. Small rules that have come up

- Commits end with the `Co-Authored-By` and `Claude-Session` lines the session gives you. Pull request descriptions end
  with the `Generated with Claude Code` line and the session link. Never put a model name in a commit or PR text.
- Don't send the owner's email or other personal details to any outside service.
- Don't spawn subagents unless asked.
- Never push an empty commit, close and reopen a PR to kick CI, or rewrite history on a shared branch.
- Stop only the processes you started.
- Work in the scratchpad directory for temporary files, and clean it up when asked.
