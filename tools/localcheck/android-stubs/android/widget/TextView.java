package android.widget;
import android.content.Context; import android.text.TextWatcher; import android.view.View;
public class TextView extends android.view.View {
    public TextView(Context c) { super(c); }
    public void setText(CharSequence t) {}
    public void setTextSize(float s) {}
    public void setTextColor(int c) {}
    public void setHint(CharSequence h) {}
    public void setSingleLine(boolean b) {}
    public void setInputType(int t) {}
    public void setAllCaps(boolean b) {}
    public void addTextChangedListener(TextWatcher w) {}
    public CharSequence getText() { return null; }
}