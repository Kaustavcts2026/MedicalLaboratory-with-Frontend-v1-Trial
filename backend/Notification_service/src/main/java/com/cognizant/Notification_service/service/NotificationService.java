package com.cognizant.Notification_service.service;

import com.cognizant.Notification_service.dto.NotificationRequest;
import com.cognizant.Notification_service.entity.Notification;
import com.cognizant.Notification_service.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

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
        // Create a fresh BROADCAST notification for every known patient username.
        // We query distinct usernames from existing notification rows — all patients
        // receive at least an ORDER_PLACED notification when they place their first order,
        // so this reliably covers every active patient.
        List<String> usernames = notificationRepository.findDistinctUsernames();
        for (String username : usernames) {
            NotificationRequest req = new NotificationRequest();
            req.setUsername(username);
            req.setMessage(message);
            req.setType("BROADCAST");
            createNotification(req);
        }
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
