"use strict";

const { normalizeCommand } = require("./auth-flow");

const HOST_PATTERN = /^[A-Za-z0-9._\-]{1,255}$/;
const NAME_PATTERN = /^[A-Za-z0-9_]{1,16}$/;
const VERSION_PATTERN = /^\d+\.\d+(\.\d+)?$/;

/**
 * Validates a partial settings update coming from the in-game dashboard.
 * Only the keys present in `input` are changed; the password is write-only.
 * @returns {{ok: boolean, errors: string[], changes: object}}
 */
function validateSettings(input) {
    const errors = [];
    const changes = {};
    const data = input && typeof input === "object" ? input : {};

    if ("host" in data) {
        const host = String(data.host ?? "").trim();
        if (HOST_PATTERN.test(host)) changes.host = host;
        else errors.push("host is invalid");
    }
    if ("port" in data) {
        const port = Number(data.port);
        if (Number.isInteger(port) && port >= 1 && port <= 65535) changes.port = port;
        else errors.push("port must be 1-65535");
    }
    if ("username" in data) {
        const username = String(data.username ?? "").trim();
        if (NAME_PATTERN.test(username)) changes.username = username;
        else errors.push("username must be 1-16 letters, digits or _");
    }
    if ("version" in data) {
        const version = String(data.version ?? "").trim();
        if (VERSION_PATTERN.test(version)) changes.version = version;
        else errors.push("version looks like 1.21.8");
    }
    if ("controller" in data) {
        const controller = String(data.controller ?? "").trim();
        if (NAME_PATTERN.test(controller)) changes.controller = controller;
        else errors.push("controller must be 1-16 letters, digits or _");
    }
    if ("redirectCommand" in data) {
        const raw = String(data.redirectCommand ?? "");
        if (raw.length > 100 || /[\r\n]/.test(raw)) errors.push("redirect command is invalid");
        else changes.redirectCommand = normalizeCommand(raw);
    }
    if ("password" in data) {
        const password = String(data.password ?? "");
        if (password.length > 128 || /[\r\n]/.test(password)) errors.push("password is invalid");
        else changes.password = password;
    }

    return { ok: errors.length === 0, errors, changes };
}

module.exports = { validateSettings };
