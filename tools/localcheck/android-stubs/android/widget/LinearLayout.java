package android.widget;
import android.content.Context;
public class LinearLayout extends android.view.ViewGroup {
    public static final int HORIZONTAL = 0, VERTICAL = 1;
    public LinearLayout(Context c) { super(c); }
    public void setOrientation(int o) {}
    public static class LayoutParams extends android.view.ViewGroup.LayoutParams {
        public LayoutParams(int w, int h) { super(w, h); }
        public LayoutParams(int w, int h, float weight) { super(w, h); }
    }
}