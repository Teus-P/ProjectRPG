package com.teus.projectrpg.skirmish;

import com.teus.projectrpg.character.dto.SkirmishCharacterDto;
import com.teus.projectrpg.condition.dto.ConditionDto;
import com.teus.projectrpg.skirmish.dto.*;
import com.teus.projectrpg.skirmish.service.SkirmishGroupService;
import com.teus.projectrpg.skirmish.service.SkirmishService;
import com.teus.projectrpg.skirmish.service.SkirmishSettings;
import com.teus.projectrpg.weapon.dto.WeaponDto;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class SkirmishController {

    private final SkirmishService skirmishService;
    private final SkirmishGroupService skirmishGroupService;
    private final SkirmishSettings skirmishSettings;

    @PostMapping("/endTurnCheck")
    public EndTurnCheckDto endTurnCheck(@RequestBody EndTurnCheckDto endTurnCheck) {
        this.skirmishService.endTurnCheck(endTurnCheck);
        return endTurnCheck;
    }

    @PostMapping("/endTurnTestsCheck")
    public EndTurnCheckDto endTurnTestsCheck(@RequestBody EndTurnCheckDto endTurnCheck) {
        return this.skirmishService.endTurnCheckAfterTests(endTurnCheck);
    }

    @PostMapping("/testCondition")
    public ConditionDto testCondition(@RequestBody ConditionDto condition) {
        return condition;
    }

    @PostMapping("/receiveDamage")
    public AttackResultDto receiveDamage(@RequestBody ReceivedDamageDto receivedDamage,
                                         @RequestParam(defaultValue = "false") boolean preview) {
        return preview
                ? this.skirmishService.previewDamage(receivedDamage)
                : this.skirmishService.receiveDamage(receivedDamage);
    }

    @PostMapping("/attackTest")
    public AttackTestResultDto attackTest(@RequestBody AttackTestRequestDto request) {
        return this.skirmishService.resolveAttackTest(request);
    }

    @GetMapping("/defenderOptions/{skirmishCharacterId}")
    public List<DefenderOptionDto> defenderOptions(@PathVariable Long skirmishCharacterId) {
        return this.skirmishService.findDefenderOptions(skirmishCharacterId);
    }

    @GetMapping("/attackWeapons/{skirmishCharacterId}")
    public List<WeaponDto> attackWeapons(@PathVariable Long skirmishCharacterId) {
        return this.skirmishService.findAttackWeapons(skirmishCharacterId);
    }

    @PostMapping("/addWoundPoint")
    public void addWoundPoint(@RequestBody Long skirmishCharacterId) {
        this.skirmishService.addWoundPoint(skirmishCharacterId);
    }

    @PostMapping("/removeWoundPoint")
    public void removeWoundPoint(@RequestBody Long skirmishCharacterId) {
        this.skirmishService.removeWoundPoint(skirmishCharacterId);
    }

    @PostMapping("/addAdvantagePoint")
    public void addAdvantagePoint(@RequestBody Long skirmishCharacterId) {
        this.skirmishService.addAdvantagePoint(skirmishCharacterId);
    }

    @PostMapping("/removeAdvantagePoint")
    public void removeAdvantagePoint(@RequestBody Long skirmishCharacterId) {
        this.skirmishService.removeAdvantagePoint(skirmishCharacterId);
    }

    @PostMapping("/addGroupAdvantagePoint")
    public void addGroupAdvantagePoint(@RequestBody Long groupId) {
        this.skirmishGroupService.addGroupAdvantagePoint(groupId);
    }

    @PostMapping("/removeGroupAdvantagePoint")
    public void removeGroupAdvantagePoint(@RequestBody Long groupId) {
        this.skirmishGroupService.removeGroupAdvantagePoint(groupId);
    }

    @PostMapping("/addConditions")
    public ResponseEntity<List<SkirmishCharacterDto>> putSkirmishCharacters(@Valid @RequestBody AddConditionsDto addConditions) {
        return ResponseEntity.ok(this.skirmishService.addConditions(addConditions));
    }

    @PostMapping("/changeIsDeadValue")
    public void changeIsDeadValue(@Valid @RequestBody Map<String, Object> payload) {
        int skirmishCharacterId = (Integer) payload.get("id");
        Boolean value = (Boolean) payload.get("value");
        this.skirmishService.changeIsDeadValue((long) skirmishCharacterId, value);
    }

    @GetMapping("/skirmishGroups")
    public ResponseEntity<List<SkirmishGroupDto>> getSkirmishGroups() {
        List<SkirmishGroupDto> skirmishGroupDtos = skirmishGroupService.findAll();
        if (skirmishGroupDtos.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(skirmishGroupDtos);
    }

    @PostMapping("/skirmishGroups")
    public ResponseEntity<SkirmishGroupDto> createSkirmishGroup(@Valid @RequestBody SkirmishGroupDto skirmishGroupDto) {
        return ResponseEntity.ok(skirmishGroupService.saveDto(skirmishGroupDto));
    }

    @DeleteMapping("/skirmishGroups")
    public ResponseEntity<Void> deleteAllSkirmishGroups() {
        try {
            skirmishGroupService.deleteAll();
            return ResponseEntity.noContent().build();
        } catch (EmptyResultDataAccessException ex) {
            return ResponseEntity.notFound().build();
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/advantageMode")
    public AdvantageModeDto advantageMode() {
        return new AdvantageModeDto(this.skirmishSettings.getAdvantageMode());
    }

    @PostMapping("/advantageMode")
    public AdvantageModeDto changeAdvantageMode(@RequestBody AdvantageModeDto request) {
        if (request.mode() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Advantage mode is required");
        }
        this.skirmishSettings.setAdvantageMode(request.mode());
        return request;
    }
}
