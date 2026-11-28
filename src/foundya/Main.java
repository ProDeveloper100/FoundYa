package foundya;

import foundya.controller.*;
import foundya.db.DatabaseManager;
import foundya.repository.*;
import foundya.service.*;
import foundya.ui.MainFrame;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        // Set System Look & Feel
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            System.out.println("=================================================================");
            System.out.println("   FOUNDYA: ITEM MATCHING & DETECTION SYSTEM");
            System.out.println("   Starting Java Swing Application with SQLite SQL Backend...");
            System.out.println("=================================================================");

            // 1. Initialize Database & Schema
            DatabaseManager.getInstance();

            // 2. Initialize Services (Pure Fabrications)
            PasswordHasher hasher = new SimplePasswordHasher();
            FileStorage fileStorage = new LocalFileStorage();
            Notifier notifier = new SystemNotifier();
            ProhibitedItemScreener screener = new ProhibitedItemScreener();

            // 3. Initialize Repositories (Data Access Layer)
            UserRepository userRepo = new UserRepository();
            LostItemRepository itemRepo = new LostItemRepository();
            ClaimRepository claimRepo = new ClaimRepository();
            RequestRepository requestRepo = new RequestRepository();
            AuditLogRepository auditRepo = new AuditLogRepository();
            InvestigationRepository investigationRepo = new InvestigationRepository();
            CatalogRepository catalogRepo = new CatalogRepository();

            // 4. Initialize GRASP Controllers
            AccountController accountCtrl = new AccountController(userRepo, auditRepo, investigationRepo, hasher, notifier);
            LostItemController itemCtrl = new LostItemController(itemRepo, investigationRepo, fileStorage, notifier);
            ClaimController claimCtrl = new ClaimController(claimRepo, itemRepo, investigationRepo, fileStorage, notifier);
            InvestigationController investigationCtrl = new InvestigationController(auditRepo, investigationRepo, userRepo, notifier);
            RequestBoardController requestCtrl = new RequestBoardController(requestRepo, screener, fileStorage, notifier);

            // 5. Launch Authentication Portal First (Strict Modal Entry - Nothing else active)
            foundya.ui.LoginRegisterFrame loginWin = new foundya.ui.LoginRegisterFrame(accountCtrl, null);
            loginWin.showAndWait(); // has native minimize / maximize / close; returns when the window closes

            if (!loginWin.isAuthenticated()) {
                System.out.println("[FoundYa] Authentication not completed. Exiting application.");
                System.exit(0);
            }

            // 6. Launch Main Application once authenticated
            MainFrame frame = new MainFrame(accountCtrl, itemCtrl, claimCtrl, investigationCtrl, requestCtrl, catalogRepo);
            frame.setVisible(true);

            System.out.println("[FoundYa] Main application window launched successfully.");
        });
    }
}
