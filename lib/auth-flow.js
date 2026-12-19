"use strict";

// Detects register/login prompts of auth plugins (AuthMe, nLogin, ...) and
// drives the automatic /register, /login and post-login redirect.

const SUCCESS = /(successful(ly)?\s+(logged|login|registered|register|authenticated)|logged\s+in\s+successfully|you\s+(are|have)\s+(now\s+)?(logged|registered|authenticated)|login\s+success|registered\s+successfully|با\s*موفقیت\s*(وارد|ثبت)|وارد\s*شدید|ثبت\s*نام\s*شدید)/i;
const FAIL = /((wrong|incorrect|invalid)\s+password|login\s+failed|authentication\s+failed|رمز\s*(عبور)?\s*(اشتباه|نادرست))/i;
const ALREADY_REGISTERED = /(already\s+registered|is\s+already\s+registered|already\s+exists|قبلا\s*ثبت)/i;
const LOGIN = /(\/login\b|please\s+log\s*in|\bplease\s+login|لاگین|\/ورود)/i;
const REGISTER = /(\/register\b|\/reg\b|please\s+register|ثبت\s*نام)/i;
const PLAYER_CHAT = /^\s*<[^>]{1,32}>\s/;

/** @returns {"success"|"fail"|"login"|"register"|null} */
function detectAuthEvent(text) {
    const value = String(text ?? "");
    if (!value.trim() || PLAYER_CHAT.test(value)) return null;
    if (FAIL.test(value)) return "fail";
    if (SUCCESS.test(value)) return "success";
    if (ALREADY_REGISTERED.test(value)) return "login";

    const login = LOGIN.exec(value);
    const register = REGISTER.exec(value);
    if (login && register) return register.index < login.index ? "register" : "login";
    if (login) return "login";
    if (register) return "register";
    return null;
}

/** One password argument or two (password + confirmation), judged from the usage text. */
function registerArgCount(text) {
    const match = /\/(?:register|reg)\b([^\n]*)/i.exec(String(text ?? ""));
    if (!match) return 2;
    const placeholders = (match[1].match(/[<\[][^>\]]*[>\]]/g) || []).length;
    return placeholders === 1 ? 1 : 2;
}

function normalizeCommand(command) {
    const value = String(command ?? "").trim();
    if (!value) return "";
    return value.startsWith("/") ? value : "/" + value;
}

function buildRegisterCommand(password, argCount) {
    return argCount === 1 ? `/register ${password}` : `/register ${password} ${password}`;
}

/**
 * One instance per connection.
 *  - answers register/login prompts (a limited number of times, never after a wrong password)
 *  - sends the redirect command once, after login (or after a quiet period when no auth is needed)
 */
function createAuthFlow(options) {
    const {
        getPassword,
        getRedirectCommand,
        send,
        log = () => {},
        redirectDelayMs = 2500,
        noAuthDelayMs = 6000,
        loginFallbackMs = 9000,
        setTimer = setTimeout,
        clearTimer = clearTimeout
    } = options;

    const state = {
        promptSeen: false,
        loggedIn: false,
        loginAttempts: 0,
        registerAttempts: 0,
        failed: false,
        redirected: false
    };
    let noAuthTimer = null;
    let redirectTimer = null;
    let fallbackTimer = null;
    let missingPasswordLogged = false;

    function clearAll() {
        for (const timer of [noAuthTimer, redirectTimer, fallbackTimer]) {
            if (timer) clearTimer(timer);
        }
        noAuthTimer = redirectTimer = fallbackTimer = null;
    }

    function redirect(reason) {
        const command = normalizeCommand(getRedirectCommand());
        if (!command || state.redirected) return false;
        state.redirected = true;
        clearAll();
        log(`[+] Redirecting (${reason}): ${command}`);
        send(command);
        return true;
    }

    function scheduleRedirect(delay, reason) {
        if (state.redirected || !normalizeCommand(getRedirectCommand())) return;
        if (redirectTimer) clearTimer(redirectTimer);
        redirectTimer = setTimer(() => redirect(reason), delay);
    }

    function password() {
        const value = getPassword();
        if (!value && !missingPasswordLogged) {
            missingPasswordLogged = true;
            log("[!] Server asked for login/register but no password is saved.");
        }
        return value;
    }

    function startFallback() {
        if (fallbackTimer) clearTimer(fallbackTimer);
        fallbackTimer = setTimer(() => redirect("no confirmation message"), loginFallbackMs);
    }

    return {
        state,

        onSpawn() {
            if (noAuthTimer) clearTimer(noAuthTimer);
            noAuthTimer = setTimer(() => {
                if (!state.promptSeen) redirect("no auth prompt");
            }, noAuthDelayMs);
        },

        onMessage(text) {
            const event = detectAuthEvent(text);
            if (!event) return;

            if (event === "success") {
                state.promptSeen = true;
                state.loggedIn = true;
                state.failed = false;
                if (fallbackTimer) clearTimer(fallbackTimer);
                fallbackTimer = null;
                scheduleRedirect(redirectDelayMs, "logged in");
                return;
            }

            if (event === "fail") {
                state.promptSeen = true;
                state.failed = true;
                if (fallbackTimer) clearTimer(fallbackTimer);
                fallbackTimer = null;
                log("[!] Server rejected the password. Auto login stopped for this connection.");
                return;
            }

            state.promptSeen = true;
            if (noAuthTimer) clearTimer(noAuthTimer);
            noAuthTimer = null;
            if (state.loggedIn || state.failed) return;

            const retry = /usage|correct\s+usage|استفاده/i.test(String(text));

            if (event === "login") {
                if (state.loginAttempts >= 1 && !(retry && state.loginAttempts < 3)) return;
                const pw = password();
                if (!pw) return;
                state.loginAttempts++;
                send(`/login ${pw}`);
                log("[+] Sent login command.");
                startFallback();
                return;
            }

            if (event === "register") {
                if (state.registerAttempts >= 1 && !(retry && state.registerAttempts < 3)) return;
                const pw = password();
                if (!pw) return;
                state.registerAttempts++;
                send(buildRegisterCommand(pw, registerArgCount(text)));
                log("[+] Sent register command.");
                startFallback();
            }
        },

        redirectNow() {
            state.redirected = false;
            return redirect("manual");
        },

        dispose: clearAll
    };
}

module.exports = {
    detectAuthEvent,
    registerArgCount,
    normalizeCommand,
    buildRegisterCommand,
    createAuthFlow
};
