package foundya.model;

public class ProhibitedItem {
    private int id;
    private String keyword;

    public ProhibitedItem(int id, String keyword) {
        this.id = id;
        this.keyword = keyword;
    }

    public int getId() { return id; }
    public String getKeyword() { return keyword; }
}
