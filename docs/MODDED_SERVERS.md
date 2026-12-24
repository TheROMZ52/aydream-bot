# Connecting to modded servers (Fabric / Forge)

Aydream is a plain Mineflayer client. It does not run any mods, so some packets
that mods extend cannot be decoded. `lib/protocol-compat.js` handles this
without ignoring unknown packets in general.

## What was wrong (Fabric 1.20.1 + Create)

* `PartialReadError ... Missing characters in string, found size is X expected size was Y`
  on `declare_recipes`: the recipe list contains recipe types added by mods
  (`create:mixing`, ...). `minecraft-data` has no schema for them, so the parser
  reads zero bytes for their data and then decodes the next recipe from the
  wrong offset. The packet was dropped.
* `Chunk size is N but only M was read`: this is a protodef warning about *any*
  network packet that decoded with bytes left over. It is not about world
  chunks. The packet name was not printed, so it could not be identified.

## What the compat layer does

* `declare_recipes` (the only packet in the allow-list, `FALLBACK_PACKETS`):
  if it cannot be decoded it is delivered as `{ raw: Buffer }` instead of being
  dropped. Mineflayer does not use this packet. Vanilla servers are unaffected:
  they still get fully parsed recipes.
* Any other packet that cannot be decoded is still dropped, as before, but one
  short line names it: `[protocol] <name> dropped: ...`.
* A packet that decodes with leftover bytes is kept and reported once per name:
  `[protocol] <name>: N undecoded trailing bytes (probably mod data)`.

The lines appear in the console and in the in-game dashboard log (Activity).
If a connection still fails, send those `[protocol]` lines and the
"Disconnected/kicked" reason.

## Tests

`test/protocol-compat.test.js` starts a real 1.20.1 protocol server in-process,
sends a recipes packet with a mod recipe type, and checks that the vanilla
parser fails the way the report shows and that the compat layer delivers it.
