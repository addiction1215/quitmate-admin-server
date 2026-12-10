package com.quitmate.challenge.challange.service.request;

import com.quitmate.challenge.challange.entity.Challenge;
import com.quitmate.challenge.mission.entity.Mission;
import com.quitmate.challenge.mission.entity.MissionCategoryStatus;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class MissionCreateServiceRequest {

    private MissionCategoryStatus category;
    private String title;
    private String content;
    private Integer minHoldSeconds;

    @Builder
    public MissionCreateServiceRequest(MissionCategoryStatus category, String title, String content,
                                       Integer minHoldSeconds) {
        this.category = category;
        this.title = title;
        this.content = content;
        this.minHoldSeconds = minHoldSeconds;
    }

    public Mission toMissionEntity(Challenge challenge) {
        return Mission.builder()
                .challenge(challenge)
                .category(category)
                .title(title)
                .content(content)
                .minHoldSeconds(minHoldSeconds)
                .build();
    }
}
