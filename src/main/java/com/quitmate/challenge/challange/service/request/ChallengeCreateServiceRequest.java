package com.quitmate.challenge.challange.service.request;

import com.quitmate.challenge.challange.entity.Challenge;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@NoArgsConstructor
public class ChallengeCreateServiceRequest {

    private String title;
    private String badge;
    private String content;
    private List<MissionCreateServiceRequest> missions;

    @Builder
    public ChallengeCreateServiceRequest(String title, String badge, String content, List<MissionCreateServiceRequest> missions) {
        this.title = title;
        this.badge = badge;
        this.content = content;
        this.missions = missions;
    }

    public Challenge toChallengeEntity() {
        return Challenge.builder()
                .title(title)
                .badge(badge)
                .content(content)
                .build();
    }
}
