# Changelog

## 6.0.11-fabric.31

- Train schedule: Escape now closes the instruction or condition you are editing and keeps it, like the confirm button. Before,
  it did nothing, or closed the whole schedule without the edit while a text field was active.

## 6.0.11-fabric.30

- Glowing copycats now also light up the world on servers with ScalableLux. It replaces the game's light engine, which skipped
  the fix from fabric.28/29. Works for add-on copycats that store their light the same way.

## 6.0.11-fabric.29

- Fixed the server hanging right after the start with fabric.28 when Tom's Storage is installed. Loading a chunk called
  `onLoad` on every block entity while the chunk was still loading; Tom's Storage has a method of that name which asks for
  a block in that chunk, so the server waited for itself. Now only Create's own kind of block entity (add-ons included)
  is called, on the next tick. Don't use fabric.28.

## 6.0.11-fabric.28

- Glowing copycats (glowstone, sea lanterns, ...) now light up the world on the server too, not only on players' screens.
  The server never counted their light, so mobs could spawn next to them and crops didn't grow by it. It is now updated
  when the material changes, when a contraption or schematic places one, and when its chunk is loaded; copycats already in
  the world get their light the next time their chunk loads. Server side.

## 6.0.11-fabric.27

- Fixed an error on the client ("this.movementAxis" is null) when coming back to a moving gantry. An entity's extra spawn
  data could be applied after updates that arrived later; it is now applied together with the entity, as on NeoForge.
  This also covers other contraptions, whose seat, storage and control updates could be lost the same way.

## 6.0.11-fabric.26

- Fixed old client worlds staying in memory after seeing a contraption with kinetic blocks, funnels or mechanical arms.
  Every contraption's render world was registered with Flywheel and never released, and it kept the client world alive.

## 6.0.11-fabric.25

- No crash with ModernFix's `mixin.perf.dynamic_resources` (models baked when first used). Create's connected textures,
  copycats and custom rendered items were wrapped once all models were baked; with that option none are yet, so the
  wrappers held nothing and crashed when drawn. Each model is now wrapped right after it is baked. No change without the
  option. Also covers add-ons registering models through Create (Copycats+, Steam 'n' Rails). Client side.

## 6.0.11-fabric.24

- Memory leak: every world in which a block entity was removed (a chest broken, a sign replaced, ...) stayed in memory
  until the game was closed, about 100 MB each on a client at render distance 20. The copycats' light storage was a
  static weak map whose values referenced their own world. The lights are now stored in the world itself, and only once
  one is set. Client and server (including singleplayer).

## 6.0.11-fabric.23

- Kinetic blocks can no longer keep each other turning without a source (player report: a gantry shaft line kept
  turning, and powering machines, after its gearbox was broken). When a block of a running line vanished, its
  neighbour kept its old speed with the missing block as source; a block placed into the gap could take its speed from
  that neighbour, and the two then counted as each other's source forever. The periodic source check now also follows
  the source chain a few steps and stops a loop. Existing loops in the world stop at the first check after the update.
  Server side.

## 6.0.11-fabric.22

- Mechanical rollers no longer draw a giant magenta box around themselves (seen in the "Clearing and Paving with the
  Roller" ponder, where it also hid the track ties). The roller wheel's OBJ model contains two invisible Blender
  helper boxes without a material; NeoForge's OBJ loader skips such faces, the port's loader drew them. Client side.

## 6.0.11-fabric.21

**Drawer clicks on contraptions** (needs this version on clients too)
- Drawers riding a contraption or train can be used like placed ones: right-click puts the held stack into the slot
  you aim at (a quick second right-click puts in every matching stack from the inventory), left-click takes one item,
  sneak-left-click a stack. Claims (Open Parties and Claims) apply as for other contraption clicks.

**Fixes from a review of fabric.18-20**
- Dupe: a Tom's terminal left open while its contraption disassembled could still take items from the contraption's
  old storage copies (the placed chests and drawers keep theirs). It now stops working the moment the contraption
  is gone; anything put in at that moment is handed back.
- A player who starts seeing a contraption after its drawers changed saw the counts from assembly time.
- Terminal: no longer kept in memory after the contraption is gone; rescans at most once per tick (a space-click used
  to rescan the whole contraption up to 27 times) and skips rebuilding the list when nothing changed.
- Drawer fronts on contraptions are drawn only within Extended Drawers' render distances again (measured from the
  camera), instead of always.
- Drawer sync data is read on the server thread only; slots holding another item are skipped without a transaction.

## 6.0.11-fabric.20

