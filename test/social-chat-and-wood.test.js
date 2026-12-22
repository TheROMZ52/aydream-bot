const test = require("node:test");
const assert = require("node:assert/strict");
const chat = require("../lib/social-chat");
const wood = require("../lib/wood");

const first = () => 0;

test("detectIntent understands finglish, english and persian lines", () => {
    assert.equal(chat.detectIntent("salam"), "greeting");
    assert.equal(chat.detectIntent("Hello everyone!"), "greeting");
    assert.equal(chat.detectIntent("سلام"), "greeting");
    assert.equal(chat.detectIntent("salam chetori"), "greetHow");
    assert.equal(chat.detectIntent("khobi?"), "how");
    assert.equal(chat.detectIntent("mersi"), "thanks");
    assert.equal(chat.detectIntent("khodahafez"), "bye");
    assert.equal(chat.detectIntent("are you a bot?"), "isBot");
    assert.equal(chat.detectIntent("esmet chie"), "name");
    assert.equal(chat.detectIntent("kasi nan dare"), null);
    assert.equal(chat.detectIntent(""), null);
    assert.equal(chat.detectIntent(null), null);
});

test("a word that only contains hi is not a greeting", () => {
    assert.equal(chat.detectIntent("this is high"), null);
    assert.equal(chat.detectIntent("anything"), null);
});

test("replies are finglish and include the player's name", () => {
    assert.equal(chat.replyFor("greeting", "Ali", first), "salam Ali!");
    assert.equal(chat.replyFor("thanks", "Ali", first), "khahesh mikonam Ali");
    assert.equal(chat.replyFor("unknown", "Ali", first), null);
    assert.match(chat.greet("Ali", first), /Ali/);
    assert.match(chat.genericReply("Ali", first), /Ali/);
});

test("askForItem and thankFor mention the item and the player", () => {
    assert.equal(chat.askForItem("Ali", "nan", 5, first), "Ali age 5 ta nan dari lotfan bede be man, mamnoon misham");
    assert.match(chat.askForItem("Ali", "almas", 1, first), /almas/);
    assert.doesNotMatch(chat.askForItem("Ali", "almas", 1, first), /1 ta/);
    assert.equal(chat.thankFor("Ali", "nan", first), "mersi Ali baraye nan, kheili lotf kardi");
    assert.equal(chat.thankFor("", "", first), "mersi, kheili lotf kardi");
});

test("item names resolve from finglish and english", () => {
    const known = new Set(["bread", "oak_log", "diamond", "iron_ingot", "cobblestone"]);
    assert.equal(chat.resolveItemName("nan", known), "bread");
    assert.equal(chat.resolveItemName("Bread", known), "bread");
    assert.equal(chat.resolveItemName("oak logs", known), "oak_log");
    assert.equal(chat.resolveItemName("choob", known), "oak_log");
    assert.equal(chat.resolveItemName("almas", known), "diamond");
    assert.equal(chat.resolveItemName("unobtainium", known), null);
    assert.equal(chat.resolveItemName("", known), null);
});

test("labels and matching", () => {
    assert.equal(chat.itemLabel("bread"), "nan");
    assert.equal(chat.itemLabel("birch_log"), "choob");
    assert.equal(chat.itemLabel("stripped_oak_log"), "stripped oak log");
    assert.equal(chat.itemLabel("blaze_rod"), "blaze rod");
    assert.ok(chat.itemMatches("oak_log", "birch_log"));
    assert.ok(chat.itemMatches("bread", "bread"));
    assert.ok(!chat.itemMatches("bread", "apple"));
    assert.ok(!chat.itemMatches("oak_log", "stripped_oak_log"));
});

test("rate limiter applies per-key and global limits", () => {
    let time = 0;
    const limiter = chat.createRateLimiter({ perKeyMs: 1000, globalMax: 2, globalWindowMs: 5000, now: () => time });
    assert.ok(limiter.allow("a"));
    assert.equal(limiter.allow("a"), false);
    assert.ok(limiter.allow("b"));
    assert.equal(limiter.allow("c"), false);
    time = 6000;
    assert.ok(limiter.allow("c"));
    assert.ok(limiter.allow("a"));
});

