package android.view;
import android.content.Context;
public class View {
    public static final int VISIBLE = 0, GONE = 8;
    public View(Context c) {}
    public void setBackgroundColor(int c) {}
    public void setPadding(int l, int t, int r, int b) {}
    public void setEnabled(boolean e) {}
    public void setVisibility(int v) {}
    public void setOnClickListener(OnClickListener l) {}
    public void setLayoutParams(ViewGroup.LayoutParams p) {}
    public void setOnApplyWindowInsetsListener(OnApplyWindowInsetsListener l) {}
    public interface OnClickListener { void onClick(View v); }
    public interface OnApplyWindowInsetsListener { WindowInsets onApplyWindowInsets(View v, WindowInsets insets); }
}