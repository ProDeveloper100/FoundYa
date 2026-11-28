package foundya.model;

public class ClaimProof extends ImageAttachment {
    private int claimId;

    public ClaimProof(int id, int claimId, String filePath) {
        super(id, filePath);
        this.claimId = claimId;
    }

    public int getClaimId() { return claimId; }
}
