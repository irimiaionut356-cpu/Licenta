package com.example.licenta_test_2;

import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import com.google.android.material.snackbar.Snackbar;

public class ReportPriceActivity extends AppCompatActivity {

    private Spinner storeSpinner;
    private TextView currentPriceText;
    private EditText newPriceInput;
    private Button submitButton;

    private int productId;
    private int accountId;
    private List<StorePrice> storePrices = new ArrayList<>();
    private int selectedStoreId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reportprice);

        storeSpinner = findViewById(R.id.store_spinner);
        currentPriceText = findViewById(R.id.current_price_text);
        newPriceInput = findViewById(R.id.new_price_input);
        submitButton = findViewById(R.id.btn_submit_price);

        productId = getIntent().getIntExtra("product_id", -1);
        accountId = getIntent().getIntExtra("account_id", -1);

        loadStoresAndPrices();

        storeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                StorePrice selected = storePrices.get(position);
                selectedStoreId = selected.getStoreId();
                double price = selected.getPrice();
                currentPriceText.setText(
                        price == -1 ? "Current Price: -" : "Current Price: " + price
                );
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });


        submitButton.setOnClickListener(v -> submitNewPrice());
    }

    private void loadStoresAndPrices() {

        OkHttpClient client = new OkHttpClient();
        String url = Constants.BASE_URL + "/all_stores/" + getIntent().getStringExtra("barcode");

        Request request = new Request.Builder().url(url).build();

        client.newCall(request).enqueue(new Callback() {
            @Override public void onFailure(Call call, IOException e) {
                e.printStackTrace();
            }

            @Override public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) return;
                String body = response.body().string();
                runOnUiThread(() -> {
                    try {
                        JSONArray array = new JSONArray(body);
                        for (int i = 0; i < array.length(); i++) {
                            JSONObject obj = array.getJSONObject(i);
                            int storeId = obj.getInt("store_id");
                            String storeName = obj.getString("store_name");
                            double price = obj.isNull("value") ? -1 : obj.getDouble("value");
                            storePrices.add(new StorePrice(storeId, storeName, price));
                        }
                        List<String> storeNames = new ArrayList<>();
                        for (StorePrice sp : storePrices) storeNames.add(sp.getStoreName());
                        ArrayAdapter<String> adapter = new ArrayAdapter<>(ReportPriceActivity.this, android.R.layout.simple_spinner_dropdown_item, storeNames);
                        storeSpinner.setAdapter(adapter);
                    } catch (JSONException e) {
                        e.printStackTrace();
                    }
                });
            }
        });
    }

    private void submitNewPrice() {
        String priceStr = newPriceInput.getText().toString().trim();
        if (priceStr.isEmpty()) {
            newPriceInput.setError("Enter a price");
            return;
        }
        double priceval;
        try{
            priceval=Double.parseDouble(priceStr);
            if(priceval<=0){
                newPriceInput.setError("Price must be greater than zero");
                return;
            }

        }catch (NumberFormatException e){
            newPriceInput.setError("Invalid number format");
            return;
        }

        OkHttpClient client = new OkHttpClient();
        JSONObject json = new JSONObject();
        try {
            json.put("product_id", productId);
            json.put("store_id", selectedStoreId);
            json.put("account_id", accountId);
            json.put("reported_price", Double.parseDouble(priceStr));
        } catch (JSONException e) {
            e.printStackTrace();
        }

        RequestBody body = RequestBody.create(json.toString(), MediaType.parse("application/json"));
        Request request = new Request.Builder()
                .url(Constants.BASE_URL+"/report_price")
                .post(body)
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override public void onFailure(Call call, IOException e) {
                e.printStackTrace();
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBodyStr = response.body().string();

                runOnUiThread(() -> {
                    if (response.isSuccessful()) {
                        Toast.makeText(ReportPriceActivity.this, "Price submitted!", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        try {
                            JSONObject errorJson = new JSONObject(responseBodyStr);
                            String errorMsg = errorJson.optString("error", "Unknown error");
                            Snackbar.make(findViewById(android.R.id.content), errorMsg, Snackbar.LENGTH_LONG).show();
                        } catch (Exception e) {
                            e.printStackTrace();
                            Toast.makeText(ReportPriceActivity.this, "Something went wrong", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }


        });
    }

     static class StorePrice {
        private final int storeId;
        private final String storeName;
        private final double price;

        public StorePrice(int storeId, String storeName, double price) {
            this.storeId = storeId;
            this.storeName = storeName;
            this.price = price;
        }

        public int getStoreId() { return storeId; }
        public String getStoreName() { return storeName; }
        public double getPrice() { return price; }
    }
}

