package com.quitmate.user.internalAccount;

import com.quitmate.user.internalAccount.enums.InternalAccountReason;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;

/**
 * 내부 계정(internal_account, KAN-6) 테스트 데이터. 운영에서 목록을 DB에 직접 넣듯 SQL로 넣는다.
 * 테스트 DB(H2)의 표는 엔티티로 만들어져 외래 키가 없으므로, 회원보다 먼저 지우지 않아도 된다.
 */
public final class InternalAccountFixture {

    private static final LocalDateTime ADDED_AT = LocalDateTime.of(2026, 12, 1, 21, 0);

    private InternalAccountFixture() {
    }

    /** 팀원(TEAM) 계정으로 목록에 넣는다 */
    public static void markInternal(JdbcTemplate jdbcTemplate, long userId) {
        markInternal(jdbcTemplate, userId, InternalAccountReason.TEAM);
    }

    public static void markInternal(JdbcTemplate jdbcTemplate, long userId, InternalAccountReason reason) {
        jdbcTemplate.update("""
                        insert into internal_account (user_id, reason, memo, created_date, updated_date)
                        values (?, ?, ?, ?, ?)
                        """,
                userId, reason.name(), reason.name() + " 계정", ADDED_AT, ADDED_AT);
    }

    public static void deleteAll(JdbcTemplate jdbcTemplate) {
        jdbcTemplate.update("delete from internal_account");
    }
}
