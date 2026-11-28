package foundya.service;

import foundya.db.DatabaseManager;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class ProhibitedItemScreener {
    private final List<String> cachedKeywords = new ArrayList<>();
    private final Map<String, Pattern> keywordPatterns = new LinkedHashMap<>();

    public ProhibitedItemScreener() {
        loadKeywords();
    }

    public void loadKeywords() {
        cachedKeywords.clear();
        keywordPatterns.clear();
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT keyword FROM prohibited_items")) {
            while (rs.next()) {
                String raw = rs.getString("keyword");
                if (raw == null) continue;
                String kw = raw.toLowerCase().trim();
                if (!kw.isEmpty() && !keywordPatterns.containsKey(kw)) {
                    cachedKeywords.add(kw);
                    // Whole-word / whole-phrase boundaries avoid substring false positives
                    // (e.g., "gin" in "engineering", "ice" in "price", "rum" in "forum").
                    keywordPatterns.put(kw, Pattern.compile("(?<![a-z0-9])" + Pattern.quote(kw) + "(?![a-z0-9])"));
                }
            }
        } catch (Exception e) {
            System.err.println("[ProhibitedItemScreener] Error loading keywords: " + e.getMessage());
        }
    }

    public boolean isAllowed(String title, String description) {
        String matched = getMatchedKeyword(title, description);
        if (matched != null) {
            System.out.printf("[ProhibitedItemScreener] Prohibited keyword '%s' detected!%n", matched);
            return false;
        }
        return true;
    }

    public String getMatchedKeyword(String title, String description) {
        String combined = ((title != null ? title : "") + " " + (description != null ? description : "")).toLowerCase();
        for (Map.Entry<String, Pattern> entry : keywordPatterns.entrySet()) {
            if (entry.getValue().matcher(combined).find()) {
                return entry.getKey();
            }
        }
        return null;
    }
}
