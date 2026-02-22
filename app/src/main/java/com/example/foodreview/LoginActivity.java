package com.example.foodreview;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class LoginActivity extends AppCompatActivity {

    private TextInputLayout tilEmail, tilPassword;
    private TextInputEditText etEmail, etPassword;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        auth = FirebaseAuth.getInstance();

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            goToMainClearTask();
            return;
        }

        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);

        MaterialButton btnLogin = findViewById(R.id.btnLogin);

        btnLogin.setOnClickListener(v -> {
            if (validateInputs()) loginUser();
        });
    }

    private void loginUser() {
        String email = etEmail.getText().toString().trim();
        String pass = etPassword.getText().toString();

        auth.signInWithEmailAndPassword(email, pass)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        goToMainClearTask();
                    } else {
                        registerUser(email, pass);
                    }
                });
    }

    private void registerUser(String email, String pass) {
        auth.createUserWithEmailAndPassword(email, pass)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        goToMainClearTask();
                    } else {
                        Toast.makeText(this,
                                "Error de autenticación: " +
                                        (task.getException() != null
                                                ? task.getException().getMessage()
                                                : "Error desconocido"),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void goToMainClearTask() {
        Intent i = new Intent(LoginActivity.this, MyReviewsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    private boolean validateInputs() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String pass = etPassword.getText() != null ? etPassword.getText().toString() : "";

        boolean ok = true;

        if (tilEmail != null) tilEmail.setError(null);
        if (tilPassword != null) tilPassword.setError(null);

        if (email.isEmpty()) {
            if (tilEmail != null) tilEmail.setError("El email es obligatorio");
            ok = false;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            if (tilEmail != null) tilEmail.setError("Email no válido");
            ok = false;
        }

        if (pass.trim().isEmpty()) {
            if (tilPassword != null) tilPassword.setError("La contraseña es obligatoria");
            ok = false;
        } else if (pass.length() < 6) {
            if (tilPassword != null) tilPassword.setError("Mínimo 6 caracteres");
            ok = false;
        }

        return ok;
    }
}