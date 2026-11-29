package foundya.controller;

import foundya.model.AccountStatus;
import foundya.model.Admin;
import foundya.model.AuditLogEntry;
import foundya.model.User;
import foundya.model.UserRole;
import foundya.repository.AuditLogRepository;
import foundya.repository.InvestigationRepository;
import foundya.repository.UserRepository;
import foundya.service.AuditLogger;
import foundya.service.Notifier;
import foundya.service.PasswordHasher;
import foundya.service.SessionContext;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AccountController {
    private final UserRepository userRepo;
    private final AuditLogRepository auditRepo;
    private final InvestigationRepository investigationRepo;
    private final PasswordHasher hasher;
    private final Notifier notifier;

    public AccountController(UserRepository userRepo, AuditLogRepository auditRepo,
                             InvestigationRepository investigationRepo,
                             PasswordHasher hasher, Notifier notifier) {
        this.userRepo = userRepo;
        this.auditRepo = auditRepo;
        this.investigationRepo = investigationRepo;
        this.hasher = hasher;
        this.notifier = notifier;
    }

    // UC1: Register Account
    public Map<String, Object> register(String name, String email, String phone, String password) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Full name is required.");
        }
        if (email == null || !email.contains("@")) {
            throw new IllegalArgumentException("A valid email address is required.");
        }
        String normalizedEmail = email.trim().toLowerCase();
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters.");
        }
        if (userRepo.emailExists(normalizedEmail)) {
            throw new IllegalArgumentException("Email is already registered: " + normalizedEmail);
        }

        String hash = hasher.hash(password);
        User user = new User(0, name.trim(), normalizedEmail, phone != null ? phone.trim() : "", hash, UserRole.USER);
        userRepo.save(user);

        User saved = userRepo.findByEmail(normalizedEmail);
        AuditLogger.log(saved, "REGISTER", "User", String.valueOf(saved.getId()), "New user account created successfully.");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("accountId", saved.getId());
        res.put("status", saved.getStatus());
        res.put("message", "Registration successful! Welcome to FoundYa.");
        return res;
    }

    public User login(String email, String password) {
        if (email == null || password == null) {
            throw new IllegalArgumentException("Email and password are required.");
        }
        String normalizedEmail = email.trim().toLowerCase();
        User user = userRepo.findByEmail(normalizedEmail);
        if (user == null || !hasher.verify(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid email or password.");
        }
        if (user.getStatus() == AccountStatus.SUSPENDED) {
            throw new IllegalStateException("Your account has been suspended by an administrator. Please contact support.");
        }
        SessionContext.setCurrentUser(user);
        AuditLogger.log(user, "LOGIN", "Session", String.valueOf(user.getId()), "User signed in successfully.");
        return user;
    }

    public void logout() {
        User u = SessionContext.getCurrentUser();
        if (u != null) {
            AuditLogger.log(u, "LOGOUT", "Session", String.valueOf(u.getId()), "User logged out.");
        }
        SessionContext.setCurrentUser(null);
    }

    // Update Profile & Credentials
    public Map<String, Object> updateProfile(int userId, String newName, String newPhone, String currentPassword, String newPassword) {
        return updateProfile(userId, newName, null, newPhone, currentPassword, newPassword);
    }

    public Map<String, Object> updateProfile(int userId, String newName, String newEmail, String newPhone,
                                             String currentPassword, String newPassword) {
        User target = userRepo.findById(userId);
        if (target == null) {
            throw new IllegalArgumentException("User not found with ID: " + userId);
        }

        User current = SessionContext.getCurrentUser();
        if (current == null || (current.getId() != userId && !current.isAdmin())) {
            throw new IllegalStateException("You are not authorized to update this account.");
        }

        if (newName != null && !newName.trim().isEmpty()) {
            target.setName(newName.trim());
        }
        if (newEmail != null && !newEmail.trim().isEmpty()) {
            String normalized = newEmail.trim().toLowerCase();
            int atIdx = normalized.indexOf('@');
            int dotIdx = atIdx > 0 ? normalized.indexOf('.', atIdx + 1) : -1;
            if (atIdx <= 0 || dotIdx <= atIdx + 1 || dotIdx >= normalized.length() - 1) {
                throw new IllegalArgumentException("Please enter a valid email address.");
            }
            if (!normalized.equalsIgnoreCase(target.getEmail())) {
                User existing = userRepo.findByEmail(normalized);
                if (existing != null && existing.getId() != userId) {
                    throw new IllegalArgumentException("Email is already registered to another account.");
                }
            }
            target.setEmail(normalized);
        }
        if (newPhone != null && !newPhone.trim().isEmpty()) {
            target.setPhone(newPhone.trim());
        }

        if (newPassword != null && !newPassword.trim().isEmpty()) {
            if (currentPassword == null || !hasher.verify(currentPassword, target.getPasswordHash())) {
                throw new IllegalArgumentException("Current password is incorrect.");
            }
            if (newPassword.length() < 6) {
                throw new IllegalArgumentException("New password must be at least 6 characters.");
            }
            target.setPasswordHash(hasher.hash(newPassword));
        }

        userRepo.save(target);
        if (current.getId() == userId) {
            SessionContext.setCurrentUser(target);
        }
        AuditLogger.log(target, "UPDATE_PROFILE", "User", String.valueOf(userId), "User profile / credentials updated successfully.");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", userId);
        res.put("name", target.getName());
        res.put("email", target.getEmail());
        res.put("phone", target.getPhone());
        res.put("message", "Profile updated successfully!");
        return res;
    }

    // UC12: Manage User Accounts (Admin only)
    public List<User> getUsers() {
        SessionContext.requireAdmin();
        return userRepo.findAll();
    }

    public User selectUser(int userId) {
        SessionContext.requireAdmin();
        return userRepo.findById(userId);
    }

    public List<AuditLogEntry> getUserAuditTrail(int userId) {
        SessionContext.requireAdmin();
        User u = userRepo.findById(userId);
        return auditRepo.findByUser(u);
    }

    public int getUserFlagCount(int userId) {
        SessionContext.requireAdmin();
        return investigationRepo.getFlagCount(userId);
    }

    public Map<String, Object> suspendAccount(int userId, String reason) {
        Admin admin = SessionContext.requireAdmin();
        User target = userRepo.findById(userId);
        if (target == null) throw new IllegalArgumentException("User not found: " + userId);
        if (target.isAdmin()) throw new IllegalArgumentException("Cannot suspend an administrator account.");

        target.suspend(reason);
        userRepo.updateStatus(userId, AccountStatus.SUSPENDED);
        SessionContext.endSessions(target);

        AuditLogger.log(admin, "SUSPEND_USER", "User", String.valueOf(userId), reason);
        notifier.notify(userId, "Your FoundYa account has been suspended by an administrator. Reason: " + reason);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", userId);
        res.put("status", AccountStatus.SUSPENDED);
        res.put("message", "User " + target.getName() + " has been suspended.");
        return res;
    }

    public Map<String, Object> activateAccount(int userId) {
        Admin admin = SessionContext.requireAdmin();
        User target = userRepo.findById(userId);
        if (target == null) throw new IllegalArgumentException("User not found: " + userId);

        target.activate();
        userRepo.updateStatus(userId, AccountStatus.ACTIVE);

        AuditLogger.log(admin, "ACTIVATE_USER", "User", String.valueOf(userId), "Account reactivated by admin.");
        notifier.notify(userId, "Your FoundYa account has been reactivated. You can now log in.");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", userId);
        res.put("status", AccountStatus.ACTIVE);
        res.put("message", "User " + target.getName() + " has been reactivated.");
        return res;
    }

    public Map<String, Object> updateUserRole(int userId, UserRole newRole) {
        Admin admin = SessionContext.requireAdmin();
        User target = userRepo.findById(userId);
        if (target == null) throw new IllegalArgumentException("User not found: " + userId);

        userRepo.updateRole(userId, newRole);
        AuditLogger.log(admin, "CHANGE_ROLE", "User", String.valueOf(userId), "Role changed to " + newRole);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", userId);
        res.put("role", newRole);
        res.put("message", "User " + target.getName() + " role updated to " + newRole);
        return res;
    }

    public Map<String, Object> promoteToAdmin(int userId, String reason) {
        Admin admin = SessionContext.requireAdmin();
        User target = userRepo.findById(userId);
        if (target == null) throw new IllegalArgumentException("User not found: " + userId);
        if (target.isAdmin()) throw new IllegalArgumentException("User " + target.getName() + " is already an administrator.");
        if (target.getStatus() != AccountStatus.ACTIVE) {
            throw new IllegalStateException("Only active accounts can be promoted to administrator.");
        }

        userRepo.updateRole(userId, UserRole.ADMIN);
        String note = (reason != null && !reason.trim().isEmpty()) ? reason.trim() : "Promoted to Administrator by " + admin.getName();
        AuditLogger.log(admin, "PROMOTE_ADMIN", "User", String.valueOf(userId), note);
        notifier.notify(userId, "Congratulations! Your FoundYa account has been promoted to Administrator privileges by " + admin.getName() + ".");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", userId);
        res.put("role", UserRole.ADMIN);
        res.put("message", "User " + target.getName() + " has been successfully promoted to Administrator.");
        return res;
    }

    public Map<String, Object> demoteToUser(int userId, String reason) {
        Admin admin = SessionContext.requireAdmin();
        if (admin.getId() == userId) {
            throw new IllegalArgumentException("Self-demotion prohibited: Administrators cannot demote their own account.");
        }
        User target = userRepo.findById(userId);
        if (target == null) throw new IllegalArgumentException("User not found: " + userId);
        if (!target.isAdmin()) throw new IllegalArgumentException("User " + target.getName() + " is not an administrator.");

        userRepo.updateRole(userId, UserRole.USER);
        String note = (reason != null && !reason.trim().isEmpty()) ? reason.trim() : "Demoted to regular User by " + admin.getName();
        AuditLogger.log(admin, "DEMOTE_ADMIN", "User", String.valueOf(userId), note);
        notifier.notify(userId, "Your FoundYa administrator privileges have been revoked by " + admin.getName() + ".");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", userId);
        res.put("role", UserRole.USER);
        res.put("message", "User " + target.getName() + " has been demoted to regular User.");
        return res;
    }
}
