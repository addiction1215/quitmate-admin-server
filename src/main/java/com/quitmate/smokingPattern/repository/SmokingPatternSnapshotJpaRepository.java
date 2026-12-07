package com.quitmate.smokingPattern.repository;

import com.quitmate.smokingPattern.entity.SmokingPatternSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Optional;

public interface SmokingPatternSnapshotJpaRepository extends JpaRepository<SmokingPatternSnapshot, Long> {

    @Query("select max(s.periodStart) from SmokingPatternSnapshot s")
    Optional<LocalDate> findLatestPeriodStart();

    // 주 목록(findWeeks)·분포용 나눠 읽기(findRowsAfter)는 내부 계정을 빼야 해서(KAN-6) SmokingPatternSnapshotQueryRepository에 있다.
}
