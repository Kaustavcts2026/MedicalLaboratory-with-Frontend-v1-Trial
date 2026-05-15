package com.medlab.inventory.service;

import com.medlab.inventory.dto.LabTestRequest;
import com.medlab.inventory.dto.LabTestResponse;
import com.medlab.inventory.entity.LabTest;
import com.medlab.inventory.repository.LabTestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LabTestService {

    private final LabTestRepository repo;



    public List<LabTestResponse> getAllTests() {
        return repo.findAll().stream().map(this::toResponse).toList();
    }

    public LabTestResponse getTestById(Long id) {
        LabTest t = repo.findById(id)
                .orElseThrow(() -> new com.medlab.inventory.exception.ResourceNotFoundException(
                        "Test not found with id: " + id));
        return toResponse(t);
    }

    public LabTestResponse createTest(LabTestRequest req) {
        if (repo.existsByCode(req.getCode())) {
            throw new com.medlab.inventory.exception.DuplicateResourceException(
                    "Test with code '" + req.getCode() + "' already exists");
        }
        LabTest t = new LabTest();
        t.setCode(req.getCode());
        t.setName(req.getName());
        t.setPrice(req.getPrice());
        t.setTurnaroundHours(req.getTurnaroundHours());
        t.setDescription(req.getDescription());
        return toResponse(repo.save(t));
    }

    public void deleteTest(Long id) {
        if (!repo.existsById(id)) {
            throw new com.medlab.inventory.exception.ResourceNotFoundException(
                    "Test not found with id: " + id);
        }
        repo.deleteById(id);
    }

    public LabTestResponse updateTest(Long id, LabTestRequest req) {
        LabTest t = repo.findById(id)
                .orElseThrow(() -> new com.medlab.inventory.exception.ResourceNotFoundException(
                        "Test not found with id: " + id));
        t.setName(req.getName());
        t.setPrice(req.getPrice());
        t.setTurnaroundHours(req.getTurnaroundHours());
        t.setDescription(req.getDescription());
        return toResponse(repo.save(t));
    }

    private LabTestResponse toResponse(LabTest t) {
        LabTestResponse r = new LabTestResponse();
        r.setId(t.getId());
        r.setCode(t.getCode());
        r.setName(t.getName());
        r.setPrice(t.getPrice());
        r.setTurnaroundHours(t.getTurnaroundHours());
        r.setDescription(t.getDescription());
        return r;
    }
}