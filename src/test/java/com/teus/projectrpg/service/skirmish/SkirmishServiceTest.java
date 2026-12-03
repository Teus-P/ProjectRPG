package com.teus.projectrpg.service.skirmish;

import com.teus.projectrpg.bodylocalization.entity.BodyLocalizationEntity;
import com.teus.projectrpg.bodylocalization.type.BodyLocalizationType;
import com.teus.projectrpg.character.entity.*;
import com.teus.projectrpg.character.mapper.CharacterContext;
import com.teus.projectrpg.character.mapper.SkirmishCharacterMapper;
import com.teus.projectrpg.character.service.CharacterService;
import com.teus.projectrpg.character.service.SkirmishCharacterService;
import com.teus.projectrpg.characteristic.entity.CharacteristicEntity;
import com.teus.projectrpg.characteristic.type.CharacteristicType;
import com.teus.projectrpg.condition.dto.ConditionDto;
import com.teus.projectrpg.condition.entity.ConditionEntity;
import com.teus.projectrpg.condition.type.ConditionType;
import com.teus.projectrpg.skill.entity.SkillEntity;
import com.teus.projectrpg.skill.type.SkillType;
import com.teus.projectrpg.skirmish.dto.AttackResultDto;
import com.teus.projectrpg.skirmish.dto.AttackTestRequestDto;
import com.teus.projectrpg.skirmish.dto.AttackTestResultDto;
import com.teus.projectrpg.skirmish.dto.DefenderOptionDto;
import com.teus.projectrpg.skirmish.dto.ShieldChangeDto;
import com.teus.projectrpg.skirmish.service.SkirmishSettings;
import com.teus.projectrpg.skirmish.type.AdvantageMode;
import com.teus.projectrpg.skirmish.type.AttackTestOutcome;
import com.teus.projectrpg.skirmish.type.DamageMode;
import com.teus.projectrpg.weapon.entity.WeaponEntity;
import com.teus.projectrpg.weapon.entity.WeaponGroupEntity;
import com.teus.projectrpg.weapon.entity.WeaponQualityEntity;
import com.teus.projectrpg.weapon.entity.WeaponQualityValueEntity;
import com.teus.projectrpg.weapon.entity.WeaponTypeEntity;
import com.teus.projectrpg.weapon.type.WeaponGroupType;
import com.teus.projectrpg.weapon.type.WeaponQualityType;
import com.teus.projectrpg.weapon.type.WeaponType;
import com.teus.projectrpg.skirmish.dto.EndTurnCheckDto;
import com.teus.projectrpg.skirmish.dto.ReceivedDamageDto;
import com.teus.projectrpg.skirmish.dto.TestDto;
import com.teus.projectrpg.skirmish.service.SkirmishServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class SkirmishServiceTest {

    @Autowired
    private SkirmishServiceImpl skirmishService;

    @Autowired
    private SkirmishSettings skirmishSettings;

    @Autowired
    private SkirmishCharacterMapper skirmishCharacterMapper;

    @Autowired
    private CharacterContext characterContext;

    @MockitoBean
    private SkirmishCharacterService skirmishCharacterService;

    @MockitoBean
    private CharacterService characterService;

    private EndTurnCheckDto endTurnCheck;

    private TestDto createTestDto(SkirmishCharacterEntity character, ConditionType bleeding) {
        TestDto test = new TestDto();
        test.setSkirmishCharacter(skirmishCharacterMapper.toDto(character, characterContext));
        test.setCondition(new ConditionDto(bleeding));
        test.setModifier(0);
        test.setFeasible(true);
        return test;
    }

    @AfterEach
    void resetAdvantageMode() {
        skirmishSettings.setAdvantageMode(AdvantageMode.CHARACTER);
    }

    @BeforeEach
    public void setUp() {
        endTurnCheck = new EndTurnCheckDto();
        endTurnCheck.setTests(new ArrayList<>());
    }

    @Test
    void endTurnCheck_whenDead_dontCreateTests() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setCurrentWounds(0);
        character.setIsDead(true);
        addCondition(ConditionType.BLEEDING, 3, 0, character);
        addCondition(ConditionType.POISON, 3, 0, character);
        addCondition(ConditionType.STUNNED, 3, 0, character);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        assertTrue(endTurnCheck.getTests().isEmpty());
    }

    @Test
    void endTurnCheck_whenBleeding_receiveThreeDamage() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.BLEEDING, 3, 0, character);
        int woundsBefore = character.getCurrentWounds();

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        assertEquals(woundsBefore - 3, character.getCurrentWounds());
    }

    @Test
    void endTurnCheck_whenBleeding_receiveUnconscious() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.BLEEDING, 4, 0, character);
        character.setCurrentWounds(3);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);
        Optional<CharacterConditionEntity> unconsciousCondition = character.getConditionByType(ConditionType.UNCONSCIOUS);

        assertEquals(0, character.getCurrentWounds());
        assertTrue(unconsciousCondition.isPresent());
        assertEquals(4, unconsciousCondition.get().getCounter());
    }

    @Test
    void endTurnCheck_whenBleedingAndUnconscious_createTest() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.BLEEDING, 4, 0, character);
        addCondition(ConditionType.UNCONSCIOUS, 1, 0, character);
        character.setCurrentWounds(0);
        TestDto test = createTestDto(character, ConditionType.BLEEDING);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        assertTrue(endTurnCheck.getTests().contains(test));
    }

    @Test
    void endTurnCheck_whenDeafened_removeOneStatus() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.DEAFENED, 2, 0, character);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        Optional<CharacterConditionEntity> deafenedCondition = character.getConditionByType(ConditionType.DEAFENED);
        assertTrue(deafenedCondition.isPresent());
        assertEquals(1, deafenedCondition.get().getValue());
    }

    @Test
    void endTurnCheck_whenDeafened_removeWholeCondition() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.DEAFENED, 1, 0, character);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        assertEquals(0, character.getCharacter().getConditions().size());
    }

    @Test
    void endTurnCheck_whenStunned_createTest() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.STUNNED, 1, 0, character);
        TestDto test = createTestDto(character, ConditionType.STUNNED);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        assertTrue(endTurnCheck.getTests().contains(test));
    }

    @Test
    void endTurnCheck_whenBlinded_removeOneCounter() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.BLINDED, 1, 2, character);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        Optional<CharacterConditionEntity> blindedCondition = character.getConditionByType(ConditionType.BLINDED);
        assertTrue(blindedCondition.isPresent());
        assertEquals(1, blindedCondition.get().getCounter());
    }

    @Test
    void endTurnCheck_whenBlinded_removeWholeCondition() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.BLINDED, 1, 1, character);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        Optional<CharacterConditionEntity> blindedCondition = character.getConditionByType(ConditionType.BLINDED);
        assertTrue(blindedCondition.isEmpty());
    }

    @Test
    void endTurnCheck_whenBlinded_removeOneCondition() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.BLINDED, 2, 1, character);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        Optional<CharacterConditionEntity> blindedCondition = character.getConditionByType(ConditionType.BLINDED);
        assertTrue(blindedCondition.isPresent());
        assertEquals(1, blindedCondition.get().getValue());
    }

    @Test
    void endTurnCheck_whenBroken_createTest() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.BROKEN, 1, 0, character);
        TestDto test = createTestDto(character, ConditionType.BROKEN);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        assertTrue(endTurnCheck.getTests().contains(test));
    }

    @Test
    void endTurnCheck_whenAblaze_createTest() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.ABLAZE, 3, 0, character);
        TestDto test = createTestDto(character, ConditionType.ABLAZE);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        assertTrue(endTurnCheck.getTests().contains(test));
    }

    @Test
    void endTurnCheck_whenSurprised_removeCondition() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.SURPRISED, 1, 0, character);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        assertTrue(character.getCharacter().getConditions().isEmpty());
    }

    @Test
    void endTurnCheck_whenPoison_removeThreeWoundsAndCreateTest() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.POISON, 3, 0, character);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        Optional<TestDto> poisonTest = endTurnCheck.getTests()
                .stream()
                .filter(t -> t.getCondition().getName().equals(ConditionType.POISON))
                .findFirst();

        assertTrue(poisonTest.isPresent());
        assertTrue(character.getConditionByType(ConditionType.POISON).isPresent());
        assertEquals(7, character.getCurrentWounds());
    }

    @Test
    void endTurnCheck_whenUnconsciousWithZeroValue_decreaseCounter() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.UNCONSCIOUS, 0, 3, character);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        Optional<CharacterConditionEntity> unconscious = character.getConditionByType(ConditionType.UNCONSCIOUS);
        assertTrue(unconscious.isPresent());
        assertEquals(0, unconscious.get().getValue());
        assertEquals(2, unconscious.get().getCounter());
    }

    @Test
    void endTurnCheck_whenUnconsciousWithZeroValue_setOneValueAfterCounterIsDown() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.UNCONSCIOUS, 0, 1, character);

        mockFindAllCharacters(Collections.singletonList(character));
        skirmishService.endTurnCheck(endTurnCheck);

        Optional<CharacterConditionEntity> unconscious = character.getConditionByType(ConditionType.UNCONSCIOUS);
        assertTrue(unconscious.isPresent());
        assertEquals(1, unconscious.get().getValue());
        assertEquals(0, unconscious.get().getCounter());
    }

    @Test
    void endTurnCheckAfterTests_whenBleeding_remainAlive_ifResultHigherThanStatusLevel() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setCurrentWounds(0);
        addCondition(ConditionType.BLEEDING, 2, 0, character);
        addCondition(ConditionType.UNCONSCIOUS, 1, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), null, ConditionType.BLEEDING, 0, 30,
                true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertFalse(character.getIsDead());
    }

    @Test
    void endTurnCheckAfterTests_whenBleeding_becomeDead_ifResultLowerThanStatusLevel() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setCurrentWounds(0);
        addCondition(ConditionType.BLEEDING, 2, 0, character);
        addCondition(ConditionType.UNCONSCIOUS, 1, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), null, ConditionType.BLEEDING, 0, 20,
                true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getIsDead());
    }

    @Test
    void endTurnCheckAfterTests_whenBleeding_removeOneCondition_IfDouble() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setCurrentWounds(0);
        addCondition(ConditionType.BLEEDING, 2, 0, character);
        addCondition(ConditionType.UNCONSCIOUS, 1, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), null, ConditionType.BLEEDING, 0, 11,
                true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.BLEEDING).isPresent());
        assertEquals(1, character.getConditionByType(ConditionType.BLEEDING).get().getValue());
    }

    @Test
    void endTurnCheckAfterTests_whenBleeding_removeWholeCondition_IfDouble() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setCurrentWounds(0);
        addCondition(ConditionType.BLEEDING, 1, 0, character);
        addCondition(ConditionType.UNCONSCIOUS, 1, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), null, ConditionType.BLEEDING, 0, 11,
                true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.BLEEDING).isEmpty());
    }

    @Test
    void endTurnCheckAfterTests_whenStunned_removeOneCondition_ifZeroSuccessPoints() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.STUNNED, 4, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.ENDURANCE,
                ConditionType.STUNNED, 0, 40, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.STUNNED).isPresent());
        assertEquals(3, character.getConditionByType(ConditionType.STUNNED).get().getValue());
    }

    @Test
    void endTurnCheckAfterTests_whenStunned_removeTwoConditions_ifOneSuccessPoint() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.STUNNED, 4, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.ENDURANCE,
                ConditionType.STUNNED, 0, 39, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.STUNNED).isPresent());
        assertEquals(2, character.getConditionByType(ConditionType.STUNNED).get().getValue());
    }

    @Test
    void endTurnCheckAfterTests_whenStunned_removeWholeCondition() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.STUNNED, 3, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.ENDURANCE,
                ConditionType.STUNNED, 0, 29, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.STUNNED).isEmpty());
        assertTrue(character.getConditionByType(ConditionType.FATIGUED).isPresent());
        assertEquals(1, character.getConditionByType(ConditionType.FATIGUED).get().getValue());
    }

    @Test
    void endTurnCheckAfterTests_whenBroken_removeOneCondition_ifZeroSuccessPoints() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.BROKEN, 2, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.COOL, ConditionType.BROKEN, 0,
                40, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.BROKEN).isPresent());
        assertEquals(1, character.getConditionByType(ConditionType.BROKEN).get().getValue());
    }

    @Test
    void endTurnCheckAfterTests_whenBroken_removeWholeCondition() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.BROKEN, 2, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.COOL, ConditionType.BROKEN, 0,
                39, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.BROKEN).isEmpty());
        assertTrue(character.getConditionByType(ConditionType.FATIGUED).isPresent());
        assertEquals(1, character.getConditionByType(ConditionType.FATIGUED).get().getValue());
    }

    @Test
    void endTurnCheckAfterTests_whenBrokenAndFatigued_addOneLevelToFatiguedAfterRemovingBroken() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.BROKEN, 1, 0, character);
        addCondition(ConditionType.FATIGUED, 1, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.COOL, ConditionType.BROKEN, 0,
                39, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.BROKEN).isEmpty());
        assertTrue(character.getConditionByType(ConditionType.FATIGUED).isPresent());
        assertEquals(2, character.getConditionByType(ConditionType.FATIGUED).get().getValue());
    }

    @Test
    void endTurnCheckAfterTests_whenStunnedAndBrokenWithTestWhichIsNotFeasible_removeStunnedLeaveBroken() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.BROKEN, 2, 0, character);
        addCondition(ConditionType.STUNNED, 1, 0, character);

        TestDto brokenTestDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.COOL,
                ConditionType.BROKEN, 0, 0, false);

        TestDto stunnedTestDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.ENDURANCE,
                ConditionType.STUNNED, 1, 0, true);

        endTurnCheck.setTests(Arrays.asList(brokenTestDto, stunnedTestDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.BROKEN).isPresent());
        assertEquals(2, character.getConditionByType(ConditionType.BROKEN).get().getValue());
        assertTrue(character.getConditionByType(ConditionType.STUNNED).isEmpty());
        assertTrue(character.getConditionByType(ConditionType.FATIGUED).isPresent());
        assertEquals(1, character.getConditionByType(ConditionType.FATIGUED).get().getValue());
    }

    @Test
    void endTurnCheckAfterTests_whenAblaze_receiveFourDamage() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.ABLAZE, 2, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), null, ConditionType.ABLAZE, 0, 8, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.ABLAZE).isPresent());
        assertEquals(2, character.getConditionByType(ConditionType.ABLAZE).get().getValue());
        assertEquals(6, character.getCurrentWounds());
    }

    @Test
    void endTurnCheckAfterTests_whenAblaze_setDead() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.ABLAZE, 6, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), null, ConditionType.ABLAZE, 0, 10, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.ABLAZE).isEmpty());
        assertEquals(0, character.getCurrentWounds());
        assertTrue(character.getIsDead());
    }

    @Test
    void endTurnCheckAfterTests_whenPoison_removeOneCondition_ifZeroSuccessPoints() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.POISON, 4, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.ENDURANCE, ConditionType.POISON,
                0, 40, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.POISON).isPresent());
        assertEquals(3, character.getConditionByType(ConditionType.POISON).get().getValue());
    }

    @Test
    void endTurnCheckAfterTests_whenPoison_removeThreeCondition_ifTwoSuccessPoints() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.POISON, 4, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.ENDURANCE, ConditionType.POISON,
                0, 20, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.POISON).isPresent());
        assertEquals(1, character.getConditionByType(ConditionType.POISON).get().getValue());
    }

    @Test
    void endTurnCheckAfterTests_whenPoison_removeWholeCondition() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.POISON, 3, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.ENDURANCE, ConditionType.POISON,
                0, 29, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.POISON).isEmpty());
        assertTrue(character.getConditionByType(ConditionType.FATIGUED).isPresent());
        assertEquals(1, character.getConditionByType(ConditionType.FATIGUED).get().getValue());
    }

    @Test
    void endTurnCheckAfterTests_whenPoison_setIsDeadIfUnconsciousAndTestFailed() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.POISON, 3, 0, character);
        addCondition(ConditionType.UNCONSCIOUS, 1, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.ENDURANCE, ConditionType.POISON,
                0, 41, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.POISON).isPresent());
        assertTrue(character.getConditionByType(ConditionType.UNCONSCIOUS).isPresent());
        assertTrue(character.getIsDead());
    }

    @Test
    void endTurnCheckAfterTests_whenPoison_dontSetIsDeadIfUnconsciousAndTestSucceeded() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.POISON, 3, 0, character);
        addCondition(ConditionType.UNCONSCIOUS, 1, 0, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.ENDURANCE, ConditionType.POISON,
                0, 39, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.POISON).isPresent());
        assertTrue(character.getConditionByType(ConditionType.UNCONSCIOUS).isPresent());
        assertFalse(character.getIsDead());
    }

    @Test
    void endTurnCheckAfterTests_whenPoison_dontSetIsDeadIfUnconsciousAreOnlyCounterAndTestFailed() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.POISON, 3, 0, character);
        addCondition(ConditionType.UNCONSCIOUS, 0, 3, character);

        TestDto testDto = new TestDto(skirmishCharacterMapper.toDto(character, characterContext), SkillType.ENDURANCE, ConditionType.POISON,
                0, 41, true);
        endTurnCheck.setTests(Collections.singletonList(testDto));

        mockFindSkirmishCharacterById(character);
        skirmishService.endTurnCheckAfterTests(endTurnCheck);

        assertTrue(character.getConditionByType(ConditionType.POISON).isPresent());
        assertTrue(character.getConditionByType(ConditionType.UNCONSCIOUS).isPresent());
        assertFalse(character.getIsDead());
    }

    @Test
    void receiveDamage_removeFourWounds_ifWeaponIsDamaging() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setAdvantage(2);

        ReceivedDamageDto receivedDamageDto = new ReceivedDamageDto();
        receivedDamageDto.setDamage(10);
        receivedDamageDto.setCharacterId(character.getId());
        receivedDamageDto.setBodyLocalization(BodyLocalizationType.BODY);
        receivedDamageDto.setIsWeaponUndamaging(false);
        receivedDamageDto.setIsLosingTest(true);
        receivedDamageDto.setIsSuddenDeath(true);
        receivedDamageDto.setIsIgnoringArmor(false);

        mockFindSkirmishCharacterById(character);
        skirmishService.receiveDamage(receivedDamageDto);

        assertEquals(6, character.getCurrentWounds());
        assertEquals(0, character.getAdvantage());
    }

    @Test
    void previewDamage_manualMode_showsWhatTheTargetMitigatesWithoutChangingWounds() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();

        ReceivedDamageDto receivedDamageDto = new ReceivedDamageDto();
        receivedDamageDto.setDamage(10);
        receivedDamageDto.setCharacterId(character.getId());
        receivedDamageDto.setBodyLocalization(BodyLocalizationType.BODY);
        receivedDamageDto.setIsWeaponUndamaging(false);
        receivedDamageDto.setIsIgnoringArmor(false);

        mockFindSkirmishCharacterById(character);
        AttackResultDto result = skirmishService.previewDamage(receivedDamageDto);

        assertEquals(10, result.getDamage());
        assertEquals(4, result.getToughnessBonus());
        assertEquals(2, result.getArmorReduction());
        assertEquals(4, result.getWoundsLost());
        assertEquals(10, character.getCurrentWounds());
    }

    @Test
    void previewDamage_attackWithHackAgainstAShield_damagesTheShieldInsteadOfTheArmor() {
        SkirmishCharacterEntity attacker = this.createSkirmishCharacterTestList().getFirst();
        attacker.setId(1L);
        SkirmishCharacterEntity target = this.createSkirmishCharacterTestList().getFirst();
        target.setId(2L);

        WeaponEntity axe = testWeapon(10L, "AXE", "Topór", "HACK", WeaponQualityType.HACK, null);
        WeaponEntity shield = testWeapon(5L, "SHIELD", "Tarcza", "SHIELD", WeaponQualityType.SHIELD, "2");
        addTestWeapon(attacker, axe);
        addTestWeapon(target, shield);

        ReceivedDamageDto request = new ReceivedDamageDto();
        request.setMode(DamageMode.ATTACK);
        request.setAttackerId(1L);
        request.setWeaponId(10L);
        request.setCharacterId(2L);
        request.setBodyLocalization(BodyLocalizationType.BODY);
        request.setShieldWeaponId(5L);

        mockFindSkirmishCharacterById(attacker);
        mockFindSkirmishCharacterById(target);
        AttackResultDto result = skirmishService.previewDamage(request);

        assertTrue(result.isDamagesShield());
        assertEquals(0, result.getDestroyArmorValue());
        assertEquals(new ShieldChangeDto("Tarcza", 2, 1), result.getShieldChange());
        assertEquals(2 + 2, result.getArmorReduction());
        assertEquals(1, target.getCharacter().getWeapons().size());
        assertEquals(shield, target.getCharacter().getWeapons().getFirst().getWeapon());
    }

    @Test
    void resolveAttackTest_melee_usesTheSkillOfTheWeaponGroupAndFallsBackToCharacteristics() {
        SkirmishCharacterEntity attacker = this.createSkirmishCharacterTestList().getFirst();
        attacker.setId(1L);
        attacker.setAdvantage(1);
        SkirmishCharacterEntity target = this.createSkirmishCharacterTestList().getFirst();
        target.setId(2L);
        WeaponEntity rapier = groupedWeapon(10L, WeaponGroupType.FENCING);
        addTestWeapon(attacker, rapier);
        addTestSkill(attacker, SkillType.MELEE_FENCING, 55);
        mockFindSkirmishCharacterById(attacker);
        mockFindSkirmishCharacterById(target);

        AttackTestResultDto result = skirmishService.resolveAttackTest(attackTestRequest(10L, 30, 50));

        assertTrue(result.isOpposed());
        assertEquals(SkillType.MELEE_FENCING, result.getAttacker().skillType());
        assertNull(result.getAttacker().characteristicType());
        assertEquals(55 + 10, result.getAttacker().target());
        assertEquals(3, result.getAttacker().successLevel());
        assertNull(result.getDefender().skillType());
        assertEquals(CharacteristicType.AGILITY, result.getDefender().characteristicType());
        assertEquals(-1, result.getDefender().successLevel());
        assertEquals(AttackTestOutcome.HIT, result.getOutcome());
        assertEquals(4, result.getDamageSuccessLevel());
        assertEquals(BodyLocalizationType.HEAD, result.getBodyLocalization());
    }

    @Test
    void resolveAttackTest_melee_defendsWithTheBestOptionUnlessAnotherIsChosen() {
        SkirmishCharacterEntity attacker = this.createSkirmishCharacterTestList().getFirst();
        attacker.setId(1L);
        SkirmishCharacterEntity target = this.createSkirmishCharacterTestList().getFirst();
        target.setId(2L);
        addTestWeapon(attacker, groupedWeapon(10L, WeaponGroupType.BASIC));
        addTestWeapon(target, groupedWeapon(11L, WeaponGroupType.PARRY));
        addTestSkill(target, SkillType.DODGE, 35);
        addTestSkill(target, SkillType.MELEE_PARRY, 62);
        mockFindSkirmishCharacterById(attacker);
        mockFindSkirmishCharacterById(target);

        AttackTestResultDto best = skirmishService.resolveAttackTest(attackTestRequest(10L, 30, 50));
        AttackTestRequestDto dodgeRequest = attackTestRequest(10L, 30, 50);
        dodgeRequest.setDefenderSkill(SkillType.DODGE);
        AttackTestResultDto dodge = skirmishService.resolveAttackTest(dodgeRequest);

        assertEquals(SkillType.MELEE_PARRY, best.getDefender().skillType());
        assertEquals(62, best.getDefender().target());
        assertEquals(SkillType.DODGE, dodge.getDefender().skillType());
        assertEquals(35, dodge.getDefender().target());
        assertEquals(List.of(SkillType.MELEE_PARRY, SkillType.DODGE),
                best.getDefenderOptions().stream().map(option -> option.skillType()).toList());
    }

    @Test
    void findAttackWeapons_listsTheStrongestWeaponFirst() {
        SkirmishCharacterEntity attacker = this.createSkirmishCharacterTestList().getFirst();
        attacker.setId(1L);
        WeaponEntity dagger = groupedWeapon(10L, WeaponGroupType.BASIC);
        dagger.setDamage(1);
        WeaponEntity sword = groupedWeapon(11L, WeaponGroupType.BASIC);
        sword.setDamage(6);
        WeaponEntity club = groupedWeapon(12L, WeaponGroupType.BASIC);
        club.setDamage(3);
        attacker.getCharacter().setWeapons(new ArrayList<>(List.of(owned(attacker, dagger), owned(attacker, sword), owned(attacker, club))));
        mockFindSkirmishCharacterById(attacker);

        List<Long> ids = skirmishService.findAttackWeapons(1L).stream().map(weapon -> weapon.getId()).toList();

        assertEquals(List.of(11L, 12L, 10L), ids.subList(0, 3));
    }

    private CharacterWeaponEntity owned(SkirmishCharacterEntity character, WeaponEntity weapon) {
        CharacterWeaponEntity owned = new CharacterWeaponEntity();
        owned.setCharacter(character.getCharacter());
        owned.setWeapon(weapon);
        owned.setValue(1);
        return owned;
    }

    @Test
    void findDefenderOptions_listsTheDefencesBestFirst() {
        SkirmishCharacterEntity target = this.createSkirmishCharacterTestList().getFirst();
        target.setId(2L);
        addTestWeapon(target, groupedWeapon(11L, WeaponGroupType.PARRY));
        addTestSkill(target, SkillType.DODGE, 35);
        addTestSkill(target, SkillType.MELEE_PARRY, 62);
        mockFindSkirmishCharacterById(target);

        List<DefenderOptionDto> options = skirmishService.findDefenderOptions(2L);

        assertEquals(List.of(SkillType.MELEE_PARRY, SkillType.DODGE), options.stream().map(DefenderOptionDto::skillType).toList());
        assertEquals(List.of(62, 35), options.stream().map(DefenderOptionDto::value).toList());
    }

    @Test
    void resolveAttackTest_melee_targetWithoutWeaponsCanDefendWithItsFists() {
        SkirmishCharacterEntity attacker = this.createSkirmishCharacterTestList().getFirst();
        attacker.setId(1L);
        SkirmishCharacterEntity target = this.createSkirmishCharacterTestList().getFirst();
        target.setId(2L);
        addTestWeapon(attacker, groupedWeapon(10L, WeaponGroupType.BASIC));
        mockFindSkirmishCharacterById(attacker);
        mockFindSkirmishCharacterById(target);
        AttackTestRequestDto request = attackTestRequest(10L, 30, 50);
        request.setDefenderSkill(SkillType.MELEE_BRAWLING);

        AttackTestResultDto result = skirmishService.resolveAttackTest(request);

        assertEquals(CharacteristicType.WEAPON_SKILL, result.getDefender().characteristicType());
        assertEquals(40, result.getDefender().target());
    }

    @Test
    void resolveAttackTest_ranged_isASingleTestAgainstTheBallisticSkill() {
        SkirmishCharacterEntity attacker = this.createSkirmishCharacterTestList().getFirst();
        attacker.setId(1L);
        SkirmishCharacterEntity target = this.createSkirmishCharacterTestList().getFirst();
        target.setId(2L);
        WeaponEntity bow = groupedWeapon(10L, WeaponGroupType.BOW);
        bow.getWeaponType().setName(WeaponType.RANGED);
        addTestWeapon(attacker, bow);
        mockFindSkirmishCharacterById(attacker);
        mockFindSkirmishCharacterById(target);

        AttackTestResultDto result = skirmishService.resolveAttackTest(attackTestRequest(10L, 20, null));

        assertFalse(result.isOpposed());
        assertNull(result.getDefender());
        assertEquals(CharacteristicType.BALLISTIC_SKILL, result.getAttacker().characteristicType());
        assertEquals(AttackTestOutcome.HIT, result.getOutcome());
        assertEquals(2, result.getDamageSuccessLevel());
    }

    @Test
    void resolveAttackTest_rejectsAMissingParticipantAndAnUnknownDefence() {
        SkirmishCharacterEntity attacker = this.createSkirmishCharacterTestList().getFirst();
        attacker.setId(1L);
        SkirmishCharacterEntity target = this.createSkirmishCharacterTestList().getFirst();
        target.setId(2L);
        addTestWeapon(attacker, groupedWeapon(10L, WeaponGroupType.BASIC));
        mockFindSkirmishCharacterById(attacker);
        mockFindSkirmishCharacterById(target);
        AttackTestRequestDto unknownDefence = attackTestRequest(10L, 30, 50);
        unknownDefence.setDefenderSkill(SkillType.MELEE_POLEARM);
        AttackTestRequestDto withoutWeapon = attackTestRequest(null, 30, 50);

        assertThrows(ResponseStatusException.class, () -> skirmishService.resolveAttackTest(unknownDefence));
        assertThrows(ResponseStatusException.class, () -> skirmishService.resolveAttackTest(withoutWeapon));
    }

    @Test
    void resolveAttackTest_characterMode_addsTheAdvantageOfBothSides() {
        SkirmishCharacterEntity attacker = this.createSkirmishCharacterTestList().getFirst();
        attacker.setId(1L);
        attacker.setAdvantage(2);
        SkirmishCharacterEntity target = this.createSkirmishCharacterTestList().getFirst();
        target.setId(2L);
        target.setAdvantage(1);
        addTestWeapon(attacker, groupedWeapon(10L, WeaponGroupType.FENCING));
        addTestSkill(attacker, SkillType.MELEE_FENCING, 55);
        mockFindSkirmishCharacterById(attacker);
        mockFindSkirmishCharacterById(target);

        AttackTestResultDto result = skirmishService.resolveAttackTest(attackTestRequest(10L, 30, 50));

        assertEquals(20, result.getAttacker().advantageBonus());
        assertEquals(55 + 20, result.getAttacker().target());
        assertEquals(10, result.getDefender().advantageBonus());
        assertEquals(40 + 10, result.getDefender().target());
    }

    @Test
    void resolveAttackTest_groupMode_ignoresTheAdvantageOfBothSides() {
        skirmishSettings.setAdvantageMode(AdvantageMode.GROUP);
        SkirmishCharacterEntity attacker = this.createSkirmishCharacterTestList().getFirst();
        attacker.setId(1L);
        attacker.setAdvantage(2);
        SkirmishCharacterEntity target = this.createSkirmishCharacterTestList().getFirst();
        target.setId(2L);
        target.setAdvantage(1);
        addTestWeapon(attacker, groupedWeapon(10L, WeaponGroupType.FENCING));
        addTestSkill(attacker, SkillType.MELEE_FENCING, 55);
        mockFindSkirmishCharacterById(attacker);
        mockFindSkirmishCharacterById(target);

        AttackTestResultDto result = skirmishService.resolveAttackTest(attackTestRequest(10L, 30, 50));

        assertEquals(0, result.getAttacker().advantageBonus());
        assertEquals(55, result.getAttacker().target());
        assertEquals(0, result.getDefender().advantageBonus());
        assertEquals(40, result.getDefender().target());
        assertEquals(-1, result.getDefender().successLevel());
    }

    @Test
    void receiveDamage_groupMode_dontRemoveAdvantages() {
        skirmishSettings.setAdvantageMode(AdvantageMode.GROUP);
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setAdvantage(2);
        ReceivedDamageDto receivedDamageDto = new ReceivedDamageDto();
        receivedDamageDto.setDamage(10);
        receivedDamageDto.setCharacterId(character.getId());
        receivedDamageDto.setBodyLocalization(BodyLocalizationType.BODY);
        receivedDamageDto.setIsWeaponUndamaging(false);
        receivedDamageDto.setIsLosingTest(true);
        receivedDamageDto.setIsSuddenDeath(true);
        receivedDamageDto.setIsIgnoringArmor(false);
        mockFindSkirmishCharacterById(character);

        skirmishService.receiveDamage(receivedDamageDto);

        assertEquals(6, character.getCurrentWounds());
        assertEquals(2, character.getAdvantage());
    }

    @Test
    void receiveDamage_groupMode_undamagingWeaponLosingTestKeepsAdvantages() {
        skirmishSettings.setAdvantageMode(AdvantageMode.GROUP);
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setAdvantage(2);
        ReceivedDamageDto receivedDamageDto = new ReceivedDamageDto();
        receivedDamageDto.setDamage(4);
        receivedDamageDto.setCharacterId(character.getId());
        receivedDamageDto.setBodyLocalization(BodyLocalizationType.BODY);
        receivedDamageDto.setIsWeaponUndamaging(true);
        receivedDamageDto.setIsLosingTest(true);
        receivedDamageDto.setIsSuddenDeath(true);
        receivedDamageDto.setIsIgnoringArmor(false);
        mockFindSkirmishCharacterById(character);

        skirmishService.receiveDamage(receivedDamageDto);

        assertEquals(10, character.getCurrentWounds());
        assertEquals(2, character.getAdvantage());
    }

    private AttackTestRequestDto attackTestRequest(Long weaponId, Integer attackerRoll, Integer defenderRoll) {
        AttackTestRequestDto request = new AttackTestRequestDto();
        request.setAttackerId(1L);
        request.setTargetId(2L);
        request.setWeaponId(weaponId);
        request.setAttackerRoll(attackerRoll);
        request.setDefenderRoll(defenderRoll);
        return request;
    }

    private WeaponEntity groupedWeapon(Long id, WeaponGroupType group) {
        WeaponEntity weapon = testWeapon(id, "WEAPON_" + id, "Broń " + id, group.name(), WeaponQualityType.PRECISE, null);
        WeaponGroupEntity weaponGroup = new WeaponGroupEntity();
        weaponGroup.setName(group);
        weapon.setWeaponGroup(weaponGroup);
        return weapon;
    }

    private void addTestSkill(SkirmishCharacterEntity character, SkillType skillType, int value) {
        SkillEntity skill = new SkillEntity();
        skill.setName(skillType);
        CharacterSkillEntity owned = new CharacterSkillEntity();
        owned.setCharacter(character.getCharacter());
        owned.setModel(skill);
        owned.setValue(value);
        character.getCharacter().getSkills().add(owned);
    }

    private WeaponEntity testWeapon(Long id, String name, String nameTranslation, String group,
                                    WeaponQualityType qualityType, String qualityValue) {
        WeaponEntity weapon = new WeaponEntity();
        weapon.setId(id);
        weapon.setName(name);
        weapon.setNameTranslation(nameTranslation);
        weapon.setIsBaseWeapon(true);
        weapon.setIsDamagedVariant(false);
        weapon.setDamage(4);
        weapon.setIsUsingStrength(true);
        WeaponTypeEntity type = new WeaponTypeEntity();
        type.setName(WeaponType.MELEE);
        weapon.setWeaponType(type);
        WeaponQualityEntity quality = new WeaponQualityEntity();
        quality.setName(qualityType);
        WeaponQualityValueEntity value = new WeaponQualityValueEntity();
        value.setWeapon(weapon);
        value.setWeaponQuality(quality);
        value.setValue(qualityValue);
        weapon.setWeaponQualities(new ArrayList<>(List.of(value)));
        return weapon;
    }

    private void addTestWeapon(SkirmishCharacterEntity character, WeaponEntity weapon) {
        CharacterWeaponEntity owned = new CharacterWeaponEntity();
        owned.setCharacter(character.getCharacter());
        owned.setWeapon(weapon);
        owned.setValue(1);
        character.getCharacter().setWeapons(new ArrayList<>(List.of(owned)));
    }

    @Test
    void previewDamage_manualDestroyArmorWithAShield_damagesTheShieldInsteadOfTheArmor() {
        SkirmishCharacterEntity target = this.createSkirmishCharacterTestList().getFirst();
        addTestWeapon(target, testWeapon(5L, "SHIELD", "Tarcza", "SHIELD", WeaponQualityType.SHIELD, "2"));

        ReceivedDamageDto request = new ReceivedDamageDto();
        request.setDamage(10);
        request.setCharacterId(target.getId());
        request.setBodyLocalization(BodyLocalizationType.BODY);
        request.setIsWeaponUndamaging(false);
        request.setIsIgnoringArmor(false);
        request.setDestroyArmorValue(1);
        request.setShieldWeaponId(5L);

        mockFindSkirmishCharacterById(target);
        AttackResultDto result = skirmishService.previewDamage(request);

        assertTrue(result.isDamagesShield());
        assertEquals(0, result.getDestroyArmorValue());
        assertEquals(new ShieldChangeDto("Tarcza", 2, 1), result.getShieldChange());
        assertEquals(2 + 2, result.getArmorReduction());
    }

    @Test
    void previewDamage_manualWithAShieldButNothingToDestroy_leavesTheShieldAlone() {
        SkirmishCharacterEntity target = this.createSkirmishCharacterTestList().getFirst();
        addTestWeapon(target, testWeapon(5L, "SHIELD", "Tarcza", "SHIELD", WeaponQualityType.SHIELD, "2"));

        ReceivedDamageDto request = new ReceivedDamageDto();
        request.setDamage(10);
        request.setCharacterId(target.getId());
        request.setBodyLocalization(BodyLocalizationType.BODY);
        request.setIsWeaponUndamaging(false);
        request.setIsIgnoringArmor(false);
        request.setDestroyArmorValue(0);
        request.setShieldWeaponId(5L);

        mockFindSkirmishCharacterById(target);
        AttackResultDto result = skirmishService.previewDamage(request);

        assertFalse(result.isDamagesShield());
        assertNull(result.getShieldChange());
    }

    @Test
    void receiveDamage_removeSurprised() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        addCondition(ConditionType.SURPRISED, 1, 0, character);
        character.setAdvantage(2);

        ReceivedDamageDto receivedDamageDto = new ReceivedDamageDto();
        receivedDamageDto.setDamage(9);
        receivedDamageDto.setCharacterId(character.getId());
        receivedDamageDto.setBodyLocalization(BodyLocalizationType.BODY);
        receivedDamageDto.setIsWeaponUndamaging(false);
        receivedDamageDto.setIsLosingTest(true);
        receivedDamageDto.setIsSuddenDeath(true);
        receivedDamageDto.setIsIgnoringArmor(false);

        mockFindSkirmishCharacterById(character);
        skirmishService.receiveDamage(receivedDamageDto);

        assertEquals(7, character.getCurrentWounds());
        assertEquals(0, character.getAdvantage());
        assertTrue(character.getConditionByType(ConditionType.SURPRISED).isEmpty());
    }

    @Test
    void receiveDamage_removeAtLeastOneWound_ifWeaponIsDamaging() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setAdvantage(2);

        ReceivedDamageDto receivedDamageDto = new ReceivedDamageDto();
        receivedDamageDto.setDamage(1);
        receivedDamageDto.setCharacterId(character.getId());
        receivedDamageDto.setBodyLocalization(BodyLocalizationType.BODY);
        receivedDamageDto.setIsWeaponUndamaging(false);
        receivedDamageDto.setIsLosingTest(true);
        receivedDamageDto.setIsSuddenDeath(true);
        receivedDamageDto.setIsIgnoringArmor(false);

        mockFindSkirmishCharacterById(character);
        skirmishService.receiveDamage(receivedDamageDto);

        assertEquals(9, character.getCurrentWounds());
        assertEquals(0, character.getAdvantage());
    }

    @Test
    void receiveDamage_removeFourWounds_ifWeaponIsUndamaging() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setAdvantage(2);

        ReceivedDamageDto receivedDamageDto = new ReceivedDamageDto();
        receivedDamageDto.setDamage(10);
        receivedDamageDto.setCharacterId(character.getId());
        receivedDamageDto.setBodyLocalization(BodyLocalizationType.BODY);
        receivedDamageDto.setIsWeaponUndamaging(true);
        receivedDamageDto.setIsLosingTest(true);
        receivedDamageDto.setIsSuddenDeath(true);
        receivedDamageDto.setIsIgnoringArmor(false);
        receivedDamageDto.setIsIgnoringArmor(false);

        mockFindSkirmishCharacterById(character);
        skirmishService.receiveDamage(receivedDamageDto);

        assertEquals(8, character.getCurrentWounds());
        assertEquals(0, character.getAdvantage());
    }

    @Test
    void receiveDamage_removeAdvantages_ifWeaponIsUndamagingAndLosingTest() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setAdvantage(2);

        ReceivedDamageDto receivedDamageDto = new ReceivedDamageDto();
        receivedDamageDto.setDamage(4);
        receivedDamageDto.setCharacterId(character.getId());
        receivedDamageDto.setBodyLocalization(BodyLocalizationType.BODY);
        receivedDamageDto.setIsWeaponUndamaging(true);
        receivedDamageDto.setIsLosingTest(true);
        receivedDamageDto.setIsSuddenDeath(true);
        receivedDamageDto.setIsIgnoringArmor(false);

        mockFindSkirmishCharacterById(character);
        skirmishService.receiveDamage(receivedDamageDto);

        assertEquals(10, character.getCurrentWounds());
        assertEquals(0, character.getAdvantage());
    }

    @Test
    void receiveDamage_dontRemoveAdvantages_ifWeaponIsUndamagingAndNotLosingTest() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setAdvantage(2);

        ReceivedDamageDto receivedDamageDto = new ReceivedDamageDto();
        receivedDamageDto.setDamage(4);
        receivedDamageDto.setCharacterId(character.getId());
        receivedDamageDto.setBodyLocalization(BodyLocalizationType.BODY);
        receivedDamageDto.setIsWeaponUndamaging(true);
        receivedDamageDto.setIsLosingTest(false);
        receivedDamageDto.setIsSuddenDeath(true);
        receivedDamageDto.setIsIgnoringArmor(false);

        mockFindSkirmishCharacterById(character);
        skirmishService.receiveDamage(receivedDamageDto);

        assertEquals(10, character.getCurrentWounds());
        assertEquals(2, character.getAdvantage());
    }

    @Test
    void receiveDamage_proneCharacter_ifWoundsAreEqualToZeroAndSuddenDeathIsOff() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setAdvantage(2);

        ReceivedDamageDto receivedDamageDto = new ReceivedDamageDto();
        receivedDamageDto.setDamage(20);
        receivedDamageDto.setCharacterId(character.getId());
        receivedDamageDto.setBodyLocalization(BodyLocalizationType.BODY);
        receivedDamageDto.setIsWeaponUndamaging(true);
        receivedDamageDto.setIsLosingTest(true);
        receivedDamageDto.setIsSuddenDeath(false);
        receivedDamageDto.setIsIgnoringArmor(false);

        mockFindSkirmishCharacterById(character);
        skirmishService.receiveDamage(receivedDamageDto);

        assertEquals(0, character.getCurrentWounds());
        assertEquals(0, character.getAdvantage());
        assertTrue(character.getConditionByType(ConditionType.PRONE).isPresent());
        assertTrue(character.getConditionByType(ConditionType.UNCONSCIOUS).isPresent());
        assertEquals(skirmishService.getBonusPoints(character.getCharacteristicValueByType(CharacteristicType.TOUGHNESS)),
                character.getConditionByType(ConditionType.UNCONSCIOUS).get().getCounter());
    }

    @Test
    void receiveDamage_killCharacter_ifWoundsAreEqualToZeroAndSuddenDeathIsOn() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setAdvantage(2);

        ReceivedDamageDto receivedDamageDto = new ReceivedDamageDto();
        receivedDamageDto.setDamage(20);
        receivedDamageDto.setCharacterId(character.getId());
        receivedDamageDto.setBodyLocalization(BodyLocalizationType.BODY);
        receivedDamageDto.setIsWeaponUndamaging(true);
        receivedDamageDto.setIsLosingTest(true);
        receivedDamageDto.setIsSuddenDeath(true);
        receivedDamageDto.setIsIgnoringArmor(false);

        mockFindSkirmishCharacterById(character);
        skirmishService.receiveDamage(receivedDamageDto);

        assertEquals(0, character.getCurrentWounds());
        assertEquals(0, character.getAdvantage());
        assertTrue(character.getIsDead());
    }

    @Test
    void addAdvantagePoint_addOnePoint() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setAdvantage(0);

        mockFindSkirmishCharacterById(character);
        skirmishService.addAdvantagePoint(0L);

        assertEquals(1, character.getAdvantage());
    }

    @Test
    void removeAdvantagePoint_removeOnePoint() {
        SkirmishCharacterEntity character = this.createSkirmishCharacterTestList().getFirst();
        character.setAdvantage(1);

        mockFindSkirmishCharacterById(character);
        skirmishService.removeAdvantagePoint(0L);

        assertEquals(0, character.getAdvantage());
    }

    private void mockFindAllCharacters(List<SkirmishCharacterEntity> characters) {
        Mockito.when(skirmishCharacterService.findAll()).thenReturn(characters);
    }

    private void mockFindSkirmishCharacterById(SkirmishCharacterEntity character) {
        Mockito.when(skirmishCharacterService.findEntityById(character.getId())).thenReturn(character);
    }

    private List<SkirmishCharacterEntity> createSkirmishCharacterTestList() {
        List<SkirmishCharacterEntity> testList = new ArrayList<>();

        SkirmishCharacterEntity skirmishCharacter1 = new SkirmishCharacterEntity();
        skirmishCharacter1.setId(0L);
        skirmishCharacter1.setCharacter(new CharacterEntity());
        skirmishCharacter1.getCharacter().setName("Test");
        skirmishCharacter1.getCharacter().setDescription("Test");
        skirmishCharacter1.getCharacter().setIsRightHanded(true);
        skirmishCharacter1.setIsDead(false);
        skirmishCharacter1.getCharacter()
                .setCharacteristics(Arrays.asList(createTestCharacterCharacteristic(skirmishCharacter1, 4, CharacteristicType.MOVEMENT),
                        createTestCharacterCharacteristic(skirmishCharacter1, 40, CharacteristicType.WEAPON_SKILL),
                        createTestCharacterCharacteristic(skirmishCharacter1, 40, CharacteristicType.BALLISTIC_SKILL),
                        createTestCharacterCharacteristic(skirmishCharacter1, 40, CharacteristicType.STRENGTH),
                        createTestCharacterCharacteristic(skirmishCharacter1, 40, CharacteristicType.TOUGHNESS),
                        createTestCharacterCharacteristic(skirmishCharacter1, 40, CharacteristicType.INITIATIVE),
                        createTestCharacterCharacteristic(skirmishCharacter1, 40, CharacteristicType.AGILITY),
                        createTestCharacterCharacteristic(skirmishCharacter1, 40, CharacteristicType.DEXTERITY),
                        createTestCharacterCharacteristic(skirmishCharacter1, 40, CharacteristicType.INTELLIGENCE),
                        createTestCharacterCharacteristic(skirmishCharacter1, 40, CharacteristicType.WILLPOWER),
                        createTestCharacterCharacteristic(skirmishCharacter1, 40, CharacteristicType.FELLOWSHIP),
                        createTestCharacterCharacteristic(skirmishCharacter1, 12, CharacteristicType.WOUNDS)));
        skirmishCharacter1.getCharacter()
                .setBodyLocalizations(Arrays.asList(createTestCharacterBodyLocalization(skirmishCharacter1, 2, BodyLocalizationType.HEAD),
                        createTestCharacterBodyLocalization(skirmishCharacter1, 2, BodyLocalizationType.LEFT_ARM),
                        createTestCharacterBodyLocalization(skirmishCharacter1, 2, BodyLocalizationType.RIGHT_ARM),
                        createTestCharacterBodyLocalization(skirmishCharacter1, 2, BodyLocalizationType.BODY),
                        createTestCharacterBodyLocalization(skirmishCharacter1, 2, BodyLocalizationType.LEFT_LEG),
                        createTestCharacterBodyLocalization(skirmishCharacter1, 2, BodyLocalizationType.RIGHT_LEG)));

        skirmishCharacter1.setCurrentWounds(10);
        skirmishCharacter1.getCharacter().setConditions(new ArrayList<>());
        testList.add(skirmishCharacter1);
        return testList;
    }

    private CharacterCharacteristicEntity createTestCharacterCharacteristic(SkirmishCharacterEntity character, int value,
                                                                            CharacteristicType characteristicType) {
        CharacterCharacteristicEntity characteristic = new CharacterCharacteristicEntity();
        characteristic.setCharacter(character.getCharacter());
        characteristic.setValue(value);
        characteristic.setCharacteristic(this.createTestCharacteristic(characteristicType));
        return characteristic;
    }

    private CharacteristicEntity createTestCharacteristic(CharacteristicType characteristicType) {
        CharacteristicEntity characteristic = new CharacteristicEntity();
        characteristic.setName(characteristicType);
        return characteristic;
    }

    private CharacterBodyLocalizationEntity createTestCharacterBodyLocalization(SkirmishCharacterEntity character, int armorPoints,
                                                                                BodyLocalizationType bodyLocalizationType) {
        CharacterBodyLocalizationEntity bodyLocalization = new CharacterBodyLocalizationEntity();
        bodyLocalization.setCharacter(character.getCharacter());
        bodyLocalization.setArmorPoints(armorPoints);
        bodyLocalization.setBodyLocalization(this.createTestBodyLocalization(bodyLocalizationType));
        return bodyLocalization;
    }

    private BodyLocalizationEntity createTestBodyLocalization(BodyLocalizationType bodyLocalizationType) {
        BodyLocalizationEntity bodyLocalization = new BodyLocalizationEntity();
        bodyLocalization.setName(bodyLocalizationType);
        return bodyLocalization;
    }

    private void addCondition(ConditionType conditionType, int value, int counter, SkirmishCharacterEntity character) {
        ConditionEntity conditionEntity = new ConditionEntity();
        conditionEntity.setName(conditionType);
        CharacterConditionEntity characterCondition = new CharacterConditionEntity();
        characterCondition.setCondition(conditionEntity);
        characterCondition.setValue(value);
        characterCondition.setCounter(counter);
        characterCondition.setCharacter(character.getCharacter());
        character.addCondition(characterCondition);
    }

}