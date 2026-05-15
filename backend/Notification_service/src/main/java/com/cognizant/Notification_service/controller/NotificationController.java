package com.cognizant.Notification_service.controller;

import com.cognizant.Notification_service.dto.NotificationRequest;
import com.cognizant.Notification_service.entity.Notification;
import com.cognizant.Notification_service.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/notification")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @GetMapping("/test")
    public String testNotification() {
        return "Notification service is working!";
    }

    // Open endpoint — no token required (called by other services internally)
    @PostMapping
    public String create(@RequestBody NotificationRequest request) {
        notificationService.createNotification(request);
        return "Notification sent successfully!";
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PATIENT')")
    public List<Notification> getNotifications(Authentication auth) {
        return notificationService.getUserNotification(auth.getName());
    }

    @PutMapping("/mark-all-read")
    @PreAuthorize("hasAuthority('PATIENT')")
    public ResponseEntity<String> markAllRead(Authentication auth) {
        notificationService.markAllRead(auth.getName());
        return ResponseEntity.ok("All notifications marked as read");
    }

    @PutMapping("/mark-read/{id}")
    @PreAuthorize("hasAuthority('PATIENT')")
    public ResponseEntity<String> markOneRead(@PathVariable Long id) {
        notificationService.markOneRead(id);
        return ResponseEntity.ok("Notification marked as read");
    }

    @PostMapping("/broadcast")
    @PreAuthorize("hasAuthority('ADMIN')")
    public String broadcast(@RequestBody Map<String, String> request) {
        String message = request.get("message");
        notificationService.broadcast(message);
        return "Broadcast notification sent successfully!";
    }
}