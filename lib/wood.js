"use strict";

// Tree detection helpers for the wood-chopping task. They take small getter
// functions instead of the Mineflayer world, so they are easy to test.

const key = (p) => `${p.x},${p.y},${p.z}`;

function isChoppableLog(name) {
    return typeof name === "string" && /_log$/.test(name) && !name.startsWith("stripped_");
}

/**
 * Collects the connected log blocks around `start` (a tree trunk and its
 * branches), lowest first. `nameAt(x,y,z)` returns the block name there.
 */
function collectTree(start, nameAt, limit = 60) {
    const seen = new Set([key(start)]);
    const queue = [start];
    const blocks = [];
    while (queue.length && blocks.length < limit) {
        const current = queue.shift();
        blocks.push(current);
        for (let dx = -1; dx <= 1; dx++) {
            for (let dy = -1; dy <= 1; dy++) {
                for (let dz = -1; dz <= 1; dz++) {
                    if (!dx && !dy && !dz) continue;
                    const next = { x: current.x + dx, y: current.y + dy, z: current.z + dz };
                    const id = key(next);
                    if (seen.has(id)) continue;
                    if (isChoppableLog(nameAt(next.x, next.y, next.z))) {
                        seen.add(id);
                        queue.push(next);
                    }
                }
            }
        }
    }
    return blocks.sort((a, b) => a.y - b.y || a.x - b.x || a.z - b.z);
}

/** A natural tree has leaves close to its top; a log cabin does not. */
function isNaturalTree(blocks, nameAt, radius = 2) {
    if (!blocks.length) return false;
    const top = blocks.reduce((best, block) => (block.y > best.y ? block : best), blocks[0]);
    for (let dx = -radius; dx <= radius; dx++) {
        for (let dy = -radius; dy <= radius; dy++) {
            for (let dz = -radius; dz <= radius; dz++) {
                const name = nameAt(top.x + dx, top.y + dy, top.z + dz);
                if (typeof name === "string" && name.endsWith("_leaves")) return true;
            }
        }
    }
    return false;
}

function countLogs(items) {
    return (items || []).reduce((sum, item) => (isChoppableLog(item.name) ? sum + item.count : sum), 0);
}

module.exports = { isChoppableLog, collectTree, isNaturalTree, countLogs };
