package com.quickworld.shell;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public class QuickWorldModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            QuickWorldHotEngine e = QuickWorldBridge.getEngine();
            if (e != null && QuickWorldBridge.isClientPhysicalHost()) {
                return e.createConfigScreen(parent);
            }
            return parent;
        };
    }
}
