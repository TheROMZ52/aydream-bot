const test = require("node:test");
const assert = require("node:assert/strict");
const {
    detectAuthEvent,
    registerArgCount,
    normalizeCommand,
    buildRegisterCommand,
    createAuthFlow
} = require("../lib/auth-flow");

test("detectAuthEvent recognises common auth plugin messages", () => {
    assert.equal(detectAuthEvent("Please login with /login <password>"), "login");
    assert.equal(detectAuthEvent("Please register with /register <password> <password>"), "register");
    assert.equal(detectAuthEvent("Successfully logged in!"), "success");
    assert.equal(detectAuthEvent("Wrong password!"), "fail");
    assert.equal(detectAuthEvent("This nickname is already registered"), "login");
    assert.equal(detectAuthEvent("/register <password> or /login <password>"), "register");
    assert.equal(detectAuthEvent("لطفا ثبت نام کنید: /register رمز رمز"), "register");
    assert.equal(detectAuthEvent("Hello world"), null);
    assert.equal(detectAuthEvent(""), null);
    assert.equal(detectAuthEvent(null), null);
});

test("player chat never triggers auth", () => {
    assert.equal(detectAuthEvent("<Steve> use /login please"), null);
});

test("registerArgCount reads the usage text", () => {
    assert.equal(registerArgCount("Usage: /register <password>"), 1);
    assert.equal(registerArgCount("Usage: /register <password> <confirm>"), 2);
    assert.equal(registerArgCount("Please register"), 2);
    assert.equal(buildRegisterCommand("pw", 1), "/register pw");
    assert.equal(buildRegisterCommand("pw", 2), "/register pw pw");
});

test("normalizeCommand adds the slash and trims", () => {
    assert.equal(normalizeCommand(" server survival "), "/server survival");
    assert.equal(normalizeCommand("/hub"), "/hub");
    assert.equal(normalizeCommand("   "), "");
});

function harness(overrides = {}) {
    const sent = [];
    const timers = [];
    const flow = createAuthFlow({
        getPassword: () => overrides.password ?? "secret",
        getRedirectCommand: () => overrides.redirect ?? "/server survival",
        send: (text) => sent.push(text),
        setTimer: (fn, ms) => { const t = { fn, ms, cleared: false }; timers.push(t); return t; },
        clearTimer: (t) => { t.cleared = true; },
        ...overrides.options
    });
    const fire = () => {
        for (const t of [...timers]) if (!t.cleared) { t.cleared = true; t.fn(); }
    };
    return { flow, sent, timers, fire };
}

test("login prompt is answered once, then redirect after success", () => {
    const { flow, sent, fire } = harness();
    flow.onSpawn();
    flow.onMessage("Please login with /login <password>");
    flow.onMessage("Please login with /login <password>");
    assert.deepEqual(sent, ["/login secret"]);
    flow.onMessage("Successfully logged in!");
    fire();
    assert.deepEqual(sent, ["/login secret", "/server survival"]);
});

test("register prompt uses one or two password arguments", () => {
    const one = harness();
    one.flow.onMessage("Usage: /register <password>");
    assert.deepEqual(one.sent, ["/register secret"]);

    const two = harness();
    two.flow.onMessage("Please register with /register <password> <password>");
    assert.deepEqual(two.sent, ["/register secret secret"]);
});

test("register retries once with corrected usage, then gives up", () => {
    const { flow, sent } = harness();
    flow.onMessage("Please register: /register");
    flow.onMessage("Usage: /register <password>");
    flow.onMessage("Usage: /register <password>");
    flow.onMessage("Usage: /register <password>");
    assert.equal(sent[0], "/register secret secret");
    assert.equal(sent[1], "/register secret");
    assert.ok(sent.length <= 3);
});

test("wrong password stops further attempts and redirect", () => {
    const { flow, sent, fire } = harness();
    flow.onSpawn();
    flow.onMessage("Please login with /login <password>");
    flow.onMessage("Wrong password!");
    flow.onMessage("Please login with /login <password>");
    fire();
    assert.deepEqual(sent, ["/login secret"]);
});

test("no password saved sends nothing", () => {
    const { flow, sent } = harness({ password: "" });
    flow.onMessage("Please login with /login <password>");
    assert.deepEqual(sent, []);
});

test("without auth prompt the redirect fires after the quiet period", () => {
    const { flow, sent, fire } = harness();
    flow.onSpawn();
    fire();
    assert.deepEqual(sent, ["/server survival"]);
});

test("auth prompt cancels the no-auth redirect", () => {
    const { flow, sent, timers } = harness();
    flow.onSpawn();
    flow.onMessage("Please login with /login <password>");
    assert.ok(timers[0].cleared);
    assert.deepEqual(sent, ["/login secret"]);
});

test("redirect is sent only once and only when configured", () => {
    const a = harness();
    a.flow.onMessage("Successfully logged in!");
    a.fire();
    a.flow.onMessage("Successfully logged in!");
    a.fire();
    assert.deepEqual(a.sent, ["/server survival"]);

    const b = harness({ redirect: "" });
    b.flow.onSpawn();
    b.flow.onMessage("Successfully logged in!");
    b.fire();
    assert.deepEqual(b.sent, []);
});

test("login fallback redirects even if the server never confirms", () => {
    const { flow, sent, fire } = harness();
    flow.onMessage("Please login with /login <password>");
    fire();
    assert.deepEqual(sent, ["/login secret", "/server survival"]);
});

test("redirectNow forces a redirect", () => {
    const { flow, sent } = harness();
    assert.equal(flow.redirectNow(), true);
    assert.deepEqual(sent, ["/server survival"]);
});
