package com.teus.projectrpg.service.skirmish;

import com.teus.projectrpg.skirmish.service.SkirmishSettings;
import com.teus.projectrpg.skirmish.type.AdvantageMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkirmishSettingsTest {

    @Test
    void advantageMode_defaultsToTheCharacterMode() {
        assertEquals(AdvantageMode.CHARACTER, new SkirmishSettings().getAdvantageMode());
    }

    @Test
    void advantageMode_remembersTheChosenMode() {
        SkirmishSettings settings = new SkirmishSettings();

        settings.setAdvantageMode(AdvantageMode.GROUP);

        assertEquals(AdvantageMode.GROUP, settings.getAdvantageMode());
    }
}
