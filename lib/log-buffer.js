"use strict";

// Ring buffer of recent log lines served to the in-game dashboard, with
// secrets (the account password and password-bearing commands) removed.

const SECRET_COMMAND = /(\/(?:login|l|register|reg|changepassword|changepass|cp)\s+)\S+(\s+\S+)?/gi;

function redact(text, secrets = []) {
    let value = String(text ?? "");
    for (const secret of secrets) {
        if (typeof secret === "string" && secret.length >= 3) {
            value = value.split(secret).join("***");
        }
    }
    return value.replace(SECRET_COMMAND, (match, prefix, second) => prefix + "***" + (second ? " ***" : ""));
}

function createLogBuffer(maxLines = 300, maxLineLength = 240) {
    const lines = [];
    let nextId = 1;

    return {
        push(text, secrets = []) {
            for (const raw of String(text ?? "").split(/\r?\n/)) {
                const clean = redact(raw, secrets).replace(/\u001b\[[0-9;]*m/g, "").trimEnd();
                if (!clean) continue;
                lines.push({ id: nextId++, text: clean.length > maxLineLength ? clean.slice(0, maxLineLength) + "..." : clean });
                if (lines.length > maxLines) lines.shift();
            }
        },

        /** Lines newer than `since`, at most `limit` (the newest ones). */
        since(since = 0, limit = 100) {
            const from = Number.isFinite(Number(since)) ? Number(since) : 0;
            const max = Math.max(1, Math.min(300, Number(limit) || 100));
            const fresh = lines.filter((line) => line.id > from);
            return { last: nextId - 1, lines: fresh.slice(-max) };
        }
    };
}

module.exports = { createLogBuffer, redact };
