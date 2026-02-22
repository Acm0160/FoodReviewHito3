package com.example.foodreview;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

public class ReviewDao {

    private final FoodReviewDbHelper helper;

    public ReviewDao(Context context) {
        this.helper = new FoodReviewDbHelper(context);
    }

    public long insert(Review r) {
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues cv = toContentValues(r, true);
        return db.insert(FoodReviewDbHelper.TABLE_REVIEWS, null, cv);
    }

    public int update(Review r) {
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues cv = toContentValues(r, false);
        return db.update(
                FoodReviewDbHelper.TABLE_REVIEWS,
                cv,
                "id=?",
                new String[]{ String.valueOf(r.getId()) }
        );
    }

    public int delete(long id) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.delete(FoodReviewDbHelper.TABLE_REVIEWS, "id=?", new String[]{ String.valueOf(id) });
    }

    public Review getById(long id) {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.query(
                FoodReviewDbHelper.TABLE_REVIEWS,
                null,
                "id=?",
                new String[]{ String.valueOf(id) },
                null, null, null
        );
        Review r = null;
        if (c.moveToFirst()) r = fromCursor(c);
        c.close();
        return r;
    }

    // ✅ LISTADO POR USUARIO
    public List<Review> getAllByUserId(String userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.query(
                FoodReviewDbHelper.TABLE_REVIEWS,
                null,
                "user_id=?",
                new String[]{ userId },
                null, null,
                "created_at DESC"
        );

        List<Review> list = new ArrayList<>();
        while (c.moveToNext()) list.add(fromCursor(c));
        c.close();
        return list;
    }

    // ✅ Pendientes SOLO del usuario
    public List<Review> getPendingReviewsByUserId(String userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.query(
                FoodReviewDbHelper.TABLE_REVIEWS,
                null,
                "user_id=? AND sync_status=0",
                new String[]{ userId },
                null, null,
                "created_at ASC"
        );

        List<Review> list = new ArrayList<>();
        while (c.moveToNext()) list.add(fromCursor(c));
        c.close();
        return list;
    }

    public Review getByCloudId(String cloudId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.query(
                FoodReviewDbHelper.TABLE_REVIEWS,
                null,
                "cloud_id=?",
                new String[]{ cloudId },
                null, null, null
        );
        Review r = null;
        if (c.moveToFirst()) r = fromCursor(c);
        c.close();
        return r;
    }

    // ✅ NECESARIO para el sync down: no mezclar cloudId entre usuarios distintos
    public Review getByCloudIdAndUserId(String cloudId, String userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.query(
                FoodReviewDbHelper.TABLE_REVIEWS,
                null,
                "cloud_id=? AND user_id=?",
                new String[]{ cloudId, userId },
                null, null, null
        );

        Review r = null;
        if (c.moveToFirst()) r = fromCursor(c);
        c.close();
        return r;
    }

    public int markSynced(long id) {
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("sync_status", 1);
        return db.update(FoodReviewDbHelper.TABLE_REVIEWS, cv, "id=?", new String[]{ String.valueOf(id) });
    }

    private ContentValues toContentValues(Review r, boolean includeCreatedAt) {
        ContentValues cv = new ContentValues();

        cv.put("user_id", r.getUserId());
        cv.put("cloud_id", r.getCloudId());
        cv.put("sync_status", r.getSyncStatus());

        cv.put("restaurant_name", r.getRestaurantName());
        cv.put("rating", r.getRating());
        cv.put("comment", r.getComment());
        cv.put("cuisine_type", r.getCuisineType());
        cv.put("address", r.getAddress());

        cv.put("photo_uri", r.getPhotoUri());
        cv.put("audio_path", r.getAudioPath());

        if (r.getLat() != null) cv.put("lat", r.getLat());
        else cv.putNull("lat");

        if (r.getLng() != null) cv.put("lng", r.getLng());
        else cv.putNull("lng");

        if (includeCreatedAt) cv.put("created_at", r.getCreatedAt());
        cv.put("updated_at", r.getUpdatedAt());

        return cv;
    }

    private Review fromCursor(Cursor c) {
        long id = c.getLong(c.getColumnIndexOrThrow("id"));

        String userId = c.getString(c.getColumnIndexOrThrow("user_id"));
        String cloudId = c.getString(c.getColumnIndexOrThrow("cloud_id"));
        int syncStatus = c.getInt(c.getColumnIndexOrThrow("sync_status"));

        String restaurantName = c.getString(c.getColumnIndexOrThrow("restaurant_name"));
        int rating = c.getInt(c.getColumnIndexOrThrow("rating"));
        String comment = c.getString(c.getColumnIndexOrThrow("comment"));
        String cuisineType = c.getString(c.getColumnIndexOrThrow("cuisine_type"));
        String address = c.getString(c.getColumnIndexOrThrow("address"));

        String photoUri = c.getString(c.getColumnIndexOrThrow("photo_uri"));
        String audioPath = c.getString(c.getColumnIndexOrThrow("audio_path"));

        Double lat = null;
        int latIdx = c.getColumnIndex("lat");
        if (latIdx != -1 && !c.isNull(latIdx)) lat = c.getDouble(latIdx);

        Double lng = null;
        int lngIdx = c.getColumnIndex("lng");
        if (lngIdx != -1 && !c.isNull(lngIdx)) lng = c.getDouble(lngIdx);

        long createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        long updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));

        return new Review(
                id,
                userId,
                restaurantName,
                rating,
                comment,
                cuisineType,
                address,
                photoUri,
                audioPath,
                lat,
                lng,
                createdAt,
                updatedAt,
                cloudId,
                syncStatus
        );
    }
}