const test = require("node:test");
const assert = require("node:assert/strict");
const minecraftData = require("minecraft-data");
const {
    validTransferTarget,
    createTransferGuard,
    createCookieStore,
    encodeCookieResponse,
    findPacketId
} = require("../lib/transfer");

test("validTransferTarget accepts normal targets and rejects junk", () => {
    assert.deepEqual(validTransferTarget("play.example.com", 25565), { host: "play.example.com", port: 25565 });
    assert.deepEqual(validTransferTarget(" 10.0.0.5 ", "25570"), { host: "10.0.0.5", port: 25570 });
    assert.equal(validTransferTarget("", 25565), null);
    assert.equal(validTransferTarget("bad host", 25565), null);
    assert.equal(validTransferTarget("a.com", 0), null);
    assert.equal(validTransferTarget("a.com", 70000), null);
    assert.equal(validTransferTarget("a.com;rm -rf", 25565), null);
    assert.equal(validTransferTarget(null, null), null);
});

test("transfer guard stops loops and recovers after the window", () => {
    let time = 0;
    const guard = createTransferGuard(3, 1000, () => time);
    assert.ok(guard.allow());
    assert.ok(guard.allow());
    assert.ok(guard.allow());
    assert.equal(guard.allow(), false);
    time = 1500;
    assert.ok(guard.allow());
});

test("cookie store keeps copies and enforces limits", () => {
    const store = createCookieStore(2, 4);
    assert.ok(store.set("a:b", Buffer.from([1, 2])));
    assert.deepEqual([...store.get("a:b")], [1, 2]);
    assert.equal(store.get("missing"), null);
    assert.equal(store.set("big", Buffer.alloc(5)), false);
    assert.ok(store.set("c:d", Buffer.from([3])));
    assert.equal(store.set("e:f", Buffer.from([4])), false);
    assert.ok(store.set("a:b", Buffer.from([9])));
    assert.equal(store.set("", Buffer.from([1])), false);
});

test("encodeCookieResponse writes present and absent payloads", () => {
    const absent = encodeCookieResponse(0x14, "ns:k", null);
    assert.deepEqual([...absent], [0x14, 4, ...Buffer.from("ns:k"), 0]);

    const present = encodeCookieResponse(0x01, "ns:k", Buffer.from([7, 8]));
    assert.deepEqual([...present], [0x01, 4, ...Buffer.from("ns:k"), 1, 2, 7, 8]);

    const empty = encodeCookieResponse(0x04, "x", Buffer.alloc(0));
    assert.deepEqual([...empty], [0x04, 1, 0x78, 1, 0]);
});

test("findPacketId resolves cookie_response for 1.21.8", () => {
    const protocol = minecraftData("1.21.8").protocol;
    assert.equal(findPacketId(protocol, "login", "toServer", "cookie_response"), 0x04);
    assert.equal(findPacketId(protocol, "configuration", "toServer", "cookie_response"), 0x01);
    assert.equal(findPacketId(protocol, "play", "toServer", "cookie_response"), 0x14);
    assert.equal(findPacketId(protocol, "play", "toServer", "nope"), null);
    assert.equal(findPacketId(null, "play", "toServer", "cookie_response"), null);
});
