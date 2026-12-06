
package com.nox.financialrecord;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "nox_financial.db";
    private static final int DATABASE_VERSION = 1;

    private static final String TABLE_TRANSACTIONS = "transactions";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String query = "CREATE TABLE " + TABLE_TRANSACTIONS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "type TEXT NOT NULL, " +
                "amount_paise INTEGER NOT NULL CHECK(amount_paise > 0), " +
                "description TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL" +
                ")";

        db.execSQL(query);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Future database upgrades will be handled here.
    }

    public long insertTransaction(
            String type,
            long amountPaise,
            String description,
            long createdAt
    ) {
        if (!"ADD".equals(type) && !"SPEND".equals(type)) {
            throw new IllegalArgumentException("Invalid transaction type");
        }

        if (amountPaise <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }

        if (description == null || description.trim().isEmpty()) {
            throw new IllegalArgumentException("Description is required");
        }

        if (createdAt <= 0) {
            throw new IllegalArgumentException("Invalid date");
        }

        ContentValues values = new ContentValues();
        values.put("type", type);
        values.put("amount_paise", amountPaise);
        values.put("description", description.trim());
        values.put("created_at", createdAt);

        SQLiteDatabase db = getWritableDatabase();
        return db.insertOrThrow(TABLE_TRANSACTIONS, null, values);
    }

    public long getBalancePaise() {
        SQLiteDatabase db = getReadableDatabase();

        String query =
                "SELECT COALESCE(SUM(" +
                "CASE " +
                "WHEN type = 'ADD' THEN amount_paise " +
                "WHEN type = 'SPEND' THEN -amount_paise " +
                "ELSE 0 END), 0) " +
                "FROM " + TABLE_TRANSACTIONS;

        try (Cursor cursor = db.rawQuery(query, null)) {
            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
        }

        return 0;
    }
}
