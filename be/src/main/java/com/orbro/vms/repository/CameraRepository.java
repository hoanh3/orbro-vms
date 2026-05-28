package com.orbro.vms.repository;

import com.orbro.vms.entity.Camera;
import com.orbro.vms.constants.CameraStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CameraRepository extends JpaRepository<Camera, Integer> {

    /** Tìm tất cả camera đang hoạt động (chưa bị xóa mềm) */
    List<Camera> findByIsActiveTrue();

    /** Tìm camera theo code (business ID) */
    Optional<Camera> findByCodeAndIsActiveTrue(String code);

    /** Batch lookup by code list */
    List<Camera> findByCodeInAndIsActiveTrue(List<String> codes);

    /** Tìm camera đang bị lỗi kết nối */
    List<Camera> findByStatusAndIsActiveTrue(CameraStatus status);

    /** Tìm camera theo tên (hỗ trợ tìm kiếm) */
    List<Camera> findByNameContainingIgnoreCaseAndIsActiveTrue(String keyword);
}
