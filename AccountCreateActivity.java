package com.example.licenta_test_2;

import android.os.Bundle;
import android.os.PersistableBundle;
import android.util.Log;
import android.view.PixelCopy;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import java.util.regex.Pattern;


public class AccountCreateActivity extends AppCompatActivity {
    EditText nameInput,surnameInput,emailInput,passwordInput,confirmpasswordInput;
    Button createaccountBtn,cancelBtn;
    ProgressBar progressBar;
    OkHttpClient client=new OkHttpClient();
    private static final Pattern EMAIL_PATTERN=Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"
    );
    @Override
    public void onCreate( Bundle savedInstanceState){
        super.onCreate(savedInstanceState);
        setContentView(R.layout.acitivity_accountcreate);
        nameInput=findViewById(R.id.name_input);
        surnameInput=findViewById(R.id.surname_input);
        emailInput=findViewById(R.id.email_input1);
        passwordInput=findViewById(R.id.password_input1);
        confirmpasswordInput=findViewById(R.id.password_confirm_input);
        createaccountBtn=findViewById(R.id.create_account_button1);
        createaccountBtn.setOnClickListener(v->attemptCreate());
        cancelBtn=findViewById(R.id.cancel_button1);
        cancelBtn.setOnClickListener(v->finish());
        progressBar=findViewById(R.id.progress_bar);
    }
    private void attemptCreate(){
        String name=nameInput.getText().toString().trim();
        String surname=surnameInput.getText().toString();
        String email=emailInput.getText().toString().trim();
        String password=passwordInput.getText().toString().trim();
        String confirmpassword=confirmpasswordInput.getText().toString().trim();
        if(name.isEmpty()){
            Toast.makeText(this,"Please enter your name!",Toast.LENGTH_SHORT).show();
            return;
        }
        if(surname.isEmpty()){
            Toast.makeText(this,"Please enter your surname!",Toast.LENGTH_SHORT).show();
            return;
        }
        if (email.isEmpty()){
            Toast.makeText(this,"Please enter an email!",Toast.LENGTH_SHORT).show();
            return;
        }
        if(!EMAIL_PATTERN.matcher(email).matches()){
            Toast.makeText(this,"Please enter a valid email!",Toast.LENGTH_SHORT).show();
            return;
        }
        if(password.isEmpty()){
            Toast.makeText(this,"Please enter a password!",Toast.LENGTH_SHORT).show();
            return;
        }
        if(confirmpassword.isEmpty()){
            Toast.makeText(this,"Please enter your password in the confirm password field!",Toast.LENGTH_SHORT).show();
            return;
        }
        if(!password.equals(confirmpassword)){
            Toast.makeText(this,"Your passwords do not match, try again!",Toast.LENGTH_SHORT).show();
            return;
        }
        String url=Constants.BASE_URL+"/create_account";
        JSONObject json=new JSONObject();
        try{
            json.put("name",name);
            json.put("surname",surname);
            json.put("email",email);
            json.put("password",password);
        }catch (Exception e){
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
            public void onFailure(Call call,IOException e) {
                Log.e("CREATE_ACCOUNT","Network error");
                runOnUiThread(()-> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(AccountCreateActivity.this, "Server Error", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onResponse(Call call,Response response) throws IOException {
                String responseStr=response.body().string();
                Log.e("CREATE_ACCOUNT_RESPONSE",responseStr);
                runOnUiThread(()->{
                    progressBar.setVisibility(View.GONE);
                    try{
                        if(response.code()==201){
                            Toast.makeText(AccountCreateActivity.this,"Account succesfully created!",Toast.LENGTH_SHORT).show();
                            finish();
                        }
                        else if(response.code()==409){
                            Toast.makeText(AccountCreateActivity.this,"Account already exists!",Toast.LENGTH_SHORT).show();
                        }
                        else{
                            Toast.makeText(AccountCreateActivity.this,"Failed to create account", Toast.LENGTH_SHORT).show();
                        }

                    }catch (Exception e){
                        e.printStackTrace();
                        Toast.makeText(AccountCreateActivity.this, "Error parsing server Response", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });



    }
}
