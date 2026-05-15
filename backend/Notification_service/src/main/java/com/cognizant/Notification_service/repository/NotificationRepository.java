package com.cognizant.Notification_service.repository;

import com.cognizant.Notification_service.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByUsername(String username);

    @Modifying
    @Query("UPDATE Notification n SET n.isRead = true WHERE n.username = :username")
    void markAllReadByUsername(@Param("username") String username);

    /** Returns every distinct patient username that has at least one notification stored. */
    @Query("SELECT DISTINCT n.username FROM Notification n WHERE n.username IS NOT NULL")
    List<String> findDistinctUsernames();
}
