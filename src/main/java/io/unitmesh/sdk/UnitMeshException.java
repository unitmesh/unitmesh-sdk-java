package io.unitmesh.sdk;

import java.util.Map;

public class UnitMeshException extends RuntimeException {
    private final int status;
    private final String code;
    private final String requestId;
    private final Map<String, Object> details;

    public UnitMeshException(int status, String code, String message, String requestId, Map<String, Object> details) {
        super(code + ": " + message);
        this.status = status;
        this.code = code;
        this.requestId = requestId;
        this.details = details;
    }

    public int getStatus() { return status; }
    public String getCode() { return code; }
    public String getRequestId() { return requestId; }
    public Map<String, Object> getDetails() { return details; }
}
