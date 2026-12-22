const test = require("node:test");
const assert = require("node:assert/strict");
const gather = require("../lib/gather");

test("resolveGatherTarget understands english and finglish", () => {
    assert.equal(gather.resolveGatherTarget("sang").key, "cobblestone");
    assert.equal(gather.resolveGatherTarget("Coal").key, "coal");
    assert.equal(gather.resolveGatherTarget("ahan").key, "iron");
    assert.equal(gather.resolveGatherTarget("shen").key, "sand");
    assert.equal(gather.resolveGatherTarget("khak").key, "dirt");
    assert.equal(gather.resolveGatherTarget("choob").kind, "wood");
    assert.equal(gather.resolveGatherTarget("ghaza").kind, "food");
    assert.equal(gather.resolveGatherTarget("mahsool").kind, "crops");
    assert.equal(gather.resolveGatherTarget("unobtainium"), null);
    assert.equal(gather.resolveGatherTarget(""), null);
});

test("targetList mentions every target", () => {
    const list = gather.targetList();
    for (const key of ["wood", "cobblestone", "coal", "iron", "copper", "sand", "gravel", "dirt", "food", "crops"]) {
        assert.ok(list.includes(key), key);
    }
});

function world(blocks) {
    const map = new Map(Object.entries(blocks));
    return (x, y, z) => map.get(`${x},${y},${z}`) || "stone";
}

test("isExposed needs an air side", () => {
    assert.equal(gather.isExposed(world({}), { x: 0, y: 0, z: 0 }), false);
    assert.equal(gather.isExposed(world({ "0,1,0": "air" }), { x: 0, y: 0, z: 0 }), true);
    assert.equal(gather.isExposed(world({ "1,0,0": "cave_air" }), { x: 0, y: 0, z: 0 }), true);
});

test("isNearLava checks the whole neighbourhood", () => {
    assert.equal(gather.isNearLava(world({}), { x: 0, y: 0, z: 0 }), false);
    assert.equal(gather.isNearLava(world({ "1,1,-1": "lava" }), { x: 0, y: 0, z: 0 }), true);
    assert.equal(gather.isNearLava(world({ "3,0,0": "lava" }), { x: 0, y: 0, z: 0 }), false);
});

test("canHarvest respects tool and tier", () => {
    const coal = gather.BLOCK_TARGETS.coal;
    const iron = gather.BLOCK_TARGETS.iron;
    const sand = gather.BLOCK_TARGETS.sand;
    assert.equal(gather.canHarvest(coal, []), false);
    assert.equal(gather.canHarvest(coal, ["wooden_pickaxe"]), true);
    assert.equal(gather.canHarvest(iron, ["wooden_pickaxe"]), false);
    assert.equal(gather.canHarvest(iron, ["golden_pickaxe"]), false);
    assert.equal(gather.canHarvest(iron, ["stone_pickaxe"]), true);
    assert.equal(gather.canHarvest(iron, ["wooden_pickaxe", "diamond_pickaxe"]), true);
    assert.equal(gather.canHarvest(sand, []), true);
    assert.equal(gather.canHarvest(null, []), true);
});

test("countByNames sums only the wanted items", () => {
    const items = [{ name: "coal", count: 5 }, { name: "coal", count: 3 }, { name: "stick", count: 9 }];
    assert.equal(gather.countByNames(items, ["coal"]), 8);
    assert.equal(gather.countByNames(items, ["raw_iron"]), 0);
    assert.equal(gather.countByNames(null, ["coal"]), 0);
});

test("meat counting covers raw and cooked", () => {
    assert.equal(gather.countByNames([{ name: "beef", count: 2 }, { name: "cooked_chicken", count: 3 }], gather.MEAT_ITEMS), 5);
});
