package com.bbt.ecom.Invoxa;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AuditService {
	private final AuditLogRepository auditLog;

	AuditService(AuditLogRepository auditLog) {
		this.auditLog = auditLog;
	}

	@Transactional
	void record(String actor, String action, String entityType, Object entityId) {
		auditLog.save(new AuditLog(actor, action, entityType,
				entityId == null ? null : String.valueOf(entityId)));
	}
}
