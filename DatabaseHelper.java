package com.example.licenta_test_2;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;

import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.File;
import java.io.IOException;

public class DatabaseHelper {

    private Context context;
    private String DB_NAME = "products.db";
    private String DB_PATH;

    public DatabaseHelper(Context context) {
        this.context = context;
        DB_PATH = context.getDatabasePath(DB_NAME).getPath();
        copyDatabase();
    }

    private void copyDatabase() {
        File dbFile = new File(DB_PATH);
        if (!dbFile.exists()) {
            try {
                InputStream is = context.getAssets().open(DB_NAME);
                File folder = new File(dbFile.getParent());
                if (!folder.exists()) folder.mkdirs();
                OutputStream os = new FileOutputStream(DB_PATH);
                byte[] buffer = new byte[1024];
                int length;
                while ((length = is.read(buffer)) > 0) {
                    os.write(buffer, 0, length);
                }
                os.flush();
                os.close();
                is.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public String getImagePathForBarcode(String barcode) {
        SQLiteDatabase db = null;
        String imagePath = null;

        try {
            db = SQLiteDatabase.openDatabase(DB_PATH, null, SQLiteDatabase.OPEN_READONLY);
            Cursor cursor = db.rawQuery("SELECT image_path FROM products WHERE barcode = ?", new String[]{barcode});

            if (cursor.moveToFirst()) {
                imagePath = cursor.getString(0);
            }
            cursor.close();
        } catch (SQLiteException e) {
            e.printStackTrace();
        } finally {
            if (db != null) db.close();
        }

        return imagePath;
    }
}
