package com.quitmate.challenge.challange.entity;

import com.quitmate.global.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Challenge extends BaseTimeEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;

    private String content;

    @Column(columnDefinition = "TEXT")
    private String badge;

    private String useYn;

    @Builder
    public Challenge(Long id, String title, String content, String badge) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.badge = badge;
        this.useYn = "Y";
    }

    public void update(String title, String badge, String content) {
        this.title = title;
        this.content = content;
        if(badge != null) {
            this.badge = badge;
        }
    }

    public void delete() {
        this.useYn = "N";
    }
}
