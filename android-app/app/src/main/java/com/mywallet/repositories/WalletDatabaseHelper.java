package com.mywallet.repositories;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.mywallet.models.TransactionModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Cơ sở dữ liệu SQLite cục bộ trên Android (cache offline + đồng bộ 2 chiều với MySQL Backend).
 */
public class WalletDatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "my_wallet_local.db";
    private static final int DB_VERSION = 1;

    private static WalletDatabaseHelper instance;

    private WalletDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    public static synchronized WalletDatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new WalletDatabaseHelper(context);
        }
        return instance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS users_local (" +
                "id INTEGER PRIMARY KEY," +
                "username TEXT NOT NULL," +
                "email TEXT NOT NULL," +
                "full_name TEXT," +
                "avatar_uri TEXT," +
                "default_currency TEXT DEFAULT 'VND'," +
                "app_language TEXT DEFAULT 'vi'," +
                "voice_language TEXT DEFAULT 'vi'," +
                "onboarding_completed INTEGER DEFAULT 0" +
                ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS transactions_local (" +
                "id TEXT NOT NULL," +
                "user_id INTEGER NOT NULL," +
                "title TEXT NOT NULL," +
                "category TEXT NOT NULL," +
                "wallet TEXT NOT NULL," +
                "tx_time TEXT NOT NULL," +
                "tx_date TEXT NOT NULL," +
                "amount INTEGER NOT NULL," +
                "has_receipt_photo INTEGER DEFAULT 0," +
                "latitude REAL DEFAULT 0," +
                "longitude REAL DEFAULT 0," +
                "location_name TEXT," +
                "photo_uri TEXT," +
                "sync_status INTEGER DEFAULT 0," +
                "PRIMARY KEY (id, user_id)" +
                ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS transactions_local");
        db.execSQL("DROP TABLE IF EXISTS users_local");
        onCreate(db);
    }

    public void upsertLocalUser(long userId, String username, String email, String fullName,
                                String avatarUri, String currency, String appLang,
                                String voiceLang, boolean onboardingCompleted) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("id", userId);
        cv.put("username", username != null ? username : "");
        cv.put("email", email != null ? email : "");
        cv.put("full_name", fullName != null ? fullName : "");
        cv.put("avatar_uri", avatarUri);
        cv.put("default_currency", currency != null ? currency : "VND");
        cv.put("app_language", appLang != null ? appLang : "vi");
        cv.put("voice_language", voiceLang != null ? voiceLang : "vi");
        cv.put("onboarding_completed", onboardingCompleted ? 1 : 0);
        db.insertWithOnConflict("users_local", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public List<TransactionModel> getTransactionsForUser(long userId, TransactionStyleResolver resolver) {
        List<TransactionModel> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT id, title, category, wallet, tx_time, tx_date, amount, has_receipt_photo, latitude, longitude, location_name, photo_uri " +
                        "FROM transactions_local WHERE user_id = ? ORDER BY tx_date DESC, tx_time DESC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                String cat = c.getString(2);
                list.add(new TransactionModel(
                        c.getString(0),
                        c.getString(1),
                        cat,
                        c.getString(3),
                        c.getString(4),
                        c.getString(5),
                        c.getLong(6),
                        resolver.resolveIcon(cat),
                        resolver.resolveColor(cat),
                        c.getInt(7) == 1,
                        c.getDouble(8),
                        c.getDouble(9),
                        c.getString(10),
                        c.getString(11)
                ));
            }
        }
        return list;
    }

    public List<TransactionModel> getPendingSyncTransactions(long userId, TransactionStyleResolver resolver) {
        List<TransactionModel> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT id, title, category, wallet, tx_time, tx_date, amount, has_receipt_photo, latitude, longitude, location_name, photo_uri " +
                        "FROM transactions_local WHERE user_id = ? AND sync_status = 0",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                String cat = c.getString(2);
                list.add(new TransactionModel(
                        c.getString(0),
                        c.getString(1),
                        cat,
                        c.getString(3),
                        c.getString(4),
                        c.getString(5),
                        c.getLong(6),
                        resolver.resolveIcon(cat),
                        resolver.resolveColor(cat),
                        c.getInt(7) == 1,
                        c.getDouble(8),
                        c.getDouble(9),
                        c.getString(10),
                        c.getString(11)
                ));
            }
        }
        return list;
    }

    public void upsertTransaction(long userId, TransactionModel tx, boolean synced) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("id", tx.getId());
        cv.put("user_id", userId);
        cv.put("title", tx.getTitle());
        cv.put("category", tx.getCategory());
        cv.put("wallet", tx.getWallet());
        cv.put("tx_time", tx.getTime());
        cv.put("tx_date", tx.getDate());
        cv.put("amount", tx.getAmount());
        cv.put("has_receipt_photo", tx.isHasReceiptPhoto() ? 1 : 0);
        cv.put("latitude", tx.getLatitude());
        cv.put("longitude", tx.getLongitude());
        cv.put("location_name", tx.getLocationName());
        cv.put("photo_uri", tx.getPhotoUri());
        cv.put("sync_status", synced ? 1 : 0);
        db.insertWithOnConflict("transactions_local", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void replaceAllSyncedForUser(long userId, List<TransactionModel> serverItems) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("transactions_local", "user_id = ? AND sync_status = 1", new String[]{String.valueOf(userId)});
            for (TransactionModel tx : serverItems) {
                upsertTransaction(userId, tx, true);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void markSynced(long userId, String txId) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("sync_status", 1);
        db.update("transactions_local", cv, "id = ? AND user_id = ?", new String[]{txId, String.valueOf(userId)});
    }

    public void deleteTransaction(long userId, String txId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("transactions_local", "id = ? AND user_id = ?", new String[]{txId, String.valueOf(userId)});
    }

    public interface TransactionStyleResolver {
        int resolveIcon(String category);
        int resolveColor(String category);
    }
}
