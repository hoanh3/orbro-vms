package com.orbro.vms.constants;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum CameraResolution {
    RES_1080P("1920x1080"),
    RES_720P("1280x720"),
    RES_480P("640x480");

    private final String value;

    CameraResolution(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static CameraResolution fromValue(String value) {
        if (value == null) {
            return RES_1080P;
        }
        for (CameraResolution res : CameraResolution.values()) {
            if (res.value.equalsIgnoreCase(value) || res.name().equalsIgnoreCase(value)) {
                return res;
            }
        }
        return RES_1080P;
    }

    @Override
    public String toString() {
        return value;
    }
}
