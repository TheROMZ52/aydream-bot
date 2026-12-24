"use strict";

// Compatibility layer for servers whose packets carry data defined by mods
// (Fabric/Forge). A client without those mods cannot decode that data, but it
// must not lose the connection or drown in multi-megabyte error dumps.
//
// What it does, per protocol state:
//   * packets in FALLBACK_PACKETS whose payload cannot be decoded are handed on
//     as { raw: Buffer } instead of being dropped (declare_recipes: modded
//     recipe types such as "create:mixing" have no schema in minecraft-data);
//   * every other packet keeps the normal behaviour (a decode error still drops
//     that single packet), but the problem is reported with the packet name;
//   * a packet that decodes with bytes left over is reported once per name.

const minecraftData = require("minecraft-data");

// Only packets whose content is explicitly extensible by mods belong here.
const FALLBACK_PACKETS = {
    play: new Set(["declare_recipes"])
};

function readVarInt(buffer) {
    let value = 0;
    let shift = 0;
    for (let i = 0; i < 5 && i < buffer.length; i++) {
        const byte = buffer[i];
        value |= (byte & 0x7f) << shift;
        if ((byte & 0x80) === 0) return { value, size: i + 1 };
        shift += 7;
    }
    return null;
}

/** id -> packet name for one state/direction of a minecraft-data protocol. */
function buildPacketNames(protocol, state, direction) {
    const packetType = protocol?.[state]?.[direction]?.types?.packet;
    const names = new Map();
    if (!Array.isArray(packetType)) return names;
    for (const field of packetType[1] || []) {
        if (field.name !== "name") continue;
        for (const [id, name] of Object.entries(field.type[1].mappings || {})) {
            names.set(Number(id), name);
        }
    }
    return names;
}

function shortMessage(error) {
    return String(error?.message || error).split("\n")[0].slice(0, 160);
}

/**
 * @param {object} client  a minecraft-protocol client
 * @param {{log?: Function, version?: string}} options
 * @returns {{stats: {fallbacks: number, droppedByPacket: Map, leftoverByPacket: Map}}}
 */
function installProtocolCompat(client, options = {}) {
    const log = options.log || (() => {});
    const stats = { fallbacks: 0, droppedByPacket: new Map(), leftoverByPacket: new Map() };
    const namesByState = new Map();
    const reported = new Set();

    function reportOnce(key, message) {
        if (reported.has(key)) return;
        reported.add(key);
        log(message);
    }

    function packetNames(state) {
        if (!namesByState.has(state)) {
            const protocol = minecraftData(client.version).protocol;
            namesByState.set(state, buildPacketNames(protocol, state, "toClient"));
        }
        return namesByState.get(state);
    }

    function wrap() {
        const deserializer = client.deserializer;
        const state = client.protocolState;
        if (!deserializer || deserializer.__aydreamCompat) return;
        deserializer.__aydreamCompat = true;
        // protodef would print the whole packet as hex; we report concisely instead
        deserializer.noErrorLogging = true;

        const original = deserializer.parsePacketBuffer.bind(deserializer);

        deserializer.parsePacketBuffer = (buffer) => {
            const id = readVarInt(buffer);
            const name = id ? packetNames(state).get(id.value) : undefined;

            try {
                const packet = original(buffer);
                if (packet.metadata.size < buffer.length) {
                    const left = buffer.length - packet.metadata.size;
                    stats.leftoverByPacket.set(name, (stats.leftoverByPacket.get(name) || 0) + 1);
                    reportOnce(
                        `leftover:${state}:${name}`,
                        `[protocol] ${name || "packet"}: ${left} undecoded trailing bytes (probably mod data); the decoded part was kept.`
                    );
                }
                return packet;
            } catch (error) {
                if (name && FALLBACK_PACKETS[state]?.has(name) && error.partialReadError) {
                    stats.fallbacks++;
                    reportOnce(
                        `fallback:${state}:${name}`,
                        `[protocol] ${name}: contains data from server mods that this client cannot decode; passing it on unparsed (${buffer.length} bytes).`
                    );
                    return {
                        data: { name, params: { raw: buffer.subarray(id.size) } },
                        metadata: { size: buffer.length },
                        buffer,
                        fullBuffer: buffer
                    };
                }

                if (error.partialReadError) {
                    stats.droppedByPacket.set(name, (stats.droppedByPacket.get(name) || 0) + 1);
                    reportOnce(
                        `drop:${state}:${name}`,
                        `[protocol] ${name || "packet"} dropped: ${shortMessage(error)}`
                    );
                }
                throw error;
            }
        };
    }

    wrap();
    // minecraft-protocol replaces the deserializer whenever the state changes
    client.on("state", wrap);

    return { stats };
}

module.exports = { installProtocolCompat, buildPacketNames, readVarInt, FALLBACK_PACKETS };
