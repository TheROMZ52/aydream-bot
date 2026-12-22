"use strict";

// What the bot can be sent to collect with !gather, and the safety/tool
// checks around it. Pure data and helpers so they can be tested offline.

const AIR = new Set(["air", "cave_air", "void_air"]);
const TIERS = ["wooden", "golden", "stone", "iron", "diamond", "netherite"];

const BLOCK_TARGETS = {
    cobblestone: {
        label: "sang", blocks: ["stone", "cobblestone"], drops: ["cobblestone"], tool: "pickaxe",
        aliases: ["stone", "sang", "cobble", "cobblestone"]
    },
    coal: {
        label: "zoghal", blocks: ["coal_ore", "deepslate_coal_ore"], drops: ["coal"], tool: "pickaxe",
        aliases: ["coal", "zoghal"]
    },
    iron: {
        label: "ahan", blocks: ["iron_ore", "deepslate_iron_ore"], drops: ["raw_iron"], tool: "pickaxe", minTier: "stone",
        aliases: ["iron", "ahan"]
    },
    copper: {
        label: "mes", blocks: ["copper_ore", "deepslate_copper_ore"], drops: ["raw_copper"], tool: "pickaxe", minTier: "stone",
        aliases: ["copper", "mes"]
    },
    sand: {
        label: "shen", blocks: ["sand", "red_sand"], drops: ["sand", "red_sand"], tool: null,
        aliases: ["sand", "shen"]
    },
    gravel: {
        label: "shaghal", blocks: ["gravel"], drops: ["gravel", "flint"], tool: null,
        aliases: ["gravel", "shaghal"]
    },
    dirt: {
        label: "khak", blocks: ["dirt", "grass_block", "coarse_dirt"], drops: ["dirt", "coarse_dirt"], tool: null,
        aliases: ["dirt", "khak"]
    }
};

const SPECIAL_TARGETS = {
    wood: ["wood", "log", "logs", "choob", "tree", "trees"],
    food: ["food", "meat", "ghaza", "gosht", "ghazaa"],
    crops: ["crops", "crop", "farm", "mahsool", "mazrae", "mazraee"]
};

const FOOD_ANIMALS = ["cow", "pig", "chicken", "sheep", "rabbit"];
const MEAT_ITEMS = [
    "beef", "porkchop", "chicken", "mutton", "rabbit",
    "cooked_beef", "cooked_porkchop", "cooked_chicken", "cooked_mutton", "cooked_rabbit"
];

/** @returns {{kind: "block"|"wood"|"food"|"crops", key: string, def?: object} | null} */
function resolveGatherTarget(input) {
    const text = String(input ?? "").trim().toLowerCase();
    if (!text) return null;
    for (const [kind, words] of Object.entries(SPECIAL_TARGETS)) {
        if (words.includes(text)) return { kind, key: kind };
    }
    for (const [key, def] of Object.entries(BLOCK_TARGETS)) {
        if (def.aliases.includes(text) || key === text) return { kind: "block", key, def };
    }
    return null;
}

function targetList() {
    return ["wood", ...Object.keys(BLOCK_TARGETS), "food", "crops"];
}

/** A block is reachable without tunnelling when at least one side touches air. */
function isExposed(nameAt, pos) {
    const sides = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];
    return sides.some(([dx, dy, dz]) => AIR.has(nameAt(pos.x + dx, pos.y + dy, pos.z + dz)));
}

/** Never mine next to lava: breaking the block could release it. */
function isNearLava(nameAt, pos) {
    for (let dx = -1; dx <= 1; dx++) {
        for (let dy = -1; dy <= 1; dy++) {
            for (let dz = -1; dz <= 1; dz++) {
                if (nameAt(pos.x + dx, pos.y + dy, pos.z + dz) === "lava") return true;
            }
        }
    }
    return false;
}

/** Does the inventory hold a tool good enough for this target? */
function canHarvest(def, itemNames) {
    if (!def || !def.tool) return true;
    const tools = (itemNames || []).filter((name) => name.endsWith("_" + def.tool));
    if (!tools.length) return false;
    if (!def.minTier) return true;
    const minIndex = TIERS.indexOf(def.minTier);
    return tools.some((name) => TIERS.indexOf(name.slice(0, name.length - def.tool.length - 1)) >= minIndex);
}

function countByNames(items, names) {
    const wanted = new Set(names);
    return (items || []).reduce((sum, item) => (wanted.has(item.name) ? sum + item.count : sum), 0);
}

module.exports = {
    BLOCK_TARGETS,
    FOOD_ANIMALS,
    MEAT_ITEMS,
    resolveGatherTarget,
    targetList,
    isExposed,
    isNearLava,
    canHarvest,
    countByNames
};
