const test = require("node:test");
const assert = require("node:assert/strict");
const { createLogBuffer, redact } = require("../lib/log-buffer");
const { validateSettings } = require("../lib/bot-settings");

test("redact hides the password and password commands", () => {
    assert.equal(redact("sent /login hunter2", ["hunter2"]), "sent /login ***");
    assert.equal(redact("/register abc123 abc123"), "/register *** ***");
    assert.equal(redact("my pass is hunter2 ok", ["hunter2"]), "my pass is *** ok");
    assert.equal(redact("hello world", ["ab"]), "hello world");
});

test("log buffer keeps ids, splits lines and trims", () => {
    const buffer = createLogBuffer(3, 10);
    buffer.push("one\ntwo");
    buffer.push("a very long line indeed");
    buffer.push("");
    const all = buffer.since(0);
    assert.equal(all.lines.length, 3);
    assert.deepEqual(all.lines.map((l) => l.id), [1, 2, 3].map((n) => n));
    assert.equal(all.lines[2].text, "a very lon...");
    assert.equal(all.last, 3);
});

test("since returns only newer lines", () => {
    const buffer = createLogBuffer();
    buffer.push("a");
    buffer.push("b");
    const first = buffer.since(0);
    buffer.push("c");
    const next = buffer.since(first.last);
    assert.deepEqual(next.lines.map((l) => l.text), ["c"]);
    assert.deepEqual(buffer.since(99).lines, []);
    assert.equal(buffer.since("junk").lines.length, 3);
});

test("validateSettings accepts valid partial updates", () => {
    const result = validateSettings({ host: "play.example.com", port: "25566", username: "Bot_1", version: "1.21.8", controller: "Me", redirectCommand: "server survival" });
    assert.equal(result.ok, true);
    assert.deepEqual(result.changes, {
        host: "play.example.com", port: 25566, username: "Bot_1", version: "1.21.8", controller: "Me", redirectCommand: "/server survival"
    });
});

test("validateSettings only touches provided keys and rejects bad values", () => {
    assert.deepEqual(validateSettings({ port: 1 }).changes, { port: 1 });
    for (const bad of [{ host: "a b" }, { host: "" }, { port: 0 }, { port: "x" }, { username: "way_too_long_username" }, { version: "latest" }, { controller: "" }, { redirectCommand: "a\nb" }, { password: "x\ny" }]) {
        assert.equal(validateSettings(bad).ok, false, JSON.stringify(bad));
    }
    assert.equal(validateSettings(null).ok, true);
    assert.deepEqual(validateSettings({ password: "" }).changes, { password: "" });
});
