# Carpet Possession

Fabric addon for Carpet Mod (Minecraft 26.2). Possess an existing `/player` fake player and drive it
with your keyboard and mouse. It does not spawn anything itself.

## Use
1. Install Fabric API, Carpet 26.2 and this jar (on the client, and on the server if you play multiplayer).
2. `/player Steve spawn`
3. `/possess Steve` : camera becomes Steve. WASD, Space (jump), Shift (sneak), Ctrl (sprint, hold it while holding W), mouse (look).
4. `/unpossess` : back to your own view.

## Build the jar (no PC needed)
1. Create a GitHub repo and upload everything in this folder (keep the `.github` folder).
2. Open the repo's Actions tab, wait for the "build" run to go green.
3. Open the run, download the artifact `carpet-possession-jar` (a zip containing the jar).
   Or push a tag `v1.0.0` and the jar appears under Releases.

Locally: `./gradlew build` (Java 25) -> `build/libs/carpet-possession-1.0.0.jar`.

## Changing Minecraft version
Edit `gradle.properties` (minecraft_version, fabric_api_version, carpet_dependency) and the `minecraft`
range in `src/main/resources/fabric.mod.json`.

## Known limits (by design)
- Your real body stays where it is and is vulnerable while you possess.
- The client only receives the world around your real body, so the fake must stay within your render distance.
- No attack/use/inventory control yet (Carpet's action pack supports it; not wired up).
