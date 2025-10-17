package com.example.licenta_test_2;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class CompareActivity extends AppCompatActivity {

    private ImageView productImage1, productImage2;
    private TextView productName1, productName2;
    private TableLayout ingredientsTable, pricesTable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_compare);

        productImage1 = findViewById(R.id.product_image_1);
        productImage2 = findViewById(R.id.product_image_2);
        productName1 = findViewById(R.id.product_name_1);
        productName2 = findViewById(R.id.product_name_2);
        ingredientsTable = findViewById(R.id.ingredientsTable);
        pricesTable = findViewById(R.id.pricesTable);

        ArrayList<String> barcodes = getIntent().getStringArrayListExtra("barcodes");
        if (barcodes == null || barcodes.size() != 2) {
            Toast.makeText(this, "Need 2 products to compare", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        fetchComparisonData(barcodes);
    }

    private void fetchComparisonData(ArrayList<String> barcodes) {
        try {
            JSONObject json = new JSONObject();
            JSONArray barcodeArray = new JSONArray(barcodes);
            json.put("barcodes", barcodeArray);

            OkHttpClient client = new OkHttpClient();
            RequestBody body = RequestBody.create(json.toString(), MediaType.parse("application/json"));
            Request request = new Request.Builder()
                    .url(Constants.BASE_URL + "/compare")
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                public void onFailure(Call call, IOException e) {
                    runOnUiThread(() ->
                            Toast.makeText(CompareActivity.this, "Network error", Toast.LENGTH_SHORT).show()
                    );
                }

                public void onResponse(Call call, Response response) throws IOException {
                    if (response.isSuccessful()) {
                        try {
                            JSONObject result = new JSONObject(response.body().string());

                            JSONArray products = result.getJSONArray("products");
                            JSONArray ingredients = result.getJSONArray("ingredients_comparison");
                            JSONArray prices = result.getJSONArray("prices_comparison");

                            if (products.length() == 2) {
                                JSONObject prod1 = products.getJSONObject(0);
                                JSONObject prod2 = products.getJSONObject(1);

                                String name1 = prod1.optString("product_name", "Product 1");
                                String name2 = prod2.optString("product_name", "Product 2");

                                String img1 = prod1.optString("image_url", "");
                                String img2 = prod2.optString("image_url", "");

                                runOnUiThread(() -> {
                                    productName1.setText(name1);
                                    productName2.setText(name2);

                                    Glide.with(CompareActivity.this)
                                            .load(img1)
                                            .placeholder(R.drawable.placeholder_image)
                                            .into(productImage1);

                                    Glide.with(CompareActivity.this)
                                            .load(img2)
                                            .placeholder(R.drawable.placeholder_image)
                                            .into(productImage2);

                                    buildIngredientsTable(ingredients,name1,name2);
                                    buildPricesTable(prices,name1,name2);
                                });
                            }

                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void buildIngredientsTable(JSONArray data,String name1,String name2) {
        ingredientsTable.removeAllViews();
        addTableHeader(ingredientsTable, "Ingredient", name1, name2);

        for (int i = 0; i < data.length(); i++) {
            try {
                JSONObject row = data.getJSONObject(i);
                addTableRow(ingredientsTable,
                        row.getString("ingredient"),
                        row.getString("product_1"),
                        row.getString("product_2"));
            } catch (Exception ignored) {}
        }
    }

    private void buildPricesTable(JSONArray data,String name1, String name2) {
        pricesTable.removeAllViews();
        addTableHeader(pricesTable, "Store", name1, name2);

        for (int i = 0; i < data.length(); i++) {
            try {
                JSONObject row = data.getJSONObject(i);
                addTableRow(pricesTable,
                        row.getString("store"),
                        row.getString("product_1"),
                        row.getString("product_2"));
            } catch (Exception ignored) {}
        }
    }

    private void addTableHeader(TableLayout table, String col1, String col2, String col3) {
        TableRow header = new TableRow(this);
        header.addView(makeText(col1, true));
        header.addView(makeText(col2, true));
        header.addView(makeText(col3, true));
        table.addView(header);
    }

    private void addTableRow(TableLayout table, String col1, String col2, String col3) {
        TableRow row = new TableRow(this);
        row.addView(makeText(col1, false));
        row.addView(makeText(col2, false));
        row.addView(makeText(col3, false));
        table.addView(row);
    }

    private TextView makeText(String text, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.BLACK);
        tv.setPadding(16, 12, 16, 12);
        tv.setTextSize(14);
        tv.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        tv.setBackgroundResource(R.drawable.cell_border);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }


}

