package com.aaris.service;

import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;

/** Shared plumbing: database, session and permission checks. */
abstract class BaseService {
    protected final AppDatabase db;
    protected final Session session;
    protected final AuditService audit;

    BaseService(AppDatabase db, Session session, AuditService audit) {
        this.db = db;
        this.session = session;
        this.audit = audit;
    }

    /** Returns a failed result when the current user lacks the permission, otherwise null. */
    protected <T> Result<T> deny(String permission) {
        if (!session.isLoggedIn()) {
            return Result.fail("Please log in again.");
        }
        if (!session.has(permission)) {
            return Result.fail("Your role does not allow this action.");
        }
        return null;
    }

    protected static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }

    protected static String trimOrNull(String s) {
        return blank(s) ? null : s.trim();
    }
}
