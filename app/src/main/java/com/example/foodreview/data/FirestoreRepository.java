package com.example.foodreview.data;

import androidx.annotation.NonNull;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FirestoreRepository {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public interface SaveCallback {
        void onSaved(String docId);
        void onError(Exception e);
    }

    public interface FetchCallback {
        void onFetched(List<CloudReview> reviews);
        void onError(Exception e);
    }

    public interface DeleteCallback {
        void onDeleted();
        void onError(Exception e);
    }

    // DTO simple para bajar de Firestore sin acoplarlo a SQLite directamente
    public static class CloudReview {
        public final String cloudId;
        public final String userId;
        public final String restaurantName;
        public final Double rating;
        public final String comment;
        public final String cuisineType;
        public final String address;
        public final String phone;
        public final Double lat;
        public final Double lng;
        public final String photoPath;
        public final String audioPath;

        // createdAt estable desde cliente (SQLite)
        public final Long createdAtMillis;

        // updatedAt desde serverTimestamp()
        public final Long updatedAtMillis;

        public CloudReview(
                String cloudId,
                String userId,
                String restaurantName,
                Double rating,
                String comment,
                String cuisineType,
                String address,
                String phone,
                Double lat,
                Double lng,
                String photoPath,
                String audioPath,
                Long createdAtMillis,
                Long updatedAtMillis
        ) {
            this.cloudId = cloudId;
            this.userId = userId;
            this.restaurantName = restaurantName;
            this.rating = rating;
            this.comment = comment;
            this.cuisineType = cuisineType;
            this.address = address;
            this.phone = phone;
            this.lat = lat;
            this.lng = lng;
            this.photoPath = photoPath;
            this.audioPath = audioPath;
            this.createdAtMillis = createdAtMillis;
            this.updatedAtMillis = updatedAtMillis;
        }
    }

    public void saveReviewToCloud(
            @NonNull String cloudId,
            @NonNull String restaurantName,
            double rating,
            @NonNull String comment,
            String cuisineType,
            String address,
            String phone,
            Double lat,
            Double lng,
            String photoPath,
            String audioPath,
            long createdAtMillis,              // viene de SQLite (estable)
            @NonNull SaveCallback callback
    ) {

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            callback.onError(new Exception("Usuario no autenticado"));
            return;
        }

        Map<String, Object> review = new HashMap<>();
        review.put("cloudId", cloudId);
        review.put("userId", uid);
        review.put("restaurantName", restaurantName);
        review.put("rating", rating);
        review.put("comment", comment);
        review.put("cuisineType", cuisineType);
        review.put("address", address);
        review.put("phone", phone);
        review.put("lat", lat);
        review.put("lng", lng);
        review.put("photoPath", photoPath);
        review.put("audioPath", audioPath);

        // createdAt estable (no cambia nunca)
        review.put("createdAtMillis", createdAtMillis);

        // updatedAt lo pone el servidor en cada write
        review.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("reviews")
                .document(cloudId)
                .set(review, SetOptions.merge())
                .addOnSuccessListener(unused -> callback.onSaved(cloudId))
                .addOnFailureListener(callback::onError);
    }

    // --- Lectura: traer reseñas del usuario actual ---
    public void fetchReviewsForCurrentUser(@NonNull FetchCallback callback) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            callback.onError(new Exception("Usuario no autenticado"));
            return;
        }

        db.collection("reviews")
                .whereEqualTo("userId", uid)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<CloudReview> out = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        String cloudId = doc.getString("cloudId");
                        if (cloudId == null || cloudId.trim().isEmpty()) cloudId = doc.getId();

                        String userId = doc.getString("userId");
                        String restaurantName = doc.getString("restaurantName");
                        Double rating = doc.getDouble("rating");
                        String comment = doc.getString("comment");
                        String cuisineType = doc.getString("cuisineType");
                        String address = doc.getString("address");
                        String phone = doc.getString("phone");
                        Double lat = doc.getDouble("lat");
                        Double lng = doc.getDouble("lng");
                        String photoPath = doc.getString("photoPath");
                        String audioPath = doc.getString("audioPath");

                        // createdAt estable como número
                        Long createdAtMillis = doc.getLong("createdAtMillis");

                        // updatedAt como Timestamp del servidor
                        Timestamp updatedTs = doc.getTimestamp("updatedAt");
                        Long updatedAtMillis = (updatedTs != null) ? updatedTs.toDate().getTime() : null;

                        out.add(new CloudReview(
                                cloudId, userId, restaurantName, rating, comment,
                                cuisineType, address, phone, lat, lng, photoPath, audioPath,
                                createdAtMillis, updatedAtMillis
                        ));
                    }
                    callback.onFetched(out);
                })
                .addOnFailureListener(callback::onError);
    }

    // --- Borrado en nube (best-effort) ---
    public void deleteReviewFromCloud(@NonNull String cloudId, @NonNull DeleteCallback cb) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            cb.onError(new Exception("Usuario no autenticado"));
            return;
        }

        db.collection("reviews")
                .document(cloudId)
                .delete()
                .addOnSuccessListener(unused -> cb.onDeleted())
                .addOnFailureListener(cb::onError);
    }
}