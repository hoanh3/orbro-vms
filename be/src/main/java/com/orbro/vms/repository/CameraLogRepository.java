package com.orbro.vms.repository;

import com.orbro.vms.entity.CameraLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CameraLogRepository extends JpaRepository<CameraLog, Long> {

    List<CameraLog> findByCameraIdOrderByTimestampDesc(String cameraId, Pageable pageable);

    List<CameraLog> findByCameraIdOrderByTimestampDesc(String cameraId);
}
