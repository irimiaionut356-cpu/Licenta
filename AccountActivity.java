package com.example.licenta_test_2;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.IOException;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class AccountActivity extends AppCompatActivity {
    EditText emailInput,passwordInput;
    TextView forgotPasswordText;
    Button loginButton,createaccountButton;
    OkHttpClient client=new OkHttpClient();
    ProgressBar progressBar;
    private static final Pattern EMAIL_PATTERN=Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"
    );

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);
        SharedPreferences prefs=getSharedPreferences("MyPrefs",MODE_PRIVATE);
        boolean isLoggedIn=prefs.getBoolean("isLoggedIn",false);
        if(isLoggedIn){
            String name = prefs.getString("name", "Unknown");
            String surname=prefs.getString("surname","Unknown");
            String email = prefs.getString("email", "Unknown");
            Intent intent = new Intent(AccountActivity.this, AccountDetailsActivity.class);
            intent.putExtra("name", name);
            intent.putExtra("surname",surname);
            intent.putExtra("email", email);
            startActivity(intent);
            finish();
        }
        setContentView(R.layout.activity_account);
        forgotPasswordText = findViewById(R.id.forgot_password_text);
        forgotPasswordText.setOnClickListener(v -> {
            Intent intent = new Intent(AccountActivity.this, PasswordRecoveryActivity.class);
            startActivity(intent);
        });

        emailInput=findViewById(R.id.email_input);
        passwordInput=findViewById(R.id.password_input);
        loginButton=findViewById(R.id.login_button);
        createaccountButton=findViewById(R.id.create_account_button);
        loginButton.setOnClickListener(v->attemptLogin());
        Button backToMainButton = findViewById(R.id.back_to_main_button);
        backToMainButton.setOnClickListener(v -> finish());
        createaccountButton.setOnClickListener(v->{
            Intent intent =new Intent(AccountActivity.this,AccountCreateActivity.class);
            startActivity(intent);
        });
        progressBar=findViewById(R.id.progress_bar);

    }
    private void attemptLogin(){
        String email=emailInput.getText().toString().trim();
        String password=passwordInput.getText().toString().trim();

        if(email.isEmpty()){
            Toast.makeText(this,"Please enter email",Toast.LENGTH_SHORT).show();
            return;
        }
        if(!EMAIL_PATTERN.matcher(email).matches()){
            Toast.makeText(this,"Please enter a valid email!",Toast.LENGTH_SHORT).show();
            return;
        }
        if(password.isEmpty()){
            Toast.makeText(this,"Please enter password",Toast.LENGTH_SHORT).show();
            return;
        }

        String url=Constants.BASE_URL+"/login";
        JSONObject json=new JSONObject();
        try{
            json.put("email",email);
            json.put("password",password);
        }catch(Exception e){
            e.printStackTrace();
            return;
        }
        RequestBody body=RequestBody.create(json.toString(), MediaType.parse("application/json"));
        Request request=new Request.Builder()
                .url(url)
                .post(body)
                .build();
        runOnUiThread(()->progressBar.setVisibility(View.VISIBLE));
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure( Call call, IOException e) {
                Log.e("LOGIN","Network error",e);
                progressBar.setVisibility(View.GONE);
                runOnUiThread(()->Toast.makeText(AccountActivity.this,"Server error",Toast.LENGTH_SHORT).show());

            }
            @Override
            public void onResponse( Call call, Response response) throws IOException {
                String responseStr=response.body().string();
                Log.e("LOGIN_RESPONSE", responseStr);
                runOnUiThread(()->{
                    progressBar.setVisibility(View.GONE);
                    try {
                        if (response.isSuccessful()) {
                            JSONObject obj = new JSONObject(responseStr);


                            String name = obj.optString("name", "Unknown");
                            String surname=obj.optString("surname","Unknown");
                            String email = obj.optString("email", "Unknown");
                            SharedPreferences prefs=getSharedPreferences("MyPrefs",MODE_PRIVATE);
                            SharedPreferences.Editor editor=prefs.edit();
                            int accountId = obj.optInt("account_id", -1);
                            editor.putInt("account_id", accountId);
                            editor.putBoolean("isLoggedIn",true);
                            editor.putString("name",name);
                            editor.putString("surname",surname);
                            editor.putString("email",email);
                            editor.apply();
                            Toast.makeText(AccountActivity.this, "Login successful", Toast.LENGTH_SHORT).show();

                            Intent intent = new Intent(AccountActivity.this, AccountDetailsActivity.class);
                            intent.putExtra("name", name);
                            intent.putExtra("surname",surname);
                            intent.putExtra("email", email);
                            startActivity(intent);
                            finish();
                        } else {
                            Toast.makeText(AccountActivity.this, "Invalid credentials", Toast.LENGTH_SHORT).show();
                        }
                    }
                    catch (Exception e){
                        e.printStackTrace();
                        Toast.makeText(AccountActivity.this, "Error parsing server response", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }


}
