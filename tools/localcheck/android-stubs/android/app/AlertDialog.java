package android.app;
import android.content.*; import android.view.View; import android.widget.Button;
public class AlertDialog implements DialogInterface {
    public static final int BUTTON_POSITIVE = -1, BUTTON_NEGATIVE = -2, BUTTON_NEUTRAL = -3;
    public Button getButton(int which) { return null; }
    public void show() {}
    public void dismiss() {}
    public static class Builder {
        public Builder(Context c) {}
        public Builder setTitle(CharSequence t) { return this; }
        public Builder setMessage(CharSequence t) { return this; }
        public Builder setView(View v) { return this; }
        public Builder setPositiveButton(CharSequence t, DialogInterface.OnClickListener l) { return this; }
        public Builder setPositiveButton(int t, DialogInterface.OnClickListener l) { return this; }
        public Builder setNegativeButton(CharSequence t, DialogInterface.OnClickListener l) { return this; }
        public Builder setNegativeButton(int t, DialogInterface.OnClickListener l) { return this; }
        public Builder setNeutralButton(CharSequence t, DialogInterface.OnClickListener l) { return this; }
        public Builder setNeutralButton(int t, DialogInterface.OnClickListener l) { return this; }
        public AlertDialog create() { return null; }
        public AlertDialog show() { return null; }
    }
}