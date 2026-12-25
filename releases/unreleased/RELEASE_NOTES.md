# ObtuseLoot 0.10.0 (draft, not released)

These notes wait for the first alpha. It comes when open-ended evolution works; see `docs/open-ended-evolution.md`.

Weapons, tools and armor that become artifacts and evolve from how you use them.

**For:** Paper or Purpur 26.2, Java 25.

**This is an alpha.** Use it on a test server, or keep backups. It is the first version whose abilities do something in the world, it has been tested with test clients but not yet played by people, and saved formats and balance can still change. A later version may need an empty plugin folder again. That is why it is called an alpha although the version before it was called a beta.

**Coming from 0.9.50-beta:** start with an empty plugin folder and database. The saved formats changed, and old files are refused, not converted.

## For players

- **Finding artifacts.** Equipment from generated chests and trial vaults is an artifact. So is what you enchant at a table, and what monsters come with and drop when they die, as soon as you pick it up: swords, axes, pickaxes, shovels, hoes, maces, spears, bows, crossbows, tridents and armor. Shields come from trial vaults only.
- **Reading artifacts.** The item's name has the colour of its rarity: Common, Uncommon, Rare or Epic, by how much it tells or does compared with the items made on the server lately. Below the name stand the rarity and what the item is, its three strongest traits, what it has become, a line or two of story, and each ability with how to use it. `/ol info` shows the same in chat. Nothing has to be downloaded for any of it. Rarity is a label: a rarer item does more things, not stronger ones.
- **Abilities that do something.** An artifact has some of these:
  - *Fleetfoot*: walk faster while it is equipped.
  - *Gentle Harvest*: a fully grown crop you harvest replants itself with one of its seeds.
  - *Footprint Memory*: mark a return point and find the way back to it.
  - *Weather Omen*: hear about the weather as you travel.
  - *Material Insight*, *Herd Instinct* and *Redstone Sympathy*: read the details of a block, an animal or a redstone part.
  - *Witness Imprint*: hear who shares your chunk.
  - *Senses*, such as "Wheat Sense: wheat 5 blocks north, age 7". Each line of artifacts looks for things in its own way. A sense tells only what you could see yourself. Over generations a sense can come to look for many kinds of thing. By itself it tells one line at a time: what stands first in it comes first, and the rest speaks when the first finds nothing. When several of your items have something to say at the same moment they share that line, so that none is lost behind another. Its item names the first three kinds and says how many more there are, and `/ol info` lists them all.
  - *45 more that act*, among them: a hard fall hurts less (Feather Landing), a creature you strike glows through walls (Marking Strike), what you slay from afar drops its loot at your feet (Reaper's Reach), raw iron, gold and copper drop smelted (Smelter's Touch), a right-click calls the other farm animals of that kind (Shepherd's Call), lights a campfire (Kindle) or brings a crop on one stage (Nurture), sneaking in the dark lets you see (Night Eyes). None is a plain bonus to armor or damage. `commands and permissions.md` lists them all with their permissions.
  - *Senses that act.* A line of artifacts can come to use one of its other abilities through its sense, such as "Campfire Kindle Reflex": right-click any block and the nearest unlit campfire within its reach lights. It learns this only from abilities its parents had, it needs the same permission as the ability itself, and nothing in the world is changed without your click.
  - *Abilities that lines build themselves.* Beyond finding and telling, a line of artifacts can come to do something on an occasion: a jump, a blow given or taken, a shot's highest point, a kill, a meal, or for as long as the item is worn. What it does is put together from ten plain actions: a push or a toss, being put somewhere, swapping places, being held still in the air, looking out from elsewhere, a change of size, a status effect, particles, a sound. How far, how strong and how long changes from parent to child. A new item can start with one of eighteen such abilities, among them a bow whose arrow hangs at the top of its flight for ten seconds while you look out from there, a spear that vaults you over what you strike, and armor that makes you one block tall, or three. Whatever they do is seen and heard to begin and end. None is a plain bonus to armor or damage.
  - *Charges.* Some of these hold one to five charges of their own. A charge comes back by waiting, with the clock running or stopped while you are away, or by something you do, such as killing one kind of creature or crafting one kind of item. The count shows above the hotbar when it changes.
- **Where an artifact speaks.** What you asked for with a click is told in chat. What an artifact tells by itself while you travel stands at the top of the screen for a few seconds. The line above the hotbar only shows changes of state, such as a charge spent, so it stays free for what your server shows there.
- **Artifacts have offspring.** New equipment found near where artifacts were of use inherits the abilities of one of them, with small changes. Of use means that you asked an ability for something with a click, or that you went on to deal with what an ability told you about or did something to: you clicked it, broke it, struck it or shot it. What an artifact does by itself, such as replanting a crop or softening a fall, does not count; such abilities pass on with the artifacts that carry them.
- **Artifacts leave marks for each other.** Some senses mark a block, and some look for marks, from up to 60 blocks away: "Diamond Ore Mark Sense: mark of diamond ore 22 blocks west". So an artifact can lead you to something another player's artifact marked. A mark stays as long as its block does. It never tells who left it or when, and players and animals are never marked.
- **Growing through use.** An artifact keeps its abilities. What you do with it changes its genes, and with them how well its abilities work. Looking at it or restarting the server never changes it.
- **Awakening and convergence.** An artifact you fight with awakens after enough hard-won fights, and a boss kill can then make it converge. A message tells you what it became. The item stays the same item: its name, story and abilities change.
- **Your own touches stay.** Names you give an item on an anvil and text from other plugins are kept.

## For server owners

- **Commands.** `/ol help` lists only what the reader may use. All commands and permissions are in `commands and permissions.md`.
- **Reloading.** `/ol reload` checks `config.yml` first, applies what can change while running, and names the settings that need a restart.
- **Debug access.** Nobody has `obtuseloot.debug` by default, operators included. The console can always use it. Debug commands act on the artifact a player is holding.
- **Storage.** YAML, SQLite and MySQL 8 work without extra drivers. If the storage can't be opened at startup, the plugin stops instead of starting empty. If one player's data can't be read later, that player's artifacts are left alone and tried again.
- **Settings that are gone.** `mysql.connectionPool` and the dashboard web server. `/ol debug dashboard` writes the dashboard as an HTML file instead.
- **Artifact names.** Changing the name pools affects new artifacts only.
- **Duplicated items.** Copies of one artifact are reported in the server log with both players' names. One copy works at a time and nothing is deleted.
- **Other plugins.** None is required. PlaceholderAPI gets placeholders for each of the six equipment slots, among them whether the item is ready, its recovery, charges, rarity, traits, and whether it is awakened or converged. LuckPerms gets the contexts `obtuseloot:equipped`, `obtuseloot:awakened` and `obtuseloot:converged`, besides the permissions. With AuraSkills installed, lines above the hotbar are handed to it so that its own line does not overwrite them at once; its XP and mana are left alone. `docs/plugin-compatibility.md` lists everything.
- **Double Jump** is one more ability and off by default. Test it with your movement and protection plugins before you turn it on in `config.yml`.

## Known limits

- Equipment from fishing, trading and crafting is ordinary until you enchant it at a table. So is equipment a monster picked up before you killed it, and what it throws away for something better while it lives. Shields and elytra can't be enchanted there, so a crafted shield stays ordinary, and so does an elytra from an End ship. An administrator can turn either into an artifact with `/ol convert`.
- Every server needs a storage of its own. Two servers that share one database overwrite each other's artifacts.
- Only the item in your main hand earns anything from a fight, so worn armor doesn't awaken. An arrow counts for its bow while you still hold it; a thrown trident has left your hand and doesn't count.
- How you fight decides how an artifact awakens. In our tests strong blows mostly led to Executioner's Oath, critical hits to Stormblade, and fighting on while badly hurt to Bulwark Ascendant. The other three are rare.
- Pickaxes, shovels, hoes, spears and shields can awaken but don't converge.
- An artifact used up as the second item in an anvil or grindstone is gone, like any other item. Combining it in a crafting grid is blocked.
- A duplicated artifact is noticed only while both copies are equipped.
- Arriving in a chunk on a vehicle doesn't count as meeting someone.
- An artifact without a parent, found where none was of use lately, still gets its abilities partly by hand-set weights. Later versions will remove those step by step.
- Clicking a block to read it and then breaking it counts as use, although you might have broken it anyway.
- Nothing measures whether you like what an artifact does by itself, so such abilities are kept or lost by chance, not because they pleased anyone. An ability you ask for with a click, and one that names what you then deal with, is kept by use.
- Evolution was measured in a test world, where the four conditions for open-ended evolution held with the selection aids and without them. That is a model, not proof on a server with people, and the selection aids remain on in this version.
- Tested on small servers and in simulation, with test clients instead of people. Claim and anticheat plugins are untested, and balance may still change.

## Corrections to the 0.9.50-beta notes

- Those notes said trial vault rewards become artifacts. They didn't until this version.
- They described abilities as complete. In that version abilities were chosen and shown but did nothing in the world.
- They described automatic safety guards for the ability mix. The guards work in the offline simulator only and have never acted on a running server.
- They listed seven reputation axes. There are six: precision, brutality, survival, mobility, chaos and consistency.
