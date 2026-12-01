package com.quitmate.user.internalAccount.entity;

import com.quitmate.global.BaseTimeEntity;
import com.quitmate.user.internalAccount.enums.InternalAccountReason;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 집계·지표에서 뺄 내부 계정(팀·심사·테스트, KAN-6). 회원 한 명당 한 줄이라 user_id가 PK다.
 *
 * <p>운영 표는 KAN-6 DDL로 이미 만들었고(2026-12-01), 목록도 DB에 직접 넣는다. 관리자 서버는 읽기만 한다(관리 화면·API 없음).
 * 지표에서 빼는 조건은 {@link com.quitmate.user.internalAccount.repository.InternalAccountExclusion} 한 곳에 있다.
 *
 * <p>운영 관리자 서버는 ddl-auto: update라, 엔티티가 DDL과 다르면 Hibernate가 표·칸을 직접 만들어 버린다.
 * 그래서 칸 이름·타입·길이·NULL 여부를 DDL과 맞추고, user_id는 연관관계 없이 숫자로 둔다
 * (외래 키 fk_internal_account_user는 DDL에 이미 있다). 사유는 MySQL ENUM이 아닌 VARCHAR로 매핑한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "internal_account")
public class InternalAccount extends BaseTimeEntity {

    public static final int MEMO_MAX_LENGTH = 100;

    /** users.id */
    @Id
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private InternalAccountReason reason;

    /** 어떤 계정인지 짧은 메모. 이메일·이름 등 개인정보는 넣지 않는다 */
    @Column(length = MEMO_MAX_LENGTH)
    private String memo;
}
