package android.view;
import android.content.Context;
public class ViewGroup extends View {
    public ViewGroup(Context c) { super(c); }
    public void addView(View child) {}
    public void addView(View child, ViewGroup.LayoutParams params) {}
    public void removeAllViews() {}
    public static class LayoutParams {
        public static final int MATCH_PARENT = -1, WRAP_CONTENT = -2;
        public LayoutParams(int w, int h) {}
    }
}