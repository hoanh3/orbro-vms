package com.orbro.vms.repository;

import com.orbro.vms.entity.Warning;
import com.orbro.vms.constants.WarningSeverity;
import com.orbro.vms.constants.WarningType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WarningRepository extends JpaRepository<Warning, Integer> {

    List<Warning> findByIsActiveTrue();

    List<Warning> findByCameraIdAndIsActiveTrue(String cameraId);

    List<Warning> findByAcknowledgedFalseAndIsActiveTrue();

    List<Warning> findBySeverityAndIsActiveTrue(WarningSeverity severity);

    List<Warning> findByWarningTypeAndIsActiveTrue(WarningType warningType);

    long countByAcknowledgedFalseAndIsActiveTrue();

    long countByCameraIdAndIsActiveTrue(String cameraId);

    List<Warning> findByCameraIdAndWarningTypeAndIsActiveTrueAndAcknowledgedFalse(String cameraId, WarningType warningType);

    @Query("SELECT DISTINCT w.cameraId FROM Warning w WHERE w.cameraId IN :cameraIds " +
           "AND w.warningType = :type AND w.isActive = true AND w.acknowledged = false")
    List<String> findCameraIdsWithActiveUnacknowledgedWarning(
            @Param("cameraIds") List<String> cameraIds,
            @Param("type") WarningType type);
}