**Tom's Simple Storage terminal on contraptions** (needs this version on clients too)
- Right-clicking a Tom's storage terminal on a moving contraption or train opens the terminal over everything stored on
  that contraption: drawers, chests, vaults, ... as one list, with taking out and putting in as usual. With Extended
  Drawers installed, its access point does the same. Sort and search settings stay with the terminal block.
- The crafting terminal isn't covered (its crafting grid is tied to the placed block).

## 6.0.11-fabric.19

- Drawers on a moving contraption show their items, counts and icons again (client). Extended Drawers only draws
  them near the player, measured from the block's position, which on a contraption is local to the contraption.
  Needs this version on clients.

## 6.0.11-fabric.18

**Extended Drawers on contraptions** (needs this version on clients too: it adds a synced registry entry)
- Drawers and compacting drawers on a contraption or train are now part of its storage: drills, harvesters and
  saws fill them, deployers and portable storage interfaces use them, with the drawer's own rules (capacity,
  upgrades, limiters, locks, voiding). Contents go back into the drawer when the contraption stops, and the counts on
  the drawer front update while it moves.
- On a moving compacting drawer only its base item is available (the compression recipes need a world); everything is
  intact once it's placed back. Shadow drawers move as before (they hold nothing themselves).

## 6.0.11-fabric.17

**Performance** (live spark profile `dxtvV9yPnc`, 2026-11-18)
- Every mechanical crafter not mid-insert (idle ones included) checked its redstone signal every tick: up to 36 block
  lookups each (0.11 ms/tick of the crafters' 0.14 on the live server). The server now reads the signal once per
  neighbour update and caches it; redstone still triggers crafting the same way.
- Server start and datapack reloads log recipes whose ingredients contain an empty item, which would disconnect every
  joining player during recipe sync (`RecipeSyncValidator`).

## 6.0.11-fabric.16

**Performance** (live spark profile, ~15 players)
- Belts re-applied their 10-tick Slowness II to every mob on them every tick (0.086 ms/tick on the live server, where
  another mod hooks `addEffect`). It's now refreshed only when missing, weaker or about to run out; mobs stay locked.
- The diving boots check ran for every living entity every tick, reading its feet slot and removing a marker from its
  persistent data (0.14 ms/tick). Mobs out of water are skipped (the marker is only used for the local player), and the
  marker is only removed where it exists.
- Asking any entity whether it's fire immune created persistent data for it (netherite diving check). It now only
  reads existing data.

## 6.0.11-fabric.15

**Fixed**
- Stock ticker orders for toolboxes (and other mods' items whose item data has no value equality, e.g. bundle-like
  pouches) were listed but never packed. The order holds the client's copy of the item, and the packager only packed
  exact `isSameItemSameComponents` matches. Order matching (stock count, packager extraction, request promises) now
  also accepts the same item whose differing component values save identically.
- The toolbox item's inventory component compared its filters by identity, its owning block entity and transient
  flags, and ignored the contents: a toolbox never equalled its own network or disk copy, and different toolboxes
  were merged in stock lists. It now compares items and filters by value.

## 6.0.11-fabric.14

**Fixed**
- Server crash "Ticking block entity" (ConcurrentModificationException in `ToolboxBlockEntity.tickPlayers`) when two
  or more players were linked to the same toolbox compartment and one of them had that toolbox's screen open while
  their hotbar stack needed refilling or emptying. The toolbox unequipped that player in the middle of walking its
  player list. It now walks a copy. Same fix for removing a toolbox with several linked players. Upstream has the same
  code.

## 6.0.11-fabric.13

**Performance**
- A driven train with no fuel scanned every fuel slot of every carriage on every tick, and each slot asked Fabric's
  fuel registry for the burn time, which rebuilds vanilla's whole fuel map per call: 4-10 ms per tick on a live
  server while someone drove a train. A scan that finds no fuel now waits 20 ticks before the next one, unless the
  train's cargo changed (stations, funnels, ...), and empty slots are skipped. Trains run without fuel anyway; fuel put
  into a mounted container by hand is picked up within a second.

## 6.0.11-fabric.12

**Performance**
- Redstone link transmitters updated their neighbours on every tick of theirs, even when nothing had changed. Those
  updates schedule the tick of an adjacent link, so transmitters side by side (or next to wires, repeaters or
  comparators) kept each other ticking forever: 3.6-8.5 ms per tick on a live server while one base was loaded. A
  transmitter now updates its neighbours only when its powered state or transmitted signal changed. Side effect: a
  block-update detector next to a transmitter (e.g. a quasi-connected piston) no longer fires from the link's idle
  updates.

## 6.0.11-fabric.11

**Changed**
- Drills and saws leave small, medium and large Amethyst Buds alone, so they only harvest grown Amethyst Clusters.
  Moving drills (pistons, gantries, pulleys) pass over a bud in their path instead of stopping at it or breaking it.
  Server config `kinetics.drillsBreakAmethystBuds` (default false) restores breaking them. Budding Amethyst stays
  protected as in fabric.9 (`drillsBreakBuddingAmethyst`).

## 6.0.11-fabric.10

**Fixed**
- Moving contraptions (gantries, trains, pistons, ...) were invisible with Sodium when they carried copycats, belts,
  tracks, brass tunnels or water wheels, until F3+A/F3+T. Flywheel sets up a contraption's visual on a worker thread;
  those block entities asked the port to re-mesh their block, and the port passed that to the real world renderer
  (wrong level, wrong thread). Sodium throws there, which aborted the visual. Re-mesh requests now only reach the
  world renderer for the client's own level, on the render thread.

## 6.0.11-fabric.9

**Fixed**
- Train controls turned on and straight back off on right-click, so trains couldn't be driven. Any right-click Create
  handles itself (contraption controls, doors and levers on contraptions, super glue, track curves) fired two or three
  times per click: the port's hook cancelled vanilla's use action before it set its 4-tick repeat delay, so vanilla's
  "use key held" check fired it again in the same tick. A held key now repeats every 4 ticks, as in vanilla/NeoForge.
- Looking up a potion fluid's recipes in EMI listed every automatic brewing recipe (hundreds of pages). EMI now tells
  potion fluids apart by potion, as JEI already did.
- The threshold switch treated a drawer slot (Extended Drawers and other Fabric bulk storages) as one stack, so its max
  was far too low. It now uses the slot's real capacity. Vanilla containers are unchanged.
- Elevator contraption controls logged a "ThreadLocalRandom accessed from a different thread" stack trace every frame
  with C2ME installed.

**Performance**
- Filters with recipe attributes ("can be smelted", "can be smoked/blasted/crushed/washed/haunted") ran a recipe lookup
  for every item tested, so a funnel or belt funnel with such a filter on a busy inventory searched the recipes for
  every slot, every tick. The answer is now remembered per item until recipes reload.

**Changed**
- Drills and saws no longer break Budding Amethyst (moving ones stop at it, as at any unbreakable block), so they can
  harvest the clusters around it. Server config `kinetics.drillsBreakBuddingAmethyst` (default false) restores
  breaking it.

## 6.0.11-fabric.8

**Added**
- Open Parties and Claims protection for Create. OPAC ships its Create support in its Fabric jar too but turns it on only
  on NeoForge (there was no Fabric Create for 1.21), so on Fabric nothing stopped Create inside claims. With OPAC
  installed, this port now registers OPAC's Create mixins (contraptions picking up or placing blocks, including saved
  minecart contraptions put back into someone's claim; drills, saws, harvesters, ploughs and deployers; mechanical arms;
  the schematicannon; the symmetry wand; minecart couplings) and redoes OPAC's NeoForge-only part for this port (claim
  checks on Create's packets: block entity settings, toolboxes, clipboards, super glue, the wrench menu, contraption
  and train controls, elevators, train relocation; open pipe ends; potato cannon hits). `-Dcreate.opacCompat=false`
  turns it off.

