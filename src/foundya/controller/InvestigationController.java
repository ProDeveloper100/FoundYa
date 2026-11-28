package foundya.controller;

import foundya.model.AccountFlag;
import foundya.model.Admin;
import foundya.model.AuditLogEntry;
import foundya.model.Investigation;
import foundya.model.InvestigationOutcome;
import foundya.model.User;
import foundya.repository.AuditLogRepository;
import foundya.repository.InvestigationRepository;
import foundya.repository.UserRepository;
import foundya.service.AuditLogger;
import foundya.service.Notifier;
import foundya.service.SessionContext;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class InvestigationController {
    private final AuditLogRepository auditRepo;
    private final InvestigationRepository investigationRepo;
    private final UserRepository userRepo;
    private final Notifier notifier;

    public InvestigationController(AuditLogRepository auditRepo, InvestigationRepository investigationRepo,
                                   UserRepository userRepo, Notifier notifier) {
        this.auditRepo = auditRepo;
        this.investigationRepo = investigationRepo;
        this.userRepo = userRepo;
        this.notifier = notifier;
    }

    // UC8: Investigate Suspicious Activity (Admin only)
    public List<AuditLogEntry> searchAuditLog(String scope) {
        SessionContext.requireAdmin();
        return auditRepo.search(scope);
    }

    public AuditLogEntry viewRecordDetails(int recordId) {
        SessionContext.requireAdmin();
        return auditRepo.findDetails(recordId);
    }

    public Map<String, Object> flagAccount(int userId, String findings) {
        Admin admin = SessionContext.requireAdmin();
        User target = userRepo.findById(userId);
        if (target == null) throw new IllegalArgumentException("User not found: " + userId);

        investigationRepo.addFlag(userId, admin.getId(), admin.getName(), findings);
        AuditLogger.log(admin, "FLAG_ACCOUNT", "User", String.valueOf(userId), findings);
        notifier.notify(userId, "Your account has received a security flag from administration: " + findings);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", userId);
        res.put("message", "User " + target.getName() + " flagged for suspicious activity.");
        return res;
    }

    public List<AccountFlag> getUserFlags(int userId) {
        SessionContext.requireAdmin();
        return investigationRepo.findFlagsByUser(userId);
    }

    public Map<String, Object> startInvestigation(String scope, String findings, InvestigationOutcome outcome) {
        Admin admin = SessionContext.requireAdmin();
        Investigation inv = new Investigation(0, admin.getId(), admin.getName(), scope, findings, outcome, LocalDateTime.now());
        investigationRepo.save(inv);

        AuditLogger.log(admin, "CREATE_INVESTIGATION", "Investigation", scope, "Outcome: " + outcome);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("scope", scope);
        res.put("outcome", outcome);
        res.put("message", "Investigation recorded successfully.");
        return res;
    }

    public List<Investigation> getInvestigations() {
        SessionContext.requireAdmin();
        return investigationRepo.findAll();
    }
}
