"use strict";

// Finglish (Persian written in Latin letters) small talk for the bot:
// greetings, answers to common chat lines, asking players for items and
// thanking them. Pure functions, so they can be tested without a server.

const FINGLISH_ITEMS = {
    nan: ["bread"],
    choob: ["oak_log", "birch_log", "spruce_log", "jungle_log", "acacia_log", "dark_oak_log"],
    almas: ["diamond"],
    ahan: ["iron_ingot"],
    tala: ["gold_ingot"],
    zoghal: ["coal"],
    sang: ["cobblestone"],
    khak: ["dirt"],
    sib: ["apple"],
    gosht: ["cooked_beef", "cooked_porkchop", "cooked_chicken"],
    steak: ["cooked_beef"]
};

const LABELS = {
    bread: "nan",
    apple: "sib",
    diamond: "almas",
    iron_ingot: "ahan",
    gold_ingot: "tala",
    coal: "zoghal",
    cobblestone: "sang",
    dirt: "khak",
    cooked_beef: "steak",
    cooked_porkchop: "gosht",
    cooked_chicken: "morgh"
};

const GREETING = /(^|[\s!.,،؟?@])(hi+|hello+|hey+|hlo|helo|salam+|sal+am|slm|sallam|hola|سلام|درود)(?=$|[\s!.,،؟?])/iu;
const THANKS = /(mersi|merci|mamnon|mamnoon|mmnon|tnx|thx|thanks?|thank you|مرسی|ممنون|دمت گرم|damet garm|eyval|ایول)/iu;
const BYE = /(khodahafez|khoda hafez|khdhafez|baye|bye|goodbye|cya|see you|خداحافظ)/iu;
const IS_BOT = /(bot i|bote|robot|ربات|are you a bot|to bot)/iu;
const NAME = /(esmet|esme to|esm to|your name|who are you|اسمت|تو کی)/iu;
const HOW = /(chetori|chetor|khobi|khubi|haletoon|haletoone|halet|how are you|how r u|چطوری|خوبی|حالت)/iu;

function pick(list, rng = Math.random) {
    return list[Math.min(list.length - 1, Math.floor(rng() * list.length))];
}

function detectIntent(message) {
    const text = String(message ?? "").toLowerCase();
    if (!text.trim()) return null;
    if (THANKS.test(text)) return "thanks";
    if (BYE.test(text)) return "bye";
    if (IS_BOT.test(text)) return "isBot";
    if (NAME.test(text)) return "name";
    const greeting = GREETING.test(text);
    const how = HOW.test(text);
    if (greeting && how) return "greetHow";
    if (how) return "how";
    if (greeting) return "greeting";
    return null;
}

function replyFor(intent, name, rng = Math.random) {
    switch (intent) {
        case "greeting":
            return pick([`salam ${name}!`, `salam ${name}, khobi?`, `hey ${name}, salam!`], rng);
        case "greetHow":
            return pick([`salam ${name}, khoobam to chetori?`, `salam ${name}! mersi khoobam, to chi?`], rng);
        case "how":
            return pick([`khoobam ${name}, to chetori?`, `mersi ${name}, khoobam!`], rng);
        case "thanks":
            return pick([`khahesh mikonam ${name}`, `ghabeli nadare ${name}`], rng);
        case "bye":
            return pick([`khodahafez ${name}!`, `bye ${name}, mibinamet`], rng);
        case "isBot":
            return pick([`are ${name}, man ye bot am`, `baleh ${name}, man Aydream am, ye bot`], rng);
        case "name":
            return pick([`man Aydream am ${name}, ye bot`, `esmam Aydream e ${name}`], rng);
        default:
            return null;
    }
}

function genericReply(name, rng = Math.random) {
    return pick([`baleh ${name}?`, `hmm, mige ${name}?`, `aha ${name}, motevajeh shodam`], rng);
}

function greet(name, rng = Math.random) {
    return pick([`salam ${name}!`, `salam ${name}, khosh oomadi`, `hey ${name}, chetori?`], rng);
}

function askForItem(name, label, count = 1, rng = Math.random) {
    const amount = count > 1 ? `${count} ta ` : "";
    return pick([
        `${name} age ${amount}${label} dari lotfan bede be man, mamnoon misham`,
        `salam ${name}, mishe ${amount}${label} behem bedi? mersi`,
        `${name} jan ${amount}${label} lazem daram, kamak mikoni?`
    ], rng);
}

function thankFor(name, label, rng = Math.random) {
    const who = name ? " " + name : "";
    const forWhat = label ? " baraye " + label : "";
    return pick([
        `mersi${who}${forWhat}, kheili lotf kardi`,
        `mamnoon${who}, dast-et dard nakone!`,
        `eyval${who}!`
    ], rng);
}

function itemLabel(itemName) {
    const name = String(itemName || "");
    if (/(^|_)log$/.test(name) && !name.startsWith("stripped_")) return "choob";
    return LABELS[name] || name.replace(/_/g, " ");
}

/** Turns what a player/owner typed ("nan", "bread", "oak logs") into an item id, or null. */
function resolveItemName(input, itemNames) {
    const known = itemNames instanceof Set ? itemNames : new Set(itemNames || []);
    const text = String(input ?? "").trim().toLowerCase().replace(/\s+/g, "_");
    if (!text) return null;
    const variants = [text, text.replace(/s$/, ""), text.replace(/s$/, "") + "s"];
    for (const variant of variants) {
        if (known.has(variant)) return variant;
    }
    const finglish = FINGLISH_ITEMS[text] || FINGLISH_ITEMS[text.replace(/s$/, "")];
    if (finglish) {
        for (const candidate of finglish) {
            if (known.has(candidate)) return candidate;
        }
    }
    return null;
}

/** Does an inventory item satisfy a wanted item? Any natural log counts for any wanted log. */
function itemMatches(wanted, inventoryName) {
    if (!wanted || !inventoryName) return false;
    if (wanted === inventoryName) return true;
    const isLog = (value) => /_log$/.test(value) && !value.startsWith("stripped_");
    return isLog(wanted) && isLog(inventoryName);
}

/** Per-key cooldown plus a global "at most N messages per window" limit. */
function createRateLimiter({ perKeyMs = 30_000, globalMax = 6, globalWindowMs = 60_000, now = Date.now } = {}) {
    const lastByKey = new Map();
    let globalTimes = [];
    return {
        allow(key) {
            const current = now();
            globalTimes = globalTimes.filter((time) => current - time < globalWindowMs);
            if (globalTimes.length >= globalMax) return false;
            const last = lastByKey.get(key);
            if (last !== undefined && current - last < perKeyMs) return false;
            lastByKey.set(key, current);
            globalTimes.push(current);
            return true;
        }
    };
}

module.exports = {
    detectIntent,
    replyFor,
    genericReply,
    greet,
    askForItem,
    thankFor,
    itemLabel,
    resolveItemName,
    itemMatches,
    createRateLimiter
};
