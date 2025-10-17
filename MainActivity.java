package com.example.licenta_test_2;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {
    Button btn_scan, btn_account, btn_manualsearch;
    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        btn_scan=findViewById(R.id.btn_scan);
        btn_account=findViewById(R.id.btn_account);
        btn_manualsearch=findViewById(R.id.btn_manualsearch);

        btn_scan.setOnClickListener(v->
        {
            Intent intent=new Intent(MainActivity.this, ScannerActivity.class);
            startActivity(intent);
        });
        btn_account.setOnClickListener(v->
        {

            Intent intent=new Intent(MainActivity.this, AccountActivity.class);
            startActivity(intent);
        });
        btn_manualsearch.setOnClickListener(v->{
            Intent intent=new Intent(MainActivity.this,ManualSearchActivity.class);
            startActivity(intent);
        });
    }
}
