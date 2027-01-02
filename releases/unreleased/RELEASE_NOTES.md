# ObtuseLoot 0.10.0 (draft, not released)

These notes wait for the first alpha, which is tagged when the owner says so.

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
  - *Senses*, such as "Wheat Sense: wheat 5 blocks north, age 7". Each line of artifacts looks for things in its own way. Apart from marks (below), a sense tells only what you could see yourself. Over generations a sense can come to look for many kinds of thing. By itself it tells one line at a time: what stands first in it comes first, and the rest speaks when the first finds nothing. When several of your items have something to say at the same moment they share that line, as far as there is room. Its item names the first three kinds and says how many more there are, and `/ol info` lists them all.
  - *48 more*, among them: a hard fall hurts less (Feather Landing), a creature you strike glows through walls (Marking Strike), what you slay from afar drops its loot at your feet (Reaper's Reach), raw iron, gold and copper drop smelted (Smelter's Touch), a right-click calls the other farm animals of that kind (Shepherd's Call), lights a campfire (Kindle), a right-click while sneaking brings a crop on one stage (Nurture), and sneaking beside a wall in the air kicks you off it (Wall Kick). None is a plain bonus to armor or damage. `commands and permissions.md` lists them all with their permissions.
  - *Senses that act.* A line of artifacts can come to use one of its other abilities through its sense, such as "Campfire Kindle Reflex": right-click any block and the nearest unlit campfire within its reach lights. It learns this from abilities its parents had or that served somebody near by, and it needs the same permission as the ability itself. Such a borrowed ability changes nothing in the world without your click.
  - *Abilities that lines build themselves.* This is what evolution is for. A line can come to do something on an occasion: a jump, a blow given or taken, a shot's highest point, a kill, a meal, sneaking, or for as long as the item is worn. What it does is put together from 54 plain acts: throw, hang in the air, ride, glide, change size, leave a likeness behind, look out from elsewhere, see the last way walked, dye a sheep, ring the bells, show the land as a small model, and so on. On what occasion, to whom, how far and how long changes from parent to child. Some of these act without a click: they put out fires when you are hurt, water farmland as you walk or ring bells, where claims allow it.
  - *Starting abilities of that kind.* A new item can begin with one of 62 ready-made ones and its line goes on from there. Some of them: a bow whose arrow hangs at the top of its flight while you look out from it, a spear that vaults you over what you strike, armor that makes you one block tall, or three, boots that retrace your last steps as a ghost (Pacemaker), a tool that shows the blocks you broke where they stood (Mason's Memory), and a click that opens your ender chest anywhere (Deep Pockets).
  - *Charges.* Some of these hold one to five charges of their own. A charge comes back by waiting, with the clock running or stopped while you are away, or by something you do, such as killing one kind of creature or crafting one kind of item. The count shows above the hotbar when one is spent or earned back.
- **A view you did not ask for.** Some abilities look out from elsewhere by themselves, such as the bow's. Your body stays where it was and can be hurt. Sneak to leave such a view. That counts against the ability, so it is passed on less.
- **Where an artifact speaks.** What you read with a click is told in chat, and so are Weather Omen and Witness Imprint. What a sense tells by itself while you travel stands at the top of the screen for a few seconds. The line above the hotbar is used only for a moment: what an ability just did, a charge spent, or why nothing happened. Otherwise it stays free for what your server shows there.
- **Artifacts have offspring.** New equipment found near where artifacts were of use inherits the abilities of one of them, with small changes, and now and then an ability that served somebody else near by. These count as use: you asked an ability for something with a click; you went on to deal with what it told you about or did something to; its mark led somebody to a thing; or the server has found that players fare better when the ability acts than when it doesn't.
- **Artifacts leave marks for each other.** Some senses mark a block, and some look for marks, from up to 60 blocks away: "Diamond Ore Mark Sense: mark of diamond ore 22 blocks west". So an artifact can lead you to something another player's artifact marked. A mark stays as long as its block does; on a busy server the oldest are forgotten. It never tells who left it or when, and no such mark is left on a player or an animal. Marks are told through walls, so one may lead a stranger to a chest in your hideout.
- **Abilities stay silent now and then.** To find out what helps, an ability that acts without a click or a mid-air jump lets some occasions pass and the server compares how you did. That includes what you set off by sneaking, landing or striking, and the hand-made abilities: Feather Landing or Wall Kick does nothing about one time in ten at first, and one time in a hundred once the server has tried it often enough. Don't bet your life on one.
- **Growing through use.** An artifact keeps its abilities. What you do with it changes its genes, and with them how well its abilities work. Looking at it or restarting the server never changes it.
- **Awakening and convergence.** An artifact you fight with awakens after enough hard-won fights. Once it has enough reputation and you have killed a dragon, a wither or a warden with it (two for tridents), it can converge at a later kill. A message tells you what it became. The item stays the same item: its name, story and genes change. It keeps its abilities, and one with fewer than three gains another when it awakens.
- **Your own touches stay.** Names you give an item on an anvil are kept, and so are lines another plugin adds below the artifact's text.

## For server owners

- **Commands.** `/ol help` lists only what the reader may use. All commands and permissions are in `commands and permissions.md`.
- **Reloading.** `/ol reload` checks `config.yml` first, applies what can change while running, and names the changed settings that need a restart.
- **Debug access.** Nobody has `obtuseloot.debug` by default, operators included. The console can always use it. Debug commands act on the artifact a player is holding.
- **Storage.** YAML, SQLite and MySQL 8 work without extra drivers. If the storage can't be opened at startup, the plugin stops instead of starting empty. If one player's data can't be read later, that player's artifacts are left alone and tried again.
- **Settings that are gone.** `mysql.connectionPool` and the dashboard web server. `/ol debug dashboard` writes the dashboard as an HTML file instead.
- **Artifact names.** Changing the name pools affects new names only: those of new artifacts and of ones that awaken or converge later.
- **Duplicated items.** Copies of one artifact are reported in the server log with both players' names. One copy works at a time and nothing is deleted.
- **Other plugins.** None is required. PlaceholderAPI gets placeholders for each of the six equipment slots, among them whether the item is ready, its recovery, charges, rarity, traits, and whether it is awakened or converged. LuckPerms gets the contexts `obtuseloot:equipped`, `obtuseloot:awakened` and `obtuseloot:converged`, besides the permissions. With AuraSkills installed, lines above the hotbar are handed to it so that its own line does not overwrite them at once; its XP and mana are left alone. `docs/plugin-compatibility.md` lists everything.
- **Claims.** Before an ability changes a block, touches a creature, acts on another player or carries its holder somewhere, it asks whoever guards that ground. WorldGuard, GriefPrevention and GriefDefender are asked directly, other claim plugins through the events of the same thing done by hand. When the answer is no, nothing happens and it costs nothing. Nobody is asked again after a blow: if the claim plugin let you and the other trade one, that is the leave for what follows it. See `docs/protection.md`.
- **Anticheats.** An anticheat's complaint about a player this plugin has just moved can be taken back, if the anticheat announces it as an event. The two events of Vulcan are in the configuration as it ships.
- **Turning things off.** Every base ability has a permission, `obtuseloot.ability.<id>`, and so has each of the 54 acts, `obtuseloot.verb.<name>`. Everybody has them until you deny one. Denying `obtuseloot.ability.perception.sense` turns off everything evolution builds at once.
- **Silent occasions.** `ecology.unasked-pass-one-in` sets how often an ability stays silent to be compared; `0` turns that off after a restart. What items do by themselves is then inherited without being chosen for its effect.
- **Fights between players.** After a blow an ability can move, resize, slow, blind or swap places with whoever you traded it with, or show them on your locator bar. Where you don't want that, deny `obtuseloot.verb.swap`, `size`, `give`, `toss`, `push`, `slide`, `weight` and `beacon`.
- **Views.** While somebody looks out from elsewhere the server has them as a spectator for up to half a minute, with a likeness standing where they were. If that disturbs another plugin, deny `obtuseloot.verb.view` and `obtuseloot.verb.follow`.
- **Acts that may cross your rules.** `stash` opens the ender chest anywhere, `camp` changes where a player wakes after a death, `window` shows through walls, `bench` opens workbenches anywhere. Each can be denied like the rest.
- **Load.** Writing to storage and the telemetry files runs beside the server's main thread. Choosing a parent and the abilities of a new item, and everything that touches the world, stays on it. See `docs/threading.md`.
- **Double Jump** is one more ability and off by default. Test it with your movement and protection plugins before you turn it on in `config.yml`.

## Known limits

- Equipment from fishing, trading, bartering and crafting is ordinary until you enchant it at a table; what comes enchanted already has to go through a grindstone first. So is equipment a monster picked up before you killed it, and what it throws away for something better while it lives. Shields and elytra can't be enchanted there, so a crafted shield stays ordinary, and so does an elytra from an End ship. An administrator can turn either into an artifact with `/ol convert`.
- Every server needs a storage of its own. Two servers that share one database overwrite each other's artifacts.
- Only the item in your main hand gains reputation and kills from a fight, so worn armor doesn't awaken. What worn items do can still count as use. An arrow counts for its bow while you still hold it; a thrown trident has left your hand and doesn't count.
- How you fight decides how an artifact awakens. In our tests blows of less than ten damage mostly led to Executioner's Oath, blows of ten or more, such as critical hits with a good weapon, to Stormblade, and fighting on while badly hurt to Bulwark Ascendant. The other three are rare.
- How often an item drifts depends on how you kill. Where several blows are needed for each enemy it soon stops; where one blow is enough and enemies come quickly, as at a mob farm, about two kills in five change its genes, without end. You are told once and not each time. The chances are set under `drift` in `config.yml`.
- Pickaxes, shovels, hoes, spears and shields can awaken but don't converge.
- An artifact used up as the second item in an anvil or grindstone is gone, like any other item. Combining it in a crafting grid is blocked.
- A duplicated artifact is noticed only while both copies are equipped.
- Arriving in a chunk on a vehicle doesn't count as meeting someone.
- An artifact without a parent, found where none was of use lately, still gets its abilities partly by hand-set weights. Later versions will remove those step by step.
- Clicking a block to read it and then breaking it counts as use, although you might have broken it anyway.
- An ability that acts by itself is chosen for if you go on to deal with what it was done to, or if players are shown to fare better with it in health, food, experience and loot. One that is merely fun or pretty often does neither and is then kept or lost by chance. On a small server it takes long until anything is shown to help.
- Evolution was measured in a test world. In the last registered measurement all seven conditions held in all three of its worlds with the selection aids, which are on in this version. Without the aids one failed in one world. That is a model, not proof on a server with people.
- In the most lifelike of those worlds a set of abilities chosen by hand still leads players to more things than evolution does; evolution keeps them safer. And the many acts that help with nothing the test world counts make the helpful ones rarer: with 37 of the 54 taken out, items led players to about a fifth more things. They are in for variety.
- Tested on small servers and in simulation, with test clients instead of people, and nobody has yet seen the newest abilities on a real screen. Balance may still change.
- Beside WorldGuard and GriefPrevention the abilities were tested on a server. Beside GriefDefender only the questions were, and there, as it ships, a stranger may feed or call the animals in a claim, by hand and so by an ability too. Other claim plugins were not tested. Beside Vulcan one throw was tested and its complaints were taken back; the other ways of moving a player were not, nor any other anticheat.
- An anticheat that does not know the game's own reach may complain about Long Reach and the act `reach` long after the item was put on. Deny `obtuseloot.ability.engineering.long_reach` and `obtuseloot.verb.reach` there.

## Corrections to the 0.9.50-beta notes

- Those notes said trial vault rewards become artifacts. They didn't until this version.
- They described abilities as complete. In that version abilities were chosen and shown but did nothing in the world.
- They described automatic safety guards for the ability mix. The guards work in the offline simulator only and have never acted on a running server.
- They listed seven reputation axes. There are six: precision, brutality, survival, mobility, chaos and consistency.
