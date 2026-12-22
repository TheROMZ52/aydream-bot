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
const DOING = /(chikar mikoni|chi kar mikoni|chekar mikoni|chi mikoni|what are you doing|wyd|kar mikoni)/iu;
const WHERE = /(kojayi|koja i|koja hasti|where are you)/iu;
const BEG = /(bede be man|bede behem|bedi behem|give me|chizi bede|item bede)/iu;
const HELP = /(komak|help me|کمک)/iu;
const SORRY = /(bebakhshid|bebakhshin|sorry|ببخشید)/iu;
const PRAISE = /(afarin|aferin|good bot|ali bood|nice bot|آفرین|عالی)/iu;
const LAUGH = /(haha|hehe|lol|lmao|\bxd\b|خخخ|هاها)/iu;
const WELCOME = /(khosh omadi|khosh oomadi|welcome|خوش اومدی|خوش آمدی)/iu;
const MORNING = /(sobh bekheyr|sobh bekhair|good morning|صبح بخیر)/iu;
const NIGHT = /(shab bekheyr|shab bekhair|good night|شب بخیر)/iu;

function pick(list, rng = Math.random) {
    return list[Math.min(list.length - 1, Math.floor(rng() * list.length))];
}

function detectIntent(message) {
    const text = String(message ?? "").toLowerCase();
    if (!text.trim()) return null;
    if (THANKS.test(text)) return "thanks";
    if (BYE.test(text)) return "bye";
    if (WELCOME.test(text)) return "welcome";
    if (MORNING.test(text)) return "morning";
    if (NIGHT.test(text)) return "night";
    if (IS_BOT.test(text)) return "isBot";
    if (NAME.test(text)) return "name";
    if (DOING.test(text)) return "doing";
    if (WHERE.test(text)) return "where";
    if (BEG.test(text)) return "beg";
    if (HELP.test(text)) return "help";
    if (SORRY.test(text)) return "sorry";
    if (PRAISE.test(text)) return "praise";
    if (LAUGH.test(text)) return "laugh";
    const greeting = GREETING.test(text);
    const how = HOW.test(text);
    if (greeting && how) return "greetHow";
    if (how) return "how";
    if (greeting) return "greeting";
    return null;
}

/** `context` may carry { busy: boolean, wantedLabel: string } for the "what are you doing" answers. */
function replyFor(intent, name, rng = Math.random, context = {}) {
    switch (intent) {
        case "greeting":
            return pick([`salam ${name}!`, `salam ${name}, khobi?`, `hey ${name}, salam!`, `salam salam ${name}!`, `${name} salam, che khabar?`], rng);
        case "greetHow":
            return pick([`salam ${name}, khoobam to chetori?`, `salam ${name}! mersi khoobam, to chi?`, `salam ${name}, alhamdolellah khoobam, to khobi?`], rng);
        case "how":
            return pick([`khoobam ${name}, to chetori?`, `mersi ${name}, khoobam!`, `khoobam ${name}, toam khobi?`, `are khoobam, to chi ${name}?`], rng);
        case "thanks":
            return pick([`khahesh mikonam ${name}`, `ghabeli nadare ${name}`, `dast-et dard nakone ${name}`, `vazife bood ${name}`], rng);
        case "bye":
            return pick([`khodahafez ${name}!`, `bye ${name}, mibinamet`, `be salamat ${name}, baz biya`, `khoda negahdar ${name}`], rng);
        case "welcome":
            return pick([`mersi ${name}!`, `mamnoon ${name}, lotf dari`, `merci ${name}, khoshhalam`], rng);
        case "morning":
            return pick([`sobh bekheyr ${name}!`, `sobh-et bekheyr ${name}, ruz khoobi dashte bashi`], rng);
        case "night":
            return pick([`shab bekheyr ${name}!`, `shab khosh ${name}, khoob bekhab`], rng);
        case "isBot":
            return pick([`are ${name}, man ye bot am`, `baleh ${name}, man Aydream am, ye bot`, `man bot am ${name}, vali dostdaram ba shoma harf bezanam`], rng);
        case "name":
            return pick([`man Aydream am ${name}, ye bot`, `esmam Aydream e ${name}`, `Aydream ${name}, khoshbakhtam`], rng);
        case "doing":
            if (context.wantedLabel) return pick([`donbale ${context.wantedLabel} am ${name}, dari?`, `daram ${context.wantedLabel} jam mikonam ${name}`], rng);
            return context.busy
                ? pick([`daram kar mikonam ${name}, mashghoolam`, `ye kari daram anjam midam ${name}`], rng)
                : pick([`hichi ${name}, bikaram, to chikar mikoni?`, `ye kam estefade nakardam, to chi ${name}?`], rng);
        case "where":
            return pick([`inja am ${name}`, `hamin nazdika am ${name}`, `man inja am ${name}, to koja?`], rng);
        case "beg":
            return pick([`bebakhshid ${name}, man chizi nadaram bedam`, `sorry ${name}, khodam khalie`, `${name} jan man khodam donbale chiz am`], rng);
        case "help":
            return pick([`chi shode ${name}? chikar mitoonam bokonam?`, `${name} begoo chi shod, shayad komak konam`], rng);
        case "sorry":
            return pick([`ghabeli nadare ${name}`, `eshkali nadare ${name}`, `moshkeli nist ${name}`], rng);
        case "praise":
            return pick([`mersi ${name}!`, `lotf dari ${name}`, `ghorbanet ${name}, khoshhalam`], rng);
        case "laugh":
            return pick([`hahaha ${name}`, `khaaaa ${name}`, `haha`, `lol ${name}`], rng);
        default:
            return null;
    }
}

