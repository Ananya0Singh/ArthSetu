package com.loan.nexora.repository;

import com.loan.nexora.entity.Notification;
import com.loan.nexora.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByUserOrderByCreatedAtDesc(User user);
    List<Notification> findByUserAndReadFlagFalseOrderByCreatedAtDesc(User user);
    long countByUserAndReadFlagFalse(User user);
    Optional<Notification> findByIdAndUser(Long id, User user);
}
