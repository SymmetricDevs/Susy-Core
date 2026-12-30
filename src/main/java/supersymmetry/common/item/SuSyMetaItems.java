package supersymmetry.common.item;

import static gregtech.common.items.MetaItems.SPRAY_EMPTY;
import static supersymmetry.common.metatileentities.multi.electric.MetaTileEntityCargoDronePad.*;
import static supersymmetry.common.metatileentities.storage.MetaTileEntityLockedCrate.BREACH_DURABILITY;

import java.util.Arrays;
import java.util.Collections;
import java.util.Objects;

import net.minecraft.client.resources.I18n;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;

import com.google.common.base.CaseFormat;

import gregtech.api.GTValues;
import gregtech.api.GregTechAPI;
import gregtech.api.items.armor.ArmorMetaItem;
import gregtech.api.items.materialitem.MetaPrefixItem;
import gregtech.api.items.metaitem.*;
import gregtech.api.items.metaitem.ElectricStats;
import gregtech.api.items.metaitem.MetaItem.MetaValueItem;
import gregtech.api.items.metaitem.MetaOreDictItem.OreDictValueItem;
import gregtech.api.items.metaitem.stats.IItemDurabilityManager;
import gregtech.api.unification.material.Material;
import gregtech.api.unification.material.info.MaterialIconSet;
import gregtech.api.unification.material.registry.MaterialRegistry;
import gregtech.api.unification.ore.OrePrefix;
import gregtech.api.unification.stack.UnificationEntry;
import gregtech.common.items.MetaItems;
import gregtech.common.items.behaviors.TooltipBehavior;
import supersymmetry.SuSyValues;
import supersymmetry.api.unification.ore.SusyOrePrefix;
import supersymmetry.common.blocks.SuSyBlocks;
import supersymmetry.common.item.armor.SuSyMetaArmor;
import supersymmetry.common.item.behavior.*;
import supersymmetry.common.item.behavior.ElectrodeDurabilityManager;
import supersymmetry.common.warfare.ammunition.PayloadShellBehaviour;
import supersymmetry.common.warfare.ammunition.WarheadBlueprintBehaviour;
import supersymmetry.common.warfare.payload.SuSyPayloads;

public class SuSyMetaItems {

    private static StandardMetaItem metaItem;
    public static SuSyArmorItem armorItem;
    public static MetaOreDictItem oreDictItem;
    public static MetaValueItem CATALYST_BED_SUPPORT_GRID;
    public static MetaValueItem CONVEYOR_STEAM;
    public static MetaValueItem PUMP_STEAM;
    public static MetaValueItem AIR_VENT;
    public static MetaValueItem RESTRICTIVE_FILTER;
    public static MetaValueItem TRACK_SEGMENT;
    public static MetaValueItem EARTH_ORBITAL_SCRAP;
    public static MetaValueItem TUNGSTEN_ELECTRODE;
    public static MetaValueItem CODE_BREACHER;
    public static MetaValueItem CODE_BREACHER_DEV;
    public static MetaValueItem SHAPE_MOLD_TARGET;
    public static MetaValueItem ENTITY_TAGGER;
    public static MetaValueItem FACTION_RADIO;
    public static MetaValueItem BASIC_CARGO_DRONE;
    public static MetaValueItem ADVANCED_CARGO_DRONE;
    public static MetaValueItem LOCATION_CARD;
    public static MetaValueItem ELITE_CARGO_DRONE;
    public static MetaValueItem CLAY_GRAPHITE_CRUCIBLE;
    public static MetaValueItem INTEL_CHIP;
    public static MetaValueItem INTEL_CHIP_FULL;
    public static MetaValueItem ENTITY_PROMOTER;
    public static MetaValueItem HYPER_DEFOLIANT;
    public static MetaValueItem SKYWATCH_CHIP;
    public static MetaValueItem FINGER_GUN;

    public static MetaValueItem WARHEAD_BLUEPRINT;

    public static MetaValueItem ARTILLERY_SHELL_50MM;
    public static MetaValueItem ARTILLERY_SHELL_380MM;

    public static MetaValueItem BOMB_SHELL_100MM;
    public static MetaValueItem BOMB_SHELL_200MM;
    public static MetaValueItem BOMB_SHELL_400MM;
    public static MetaValueItem BOMB_SHELL_1000MM;

    public static MetaValueItem IMPACT_FUZE;
    public static MetaValueItem DISTANCE_FUZE;
    public static MetaValueItem ALTITUDE_FUZE;
    public static MetaValueItem DELAYED_FUZE;

