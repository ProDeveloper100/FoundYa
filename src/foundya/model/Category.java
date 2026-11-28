package foundya.model;

import java.util.ArrayList;
import java.util.List;

public class Category {
    private int id;
    private String name;
    private List<VerificationQuestion> defaultQuestions = new ArrayList<>();

    public Category(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() { return id; }
    public String getName() { return name; }

    public void addDefaultQuestion(VerificationQuestion q) {
        defaultQuestions.add(q);
    }

    public List<VerificationQuestion> getDefaultQuestions() {
        return defaultQuestions;
    }

    @Override
    public String toString() {
        return name;
    }
}
