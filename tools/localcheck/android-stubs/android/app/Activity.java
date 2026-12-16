package android.app;
import android.content.*; import android.os.Bundle; import android.view.View;
public class Activity extends Context {
    public static final int RESULT_OK = -1;
    protected void onCreate(Bundle b) {}
    protected void onSaveInstanceState(Bundle out) {}
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {}
    public void setContentView(View v) {}
    public void startActivityForResult(Intent i, int code) {}
}