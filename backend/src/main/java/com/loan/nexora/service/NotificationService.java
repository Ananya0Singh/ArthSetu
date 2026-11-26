package com.loan.nexora.service;

import com.loan.nexora.dto.NotificationResponse;
import com.loan.nexora.entity.Notification;
import com.loan.nexora.entity.NotificationType;
import com.loan.nexora.entity.User;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.NotificationRepository;
import com.loan.nexora.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Database-backed in-app notifications. No SMS/email/WhatsApp in this phase. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    /** Creates a notification for the given user (called by workflow services). */
    public void notify(User user, NotificationType type, String title, String message) {
        if (user == null) return;
        notificationRepository.save(Notification.builder().user(user).type(type)
                .title(title).message(message.length() > 500 ? message.substring(0, 500) : message).build());
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> myNotifications(boolean unreadOnly) {
        User me = authenticatedUserProvider.getCurrentUser();
        List<Notification> list = unreadOnly
                ? notificationRepository.findByUserAndReadFlagFalseOrderByCreatedAtDesc(me)
                : notificationRepository.findByUserOrderByCreatedAtDesc(me);
        return list.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> recent(int n) {
        return notificationRepository.findByUserOrderByCreatedAtDesc(authenticatedUserProvider.getCurrentUser()).stream()
                .limit(n).map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return notificationRepository.countByUserAndReadFlagFalse(authenticatedUserProvider.getCurrentUser());
    }

    @Transactional
    public NotificationResponse markRead(Long id) {
        Notification n = notificationRepository.findByIdAndUser(id, authenticatedUserProvider.getCurrentUser())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + id));
        n.setReadFlag(true);
        return toResponse(notificationRepository.save(n));
    }

    @Transactional
    public int markAllRead() {
        List<Notification> unread = notificationRepository
                .findByUserAndReadFlagFalseOrderByCreatedAtDesc(authenticatedUserProvider.getCurrentUser());
        unread.forEach(n -> n.setReadFlag(true));
        notificationRepository.saveAll(unread);
        return unread.size();
    }

    private NotificationResponse toResponse(Notification n) {
        return NotificationResponse.builder().id(n.getId()).type(n.getType()).title(n.getTitle())
                .message(n.getMessage()).read(n.isReadFlag()).createdAt(n.getCreatedAt()).build();
    }
}
