package com.lab_processing.lps.entity.enums;

public enum ProcessingJobStatus {
    CREATED,          // Job created, no sample yet
    SAMPLE_RECEIVED,  // Sample collected & received
    IN_PROCESS,       // Lab processing ongoing
    QC_PENDING,       // Waiting for QC
    COMPLETED,        // Processing finished successfully
    CANCELLED,        // Job cancelled
    ENTERED,          // Result entered by lab tech, awaiting admin approval
    RESULT_APPROVED   // Result approved by admin — billing triggered
}