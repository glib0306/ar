package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.aaris.data.entity.Permission;
import com.aaris.data.entity.Role;
import com.aaris.data.entity.RolePermission;
import com.aaris.data.entity.User;
import com.aaris.data.entity.UserRole;

import java.util.List;

@Dao
public interface UserDao {
    @Insert
    long insertUser(User user);

    @Update
    void updateUser(User user);

    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    User findByUsername(String username);

    @Query("SELECT * FROM users WHERE id = :id")
    User findById(long id);

    @Query("SELECT * FROM users ORDER BY username")
    List<User> allUsers();

    @Query("SELECT COUNT(*) FROM users")
    int countUsers();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertRole(Role role);

    @Query("SELECT * FROM roles WHERE name = :name LIMIT 1")
    Role findRole(String name);

    @Query("SELECT COUNT(*) FROM roles")
    int countRoles();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertPermission(Permission permission);

    @Query("SELECT * FROM permissions WHERE code = :code LIMIT 1")
    Permission findPermission(String code);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertUserRole(UserRole userRole);

    @Query("DELETE FROM user_roles WHERE userId = :userId")
    void clearUserRoles(long userId);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertRolePermission(RolePermission rp);

    @Query("SELECT DISTINCT p.code FROM permissions p JOIN role_permissions rp ON rp.permissionId = p.id "
            + "JOIN user_roles ur ON ur.roleId = rp.roleId WHERE ur.userId = :userId")
    List<String> permissionCodes(long userId);

    @Query("SELECT r.name FROM roles r JOIN user_roles ur ON ur.roleId = r.id WHERE ur.userId = :userId ORDER BY r.name")
    List<String> roleNames(long userId);

    @Query("SELECT COUNT(*) FROM users u JOIN user_roles ur ON ur.userId = u.id JOIN roles r ON r.id = ur.roleId "
            + "WHERE r.name = 'ADMIN' AND u.active = 1")
    int countActiveAdmins();
}
