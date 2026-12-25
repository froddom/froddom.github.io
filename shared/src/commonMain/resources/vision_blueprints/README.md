# Vision blueprints

A file here named `<vision id>.json` takes the place of the ground `OrganicGen` grows for that named Vision, on Android and on the web, from the next build on.
Delete it and the Vision is as it was.

1. Open `tools/vision_editor.html` in a browser, straight from the disk. Load a Vision or start a blank canvas, and paint.
2. "Can it be played?" on the right must say yes: a hero has to be able to walk from the spawn to the Guardian and to every pack, shrine and chest.
3. **Export Blueprint JSON** and save the file here under the name it has.
4. `./gradlew :shared:testAndroidHostTest --tests '*Session77Test*'` reads every file in this folder and says what is wrong with one.

A blueprint with a fault in it is never opened by the game: the generated ground is used instead. A blueprint also brings its own tileset and Guardian; the name, tier
and place on the Star Chart stay the Vision's own. The format is described in `domain/VisionBlueprint.kt`.
