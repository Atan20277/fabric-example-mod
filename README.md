# GrassLite — empty mimic of Grassier Grass

Draws **no grass**. It only repeats the two GPU-pipeline moves Grassier
Grass makes every frame, so you can test whether either of those — on
their own — is what makes the MobileGlues/PowerVR rendering bug go away:

1. A 1-invocation compute shader write into an SSBO, followed by
   `glMemoryBarrier` (mirrors the wind-buffer compute step).
2. One real `glDrawArrays` call through its own tiny vertex/fragment
   program. The vertex shader pushes the point outside the clip volume,
   so nothing is ever visible — it's a real draw call with no visual
   side effect.

Both are on by default. Press `[` in-game to toggle the compute step,
`]` to toggle the draw call — state is echoed to chat and to the log, so
you can test all four combinations (neither / compute only / draw only /
both) against the bug live, without rebuilding.

On load, and the first time it runs, it logs a line like:

```
[grasslite] GL caps: GL_VERSION=... GL43=true ARB_compute_shader=true ARB_shader_storage_buffer_object=true
```

— same idea as Grassier Grass's `[grassiergrass] GL caps:` line, so you
can compare what MobileGlues actually exposes in both cases.

## Building

You need a JDK locally only if you want to build on-device; otherwise
just push this folder to a GitHub repo — `.github/workflows/build.yml`
builds it on every push via `gradle build` (pinned Gradle 8.10, no
committed wrapper jar needed) and uploads the jar as a workflow
artifact.

**Before your first build**, double check `gradle.properties`:
`yarn_mappings` and `fabric_version` were looked up for 1.21.11 at
write-time — if the build fails resolving dependencies, get the current
values from https://fabricmc.net/develop/ and
https://modrinth.com/mod/fabric-api and update them there.

## Using it for the bug report

1. Drop the built jar in `mods/` next to MobileGlues, with Fabric API,
   same as Grassier Grass.
2. Reproduce the original bug (no Grassier Grass, no this mod).
3. Add GrassLite, both toggles on → does the bug go away?
4. If yes, toggle `]` off (draw only off, compute still running) → does
   the bug come back?
5. Toggle both back, then toggle `[` off (draw only, no compute) →
   compare again.

That isolates which of the two steps — if either — is actually doing
the work, before you write it up for the MobileGlues issue tracker.

## Not included

No Iris `TERRAIN_CUTOUT` binding (step 4 from the original plan) — this
version only tests hypothesis 1 (compute+barrier forcing a GPU sync) and
part of hypothesis 2 (a draw call existing in the pipeline at all). If
neither toggle reproduces the fix on its own, the Iris binding step is
the next thing to add.
