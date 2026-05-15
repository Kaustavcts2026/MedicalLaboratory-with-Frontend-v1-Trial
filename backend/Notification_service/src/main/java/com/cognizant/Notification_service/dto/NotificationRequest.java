package com.cognizant.Notification_service.dto;

public class NotificationRequest {
    private String username;
    private String message;
    private String type;
    /** Optional — populated for LAB_RESULT so the frontend can deep-link to the report. */
    private Long sampleId;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Long getSampleId() {
        return sampleId;
    }

    public void setSampleId(Long sampleId) {
        this.sampleId = sampleId;
    }
}
