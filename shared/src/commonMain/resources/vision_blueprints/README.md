# Vision blueprints

A file here named `<vision id>.json` takes the place of the ground `OrganicGen` grows for that named Vision, on Android and on the web, from the next build on.
Delete it and the Vision is as it was.

1. Open `tools/vision_editor.html` in a browser, straight from the disk. Load a Vision or start a blank canvas, and paint.
2. "Can it be played?" on the right must say yes: a hero has to be able to walk from the spawn to the Guardian and to every pack, shrine and chest.
3. **Export Blueprint JSON** and save the file here under the name it has.
4. `./gradlew :shared:testAndroidHostTest --tests '*Session77Test*'` reads every file in this folder and says what is wrong with one.

A blueprint with a fault in it is never opened by the game: the generated ground is used instead. A blueprint also brings its own tileset and Guardian; the name, tier
and place on the Star Chart stay the Vision's own. The format is described in `domain/VisionBlueprint.kt`.

Session 99 added two optional fields; a file without them is read and saved as ever.

- `"realm"`: one of the six Vision Realms (`WHISPERING_GLADE`, `TIDEWORN_COAST`, `SUNKEN_ROOT_VAULT`, `CLOCKWORK_BELFRY`, `SUNSTONE_SPIRE`, `STARFALL_SANCTUM`). It gives the Vision its air
  and the creatures of every pack that names none. Left out, the tileset decides both, as before.
- `"pads"`: Astral Waystone Pads, `{"x", "y", "link"}`, at most 16. The two pads with one `link` lead to each other; a link with one pad or three is a fault. An island may be reached by pad alone.

The map may now be up to 146 x 128 tiles (it was 104 x 92). A smaller one is padded with rock.
