package foundya.service;

import foundya.model.Admin;
import foundya.model.User;

public class SessionContext {
    private static User currentUser;

    public static synchronized void setCurrentUser(User user) {
        currentUser = user;
        if (user != null) {
            System.out.printf("[SessionContext] Active Session: %s (%s, Role=%s)%n", user.getName(), user.getEmail(), user.getRole());
        } else {
            System.out.println("[SessionContext] Session Cleared.");
        }
    }

    public static synchronized User getCurrentUser() {
        return currentUser;
    }

    public static synchronized boolean isLoggedIn() {
        return currentUser != null;
    }

    public static synchronized boolean isAdmin() {
        return currentUser != null && currentUser.isAdmin();
    }

    public static synchronized Admin requireAdmin() {
        if (currentUser == null || !currentUser.isAdmin()) {
            throw new SecurityException("Access Denied: Administrative privileges required.");
        }
        if (currentUser instanceof Admin) {
            return (Admin) currentUser;
        }
        return new Admin(currentUser.getId(), currentUser.getName(), currentUser.getEmail(), currentUser.getPhone(), currentUser.getPasswordHash());
    }

    public static synchronized void endSessions(User user) {
        if (currentUser != null && currentUser.getId() == user.getId()) {
            currentUser = null;
        }
    }
}
