package com.aaris.core;

/** Permission codes stored in the permissions table and granted through roles. */
public final class Perm {
    public static final String RECORD_CREATE = "RECORD_CREATE";
    public static final String RECORD_EDIT = "RECORD_EDIT";
    public static final String RECORD_DELETE = "RECORD_DELETE";
    public static final String USER_MANAGE = "USER_MANAGE";
    public static final String BACKUP_MANAGE = "BACKUP_MANAGE";
    public static final String MODEL_MANAGE = "MODEL_MANAGE";
    public static final String SETTINGS_MANAGE = "SETTINGS_MANAGE";

    public static final String[] ALL = {
            RECORD_CREATE, RECORD_EDIT, RECORD_DELETE, USER_MANAGE, BACKUP_MANAGE, MODEL_MANAGE, SETTINGS_MANAGE
    };

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_MANAGER = "MANAGER";
    public static final String ROLE_WORKER = "WORKER";
    public static final String ROLE_VIEWER = "VIEWER";
    public static final String[] ROLES = {ROLE_ADMIN, ROLE_MANAGER, ROLE_WORKER, ROLE_VIEWER};

    private Perm() {
    }
}
