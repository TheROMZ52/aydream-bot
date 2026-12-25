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
    play: new Set(["declare_recipes", "declare_commands"])
};

// A command tree that only contains the root node. minecraft-protocol's chat
// plugin accepts it (commands are then sent without argument signatures).
const EMPTY_COMMAND_TREE = () => ({
    nodes: [{
        flags: { unused: 0, has_custom_suggestions: 0, has_redirect_node: 0, has_command: 0, command_node_type: 0 },
        children: []
    }],
    rootIndex: 0
});

/** Rejects trees whose indexes point outside the node list (what a misaligned decode produces). */
function isPlausibleCommandTree(params) {
    const nodes = params?.nodes;
    if (!Array.isArray(nodes) || !nodes[params.rootIndex]) return false;
    return nodes.every((node) =>
        Array.isArray(node.children) &&
        node.children.every((index) => Number.isInteger(index) && index >= 0 && index < nodes.length) &&
        (node.redirectNode === undefined || node.redirectNode === null || (node.redirectNode >= 0 && node.redirectNode < nodes.length)));
}

function fallbackParams(name, buffer, headerSize) {
    return name === "declare_commands"
        ? EMPTY_COMMAND_TREE()
        : { raw: buffer.subarray(headerSize) };
}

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

            const canFallback = Boolean(name && FALLBACK_PACKETS[state]?.has(name));
            const fallback = (why) => {
                stats.fallbacks++;
                reportOnce(
                    `fallback:${state}:${name}`,
                    `[protocol] ${name}: contains data from server mods that this client cannot decode (${why}); ` +
                    (name === "declare_commands" ? "using an empty command tree instead." : "passing it on unparsed.")
                );
                return {
                    data: { name, params: fallbackParams(name, buffer, id.size) },
                    metadata: { size: buffer.length },
                    buffer,
                    fullBuffer: buffer
                };
            };

            try {
                const packet = original(buffer);
                const left = buffer.length - packet.metadata.size;

                if (canFallback) {
                    const params = packet.data?.params;
                    if (left > 0) return fallback(`${left} undecoded trailing bytes`);
                    if (name === "declare_commands" && !isPlausibleCommandTree(params)) return fallback("invalid tree");
                }

                if (left > 0) {
                    stats.leftoverByPacket.set(name, (stats.leftoverByPacket.get(name) || 0) + 1);
                    reportOnce(
                        `leftover:${state}:${name}`,
                        `[protocol] ${name || "packet"}: ${left} undecoded trailing bytes (probably mod data); the decoded part was kept.`
                    );
                }
                return packet;
            } catch (error) {
                if (canFallback && error.partialReadError) return fallback(shortMessage(error));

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

module.exports = { installProtocolCompat, isPlausibleCommandTree, buildPacketNames, readVarInt, FALLBACK_PACKETS };
