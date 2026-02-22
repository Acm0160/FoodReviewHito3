package com.example.foodreview;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class FoodReviewDbHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "foodreview.db";
    public static final int DB_VERSION = 4; // ✅ subimos versión para forzar upgrade

    public static final String TABLE_REVIEWS = "reviews";

    public FoodReviewDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // Tabla completa “final”
        String sql = "CREATE TABLE " + TABLE_REVIEWS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id TEXT NOT NULL, " +
                "cloud_id TEXT, " +
                "sync_status INTEGER NOT NULL DEFAULT 0, " +
                "restaurant_name TEXT NOT NULL, " +
                "rating INTEGER NOT NULL, " +
                "comment TEXT NOT NULL, " +
                "cuisine_type TEXT, " +
                "address TEXT, " +
                "photo_uri TEXT, " +
                "audio_path TEXT, " +
                "lat REAL, " +
                "lng REAL, " +
                "created_at INTEGER NOT NULL, " +
                "updated_at INTEGER NOT NULL" +
                ")";
        db.execSQL(sql);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // En vez de fiarnos solo de oldVersion, garantizamos columnas por inspección.
        ensureSchema(db);
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        // ✅ Seguridad extra: si por lo que sea no entró en onUpgrade (casos raros),
        // nos aseguramos de tener el esquema correcto al abrir.
        ensureSchema(db);
    }

    private void ensureSchema(SQLiteDatabase db) {
        // Si la tabla no existe, la creamos
        if (!tableExists(db, TABLE_REVIEWS)) {
            onCreate(db);
            return;
        }

        // Aseguramos columnas que tu código usa en queries/insert/update
        ensureColumn(db, TABLE_REVIEWS, "photo_uri", "TEXT");
        ensureColumn(db, TABLE_REVIEWS, "audio_path", "TEXT");
        ensureColumn(db, TABLE_REVIEWS, "lat", "REAL");
        ensureColumn(db, TABLE_REVIEWS, "lng", "REAL");

        // Estas son las críticas que te están rompiendo:
        ensureColumn(db, TABLE_REVIEWS, "user_id", "TEXT");
        ensureColumn(db, TABLE_REVIEWS, "cloud_id", "TEXT");
        ensureColumnWithDefault(db, TABLE_REVIEWS, "sync_status", "INTEGER", "0");

        // Si user_id quedó null en filas viejas, rellena con placeholder
        try {
            db.execSQL("UPDATE " + TABLE_REVIEWS + " SET user_id = 'unknown' WHERE user_id IS NULL OR user_id = ''");
        } catch (Exception ignored) {}

        // Si sync_status quedó null, rellena
        try {
            db.execSQL("UPDATE " + TABLE_REVIEWS + " SET sync_status = 0 WHERE sync_status IS NULL");
        } catch (Exception ignored) {}
    }

    private boolean tableExists(SQLiteDatabase db, String tableName) {
        Cursor c = null;
        try {
            c = db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
                    new String[]{ tableName }
            );
            return c.moveToFirst();
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.close();
        }
    }

    private boolean columnExists(SQLiteDatabase db, String tableName, String columnName) {
        Cursor c = null;
        try {
            c = db.rawQuery("PRAGMA table_info(" + tableName + ")", null);
            int nameIdx = c.getColumnIndex("name");
            while (c.moveToNext()) {
                String name = c.getString(nameIdx);
                if (columnName.equalsIgnoreCase(name)) return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.close();
        }
    }

    private void ensureColumn(SQLiteDatabase db, String tableName, String columnName, String type) {
        if (!columnExists(db, tableName, columnName)) {
            try {
                db.execSQL("ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + type);
            } catch (Exception ignored) {}
        }
    }

    private void ensureColumnWithDefault(SQLiteDatabase db, String tableName, String columnName, String type, String defaultValue) {
        if (!columnExists(db, tableName, columnName)) {
            try {
                db.execSQL("ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + type + " NOT NULL DEFAULT " + defaultValue);
            } catch (Exception ignored) {
                // Algunos SQLite no permiten NOT NULL DEFAULT en ALTER; lo añadimos “suave” y luego actualizamos
                try {
                    db.execSQL("ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + type);
                } catch (Exception ignored2) {}
                try {
                    db.execSQL("UPDATE " + tableName + " SET " + columnName + " = " + defaultValue + " WHERE " + columnName + " IS NULL");
                } catch (Exception ignored3) {}
            }
        }
    }
}