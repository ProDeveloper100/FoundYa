package foundya.model;

import java.time.LocalDateTime;

public class Admin extends User {
    public Admin(int id, String name, String email, String phone, String passwordHash) {
        super(id, name, email, phone, passwordHash, UserRole.ADMIN);
    }

    public Admin(int id, String accountCode, String name, String email, String phone, String passwordHash, AccountStatus status, LocalDateTime createdAt) {
        super(id, accountCode, name, email, phone, passwordHash, UserRole.ADMIN, status, createdAt);
    }

    public Admin(int id, String name, String email, String phone, String passwordHash, AccountStatus status, LocalDateTime createdAt) {
        super(id, name, email, phone, passwordHash, UserRole.ADMIN, status, createdAt);
    }
}
