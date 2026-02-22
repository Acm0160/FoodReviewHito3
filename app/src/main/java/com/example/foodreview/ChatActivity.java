package com.example.foodreview;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class ChatActivity extends AppCompatActivity {

    private TextView txtStatus;
    private EditText edtMsg;
    private Button btnSend, btnReconnect;

    private RecyclerView rvChat;
    private ChatAdapter adapter;

    private SocketClient client;

    private static final String SERVER_IP = "192.168.1.110";
    private static final int SERVER_PORT = 5000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        // ✅ Toolbar + flecha atrás (porque tu theme es NoActionBar)
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        txtStatus = findViewById(R.id.txtStatus);
        edtMsg = findViewById(R.id.edtMsg);
        btnSend = findViewById(R.id.btnSend);
        btnReconnect = findViewById(R.id.btnReconnect);
        rvChat = findViewById(R.id.rvChat);

        adapter = new ChatAdapter();
        LinearLayoutManager manager = new LinearLayoutManager(this);
        manager.setStackFromEnd(true);
        rvChat.setLayoutManager(manager);
        rvChat.setAdapter(adapter);

        client = new SocketClient(SERVER_IP, SERVER_PORT, new ChatListener() {

            @Override
            public void onConnected() {
                runOnUiThread(() -> txtStatus.setText("Conectado"));
            }

            @Override
            public void onDisconnected() {
                runOnUiThread(() -> txtStatus.setText("Desconectado"));
            }

            @Override
            public void onMessageReceived(String msg) {
                runOnUiThread(() -> {
                    adapter.addMessage(new ChatMessage(msg, false));
                    rvChat.scrollToPosition(adapter.getItemCount() - 1);
                });
            }

            @Override
            public void onError(Exception e) {
                runOnUiThread(() -> txtStatus.setText("Error: " + e.getMessage()));
            }
        });

        btnSend.setOnClickListener(v -> {
            String text = edtMsg.getText().toString().trim();
            if (!text.isEmpty()) {
                client.sendMessage(text);
                adapter.addMessage(new ChatMessage(text, true));
                rvChat.scrollToPosition(adapter.getItemCount() - 1);
                edtMsg.setText("");
            }
        });

        btnReconnect.setOnClickListener(v -> {
            if (!client.isConnected()) {
                client.connect();
            }
        });

        client.connect();
    }

    @Override
    public boolean onSupportNavigateUp() {
        safeCloseAndFinish();
        return true;
    }

    @Override
    public void onBackPressed() {
        safeCloseAndFinish();
    }

    private void safeCloseAndFinish() {
        try {
            if (client != null) client.shutdown();
        } catch (Exception ignored) {}
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            if (client != null) client.shutdown();
        } catch (Exception ignored) {}
    }
}