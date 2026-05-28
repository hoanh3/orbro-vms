package com.orbro.vms.constants;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum CameraStatus {
    OK("ok"),
    WARN("warn"),
    ERR("err"),
    OFF("off");

    private final String value;

    CameraStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static CameraStatus fromValue(String value) {
        if (value == null) {
            return OFF;
        }
        for (CameraStatus status : CameraStatus.values()) {
            if (status.value.equalsIgnoreCase(value)) {
                return status;
            }
        }
        return OFF;
    }

    @Override
    public String toString() {
        return value;
    }
}
