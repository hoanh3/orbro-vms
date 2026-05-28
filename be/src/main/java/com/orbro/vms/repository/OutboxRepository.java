package com.orbro.vms.repository;

import com.orbro.vms.entity.OutboxEvent;
import com.orbro.vms.entity.OutboxEvent.OutboxStatus;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OutboxRepository extends JpaRepository<OutboxEvent, Integer> {

    @Query("SELECT o FROM OutboxEvent o WHERE o.status = :status ORDER BY o.createdAt ASC")
    List<OutboxEvent> findByStatusOrderByCreatedAtAsc(@Param("status") OutboxStatus status);

    @Query("SELECT o FROM OutboxEvent o WHERE o.status = :status ORDER BY o.createdAt ASC LIMIT :limit")
    List<OutboxEvent> findPendingEvents(@Param("status") OutboxStatus status, @Param("limit") int limit);

    long countByStatus(OutboxStatus status);

    @Transactional
    @Modifying
    @Query("UPDATE OutboxEvent o SET o.status = :status, o.updatedAt = :now WHERE o.id = :id")
    void updateStatus(@Param("id") Integer id, @Param("status") OutboxStatus status, @Param("now") LocalDateTime now);

    @Transactional
    @Modifying
    @Query("DELETE FROM OutboxEvent o WHERE o.status = 'SENT' AND o.updatedAt < :before")
    int deleteOldSentEvents(@Param("before") LocalDateTime before);
}