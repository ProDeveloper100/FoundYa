package foundya.model;

public class VerificationQuestion {
    private int id;
    private Integer categoryId;
    private String itemReference;
    private String questionText;

    public VerificationQuestion(int id, Integer categoryId, String itemReference, String questionText) {
        this.id = id;
        this.categoryId = categoryId;
        this.itemReference = itemReference;
        this.questionText = questionText;
    }

    public int getId() { return id; }
    public Integer getCategoryId() { return categoryId; }
    public String getItemReference() { return itemReference; }
    public String getQuestionText() { return questionText; }

    @Override
    public String toString() {
        return questionText;
    }
}
