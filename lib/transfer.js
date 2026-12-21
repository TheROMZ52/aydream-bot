"use strict";

// Support for the Minecraft 1.20.5+ "transfer" mechanism ("Transferring to new
// server..."): validating the target, limiting transfer loops and keeping the
// cookies servers store on the client across the transfer.

const HOST_PATTERN = /^[A-Za-z0-9._\-\[\]:]{1,255}$/;

/** @returns {{host: string, port: number} | null} */
function validTransferTarget(host, port) {
    const cleanHost = String(host ?? "").trim();
    const cleanPort = Number(port);
    if (!HOST_PATTERN.test(cleanHost)) return null;
    if (!Number.isInteger(cleanPort) || cleanPort < 1 || cleanPort > 65535) return null;
    return { host: cleanHost, port: cleanPort };
}

/** Allows at most `limit` transfers per `windowMs`, so two servers can't bounce the bot forever. */
function createTransferGuard(limit = 5, windowMs = 60_000, now = Date.now) {
    let times = [];
    return {
        allow() {
            const current = now();
            times = times.filter((time) => current - time < windowMs);
            if (times.length >= limit) return false;
            times.push(current);
            return true;
        }
    };
}

function createCookieStore(maxCookies = 64, maxBytes = 5120) {
    const cookies = new Map();
    return {
        set(key, value) {
            if (typeof key !== "string" || !key) return false;
            const buffer = Buffer.isBuffer(value) ? value : Buffer.from(value ?? []);
            if (buffer.length > maxBytes) return false;
            if (!cookies.has(key) && cookies.size >= maxCookies) return false;
            cookies.set(key, Buffer.from(buffer));
            return true;
        },
        get(key) {
            return cookies.has(key) ? cookies.get(key) : null;
        },
        get size() {
            return cookies.size;
        }
    };
}

function varInt(value) {
    const bytes = [];
    let number = value >>> 0;
    do {
        let byte = number & 0x7f;
        number >>>= 7;
        if (number !== 0) byte |= 0x80;
        bytes.push(byte);
    } while (number !== 0);
    return Buffer.from(bytes);
}

/**
 * Raw (unframed) cookie_response packet. The packet definition in minecraft-data
 * has no "has payload" flag, so it is written by hand.
 */
function encodeCookieResponse(packetId, key, value) {
    const keyBytes = Buffer.from(String(key), "utf8");
    const parts = [varInt(packetId), varInt(keyBytes.length), keyBytes];
    if (value && value.length >= 0 && value !== null) {
        parts.push(Buffer.from([1]), varInt(value.length), Buffer.from(value));
    } else {
        parts.push(Buffer.from([0]));
    }
    return Buffer.concat(parts);
}

/** Looks up a packet id by name in a minecraft-data protocol description. */
function findPacketId(protocol, state, direction, name) {
    const packetType = protocol?.[state]?.[direction]?.types?.packet;
    if (!Array.isArray(packetType)) return null;
    for (const field of packetType[1] || []) {
        if (field.name !== "name") continue;
        for (const [id, packetName] of Object.entries(field.type[1].mappings || {})) {
            if (packetName === name) return Number(id);
        }
    }
    return null;
}

module.exports = {
    validTransferTarget,
    createTransferGuard,
    createCookieStore,
    encodeCookieResponse,
    findPacketId
};
