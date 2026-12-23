# Thunder Launcher

`com.thunder.launcher`: the launcher features of the old Thunder Glass Engine, as their own system app.
Folders, home edit bar, page transitions, app open animation, unlock settle, smart page, home cards, number badges.
Glass and blur are the ones of the Thunder shade (ThunderSystemUI `ShadeGlass`): see `app/src/main/java/com/thunder/launcher/glass/`.

Launcher3 has small smali hooks into `hook/` (`ThunderHooks`), which loads the code from this app. Install: `rom/README.md`.

Settings keep their old names (`Settings.System thunder_glass_*`), so saved choices and the Styles app still work.

**License: GPL-3.0** (derived from GlassLayer, like the engine). Keep LICENSE and the Apache-2.0 notice.
