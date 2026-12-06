package com.nox.financialrecord;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "nox_financial.db";
    private static final int DATABASE_VERSION = 2;

    public static final String WALLET_CURRENT = "CURRENT";
    public static final String WALLET_MY = "MY";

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
                "created_at INTEGER NOT NULL, " +
                "wallet TEXT NOT NULL DEFAULT 'CURRENT' " +
                "CHECK(wallet IN ('CURRENT','MY'))" +
                ")";

        db.execSQL(query);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL(
                "ALTER TABLE " + TABLE_TRANSACTIONS +
                " ADD COLUMN wallet TEXT NOT NULL DEFAULT 'CURRENT' " +
                "CHECK(wallet IN ('CURRENT','MY'))"
            );
        }
    }

    public long insertTransaction(
            String type,
            long amountPaise,
            String description,
            long createdAt
    ) {
        return insertTransaction(
                type,
                amountPaise,
                description,
                createdAt,
                WALLET_CURRENT
        );
    }

    public long insertTransaction(
            String type,
            long amountPaise,
            String description,
            long createdAt,
            String wallet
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

        if (!WALLET_CURRENT.equals(wallet) && !WALLET_MY.equals(wallet)) {
            throw new IllegalArgumentException("Invalid wallet");
        }

        ContentValues values = new ContentValues();
        values.put("type", type);
        values.put("amount_paise", amountPaise);
        values.put("description", description.trim());
        values.put("created_at", createdAt);
        values.put("wallet", wallet);

        SQLiteDatabase db = getWritableDatabase();
        return db.insertOrThrow(TABLE_TRANSACTIONS, null, values);
    }

    public long getBalancePaise() {
        return getBalancePaise(WALLET_CURRENT);
    }

    public long getBalancePaise(String wallet) {
        if (!WALLET_CURRENT.equals(wallet) && !WALLET_MY.equals(wallet)) {
            throw new IllegalArgumentException("Invalid wallet");
        }

        SQLiteDatabase db = getReadableDatabase();

        String query =
                "SELECT COALESCE(SUM(" +
                "CASE " +
                "WHEN type = 'ADD' THEN amount_paise " +
                "WHEN type = 'SPEND' THEN -amount_paise " +
                "ELSE 0 END), 0) " +
                "FROM " + TABLE_TRANSACTIONS +
                " WHERE wallet = ?";

        try (Cursor cursor = db.rawQuery(query, new String[]{wallet})) {
            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
        }

        return 0;
    }
}