## 6.0.11-fabric.7

**Performance**
- Chutes, funnels and everything else that reads other mods' inventories were very slow against big storages
  (storage networks such as Tom's Storage, large chest walls). For storages without numbered slots, every slot lookup
  re-walked the whole storage, so one failed chute insert into a full 2700-slot network took ~150 ms, every tick.
  Slot lists are now built once per tick; inserts go to the storage in one call (~0.04 ms); and chutes and funnels
  facing such a storage (128+ slots) retry a failed transfer after 2, 4, 8, 16, then 20 ticks instead of every tick.

## 6.0.11-fabric.6

**Fixed**
- The schematic tool menu stayed focused after releasing the Tool Menu key, so the tool couldn't be changed. Create
  never saw any key release: its key event hooked only the last return of vanilla's key handler, and releases leave
  through an earlier one.

## 6.0.11-fabric.5

**Fixed**
- With Sodium, the machines in recipe viewer animations (EMI/JEI: press, basin, mixer, deployer, ...) were drawn
  partly or fully black: fully black with Flywheel's backend off, e.g. under Iris shaders. Sodium lights those blocks
  itself and treats the inside of a solid block as dark. Block models drawn in GUIs now always get full-bright light,
  as they already did with Fabric's own renderer.

## 6.0.11-fabric.4

**Fixed**
- Sneak or sprint stopped working when bound to the same key as one of Create's keys, e.g. sneak on Left Ctrl.
  Vanilla gives each physical key to only one key mapping. Create's Shift/Ctrl/Alt modifiers and its hidden
  schematic-tool key (Left Ctrl) were plain mappings there and could take the key. With the defaults, that could
  already cost sprint its Left Ctrl. They now stay out of vanilla's key lookup and are read from the key's state, as
  they effectively are on NeoForge. They can still be rebound in Controls, and are no longer shown as conflicts.
- Holding the toolbelt (or wrench menu) key no longer depends on which mapping owns that key: toolmenu and toolbelt
  share Left Alt (as upstream), and only one of them ever saw it as held.

## 6.0.11-fabric.3

**Fixed**
- Client crash `ShadedBlockSbbBuilder only supports putBulkData!` when a moving contraption (or a schematic preview)
  holding one of Create's data-aware blocks (casings with connected textures, copycats, encased shafts, ...) was drawn
  while Flywheel's backend is off, which it switches to under Iris shaders. Fabric's renderers (Sodium, Indigo) write
  those blocks vertex by vertex, which Catnip's buffer builder rejected; the vertices now go into its underlying
  buffer, with the per-quad shading kept.

## 6.0.11-fabric.2

**Performance**
- The "does this block/item override a NeoForge extension method?" check behind the hook mixins rebuilt a method
  descriptor string (plus a key object and an argument array) on every call, even when the answer was cached. Several
  callers run on hot paths (pathfinding node types for every mob, friction, piston push reaction, entity sound/step
  effects, neighbour updates), where it showed up as ~5–6% of server tick time on a live server. Cached lookups now
  allocate nothing (per-class table, fixed-arity overloads); ~15–20× faster per call, same answers.

**Fixed**
- Andesite/brass funnels could not be placed; display links and super glue failed on interactive blocks. The
  `setUseBlock(FALSE)` bridge now skips only the block's interaction, as on NeoForge.
- Copycat blocks rendered invisible: Fabric keeps one render layer per block, so copycats now take their layers from
  the applied material.
- Custom-rendered items (potato cannon, extendo grip, wand of symmetry, wrench, ...) drew only their static model,
  without the animated parts, because Fabric's item renderer bypassed the custom renderer.
- EMI: `IndexOutOfBoundsException` in the tooltips of sequenced assembly, deploying and item application recipes.
- Crash `IncompatibleClassChangeError: Conflicting default methods: ...ItemInjection.hasCustomEntity /
  ...ItemExtension.hasCustomEntity` whenever an item entity joined the world alongside a mod bundling Porting Lib's
  `entity` module (e.g. Twilight Forest). `Item#hasCustomEntity` / `#createEntity` now have concrete bodies on `Item`
  so both interfaces are satisfied.
- `PackageEntity` had no default attributes registered (upstream's `EntityAttributeCreationEvent` listener was never
  wired), so every dropped package threw an NPE in `LivingEntity#<init>`.

## 6.0.11-fabric.1

First build of the unofficial Fabric port of Create 6.0.11.

**Ported**
- Full mod: kinetics, contraptions, trains & tracks, processing, logistics/packages, schematics, decoration &
  palettes, equipment, Ponder scenes, commands, config, and upstream's gametest suite (71 tests, all passing).
- NeoForge infrastructure reimplemented on Fabric: event bus, capabilities/transfer, attachments, data maps,
  registry aliases, network payloads, model loaders (`neoforge:obj` / `neoforge:composite`), client hooks
  (HUD layers, item decorations, map decorations, tooltips, render stages), and interface injection at runtime.
- Registrate reimplemented in-tree; Catnip/Ponder/Flywheel taken from their official Fabric builds.
- A bundled server-side Flywheel stub, so dedicated servers run without the client-only Flywheel jar.

**Compat**
- Native EMI plugin: all 23 Create categories with animations, workstations, ghost drag & drop, and transfer
  handlers for the crafting blueprint and the stock keeper. JEI plugin defers when EMI is installed.
- Train map overlays for Xaero's World Map, JourneyMap and FTB Chunks.
- Trinkets (goggles in head/face, backtanks in chest/back), Mod Menu, Sodium, CC: Tweaked, Farmer's Delight.

**Fabric-specific fixes**
- Ships NeoForge-style `c:` item tags Fabric lacks, so third-party recipes and EMI's remainder handling resolve.
- Accepts Create-Fabric 0.5.x fluid JSON in recipes.
- `Entity#getPersistentData` is exposed under a uniquely named duck method, avoiding clashes with other mods.

**Known issues**
- Two gametests (`TestItems.storages`, `TestProcessing.precisionMechanismCrafting`) occasionally time out when the
  whole suite runs in one batch; both pass in isolation.
- Iris/shader packs are untested.
