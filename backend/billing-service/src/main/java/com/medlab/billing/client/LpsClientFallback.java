package com.medlab.billing.client;

import com.medlab.billing.dto.LpsResultResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Fallback for LpsClient.
 *
 * Returns null when LPS is unreachable or returns a non-2xx response.
 * PaymentService.notifyPaymentSuccess() checks for null and skips the
 * LAB_RESULT notification — payment itself is never affected.
 */
@Component
@Slf4j
public class LpsClientFallback implements LpsClient {

    @Override
    public LpsResultResponse getResultBySampleId(Long sampleId) {
        log.warn("LPS unavailable — cannot fetch result for sampleId={}, LAB_RESULT notification skipped",
                sampleId);
        return null;
    }

    @Override
    public List<LpsResultResponse> getAllResultsBySampleId(Long sampleId) {
        log.warn("LPS unavailable — cannot fetch all results for sampleId={}, LAB_RESULT notifications skipped",
                sampleId);
        return List.of();
    }
}
