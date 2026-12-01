package com.quitmate.user.internalAccount.enums;

/**
 * 내부 계정으로 둔 사유(KAN-6). 운영 DDL의 CHECK(chk_internal_account_reason)와 같은 값이다.
 */
public enum InternalAccountReason {
    /** 팀원 */
    TEAM,
    /** 스토어 심사 */
    REVIEW,
    /** 테스트용 */
    TEST
}
