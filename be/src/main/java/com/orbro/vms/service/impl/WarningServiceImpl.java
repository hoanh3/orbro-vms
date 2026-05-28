package com.orbro.vms.service.impl;

import com.orbro.vms.constants.WarningSeverity;
import com.orbro.vms.constants.WarningType;
import com.orbro.vms.dto.WarningDTO;
import com.orbro.vms.entity.Warning;
import com.orbro.vms.repository.WarningRepository;
import com.orbro.vms.service.WarningService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Triển khai dịch vụ quản lý cảnh báo.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WarningServiceImpl implements WarningService {

    private final WarningRepository warningRepository;

    @Override
    public List<WarningDTO> getAllWarnings() {
        log.debug("Fetching all active warnings");
        return warningRepository.findByIsActiveTrue().stream()
                .map(WarningDTO::fromEntity)
                .toList();
    }

    @Override
    public WarningDTO getWarningById(Integer id) {
        Warning warning = findWarningOrThrow(id);
        return WarningDTO.fromEntity(warning);
    }

    @Override
    public List<WarningDTO> getWarningsByCamera(String cameraId) {
        return warningRepository.findByCameraIdAndIsActiveTrue(cameraId).stream()
                .map(WarningDTO::fromEntity)
                .toList();
    }

    @Override
    public List<WarningDTO> getUnacknowledgedWarnings() {
        return warningRepository.findByAcknowledgedFalseAndIsActiveTrue().stream()
                .map(WarningDTO::fromEntity)
                .toList();
    }

    @Override
    @Transactional
    public WarningDTO createWarning(String cameraId, WarningType warningType, WarningSeverity severity, String message) {
        Warning warning = Warning.builder()
                .cameraId(cameraId)
                .warningType(warningType)
                .severity(severity)
                .message(message)
                .acknowledged(false)
                .isActive(true)
                .build();

        warningRepository.save(warning);
        log.warn("Warning created [type={}, severity={}, camera={}]: {}",
                warningType, severity, cameraId, message);

        return WarningDTO.fromEntity(warning);
    }

    @Override
    @Transactional
    public WarningDTO acknowledgeWarning(Integer id) {
        Warning warning = findWarningOrThrow(id);
        warning.setAcknowledged(true);
        warningRepository.save(warning);
        log.info("Warning {} acknowledged", id);
        return WarningDTO.fromEntity(warning);
    }

    @Override
    @Transactional
    public void acknowledgeAllWarnings() {
        List<Warning> unacked = warningRepository.findByAcknowledgedFalseAndIsActiveTrue();
        for (Warning warning : unacked) {
            warning.setAcknowledged(true);
            warningRepository.save(warning);
        }
        log.info("All {} warnings acknowledged", unacked.size());
    }

    @Override
    @Transactional
    public void deleteWarning(Integer id) {
        Warning warning = findWarningOrThrow(id);
        warning.setActive(false);
        warningRepository.save(warning);
        log.info("Warning {} soft-deleted", id);
    }

    @Override
    public long getUnacknowledgedCount() {
        return warningRepository.countByAcknowledgedFalseAndIsActiveTrue();
    }

    @Override
    public long getWarningCountByCamera(String cameraId) {
        return warningRepository.countByCameraIdAndIsActiveTrue(cameraId);
    }

    private Warning findWarningOrThrow(Integer id) {
        return warningRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Warning not found: " + id));
    }
}