const IDLE_LINES = [
    "kasi nan dare?",
    "che ruz-e khoobi",
    "age kasi kari ba man dasht begoo",
    "inja kheili khoshgele",
    "man ye bot am, ba man harf bezanid",
    "kasi mikhad ba ham ye kari konim?",
    "chera hame sakhtan?",
    "aya kasi sang ya choob lazem dare?"
];

function idleLine(rng = Math.random) {
    return pick(IDLE_LINES, rng);
}

function genericReply(name, rng = Math.random) {
    return pick([`baleh ${name}?`, `hmm, mige ${name}?`, `aha ${name}, motevajeh shodam`, `${name} jan chi shod?`, `are ${name}, goosh midam`, `hmm ${name}, jaleb bood`], rng);
}

function greet(name, rng = Math.random) {
    return pick([`salam ${name}!`, `salam ${name}, khosh oomadi`, `hey ${name}, chetori?`, `${name} salam, khobi?`, `salam ${name} jan!`], rng);
}

function askForItem(name, label, count = 1, rng = Math.random) {
    const amount = count > 1 ? `${count} ta ` : "";
    return pick([
        `${name} age ${amount}${label} dari lotfan bede be man, mamnoon misham`,
        `salam ${name}, mishe ${amount}${label} behem bedi? mersi`,
        `${name} jan ${amount}${label} lazem daram, kamak mikoni?`,
        `${name} agar ${amount}${label} ezafi dari behem bede, kheili mamnoon misham`,
        `hey ${name}, ${amount}${label} dari? lotfan behem bede`
    ], rng);
}

function thankFor(name, label, rng = Math.random) {
    const who = name ? " " + name : "";
    const forWhat = label ? " baraye " + label : "";
    return pick([
        `mersi${who}${forWhat}, kheili lotf kardi`,
        `mamnoon${who}, dast-et dard nakone!`,
        `eyval${who}!`,
        `kheili mersi${who}, jaye kheili khoob bood`,
        `ghorbanet${who}, mamnoon!`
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
function createRateLimiter({ perKeyMs = 8_000, globalMax = 20, globalWindowMs = 60_000, now = Date.now } = {}) {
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
    idleLine,
    greet,
    askForItem,
    thankFor,
    itemLabel,
    resolveItemName,
    itemMatches,
    createRateLimiter
};
