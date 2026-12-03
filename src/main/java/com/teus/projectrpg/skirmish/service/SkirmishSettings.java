package com.teus.projectrpg.skirmish.service;

import com.teus.projectrpg.skirmish.type.AdvantageMode;
import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Component;

@Component
@Getter
@Setter
public class SkirmishSettings {
    private volatile AdvantageMode advantageMode = AdvantageMode.CHARACTER;
}
