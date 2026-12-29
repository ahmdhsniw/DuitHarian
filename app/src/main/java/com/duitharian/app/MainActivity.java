package com.duitharian.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private DbHelper db;
    private FrameLayout contentArea;
    private Calendar month = Calendar.getInstance();
    private NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
    private int activeTab = 0;
    private final String[] KATEGORI = {"Makanan", "Transport", "Tagihan", "Lainnya"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        db = new DbHelper(this);
        contentArea = findViewById(R.id.contentArea);

        findViewById(R.id.navSummary).setOnClickListener(v -> { activeTab = 0; renderTab(); });
        findViewById(R.id.navHistory).setOnClickListener(v -> { activeTab = 1; renderTab(); });
        findViewById(R.id.navChart).setOnClickListener(v -> { activeTab = 2; renderTab(); });
        findViewById(R.id.navWallet).setOnClickListener(v -> { activeTab = 3; renderTab(); });

        seedWalletsIfEmpty();
        renderTab();
    }

    private void seedWalletsIfEmpty() {
        SQLiteDatabase r = db.getReadableDatabase();
        Cursor c = r.rawQuery("SELECT COUNT(*) FROM wallets", null);
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        if (count == 0) {
            SQLiteDatabase w = db.getWritableDatabase();
            ContentValues cv = new ContentValues();
            cv.put("name", "Tunai"); cv.put("balance", 0); w.insert("wallets", null, cv);
            cv.clear(); cv.put("name", "Bank"); cv.put("balance", 0); w.insert("wallets", null, cv);
        }
    }

    private void renderTab() {
        contentArea.removeAllViews();
        switch (activeTab) {
            case 0: renderSummary(); break;
            case 1: renderHistory(); break;
            case 2: renderChart(); break;
            case 3: renderWallets(); break;
        }
    }

    // ===== TAB 0: RINGKASAN =====
    private void renderSummary() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16, 8, 16, 12);

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER_VERTICAL);

        ImageView prev = new ImageView(this);
        prev.setImageResource(R.drawable.ic_arrow_left);
        prev.setPadding(8, 8, 8, 8);
        prev.setOnClickListener(v -> { month.add(Calendar.MONTH, -1); renderTab(); });
        nav.addView(prev);

        TextView tvM = new TextView(this);
        tvM.setText(new SimpleDateFormat("MMMM yyyy", new Locale("id", "ID")).format(month.getTime()));
        tvM.setTextSize(15f); tvM.setTypeface(Typeface.DEFAULT_BOLD);
        tvM.setGravity(Gravity.CENTER);
        tvM.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        nav.addView(tvM);

        ImageView next = new ImageView(this);
        next.setImageResource(R.drawable.ic_arrow_right);
        next.setPadding(8, 8, 8, 8);
        next.setOnClickListener(v -> { month.add(Calendar.MONTH, 1); renderTab(); });
        nav.addView(next);
        root.addView(nav);

        Calendar start = (Calendar) month.clone();
        start.set(Calendar.DAY_OF_MONTH, 1);
        start.set(Calendar.HOUR_OF_DAY, 0); start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0); start.set(Calendar.MILLISECOND, 0);
        long ms = start.getTimeInMillis();

        Calendar end = (Calendar) month.clone();
        end.set(Calendar.DAY_OF_MONTH, end.getActualMaximum(Calendar.DAY_OF_MONTH));
        end.set(Calendar.HOUR_OF_DAY, 23); end.set(Calendar.MINUTE, 59);
        end.set(Calendar.SECOND, 59); end.set(Calendar.MILLISECOND, 999);
        long me = end.getTimeInMillis();

        SQLiteDatabase r = db.getReadableDatabase();
        long spend = querySum(r, "is_expense=1 AND created_at BETWEEN ? AND ?", ms, me);
        long income = querySum(r, "is_expense=0 AND created_at BETWEEN ? AND ?", ms, me);

        Cursor cTot = r.rawQuery("SELECT COALESCE(SUM(balance),0) FROM wallets", null);
        long totalBalance = 0;
        if (cTot.moveToFirst()) totalBalance = cTot.getLong(0);
        cTot.close();

        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.HORIZONTAL);
        cards.setPadding(0, 10, 0, 6);
        cards.addView(card("Pengeluaran", "Rp " + nf.format(spend), "#B3261E"));
        cards.addView(card("Pemasukan", "Rp " + nf.format(income), "#2E7D32"));
        cards.addView(card("Sisa", "Rp " + nf.format(totalBalance), "#1C1B1F"));
        root.addView(cards);

        Calendar today = Calendar.getInstance();
        long daysLeft = 1;
        if (today.get(Calendar.YEAR) == month.get(Calendar.YEAR)
                && today.get(Calendar.MONTH) == month.get(Calendar.MONTH)) {
            int last = today.getActualMaximum(Calendar.DAY_OF_MONTH);
            daysLeft = Math.max(1, last - today.get(Calendar.DAY_OF_MONTH) + 1);
        }
        long safe = totalBalance > 0 ? totalBalance / daysLeft : 0;

        TextView tvSafe = new TextView(this);
        tvSafe.setText("Jatah aman: Rp " + nf.format(safe) + " · " + daysLeft + " hari lagi");
        tvSafe.setTextSize(12f);
        tvSafe.setTextColor(Color.parseColor("#79747E"));
        tvSafe.setPadding(0, 0, 0, 8);
        root.addView(tvSafe);

        Button btnAdd = new Button(this);
        btnAdd.setText("+ Catat Transaksi");
        btnAdd.setAllCaps(false);
        btnAdd.setTextColor(Color.WHITE);
        btnAdd.setBackgroundColor(Color.parseColor("#6750A4"));
        btnAdd.setOnClickListener(v -> showAddDialog());
        root.addView(btnAdd);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setBackgroundColor(Color.parseColor("#EADDFF"));
        header.setPadding(4, 14, 4, 16);
        header.setMinimumHeight(96);
        header.addView(headerCell("Tgl", R.drawable.ic_calendar, 0.9f));
        header.addView(headerCell("Ket", R.drawable.ic_list, 1.6f));
        header.addView(headerCell("Kat", R.drawable.ic_tag, 1.2f));
        header.addView(headerCell("Dompet", R.drawable.ic_wallet, 1.2f));
        header.addView(headerCell("Nominal", R.drawable.ic_money, 1.6f));
        root.addView(header);

        android.view.View hLine = new android.view.View(this);
        hLine.setLayoutParams(new LinearLayout.LayoutParams(-1, 2));
        hLine.setBackgroundColor(Color.parseColor("#CAC4D0"));
        root.addView(hLine);

        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout table = new LinearLayout(this);
        table.setOrientation(LinearLayout.VERTICAL);

        Cursor c = r.rawQuery(
            "SELECT t.id, t.created_at, t.note, t.category, w.name, t.amount, t.is_expense, t.wallet_id " +
            "FROM transactions t LEFT JOIN wallets w ON w.id = t.wallet_id " +
            "WHERE t.created_at BETWEEN ? AND ? ORDER BY t.created_at DESC",
            new String[]{String.valueOf(ms), String.valueOf(me)});

        SimpleDateFormat dayFmt = new SimpleDateFormat("dd/MM", Locale.US);

        if (c.getCount() == 0) {
            TextView empty = new TextView(this);
            empty.setText("Belum ada transaksi bulan ini");
            empty.setTextSize(14f);
            empty.setTypeface(Typeface.DEFAULT_BOLD);
            empty.setTextColor(Color.parseColor("#79747E"));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, 30, 0, 30);
            table.addView(empty);
        } else {
            int rowIdx = 0;
            while (c.moveToNext()) {
                final long id = c.getLong(0);
                long ts = c.getLong(1);
                String note = c.getString(2);
                String kat = c.getString(3);
                String wal = c.getString(4); if (wal == null) wal = "-";
                long amt = c.getLong(5);
                boolean exp = c.getInt(6) == 1;
                final long walletId = c.getLong(7);

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(4, 12, 4, 12);
                row.setBackgroundColor(Color.parseColor(rowIdx % 2 == 0 ? "#FFFFFF" : "#F7F2FA"));

                row.addView(dataCell(dayFmt.format(new Date(ts)), 0.9f, Gravity.CENTER, null));
                row.addView(dataCell(note, 1.6f, Gravity.START, null));
                row.addView(dataCell(kat, 1.2f, Gravity.CENTER, null));
                row.addView(dataCell(wal, 1.2f, Gravity.CENTER, null));
                row.addView(dataCell((exp ? "-" : "+") + nf.format(amt), 1.6f, Gravity.END,
                    exp ? "#B3261E" : "#2E7D32"));

                row.setOnLongClickListener(v -> {
                    showEditDeleteDialog(id, amt, note, kat, walletId, exp);
                    return true;
                });

                table.addView(row);

                android.view.View divider = new android.view.View(this);
                divider.setLayoutParams(new LinearLayout.LayoutParams(-1, 1));
                divider.setBackgroundColor(Color.parseColor("#E7E0EC"));
                table.addView(divider);
                rowIdx++;
            }
        }
        c.close();

        sv.addView(table);
        root.addView(sv);
        contentArea.addView(root);
    }

    private LinearLayout headerCell(String text, int iconRes, float weight) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(2, 0, 2, 0);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, weight));

        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setLayoutParams(new LinearLayout.LayoutParams(35, 35));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        col.addView(iv);

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13f);
        tv.setTypeface(Typeface.DEFAULT_BOLD, Typeface.BOLD);
        tv.setTextColor(Color.parseColor("#1C1B1F"));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, 4, 0, 0);
        col.addView(tv);

        return col;
    }

    private TextView dataCell(String text, float weight, int gravity, String colorHex) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13f);
        tv.setTypeface(Typeface.DEFAULT_BOLD, Typeface.BOLD);
        tv.setGravity(gravity);
        tv.setPadding(2, 0, 2, 0);
        tv.setTextColor(Color.parseColor(colorHex != null ? colorHex : "#1C1B1F"));
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, weight));
        return tv;
    }

    private LinearLayout card(String label, String value, String color) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(10, 10, 10, 10);
        card.setBackgroundColor(Color.parseColor("#FFFFFF"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(2, 0, 2, 0);
        card.setLayoutParams(lp);

        TextView tvL = new TextView(this);
        tvL.setText(label); tvL.setTextSize(10f); tvL.setTextColor(Color.parseColor("#79747E"));
        card.addView(tvL);

        TextView tvV = new TextView(this);
        tvV.setText(value); tvV.setTextSize(13f); tvV.setTypeface(Typeface.DEFAULT_BOLD);
        tvV.setTextColor(Color.parseColor(color));
        card.addView(tvV);
        return card;
    }

    // ===== TAB 1: RIWAYAT =====
    private void renderHistory() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16, 8, 16, 12);

        TextView h = new TextView(this);
        h.setText("Semua Riwayat");
        h.setTextSize(16f); h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setTextColor(Color.parseColor("#1C1B1F"));
        h.setPadding(0, 0, 0, 8);
        root.addView(h);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setBackgroundColor(Color.parseColor("#EADDFF"));
        header.setPadding(4, 14, 4, 16);
        header.setMinimumHeight(96);
        header.addView(headerCell("Tgl", R.drawable.ic_calendar, 0.9f));
        header.addView(headerCell("Ket", R.drawable.ic_list, 1.6f));
        header.addView(headerCell("Kat", R.drawable.ic_tag, 1.2f));
        header.addView(headerCell("Dompet", R.drawable.ic_wallet, 1.2f));
        header.addView(headerCell("Nominal", R.drawable.ic_money, 1.6f));
        root.addView(header);

        android.view.View hLine = new android.view.View(this);
        hLine.setLayoutParams(new LinearLayout.LayoutParams(-1, 2));
        hLine.setBackgroundColor(Color.parseColor("#CAC4D0"));
        root.addView(hLine);

        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout table = new LinearLayout(this);
        table.setOrientation(LinearLayout.VERTICAL);

        SQLiteDatabase r = db.getReadableDatabase();
        Cursor c = r.rawQuery(
            "SELECT t.id, t.created_at, t.note, t.category, w.name, t.amount, t.is_expense, t.wallet_id " +
            "FROM transactions t LEFT JOIN wallets w ON w.id = t.wallet_id " +
            "ORDER BY t.created_at DESC LIMIT 500", null);

        SimpleDateFormat dayFmt = new SimpleDateFormat("dd/MM", Locale.US);
        int rowIdx = 0;
        while (c.moveToNext()) {
            final long id = c.getLong(0);
            long ts = c.getLong(1);
            String note = c.getString(2);
            String kat = c.getString(3);
            String wal = c.getString(4); if (wal == null) wal = "-";
            long amt = c.getLong(5);
            boolean exp = c.getInt(6) == 1;
            final long walletId = c.getLong(7);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(4, 12, 4, 12);
            row.setBackgroundColor(Color.parseColor(rowIdx % 2 == 0 ? "#FFFFFF" : "#F7F2FA"));

            row.addView(dataCell(dayFmt.format(new Date(ts)), 0.9f, Gravity.CENTER, null));
            row.addView(dataCell(note, 1.6f, Gravity.START, null));
            row.addView(dataCell(kat, 1.2f, Gravity.CENTER, null));
            row.addView(dataCell(wal, 1.2f, Gravity.CENTER, null));
            row.addView(dataCell((exp ? "-" : "+") + nf.format(amt), 1.6f, Gravity.END,
                exp ? "#B3261E" : "#2E7D32"));

            row.setOnLongClickListener(v -> {
                showEditDeleteDialog(id, amt, note, kat, walletId, exp);
                return true;
            });

            table.addView(row);

            android.view.View divider = new android.view.View(this);
            divider.setLayoutParams(new LinearLayout.LayoutParams(-1, 1));
            divider.setBackgroundColor(Color.parseColor("#E7E0EC"));
            table.addView(divider);
            rowIdx++;
        }
        c.close();

        sv.addView(table);
        root.addView(sv);
        contentArea.addView(root);
    }

    // ===== EDIT / HAPUS =====
    private void showEditDeleteDialog(long id, long amount, String note, String kategori,
                                      long walletId, boolean isExpense) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 20);

        TextView tvInfo = new TextView(this);
        tvInfo.setText(note + " · " + kategori + " · Rp " + nf.format(amount));
        tvInfo.setTextSize(13f);
        tvInfo.setTypeface(Typeface.DEFAULT_BOLD);
        tvInfo.setTextColor(Color.parseColor("#79747E"));
        tvInfo.setPadding(0, 0, 0, 12);
        box.addView(tvInfo);

        Button btnEdit = new Button(this);
        btnEdit.setText("Edit Transaksi");
        btnEdit.setAllCaps(false);
        btnEdit.setTextColor(Color.parseColor("#1C1B1F"));
        btnEdit.setBackgroundColor(Color.parseColor("#EADDFF"));
        btnEdit.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_edit, 0, 0, 0);
        btnEdit.setCompoundDrawablePadding(8);
        btnEdit.setOnClickListener(v -> showEditDialog(id, amount, note, kategori, walletId, isExpense));
        box.addView(btnEdit);

        Button btnDelete = new Button(this);
        btnDelete.setText("Hapus Transaksi");
        btnDelete.setAllCaps(false);
        btnDelete.setTextColor(Color.parseColor("#B3261E"));
        btnDelete.setBackgroundColor(Color.parseColor("#FFDAD6"));
        btnDelete.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_delete, 0, 0, 0);
        btnDelete.setCompoundDrawablePadding(8);
        btnDelete.setOnClickListener(v -> confirmDelete(id, amount, walletId, isExpense));
        box.addView(btnDelete);

        new AlertDialog.Builder(this)
            .setTitle("Aksi Transaksi")
            .setView(box)
            .setNegativeButton("Batal", null)
            .show();
    }

    private void confirmDelete(long id, long amount, long walletId, boolean isExpense) {
        new AlertDialog.Builder(this)
            .setTitle("Hapus Transaksi?")
            .setMessage("Transaksi ini akan dihapus permanen dan saldo dompet dikembalikan.")
            .setPositiveButton("Hapus", (d, w) -> {
                SQLiteDatabase wr = db.getWritableDatabase();
                wr.beginTransaction();
                try {
                    long delta = isExpense ? amount : -amount;
                    wr.execSQL("UPDATE wallets SET balance = balance + ? WHERE id = ?",
                        new Object[]{delta, walletId});
                    wr.delete("transactions", "id=?", new String[]{String.valueOf(id)});
                    wr.setTransactionSuccessful();
                } finally { wr.endTransaction(); }
                Toast.makeText(this, "Transaksi dihapus", Toast.LENGTH_SHORT).show();
                renderTab();
            })
            .setNegativeButton("Batal", null)
            .show();
    }

    private void showEditDialog(long id, long oldAmount, String oldNote, String oldKat,
                                long oldWalletId, boolean oldIsExpense) {
        SQLiteDatabase r = db.getReadableDatabase();
        List<String> walletNames = new ArrayList<>();
        List<Long> walletIds = new ArrayList<>();
        Cursor cw = r.rawQuery("SELECT id, name FROM wallets ORDER BY id", null);
        while (cw.moveToNext()) { walletIds.add(cw.getLong(0)); walletNames.add(cw.getString(1)); }
        cw.close();
        if (walletNames.isEmpty()) { seedWalletsIfEmpty(); renderTab(); return; }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 20);

        EditText etAmount = new EditText(this);
        etAmount.setHint("Nominal");
        etAmount.setInputType(InputType.TYPE_CLASS_NUMBER);
        etAmount.setText(String.valueOf(oldAmount));
        box.addView(etAmount);

        EditText etNote = new EditText(this);
        etNote.setHint("Catatan");
        etNote.setText(oldNote);
        box.addView(etNote);

        Spinner spKat = new Spinner(this);
        spKat.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, KATEGORI));
        for (int i = 0; i < KATEGORI.length; i++) {
            if (KATEGORI[i].equals(oldKat)) { spKat.setSelection(i); break; }
        }
        box.addView(spKat);

        Spinner spWal = new Spinner(this);
        spWal.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, walletNames));
        for (int i = 0; i < walletIds.size(); i++) {
            if (walletIds.get(i) == oldWalletId) { spWal.setSelection(i); break; }
        }
        box.addView(spWal);

        final boolean[] isExpense = {oldIsExpense};
        Button btnToggle = new Button(this);
        btnToggle.setText("Jenis: " + (oldIsExpense ? "Pengeluaran" : "Pemasukan") + " (tap untuk ganti)");
        btnToggle.setOnClickListener(v -> {
            isExpense[0] = !isExpense[0];
            btnToggle.setText("Jenis: " + (isExpense[0] ? "Pengeluaran" : "Pemasukan") + " (tap untuk ganti)");
        });
        box.addView(btnToggle);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        new AlertDialog.Builder(this)
            .setTitle("Edit Transaksi")
            .setView(sv)
            .setPositiveButton("Simpan", (d, w) -> {
                String amtStr = etAmount.getText().toString().trim();
                if (amtStr.isEmpty()) return;
                long newAmount;
                try { newAmount = Long.parseLong(amtStr); } catch (Exception e) { return; }
                String newNote = etNote.getText().toString().trim();
                if (newNote.isEmpty()) newNote = isExpense[0] ? "Pengeluaran" : "Pemasukan";
                int katIdx = spKat.getSelectedItemPosition();
                long newWalletId = walletIds.get(spWal.getSelectedItemPosition());
                boolean newExp = isExpense[0];

                SQLiteDatabase wr = db.getWritableDatabase();
                wr.beginTransaction();
                try {
                    long revertDelta = oldIsExpense ? oldAmount : -oldAmount;
                    wr.execSQL("UPDATE wallets SET balance = balance + ? WHERE id = ?",
                        new Object[]{revertDelta, oldWalletId});

                    long applyDelta = newExp ? -newAmount : newAmount;
                    wr.execSQL("UPDATE wallets SET balance = balance + ? WHERE id = ?",
                        new Object[]{applyDelta, newWalletId});

                    ContentValues cv = new ContentValues();
                    cv.put("amount", newAmount);
                    cv.put("note", newNote);
                    cv.put("category", KATEGORI[katIdx]);
                    cv.put("is_expense", newExp ? 1 : 0);
                    cv.put("wallet_id", newWalletId);
                    wr.update("transactions", cv, "id=?", new String[]{String.valueOf(id)});
                    wr.setTransactionSuccessful();
                } finally { wr.endTransaction(); }

                Toast.makeText(this, "Transaksi diperbarui", Toast.LENGTH_SHORT).show();
                renderTab();
            })
            .setNegativeButton("Batal", null)
            .show();
    }

    // ===== TAB 2: GRAFIK (diturunkan biar pas di tengah-bawah) =====
    private void renderChart() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16, 8, 16, 16);

        TextView h = new TextView(this);
        h.setText("7 Hari Terakhir");
        h.setTextSize(18f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setTextColor(Color.parseColor("#1C1B1F"));
        root.addView(h);

        // spacer fleksibel biar grafik turun ke bawah, bukan nempel atas
        android.view.View spacerTop = new android.view.View(this);
        spacerTop.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(spacerTop);

        float[] outs = new float[7];
        float[] ins = new float[7];
        String[] lbls = new String[7];
        float sumOut = 0f, sumIn = 0f;

        SimpleDateFormat dayFmt = new SimpleDateFormat("EEE", new Locale("id", "ID"));
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, -6);

        SQLiteDatabase r = db.getReadableDatabase();
        for (int i = 0; i < 7; i++) {
            Calendar ds = (Calendar) cal.clone();
            ds.set(Calendar.HOUR_OF_DAY, 0); ds.set(Calendar.MINUTE, 0);
            ds.set(Calendar.SECOND, 0); ds.set(Calendar.MILLISECOND, 0);
            Calendar de = (Calendar) cal.clone();
            de.set(Calendar.HOUR_OF_DAY, 23); de.set(Calendar.MINUTE, 59);
            de.set(Calendar.SECOND, 59); de.set(Calendar.MILLISECOND, 999);

            outs[i] = querySum(r, "is_expense=1 AND created_at BETWEEN ? AND ?", ds.getTimeInMillis(), de.getTimeInMillis());
            ins[i] = querySum(r, "is_expense=0 AND created_at BETWEEN ? AND ?", ds.getTimeInMillis(), de.getTimeInMillis());
            sumOut += outs[i];
            sumIn += ins[i];
            lbls[i] = dayFmt.format(cal.getTime());
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }

        // ringkasan total 7 hari pas di atas grafik
        TextView total7 = new TextView(this);
        total7.setText("Total 7 hari — Keluar: Rp " + nf.format((long) sumOut)
            + "   |   Masuk: Rp " + nf.format((long) sumIn));
        total7.setTextSize(13f);
        total7.setTypeface(Typeface.DEFAULT_BOLD);
        total7.setTextColor(Color.parseColor("#1C1B1F"));
        total7.setGravity(Gravity.CENTER);
        total7.setPadding(0, 0, 0, 16);
        root.addView(total7);

        BarChartView chart = new BarChartView(this);
        chart.setLayoutParams(new LinearLayout.LayoutParams(-1, 380));
        chart.setData(outs, ins, lbls);
        root.addView(chart);

        TextView legend = new TextView(this);
        legend.setText("■ Pengeluaran (ungu)   ■ Pemasukan (hijau)");
        legend.setTextSize(13f);
        legend.setTypeface(Typeface.DEFAULT_BOLD);
        legend.setTextColor(Color.parseColor("#79747E"));
        legend.setGravity(Gravity.CENTER);
        legend.setPadding(0, 16, 0, 0);
        root.addView(legend);

        android.view.View spacerBottom = new android.view.View(this);
        spacerBottom.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 0.6f));
        root.addView(spacerBottom);

        contentArea.addView(root);
    }

    // ===== TAB 3: DOMPET =====
    private void renderWallets() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16, 8, 16, 16);

        TextView h = new TextView(this);
        h.setText("Dompet");
        h.setTextSize(16f); h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setTextColor(Color.parseColor("#1C1B1F"));
        h.setPadding(0, 0, 0, 12);
        root.addView(h);

        SQLiteDatabase r = db.getReadableDatabase();
        Cursor c = r.rawQuery("SELECT id, name, balance FROM wallets ORDER BY id", null);
        while (c.moveToNext()) {
            final long id = c.getLong(0);
            String name = c.getString(1);
            long bal = c.getLong(2);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, 12, 0, 12);

            ImageView ic = new ImageView(this);
            ic.setImageResource(R.drawable.ic_wallet);
            ic.setLayoutParams(new LinearLayout.LayoutParams(28, 28));
            row.addView(ic);

            TextView tv = new TextView(this);
            tv.setText(name + " — Rp " + nf.format(bal));
            tv.setTextSize(14f); tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setTextColor(Color.parseColor("#1C1B1F"));
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            tv.setPadding(12, 0, 0, 0);
            row.addView(tv);

            Button btnDel = new Button(this);
            btnDel.setText("Hapus");
            btnDel.setTextSize(10f);
            btnDel.setOnClickListener(v -> {
                SQLiteDatabase w = db.getWritableDatabase();
                w.delete("wallets", "id=?", new String[]{String.valueOf(id)});
                renderTab();
            });
            row.addView(btnDel);
            root.addView(row);
        }
        c.close();

        Button btnNew = new Button(this);
        btnNew.setText("+ Dompet Baru");
        btnNew.setAllCaps(false);
        btnNew.setTextColor(Color.WHITE);
        btnNew.setBackgroundColor(Color.parseColor("#6750A4"));
        btnNew.setOnClickListener(v -> showNewWalletDialog());
        btnNew.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        root.addView(btnNew);

        Button btnTransfer = new Button(this);
        btnTransfer.setText("Transfer Antar Dompet");
        btnTransfer.setAllCaps(false);
        btnTransfer.setTextColor(Color.parseColor("#1C1B1F"));
        btnTransfer.setBackgroundColor(Color.parseColor("#EADDFF"));
        btnTransfer.setOnClickListener(v -> showTransferDialog());
        btnTransfer.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        root.addView(btnTransfer);

        TextView hData = new TextView(this);
        hData.setText("Data");
        hData.setTextSize(14f); hData.setTypeface(Typeface.DEFAULT_BOLD);
        hData.setTextColor(Color.parseColor("#1C1B1F"));
        hData.setPadding(0, 20, 0, 8);
        root.addView(hData);

        LinearLayout dataRow = new LinearLayout(this);
        dataRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnShare = new Button(this);
        btnShare.setText("Bagikan CSV");
        btnShare.setAllCaps(false);
        btnShare.setTextColor(Color.parseColor("#1C1B1F"));
        btnShare.setBackgroundColor(Color.parseColor("#EADDFF"));
        btnShare.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_share, 0, 0, 0);
        btnShare.setCompoundDrawablePadding(8);
        btnShare.setOnClickListener(v -> shareCsv());
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, -2, 1f);
        lp1.setMargins(0, 0, 4, 0);
        btnShare.setLayoutParams(lp1);
        dataRow.addView(btnShare);

        Button btnExport = new Button(this);
        btnExport.setText("Export CSV");
        btnExport.setAllCaps(false);
        btnExport.setTextColor(Color.parseColor("#1C1B1F"));
        btnExport.setBackgroundColor(Color.parseColor("#EADDFF"));
        btnExport.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_export, 0, 0, 0);
        btnExport.setCompoundDrawablePadding(8);
        btnExport.setOnClickListener(v -> exportCsv());
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, -2, 1f);
        lp2.setMargins(4, 0, 0, 0);
        btnExport.setLayoutParams(lp2);
        dataRow.addView(btnExport);

        root.addView(dataRow);
        contentArea.addView(root);
    }

    // ===== DIALOG TAMBAH =====
    private void showAddDialog() {
        SQLiteDatabase r = db.getReadableDatabase();
        List<String> walletNames = new ArrayList<>();
        List<Long> walletIds = new ArrayList<>();
        Cursor cw = r.rawQuery("SELECT id, name FROM wallets ORDER BY id", null);
        while (cw.moveToNext()) { walletIds.add(cw.getLong(0)); walletNames.add(cw.getString(1)); }
        cw.close();
        if (walletNames.isEmpty()) { seedWalletsIfEmpty(); renderTab(); return; }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 20);

        EditText etAmount = new EditText(this);
        etAmount.setHint("Nominal (contoh: 25000)");
        etAmount.setInputType(InputType.TYPE_CLASS_NUMBER);
        box.addView(etAmount);

        EditText etNote = new EditText(this);
        etNote.setHint("Catatan");
        box.addView(etNote);

        Spinner spKat = new Spinner(this);
        spKat.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, KATEGORI));
        box.addView(spKat);

        Spinner spWal = new Spinner(this);
        spWal.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, walletNames));
        box.addView(spWal);

        final boolean[] isExpense = {true};
        Button btnToggle = new Button(this);
        btnToggle.setText("Jenis: Pengeluaran (tap untuk ganti)");
        btnToggle.setOnClickListener(v -> {
            isExpense[0] = !isExpense[0];
            btnToggle.setText("Jenis: " + (isExpense[0] ? "Pengeluaran" : "Pemasukan") + " (tap untuk ganti)");
        });
        box.addView(btnToggle);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        new AlertDialog.Builder(this)
            .setTitle("Catat Transaksi")
            .setView(sv)
            .setPositiveButton("Simpan", (d, w) -> {
                String amtStr = etAmount.getText().toString().trim();
                if (amtStr.isEmpty()) return;
                long amount;
                try { amount = Long.parseLong(amtStr); } catch (Exception e) { return; }
                String note = etNote.getText().toString().trim();
                if (note.isEmpty()) note = isExpense[0] ? "Pengeluaran" : "Pemasukan";
                int katIdx = spKat.getSelectedItemPosition();
                long walletId = walletIds.get(spWal.getSelectedItemPosition());

                SQLiteDatabase wr = db.getWritableDatabase();
                ContentValues cv = new ContentValues();
                cv.put("amount", amount);
                cv.put("note", note);
                cv.put("category", KATEGORI[katIdx]);
                cv.put("is_expense", isExpense[0] ? 1 : 0);
                cv.put("wallet_id", walletId);
                cv.put("created_at", System.currentTimeMillis());
                wr.insert("transactions", null, cv);

                long delta = isExpense[0] ? -amount : amount;
                wr.execSQL("UPDATE wallets SET balance = balance + ? WHERE id = ?",
                    new Object[]{delta, walletId});
                renderTab();
            })
            .setNegativeButton("Batal", null)
            .show();
    }

    private void showNewWalletDialog() {
        EditText et = new EditText(this);
        et.setHint("Nama dompet (contoh: GoPay)");
        new AlertDialog.Builder(this)
            .setTitle("Dompet Baru")
            .setView(et)
            .setPositiveButton("Simpan", (d, w) -> {
                String name = et.getText().toString().trim();
                if (name.isEmpty()) return;
                ContentValues cv = new ContentValues();
                cv.put("name", name); cv.put("balance", 0);
                db.getWritableDatabase().insert("wallets", null, cv);
                renderTab();
            })
            .setNegativeButton("Batal", null)
            .show();
    }

    private void showTransferDialog() {
        SQLiteDatabase r = db.getReadableDatabase();
        List<String> names = new ArrayList<>();
        List<Long> ids = new ArrayList<>();
        Cursor c = r.rawQuery("SELECT id, name FROM wallets ORDER BY id", null);
        while (c.moveToNext()) { ids.add(c.getLong(0)); names.add(c.getString(1)); }
        c.close();
        if (names.size() < 2) { Toast.makeText(this,"Minimal 2 dompet",Toast.LENGTH_SHORT).show(); return; }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 20);

        Spinner spFrom = new Spinner(this);
        spFrom.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        box.addView(spFrom);

        Spinner spTo = new Spinner(this);
        spTo.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        box.addView(spTo);

        EditText etAmount = new EditText(this);
        etAmount.setHint("Nominal");
        etAmount.setInputType(InputType.TYPE_CLASS_NUMBER);
        box.addView(etAmount);

        new AlertDialog.Builder(this)
            .setTitle("Transfer Dompet")
            .setView(box)
            .setPositiveButton("Transfer", (d, w) -> {
                int from = spFrom.getSelectedItemPosition();
                int to = spTo.getSelectedItemPosition();
                if (from == to) return;
                String amt = etAmount.getText().toString().trim();
                if (amt.isEmpty()) return;
                long amount;
                try { amount = Long.parseLong(amt); } catch (Exception e) { return; }
                long fromId = ids.get(from), toId = ids.get(to);
                SQLiteDatabase wr = db.getWritableDatabase();
                wr.beginTransaction();
                try {
                    wr.execSQL("UPDATE wallets SET balance = balance - ? WHERE id = ?", new Object[]{amount, fromId});
                    wr.execSQL("UPDATE wallets SET balance = balance + ? WHERE id = ?", new Object[]{amount, toId});
                    ContentValues cv = new ContentValues();
                    cv.put("amount", amount);
                    cv.put("note", "Transfer " + names.get(from) + " → " + names.get(to));
                    cv.put("category", "Transfer");
                    cv.put("is_expense", 1);
                    cv.put("wallet_id", fromId);
                    cv.put("created_at", System.currentTimeMillis());
                    wr.insert("transactions", null, cv);
                    wr.setTransactionSuccessful();
                } finally { wr.endTransaction(); }
                renderTab();
            })
            .setNegativeButton("Batal", null)
            .show();
    }

    // ===== CSV =====
    private void exportCsv() {
        try {
            exportCsvFile();
            Toast.makeText(this, "CSV tersimpan di /Android/data/com.duitharian.app/files/duit_harian.csv", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Gagal: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void shareCsv() {
        try {
            exportCsvFile();
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/csv");
            i.putExtra(Intent.EXTRA_STREAM, CsvProvider.uriFor());
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Bagikan CSV via"));
        } catch (Exception e) {
            Toast.makeText(this, "Share gagal: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void exportCsvFile() throws Exception {
        SQLiteDatabase r = db.getReadableDatabase();
        Cursor c = r.rawQuery("SELECT t.created_at, t.amount, t.is_expense, t.category, t.note, w.name " +
            "FROM transactions t LEFT JOIN wallets w ON w.id = t.wallet_id ORDER BY t.created_at DESC", null);
        StringBuilder sb = new StringBuilder("tanggal,nominal,jenis,kategori,catatan,dompet\n");
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        while (c.moveToNext()) {
            sb.append(fmt.format(new Date(c.getLong(0)))).append(',');
            sb.append(c.getLong(1)).append(',');
            sb.append(c.getInt(2) == 1 ? "keluar" : "masuk").append(',');
            sb.append("\"").append(c.getString(3)).append("\",");
            sb.append("\"").append(c.getString(4).replace("\"","\"\"")).append("\",");
            sb.append("\"").append(c.getString(5) == null ? "-" : c.getString(5)).append("\"\n");
        }
        c.close();
        File out = new File(getExternalFilesDir(null), CsvProvider.FILE_NAME);
        FileOutputStream fos = new FileOutputStream(out);
        fos.write(sb.toString().getBytes("UTF-8"));
        fos.close();
    }

    private long querySum(SQLiteDatabase r, String where, long arg1, long arg2) {
        Cursor c = r.rawQuery("SELECT COALESCE(SUM(amount),0) FROM transactions WHERE " + where,
            new String[]{String.valueOf(arg1), String.valueOf(arg2)});
        long v = 0;
        if (c.moveToFirst()) v = c.getLong(0);
        c.close();
        return v;
    }

    static class DbHelper extends SQLiteOpenHelper {
        DbHelper(Context ctx) { super(ctx, "duit.db", null, 2); }

        @Override
        public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE wallets (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT NOT NULL," +
                "balance INTEGER NOT NULL DEFAULT 0)");
            db.execSQL("CREATE TABLE transactions (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "amount INTEGER NOT NULL," +
                "note TEXT," +
                "category TEXT," +
                "is_expense INTEGER NOT NULL," +
                "wallet_id INTEGER," +
                "created_at INTEGER NOT NULL)");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
            if (oldV < 2) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN category TEXT");
                db.execSQL("ALTER TABLE transactions ADD COLUMN wallet_id INTEGER");
            }
        }
    }
}
