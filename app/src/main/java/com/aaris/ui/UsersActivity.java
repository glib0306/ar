package com.aaris.ui;

import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.data.entity.User;
import com.aaris.security.PasswordHasher;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Local user accounts and roles (FR-001). Accounts are deactivated, never deleted, to keep audit history. */
public class UsersActivity extends RecordListActivity<User> {
    private final Map<Long, String> roles = new HashMap<>();

    @Override
    protected String screenTitle() {
        return "Users and roles";
    }

    @Override
    protected List<User> load() {
        List<User> users = s.auth.allUsers();
        roles.clear();
        for (User u : users) {
            List<String> r = s.auth.rolesOf(u.id);
            roles.put(u.id, r.isEmpty() ? Perm.ROLE_VIEWER : r.get(0));
        }
        return users;
    }

    @Override
    protected boolean canAdd() {
        return s.session.has(Perm.USER_MANAGE);
    }

    @Override
    protected boolean canEdit() {
        return s.session.has(Perm.USER_MANAGE);
    }

    @Override
    protected boolean canDelete() {
        return false;
    }

    @Override
    protected String title(User u) {
        return u.displayName + " (@" + u.username + ")";
    }

    @Override
    protected String subtitle(User u) {
        return roles.get(u.id) + (u.active ? "" : " · " + I18n.t("DISABLED"))
                + " · " + (u.lastLoginAt > 0 ? String.format(Locale.US, I18n.t("last login %s"), Ui.dateTime(u.lastLoginAt))
                : I18n.t("never logged in"));
    }

    @Override
    protected Form buildForm(User u) {
        Form f = new Form(this);
        if (u == null) {
            f.text("username", "Username", true).text("display", "Display name", false)
                    .password("password", "Initial password", true).pin("pin", "PIN (optional)", false)
                    .choice("role", "Role", Perm.ROLES);
            f.set("role", Perm.ROLE_WORKER);
        } else {
            f.note("Editing @" + u.username)
                    .choice("role", "Role", Perm.ROLES)
                    .choice("active", "Status", new String[]{"Active", "Disabled"}, new String[]{"1", "0"})
                    .password("password", "New password (leave blank to keep)", false);
            f.set("role", roles.get(u.id)).set("active", u.active ? "1" : "0");
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, User u) {
        char[] pw = f.chars("password");
        try {
            if (u == null) {
                return s.auth.createUser(f.str("username"), f.str("display"), pw, f.str("pin"), f.str("role"));
            }
            return s.auth.adminUpdateUser(u.id, f.str("role"), "1".equals(f.str("active")), pw.length == 0 ? null : pw);
        } finally {
            PasswordHasher.wipe(pw);
        }
    }
}