    public static MetaValueItem DATA_CARD;
    public static MetaValueItem DATA_CARD_ACTIVE;
    public static MetaValueItem DATA_CARD_MASTER_BLUEPRINT;
    public static MetaValueItem ROCKET_CONFIGURER;

    public static MetaValueItem AIR_DISPERSER;
    public static MetaValueItem OXYGEN_SENSOR;
    public static MetaValueItem AIRLOCK;

    public static ArmorMetaItem<?>.ArmorMetaValueItem SIMPLE_GAS_MASK;
    public static ArmorMetaItem<?>.ArmorMetaValueItem GAS_MASK;
    public static ArmorMetaItem<?>.ArmorMetaValueItem GAS_TANK;
    public static ArmorMetaItem<?>.ArmorMetaValueItem ASBESTOS_MASK;
    public static ArmorMetaItem<?>.ArmorMetaValueItem ASBESTOS_CHESTPLATE;
    public static ArmorMetaItem<?>.ArmorMetaValueItem ASBESTOS_LEGGINGS;
    public static ArmorMetaItem<?>.ArmorMetaValueItem ASBESTOS_BOOTS;
    public static ArmorMetaItem<?>.ArmorMetaValueItem REBREATHER_TANK;
    public static ArmorMetaItem<?>.ArmorMetaValueItem REFLECTIVE_MASK;
    public static ArmorMetaItem<?>.ArmorMetaValueItem REFLECTIVE_CHESTPLATE;
    public static ArmorMetaItem<?>.ArmorMetaValueItem REFLECTIVE_LEGGINGS;
    public static ArmorMetaItem<?>.ArmorMetaValueItem REFLECTIVE_BOOTS;
    public static ArmorMetaItem<?>.ArmorMetaValueItem FILTERED_TANK;
    public static ArmorMetaItem<?>.ArmorMetaValueItem NOMEX_MASK;
    public static ArmorMetaItem<?>.ArmorMetaValueItem NOMEX_CHESTPLATE;
    public static ArmorMetaItem<?>.ArmorMetaValueItem NOMEX_LEGGINGS;
    public static ArmorMetaItem<?>.ArmorMetaValueItem NOMEX_BOOTS;

    public static ArmorMetaItem<?>.ArmorMetaValueItem JET_WINGPACK;

    public static ArmorMetaItem<?>.ArmorMetaValueItem ASTRONAUT_HELMET;
    public static ArmorMetaItem<?>.ArmorMetaValueItem ASTRONAUT_CHESTPLATE;
    public static ArmorMetaItem<?>.ArmorMetaValueItem ASTRONAUT_LEGGINGS;
    public static ArmorMetaItem<?>.ArmorMetaValueItem ASTRONAUT_BOOTS;

    public static void initMetaItems() {
        metaItem = new StandardMetaItem();
        metaItem.setRegistryName("meta_item");
        oreDictItem = new MetaOreDictItem((short) 0);
        oreDictItem.setRegistryName("susy_oredict_item");
        armorItem = new SuSyMetaArmor();
        armorItem.setRegistryName("susy_armor");
        CatalystItems.init();

        for (MaterialRegistry registry : GregTechAPI.materialManager.getRegistries()) {
            String regName = CaseFormat.UPPER_CAMEL.to(CaseFormat.LOWER_UNDERSCORE, SusyOrePrefix.millBall.name());
            MetaPrefixItem metaOrePrefix = new MetaPrefixItem(registry, SusyOrePrefix.millBall) {

                @Override
                public void registerSubItems() {
                    for (Material material : registry) {
                        short i = (short) registry.getIDForObject(material);
                        if (canGenerate(SusyOrePrefix.millBall, material)) {
                            var metaItem = addItem(i,
                                    new UnificationEntry(SusyOrePrefix.millBall, material).toString());
                            metaItem.addComponents(MillBallDurabilityManager.INSTANCE);
                        }
                    }
                }
            };
            metaOrePrefix.setRegistryName(registry.getModid(), String.format("meta_%s", regName));
        }
    }

    public static void initSubItems() {
        initMetaItem();
        CatalystItems.initCatalysts();
    }

