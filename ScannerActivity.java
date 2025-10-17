package com.example.licenta_test_2;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class ScannerActivity extends AppCompatActivity {
    Button btn_scan, launchCompareBtn,reportPriceButton;
    ImageButton favoriteButton,compareButton, clearCompareBtn;
    boolean isFavorite = false;
    boolean isInComparison=false;
    int currentProductId = -1;
    ImageView productImage, compareImg1,compareImg2;
    TextView productNameText, ingredientsText;
    OkHttpClient client = new OkHttpClient();
    LinearLayout recommendationContainer, modeButtonLayout,pricesContainer;
    TextView recommendedTitle,modePrompt,pricesTitle;
    String selectedMode="overall";
    String scannedBarcode="";
    Map<String, Button> modeButtons=new HashMap<>();
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scanner);

        productImage = findViewById(R.id.product_image);
        productNameText = findViewById(R.id.product_name_text);
        ingredientsText = findViewById(R.id.ingredients_text);
        btn_scan = findViewById(R.id.btn_scan);
        recommendedTitle = findViewById(R.id.recommended_title);
        recommendationContainer = findViewById(R.id.recommendation_container);
        modeButtonLayout=findViewById(R.id.mode_button_layout);
        modePrompt=findViewById(R.id.mode_prompt);
        pricesTitle=findViewById(R.id.prices_title);
        pricesContainer=findViewById(R.id.prices_container);
        favoriteButton = findViewById(R.id.favorite_button);
        favoriteButton.setOnClickListener(v -> toggleFavorite());
        compareButton = findViewById(R.id.compare_button);
        compareButton.setOnClickListener(v -> toggleCompare());
        compareButton.setVisibility(View.GONE);
        reportPriceButton=findViewById(R.id.btn_report_price);
        reportPriceButton.setVisibility(View.GONE);
        compareImg1=findViewById(R.id.compare_img_1);
        compareImg2=findViewById(R.id.compare_img_2);
        launchCompareBtn=findViewById(R.id.btn_launch_compare);
        launchCompareBtn.setOnClickListener(v -> {
            ArrayList<String> barcodes = ComparisonManager.getSelected();
            if (barcodes.size() != 2) {
                Toast.makeText(this, "Select 2 products first", Toast.LENGTH_SHORT).show();
                return;
            }

            String url1 = Constants.BASE_URL + "/product/" + barcodes.get(0);
            String url2 = Constants.BASE_URL + "/product/" + barcodes.get(1);

            Request request1 = new Request.Builder().url(url1).build();
            Request request2 = new Request.Builder().url(url2).build();


            client.newCall(request1).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    runOnUiThread(() -> Toast.makeText(ScannerActivity.this, "Failed to fetch product 1", Toast.LENGTH_SHORT).show());
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    if (!response.isSuccessful()) {
                        runOnUiThread(() -> Toast.makeText(ScannerActivity.this, "Error fetching product 1", Toast.LENGTH_SHORT).show());
                        return;
                    }

                    String body1 = response.body().string();
                    try {
                        JSONObject obj1 = new JSONObject(body1);
                        String category1 = obj1.optString("category", "");


                        client.newCall(request2).enqueue(new Callback() {
                            @Override
                            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                                runOnUiThread(() -> Toast.makeText(ScannerActivity.this, "Failed to fetch product 2", Toast.LENGTH_SHORT).show());
                            }

                            @Override
                            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                                if (!response.isSuccessful()) {
                                    runOnUiThread(() -> Toast.makeText(ScannerActivity.this, "Error fetching product 2", Toast.LENGTH_SHORT).show());
                                    return;
                                }

                                String body2 = response.body().string();
                                try {
                                    JSONObject obj2 = new JSONObject(body2);
                                    String category2 = obj2.optString("category", "");

                                    runOnUiThread(() -> {
                                        if (category1.equals("") || category2.equals("")) {
                                            Toast.makeText(ScannerActivity.this, "Could not retrieve categories.", Toast.LENGTH_SHORT).show();
                                            return;
                                        }

                                        if (category1.equals(category2)) {

                                            Intent intent = new Intent(ScannerActivity.this, CompareActivity.class);
                                            intent.putStringArrayListExtra("barcodes", barcodes);
                                            startActivity(intent);
                                        } else {

                                            new AlertDialog.Builder(ScannerActivity.this)
                                                    .setTitle("Cannot Compare")
                                                    .setMessage("Products are from different categories and cannot be compared.")
                                                    .setPositiveButton("OK", null)
                                                    .show();
                                        }
                                    });

                                } catch (JSONException e) {
                                    e.printStackTrace();
                                    runOnUiThread(() -> Toast.makeText(ScannerActivity.this, "Error parsing product 2", Toast.LENGTH_SHORT).show());
                                }
                            }
                        });

                    } catch (JSONException e) {
                        e.printStackTrace();
                        runOnUiThread(() -> Toast.makeText(ScannerActivity.this, "Error parsing product 1", Toast.LENGTH_SHORT).show());
                    }
                }
            });
        });


        clearCompareBtn = findViewById(R.id.btn_clear_compare);
        clearCompareBtn.setOnClickListener(v -> {
            ComparisonManager.clear();
            isInComparison = false;
            updateCompareIcon();
            updateComparisonOverlay();
        });
        reportPriceButton.setOnClickListener(v -> {
            SharedPreferences prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
            int accountId = prefs.getInt("account_id", -1);
            if (accountId == -1) {
                Toast.makeText(this, "Please log in to report a price.", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(ScannerActivity.this, ReportPriceActivity.class);
            intent.putExtra("product_id", currentProductId);
            intent.putExtra("barcode", scannedBarcode);
            intent.putExtra("account_id", accountId);
            startActivity(intent);
        });



        updateComparisonOverlay();
        String[] modes={"overall","ingredients","name","price"};
        String[] labels={"Overall","Ingredients","Name","Price"};
        for(int i=0;i<modes.length;i++){
            String mode=modes[i];
            Button btn=new Button(this);
            btn.setText(labels[i]);
            btn.setTag(mode);
            btn.setBackgroundResource(R.drawable.button_unselected);
            btn.setTextColor(Color.BLACK);
            btn.setPadding(30,10,30,10);
            btn.setOnClickListener(v->{
                selectedMode=mode;
                updateModeButtons(mode);
                fetchRecommendations(scannedBarcode);
            });
            modeButtonLayout.addView(btn);
            modeButtons.put(mode,btn);
        }
        Intent intent=getIntent();
        if(intent.hasExtra("manual_barcode")){
            String barcode=intent.getStringExtra("manual_barcode");
            fetchProductData(barcode);
        }

        btn_scan.setOnClickListener(v -> scanCode());
    }
    private void updateModeButtons(String selected){
        for(Map.Entry<String, Button> entry: modeButtons.entrySet()){
            if(entry.getKey().equals(selected)){
                entry.getValue().setBackgroundResource(R.drawable.button_selected);
                entry.getValue().setTextColor(Color.WHITE);
            }
            else{
                entry.getValue().setBackgroundResource(R.drawable.button_unselected);
                entry.getValue().setTextColor(Color.BLACK);
            }
        }
    }

    private void scanCode() {
        ScanOptions options = new ScanOptions();
        options.setPrompt("Volume up to flash on!");
        options.setBeepEnabled(true);
        options.setOrientationLocked(true);
        options.setCaptureActivity(CaptureAct.class);
        barLauncher.launch(options);
    }

    ActivityResultLauncher<ScanOptions> barLauncher = registerForActivityResult(new ScanContract(), result -> {
        if (result.getContents() != null) {
            String barcode = result.getContents();
            fetchProductData(barcode);
        }
    });

    private void fetchProductData(String barcode) {
        SharedPreferences prefs=getSharedPreferences("MyPrefs",MODE_PRIVATE);
        int accountId=prefs.getInt("account_id",-1);

        String url =Constants.BASE_URL +"/product/" + barcode;
        if(accountId!=-1){
            url+="?account_id="+accountId;
        }
        Request request = new Request.Builder()
                .url(url)
                .addHeader("User-Agent", "Mozilla/5.0")
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e("API_ERROR", "Network error: " + e.toString());
                runOnUiThread(() -> Toast.makeText(ScannerActivity.this, "Failed to fetch data!", Toast.LENGTH_SHORT).show());
            }

            @Override

            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    String errorMessage = "Server error!";
                    if (response.code() == 404) {
                        errorMessage = "Product not found in the database.";
                    }
                    String finalErrorMessage = errorMessage;
                    runOnUiThread(() -> Toast.makeText(ScannerActivity.this, finalErrorMessage, Toast.LENGTH_SHORT).show());
                    return;
                }


                try {
                    String responseBody = response.body().string();
                    JSONObject product = new JSONObject(responseBody);
                    currentProductId = product.optInt("product_id", -1);
                    isInComparison = ComparisonManager.isSelected(barcode);
                    updateCompareIcon();
                    String name = product.optString("product_name", "").isEmpty() ? "Name not available" : product.optString("product_name");
                    String ingredientsSummary = product.optString("ingredients_text", "").isEmpty() ? "Ingredients not available" : product.optString("ingredients_text");
                    String imageUrl = product.optString("image_url", "");


                    runOnUiThread(() -> {
                        compareButton.setVisibility(View.VISIBLE);
                        reportPriceButton.setVisibility(View.VISIBLE);
                        if (accountId != -1) {
                            favoriteButton.setVisibility(View.VISIBLE);
                            String checkUrl = Constants.BASE_URL + "/favorites/" + accountId;
                            Request checkRequest = new Request.Builder().url(checkUrl).build();

                            client.newCall(checkRequest).enqueue(new Callback() {
                                @Override
                                public void onFailure(Call call, IOException e) {
                                    e.printStackTrace();
                                }

                                @Override
                                public void onResponse(Call call, Response response) throws IOException {
                                    if (!response.isSuccessful()) return;
                                    try {
                                        JSONArray favoritesArray = new JSONArray(response.body().string());
                                        boolean found = false;
                                        for (int i = 0; i < favoritesArray.length(); i++) {
                                            JSONObject obj = favoritesArray.getJSONObject(i);
                                            String favBarcode = obj.optString("barcode");
                                            if (favBarcode.equals(barcode)) {
                                                found = true;
                                                break;
                                            }
                                        }
                                        isFavorite = found;
                                        runOnUiThread(() -> {
                                            favoriteButton.setImageResource(
                                                    isFavorite ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline
                                            );
                                        });

                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                }
                            });
                        } else {
                            favoriteButton.setVisibility(View.GONE);
                        }

                        productNameText.setText("Name: " + name);
                        ingredientsText.setText("Ingredients:\n" + ingredientsSummary);

                        if (!imageUrl.isEmpty()) {
                            Glide.with(ScannerActivity.this)
                                    .load(imageUrl)
                                    .into(productImage);
                        } else {
                            productImage.setImageResource(R.drawable.placeholder_image);
                        }

                        modePrompt.setVisibility(View.VISIBLE);
                        findViewById(R.id.mode_scroll).setVisibility(View.VISIBLE);
                        scannedBarcode=barcode;
                        updateModeButtons("overall");
                        selectedMode="overall";
                        fetchPrices(barcode);
                        fetchRecommendations(barcode);
                    });

                } catch (Exception e) {
                    e.printStackTrace();
                    runOnUiThread(() -> Toast.makeText(ScannerActivity.this, "Error parsing data", Toast.LENGTH_SHORT).show());
                }
            }

        });
    }
    private void fetchRecommendations(String barcode) {
        String url = Constants.BASE_URL +"/recommend/" + barcode+"?mode="+selectedMode;

        Request request = new Request.Builder()
                .url(url)
                .build();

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
                    Log.e("RECOMMEND_RESPONSE", responseStr);

                    if (!responseStr.trim().startsWith("[")) {
                        Log.e("RECOMMEND_ERROR", "Response is not a JSON array. Skipping.");
                        return;
                    }

                    JSONArray array = new JSONArray(responseStr);


                    runOnUiThread(() -> {
                        recommendationContainer.removeAllViews();
                        TextView noRecommendationsText = findViewById(R.id.no_recommendations_text);
                        recommendedTitle.setVisibility(View.VISIBLE);
                        recommendationContainer.setVisibility(View.VISIBLE);
                        noRecommendationsText.setVisibility(View.GONE);
                        if (array.length() > 0) {
                            recommendedTitle.setVisibility(View.VISIBLE);
                            recommendationContainer.setVisibility(View.VISIBLE);
                        } else {
                            recommendationContainer.removeAllViews();
                            noRecommendationsText.setVisibility(View.VISIBLE);
                        }

                        for (int i = 0; i < Math.min(array.length(), 5); i++) {
                            try {
                                JSONObject obj = array.getJSONObject(i);
                                String name = obj.optString("name");
                                String imgUrl = obj.optString("product_img");
                                String recBarcode = obj.optString("barcode");
                                String priceValue=obj.optString("price","");


                                LinearLayout itemLayout = new LinearLayout(ScannerActivity.this);
                                itemLayout.setOrientation(LinearLayout.HORIZONTAL);
                                itemLayout.setPadding(0, 16, 0, 16);

                                ImageView imageView = new ImageView(ScannerActivity.this);
                                imageView.setLayoutParams(new LinearLayout.LayoutParams(150, 150));

                                Glide.with(ScannerActivity.this)
                                        .load(imgUrl)
                                        .into(imageView);

                                TextView nameView = new TextView(ScannerActivity.this);
                                nameView.setText(name+(!priceValue.isEmpty() ? " - "+priceValue+" lei":""));
                                nameView.setPadding(24, 0, 0, 0);
                                nameView.setTextSize(14f);

                                itemLayout.addView(imageView);
                                itemLayout.addView(nameView);


                                itemLayout.setOnClickListener(v -> fetchProductData(recBarcode));

                                recommendationContainer.addView(itemLayout);
                            }catch(JSONException e) {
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
    private void fetchPrices(String barcode){
        String url=Constants.BASE_URL+"/prices/"+barcode;
        Request request=new Request.Builder()
                .url(url)
                .build();
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure( Call call, IOException e) {
                e.printStackTrace();
            }

            @Override
            public void onResponse( Call call, Response response) throws IOException {
                if(!response.isSuccessful())return;
                try{
                    String responseStr=response.body().string();
                    JSONArray array=new JSONArray(responseStr);
                    runOnUiThread(()->{
                        pricesContainer.removeAllViews();
                        TextView noPricesText = findViewById(R.id.no_prices_text);
                        pricesTitle.setVisibility(View.VISIBLE);
                        pricesContainer.setVisibility(View.VISIBLE);
                        noPricesText.setVisibility(View.GONE);
                        if(array.length()>0){
                            pricesTitle.setVisibility(View.VISIBLE);
                            pricesContainer.setVisibility(View.VISIBLE);
                        }else{
                            pricesContainer.removeAllViews();
                            noPricesText.setVisibility(View.VISIBLE);
                        }
                        for(int i=0;i<array.length();i++){
                            try {
                                JSONObject obj = array.getJSONObject(i);
                                String storeName = obj.optString("store_name");
                                String storeImg = Constants.BASE_URL + obj.optString("store_img");
                                String value = obj.optString("value");
                                String lastUpdate = obj.optString("last_update");

                                LinearLayout priceItem = new LinearLayout(ScannerActivity.this);
                                priceItem.setOrientation(LinearLayout.HORIZONTAL);
                                priceItem.setPadding(0, 12, 0, 12);

                                ImageView storeLogo = new ImageView(ScannerActivity.this);
                                storeLogo.setLayoutParams(new LinearLayout.LayoutParams(100, 100));
                                Glide.with(ScannerActivity.this).load(storeImg).into(storeLogo);

                                TextView details = new TextView(ScannerActivity.this);
                                details.setText(storeName + ":" + value + " lei\nUpdated: " + lastUpdate);
                                details.setPadding(20, 0, 0, 0);
                                details.setTextSize(14f);

                                priceItem.addView(storeLogo);
                                priceItem.addView(details);
                                pricesContainer.addView(priceItem);
                            }catch (JSONException e){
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
    private void toggleFavorite() {


        SharedPreferences prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
        int accountId = prefs.getInt("account_id", -1);
        if (accountId == -1) return;
        if (isFavorite){
            String url=Constants.BASE_URL+"/favorites/remove?product_id="+currentProductId+"&account_id="+accountId;
            Request request = new Request.Builder()
                    .url(url)
                    .delete()
                    .build();
            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure( Call call, IOException e) {
                    e.printStackTrace();
                }

                @Override
                public void onResponse( Call call, Response response) throws IOException {
                    if(response.isSuccessful()){
                        isFavorite=false;
                        runOnUiThread(()->favoriteButton.setImageResource(R.drawable.ic_heart_outline));

                    }
                }
            });
        }else{


        JSONObject body = new JSONObject();
        try {
            body.put("product_id", currentProductId);
            body.put("account_id", accountId);
        } catch (Exception e) {
            e.printStackTrace();
            return;
        }

        Request request = new Request.Builder()
                .url(Constants.BASE_URL + "/favorites/add")
                .post(okhttp3.RequestBody.create(
                        body.toString(),
                        okhttp3.MediaType.parse("application/json")
                ))
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                e.printStackTrace();
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    isFavorite = true;
                    runOnUiThread(() ->
                            favoriteButton.setImageResource(R.drawable.ic_heart_filled)
                    );
                } else {
                    String responseBody = response.body().string();
                    Log.e("FAVORITE_ADD_ERROR", responseBody);

                    runOnUiThread(() -> {
                        if (response.code() == 403 && responseBody.contains("Favorites limit")) {
                            Toast.makeText(ScannerActivity.this, "Favorites limit reached (20)", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(ScannerActivity.this, "Failed to add to favorites", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }

        });
    }
    }
    private void toggleCompare() {
        if (scannedBarcode == null || scannedBarcode.isEmpty()) return;

        if (isInComparison) {
            ComparisonManager.removeProduct(scannedBarcode);
            isInComparison = false;
        } else {
            ComparisonManager.addProduct(scannedBarcode);
            isInComparison = true;
        }

        updateCompareIcon();
        updateComparisonOverlay();
    }

    private void updateCompareIcon() {
        compareButton.setImageResource(
                isInComparison ? R.drawable.ic_compare_filled : R.drawable.ic_compare_outline
        );
    }
    private void updateComparisonOverlay() {
        ArrayList<String> selected = ComparisonManager.getSelected();

        if (selected.size() > 0) {
            fetchAndSetImage(selected.get(0), compareImg1);
        } else {
            compareImg1.setImageResource(R.drawable.placeholder_image);
        }

        if (selected.size() > 1) {
            fetchAndSetImage(selected.get(1), compareImg2);
        } else {
            compareImg2.setImageResource(R.drawable.placeholder_image);
        }

        launchCompareBtn.setEnabled(selected.size() == 2);
        launchCompareBtn.setAlpha(selected.size() == 2 ? 1f : 0.5f);
        findViewById(R.id.comparison_widget).setVisibility(
                selected.size() == 0 ? View.GONE : View.VISIBLE
        );

    }
    private void fetchAndSetImage(String barcode, ImageView target) {
        String url = Constants.BASE_URL + "/product/" + barcode;

        Request request = new Request.Builder().url(url).build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> target.setImageResource(R.drawable.placeholder_image));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                try {
                    JSONObject product = new JSONObject(response.body().string());
                    String imageUrl = product.optString("image_url", "");

                    runOnUiThread(() -> {
                        if (!imageUrl.isEmpty()) {
                            Glide.with(ScannerActivity.this)
                                    .load(imageUrl)
                                    .into(target);
                        } else {
                            target.setImageResource(R.drawable.placeholder_image);
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> target.setImageResource(R.drawable.placeholder_image));
                }
            }
        });
    }



}
