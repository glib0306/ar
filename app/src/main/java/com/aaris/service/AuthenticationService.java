package com.aaris.service;

import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.Farm;
import com.aaris.data.entity.Role;
import com.aaris.data.entity.User;
import com.aaris.data.entity.UserRole;
import com.aaris.security.PasswordHasher;
import com.aaris.ui.I18n;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Local accounts, login, PIN, roles (FR-001). No network authentication. */
public final class AuthenticationService extends BaseService {
    private static final Pattern USERNAME = Pattern.compile("[a-z0-9_.-]{3,32}");
    private static final Pattern PIN = Pattern.compile("\\d{4,8}");
    private static final int MAX_FAILURES = 5;
    private static final long LOCKOUT_MS = 60_000;

    private final Map<String, int[]> failures = new HashMap<>();
    private final Map<String, Long> lockedUntil = new HashMap<>();

    public AuthenticationService(AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
    }

    public boolean hasUsers() {
        return db.users().countUsers() > 0;
    }

    public static String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    static String validatePassword(char[] password) {
        if (password == null || password.length < 8) {
            return "Password must be at least 8 characters.";
        }
        boolean letter = false;
        boolean digit = false;
        for (char c : password) {
            letter |= Character.isLetter(c);
            digit |= Character.isDigit(c);
        }
        return letter && digit ? null : "Password must contain letters and digits.";
    }

    /**
     * Creates the first account as ADMIN together with the first farm. Only allowed when no
     * account exists yet; later accounts are created by an administrator.
     */
    public Result<User> registerFirstAdmin(String username, String displayName, char[] password, String pin, String farmName) {
        if (hasUsers()) {
            return Result.fail("An administrator already exists. Ask them to create your account.");
        }
        if (blank(farmName)) {
            return Result.fail("Enter a farm name.");
        }
        Result<User> created = createUserInternal(username, displayName, password, pin, Perm.ROLE_ADMIN);
        if (!created.isOk()) {
            return created;
        }
        Farm farm = new Farm();
        farm.name = farmName.trim();
        farm.ownerUserId = created.data.id;
        farm.createdAt = farm.updatedAt = System.currentTimeMillis();
        db.farms().insertFarm(farm);
        audit.logAs(created.data.id, created.data.username, "REGISTER_ADMIN", "users", created.data.id, null);
        return created;
    }

    /** Admin-only account creation. */
    public Result<User> createUser(String username, String displayName, char[] password, String pin, String role) {
        Result<User> denied = deny(Perm.USER_MANAGE);
        if (denied != null) {
            return denied;
        }
        Result<User> r = createUserInternal(username, displayName, password, pin, role);
        if (r.isOk()) {
            audit.log("CREATE_USER", "users", r.data.id, "role=" + role);
        }
        return r;
    }

    private Result<User> createUserInternal(String username, String displayName, char[] password, String pin, String roleName) {
        String u = normalize(username);
        if (!USERNAME.matcher(u).matches()) {
            return Result.fail("Username must be 3-32 characters: letters, digits, '.', '_' or '-'.");
        }
        String pwError = validatePassword(password);
        if (pwError != null) {
            return Result.fail(pwError);
        }
        if (!blank(pin) && !PIN.matcher(pin.trim()).matches()) {
            return Result.fail("PIN must be 4 to 8 digits.");
        }
        Role role = db.users().findRole(roleName);
        if (role == null) {
            return Result.fail(String.format(Locale.US, I18n.t("Unknown role %s"), roleName));
        }
        if (db.users().findByUsername(u) != null) {
            return Result.fail("That username is already taken.");
        }
        User user = new User();
        user.username = u;
        user.displayName = blank(displayName) ? u : displayName.trim();
        user.passwordHash = PasswordHasher.hash(password);
        user.pinHash = blank(pin) ? null : PasswordHasher.hash(pin.trim().toCharArray());
        user.createdAt = System.currentTimeMillis();
        db.runInTransaction(() -> {
            user.id = db.users().insertUser(user);
            UserRole ur = new UserRole();
            ur.userId = user.id;
            ur.roleId = role.id;
            db.users().insertUserRole(ur);
        });
        return Result.ok(user);
    }

    public Result<User> login(String username, char[] password) {
        return authenticate(normalize(username), password, false);
    }

    public Result<User> loginWithPin(String username, String pin) {
        return authenticate(normalize(username), pin == null ? new char[0] : pin.trim().toCharArray(), true);
    }

    private synchronized Result<User> authenticate(String username, char[] secret, boolean usePin) {
        Long until = lockedUntil.get(username);
        long now = System.currentTimeMillis();
        if (until != null && until > now) {
            return Result.fail(String.format(Locale.US, I18n.t("Too many failed attempts. Try again in %d s."), (until - now) / 1000 + 1));
        }
        User user = db.users().findByUsername(username);
        boolean ok = user != null && user.active
                && PasswordHasher.verify(secret, usePin ? user.pinHash : user.passwordHash);
        PasswordHasher.wipe(secret);
        if (!ok) {
            int[] count = failures.get(username);
            if (count == null) {
                count = new int[1];
                failures.put(username, count);
            }
            count[0]++;
            if (count[0] >= MAX_FAILURES) {
                lockedUntil.put(username, now + LOCKOUT_MS);
                count[0] = 0;
            }
            audit.logAs(user == null ? null : user.id, username, "LOGIN_FAILED", "users", null, usePin ? "method=pin" : "method=password");
            if (user != null && usePin && user.pinHash == null) {
                return Result.fail("No PIN is set for this account. Log in with your password.");
            }
            return Result.fail(I18n.t(usePin ? "Incorrect username or PIN." : "Incorrect username or password."));
        }
        failures.remove(username);
        lockedUntil.remove(username);
        return startSession(user, usePin ? "pin" : "password");
    }

