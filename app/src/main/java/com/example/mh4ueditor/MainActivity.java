package com.example.mh4ueditor;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.example.mh4ueditor.core.EquipDraft;
import com.example.mh4ueditor.core.Equipment;
import com.example.mh4ueditor.core.GuildQuests;
import com.example.mh4ueditor.core.Issue;
import com.example.mh4ueditor.core.Items;
import com.example.mh4ueditor.core.NameTables;
import com.example.mh4ueditor.core.Palicos;
import com.example.mh4ueditor.core.Profile;
import com.example.mh4ueditor.core.SaveLayout;
import com.example.mh4ueditor.core.SaveValidator;
import com.example.mh4ueditor.core.ValidationException;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Editor save MH4U (3DS). Seluruh perubahan dilakukan pada salinan di memori melalui paket core (yang memvalidasi
 * dan menulis byte secara tepat); file asal tidak pernah ditimpa. Ekspor memvalidasi, mengenkripsi, membaca ulang
 * hasil enkripsi, lalu menulis ke file BARU dan membandingkan hasil tulisannya.
 */
public class MainActivity extends Activity {
    private static final int REQ_OPEN = 10;
    private static final int REQ_EXPORT = 11;
    private static final int MAX_ROWS = 250;
    private static final String KEY_PLAIN = "plain";
    private static final String KEY_ORIGINAL = "original";
    private static final String KEY_SAVEKEY = "savekey";
    private static final String KEY_SOURCE = "source";

    private Mh4uSave save;
    private byte[] plain;
    private byte[] original;
    private NameTables names;
    private String sourceName = "user1";
    private byte[] pendingExport;

