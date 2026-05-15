package com.medlab.billing.dto;

/**
 * Payload sent to Notification Service POST /notification.
 * Uses username (not userId) to match Notification Service's expected contract.
 */
public class NotificationSendRequest {

    private String username;
    private String message;
    private String type;
    /** Optional — populated for LAB_RESULT so the frontend can deep-link directly to the report. */
    private Long sampleId;

    public NotificationSendRequest() {}

    public NotificationSendRequest(String username, String message, String type) {
        this.username = username;
        this.message = message;
        this.type = type;
    }

    public NotificationSendRequest(String username, String message, String type, Long sampleId) {
        this.username = username;
        this.message = message;
        this.type = type;
        this.sampleId = sampleId;
    }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public Long getSampleId() { return sampleId; }
    public void setSampleId(Long sampleId) { this.sampleId = sampleId; }
}
