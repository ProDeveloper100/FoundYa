package foundya.model;

public class ClaimAnswer {
    private int id;
    private int claimId;
    private int questionId;
    private String questionText;
    private String answerText;

    public ClaimAnswer(int id, int claimId, int questionId, String questionText, String answerText) {
        this.id = id;
        this.claimId = claimId;
        this.questionId = questionId;
        this.questionText = questionText;
        this.answerText = answerText;
    }

    public int getId() { return id; }
    public int getClaimId() { return claimId; }
    public int getQuestionId() { return questionId; }
    public String getQuestionText() { return questionText; }
    public String getAnswerText() { return answerText; }
}
