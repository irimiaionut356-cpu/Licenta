package com.example.licenta_test_2;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class ManualSearchActivity extends AppCompatActivity {
    EditText editTextProductName;
    Button btnSearch;

    OkHttpClient client =new OkHttpClient();

    JSONArray searchResults;
    LinearLayout searchResultsContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manualsearch);
        editTextProductName=findViewById(R.id.editTextProductName);
        btnSearch=findViewById(R.id.buttonSearch);

        searchResultsContainer=findViewById(R.id.searchResultContainer);

        btnSearch.setOnClickListener(v->performSearch());
        /*listViewResults.setOnItemClickListener((parent,view,position,id)->{
            try{
                JSONObject obj=searchResults.getJSONObject(position);
                String barcode=obj.optString("barcode");

                Intent intent=new Intent(ManualSearchActivity.this, ScannerActivity.class);
                intent.putExtra("manual_barcode",barcode);
                startActivity(intent);

            }catch (Exception e){
                e.printStackTrace();
            }
        });*/
    }
    private void performSearch() {
        String query = editTextProductName.getText().toString().trim();
        if (query.isEmpty()) {
            Toast.makeText(this, "Please enter a product name", Toast.LENGTH_SHORT).show();
            return;
        }

        String url = Constants.BASE_URL + "/manual_search?query=" + query;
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
                        searchResultsContainer.removeAllViews();

                        if (array.length() == 0) {
                            Toast.makeText(ManualSearchActivity.this, "No results found", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        for (int i = 0; i < array.length(); i++) {
                            try {
                                JSONObject obj = array.getJSONObject(i);
                                String name = obj.optString("name");
                                String imgUrl = obj.optString("product_img");
                                String barcode = obj.optString("barcode");

                                LinearLayout itemLayout = new LinearLayout(ManualSearchActivity.this);
                                itemLayout.setOrientation(LinearLayout.HORIZONTAL);
                                itemLayout.setPadding(0, 16, 0, 16);

                                ImageView imageView = new ImageView(ManualSearchActivity.this);
                                imageView.setLayoutParams(new LinearLayout.LayoutParams(150, 150));
                                Glide.with(ManualSearchActivity.this).load(imgUrl).into(imageView);

                                TextView nameView = new TextView(ManualSearchActivity.this);
                                nameView.setText(name);
                                nameView.setPadding(24, 0, 0, 0);
                                nameView.setTextSize(14f);

                                itemLayout.addView(imageView);
                                itemLayout.addView(nameView);

                                itemLayout.setOnClickListener(v -> {
                                    Intent intent = new Intent(ManualSearchActivity.this, ScannerActivity.class);
                                    intent.putExtra("manual_barcode", barcode);
                                    startActivity(intent);
                                });

                                searchResultsContainer.addView(itemLayout);
                            } catch (JSONException e) {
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

}
