package com.quitmate.user.internalAccount.repository;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.JPAExpressions;

import java.util.regex.Pattern;

import static com.quitmate.user.internalAccount.entity.QInternalAccount.internalAccount;

/**
 * 「내부 계정 빼기」(KAN-6) 조건. 관리자 지표·집계 숫자에서 {@code internal_account}에 있는 회원(팀·심사·테스트)의 행을 뺀다.
 * <b>정의를 바꿀 때는 이 파일만 고친다.</b>
 *
 * <p>정의: 행의 회원 ID가 {@code internal_account}에 있으면 뺀다. 회원 ID가 비어 있는 행은 내부 계정인지 알 수 없으니 전처럼 센다.
 * 그래서 {@code NOT IN} 대신 {@code NOT EXISTS}로 쓴다({@code user_id not in (...)}은 user_id가 NULL인 행까지 빼 버린다.
 * 예: challenge_history.user_id는 NULL을 허용하고, 챌린지 지표는 회원 없는 참여도 참여 건수로 센다).
 *
 * <p>쓰는 곳(지표·집계):
 * <ul>
 *   <li>앱 지표 푸시: {@code PushMetricsSql}(push_outbox·push_delivery·push)</li>
 *   <li>챌린지 지표: {@code ChallengeMetricsQueryRepository}(참여·미션 기록)</li>
 *   <li>챌린지 목록의 누적 참여 수: {@code ChallengeQueryRepository}</li>
 *   <li>흡연 패턴 진단의 분포와 주 목록 스냅숏 수: {@code SmokingPatternSnapshotQueryRepository}</li>
 * </ul>
 * 회원·문의·이용권·미션 기록·주별 진단 목록 같은 운영 목록과 그 페이지 수는 내부 계정도 그대로 보여 준다(관리자는 팀 계정도 봐야 한다).
 * GA4 지표는 여기서 거르지 않는다(앱의 build_channel 사용자 속성으로 따로 거른다).
 *
 * <p>운영(MySQL)과 테스트(H2, PostgreSQL 모드) 둘 다에서 도는 문법만 쓴다.
 */
public final class InternalAccountExclusion {

    /** 표 이름.칸 이름 꼴만 받는다(SQL 문자열에 그대로 붙이므로) */
    private static final Pattern QUALIFIED_COLUMN = Pattern.compile("[a-z_]+\\.[a-z_]+");

    private InternalAccountExclusion() {
    }

    /**
     * SQL(JdbcTemplate)용. 표 이름을 붙인 회원 ID 칸을 받는다.
     * 예: {@code notInternalSql("push_outbox.user_id")} →
     * {@code not exists (select 1 from internal_account where internal_account.user_id = push_outbox.user_id)}
     */
    public static String notInternalSql(String qualifiedUserIdColumn) {
        if (qualifiedUserIdColumn == null || !QUALIFIED_COLUMN.matcher(qualifiedUserIdColumn).matches()) {
            throw new IllegalArgumentException("회원 ID 칸은 표 이름.칸 이름 꼴이어야 합니다: " + qualifiedUserIdColumn);
        }
        return "not exists (select 1 from internal_account where internal_account.user_id = "
                + qualifiedUserIdColumn + ")";
    }

    /** QueryDSL(JPQL)용. 예: {@code notInternal(challengeHistory.user.id)} */
    public static BooleanExpression notInternal(NumberExpression<Long> userId) {
        return JPAExpressions.selectOne()
                .from(internalAccount)
                .where(internalAccount.userId.eq(userId))
                .notExists();
    }
}
