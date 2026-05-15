package com.cognizant.Notification_service.service;

import com.cognizant.Notification_service.dto.NotificationRequest;
import com.cognizant.Notification_service.entity.Notification;
import com.cognizant.Notification_service.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;
import java.util.List;

@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private RestTemplate restTemplate;

    @Value("${auth.service.url:http://localhost:8081}")
    private String authServiceUrl;

    public void createNotification(NotificationRequest request) {
        Notification n = new Notification();
        n.setMessage(request.getMessage());
        n.setUsername(request.getUsername());
        n.setType(request.getType());
        n.setSampleId(request.getSampleId()); // null for non-LAB_RESULT types — safe
        notificationRepository.save(n);
    }

    public List<Notification> getUserNotification(String username) {
        return notificationRepository.findByUsername(username);
    }

    public void broadcast(String message) {
        // Fetch ALL registered PATIENT usernames from auth-service.
        // This is the authoritative source — every patient who has ever registered
        // will receive the broadcast, even if they haven't placed an order yet.
        List<String> usernames = fetchPatientUsernames();
        for (String username : usernames) {
            NotificationRequest req = new NotificationRequest();
            req.setUsername(username);
            req.setMessage(message);
            req.setType("BROADCAST");
            createNotification(req);
        }
    }

    /**
     * Calls auth-service to get the list of all PATIENT usernames.
     * Falls back to querying the notification table if auth-service is unreachable.
     */
    private List<String> fetchPatientUsernames() {
        try {
            String url = authServiceUrl + "/auth/internal/patients";
            String[] patients = restTemplate.getForObject(url, String[].class);
            if (patients != null && patients.length > 0) {
                return Arrays.asList(patients);
            }
        } catch (Exception e) {
            System.err.println("[NotificationService] Could not reach auth-service for patient list: "
                    + e.getMessage() + " — falling back to notification table.");
        }
        // Fallback: use usernames already seen in the notification table
        return notificationRepository.findDistinctUsernames();
    }

    @Transactional
    public void markAllRead(String username) {
        notificationRepository.markAllReadByUsername(username);
    }

    @Transactional
    public void markOneRead(Long id) {
        notificationRepository.findById(id).ifPresent(n -> {
            n.setRead(true);
            notificationRepository.save(n);
        });
    }
}
