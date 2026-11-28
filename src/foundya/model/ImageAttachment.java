package foundya.model;

public abstract class ImageAttachment {
    protected int id;
    protected String filePath;

    public ImageAttachment(int id, String filePath) {
        this.id = id;
        this.filePath = filePath;
    }

    public int getId() {
        return id;
    }

    public String getFilePath() {
        return filePath;
    }
}
