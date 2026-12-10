package com.quitmate.challenge.challange.controller.request;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SearchCategory {
    TITLE("제목"),
    BADGE("뱃지");

    private final String description;
}
