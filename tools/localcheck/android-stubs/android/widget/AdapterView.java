package android.widget;
import android.view.View;
public class AdapterView<T> extends android.view.ViewGroup {
    public AdapterView(android.content.Context c) { super(c); }
    public interface OnItemClickListener { void onItemClick(AdapterView<?> parent, View view, int position, long id); }
    public void setOnItemClickListener(OnItemClickListener l) {}
}