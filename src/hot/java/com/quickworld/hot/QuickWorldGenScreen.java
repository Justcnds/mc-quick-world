package com.quickworld.hot;

import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_342;
import net.minecraft.class_437;

/**
 * Sub-screen A: World Type (Normal, Superflat + custom layers, Large Biomes, Amplified, Single Biome, Debug),
 * Seed input, Generate Structures & Bonus Chest checkboxes.
 */
public class QuickWorldGenScreen extends class_437 {
    private static final String[] BIOME_PRESETS = {
            "minecraft:plains",
            "minecraft:desert",
            "minecraft:forest",
            "minecraft:cherry_grove",
            "minecraft:taiga",
            "minecraft:snowy_plains",
            "minecraft:jungle",
            "minecraft:mushroom_fields",
            "minecraft:badlands",
            "minecraft:lush_caves"
    };

    private final class_437 parent;
    private long openedAtMs = System.currentTimeMillis();
    private class_342 seedBox;
    private class_342 flatLayersBox;

    public QuickWorldGenScreen(class_437 parent) {
        super(class_2561.method_43470("秒开新世界 · 世界类型与地形种子"));
        this.parent = parent;
    }

    private void syncAndSave() {
        QuickWorldConfig.get().save();
        StandbyPoolManager.get().invalidateStaleStandbys();
    }

    private void rebuild() {
        if (this.field_22787 != null) {
            QuickWorldGenScreen next = new QuickWorldGenScreen(this.parent);
            next.openedAtMs = this.openedAtMs;
            this.field_22787.method_1507(next);
        }
    }

    @Override
    protected void method_25426() {
        super.method_25426();
        QuickWorldConfig cfg = QuickWorldConfig.get();

        int panelW = Math.min(410, this.field_22789 - 16);
        int panelH = Math.min(260, this.field_22790 - 16);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;
        int colW = (panelW - 34) / 2;
        int col2X = left + 20 + colW;

        // World Preset Selector + Seed Box
        this.method_37063(new PixelButton(
                left + 14, top + 52, colW, 20,
                "世界类型: " + formatPreset(cfg.worldPreset),
                PixelButton.THEME_AMETHYST, PixelUiHelper.ICON_GLOBE, false,
                () -> {
                    cfg.worldPreset = switch (cfg.worldPreset) {
                        case "normal" -> "cninc:incremental";
                        case "cninc:incremental" -> "flat";
                        case "flat" -> "large_biomes";
                        case "large_biomes" -> "amplified";
                        case "amplified" -> "single_biome_surface";
                        case "single_biome_surface" -> "debug_all_block_states";
                        default -> "normal";
                    };
                    syncAndSave();
                    rebuild();
                }
        ));

        seedBox = new class_342(this.field_22793, col2X, top + 52, colW, 20, class_2561.method_43470("世界种子"));
        seedBox.method_1880(64);
        seedBox.method_1852(cfg.seed);
        seedBox.method_47404(class_2561.method_43470("留空 = 每次随机全新种子"));
        seedBox.method_1863(txt -> {
            cfg.seed = txt;
            syncAndSave();
        });
        this.method_37063(seedBox);

        // Structures & Bonus Chest Checkboxes
        this.method_37063(new PixelCheckbox(
                left + 14, top + 78, colW, 20,
                "生成建筑结构 (村庄/要塞/神殿等)", 0x10B981,
                () -> QuickWorldConfig.get().generateStructures,
                () -> { cfg.generateStructures = !cfg.generateStructures; syncAndSave(); }
        ));
        this.method_37063(new PixelCheckbox(
                col2X, top + 78, colW, 20,
                "在出生点生成奖励箱", 0xF59E0B,
                () -> QuickWorldConfig.get().bonusChest,
                () -> { cfg.bonusChest = !cfg.bonusChest; syncAndSave(); }
        ));

        // Single Biome Selector (useful for single_biome_surface OR flat biome)
        this.method_37063(new PixelButton(
                left + 14, top + 114, colW, 20,
                "单一群系模式群系: " + shortBiome(cfg.singleBiomeId),
                "single_biome_surface".equals(cfg.worldPreset) ? PixelButton.THEME_GOLD : PixelButton.THEME_SLATE,
                -1, false,
                () -> {
                    cfg.singleBiomeId = cycle(cfg.singleBiomeId, BIOME_PRESETS);
                    syncAndSave();
                    rebuild();
                }
        ));
        this.method_37063(new PixelButton(
                col2X, top + 114, colW, 20,
                "超平坦群系: " + shortBiome(cfg.flatBiomeId),
                "flat".equals(cfg.worldPreset) ? PixelButton.THEME_GOLD : PixelButton.THEME_SLATE,
                -1, false,
                () -> {
                    cfg.flatBiomeId = cycle(cfg.flatBiomeId, BIOME_PRESETS);
                    syncAndSave();
                    rebuild();
                }
        ));

        // Flat layers custom text + 4 quick flat templates
        flatLayersBox = new class_342(this.field_22793, left + 14, top + 150, panelW - 28, 19, class_2561.method_43470("超平坦层配置"));
        flatLayersBox.method_1880(160);
        flatLayersBox.method_1852(cfg.flatLayersSpec);
        flatLayersBox.method_47404(class_2561.method_43470("例如: minecraft:bedrock,2*minecraft:dirt,minecraft:grass_block"));
        flatLayersBox.method_1863(txt -> {
            cfg.flatLayersSpec = txt;
            syncAndSave();
        });
        this.method_37063(flatLayersBox);

        int w4 = (panelW - 40) / 4;
        int tplY = top + 174;
        this.method_37063(new PixelButton(left + 14, tplY, w4, 19, "经典平坦", PixelButton.THEME_EMERALD, -1, false, () -> {
            cfg.flatLayersSpec = "minecraft:bedrock,2*minecraft:dirt,minecraft:grass_block";
            syncAndSave(); rebuild();
        }));
        this.method_37063(new PixelButton(left + 18 + w4, tplY, w4, 19, "掘墓者梦", PixelButton.THEME_SLATE, -1, false, () -> {
            cfg.flatLayersSpec = "minecraft:bedrock,230*minecraft:stone,5*minecraft:dirt,minecraft:grass_block";
            syncAndSave(); rebuild();
        }));
        this.method_37063(new PixelButton(left + 22 + w4 * 2, tplY, w4, 19, "红石测试", PixelButton.THEME_CRIMSON, -1, false, () -> {
            cfg.flatLayersSpec = "minecraft:bedrock,3*minecraft:stone,52*minecraft:sandstone";
            syncAndSave(); rebuild();
        }));
        this.method_37063(new PixelButton(left + 26 + w4 * 3, tplY, w4, 19, "水世界", PixelButton.THEME_AMETHYST, -1, false, () -> {
            cfg.flatLayersSpec = "minecraft:bedrock,5*minecraft:stone,5*minecraft:dirt,5*minecraft:sand,90*minecraft:water";
            syncAndSave(); rebuild();
        }));

        // Footer
        int footY = top + panelH - 34;
        this.method_37063(new PixelButton(
                left + 14, footY, colW, 21,
                "清空种子 (恢复随机)",
                PixelButton.THEME_SLATE, -1, false,
                () -> { cfg.seed = ""; syncAndSave(); rebuild(); }
        ));
        this.method_37063(new PixelButton(
                col2X, footY, colW, 21,
                "< 返回主配置台",
                PixelButton.THEME_EMERALD, -1, true,
                this::method_25419
        ));
    }

