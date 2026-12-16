package com.example.mh4ueditor;

import android.app.AlertDialog;
import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Helper pembuat tampilan (programatik, tanpa XML) dan parsing input angka. */
final class Ui {
    static final int TEXT = 0xff20242b;
    static final int MUTED = 0xff687080;
    static final int ACCENT = 0xff2d5bff;
    static final int PANEL = 0xffeef2f7;
    static final int WARN = 0xffb3261e;

    private Ui() {}

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    static Button button(Context c, String label, View.OnClickListener listener) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        if (listener != null) b.setOnClickListener(listener);
        return b;
    }

    static EditText number(Context c, String hint, String value) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setSingleLine(true);
        e.setText(value);
        return e;
    }

    static EditText line(Context c, String hint, String value) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setText(value);
        return e;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    static LinearLayout.LayoutParams fill() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(0xffe1e5eb);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return v;
    }

    /** Panel isian untuk dialog. */
    static LinearLayout form(Context c) {
        LinearLayout l = column(c);
        int pad = dp(c, 20);
        l.setPadding(pad, dp(c, 8), pad, 0);
        return l;
    }

    /** Angka bulat dari EditText, atau null bila kosong/bukan angka/terlalu besar. */
    static Integer parseInt(EditText e) {
        try {
            return Integer.valueOf(e.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    static Long parseLong(EditText e) {
        try {
            return Long.valueOf(e.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    static TextWatcher watcher(final Runnable onChange) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { onChange.run(); }

            @Override public void afterTextChanged(Editable s) { }
        };
    }

    static void alert(Context c, String title, String message) {
        new AlertDialog.Builder(c).setTitle(title).setMessage(message).setPositiveButton("OK", null).show();
    }
}