    private static void initMetaItem() {
        addExtraBehaviours();

        // IDs start at 1 for historical reasons. Do not renumber existing items.
        CATALYST_BED_SUPPORT_GRID = metaItem.addItem(1, "catalyst_bed_support_grid");
        CONVEYOR_STEAM = metaItem.addItem(2, "conveyor.steam").addComponents(
                new TooltipBehavior(lines -> Collections.addAll(lines, I18n.format("metaitem.conveyor.module.tooltip"),
                        I18n.format("gregtech.universal.tooltip.item_transfer_rate", 4))));
        PUMP_STEAM = metaItem.addItem(3, "pump.steam").addComponents(
                new TooltipBehavior(lines -> Collections.addAll(lines, I18n.format("metaitem.electric.pump.tooltip"),
                        I18n.format("gregtech.universal.tooltip.fluid_transfer_rate", 32))));
        AIR_VENT = metaItem.addItem(4, "air_vent").addComponents(
                new TooltipBehavior(lines -> lines.add(I18n.format("metaitem.air_vent.tooltip.1", 100))));

        TRACK_SEGMENT = metaItem.addItem(5, "track_segment").addComponents(
                new TooltipBehavior(lines -> lines.add(I18n.format("metaitem.track_segment.length_info"))));
        RESTRICTIVE_FILTER = metaItem.addItem(6, "restrictive_filter");
        EARTH_ORBITAL_SCRAP = metaItem.addItem(7, "orbital.scrap.earth").setMaxStackSize(8);

        CODE_BREACHER = metaItem.addItem(8, "code_breacher").setMaxStackSize(1)
                .addComponents((IItemDurabilityManager) itemStack -> {
                    int uses = itemStack.hasTagCompound() ? itemStack.getTagCompound().getInteger("Uses") : 0;
                    return (double) (BREACH_DURABILITY - uses) / BREACH_DURABILITY;
                });

        ENTITY_TAGGER = metaItem.addItem(9, "entity_tagger").setMaxStackSize(1);

        FACTION_RADIO = metaItem.addItem(10, "faction_radio").setMaxStackSize(1)
                .addComponents(new FactionRadioBehaviour());

        DATA_CARD = metaItem.addItem(11, "data_card").setMaxStackSize(1)
                .addComponents(new TooltipBehavior(lines -> lines.add(I18n.format("metaitem.data_card.tooltip.1"))));

        DATA_CARD_ACTIVE = metaItem.addItem(12, "data_card.active").setMaxStackSize(1)
                .addComponents(new DataCardBehavior(lines -> lines.add(I18n.format("metaitem.data_card.tooltip.1")),
                        Arrays.asList("name")));

        DATA_CARD_MASTER_BLUEPRINT = metaItem.addItem(13, "data_card.master_blueprint").setMaxStackSize(1)
                .addComponents(new BlueprintBehavior(_ -> {}, Arrays.asList("name")));

        TUNGSTEN_ELECTRODE = metaItem.addItem(14, "tungsten_electrode").setMaxStackSize(1)
                .addComponents(ElectrodeDurabilityManager.INSTANCE);

        ROCKET_CONFIGURER = metaItem.addItem(15, "rocket_configurer").setMaxStackSize(1)
                .addComponents(new RocketConfigBehavior());

        CODE_BREACHER_DEV = metaItem.addItem(16, "code_breacher_dev").setMaxStackSize(1);

        SHAPE_MOLD_TARGET = metaItem.addItem(17, "shape.mold.target");

        BASIC_CARGO_DRONE = metaItem.addItem(18, "cargo_drone.basic").setMaxStackSize(1)
                .addComponents(ElectricStats.createRechargeableBattery(basicDroneCharge, GTValues.MV));

        ADVANCED_CARGO_DRONE = metaItem.addItem(19, "cargo_drone.advanced").setMaxStackSize(1)
                .addComponents(ElectricStats.createRechargeableBattery(advancedDroneCharge, GTValues.HV));

        LOCATION_CARD = metaItem.addItem(20, "location_card").setMaxStackSize(1)
                .addComponents(new LocationCardBehavior());

        ELITE_CARGO_DRONE = metaItem.addItem(21, "cargo_drone.elite").setMaxStackSize(1)
                .addComponents(new HydrogenPoweredDroneBehavior(eliteDroneFuel));

        AIR_DISPERSER = metaItem.addItem(22, "air_disperser");

        OXYGEN_SENSOR = metaItem.addItem(23, "oxygen_sensor").setMaxStackSize(1)
                .addComponents(new OxygenSensorBehavior())
                .addComponents(ElectricStats.createElectricItem(16000, GTValues.LV));

        CLAY_GRAPHITE_CRUCIBLE = metaItem.addItem(24, "clay_graphite_crucible");

        AIRLOCK = metaItem.addItem(25, "airlock")
                .addComponents(new AirlockBehavior(SuSyBlocks.AIRLOCK_DOOR));

        ENTITY_PROMOTER = metaItem.addItem(26, "entity_promoter").setMaxStackSize(1);

        INTEL_CHIP = metaItem.addItem(27, "intel_chip").setMaxStackSize(1)
                .addComponents(IntelChipBehaviour.INSTANCE);

        INTEL_CHIP_FULL = metaItem.addItem(28, "intel_chip_full")
                .addComponents(IntelChipFullBehaviour.INSTANCE);
        HYPER_DEFOLIANT = metaItem.addItem(29, "hyper_defoliant")
                .addComponents(new HyperDefoliantBehavior());
        SKYWATCH_CHIP = metaItem.addItem(30, "skywatch_chip").setMaxStackSize(1)
                .addComponents(SkywatchChipBehaviour.INSTANCE);
      
        FINGER_GUN = metaItem.addItem(31, "finger.gun").setMaxStackSize(1)
                .addComponents(new FingerGunBehavior());

        WARHEAD_BLUEPRINT = metaItem.addItem(32, "blueprint.warhead").addComponents(new WarheadBlueprintBehaviour());

        IMPACT_FUZE = metaItem.addItem(33, "fuze.impact").setMaxStackSize(64);
        DISTANCE_FUZE = metaItem.addItem(34, "fuze.distance").setMaxStackSize(64);
        ALTITUDE_FUZE = metaItem.addItem(35, "fuze.altitude").setMaxStackSize(64);
        DELAYED_FUZE = metaItem.addItem(36, "fuze.delayed").setMaxStackSize(64);

        ARTILLERY_SHELL_50MM = metaItem.addItem(37, "shell.artillery.50mm").setMaxStackSize(64)
                .addComponents(new PayloadShellBehaviour(SuSyPayloads.ARTILLERY_SHELL_50MM));
        ARTILLERY_SHELL_380MM = metaItem.addItem(38, "shell.artillery.380mm").setMaxStackSize(1)
                .addComponents(new PayloadShellBehaviour(SuSyPayloads.ARTILLERY_SHELL_380MM));

        BOMB_SHELL_100MM = metaItem.addItem(39, "shell.bomb.100mm").setMaxStackSize(32)
                .addComponents(new PayloadShellBehaviour(SuSyPayloads.BOMB_SHELL_100MM));
        BOMB_SHELL_200MM = metaItem.addItem(40, "shell.bomb.200mm").setMaxStackSize(16)
                .addComponents(new PayloadShellBehaviour(SuSyPayloads.BOMB_SHELL_200MM));
        BOMB_SHELL_400MM = metaItem.addItem(41, "shell.bomb.400mm").setMaxStackSize(8)
                .addComponents(new PayloadShellBehaviour(SuSyPayloads.BOMB_SHELL_400MM));
        BOMB_SHELL_1000MM = metaItem.addItem(42, "shell.bomb.1000mm").setMaxStackSize(1)
                .addComponents(new PayloadShellBehaviour(SuSyPayloads.BOMB_SHELL_1000MM));
    }

