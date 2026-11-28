package foundya.db;

import foundya.service.PasswordHasher;
import foundya.service.SimplePasswordHasher;

import java.sql.*;

public class DatabaseManager {
    private static final String DB_FILE = "foundya.db";
    private static final String URL = "jdbc:sqlite:" + DB_FILE;

    private static DatabaseManager instance;

    static {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            System.err.println("[DatabaseManager] SQLite JDBC Driver not found on classpath: " + e.getMessage());
        }
    }

    private DatabaseManager() {
        initSchema();
        seedInitialData();
    }

    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager();
        }
        return instance;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL);
    }

    private void initSchema() {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            // Users table
            stmt.execute("CREATE TABLE IF NOT EXISTS users (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "account_code TEXT UNIQUE, " +
                    "name TEXT NOT NULL, " +
                    "email TEXT UNIQUE NOT NULL, " +
                    "phone TEXT NOT NULL, " +
                    "password_hash TEXT NOT NULL, " +
                    "role TEXT NOT NULL, " +
                    "status TEXT NOT NULL, " +
                    "created_at TEXT NOT NULL" +
                    ")");

            // Categories
            try { stmt.execute("ALTER TABLE users ADD COLUMN account_code TEXT"); } catch (Exception ignored) {}

            stmt.execute("CREATE TABLE IF NOT EXISTS categories (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT UNIQUE NOT NULL" +
                    ")");

            // Verification Questions
            stmt.execute("CREATE TABLE IF NOT EXISTS verification_questions (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "category_id INTEGER, " +
                    "item_reference TEXT, " +
                    "question_text TEXT NOT NULL" +
                    ")");

            // Lost Items
            stmt.execute("CREATE TABLE IF NOT EXISTS lost_items (" +
                    "reference_id TEXT PRIMARY KEY, " +
                    "title TEXT NOT NULL, " +
                    "category_id INTEGER NOT NULL, " +
                    "category_name TEXT NOT NULL, " +
                    "description TEXT NOT NULL, " +
                    "distinguishing_marks TEXT, " +
                    "date_lost TEXT NOT NULL, " +
                    "location TEXT NOT NULL, " +
                    "status TEXT NOT NULL, " +
                    "owner_id INTEGER NOT NULL, " +
                    "owner_name TEXT NOT NULL, " +
                    "owner_phone TEXT NOT NULL, " +
                    "return_date TEXT, " +
                    "submitted_at TEXT NOT NULL" +
                    ")");

            // Item Images
            stmt.execute("CREATE TABLE IF NOT EXISTS item_images (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "item_reference TEXT NOT NULL, " +
                    "file_path TEXT NOT NULL, " +
                    "uploaded_at TEXT NOT NULL" +
                    ")");

            // Claims
            stmt.execute("CREATE TABLE IF NOT EXISTS claims (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "lost_item_reference TEXT NOT NULL, " +
                    "finder_id INTEGER NOT NULL, " +
                    "finder_name TEXT NOT NULL, " +
                    "finder_phone TEXT NOT NULL, " +
                    "found_location TEXT NOT NULL, " +
                    "found_date TEXT NOT NULL, " +
                    "item_condition TEXT NOT NULL, " +
                    "status TEXT NOT NULL, " +
                    "finder_rating INTEGER, " +
                    "submitted_at TEXT NOT NULL" +
                    ")");

            // Claim Answers
            stmt.execute("CREATE TABLE IF NOT EXISTS claim_answers (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "claim_id INTEGER NOT NULL, " +
                    "question_id INTEGER NOT NULL, " +
                    "question_text TEXT NOT NULL, " +
                    "answer_text TEXT NOT NULL" +
                    ")");

            // Claim Proofs
            stmt.execute("CREATE TABLE IF NOT EXISTS claim_proofs (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "claim_id INTEGER NOT NULL, " +
                    "file_path TEXT NOT NULL" +
                    ")");

            // Moderation Decisions
            stmt.execute("CREATE TABLE IF NOT EXISTS moderation_decisions (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "admin_id INTEGER NOT NULL, " +
                    "admin_name TEXT NOT NULL, " +
                    "target_type TEXT NOT NULL, " +
                    "target_id TEXT NOT NULL, " +
                    "decision TEXT NOT NULL, " +
                    "reason TEXT NOT NULL, " +
                    "decided_at TEXT NOT NULL" +
                    ")");

            // Disputes
            stmt.execute("CREATE TABLE IF NOT EXISTS disputes (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "claim_id INTEGER NOT NULL, " +
                    "lost_item_reference TEXT NOT NULL, " +
                    "reporter_id INTEGER NOT NULL, " +
                    "reporter_name TEXT NOT NULL, " +
                    "description TEXT NOT NULL, " +
                    "status TEXT NOT NULL, " +
                    "reported_at TEXT NOT NULL" +
                    ")");

            // Item Requests
            stmt.execute("CREATE TABLE IF NOT EXISTS item_requests (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "requester_id INTEGER NOT NULL, " +
                    "requester_name TEXT NOT NULL, " +
                    "requester_phone TEXT NOT NULL, " +
                    "title TEXT NOT NULL, " +
                    "description TEXT NOT NULL, " +
                    "category_id INTEGER NOT NULL, " +
                    "category_name TEXT NOT NULL, " +
                    "arrangement TEXT NOT NULL, " +
                    "budget_min REAL, " +
                    "budget_max REAL, " +
                    "trade_item TEXT, " +
                    "needed_by TEXT, " +
                    "status TEXT NOT NULL, " +
                    "created_at TEXT NOT NULL" +
                    ")");

            // Offers
            stmt.execute("CREATE TABLE IF NOT EXISTS offers (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "request_id INTEGER NOT NULL, " +
                    "offeror_id INTEGER NOT NULL, " +
                    "offeror_name TEXT NOT NULL, " +
                    "offeror_phone TEXT NOT NULL, " +
                    "offer_type TEXT NOT NULL, " +
                    "price REAL, " +
                    "trade_item TEXT, " +
                    "item_condition TEXT NOT NULL, " +
                    "message TEXT NOT NULL, " +
                    "status TEXT NOT NULL, " +
                    "submitted_at TEXT NOT NULL" +
                    ")");

            // Offer Images
            stmt.execute("CREATE TABLE IF NOT EXISTS offer_images (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "offer_id INTEGER NOT NULL, " +
                    "file_path TEXT NOT NULL" +
                    ")");

            // Audit Logs
            stmt.execute("CREATE TABLE IF NOT EXISTS audit_logs (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "user_id INTEGER NOT NULL, " +
                    "user_name TEXT NOT NULL, " +
                    "action TEXT NOT NULL, " +
                    "target_type TEXT NOT NULL, " +
                    "target_id TEXT NOT NULL, " +
                    "reason TEXT, " +
                    "timestamp TEXT NOT NULL" +
                    ")");

            // Notifications
            stmt.execute("CREATE TABLE IF NOT EXISTS notifications (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "recipient_id INTEGER NOT NULL, " +
                    "message TEXT NOT NULL, " +
                    "is_read INTEGER DEFAULT 0, " +
                    "created_at TEXT NOT NULL" +
                    ")");

            // Prohibited Items
            stmt.execute("CREATE TABLE IF NOT EXISTS prohibited_items (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "keyword TEXT UNIQUE NOT NULL" +
                    ")");

            // Investigations
            stmt.execute("CREATE TABLE IF NOT EXISTS investigations (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "admin_id INTEGER NOT NULL, " +
                    "admin_name TEXT NOT NULL, " +
                    "scope TEXT NOT NULL, " +
                    "findings TEXT NOT NULL, " +
                    "outcome TEXT NOT NULL, " +
                    "created_at TEXT NOT NULL" +
                    ")");

            // Account Flags
            stmt.execute("CREATE TABLE IF NOT EXISTS account_flags (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "user_id INTEGER NOT NULL, " +
                    "admin_id INTEGER NOT NULL, " +
                    "admin_name TEXT NOT NULL, " +
                    "reason TEXT NOT NULL, " +
                    "is_cleared INTEGER DEFAULT 0, " +
                    "flagged_at TEXT NOT NULL" +
                    ")");

            // Messages
            stmt.execute("CREATE TABLE IF NOT EXISTS messages (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "sender_id INTEGER NOT NULL, " +
                    "sender_name TEXT NOT NULL, " +
                    "recipient_id INTEGER NOT NULL, " +
                    "recipient_name TEXT NOT NULL, " +
                    "text TEXT NOT NULL, " +
                    "sent_at TEXT NOT NULL" +
                    ")");

        } catch (SQLException e) {
            System.err.println("[DatabaseManager] Error creating tables: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void seedInitialData() {
        PasswordHasher hasher = new SimplePasswordHasher();
        try (Connection conn = getConnection()) {
            // Check if users exist
            try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return; // Already seeded
                }
            }

            // Seed Users
            String insertUser = "INSERT INTO users (name, email, phone, password_hash, role, status, created_at) VALUES (?, ?, ?, ?, ?, ?, datetime('now'))";
            try (PreparedStatement ps = conn.prepareStatement(insertUser)) {
                // Admin: Prof. Majid Hussain
                ps.setString(1, "Prof. Majid Hussain (Admin)");
                ps.setString(2, "admin@foundya.com");
                ps.setString(3, "+92-300-1112233");
                ps.setString(4, hasher.hash("admin123"));
                ps.setString(5, "ADMIN");
                ps.setString(6, "ACTIVE");
                ps.executeUpdate();

                // User 1: Aarez Absar
                ps.setString(1, "Aarez Absar");
                ps.setString(2, "aarez@foundya.com");
                ps.setString(3, "+92-301-2223344");
                ps.setString(4, hasher.hash("aarez123"));
                ps.setString(5, "USER");
                ps.setString(6, "ACTIVE");
                ps.executeUpdate();

                // User 2: Muhammad Saleh
                ps.setString(1, "Muhammad Saleh");
                ps.setString(2, "saleh@foundya.com");
                ps.setString(3, "+92-302-3334455");
                ps.setString(4, hasher.hash("saleh123"));
                ps.setString(5, "USER");
                ps.setString(6, "ACTIVE");
                ps.executeUpdate();

                // User 3: Hamza Ali (Finder)
                ps.setString(1, "Hamza Ali");
                ps.setString(2, "hamza@foundya.com");
                ps.setString(3, "+92-303-4445566");
                ps.setString(4, hasher.hash("hamza123"));
                ps.setString(5, "USER");
                ps.setString(6, "ACTIVE");
                ps.executeUpdate();
            }

            // Seed Categories (8 Clean, Meaningful Categories)
            String[] cats = {
                    "Electronics", "ID Cards & Wallets", "Bags & Backpacks", "Keys",
                    "Books & Stationery", "Clothing & Accessories", "Lab & Sports Equipment", "Other"
            };
            String insertCat = "INSERT INTO categories (name) VALUES (?)";
            try (PreparedStatement ps = conn.prepareStatement(insertCat)) {
                for (String c : cats) {
                    ps.setString(1, c);
                    ps.executeUpdate();
                }
            }

            // Seed Category Verification Questions
            String insertQ = "INSERT INTO verification_questions (category_id, question_text) VALUES (?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insertQ)) {
                // Electronics (ID 1)
                ps.setInt(1, 1);
                ps.setString(2, "What is the device color, case color, or lock screen wallpaper?");
                ps.executeUpdate();
                ps.setInt(1, 1);
                ps.setString(2, "Are there any distinctive scratches, stickers, or serial numbers?");
                ps.executeUpdate();

                // ID Cards & Wallets (ID 2)
                ps.setInt(1, 2);
                ps.setString(2, "Name at least two specific cards or unique items inside.");
                ps.executeUpdate();
                ps.setInt(1, 2);
                ps.setString(2, "What specific brand, color, or material is the wallet?");
                ps.executeUpdate();

                // Bags & Backpacks (ID 3)
                ps.setInt(1, 3);
                ps.setString(2, "What brand is the bag and what key items are in the front pocket?");
                ps.executeUpdate();

                // Keys (ID 4)
                ps.setInt(1, 4);
                ps.setString(2, "Describe the keychain, color, or number of keys attached.");
                ps.executeUpdate();

                // Books & Stationery (ID 5)
                ps.setInt(1, 5);
                ps.setString(2, "What edition, title, or written notes are on the cover/first page?");
                ps.executeUpdate();

                // Clothing & Accessories (ID 6)
                ps.setInt(1, 6);
                ps.setString(2, "What is the brand, size, color, or distinctive design/strap?");
                ps.executeUpdate();

                // Lab & Sports Equipment (ID 7)
                ps.setInt(1, 7);
                ps.setString(2, "What brand, component markings, or distinctive scratches are on it?");
                ps.executeUpdate();

                // Other (ID 8)
                ps.setInt(1, 8);
                ps.setString(2, "Please describe unique identifiable markings, scratches, or details.");
                ps.executeUpdate();
            }

            // Seed Prohibited Items (word-boundary matched, expanded & curated for zero false positives)
            String[] prohibited = {
                    // Firearms, Weapons & Tactical
                    "weapon", "weapons", "firearm", "firearms", "gun", "guns", "handgun", "pistol",
                    "revolver", "rifle", "assault rifle", "sniper rifle", "shotgun", "sawed-off shotgun",
                    "submachine gun", "machine gun", "ak-47", "ak47", "ar-15", "ar15", "m16",
                    "m4 carbine", "uzi", "kalashnikov", "glock", "beretta", "sig sauer", "desert eagle",
                    "ghost gun", "3d printed gun", "air gun", "air rifle", "air pistol", "airsoft gun",
                    "bb gun", "pellet gun", "stun gun", "taser", "electroshock weapon", "flare gun",
                    "replica gun", "replica firearm", "replica weapon", "replica pistol",
                    "ammo", "ammunition", "bullet", "bullets", "hollow point", "buckshot",
                    "ammo clip", "gun clip", "gun magazine", "ammo magazine", "rifle magazine",
                    "ammo cartridge", "bullet cartridge", "gun holster", "pistol holster",
                    "silencer", "suppressor", "bump stock", "gunpowder", "black powder",
                    "knife", "knives", "switchblade", "butterfly knife", "balisong", "combat knife",
                    "tactical knife", "hunting knife", "bowie knife", "stiletto knife", "trench knife",
                    "throwing knife", "throwing star", "dagger", "dirk", "bayonet", "machete",
                    "katana", "sword", "spear", "shuriken", "nunchaku", "knife blade", "razor blade",
                    "straight razor", "combat blade", "tactical blade", "brass knuckles",
                    "brass knuckle", "knuckle duster", "spiked knuckles", "telescopic baton",
                    "billy club", "kubotan", "crossbow", "crossbow bolt", "blowgun", "slingshot",
                    "pepper spray", "mace spray", "tear gas",

                    // Explosives & Pyrotechnics
                    "bomb", "pipe bomb", "molotov", "molotov cocktail", "grenade", "flashbang",
                    "smoke grenade", "landmine", "claymore", "ied", "tnt", "c-4", "c4", "rdx",
                    "semtex", "dynamite", "napalm", "thermite", "detonator", "blasting cap",
                    "explosive", "explosives", "firework", "fireworks", "firecracker", "signal flare",

                    // Narcotics, Controlled Drugs & Paraphernalia
                    "drug", "drugs", "narcotic", "narcotics", "heroin", "cocaine", "crack cocaine",
                    "meth", "methamphetamine", "crystal meth", "crystal ice", "ice meth", "fentanyl",
                    "carfentanil", "oxycodone", "oxycontin", "hydrocodone", "vicodin", "percocet",
                    "tramadol", "morphine", "codeine", "codeine lean", "purple drank", "opium",
                    "opioid", "opioids", "methadone", "suboxone", "xanax", "alprazolam", "valium",
                    "diazepam", "klonopin", "ativan", "rohypnol", "roofies", "ketamine", "ghb", "pcp",
                    "angel dust", "lsd", "lsd acid", "acid tab", "dmt", "ayahuasca", "psilocybin",
                    "magic mushroom", "magic mushrooms", "shrooms", "mdma", "ecstasy", "molly",
                    "amphetamine", "amphetamines", "adderall", "ritalin", "vyvanse", "cannabis",
                    "marijuana", "weed", "weed joint", "cannabis joint", "marijuana joint", "weed pot",
                    "hashish", "charas", "hash oil", "dab rig", "thc", "thc oil", "thc vape",
                    "thc gummy", "thc cartridge", "cbd", "cbd oil", "k2 spice", "synthetic weed",
                    "bath salts", "salvia", "kratom", "anabolic", "anabolic steroid",
                    "anabolic steroids", "steroid", "steroids", "bong", "bong pipe", "crack pipe",
                    "meth pipe", "smoking pipe", "drug syringe", "syringe", "hypodermic needle",

                    // Alcohol, Tobacco, Vapes & Smokeless
                    "alcohol", "liquor", "booze", "whiskey", "whisky", "vodka", "tequila", "brandy",
                    "bourbon", "scotch", "absinthe", "champagne", "moonshine", "rum bottle",
                    "gin bottle", "beer", "lager", "hard cider", "cider", "wine", "red wine",
                    "white wine", "wine bottle", "keg", "cigarette", "cigarettes", "cigar", "cigars",
                    "tobacco", "rolling tobacco", "shisha", "sheesha", "hookah", "hookah pipe",
                    "vape", "vape pod", "vape pen", "vape juice", "vape cartridge", "e-cigarette",
                    "ecigarette", "e-liquid", "nicotine", "nicotine pouch", "liquid nicotine",
                    "juul", "elfbar", "velo pouch", "zyn pouch", "snus", "gutka", "naswar",
                    "niswar", "paan masala", "mainpuri",

                    // Academic Dishonesty, Forgery & Fraud
                    "exam paper", "leaked exam", "leaked exam paper", "leaked paper", "paper leak",
                    "exam leak", "stolen exam", "leaked test paper", "stolen test paper",
                    "final exam paper", "midterm paper leak", "exam answer key", "answer key",
                    "quiz solution", "assignment for hire", "exam proxy", "proxy exam",
                    "take my exam", "cheating earpiece", "spy earpiece", "fake id", "forged id",
                    "fake student id", "fake cnic", "fake passport", "fake license",
                    "fake driving license", "fake degree", "fake diploma", "fake transcript",
                    "fake certificate", "fake medical certificate", "fake prescription",
                    "fake receipt", "fake currency", "fake money", "fake notes", "counterfeit",
                    "counterfeit money", "counterfeit currency", "counterfeit notes", "forged",
                    "forgery", "skimmer", "credit card skimmer", "card cloner", "cloned card",
                    "sim clone", "fullz", "cvv", "cvv2", "cc dumps", "card dumps", "exam dumps",
                    "stolen card", "stolen credit card", "stolen id", "stolen account", "stolen phone",
                    "stolen laptop", "stolen bike", "stolen goods", "black market", "contraband",
                    "smuggled", "looted", "robbed", "pirated", "knockoff", "illegal", "illicit",

                    // Cybercrime & Malicious Tools
                    "malware", "ransomware", "spyware", "keylogger", "trojan", "rootkit", "botnet",
                    "phishing", "phishing kit", "hacking tool", "wifi jammer", "signal jammer",
                    "cell jammer", "rfid skimming", "zero-day exploit", "software exploit",
                    "hacking exploit", "password cracker", "ddos tool", "ddos service",
                    "cracked software", "pirated software",

                    // Adult / Explicit, Hazardous Chemicals & Regulated Wildlife/Organs
                    "porn", "pornography", "adult dvd", "nsfw", "escort", "prostitution", "sex toy",
                    "explicit video", "biohazard", "radioactive", "uranium", "plutonium", "cyanide",
                    "arsenic", "ricin", "anthrax", "chloroform", "sulfuric acid",
                    "hydrochloric acid", "nitric acid", "poison", "poisonous", "venom",
                    "toxic chemical", "hazardous waste", "corrosive chemical", "human organ",
                    "human organs", "kidney for sale", "human blood", "blood bag", "ivory",
                    "animal skin", "snake skin", "tiger skin", "endangered animal", "exotic pet",
                    "live animal"
            };
            String insertProhib = "INSERT OR IGNORE INTO prohibited_items (keyword) VALUES (?)";
            try (PreparedStatement ps = conn.prepareStatement(insertProhib)) {
                for (String p : prohibited) {
                    ps.setString(1, p);
                    ps.executeUpdate();
                }
            }

            // Seed sample active lost item (Reported by Aarez)
            String insertItem = "INSERT INTO lost_items (reference_id, title, category_id, category_name, description, distinguishing_marks, date_lost, location, status, owner_id, owner_name, owner_phone, submitted_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, datetime('now', '-2 days'), ?, ?, ?, ?, ?, datetime('now', '-2 days'))";
            try (PreparedStatement ps = conn.prepareStatement(insertItem)) {
                ps.setString(1, "LI2026001");
                ps.setString(2, "Black Leather Laptop Bag with HP Spectre");
                ps.setInt(3, 1);
                ps.setString(4, "Electronics & Gadgets");
                ps.setString(5, "Left in CS Lab 3 during afternoon class. Contains black HP laptop, charger, and a red notebook.");
                ps.setString(6, "Small sticker of GitHub Octocat on laptop lid, blue keychain on zip.");
                ps.setString(7, "CS Lab 3, Main Academic Complex");
                ps.setString(8, "ACTIVE_LISTING");
                ps.setInt(9, 2);
                ps.setString(10, "Aarez Absar");
                ps.setString(11, "+92-301-2223344");
                ps.executeUpdate();
            }

            // Verification question for LI2026001
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO verification_questions (category_id, item_reference, question_text) VALUES (1, 'LI2026001', 'What is the exact color and text of the notebook inside?')")) {
                ps.executeUpdate();
            }

            // Seed a sample pending item for Admin review (UC3)
            try (PreparedStatement ps = conn.prepareStatement(insertItem)) {
                ps.setString(1, "LI2026002");
                ps.setString(2, "Silver Fossil Wristwatch");
                ps.setInt(3, 6);
                ps.setString(4, "Jewelry & Watches");
                ps.setString(5, "Lost near Cafeteria outer benches.");
                ps.setString(6, "Slight scratch on glass near 4 o'clock.");
                ps.setString(7, "Central Campus Cafeteria Lawn");
                ps.setString(8, "PENDING_REVIEW");
                ps.setInt(9, 3);
                ps.setString(10, "Muhammad Saleh");
                ps.setString(11, "+92-302-3334455");
                ps.executeUpdate();
            }

            // Seed sample item request (UC9/10/11)
            String insertReq = "INSERT INTO item_requests (requester_id, requester_name, requester_phone, title, description, category_id, category_name, arrangement, budget_min, budget_max, trade_item, needed_by, status, created_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, date('now', '+7 days'), 'OPEN', datetime('now', '-1 days'))";
            try (PreparedStatement ps = conn.prepareStatement(insertReq)) {
                ps.setInt(1, 3);
                ps.setString(2, "Muhammad Saleh");
                ps.setString(3, "+92-302-3334455");
                ps.setString(4, "Scientific Calculator Casio fx991EX");
                ps.setString(5, "Need for upcoming midterms. Classwiz series preferred.");
                ps.setInt(6, 1);
                ps.setString(7, "Electronics & Gadgets");
                ps.setString(8, "BUY");
                ps.setDouble(9, 2000.0);
                ps.setDouble(10, 3500.0);
                ps.setString(11, "");
                ps.executeUpdate();
            }

            // Initial audit log entry
            String insertAudit = "INSERT INTO audit_logs (user_id, user_name, action, target_type, target_id, reason, timestamp) VALUES (?, ?, ?, ?, ?, ?, datetime('now'))";
            try (PreparedStatement ps = conn.prepareStatement(insertAudit)) {
                ps.setInt(1, 1);
                ps.setString(2, "Prof. Majid Hussain (Admin)");
                ps.setString(3, "SYSTEM_INIT");
                ps.setString(4, "SYSTEM");
                ps.setString(5, "FOUNDYA");
                ps.setString(6, "Initial system installation and default catalog population");
                ps.executeUpdate();
            }

            System.out.println("[DatabaseManager] Database initialized and seeded successfully with default data.");
        } catch (SQLException e) {
            System.err.println("[DatabaseManager] Seed error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
