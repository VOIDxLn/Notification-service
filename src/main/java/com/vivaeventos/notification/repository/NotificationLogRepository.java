package com.vivaeventos.notification.repository;

import com.vivaeventos.notification.entity.NotificationLog;
import com.vivaeventos.notification.entity.NotificationStatus;
import com.vivaeventos.notification.entity.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface NotificationLogRepository extends JpaRepository<NotificationLog, UUID> {

    /** Notificaciones pendientes con next_retry_at vencido (para el scheduler de reintentos). */
    @Query("""
            SELECT n FROM NotificationLog n
            WHERE n.status = 'PENDING'
              AND n.nextRetryAt <= :now
              AND n.attempts < n.maxAttempts
            ORDER BY n.nextRetryAt ASC
            """)
    List<NotificationLog> findPendingToRetry(@Param("now") OffsetDateTime now);

    /** Historial por correlationId (trazabilidad para soporte). */
    List<NotificationLog> findByCorrelationIdOrderByCreatedAtDesc(String correlationId);

    /** Notificaciones muertas para alerta / monitoreo. */
    Page<NotificationLog> findByStatus(NotificationStatus status, Pageable pageable);

    /** Estadísticas de envíos por tipo y rango de fechas. */
    @Query("""
            SELECT n.notificationType AS type,
                   n.status AS status,
                   COUNT(n) AS total
            FROM NotificationLog n
            WHERE n.createdAt BETWEEN :from AND :to
            GROUP BY n.notificationType, n.status
            """)
    List<NotificationStatsProjection> statsGroupedByTypeAndStatus(
            @Param("from") OffsetDateTime from,
            @Param("to") OffsetDateTime to);

    /** Marca como DEAD las notificaciones bloqueadas hace más de N horas. */
    @Modifying
    @Transactional
    @Query("""
            UPDATE NotificationLog n
            SET n.status = 'DEAD', n.updatedAt = :now
            WHERE n.status = 'PENDING'
              AND n.attempts >= n.maxAttempts
              AND n.lastAttemptAt < :cutoff
            """)
    int markExpiredAsDead(@Param("cutoff") OffsetDateTime cutoff, @Param("now") OffsetDateTime now);

    /** ── Proyección para estadísticas ── */
    interface NotificationStatsProjection {
        NotificationType getType();
        NotificationStatus getStatus();
        Long getTotal();
    }
}