    private static void addExtraBehaviours() {
        MetaItems.SPRAY_SOLVENT.addComponents(new PipeNetPainterBehavior(1024, SPRAY_EMPTY.getStackForm(), -1));
        for (int i = 0; i < EnumDyeColor.values().length; i++) {
            MetaItems.SPRAY_CAN_DYES[i].addComponents(new PipeNetPainterBehavior(512, SPRAY_EMPTY.getStackForm(), i));
        }
        MetaItems.DUCT_TAPE.addComponents(new TapeRepairBehavior());
    }

    private static void addTieredOredictItem(OreDictValueItem[] items, int id, int RGB, OrePrefix prefix) {
        for (int i = 0; i < items.length; i++) {
            items[i] = oreDictItem.addOreDictItem(id + i, SuSyValues.TierMaterials[i + 1].toString(), RGB,
                    MaterialIconSet.DULL, prefix,
                    I18n.format("susy.universal.catalysts.tooltip.tier", GTValues.V[i], GTValues.VN[i]));
        }
    }

    public static int isMetaItem(ItemStack i) {
        return (i.getItem() instanceof MetaItem<?>) && (i.getItem().equals(metaItem)) ?
                Objects.requireNonNull(((MetaItem<?>) i.getItem()).getItem(i)).metaValue : -1;
    }

    public static ItemStack getItem(String valueName) {
        MetaItem<?>.MetaValueItem item = metaItem.getItem(valueName);
        return item != null ? item.getStackForm() : ItemStack.EMPTY;
    }
}
