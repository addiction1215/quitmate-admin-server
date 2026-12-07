package com.quitmate.smokingPattern.repository;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.quitmate.smokingPattern.enums.DataSufficiencyLevel;
import com.quitmate.smokingPattern.repository.response.SmokingPatternSnapshotDto;
import com.quitmate.smokingPattern.repository.response.SmokingPatternSnapshotRow;
import com.quitmate.smokingPattern.repository.response.SmokingPatternWeekDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.List;

import static com.quitmate.smokingPattern.entity.QSmokingPatternSnapshot.smokingPatternSnapshot;
import static com.quitmate.user.internalAccount.repository.InternalAccountExclusion.notInternal;
import static com.quitmate.user.users.entity.QUser.user;
import static java.util.Optional.ofNullable;

/**
 * 흡연 패턴 진단 스냅숏 조회.
 *
 * <p>내부 계정(팀·심사·테스트, KAN-6)은 숫자로 요약하는 곳(주 목록의 스냅숏 수, 전체 분포)에서만 뺀다.
 * 주별·회원별 진단 목록과 그 페이지 수는 운영 목록이라 내부 계정도 그대로 보여 준다.
 */
@Repository
@RequiredArgsConstructor
public class SmokingPatternSnapshotQueryRepository {

    private final JPAQueryFactory jpaQueryFactory;

    /**
     * 스냅숏이 있는 최근 주부터 {@code limit}주와 그 주 스냅숏 수. period_start가 인덱스 첫 컬럼이라 인덱스 순서로 묶는다.
     * 스냅숏 수에서는 내부 계정을 빼지만, 주는 거르지 않는다(내부 계정 스냅숏만 있는 주도 0으로 나와 진단 목록에서 고를 수 있다).
     */
    public List<SmokingPatternWeekDto> findWeeks(int limit) {
        NumberExpression<Long> snapshotCount = new CaseBuilder()
                .when(notInternal(smokingPatternSnapshot.userId)).then(1L)
                .otherwise(0L)
                .sum();
        return jpaQueryFactory
                .select(Projections.constructor(SmokingPatternWeekDto.class,
                        smokingPatternSnapshot.periodStart,
                        smokingPatternSnapshot.periodEnd,
                        snapshotCount))
                .from(smokingPatternSnapshot)
                .groupBy(smokingPatternSnapshot.periodStart, smokingPatternSnapshot.periodEnd)
                .orderBy(smokingPatternSnapshot.periodStart.desc())
                .limit(limit)
                .fetch();
    }

    /**
     * 전체 분포를 계산할 때 한 주의 스냅숏을 id 순서로 나눠 읽는다({@code afterId} 다음부터 {@code limit}건). 내부 계정은 뺀다.
     */
    public List<SmokingPatternSnapshotRow> findRowsAfter(LocalDate periodStart, long afterId, int limit) {
        return jpaQueryFactory
                .select(Projections.constructor(SmokingPatternSnapshotRow.class,
                        smokingPatternSnapshot.id,
                        smokingPatternSnapshot.userId,
                        smokingPatternSnapshot.algorithmVersion,
                        smokingPatternSnapshot.dataSufficiency,
                        smokingPatternSnapshot.observedDays,
                        smokingPatternSnapshot.smokeCount,
                        smokingPatternSnapshot.peakHour,
                        smokingPatternSnapshot.routineType,
                        smokingPatternSnapshot.trendDirection,
                        smokingPatternSnapshot.result))
                .from(smokingPatternSnapshot)
                .where(
                        smokingPatternSnapshot.periodStart.eq(periodStart),
                        smokingPatternSnapshot.id.gt(afterId),
                        notInternal(smokingPatternSnapshot.userId)
                )
                .orderBy(smokingPatternSnapshot.id.asc())
                .limit(limit)
                .fetch();
    }

    /**
     * 한 주의 스냅숏 목록(회원 ID 순). period_start(+ data_sufficiency) 인덱스로 거른다.
     *
     * @param keyword 닉네임 또는 이메일 일부(선택). 응답에는 이메일을 넣지 않는다
     */
    public Page<SmokingPatternSnapshotDto> findWeekSnapshots(LocalDate periodStart, DataSufficiencyLevel dataSufficiency,
                                                             Long userId, String keyword, Pageable pageable) {
        BooleanExpression[] conditions = {
                smokingPatternSnapshot.periodStart.eq(periodStart),
                dataSufficiencyEq(dataSufficiency),
                userIdEq(userId),
                keywordContains(keyword)
        };

        List<SmokingPatternSnapshotDto> content = jpaQueryFactory
                .select(summary())
                .from(smokingPatternSnapshot)
                .leftJoin(user).on(user.id.eq(smokingPatternSnapshot.userId))
                .where(conditions)
                .orderBy(smokingPatternSnapshot.userId.asc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        long total = ofNullable(jpaQueryFactory
                .select(smokingPatternSnapshot.count())
                .from(smokingPatternSnapshot)
                .leftJoin(user).on(user.id.eq(smokingPatternSnapshot.userId))
                .where(conditions)
                .fetchOne()).orElse(0L);

        return new PageImpl<>(content, pageable, total);
    }

    /** 한 회원의 주차별 스냅숏(최근 주부터). (user_id, period_start) 유니크 인덱스로 찾는다. */
    public Page<SmokingPatternSnapshotDto> findUserSnapshots(Long userId, Pageable pageable) {
        List<SmokingPatternSnapshotDto> content = jpaQueryFactory
                .select(summary())
                .from(smokingPatternSnapshot)
                .leftJoin(user).on(user.id.eq(smokingPatternSnapshot.userId))
                .where(smokingPatternSnapshot.userId.eq(userId))
                .orderBy(smokingPatternSnapshot.periodStart.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        long total = ofNullable(jpaQueryFactory
                .select(smokingPatternSnapshot.count())
                .from(smokingPatternSnapshot)
                .where(smokingPatternSnapshot.userId.eq(userId))
                .fetchOne()).orElse(0L);

        return new PageImpl<>(content, pageable, total);
    }

    private static com.querydsl.core.types.ConstructorExpression<SmokingPatternSnapshotDto> summary() {
        return Projections.constructor(SmokingPatternSnapshotDto.class,
                smokingPatternSnapshot.id,
                smokingPatternSnapshot.userId,
                user.nickName,
                smokingPatternSnapshot.periodStart,
                smokingPatternSnapshot.periodEnd,
                smokingPatternSnapshot.algorithmVersion,
                smokingPatternSnapshot.dataSufficiency,
                smokingPatternSnapshot.observedDays,
                smokingPatternSnapshot.smokeCount,
                smokingPatternSnapshot.peakHour,
                smokingPatternSnapshot.routineType,
                smokingPatternSnapshot.trendDirection,
                smokingPatternSnapshot.createdDate
        );
    }

    private BooleanExpression dataSufficiencyEq(DataSufficiencyLevel dataSufficiency) {
        return dataSufficiency == null ? null : smokingPatternSnapshot.dataSufficiency.eq(dataSufficiency);
    }

    private BooleanExpression userIdEq(Long userId) {
        return userId == null ? null : smokingPatternSnapshot.userId.eq(userId);
    }

    private BooleanExpression keywordContains(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String trimmed = keyword.trim();
        return user.nickName.containsIgnoreCase(trimmed).or(user.email.containsIgnoreCase(trimmed));
    }
}
