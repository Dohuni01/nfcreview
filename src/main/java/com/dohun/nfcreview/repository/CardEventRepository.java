package com.dohun.nfcreview.repository;

import com.dohun.nfcreview.domain.CardEvent;
import com.dohun.nfcreview.domain.EventType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;

// 기록 저장용
public interface CardEventRepository extends JpaRepository<CardEvent, Long> {

    long countByCardCodeAndEventType(String code, EventType eventType);

    // 이름만으로 만든 deleteBy...는 기록을 전부 조회한 뒤 한 건씩 DELETE 해요. 기록이 많아질수록 느려져서 쿼리 한 번으로 지워요.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from CardEvent e where e.card.id in :cardIds")
    void deleteByCardIdIn(@Param("cardIds") Collection<Long> cardIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from CardEvent e where e.card.id = :cardId")
    void deleteByCardId(@Param("cardId") Long cardId);
}
