package com.example.licenta_test_2;

import java.util.ArrayList;

public class ComparisonManager {
    private static final ArrayList<String> selectedBarcodes = new ArrayList<>();

    public static void addProduct(String barcode) {
        if (selectedBarcodes.contains(barcode)) return;
        if (selectedBarcodes.size() >= 2) selectedBarcodes.remove(0);
        selectedBarcodes.add(barcode);
    }

    public static void removeProduct(String barcode) {
        selectedBarcodes.remove(barcode);
    }

    public static boolean isSelected(String barcode) {
        return selectedBarcodes.contains(barcode);
    }

    public static ArrayList<String> getSelected() {
        return new ArrayList<>(selectedBarcodes);
    }

    public static void clear() {
        selectedBarcodes.clear();
    }

    public static boolean isFull() {
        return selectedBarcodes.size() == 2;
    }
}
