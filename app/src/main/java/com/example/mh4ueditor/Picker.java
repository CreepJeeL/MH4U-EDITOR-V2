package com.example.mh4ueditor;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Dialog daftar pilihan dengan kotak pencarian. Mengembalikan indeks pada daftar label yang diberikan. */
final class Picker {
    interface OnPick {
        void picked(int index);
    }

    private Picker() {}

    static void show(Activity activity, String title, final List<String> labels, final OnPick callback) {
        LinearLayout panel = Ui.form(activity);
        final EditText search = new EditText(activity);
        search.setHint("Cari…");
        search.setSingleLine(true);
        panel.addView(search, Ui.fill());

        final ListView listView = new ListView(activity);
        int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.5f);
        panel.addView(listView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height));

        final List<Integer> shown = new ArrayList<Integer>();
        final ArrayAdapter<String> adapter = new ArrayAdapter<String>(activity, android.R.layout.simple_list_item_1, new ArrayList<String>());
        adapter.setNotifyOnChange(false);
        listView.setAdapter(adapter);

        final Runnable refresh = new Runnable() {
            @Override public void run() {
                String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
                List<String> visible = new ArrayList<String>();
                shown.clear();
                for (int i = 0; i < labels.size(); i++) {
                    String label = labels.get(i);
                    if (q.isEmpty() || label.toLowerCase(Locale.ROOT).contains(q)) {
                        shown.add(i);
                        visible.add(label);
                    }
                }
                adapter.clear();
                adapter.addAll(visible);
                adapter.notifyDataSetChanged();
            }
        };
        refresh.run();
        search.addTextChangedListener(Ui.watcher(refresh));

        final AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(title).setView(panel).setNegativeButton("Batal", null).create();
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                dialog.dismiss();
                callback.picked(shown.get(position));
            }
        });
        dialog.show();
    }
}
