package com.example.foodreview;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;

import java.util.List;

public class MyReviewsActivity extends AppCompatActivity {

    private ReviewRepository repository;
    private ReviewsAdapter adapter;
    private TextView tvEmpty;
    private RecyclerView rv;

    private NetworkMonitor networkMonitor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            goToLoginClearTask();
            return;
        }

        setContentView(R.layout.activity_my_reviews);

        // Toolbar (con NoActionBar, sin esto NO hay menú)
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) setSupportActionBar(toolbar);

        repository = new ReviewRepository(this);
        networkMonitor = new NetworkMonitor(this);

        tvEmpty = findViewById(R.id.tvEmpty);
        rv = findViewById(R.id.rvReviews);

        adapter = new ReviewsAdapter(new ReviewsAdapter.Listener() {
            @Override
            public void onEdit(Review review) {
                Intent i = new Intent(MyReviewsActivity.this, AddEditReviewActivity.class);
                i.putExtra(AddEditReviewActivity.EXTRA_REVIEW_ID, review.getId());
                startActivity(i);
            }

            @Override
            public void onDelete(Review review) {
                repository.deleteHybrid(review, rows -> loadReviews());
            }
        });

        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        FloatingActionButton fab = findViewById(R.id.fabAdd);
        fab.setOnClickListener(v -> startActivity(new Intent(MyReviewsActivity.this, AddEditReviewActivity.class)));

        FloatingActionButton fabChat = findViewById(R.id.Chat);
        fabChat.setOnClickListener(v -> startActivity(new Intent(MyReviewsActivity.this, ChatActivity.class)));
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            goToLoginClearTask();
            return;
        }

        networkMonitor.start(new NetworkMonitor.Listener() {
            @Override
            public void onOnline() {
                repository.syncPendingReviews();
                repository.syncDownFromCloud(changed -> loadReviews());
            }

            @Override
            public void onOffline() { }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        networkMonitor.stop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            goToLoginClearTask();
            return;
        }
        loadReviews();
    }

    private void loadReviews() {
        repository.getAll(this::renderReviews);
    }

    private void renderReviews(List<Review> reviews) {
        adapter.setData(reviews);
        boolean empty = (reviews == null || reviews.isEmpty());
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        rv.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_my_reviews, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_logout) {
            FirebaseAuth.getInstance().signOut();
            goToLoginClearTask();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void goToLoginClearTask() {
        Intent i = new Intent(this, LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}