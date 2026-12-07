package com.autohive.common.audit;

import com.autohive.common.security.CurrentUser;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Records security-relevant and administrative actions. Participates in the caller's transaction. */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository repository;

    @Transactional(propagation = Propagation.REQUIRED)
    public void record(String action, String entityType, Object entityId, Map<String, Object> before, Map<String, Object> after) {
        AuditLog log = new AuditLog();
        log.setActorId(CurrentUser.idOrNull());
        log.setActorRoles(String.join(",", CurrentUser.roles()));
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId == null ? null : entityId.toString());
        log.setBeforeState(before);
        log.setAfterState(after);
        log.setIp(currentIp());
        repository.save(log);
    }

    /** Variant for flows where there is no authenticated principal yet (e.g. registration, password reset). */
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordAs(UUID actorId, String action, String entityType, Object entityId, Map<String, Object> after) {
        AuditLog log = new AuditLog();
        log.setActorId(actorId);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId == null ? null : entityId.toString());
        log.setAfterState(after);
        log.setIp(currentIp());
        repository.save(log);
    }

    private static String currentIp() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            return sra.getRequest().getRemoteAddr();
        }
        return null;
    }
}
