package com.example.licenta_test_2;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class AccountDetailsActivity extends AppCompatActivity {
    TextView nameView,emailView;
    Button backButton,logoutButton, changePasswordButton, deleteAccountButton,changeNameButton;
    int accountId = -1;
    SharedPreferences prefs;


    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_accountdetails);

        nameView=findViewById(R.id.name_text);
        emailView=findViewById(R.id.email_text);
        backButton=findViewById(R.id.back_button);
        logoutButton=findViewById(R.id.logout_button);

        prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
        accountId = prefs.getInt("account_id", -1);
        String name = prefs.getString("name", "Unknown");
        String surname = prefs.getString("surname", "Unknown");
        String email = prefs.getString("email", "Unknown");


        nameView.setText("Name: "+name+" "+surname);
        emailView.setText("Email: "+email);
        fetchScanHistory(email);
        fetchFavorites(accountId);

        backButton.setOnClickListener(v->finish());
        logoutButton.setOnClickListener(v->{
            prefs=getSharedPreferences("MyPrefs",MODE_PRIVATE);
            prefs.edit().clear().apply();

            Intent logoutIntent=new Intent(AccountDetailsActivity.this, AccountActivity.class);
            logoutIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP| Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(logoutIntent);
            finish();
        });
        changeNameButton = findViewById(R.id.change_name_button);
        changeNameButton.setOnClickListener(v -> {
            Intent intent1 = new Intent(AccountDetailsActivity.this, UpdateNameActivity.class);
            intent1.putExtra("name", getIntent().getStringExtra("name"));
            intent1.putExtra("surname", getIntent().getStringExtra("surname"));
            startActivity(intent1);
        });
        deleteAccountButton = findViewById(R.id.delete_account_button);
        deleteAccountButton.setOnClickListener(v -> confirmAndDeleteAccount());

        changePasswordButton = findViewById(R.id.change_password_button);
        changePasswordButton.setOnClickListener(v -> {
            Intent intent1 = new Intent(AccountDetailsActivity.this, ChangePasswordActivity.class);
            startActivity(intent1);
        });

    }
    private void fetchScanHistory(String email){
        OkHttpClient client=new OkHttpClient();
        SharedPreferences prefs=getSharedPreferences("MyPrefs",MODE_PRIVATE);
        accountId = prefs.getInt("account_id", -1);

        if (accountId==-1)return;
        String url=Constants.BASE_URL+"/history/"+accountId;
        Request request=new Request.Builder()
                .url(url)
                .build();
        client.newCall(request).enqueue(new Callback(){
            @Override
            public void onFailure(Call call, IOException e){
                e.printStackTrace();
            }
            @Override
            public void onResponse(Call call, Response response) throws IOException{
                if(!response.isSuccessful())return;
                String responseStr=response.body().string();
                try{
                    JSONArray array=new JSONArray(responseStr);
                    runOnUiThread(()->{
                        LinearLayout container=findViewById(R.id.history_container);
                        container.removeAllViews();
                        for(int i=0;i<array.length();i++){
                            try {
                                JSONObject obj = array.getJSONObject(i);
                                String productName = obj.optString("name", "Unknown");
                                String imageUrl = obj.optString("product_img", "");
                                LinearLayout itemLayout = new LinearLayout(AccountDetailsActivity.this);
                                itemLayout.setOrientation(LinearLayout.HORIZONTAL);
                                itemLayout.setPadding(0, 16, 0, 16);
                                ImageView imageView = new ImageView(AccountDetailsActivity.this);
                                imageView.setLayoutParams(new LinearLayout.LayoutParams(150, 150));
                                Glide.with(AccountDetailsActivity.this)
                                        .load(imageUrl)
                                        .into(imageView);
                                TextView nameView = new TextView(AccountDetailsActivity.this);
                                nameView.setText(productName);
                                nameView.setPadding(24, 0, 0, 0);
                                nameView.setTextSize(14f);
                                itemLayout.addView(imageView);
                                itemLayout.addView(nameView);
                                container.addView(itemLayout);
                            }catch(Exception e){
                                Log.e("HISTORY_JSON_ERROR", "Failed to parse: " + responseStr);
                                e.printStackTrace();
                            }
                        }
                    });
                }catch(Exception e){
                    e.printStackTrace();
                }
            }
        });
    }
    private void fetchFavorites(int accountId) {
        OkHttpClient client = new OkHttpClient();
        String url = Constants.BASE_URL + "/favorites/" + accountId;
        Request request = new Request.Builder().url(url).build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                e.printStackTrace();
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) return;

                try {
                    String responseStr = response.body().string();
                    JSONArray array = new JSONArray(responseStr);

                    runOnUiThread(() -> {
                        LinearLayout container = findViewById(R.id.favorites_container);
                        container.removeAllViews();

                        for (int i = 0; i < array.length(); i++) {
                            try {
                                JSONObject obj = array.getJSONObject(i);
                                String name = obj.optString("name");
                                String imageUrl = obj.optString("product_img");
                                String barcode = obj.optString("barcode");

                                LinearLayout itemLayout = new LinearLayout(AccountDetailsActivity.this);
                                itemLayout.setOrientation(LinearLayout.HORIZONTAL);
                                itemLayout.setPadding(0, 16, 0, 16);

                                ImageView imageView = new ImageView(AccountDetailsActivity.this);
                                imageView.setLayoutParams(new LinearLayout.LayoutParams(150, 150));
                                Glide.with(AccountDetailsActivity.this)
                                        .load(imageUrl)
                                        .into(imageView);

                                TextView nameView = new TextView(AccountDetailsActivity.this);
                                nameView.setText(name);
                                nameView.setPadding(24, 0, 0, 0);
                                nameView.setTextSize(14f);

                                Button removeBtn = new Button(AccountDetailsActivity.this);
                                removeBtn.setText("X");
                                removeBtn.setTextColor(Color.RED);
                                removeBtn.setOnClickListener(v -> removeFavorite(barcode));

                                itemLayout.addView(imageView);
                                itemLayout.addView(nameView);
                                itemLayout.addView(removeBtn);

                                itemLayout.setOnClickListener(v -> {
                                    Intent intent = new Intent(AccountDetailsActivity.this, ScannerActivity.class);
                                    intent.putExtra("manual_barcode", barcode);
                                    startActivity(intent);
                                });

                                container.addView(itemLayout);
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }
                    });
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        });
    }
    private void removeFavorite(String barcode) {
        SharedPreferences prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
        int accountId = prefs.getInt("account_id", -1);
        if (accountId == -1) return;

        OkHttpClient client = new OkHttpClient();
        String url = Constants.BASE_URL + "/favorites/remove?barcode=" + barcode + "&account_id=" + accountId;


        Request request = new Request.Builder()
                .url(url)
                .delete()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                e.printStackTrace();
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    runOnUiThread(() -> {
                        Toast.makeText(AccountDetailsActivity.this, "Removed from favorites!", Toast.LENGTH_SHORT).show();
                        fetchFavorites(accountId);
                    });
                }
            }
        });
    }
    private void confirmAndDeleteAccount() {
        new AlertDialog.Builder(this)
                .setTitle("Confirm Delete")
                .setMessage("Are you sure you want to delete your account? This action cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> performDeleteAccount())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performDeleteAccount() {
        SharedPreferences prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
        int accountId = prefs.getInt("account_id", -1);
        if (accountId == -1) return;

        String url = Constants.BASE_URL + "/delete_account/" + accountId;
        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder()
                .url(url)
                .delete()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(AccountDetailsActivity.this, "Failed to delete account", Toast.LENGTH_SHORT).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    runOnUiThread(() -> {
                        Toast.makeText(AccountDetailsActivity.this, "Account deleted", Toast.LENGTH_SHORT).show();

                        prefs.edit().clear().apply();
                        Intent intent = new Intent(AccountDetailsActivity.this, AccountActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                    });
                } else {
                    runOnUiThread(() -> Toast.makeText(AccountDetailsActivity.this, "Server error", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }




}
