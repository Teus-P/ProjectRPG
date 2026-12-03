package com.teus.projectrpg.skirmish;

import com.teus.projectrpg.characteristic.type.CharacteristicType;
import com.teus.projectrpg.skill.type.SkillType;
import com.teus.projectrpg.skirmish.dto.AdvantageModeDto;
import com.teus.projectrpg.skirmish.dto.AttackTestRequestDto;
import com.teus.projectrpg.skirmish.dto.AttackTestResultDto;
import com.teus.projectrpg.skirmish.dto.DefenderOptionDto;
import com.teus.projectrpg.skirmish.service.SkirmishGroupService;
import com.teus.projectrpg.skirmish.service.SkirmishService;
import com.teus.projectrpg.skirmish.service.SkirmishSettings;
import com.teus.projectrpg.skirmish.type.AdvantageMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class SkirmishControllerTest {

    @Mock
    private SkirmishService skirmishService;

    @Mock
    private SkirmishGroupService skirmishGroupService;

    @Mock
    private SkirmishSettings skirmishSettings;

    @InjectMocks
    private SkirmishController skirmishController;

    @Test
    void attackTest_returnsTheResultOfTheService() {
        AttackTestRequestDto request = new AttackTestRequestDto();
        AttackTestResultDto expected = new AttackTestResultDto();
        Mockito.when(skirmishService.resolveAttackTest(request)).thenReturn(expected);

        AttackTestResultDto result = skirmishController.attackTest(request);

        assertSame(expected, result);
        Mockito.verify(skirmishService).resolveAttackTest(request);
    }

    @Test
    void defenderOptions_returnsTheOptionsOfTheCharacter() {
        List<DefenderOptionDto> expected = List.of(
                new DefenderOptionDto(SkillType.DODGE, CharacteristicType.AGILITY, 40));
        Mockito.when(skirmishService.findDefenderOptions(2L)).thenReturn(expected);

        List<DefenderOptionDto> result = skirmishController.defenderOptions(2L);

        assertEquals(expected, result);
        Mockito.verify(skirmishService).findDefenderOptions(2L);
    }

    @Test
    void advantageMode_returnsTheCurrentMode() {
        Mockito.when(skirmishSettings.getAdvantageMode()).thenReturn(AdvantageMode.GROUP);

        assertEquals(new AdvantageModeDto(AdvantageMode.GROUP), skirmishController.advantageMode());
    }

    @Test
    void changeAdvantageMode_setsTheModeAndReturnsIt() {
        AdvantageModeDto request = new AdvantageModeDto(AdvantageMode.GROUP);

        AdvantageModeDto result = skirmishController.changeAdvantageMode(request);

        assertEquals(request, result);
        Mockito.verify(skirmishSettings).setAdvantageMode(AdvantageMode.GROUP);
    }

    @Test
    void changeAdvantageMode_rejectsAMissingMode() {
        assertThrows(ResponseStatusException.class,
                () -> skirmishController.changeAdvantageMode(new AdvantageModeDto(null)));
        Mockito.verifyNoInteractions(skirmishSettings);
    }
}