    private TextView statusView;
    private TextView profileView;
    private Button exportButton;
    private final Button[] tabButtons = new Button[4];
    private final LinearLayout[] panes = new LinearLayout[4];
    private LinearLayout itemList;
    private LinearLayout equipList;
    private LinearLayout palicoList;
    private LinearLayout questList;
    private EditText itemSearch;
    private EditText equipSearch;
    private Button equipTypeButton;
    private int equipTypeFilter = 0; // 0 = semua jenis, 1..20 = tipe equipment

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            names = NameTables.load(new NameTables.LineSource() {
                @Override public List<String> readLines(String path) throws IOException {
                    List<String> lines = new ArrayList<String>();
                    BufferedReader reader = new BufferedReader(new InputStreamReader(getAssets().open(path), "UTF-8"));
                    try {
                        String line;
                        while ((line = reader.readLine()) != null) lines.add(line);
                    } finally {
                        reader.close();
                    }
                    return lines;
                }
            });
        } catch (IOException e) {
            TextView error = Ui.text(this, "Tabel nama gagal dimuat dari aset aplikasi:\n" + e.getMessage(), 15, Ui.WARN);
            error.setPadding(Ui.dp(this, 20), Ui.dp(this, 40), Ui.dp(this, 20), Ui.dp(this, 20));
            setContentView(error);
            return;
        }
        buildUi();
        if (savedInstanceState != null) restoreSession(savedInstanceState);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (save != null && plain != null && original != null) {
            out.putByteArray(KEY_PLAIN, plain);
            out.putByteArray(KEY_ORIGINAL, original);
            out.putInt(KEY_SAVEKEY, save.getSaveKey());
            out.putString(KEY_SOURCE, sourceName);
        }
    }

    private void restoreSession(Bundle b) {
        byte[] p = b.getByteArray(KEY_PLAIN);
        byte[] o = b.getByteArray(KEY_ORIGINAL);
        if (p == null || o == null) return;
        try {
            save = Mh4uSave.fromPlain(p, b.getInt(KEY_SAVEKEY));
            plain = save.buffer();
            original = o;
            sourceName = b.getString(KEY_SOURCE, "user1");
            afterLoad("Sesi edit dipulihkan.");
        } catch (RuntimeException e) {
            save = null;
            plain = null;
            original = null;
        }
    }

    // ------------------------------------------------------------------ kerangka UI

    private void buildUi() {
        final LinearLayout root = Ui.column(this);
        final int base = Ui.dp(this, 14);
        root.setPadding(base, base, base, base);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(base + insets.getSystemWindowInsetLeft(), base + insets.getSystemWindowInsetTop(),
                    base + insets.getSystemWindowInsetRight(), base + insets.getSystemWindowInsetBottom());
                return insets;
            }
        });

        root.addView(Ui.text(this, "MH4U Save Editor", 24, Ui.TEXT));
        root.addView(Ui.text(this, "Monster Hunter 4 Ultimate · 3DS", 13, Ui.MUTED));

        LinearLayout actions = Ui.row(this);
        actions.addView(Ui.button(this, "Buka user1", v -> confirmDiscardThen(new Runnable() {
            @Override public void run() { openSave(); }
        })), Ui.weight());
        exportButton = Ui.button(this, "Ekspor save", v -> exportSave());
        exportButton.setEnabled(false);
        actions.addView(exportButton, Ui.weight());
        root.addView(actions, Ui.fill());

        statusView = Ui.text(this, "Pilih file user1 hasil backup save MH4U. File asal tidak akan ditimpa.", 13, Ui.TEXT);
        statusView.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        root.addView(statusView, Ui.fill());
        profileView = Ui.text(this, "", 14, Ui.TEXT);
        profileView.setBackgroundColor(Ui.PANEL);
        profileView.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        root.addView(profileView, Ui.fill());

        LinearLayout tabs = Ui.row(this);
        String[] titles = {"Item", "Equipment", "Palico", "Quest"};
        for (int i = 0; i < titles.length; i++) {
            final int tab = i;
            tabButtons[i] = Ui.button(this, titles[i], v -> selectTab(tab));
            tabs.addView(tabButtons[i], Ui.weight());
        }
        root.addView(tabs, Ui.fill());

        FrameLayout content = new FrameLayout(this);
        panes[0] = buildItemPane();
        panes[1] = buildEquipPane();
        panes[2] = buildPalicoPane();
        panes[3] = buildQuestPane();
        for (LinearLayout pane : panes) {
            content.addView(pane, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(Ui.text(this, "Perubahan hanya ada di memori sampai Anda Ekspor. Selalu simpan cadangan save asli.", 11, Ui.MUTED), Ui.fill());
        setContentView(root);
        selectTab(0);
    }

    private void selectTab(int tab) {
        for (int i = 0; i < panes.length; i++) {
            panes[i].setVisibility(i == tab ? View.VISIBLE : View.GONE);
            tabButtons[i].setBackgroundColor(i == tab ? Ui.ACCENT : Ui.PANEL);
            tabButtons[i].setTextColor(i == tab ? 0xffffffff : Ui.TEXT);
        }
    }

    private LinearLayout scrollingList(LinearLayout pane, LinearLayout list) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        pane.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return pane;
    }

    private LinearLayout buildItemPane() {
        LinearLayout pane = Ui.column(this);
        LinearLayout actions = Ui.row(this);
        actions.addView(Ui.button(this, "+ Tambah item", v -> addItem()), Ui.weight());
        actions.addView(Ui.button(this, "Semua jumlah = 99", v -> confirmAll99()), Ui.weight());
        pane.addView(actions, Ui.fill());
        itemSearch = Ui.line(this, "Cari nama item, ID, atau nomor slot", "");
        itemSearch.addTextChangedListener(Ui.watcher(new Runnable() {
            @Override public void run() { renderItems(); }
        }));
        pane.addView(itemSearch, Ui.fill());
        itemList = Ui.column(this);
        return scrollingList(pane, itemList);
    }

    private LinearLayout buildEquipPane() {
        LinearLayout pane = Ui.column(this);
        LinearLayout actions = Ui.row(this);
        actions.addView(Ui.button(this, "+ Tambah equipment", v -> addEquipment()), Ui.weight());
        equipTypeButton = Ui.button(this, "Jenis: Semua", v -> pickEquipFilter());
        actions.addView(equipTypeButton, Ui.weight());
        pane.addView(actions, Ui.fill());
        equipSearch = Ui.line(this, "Cari nama equipment atau nomor slot", "");
        equipSearch.addTextChangedListener(Ui.watcher(new Runnable() {
            @Override public void run() { renderEquipment(); }
        }));
        pane.addView(equipSearch, Ui.fill());
        equipList = Ui.column(this);
        return scrollingList(pane, equipList);
    }

    private LinearLayout buildPalicoPane() {
        LinearLayout pane = Ui.column(this);
        pane.addView(Ui.text(this, "Edit nama dan EXP. Data Palico lain dipertahankan apa adanya.", 12, Ui.MUTED), Ui.fill());
        palicoList = Ui.column(this);
        return scrollingList(pane, palicoList);
    }

    private LinearLayout buildQuestPane() {
        LinearLayout pane = Ui.column(this);
        pane.addView(Ui.text(this, "Hanya quest yang sudah ada yang bisa diedit (tidak dibuat dari nol).", 12, Ui.MUTED), Ui.fill());
        questList = Ui.column(this);
        return scrollingList(pane, questList);
    }

    private void addRow(LinearLayout list, String text, View.OnClickListener click) {
        TextView row = Ui.text(this, text, 14, Ui.TEXT);
        row.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
        if (click != null) row.setOnClickListener(click);
        list.addView(row, Ui.fill());
        list.addView(Ui.divider(this));
    }

    private void addNote(LinearLayout list, String text) {
        TextView note = Ui.text(this, text, 13, Ui.MUTED);
        note.setPadding(Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14));
        list.addView(note, Ui.fill());
    }

    // ------------------------------------------------------------------ buka / ekspor

    private void confirmDiscardThen(final Runnable next) {
        if (plain != null && original != null && SaveValidator.check(original, plain, names).hasChanges()) {
            new AlertDialog.Builder(this).setTitle("Buang perubahan?")
                .setMessage("Ada perubahan yang belum diekspor. Membuka file lain akan membuangnya.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Buang & buka", (d, which) -> next.run())
                .show();
        } else {
            next.run();
        }
    }

    private void openSave() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_OPEN);
    }

    private void exportSave() {
        if (save == null || plain == null || original == null) return;
        SaveValidator.Report report = SaveValidator.check(original, plain, names);
        if (!report.canExport()) {
            StringBuilder sb = new StringBuilder("Save tidak diekspor karena ada masalah yang bisa merusaknya:\n");
            for (int i = 0; i < report.blocking.size() && i < 8; i++) sb.append("\n• ").append(report.blocking.get(i).message);
            Ui.alert(this, "Ekspor dibatalkan", sb.toString());
            return;
        }
        byte[] bytes;
        try {
            bytes = save.encryptVerified();
        } catch (RuntimeException e) {
            Ui.alert(this, "Ekspor dibatalkan", "Verifikasi enkripsi gagal, tidak ada file yang ditulis.\n" + e.getMessage());
            return;
        }
        pendingExport = bytes;
        StringBuilder msg = new StringBuilder(report.changeSummary());
        if (!report.warnings.isEmpty()) {
            msg.append("\n\nPeringatan:");
            for (int i = 0; i < report.warnings.size() && i < 5; i++) msg.append("\n• ").append(report.warnings.get(i).message);
            if (report.warnings.size() > 5) msg.append("\n… dan ").append(report.warnings.size() - 5).append(" lainnya");
        }
        if (report.preexisting > 0) msg.append("\n\n").append(report.preexisting).append(" temuan sudah ada di save asli (tidak diubah).");
        msg.append("\n\nFile asli tidak ditimpa. Beri nama hasil ekspor \"user1\" saat menaruhnya di folder save, dan simpan cadangan dulu.");
        new AlertDialog.Builder(this).setTitle("Ekspor save").setMessage(msg.toString())
            .setNegativeButton("Batal", (d, which) -> pendingExport = null)
            .setPositiveButton("Pilih lokasi…", (d, which) -> chooseExportTarget())
            .show();
    }

    private void chooseExportTarget() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        intent.putExtra(Intent.EXTRA_TITLE, sourceName + "_edited");
        startActivityForResult(intent, REQ_EXPORT);
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            if (requestCode == REQ_EXPORT) pendingExport = null;
            return;
        }
        Uri uri = data.getData();
        try {
            if (requestCode == REQ_OPEN) loadSave(uri);
            else if (requestCode == REQ_EXPORT) writeSave(uri);
        } catch (Exception e) {
            Ui.alert(this, "Gagal", e.getMessage() != null ? e.getMessage() : e.toString());
        }
    }

    private static byte[] readLimited(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int total = 0;
        int n;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > limit) throw new IOException("Ukuran file melebihi " + limit + " byte; ini bukan file user1 MH4U.");
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private void loadSave(Uri uri) throws IOException {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("Tidak bisa membaca file.");
        byte[] bytes;
        try {
            bytes = readLimited(in, SaveLayout.SAVE_SIZE);
        } finally {
            in.close();
        }
        Mh4uSave loaded = Mh4uSave.decrypt(bytes); // melempar IllegalArgumentException dengan pesan jelas bila bukan user1 yang valid
        save = loaded;
        plain = loaded.buffer();
        original = plain.clone();
        String segment = uri.getLastPathSegment();
        String shortName = segment == null ? "" : segment.substring(segment.lastIndexOf('/') + 1);
        sourceName = shortName.matches(".*[A-Za-z].*") ? shortName : "user1"; // nama dari provider bisa berupa angka
        pendingExport = null;
        int baseline = SaveValidator.validate(original, names).size();
        afterLoad(baseline == 0
            ? "Save berhasil didekripsi, checksum valid, dan struktur lolos validasi."
            : "Save berhasil didekripsi, checksum valid. " + baseline + " temuan sudah ada di save asli (tidak diubah).");
    }

    private void afterLoad(String message) {
        statusView.setText(message + " Perubahan hanya disimpan ke file baru.");
        exportButton.setEnabled(true);
        refreshAll();
    }

    private void writeSave(Uri uri) throws IOException {
        byte[] bytes = pendingExport;
        if (bytes == null) throw new IllegalStateException("Tidak ada data ekspor yang sudah diverifikasi.");
        OutputStream out = getContentResolver().openOutputStream(uri, "wt");
        if (out == null) throw new IOException("Tidak bisa menulis file tujuan.");
        try {
            out.write(bytes);
            out.flush();
        } finally {
            out.close();
        }
        pendingExport = null;
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("File tujuan tidak bisa dibaca ulang untuk verifikasi.");
        byte[] back;
        try {
            back = readLimited(in, SaveLayout.SAVE_SIZE);
        } finally {
            in.close();
        }
        if (!Arrays.equals(back, bytes)) {
            Ui.alert(this, "Verifikasi gagal", "File tujuan tidak sama dengan data yang ditulis. Jangan pakai file itu; coba ekspor ke lokasi lain.");
            return;
        }
        statusView.setText("Berhasil: file terenkripsi ditulis dan dibaca ulang dengan isi identik. Ganti namanya menjadi user1 saat menaruhnya di folder save 3DS.");
    }

    // ------------------------------------------------------------------ render

    private void refreshAll() {
        if (plain == null) return;
        Profile p = Profile.read(plain);
        profileView.setText("Hunter: " + p.name + "\nHR: " + p.hunterRank + "    HR Points: " + p.hunterRankPoints + "    Zenny: " + p.funds);
        renderItems();
        renderEquipment();
        renderPalicos();
        renderQuests();
    }

    private void onDataChanged() {
        refreshAll();
        statusView.setText("Perubahan tersimpan di memori. Gunakan Ekspor save untuk membuat file baru.");
    }

    private void renderItems() {
        itemList.removeAllViews();
        if (plain == null) return;
        String q = itemSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        int matches = 0;
        int shown = 0;
        for (int slot = 0; slot < SaveLayout.ITEM_COUNT; slot++) {
            if (Items.isEmpty(plain, slot)) continue;
            int id = Items.id(plain, slot);
            String name = names.itemName(id);
            if (!q.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(q) && !String.valueOf(id).equals(q)
                    && !String.valueOf(slot + 1).equals(q)) continue;
            matches++;
            if (shown >= MAX_ROWS) continue;
            shown++;
            final int s = slot;
            addRow(itemList, "Slot " + (slot + 1) + "  ·  " + name + "  ·  x" + Items.count(plain, slot) + "  [ID " + id + "]",
                v -> editItem(s));
        }
        if (matches == 0) addNote(itemList, q.isEmpty() ? "Belum ada item di Item Box." : "Tidak ada item yang cocok.");
        else if (matches > shown) addNote(itemList, "Menampilkan " + shown + " dari " + matches + " item; persempit pencarian.");
    }

    private void renderEquipment() {
        equipList.removeAllViews();
        equipTypeButton.setText("Jenis: " + (equipTypeFilter == 0 ? "Semua" : NameTables.typeName(equipTypeFilter)));
        if (plain == null) return;
        String q = equipSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        int matches = 0;
        int shown = 0;
        for (int i = 0; i < SaveLayout.EQUIP_COUNT; i++) {
            if (Equipment.isEmpty(plain, i)) continue;
            int type = Equipment.type(plain, i);
            if (equipTypeFilter != 0 && type != equipTypeFilter) continue;
            String name = names.equipName(type, Equipment.id(plain, i));
            if (!q.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(q) && !String.valueOf(i + 1).equals(q)) continue;
            matches++;
            if (shown >= MAX_ROWS) continue;
            shown++;
            final int index = i;
            String tags = "";
            if (Equipment.equippedSlot(plain, i) >= 0) tags += "  [dipakai]";
            if (Equipment.lockReason(plain, i, names) != null) tags += "  [terkunci]";
            addRow(equipList, "#" + (i + 1) + "  ·  " + NameTables.typeName(type) + "  ·  " + name + tags, v -> editEquipment(index));
        }
        if (matches == 0) addNote(equipList, "Tidak ada equipment yang cocok.");
        else if (matches > shown) addNote(equipList, "Menampilkan " + shown + " dari " + matches + " equipment; persempit pencarian.");
        addNote(equipList, "[terkunci] = relic/kustom atau data tak dikenal; hanya bisa dilihat. Nama armor Waist di tabel bisa meleset (kendala yang diketahui dari mh4edit).");
    }

    private void renderPalicos() {
        palicoList.removeAllViews();
        if (plain == null) return;
        int count = 0;
        for (int i = 0; i < SaveLayout.PALICO_COUNT; i++) {
            if (!Palicos.isReal(plain, i)) continue;
            count++;
            final int index = i;
            addRow(palicoList, Palicos.label(i) + "  ·  " + Palicos.name(plain, i) + "  ·  EXP " + Palicos.exp(plain, i), v -> editPalico(index));
        }
        if (count == 0) addNote(palicoList, "Tidak ada Palico yang bisa diedit di save ini.");
    }

    private void renderQuests() {
        questList.removeAllViews();
        if (plain == null) return;
        int count = 0;
        for (int i = 0; i < SaveLayout.GUILD_QUEST_COUNT; i++) {
            if (GuildQuests.isEmpty(plain, i)) continue;
            count++;
            GuildQuests.Quest q = GuildQuests.read(plain, i);
            final int index = i;
            addRow(questList, "Quest " + (i + 1) + "  ·  " + q.owner + "  ·  Lv " + q.currentLevel + "\n" + names.monsterName(q.monsterA)
                + (q.monsterB != 0 ? "  /  " + names.monsterName(q.monsterB) : ""), v -> editQuest(index));
        }
        if (count == 0) addNote(questList, "Tidak ada Guild Quest aktif di save ini. Dapatkan satu quest di game terlebih dulu; editor tidak membuat quest dari nol.");
    }

    // ------------------------------------------------------------------ dialog umum

    /** Dialog isian. Aksi dijalankan secara transaksional: bila gagal, buffer dikembalikan persis seperti semula. */
    private void showForm(String title, View body, String positiveLabel, final Runnable onSave, String neutralLabel, final Runnable onNeutral) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        AlertDialog.Builder builder = new AlertDialog.Builder(this).setTitle(title).setView(scroll)
            .setNegativeButton(onSave == null ? "Tutup" : "Batal", null);
        if (onSave != null) builder.setPositiveButton(positiveLabel, null);
        if (onNeutral != null) builder.setNeutralButton(neutralLabel, null);
        final AlertDialog dialog = builder.create();
        dialog.show();
        if (onSave != null) dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> commit(dialog, onSave));
        if (onNeutral != null) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> commit(dialog, onNeutral));
    }

    private void commit(AlertDialog dialog, Runnable action) {
        byte[] backup = plain.clone();
        try {
            action.run();
        } catch (ValidationException e) {
            System.arraycopy(backup, 0, plain, 0, backup.length);
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        } catch (RuntimeException e) {
            System.arraycopy(backup, 0, plain, 0, backup.length);
            Ui.alert(this, "Galat tak terduga", "Perubahan dibatalkan dan data dikembalikan.\n" + e);
            return;
        }
        dialog.dismiss();
        onDataChanged();
    }

    private static String labelOf(String[] table, int v) {
        return v >= 0 && v < table.length ? table[v] : "<" + v + ">";
    }

    // ------------------------------------------------------------------ item

    private void addItem() {
        if (plain == null) return;
        editItemInternal(-1);
    }

    private void editItem(int slot) {
        editItemInternal(slot);
    }

    private void editItemInternal(final int slot) {
        final boolean isNew = slot < 0;
        LinearLayout panel = Ui.form(this);
        final TextView nameView = Ui.text(this, "", 14, Ui.ACCENT);
        final EditText idInput = Ui.number(this, "ID item (1–" + (names.items.length - 1) + ")", isNew ? "" : String.valueOf(Items.id(plain, slot)));
        final EditText countInput = Ui.number(this, "Jumlah (1–99)", isNew ? "1" : String.valueOf(Items.count(plain, slot)));
        Runnable showName = new Runnable() {
            @Override public void run() {
                Integer id = Ui.parseInt(idInput);
                String name = id == null ? "" : names.itemName(id);
                if (NameTables.isPlaceholderName(name)) name = name + "  (placeholder, tidak valid)";
                nameView.setText(name);
            }
        };
        idInput.addTextChangedListener(Ui.watcher(showName));
        showName.run();
        Button pick = Ui.button(this, "Pilih dari daftar nama…", v -> {
            final List<String> labels = new ArrayList<String>();
            final List<Integer> ids = new ArrayList<Integer>();
            for (int id = 1; id < names.items.length; id++) {
                if (NameTables.isPlaceholderName(names.items[id])) continue; // ID tak terpakai di game
                labels.add(id + "  " + names.items[id]);
                ids.add(id);
            }
            Picker.show(this, "Pilih item", labels, index -> idInput.setText(String.valueOf(ids.get(index))));
        });
        panel.addView(nameView, Ui.fill());
        panel.addView(idInput, Ui.fill());
        panel.addView(pick, Ui.fill());
        panel.addView(countInput, Ui.fill());
        if (isNew) panel.addView(Ui.text(this, "Jika ID sudah ada di box, jumlahnya diganti (tanpa slot ganda); jika belum, dipakai slot kosong pertama.", 12, Ui.MUTED), Ui.fill());

        Runnable onSave = new Runnable() {
            @Override public void run() {
                Integer id = Ui.parseInt(idInput);
                Integer count = Ui.parseInt(countInput);
                if (id == null || count == null) throw new ValidationException("Isi ID dan jumlah dengan angka.");
                if (isNew) Items.add(plain, id, count, names);
                else Items.set(plain, slot, id, count, names);
            }
        };
        Runnable onDelete = isNew ? null : new Runnable() {
            @Override public void run() { Items.clear(plain, slot); }
        };
        showForm(isNew ? "Tambah item" : "Edit item · slot " + (slot + 1), panel, "Simpan", onSave, "Kosongkan", onDelete);
    }

    private void confirmAll99() {
        if (plain == null) return;
        new AlertDialog.Builder(this).setTitle("Semua jumlah = 99?")
            .setMessage("Jumlah semua item yang ada di Item Box akan diubah menjadi 99.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Ya", (d, which) -> {
                int changed = Items.setAllCounts(plain, 99);
                onDataChanged();
                Toast.makeText(this, changed + " slot diubah.", Toast.LENGTH_SHORT).show();
            }).show();
    }

    // ------------------------------------------------------------------ equipment

    private void pickEquipFilter() {
        final List<String> labels = new ArrayList<String>();
        labels.add("Semua jenis");
        for (int t = 1; t < NameTables.TYPE_COUNT; t++) labels.add(NameTables.typeName(t));
        Picker.show(this, "Filter jenis", labels, index -> {
            equipTypeFilter = index;
            renderEquipment();
        });
    }

    private void addEquipment() {
        if (plain == null) return;
        openEquipEditor(-1);
    }

    private void editEquipment(int index) {
        openEquipEditor(index);
    }

    private void openEquipEditor(final int index) {
        final boolean isNew = index < 0;
        final EquipDraft d;
        final String lock;
        if (isNew) {
            d = new EquipDraft();
            d.type = 7;
            d.id = 1;
            lock = null;
        } else {
            d = Equipment.read(plain, index);
            lock = Equipment.lockReason(plain, index, names);
        }

        LinearLayout panel = Ui.form(this);
        if (lock != null) {
            panel.addView(Ui.text(this, "Terkunci: " + lock, 13, Ui.WARN), Ui.fill());
        } else if (!isNew && Equipment.equippedSlot(plain, index) >= 0) {
            panel.addView(Ui.text(this, "Sedang dipakai (" + Equipment.equippedLabel(Equipment.equippedSlot(plain, index)) + "). Salinannya ikut disinkronkan otomatis.", 12, Ui.MUTED), Ui.fill());
        }
        final Button typeBtn = Ui.button(this, "", null);
        final Button nameBtn = Ui.button(this, "", null);
        final TextView waistNote = Ui.text(this, "Peringatan: tabel nama armor Waist diketahui meleset pada sebagian ID (catatan mh4edit). Periksa hasilnya di game.", 12, Ui.WARN);
        final TextView armorNote = Ui.text(this, "Nama armor berasal dari tabel komunitas mh4edit dan belum diverifikasi penuh. Periksa hasilnya di game.", 12, Ui.MUTED);
        final Button[] slotBtn = new Button[3];
        for (int s = 0; s < 3; s++) slotBtn[s] = Ui.button(this, "", null);

        final LinearLayout talisman = Ui.column(this);
        final Button numSlotsBtn = Ui.button(this, "", null);
        final Button skill1Btn = Ui.button(this, "", null);
        final Button skill2Btn = Ui.button(this, "", null);
        final EditText amount1 = Ui.number(this, "Poin skill 1 (0–20)", String.valueOf(d.skill1Amount));
        final EditText amount2 = Ui.number(this, "Poin skill 2 (0–20)", String.valueOf(d.skill2Amount));
        amount1.addTextChangedListener(Ui.watcher(new Runnable() {
            @Override public void run() { Integer v = Ui.parseInt(amount1); d.skill1Amount = v == null ? -1 : v; }
        }));
        amount2.addTextChangedListener(Ui.watcher(new Runnable() {
            @Override public void run() { Integer v = Ui.parseInt(amount2); d.skill2Amount = v == null ? -1 : v; }
        }));
        talisman.addView(numSlotsBtn, Ui.fill());
        talisman.addView(skill1Btn, Ui.fill());
        talisman.addView(amount1, Ui.fill());
        talisman.addView(skill2Btn, Ui.fill());
        talisman.addView(amount2, Ui.fill());

        final Runnable bind = new Runnable() {
            @Override public void run() {
                typeBtn.setText("Jenis: " + NameTables.typeName(d.type));
                nameBtn.setText("Nama: " + names.equipName(d.type, d.id) + "  (ID " + d.id + ")");
                for (int s = 0; s < 3; s++) slotBtn[s].setText("Jewel " + (s + 1) + ": " + names.jewelName(d.slots[s]));
                waistNote.setVisibility(d.type == 3 ? View.VISIBLE : View.GONE);
                armorNote.setVisibility(Equipment.isArmorType(d.type) && d.type != 3 ? View.VISIBLE : View.GONE);
                boolean tal = Equipment.isTalismanType(d.type);
                talisman.setVisibility(tal ? View.VISIBLE : View.GONE);
                if (tal) {
                    numSlotsBtn.setText("Jumlah slot talisman: " + d.numSlots);
                    skill1Btn.setText("Skill 1: " + names.skillName(d.skill1Id));
                    skill2Btn.setText("Skill 2: " + names.skillName(d.skill2Id));
                }
            }
        };

        typeBtn.setOnClickListener(v -> {
            final List<String> labels = new ArrayList<String>();
            for (int t = 1; t < NameTables.TYPE_COUNT; t++) labels.add(NameTables.typeName(t));
            Picker.show(this, "Jenis equipment", labels, idx -> {
                if (d.type != idx + 1) {
                    d.type = idx + 1;
                    d.id = 1;
                }
                bind.run();
            });
        });
        nameBtn.setOnClickListener(v -> {
            final List<String> labels = new ArrayList<String>();
            final List<Integer> ids = new ArrayList<Integer>();
            String[] table = names.equipNames(d.type);
            for (int id = 1; id < table.length; id++) {
                if (NameTables.isPlaceholderName(table[id])) continue; // ID tak terpakai di game
                if (Equipment.isWeaponType(d.type) && NameTables.isRelicName(table[id])) continue; // relic tidak didukung
                labels.add(id + "  " + table[id]);
                ids.add(id);
            }
            Picker.show(this, "Pilih " + NameTables.typeName(d.type), labels, idx -> {
                d.id = ids.get(idx);
                bind.run();
            });
        });
        for (int s = 0; s < 3; s++) {
            final int slotIndex = s;
            slotBtn[s].setOnClickListener(v -> {
                final List<String> labels = new ArrayList<String>();
                for (int j = 0; j < names.jewels.length; j++) labels.add(j + "  " + names.jewels[j]);
                Picker.show(this, "Jewel slot " + (slotIndex + 1), labels, idx -> {
                    d.slots[slotIndex] = idx;
                    bind.run();
                });
            });
        }
        numSlotsBtn.setOnClickListener(v -> {
            final List<String> labels = new ArrayList<String>();
            for (int j = 0; j <= Equipment.MAX_TALISMAN_SLOTS; j++) labels.add(j + " slot");
            Picker.show(this, "Slot talisman", labels, idx -> {
                d.numSlots = idx;
                bind.run();
            });
        });
        skill1Btn.setOnClickListener(v -> pickSkill(d, true, bind));
        skill2Btn.setOnClickListener(v -> pickSkill(d, false, bind));
        bind.run();

        panel.addView(typeBtn, Ui.fill());
        panel.addView(nameBtn, Ui.fill());
        panel.addView(waistNote, Ui.fill());
        panel.addView(armorNote, Ui.fill());
        for (int s = 0; s < 3; s++) panel.addView(slotBtn[s], Ui.fill());
        panel.addView(talisman, Ui.fill());
        panel.addView(Ui.text(this, "Jewel tidak divalidasi terhadap jumlah slot gear (datanya tidak tersedia); pilih yang sesuai dengan gear. Senjata relic tidak dapat dibuat atau diubah.", 11, Ui.MUTED), Ui.fill());

        Runnable onSave = null;
        if (lock == null) {
            onSave = new Runnable() {
                @Override public void run() {
                    if (isNew) {
                        int slot = Equipment.add(plain, d, names);
                        Toast.makeText(MainActivity.this, "Ditambahkan di slot " + (slot + 1), Toast.LENGTH_SHORT).show();
                    } else {
                        Equipment.write(plain, index, d, names);
                    }
                }
            };
        }
        Runnable onDelete = isNew ? null : new Runnable() {
            @Override public void run() { Equipment.removeLast(plain, index); }
        };
        showForm(isNew ? "Tambah equipment" : "Equipment #" + (index + 1), panel, "Simpan", onSave, "Hapus", onDelete);
    }

    private void pickSkill(final EquipDraft d, final boolean first, final Runnable bind) {
        final List<String> labels = new ArrayList<String>();
        for (int j = 0; j < names.skills.length; j++) labels.add(j + "  " + names.skills[j]);
        Picker.show(this, first ? "Skill 1" : "Skill 2", labels, idx -> {
            if (first) d.skill1Id = idx;
            else d.skill2Id = idx;
            bind.run();
        });
    }

    // ------------------------------------------------------------------ palico

    private void editPalico(final int index) {
        LinearLayout panel = Ui.form(this);
        final EditText nameInput = Ui.line(this, "Nama (maks " + Palicos.NAME_MAX_CHARS + " karakter)", Palicos.name(plain, index));
        final EditText expInput = Ui.number(this, "EXP (0–" + Palicos.EXP_MAX_EDIT + ")", String.valueOf(Palicos.exp(plain, index)));
        panel.addView(nameInput, Ui.fill());
        panel.addView(expInput, Ui.fill());
        panel.addView(Ui.text(this, "Batas atas EXP adalah batas konservatif dari aplikasi ini, bukan aturan resmi game. Naikkan bertahap dan uji di game.", 11, Ui.MUTED), Ui.fill());
        Runnable onSave = new Runnable() {
            @Override public void run() {
                Long exp = Ui.parseLong(expInput);
                if (exp == null) throw new ValidationException("EXP harus berupa angka.");
                Palicos.set(plain, index, nameInput.getText().toString(), exp);
            }
        };
        showForm("Palico · " + Palicos.label(index), panel, "Simpan", onSave, null, null);
    }

    // ------------------------------------------------------------------ guild quest

    private void editQuest(final int index) {
        final GuildQuests.Quest q = GuildQuests.read(plain, index);
        LinearLayout panel = Ui.form(this);
        panel.addView(Ui.text(this, "ID quest: 0x" + Long.toHexString(q.id) + " (tidak bisa diubah)", 12, Ui.MUTED), Ui.fill());
        final EditText owner = Ui.line(this, "Pemilik (maks " + GuildQuests.OWNER_MAX_CHARS + " karakter)", q.owner);
        owner.addTextChangedListener(Ui.watcher(new Runnable() {
            @Override public void run() { q.owner = owner.getText().toString(); }
        }));
        final EditText initial = Ui.number(this, "Level awal (0–" + GuildQuests.LEVEL_MAX + ")", String.valueOf(q.initialLevel));
        final EditText current = Ui.number(this, "Level kini (0–" + GuildQuests.LEVEL_MAX + ")", String.valueOf(q.currentLevel));
        initial.addTextChangedListener(Ui.watcher(new Runnable() {
            @Override public void run() { Integer v = Ui.parseInt(initial); q.initialLevel = v == null ? -1 : v; }
        }));
        current.addTextChangedListener(Ui.watcher(new Runnable() {
            @Override public void run() { Integer v = Ui.parseInt(current); q.currentLevel = v == null ? -1 : v; }
        }));
        final Button weaponBtn = Ui.button(this, "", null);
        final Button seriesBtn = Ui.button(this, "", null);
        final Button typeBtn = Ui.button(this, "", null);
        final Button monsterABtn = Ui.button(this, "", null);
        final Button monsterBBtn = Ui.button(this, "", null);
        final Runnable bind = new Runnable() {
            @Override public void run() {
                weaponBtn.setText("Bias senjata: " + labelOf(names.gqWeaponBias, q.weaponBias));
                seriesBtn.setText("Bias seri armor: " + labelOf(names.gqArmorSeriesBias, q.armorSeriesBias));
                typeBtn.setText("Bias tipe armor: " + labelOf(names.gqArmorTypeBias, q.armorTypeBias));
                monsterABtn.setText("Monster A: " + names.monsterName(q.monsterA));
                monsterBBtn.setText("Monster B: " + names.monsterName(q.monsterB));
            }
        };
        weaponBtn.setOnClickListener(v -> pickFrom("Bias senjata", names.gqWeaponBias, value -> { q.weaponBias = value; bind.run(); }));
        seriesBtn.setOnClickListener(v -> pickFrom("Bias seri armor", names.gqArmorSeriesBias, value -> { q.armorSeriesBias = value; bind.run(); }));
        typeBtn.setOnClickListener(v -> pickFrom("Bias tipe armor", names.gqArmorTypeBias, value -> { q.armorTypeBias = value; bind.run(); }));
        monsterABtn.setOnClickListener(v -> pickFrom("Monster A", names.monsters, value -> { q.monsterA = value; bind.run(); }));
        monsterBBtn.setOnClickListener(v -> pickFrom("Monster B", names.monsters, value -> { q.monsterB = value; bind.run(); }));
        bind.run();

        panel.addView(owner, Ui.fill());
        panel.addView(initial, Ui.fill());
        panel.addView(current, Ui.fill());
        panel.addView(weaponBtn, Ui.fill());
        panel.addView(seriesBtn, Ui.fill());
        panel.addView(typeBtn, Ui.fill());
        panel.addView(monsterABtn, Ui.fill());
        panel.addView(monsterBBtn, Ui.fill());
        panel.addView(Ui.text(this, "Editor Guild Quest mengikuti struktur mh4edit (yang sendiri masih WIP). Batas level 140 adalah asumsi aplikasi ini. Belum diuji terhadap data quest nyata.", 11, Ui.MUTED), Ui.fill());

        Runnable onSave = new Runnable() {
            @Override public void run() { GuildQuests.write(plain, index, q, names); }
        };
        showForm("Guild Quest " + (index + 1), panel, "Simpan", onSave, null, null);
    }

    private interface ValuePicked {
        void picked(int value);
    }

    private void pickFrom(String title, final String[] table, final ValuePicked callback) {
        final List<String> labels = new ArrayList<String>();
        for (int i = 0; i < table.length; i++) labels.add(i + "  " + table[i]);
        Picker.show(this, title, labels, index -> callback.picked(index));
    }
}
