package it.itzcrih.espoty.compat.modmenu;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import it.itzcrih.espoty.platform.McScreen;
import it.itzcrih.espoty.ui.screen.HubScreen;

public class ESpotyModMenuCompat implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> new McScreen(new HubScreen(), parent);
    }
}
