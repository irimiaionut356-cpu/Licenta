package com.example.licenta_test_2;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import android.content.Intent;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.IOException;

import okhttp3.*;

public class UpdateNameActivity extends AppCompatActivity {
    EditText nameInput, surnameInput;
    Button updateBtn;
    SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_updatename);

        nameInput = findViewById(R.id.name_input);
        surnameInput = findViewById(R.id.surname_input);
        updateBtn = findViewById(R.id.update_name_button);
        prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);

        String currentName = getIntent().getStringExtra("name");
        String currentSurname = getIntent().getStringExtra("surname");

        nameInput.setText(currentName);
        surnameInput.setText(currentSurname);

        updateBtn.setOnClickListener(v -> updateName());
    }

    private void updateName() {
        int accountId = prefs.getInt("account_id", -1);
        String newName = nameInput.getText().toString().trim();
        String newSurname = surnameInput.getText().toString().trim();

        if (accountId == -1 || newName.isEmpty() || newSurname.isEmpty()) {
            Toast.makeText(this, "All fields required", Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject json = new JSONObject();
        try {
            json.put("account_id", accountId);
            json.put("name", newName);
            json.put("surname", newSurname);
        } catch (Exception e) {
            e.printStackTrace();
            return;
        }

        RequestBody body = RequestBody.create(json.toString(), MediaType.parse("application/json"));
        Request request = new Request.Builder()
                .url(Constants.BASE_URL + "/update_name")
                .post(body)
                .build();

        OkHttpClient client = new OkHttpClient();
        client.newCall(request).enqueue(new Callback() {
            @Override public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(UpdateNameActivity.this, "Connection error", Toast.LENGTH_SHORT).show());
            }

            @Override public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {

                    prefs.edit().putString("name", newName).putString("surname", newSurname).apply();

                    runOnUiThread(() -> {
                        Toast.makeText(UpdateNameActivity.this, "Name updated", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(UpdateNameActivity.this, AccountDetailsActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        startActivity(intent);
                        finish();
                    });
                } else {
                    runOnUiThread(() -> Toast.makeText(UpdateNameActivity.this, "Update failed", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }
}

