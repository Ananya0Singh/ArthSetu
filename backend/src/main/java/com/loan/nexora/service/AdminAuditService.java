package com.loan.nexora.service;

import com.loan.nexora.dto.AuditLogResponse;
import com.loan.nexora.dto.PageResponse;
import com.loan.nexora.entity.AdminAuditLog;
import com.loan.nexora.repository.AdminAuditLogRepository;
import com.loan.nexora.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Records admin actions in the caller's transaction (rolls back with the action). Details must never contain secrets. */
@Service
@RequiredArgsConstructor
public class AdminAuditService {

    private final AdminAuditLogRepository repository;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    @Transactional
    public void log(String action, String entityType, Long entityId, String details) {
        String d = details == null ? null : (details.length() > 1000 ? details.substring(0, 1000) : details);
        repository.save(AdminAuditLog.builder().actor(authenticatedUserProvider.getCurrentUser())
                .action(action).entityType(entityType).entityId(entityId).details(d).build());
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> list(int page, int size) {
        var p = repository.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
        return PageResponse.of(p.map(a -> AuditLogResponse.builder().id(a.getId())
                .actorName(a.getActor() != null ? a.getActor().getFullName() : null).actorId(a.getActor() != null ? a.getActor().getId() : null)
                .action(a.getAction()).entityType(a.getEntityType()).entityId(a.getEntityId())
                .details(a.getDetails()).at(a.getCreatedAt()).build()));
    }
}