    /** Called after the Keystore-backed biometric token has been decrypted. */
    public Result<User> loginWithBiometricToken(long userId) {
        User user = db.users().findById(userId);
        if (user == null || !user.active || !user.biometricEnabled) {
            return Result.fail("Biometric unlock is not enabled for this account.");
        }
        return startSession(user, "biometric");
    }

    private Result<User> startSession(User user, String method) {
        user.lastLoginAt = System.currentTimeMillis();
        db.users().updateUser(user);
        List<String> roles = db.users().roleNames(user.id);
        List<String> perms = db.users().permissionCodes(user.id);
        session.start(user, roles, perms);
        audit.log("LOGIN", "users", user.id, "method=" + method);
        return Result.ok(user);
    }

    public void logout() {
        if (session.isLoggedIn()) {
            audit.log("LOGOUT", "users", session.userId(), null);
        }
        session.end();
    }

    public Result<Void> changePassword(char[] current, char[] next) {
        User user = session.user();
        if (user == null) {
            return Result.fail("Please log in again.");
        }
        User fresh = db.users().findById(user.id);
        if (!PasswordHasher.verify(current, fresh.passwordHash)) {
            return Result.fail("Current password is incorrect.");
        }
        String err = validatePassword(next);
        if (err != null) {
            return Result.fail(err);
        }
        fresh.passwordHash = PasswordHasher.hash(next);
        db.users().updateUser(fresh);
        audit.log("CHANGE_PASSWORD", "users", fresh.id, null);
        return Result.ok(null);
    }

    public Result<Void> setPin(String pin) {
        User user = session.user();
        if (user == null) {
            return Result.fail("Please log in again.");
        }
        User fresh = db.users().findById(user.id);
        if (blank(pin)) {
            fresh.pinHash = null;
        } else if (!PIN.matcher(pin.trim()).matches()) {
            return Result.fail("PIN must be 4 to 8 digits.");
        } else {
            fresh.pinHash = PasswordHasher.hash(pin.trim().toCharArray());
        }
        db.users().updateUser(fresh);
        audit.log(fresh.pinHash == null ? "CLEAR_PIN" : "SET_PIN", "users", fresh.id, null);
        return Result.ok(null);
    }

    public Result<Void> setBiometricEnabled(boolean enabled) {
        User user = session.user();
        if (user == null) {
            return Result.fail("Please log in again.");
        }
        User fresh = db.users().findById(user.id);
        fresh.biometricEnabled = enabled;
        db.users().updateUser(fresh);
        user.biometricEnabled = enabled;
        audit.log(enabled ? "ENABLE_BIOMETRIC" : "DISABLE_BIOMETRIC", "users", fresh.id, null);
        return Result.ok(null);
    }

    public List<User> allUsers() {
        return db.users().allUsers();
    }

    public List<String> rolesOf(long userId) {
        return db.users().roleNames(userId);
    }

    public Result<Void> adminUpdateUser(long userId, String role, boolean active, char[] newPasswordOrNull) {
        Result<Void> denied = deny(Perm.USER_MANAGE);
        if (denied != null) {
            return denied;
        }
        User user = db.users().findById(userId);
        if (user == null) {
            return Result.fail("User not found.");
        }
        Role r = db.users().findRole(role);
        if (r == null) {
            return Result.fail("Unknown role.");
        }
        boolean wasAdmin = db.users().roleNames(userId).contains(Perm.ROLE_ADMIN) && user.active;
        boolean staysAdmin = Perm.ROLE_ADMIN.equals(role) && active;
        if (wasAdmin && !staysAdmin && db.users().countActiveAdmins() <= 1) {
            return Result.fail("At least one active administrator must remain.");
        }
        if (newPasswordOrNull != null && newPasswordOrNull.length > 0) {
            String err = validatePassword(newPasswordOrNull);
            if (err != null) {
                return Result.fail(err);
            }
            user.passwordHash = PasswordHasher.hash(newPasswordOrNull);
        }
        user.active = active;
        db.runInTransaction(() -> {
            db.users().updateUser(user);
            db.users().clearUserRoles(userId);
            UserRole ur = new UserRole();
            ur.userId = userId;
            ur.roleId = r.id;
            db.users().insertUserRole(ur);
        });
        audit.log("UPDATE_USER", "users", userId, "role=" + role + ", active=" + active
                + (newPasswordOrNull != null && newPasswordOrNull.length > 0 ? ", password reset" : ""));
        return Result.ok(null);
    }
}
