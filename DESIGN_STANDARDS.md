# Froddom design standards

Permanent rules for content and art. They hold for every session; architecture, build steps and session notes live in `CLAUDE.md`.

## Regions
- *"Every non-hub combat region in every Act must be registered in the Region Reset system so players can re-farm mobs, Elites, and post-quest
  bosses."* A new region needs a `ResetArea` entry (with its Act's tab), a branch in `GameEngine.resetAreaOf` and one in
  `GameEngine.areaUnlocked`; `Session51Test` fails for any combat zone that has none. Hubs (Oakhaven Watch, Deepdelve Lantern-Hold) are never
  reset, and a reset never undoes a finished story step.

## Art
- *"NEVER draw cartoony vector props, zigzags, beams, or barricades in Compose Canvas code—always use sliced WebP sprites from
  `composeResources/drawable/` or subtle light/particle effects."*
