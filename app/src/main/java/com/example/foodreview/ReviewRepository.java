package com.example.foodreview;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.example.foodreview.data.FirestoreRepository;
import com.google.firebase.auth.FirebaseAuth;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReviewRepository {

    public interface Callback<T> { void onResult(T data); }

    private final ReviewDao dao;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final FirestoreRepository cloud = new FirestoreRepository();

    public ReviewRepository(Context context) {
        this.dao = new ReviewDao(context);
    }

    private String requireUidOrNull() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return null;
        return FirebaseAuth.getInstance().getCurrentUser().getUid();
    }

    // --- LISTADO SOLO DEL USUARIO LOGUEADO ---
    public void getAll(Callback<List<Review>> cb) {
        String uid = requireUidOrNull();
        executor.execute(() -> {
            List<Review> list = (uid == null)
                    ? java.util.Collections.emptyList()
                    : dao.getAllByUserId(uid);
            mainHandler.post(() -> cb.onResult(list));
        });
    }

    public void getById(long id, Callback<Review> cb) {
        String uid = requireUidOrNull();
        executor.execute(() -> {
            Review r = dao.getById(id);
            // Seguridad: si no es del user actual, no lo devolvemos
            if (uid == null || r == null || r.getUserId() == null || !uid.equals(r.getUserId())) {
                r = null;
            }
            Review finalR = r;
            mainHandler.post(() -> cb.onResult(finalR));
        });
    }

    public void insert(Review r, Callback<Long> cb) {
        String uid = requireUidOrNull();
        executor.execute(() -> {
            if (uid == null) {
                mainHandler.post(() -> cb.onResult(-1L));
                return;
            }
            // Aseguramos userId (para no mezclar cuentas)
            r.setUserId(uid);

            long newId = dao.insert(r);
            mainHandler.post(() -> cb.onResult(newId));
        });
    }

    public void update(Review r, Callback<Integer> cb) {
        String uid = requireUidOrNull();
        executor.execute(() -> {
            if (uid == null) {
                mainHandler.post(() -> cb.onResult(0));
                return;
            }
            // Seguridad: forzamos que el review sea del user actual
            r.setUserId(uid);

            int rows = dao.update(r);
            mainHandler.post(() -> cb.onResult(rows));
        });
    }

    public void delete(long id, Callback<Integer> cb) {
        String uid = requireUidOrNull();
        executor.execute(() -> {
            if (uid == null) {
                mainHandler.post(() -> cb.onResult(0));
                return;
            }
            // Seguridad: solo borra si es del usuario
            Review r = dao.getById(id);
            if (r == null || r.getUserId() == null || !uid.equals(r.getUserId())) {
                mainHandler.post(() -> cb.onResult(0));
                return;
            }
            int rows = dao.delete(id);
            mainHandler.post(() -> cb.onResult(rows));
        });
    }

    // Delete híbrido (local siempre + nube best-effort)
    public void deleteHybrid(Review review, Callback<Integer> cb) {
        String uid = requireUidOrNull();

        executor.execute(() -> {
            if (uid == null || review == null || review.getUserId() == null || !uid.equals(review.getUserId())) {
                if (cb != null) mainHandler.post(() -> cb.onResult(0));
                return;
            }

            int rows = dao.delete(review.getId());
            if (cb != null) mainHandler.post(() -> cb.onResult(rows));

            String cloudId = review.getCloudId();
            if (rows > 0 && cloudId != null && !cloudId.trim().isEmpty()) {
                cloud.deleteReviewFromCloud(cloudId, new FirestoreRepository.DeleteCallback() {
                    @Override public void onDeleted() { /* OK */ }
                    @Override public void onError(Exception e) { /* best-effort */ }
                });
            }
        });
    }

    // --- Sync: sube todo lo pendiente (sync_status = 0) DEL USUARIO ACTUAL ---
    public void syncPendingReviews() {
        String uid = requireUidOrNull();
        if (uid == null) return;

        executor.execute(() -> {
            List<Review> pending = dao.getPendingReviewsByUserId(uid);
            if (pending == null || pending.isEmpty()) return;

            for (Review r : pending) {
                if (r.getCloudId() == null || r.getCloudId().trim().isEmpty()) {
                    r.setCloudId(UUID.randomUUID().toString());
                    r.setSyncStatus(0);
                    r.setUserId(uid);
                    dao.update(r);
                }

                cloud.saveReviewToCloud(
                        r.getCloudId(),
                        r.getRestaurantName(),
                        r.getRating(),
                        r.getComment(),
                        r.getCuisineType(),
                        r.getAddress(),
                        null,
                        r.getLat(),
                        r.getLng(),
                        r.getPhotoUri(),
                        r.getAudioPath(),
                        r.getCreatedAt(),
                        new FirestoreRepository.SaveCallback() {
                            @Override
                            public void onSaved(String docId) {
                                executor.execute(() -> dao.markSynced(r.getId()));
                            }

                            @Override
                            public void onError(Exception e) {
                                // se queda pendiente
                            }
                        }
                );
            }
        });
    }

    // --- Sync: baja desde Firestore (ya viene filtrado por userId) y hace upsert en SQLite ---
    public void syncDownFromCloud(Callback<Integer> cb) {
        String uid = requireUidOrNull();
        if (uid == null) {
            if (cb != null) mainHandler.post(() -> cb.onResult(0));
            return;
        }

        cloud.fetchReviewsForCurrentUser(new FirestoreRepository.FetchCallback() {
            @Override
            public void onFetched(List<FirestoreRepository.CloudReview> reviews) {
                executor.execute(() -> {
                    int changed = 0;

                    if (reviews != null) {
                        for (FirestoreRepository.CloudReview cr : reviews) {
                            if (cr == null) continue;

                            String cloudId = cr.cloudId;
                            if (cloudId == null || cloudId.trim().isEmpty()) continue;

                            Review local = dao.getByCloudIdAndUserId(cloudId, uid);

                            long now = System.currentTimeMillis();
                            long createdAt = (cr.createdAtMillis != null) ? cr.createdAtMillis : now;
                            long updatedAt = (cr.updatedAtMillis != null) ? cr.updatedAtMillis : now;

                            String restaurantName = (cr.restaurantName != null) ? cr.restaurantName : "";
                            int rating = (cr.rating != null) ? (int) Math.round(cr.rating) : 0;
                            String comment = (cr.comment != null) ? cr.comment : "";
                            String cuisineType = cr.cuisineType;
                            String address = cr.address;

                            String photoUri = cr.photoPath;
                            String audioPath = cr.audioPath;

                            Double lat = cr.lat;
                            Double lng = cr.lng;

                            if (local == null) {
                                Review toInsert = new Review(
                                        0,
                                        uid,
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
                                        1
                                );
                                dao.insert(toInsert);
                                changed++;
                            } else {
                                if (local.getSyncStatus() == 0) continue; // no pisar cambios locales

                                if (updatedAt > local.getUpdatedAt()) {
                                    local.setRestaurantName(restaurantName);
                                    local.setRating(rating);
                                    local.setComment(comment);
                                    local.setCuisineType(cuisineType);
                                    local.setAddress(address);

                                    local.setPhotoUri(photoUri);
                                    local.setAudioPath(audioPath);
                                    local.setLat(lat);
                                    local.setLng(lng);

                                    local.setUpdatedAt(updatedAt);
                                    local.setCloudId(cloudId);
                                    local.setSyncStatus(1);
                                    local.setUserId(uid);

                                    dao.update(local);
                                    changed++;
                                } else {
                                    if (local.getSyncStatus() != 1) {
                                        dao.markSynced(local.getId());
                                        changed++;
                                    }
                                }
                            }
                        }
                    }

                    if (cb != null) {
                        int finalChanged = changed;
                        mainHandler.post(() -> cb.onResult(finalChanged));
                    }
                });
            }

            @Override
            public void onError(Exception e) {
                if (cb != null) mainHandler.post(() -> cb.onResult(0));
            }
        });
    }
}