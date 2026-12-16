package android.content;
public class Intent {
    public static final String ACTION_OPEN_DOCUMENT = "android.intent.action.OPEN_DOCUMENT";
    public static final String ACTION_CREATE_DOCUMENT = "android.intent.action.CREATE_DOCUMENT";
    public static final String CATEGORY_OPENABLE = "android.intent.category.OPENABLE";
    public static final String EXTRA_TITLE = "android.intent.extra.TITLE";
    public Intent(String action) {}
    public Intent addCategory(String c) { return this; }
    public Intent setType(String t) { return this; }
    public Intent putExtra(String name, String value) { return this; }
    public android.net.Uri getData() { return null; }
}