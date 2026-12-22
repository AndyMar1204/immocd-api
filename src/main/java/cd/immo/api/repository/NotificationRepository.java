package cd.immo.api.repository;

import cd.immo.api.entity.Notification;
import cd.immo.api.enums.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByRecipientId(Long recipientId, Pageable pageable);

    Page<Notification> findByRecipientIdAndReadAtIsNull(Long recipientId, Pageable pageable);

    Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

    long countByRecipientIdAndReadAtIsNull(Long recipientId);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.recipient.id = :userId and n.readAt is null")
    int markAllRead(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    boolean existsByRecipientIdAndTypeAndLinkAndReadAtIsNull(Long recipientId, NotificationType type, String link);

    /** Marque comme lues les notifications qui mènent à l'écran que l'utilisateur vient d'ouvrir. */
    @Modifying
    @Query("update Notification n set n.readAt = :now where n.recipient.id = :userId and n.link = :link and n.readAt is null")
    int markLinkRead(@Param("userId") Long userId, @Param("link") String link, @Param("now") LocalDateTime now);

    @Modifying
    @Query("delete from Notification n where n.recipient.id = :userId")
    int deleteByRecipientId(@Param("userId") Long userId);

    @Modifying
    @Query("delete from Notification n where n.readAt is not null and n.readAt < :before")
    int deleteReadBefore(@Param("before") LocalDateTime before);
}
