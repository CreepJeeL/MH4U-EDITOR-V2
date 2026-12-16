package android.widget;
import android.content.Context; import java.util.*;
public class ArrayAdapter<T> implements ListAdapter {
    public ArrayAdapter(Context c, int res, List<T> items) {}
    public void clear() {}
    public void addAll(Collection<? extends T> items) {}
    public void setNotifyOnChange(boolean b) {}
    public void notifyDataSetChanged() {}
}