package com.quitmate.user.internalAccount.repository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InternalAccountExclusionTest {

    @DisplayName("SQL 조건은 회원 ID가 internal_account에 없을 때만 참인 NOT EXISTS다(회원 ID가 NULL인 행은 남김)")
    @Test
    void notInternalSql() {
        assertThat(InternalAccountExclusion.notInternalSql("push_outbox.user_id"))
                .isEqualTo("not exists (select 1 from internal_account"
                        + " where internal_account.user_id = push_outbox.user_id)");
    }

    @DisplayName("SQL에 그대로 붙이므로 표 이름.칸 이름 꼴이 아니면 받지 않는다")
    @Test
    void rejectsUnqualifiedColumn() {
        assertThatThrownBy(() -> InternalAccountExclusion.notInternalSql("user_id"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> InternalAccountExclusion.notInternalSql("push.user_id) or (1 = 1"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> InternalAccountExclusion.notInternalSql(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
