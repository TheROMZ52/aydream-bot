const test = require("node:test");
const assert = require("node:assert/strict");
const net = require("node:net");
const mc = require("minecraft-protocol");
const { installProtocolCompat, isPlausibleCommandTree, buildPacketNames, readVarInt } = require("../lib/protocol-compat");
const minecraftData = require("minecraft-data");

const VERSION = "1.20.1";

const varInt = (n) => {
    const out = [];
    do {
        let b = n & 0x7f;
        n >>>= 7;
        if (n) b |= 0x80;
        out.push(b);
    } while (n);
    return Buffer.from(out);
};
const str = (s) => Buffer.concat([varInt(Buffer.byteLength(s)), Buffer.from(s)]);

const RECIPES_ID = 0x6d;

// Mod recipe data that, read as the next recipe's type string, announces 324887
// characters: the same size the real server error reported.
const modPayload = Buffer.concat([varInt(324887), Buffer.alloc(30, 7)]);

// vanilla recipe with a one-varint payload (category)
const vanillaRecipe = (id) => Buffer.concat([str("minecraft:crafting_special_armordye"), str(id), varInt(0)]);
// recipe of an unknown (mod) type with an arbitrary payload
const modRecipe = (type, id, payload) => Buffer.concat([str(type), str(id), payload]);

const recipesPacket = (recipes, trailing = Buffer.alloc(0)) =>
    Buffer.concat([varInt(RECIPES_ID), varInt(recipes.length), ...recipes, trailing]);

function freePort() {
    return new Promise((resolve) => {
        const s = net.createServer().listen(0, "127.0.0.1", () => {
            const { port } = s.address();
            s.close(() => resolve(port));
        });
    });
}

/** Starts a server that sends `packet` right after login and returns what the client saw. */
async function run(packet, { compat, event = "declare_recipes" }) {
    const port = await freePort();
    const server = mc.createServer({ "online-mode": false, version: VERSION, port, host: "127.0.0.1", hideErrors: true });
    server.on("playerJoin", (serverClient) => {
        setTimeout(() => serverClient.writeRaw(packet), 100);
    });

    const client = mc.createClient({ host: "127.0.0.1", port, username: "CompatTest", version: VERSION, auth: "offline", hideErrors: true });
    const logs = [];
    const errors = [];
    const handle = compat ? installProtocolCompat(client, { log: (m) => logs.push(m) }) : null;

    const result = await new Promise((resolve) => {
        const timer = setTimeout(() => resolve(null), 1500);
        client.on(event, (data) => {
            clearTimeout(timer);
            resolve(data);
        });
        client.on("error", (e) => errors.push(e.message));
    });

    client.end();
    server.close();
    await new Promise((resolve) => setTimeout(resolve, 50));
    return { result, logs, errors, stats: handle?.stats };
}

test("readVarInt and packet name lookup", () => {
    assert.deepEqual(readVarInt(Buffer.from([0x6d])), { value: 0x6d, size: 1 });
    assert.deepEqual(readVarInt(Buffer.from([0xac, 0x02])), { value: 300, size: 2 });
    assert.equal(readVarInt(Buffer.alloc(0)), null);
    const names = buildPacketNames(minecraftData(VERSION).protocol, "play", "toClient");
    assert.equal(names.get(0x6d), "declare_recipes");
    assert.equal(names.get(0x24), "map_chunk");
    assert.equal(buildPacketNames(null, "play", "toClient").size, 0);
});

test("baseline: a modded recipe type makes vanilla parsing fail like the reported error", async () => {
    const protocol = minecraftData(VERSION).protocol;
    assert.ok(protocol, "protocol data");
    const packet = recipesPacket([vanillaRecipe("a"), modRecipe("create:mixing", "create:mixing/x", modPayload), vanillaRecipe("b")]);
    const { result } = await run(packet, { compat: false });
    assert.equal(result, null);

    // and the underlying error is the one from the report
    const { createDeserializer } = require("minecraft-protocol/src/transforms/serializer");
    const deserializer = createDeserializer({ state: "play", version: VERSION, isServer: false, noErrorLogging: true });
    assert.throws(() => deserializer.parsePacketBuffer(packet), /PartialReadError|Missing characters in string, found size is \d+ expected size was \d+/);
});

test("with compat the modded recipes packet is delivered unparsed and reported once", async () => {
    const packet = recipesPacket([vanillaRecipe("a"), modRecipe("create:mixing", "create:mixing/x", modPayload), vanillaRecipe("b")]);
    const { result, logs, stats } = await run(packet, { compat: true });
    assert.ok(result, "packet should be delivered");
    assert.ok(Buffer.isBuffer(result.raw));
    assert.equal(result.raw.length, packet.length - 1);
    assert.equal(stats.fallbacks, 1);
    assert.equal(logs.filter((l) => l.includes("declare_recipes")).length, 1);
});

test("with compat a purely vanilla recipes packet is still parsed normally", async () => {
    const packet = recipesPacket([vanillaRecipe("a"), vanillaRecipe("b")]);
    const { result, logs, stats } = await run(packet, { compat: true });
    assert.ok(result);
    assert.equal(result.recipes.length, 2);
    assert.equal(result.recipes[0].type, "minecraft:crafting_special_armordye");
    assert.equal(stats.fallbacks, 0);
    assert.deepEqual(logs, []);
});

test("recipes with undecoded trailing bytes (mod data) are passed on raw", async () => {
    const packet = recipesPacket([vanillaRecipe("a")], Buffer.alloc(9, 1));
    const { result, logs, stats } = await run(packet, { compat: true });
    assert.ok(Buffer.isBuffer(result.raw));
    assert.equal(stats.fallbacks, 1);
    assert.match(logs[0], /9 undecoded trailing bytes/);
});

const COMMANDS_ID = 0x10;
// root node only: flags 0, no children; then rootIndex 0
const rootOnlyTree = Buffer.concat([varInt(COMMANDS_ID), varInt(1), Buffer.from([0]), varInt(0), varInt(0)]);

test("a clean command tree is untouched", async () => {
    const { result, logs } = await run(rootOnlyTree, { compat: true, event: "declare_commands" });
    assert.equal(result.nodes.length, 1);
    assert.deepEqual(logs, []);
});

test("a command tree with undecoded mod data becomes an empty tree instead of a disconnect", async () => {
    const packet = Buffer.concat([rootOnlyTree, Buffer.alloc(62, 3)]);
    const { result, logs, errors, stats } = await run(packet, { compat: true, event: "declare_commands" });
    assert.equal(result.nodes.length, 1);
    assert.deepEqual(result.nodes[0].children, []);
    assert.deepEqual(errors, [], "the chat plugin must not reject the tree");
    assert.equal(stats.fallbacks, 1);
    assert.match(logs[0], /empty command tree/);
});

test("isPlausibleCommandTree detects out of range indexes", () => {
    assert.equal(isPlausibleCommandTree({ nodes: [{ children: [0] }], rootIndex: 0 }), true);
    assert.equal(isPlausibleCommandTree({ nodes: [{ children: [5] }], rootIndex: 0 }), false);
    assert.equal(isPlausibleCommandTree({ nodes: [{ children: [], redirectNode: 9 }], rootIndex: 0 }), false);
    assert.equal(isPlausibleCommandTree({ nodes: [], rootIndex: 0 }), false);
    assert.equal(isPlausibleCommandTree(null), false);
});