function world(blocks) {
    const map = new Map(Object.entries(blocks));
    return (x, y, z) => map.get(`${x},${y},${z}`) || "air";
}

test("isChoppableLog skips stripped logs and other blocks", () => {
    assert.ok(wood.isChoppableLog("oak_log"));
    assert.ok(!wood.isChoppableLog("stripped_oak_log"));
    assert.ok(!wood.isChoppableLog("oak_planks"));
    assert.ok(!wood.isChoppableLog(undefined));
});

test("collectTree finds the whole connected trunk, lowest first", () => {
    const at = world({ "0,64,0": "oak_log", "0,65,0": "oak_log", "0,66,0": "oak_log", "1,67,0": "oak_log", "9,64,9": "oak_log", "0,68,0": "oak_leaves" });
    const tree = wood.collectTree({ x: 0, y: 66, z: 0 }, at);
    assert.deepEqual(tree.map((b) => b.y), [64, 65, 66, 67]);
    assert.ok(tree.every((b) => !(b.x === 9)));
});

test("collectTree respects the size limit", () => {
    const blocks = {};
    for (let y = 0; y < 200; y++) blocks[`0,${y},0`] = "oak_log";
    assert.equal(wood.collectTree({ x: 0, y: 0, z: 0 }, world(blocks), 10).length, 10);
});

test("a tree with leaves is natural, a bare log wall is not", () => {
    const tree = world({ "0,64,0": "oak_log", "0,65,0": "oak_log", "1,66,0": "oak_leaves" });
    assert.ok(wood.isNaturalTree(wood.collectTree({ x: 0, y: 64, z: 0 }, tree), tree));
    const cabin = world({ "0,64,0": "oak_log", "0,65,0": "oak_log", "0,66,0": "oak_planks" });
    assert.ok(!wood.isNaturalTree(wood.collectTree({ x: 0, y: 64, z: 0 }, cabin), cabin));
    assert.ok(!wood.isNaturalTree([], cabin));
});

test("countLogs only counts natural logs", () => {
    assert.equal(wood.countLogs([{ name: "oak_log", count: 10 }, { name: "birch_log", count: 5 }, { name: "stripped_oak_log", count: 9 }, { name: "stick", count: 4 }]), 15);
    assert.equal(wood.countLogs(null), 0);
});

test("more intents are understood", () => {
    assert.equal(chat.detectIntent("chikar mikoni?"), "doing");
    assert.equal(chat.detectIntent("kojayi"), "where");
    assert.equal(chat.detectIntent("bede be man ye almas"), "beg");
    assert.equal(chat.detectIntent("komak mikhastam"), "help");
    assert.equal(chat.detectIntent("bebakhshid"), "sorry");
    assert.equal(chat.detectIntent("afarin"), "praise");
    assert.equal(chat.detectIntent("hahaha"), "laugh");
    assert.equal(chat.detectIntent("khosh omadi"), "welcome");
    assert.equal(chat.detectIntent("sobh bekheyr"), "morning");
    assert.equal(chat.detectIntent("shab bekheyr"), "night");
});

test("every intent has a finglish reply with the name", () => {
    const intents = ["greeting", "greetHow", "how", "thanks", "bye", "welcome", "morning", "night", "isBot", "name", "doing", "where", "beg", "help", "sorry", "praise", "laugh"];
    for (const intent of intents) {
        for (const rng of [() => 0, () => 0.5, () => 0.999]) {
            const text = chat.replyFor(intent, "Ali", rng);
            assert.ok(text && text.length > 2, intent);
            if (intent !== "laugh") assert.match(text, /Ali/, intent);
        }
    }
});

test("doing replies reflect what the bot is up to", () => {
    assert.match(chat.replyFor("doing", "Ali", first, { wantedLabel: "nan" }), /nan/);
    assert.match(chat.replyFor("doing", "Ali", first, { busy: true }), /kar|kari/);
    assert.match(chat.replyFor("doing", "Ali", first, {}), /bikaram/);
});

test("idle lines exist", () => {
    assert.ok(chat.idleLine(first).length > 3);
    assert.ok(chat.idleLine(() => 0.999).length > 3);
});
