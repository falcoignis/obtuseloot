# Render: pictures of the text a client is sent

Draws item tooltips, chat lines, action bar lines and boss bar titles the way the game lays them out, without a game client.

```
node server-tests/release-readiness/render/render.cjs <input.json> <output-dir>
```

Needs Node, the globally installed `playwright` with its Chromium, and GNU Unifont at `/usr/share/fonts/opentype/unifont/` (Debian package `fonts-unifont`). No npm dependency and no build step. Sample: `sample/input.json`; render it into any directory to see the result (the pictures are not kept in the repository).

Output: one PNG per tooltip, `chat.png`, `actionbar.png`, `bossbar.png`, `index.html` showing them all, and `report.json` with line widths, tooltip sizes in GUI pixels, fit at GUI scales 2 to 4 at 1920x1080 and 1280x720, every non-ASCII character met, and warnings. Pictures are 6 image pixels to a GUI pixel. The tool does not delete old PNGs from the output directory.

## Input

```json
{
  "items": [{
    "label": "Common axe",
    "name": "§fBygone Axe of Sekhmet",
    "material": "Diamond Axe",
    "lore": ["§7A line", {"text": "A component", "color": "gray", "italic": false}],
    "enchantments": ["Unbreaking I"],
    "attributes": [],
    "rarity": "common"
  }],
  "chat": [], "actionbar": [], "bossbar": [],
  "bossbarColor": "white"
}
```

Each text is a string with legacy section-sign codes (as `getDisplayName()` and `getLore()` return, hex `§x` form included) or a JSON text component. `name` may be left out, and then `material` is shown. `attributes`, `rarity` and `bossbarColor` are optional.

## What follows the game

Taken from the Minecraft 26.2 client jar and its assets (the classes are listed at the top of `render.cjs`):

- the sixteen colours and the quarter-brightness shadow;
- tooltip padding, 10 px line pitch, the extra 2 px after the name, background and border colours, and line order (name, enchantments, lore);
- custom names italic unless set otherwise, unstyled lore dark purple italic, rarity colour for an uncoloured name (raised when enchanted), grey enchantments and red curses;
- glyph advances, so line widths, tooltip sizes and chat wrap points are the game's with the default font. Bold adds 1 px for bitmap-font characters and 0.5 px for Unifont ones;
- chat box width 320 px and line height 9 px with the one-space indent on wrapped lines.

`◇ ◆ ★ ·` are in the game's bitmap font. `✦ ▸` fall back to Unifont at half size. Widths for Unifont characters in U+2000 to U+2BFF come from the game's Unifont 17.0.01. Outside that block they are measured from the installed Unifont and `report.json` warns about them.

## What is approximate

- **Letter shapes.** The game's font textures are copyrighted and are not used. Characters in the game's bitmap font are drawn with GNU Unifont glyphs squeezed into the vanilla glyph's cell. Positions and widths are right; the pixels inside a cell are not.
- Characters that use Unifont in the game are drawn with the installed version, which may differ from the game's in a few shapes.
- Italic slant, underline, strikethrough and obfuscated text are close but were not compared with a real client. Obfuscated text does not animate.
- The backdrop behind each picture is plain. Chat background opacity, the boss bar (a plain striped bar, always full) and the spacing between several action bar or boss bar samples are for viewing only.
- The game's attribute lines ("When in Main Hand: ...") are not generated from the material. A tool or weapon shows them unless the plugin hides them; pass them in `attributes` to see the full height.
- Fit assumes default GUI settings, without Force Unicode Font and at default chat width and scale. A resource pack that changes the font changes all widths.
- Nothing here has been compared side by side with a screenshot from a real client.
