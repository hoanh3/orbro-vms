package com.orbro.vms.constants;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum WarningType {
    STREAM_DIED("stream_died"),
    HIGH_LATENCY("high_latency"),
    CONNECTION_LOST("connection_lost"),
    RECONNECT_FAILED("reconnect_failed"),
    FFMPEG_ERROR("ffmpeg_error"),
    RTSP_TIMEOUT("rtsp_timeout"),
    SYSTEM_OVERLOAD("system_overload");

    private final String value;

    WarningType(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static WarningType fromValue(String value) {
        if (value == null) {
            return STREAM_DIED;
        }
        for (WarningType type : values()) {
            if (type.value.equalsIgnoreCase(value)) {
                return type;
            }
        }
        return STREAM_DIED;
    }

    @Override
    public String toString() {
        return value;
    }
}