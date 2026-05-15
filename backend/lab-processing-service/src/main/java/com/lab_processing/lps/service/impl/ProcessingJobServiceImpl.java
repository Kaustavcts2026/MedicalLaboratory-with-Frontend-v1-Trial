package com.lab_processing.lps.service.impl;

import com.lab_processing.lps.client.BillingClient;
import com.lab_processing.lps.client.OrderClient;
import com.lab_processing.lps.client.OrderDetailResponse;
import com.lab_processing.lps.dto.request.EnterResultRequest;
import com.lab_processing.lps.dto.response.ResultResponse;
import com.lab_processing.lps.entity.ProcessingJob;
import com.lab_processing.lps.entity.QCRecord;
import com.lab_processing.lps.entity.Result;
import com.lab_processing.lps.entity.enums.ProcessingJobStatus;
import com.lab_processing.lps.entity.enums.QCStatus;
import com.lab_processing.lps.entity.enums.ResultStatus;
import com.lab_processing.lps.exception.InvalidJobStateException;
import com.lab_processing.lps.repository.ProcessingJobRepository;
import com.lab_processing.lps.repository.QCRecordRepository;
import com.lab_processing.lps.repository.ResultRepository;
import com.lab_processing.lps.service.ProcessingJobService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class ProcessingJobServiceImpl implements ProcessingJobService {

    private final ProcessingJobRepository repository;
    private final ResultRepository resultRepository;
    private final QCRecordRepository qcRecordRepository;
    private final BillingClient billingClient;
    private final OrderClient orderClient;

    public ProcessingJobServiceImpl(
            ProcessingJobRepository repository,
            ResultRepository resultRepository,
            QCRecordRepository qcRecordRepository,
            BillingClient billingClient,
            OrderClient orderClient
    ) {
        this.repository = repository;
        this.resultRepository = resultRepository;
        this.qcRecordRepository = qcRecordRepository;
        this.billingClient = billingClient;
        this.orderClient = orderClient;
    }

    @Override
    public List<ProcessingJob> getAllJobs() {
        return repository.findAll();
    }

    @Override
    public ProcessingJob createJob(Long sampleId, Long testId) {
        ProcessingJob job = new ProcessingJob();
        job.setSampleId(sampleId);
        job.setTestId(testId);
        job.setStatus(ProcessingJobStatus.CREATED);
        job.setCreatedAt(LocalDateTime.now());
        return repository.save(job);
    }

    @Override
    public ProcessingJob startProcessing(Long jobId) {
        ProcessingJob job = getJob(jobId);
        if (job.getStatus() != ProcessingJobStatus.CREATED &&
                job.getStatus() != ProcessingJobStatus.SAMPLE_RECEIVED) {
            throw new InvalidJobStateException(
                    "Job cannot be started in status: " + job.getStatus());
        }
        job.setStatus(ProcessingJobStatus.IN_PROCESS);
        job.setStartedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        return repository.save(job);
    }

    @Override
    public ProcessingJob markQCPending(Long jobId) {
        ProcessingJob job = getJob(jobId);
        if (job.getStatus() != ProcessingJobStatus.IN_PROCESS) {
            throw new InvalidJobStateException("QC can be marked only after processing");
        }
        job.setStatus(ProcessingJobStatus.QC_PENDING);
        job.setUpdatedAt(LocalDateTime.now());
        return repository.save(job);
    }

    @Override
    public ProcessingJob completeJob(Long jobId) {
        ProcessingJob job = getJob(jobId);
        if (job.getStatus() != ProcessingJobStatus.QC_PENDING) {
            throw new InvalidJobStateException("Job cannot be completed before QC");
        }
        job.setStatus(ProcessingJobStatus.COMPLETED);
        job.setCompletedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        return repository.save(job);
    }

    @Override
    public ProcessingJob cancelJob(Long jobId) {
        ProcessingJob job = getJob(jobId);
        if (job.getStatus() == ProcessingJobStatus.COMPLETED) {
            throw new InvalidJobStateException("Completed job cannot be cancelled");
        }
        job.setStatus(ProcessingJobStatus.CANCELLED);
        job.setUpdatedAt(LocalDateTime.now());
        return repository.save(job);
    }

    @Override
    public void enterResult(Long sampleId, EnterResultRequest request) {
        ProcessingJob job = repository.findBySampleIdAndTestId(sampleId, request.getTestId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Processing job not found for sampleId=" + sampleId + ", testId=" + request.getTestId()));

        Result result = new Result();
        result.setProcessingJob(job);
        result.setResult(request.getResult());
        result.setEnteredBy(request.getEnteredBy());
        result.setEnteredAt(LocalDateTime.now());
        result.setStatus(ResultStatus.ENTERED);
        result.setCreatedAt(LocalDateTime.now());
        resultRepository.save(result);

        job.setStatus(ProcessingJobStatus.ENTERED);
        job.setUpdatedAt(LocalDateTime.now());
        repository.save(job);

        // QC CHECK — flag abnormal results automatically
        double value = extractValueFromResultJson(request.getResult());
        if (value > 10.0) {
            QCRecord qcRecord = new QCRecord();
            qcRecord.setProcessingJob(job);
            qcRecord.setRemarks("Abnormal result value detected: " + value);
            qcRecord.setQcStatus("FAILED");
            qcRecord.setStatus(QCStatus.FAILED);
            qcRecord.setCreatedAt(LocalDateTime.now());
            qcRecordRepository.save(qcRecord);
            log.warn("QC ALERT: Job {} flagged — abnormal value={}", job.getId(), value);
        }
    }

    @Override
    public void approveResult(Long sampleId, Long testId) {
        ProcessingJob job = repository.findBySampleIdAndTestId(sampleId, testId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Processing job not found for sampleId=" + sampleId + ", testId=" + testId));

        Result result = resultRepository.findByProcessingJob(job)
                .orElseThrow(() -> new IllegalArgumentException("Result not found for job"));

        if (result.getStatus() != ResultStatus.ENTERED) {
            throw new InvalidJobStateException("Only ENTERED results can be approved");
        }

        // Approve result
        result.setStatus(ResultStatus.APPROVED);
        result.setUpdatedAt(LocalDateTime.now());
        resultRepository.save(result);

        // Mark job as result approved — distinct from COMPLETED (processing done)
        job.setStatus(ProcessingJobStatus.RESULT_APPROVED);
        job.setCompletedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        repository.save(job);

        // INTEGRATION: trigger billing only when ALL tests for this sample are approved.
        //
        // An order can have multiple tests → multiple processing jobs share the same sampleId.
        // Triggering billing on every individual approval would create one invoice per test
        // instead of one invoice for the full order total — causing the patient to be
        // overcharged (e.g. ₹60 + ₹127 instead of just ₹127).
        //
        // Fix: check that every job for this sampleId is now RESULT_APPROVED before
        // calling billing. If any job is still pending, skip — the last approval will fire it.
        try {
            List<ProcessingJob> allJobs = repository.findAllBySampleId(job.getSampleId());
            boolean allApproved = allJobs.stream()
                    .allMatch(j -> j.getStatus() == ProcessingJobStatus.RESULT_APPROVED);

            if (!allApproved) {
                log.info("Not all tests approved yet for sampleId={} — billing deferred", job.getSampleId());
                return;
            }

            OrderDetailResponse orderDetail = orderClient.getOrderBySampleId(job.getSampleId());
            if (orderDetail == null) {
                log.error("OrderService unavailable — billing NOT triggered for sampleId={}. " +
                        "Invoice must be generated manually.", job.getSampleId());
                return;
            }
            Long orderId = orderDetail.getOrderId();
            billingClient.generateInvoice(orderId);
            log.info("All tests approved — billing triggered for orderId={} (sampleId={})", orderId, sampleId);
        } catch (Exception e) {
            log.error("Failed to trigger billing for sampleId={}: {}", sampleId, e.getMessage());
        }
    }

    @Override
    public ResultResponse getResultBySampleId(Long sampleId) {
        ProcessingJob job = repository.findFirstBySampleIdOrderByIdDesc(sampleId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Processing job not found for sampleId=" + sampleId));

        Result result = resultRepository.findByProcessingJob(job)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Result not found for sampleId=" + sampleId));

        return new ResultResponse(
                sampleId,
                job.getTestId(),
                result.getResult(),
                result.getStatus().name(),
                result.getEnteredAt()
        );
    }

    @Override
    public List<ResultResponse> getAllResultsBySampleId(Long sampleId) {
        List<ProcessingJob> jobs = repository.findAllBySampleId(sampleId);
        List<ResultResponse> responses = new java.util.ArrayList<>();
        for (ProcessingJob job : jobs) {
            resultRepository.findByProcessingJob(job).ifPresent(result ->
                responses.add(new ResultResponse(
                        sampleId,
                        job.getTestId(),
                        result.getResult(),
                        result.getStatus().name(),
                        result.getEnteredAt()
                ))
            );
        }
        return responses;
    }

    private ProcessingJob getJob(Long jobId) {
        return repository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("ProcessingJob not found: " + jobId));
    }

    private double extractValueFromResultJson(String resultJson) {
        try {
            String valuePart = resultJson.split("value\":")[1];
            String number = valuePart.split(",")[0];
            return Double.parseDouble(number.trim());
        } catch (Exception e) {
            return 0.0;
        }
    }
}