    private static String cycle(String cur, String[] list) {
        for (int i = 0; i < list.length; i++) {
            if (list[i].equals(cur)) return list[(i + 1) % list.length];
        }
        return list[0];
    }

    private static String shortBiome(String id) {
        if (id == null) return "plains";
        return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
    }

    private static String formatPreset(String p) {
        return switch (p) {
            case "cninc:incremental" -> "§6增量世界 (Incremental)";
            case "flat" -> "§a超平坦 (Flat)";
            case "large_biomes" -> "§b巨型生物群系";
            case "amplified" -> "§e放大化 (高耸山脉)";
            case "single_biome_surface" -> "§d单一生物群系";
            case "debug_all_block_states" -> "§c调试世界";
            default -> "§f默认世界";
        };
    }

    @Override
    public void method_25419() {
        if (this.field_22787 != null && this.parent != null) {
            this.field_22787.method_1507(this.parent);
        } else {
            super.method_25419();
        }
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        this.method_25420(ctx, mouseX, mouseY, delta);
        PixelUiHelper.pushOpenTransform(ctx, openedAtMs, this.field_22789, this.field_22790);

        int panelW = Math.min(410, this.field_22789 - 16);
        int panelH = Math.min(260, this.field_22790 - 16);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_AMETHYST, left, top, panelW, panelH);
        PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_GLOBE, left + 14, top + 13, 16);
        ctx.method_25303(this.field_22793, "§d§l世界类型、种子与结构设置 §7(对齐原版世界选项卡)", left + 35, top + 16, 0xFFFFFF);
        ctx.method_25303(this.field_22793, "§7地形模式与指定种子 (右侧输入框留空即随机):", left + 14, top + 38, 0xCBD5E1);
        ctx.method_25303(this.field_22793, "§7超平坦方块层自定义与快捷预设模板:", left + 14, top + 138, 0xCBD5E1);

        super.method_25394(ctx, mouseX, mouseY, delta);
        PixelUiHelper.popTransform(ctx);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
