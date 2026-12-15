package com.autohive.notifications.service;
import com.autohive.common.exception.AppException;
import com.autohive.notifications.domain.Notification;
import com.autohive.notifications.repo.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
/**
 * In-app notifications. {@link #notify} joins the caller's transaction, so a notification exists if and only if the change it describes was
 * committed. Email and SMS delivery are not wired in this build.
 */
@Service
public class NotificationService {
    public record NotificationDto(UUID id, String type, String title, String body, String link, boolean read, Instant createdAt) {}
    public record Inbox(List<NotificationDto> items, long unread) {}
    private final NotificationRepository repo;
    private final Clock clock;
    public NotificationService(NotificationRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }
    @Transactional
    public void notify(UUID userId, String type, String title, String body, String link) {
        if (userId == null) {
            return;
        }
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(clip(title, 160));
        n.setBody(clip(body, 500));
        n.setLink(link);
        repo.save(n);
    }
    @Transactional(readOnly = true)
    public Inbox inbox(UUID userId, int size) {
        List<NotificationDto> items = repo.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, Math.min(Math.max(size, 1), 50))).stream().map(NotificationService::dto).toList();
        return new Inbox(items, repo.countByUserIdAndReadAtIsNull(userId));
    }
    @Transactional(readOnly = true)
    public long unread(UUID userId) {
        return repo.countByUserIdAndReadAtIsNull(userId);
    }
    @Transactional
    public void markRead(UUID userId, UUID id) {
        Notification n = repo.findById(id).filter(x -> x.getUserId().equals(userId)).orElseThrow(() -> AppException.notFound("Notification"));
        if (n.getReadAt() == null) {
            n.setReadAt(clock.instant());
        }
    }
    @Transactional
    public int markAllRead(UUID userId) {
        return repo.markAllRead(userId, clock.instant());
    }
    private static NotificationDto dto(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getLink(), n.getReadAt() != null, n.getCreatedAt());
    }
    private static String clip(String s, int max) {
        return s == null ? "" : s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
