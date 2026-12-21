package com.aaris.ui;

import com.aaris.data.entity.AuditLog;

import java.util.List;

/** Read-only audit trail (FR-005, NFR-004). */
public class AuditActivity extends RecordListActivity<AuditLog> {
    @Override
    protected String screenTitle() {
        return "Audit log";
    }

    @Override
    protected List<AuditLog> load() {
        return s.audit.recent(500);
    }

    @Override
    protected boolean canAdd() {
        return false;
    }

    @Override
    protected boolean canEdit() {
        return false;
    }

    @Override
    protected boolean canDelete() {
        return false;
    }

    @Override
    protected String title(AuditLog a) {
        return a.action + (a.entity != null ? " · " + a.entity + (a.entityId != null ? " #" + a.entityId : "") : "");
    }

    @Override
    protected String subtitle(AuditLog a) {
        return Ui.dateTime(a.createdAt) + " · " + (a.username == null ? "system" : a.username)
                + (a.details != null ? "\n" + a.details : "");
    }
}
