package com.example.licenta_test_2;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONObject;
import java.io.IOException;
import java.util.regex.Pattern;

import okhttp3.*;

public class PasswordRecoveryActivity extends AppCompatActivity {

    EditText emailInput;
    Button sendCodeButton;
    ProgressBar progressBar;
    OkHttpClient client = new OkHttpClient();

    private static final Pattern EMAIL_PATTERN=Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"
    );
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_passwordrecovery);

        emailInput = findViewById(R.id.email_input);
        sendCodeButton = findViewById(R.id.send_code_button);
        progressBar = findViewById(R.id.progress_bar);

        sendCodeButton.setOnClickListener(v -> {
            String email = emailInput.getText().toString().trim();
            if (email.isEmpty()) {
                Toast.makeText(this, "Please enter your email", Toast.LENGTH_SHORT).show();
                return;
            }
            if(!EMAIL_PATTERN.matcher(email).matches()){
                Toast.makeText(this,"Please enter a valid email!",Toast.LENGTH_SHORT).show();
                return;
            }
            sendRecoveryRequest(email);
        });
    }

    private void sendRecoveryRequest(String email) {
        progressBar.setVisibility(View.VISIBLE);
        JSONObject json = new JSONObject();
        try {
            json.put("email", email);
        } catch (Exception e) {
            e.printStackTrace();
            return;
        }

        RequestBody body = RequestBody.create(json.toString(), MediaType.parse("application/json"));
        Request request = new Request.Builder()
                .url(Constants.BASE_URL + "/start_password_recovery")
                .post(body)
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(PasswordRecoveryActivity.this, "Network error", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                runOnUiThread(() -> progressBar.setVisibility(View.GONE));
                String resp = response.body().string();
                Log.d("RECOVERY_RESPONSE", resp);

                if (response.isSuccessful()) {
                    Intent intent = new Intent(PasswordRecoveryActivity.this, CodeVerificationActivity.class);
                    intent.putExtra("email", email);
                    startActivity(intent);
                } else {
                    runOnUiThread(() ->
                            Toast.makeText(PasswordRecoveryActivity.this, "Email not found", Toast.LENGTH_SHORT).show()
                    );
                }
            }
        });
    }
}
