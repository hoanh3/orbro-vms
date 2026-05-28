package com.orbro.vms.service;

import com.orbro.vms.dto.WarningDTO;
import com.orbro.vms.constants.WarningSeverity;
import com.orbro.vms.constants.WarningType;

import java.util.List;

public interface WarningService {

    List<WarningDTO> getAllWarnings();

    WarningDTO getWarningById(Integer id);

    List<WarningDTO> getWarningsByCamera(String cameraId);

    List<WarningDTO> getUnacknowledgedWarnings();

    WarningDTO createWarning(String cameraId, WarningType warningType, WarningSeverity severity, String message);

    WarningDTO acknowledgeWarning(Integer id);

    void acknowledgeAllWarnings();

    void deleteWarning(Integer id);

    long getUnacknowledgedCount();

    long getWarningCountByCamera(String cameraId);
}