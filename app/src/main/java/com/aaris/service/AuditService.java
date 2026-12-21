package com.aaris.service;

import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.AuditLog;
import com.aaris.data.entity.User;

import java.util.List;

/** Writes audit records (FR-005, NFR-004). Never pass passwords, PINs or keys in details. */
public final class AuditService {
    private final AppDatabase db;
    private final Session session;

    public AuditService(AppDatabase db, Session session) {
        this.db = db;
        this.session = session;
    }

    public void log(String action, String entity, Long entityId, String details) {
        User u = session.user();
        logAs(u == null ? null : u.id, u == null ? null : u.username, action, entity, entityId, details);
    }

    public void logAs(Long userId, String username, String action, String entity, Long entityId, String details) {
        AuditLog log = new AuditLog();
        log.userId = userId;
        log.username = username;
        log.action = action;
        log.entity = entity;
        log.entityId = entityId;
        log.details = details;
        log.createdAt = System.currentTimeMillis();
        db.settings().insertAudit(log);
    }

    public List<AuditLog> recent(int limit) {
        return db.settings().recentAudit(limit);
    }
}
