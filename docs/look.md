# How an artifact looks

Everything a player reads comes in one look, made of the game's own colours and of signs every client can draw. Nobody
has to download anything: there is no resource pack and no client mod.

## On the item

```
Emberwake Pick                      the name, in the colour of its rarity
✦ Rare · Keen pickaxe, well-used    its rarity, and what it is
Traits precise · steady · swift     the three inherited traits it has most of
Awakened: Stormcaller               steps in its own life, when it has taken them
Converged: Reaper Vow
It remembers the deep places …      a line or two of its story

Abilities
▸ Springing Leap                    each ability, and how to use it
  Jump to be thrown forward.
```

| What | Colour |
| --- | --- |
| The item's name | The colour of its rarity |
| An ability's name, a heading | Gold |
| A step in the item's own life (awakened, converged, drifted) | Dark aqua |
| What is told | Grey |
| What it is told about: a name, a value | White |
| Signs between words: a dot, a colon, a bar | Dark grey |

The same colours are used in chat, above the hotbar, in `/ol info`, `/ol help` and `/ol ecosystem environment`, and
for the headings of the staff and debug commands. Light purple, which every heading used to have, now means Epic and
nothing else. `/ol info` prints what the item says, with the full text of every ability. What an item tells by itself while its holder
travels stands at the top of the screen in plain white, which reads best against the sky.

Dark grey is never used for a word. Until 2026-12-25 the words "Traits" and "Abilities" on an item were dark grey, and
the first pictures of what a player is sent (`server-tests/release-readiness/render`) showed that they can hardly be read
on the dark ground of a tooltip or of the chat. They are grey now and the traits themselves are white.

A tool, a weapon or a piece of armour also shows the game's own lines under the artifact's ("When in Main Hand: 9 Attack
Damage ..."). The plugin leaves them as they are.

A name a player gives an item in an anvil is kept. Lines that another plugin adds below the artifact's text are kept
too.

## Rarity

| Rarity | Sign and colour | Of the items made lately, how many tell or do at least as much |
| --- | --- | --- |
| Common | ◇ white | more than one in two |
| Uncommon | ◆ yellow | at most one in two |
| Rare | ✦ aqua | at most one in eight |
| Epic | ★ light purple | at most one in thirty-two |

These are the game's four rarities with the game's colours, and the item carries the game's own rarity as well, so
anything else that reads an item's rarity agrees.

**What it measures.** How much an item tells or does: one for each base ability, and one for each thing an evolved
ability tells or does. That is set beside the last 256 items the server made. So "rare" always means that few items
here can do as much, however far the server's items have come. Until 32 items have been made there is nothing to call
an item rare by, and every item is common.

**When it is worked out.** When the item's abilities are first known, and again when they change. In between it stays
as it is, also in a chest, and also when later items overtake it: an item that was rare when it was made says so.

**What it is not.** It is a label. No ability reads it, it changes nothing an item does, and it has no part in which
item becomes a parent. Nothing is made rarer or more common on purpose, and no drop table has rarities.

Rarity and the three thresholds are Claude's design (2026-12-25), open to the owner.

## Traits

Every artifact has nine inherited traits, each between nothing and all: precise, unruly, swift, hardy, steady,
restless, resonant, forceful and changeable. Offspring take after their parent in them, with small changes, and they
shape how well the item's abilities work. The item names the three it has most of, strongest first. They are its own
and compare it with nothing, so the line stays true wherever the item lies.

## Above the hotbar

That line is for changes of state only: an ability that told something, a charge spent or returned, an item that is
resting. Nothing is kept standing there. Where another plugin owns the line, as AuraSkills does, the text is shown
through that plugin (see `docs/plugin-compatibility.md`).

## Seen, not only read

What an ability does begins and ends with particles and a sound that the holder and whoever is near can see and hear,
and a change of size is eased. An awakening and a convergence are marked the same way where the player stands, with a
chime and a short rise of sparks, beside the two lines in chat.

## Placeholders

`%obtuseloot_<slot>_rarity%` gives the word (`Common` to `Epic`) and `%obtuseloot_<slot>_traits%` the three traits, for
`mainhand`, `offhand`, `head`, `chest`, `legs` and `feet`.
