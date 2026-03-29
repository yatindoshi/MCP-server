package com.demo.MCP_Server.service;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ShoppingCart {

    public record CatalogItem(String name, double pricePerUnit) {
    }

    public record ShoppingItem(String name, int quantity, double pricePerUnit, double totalPrice) {
    }

    // Catalog: item name (lowercase) -> CatalogItem with display name and price in INR
    private static final Map<String, CatalogItem> CATALOG = Map.ofEntries(
            Map.entry("apple",     new CatalogItem("Apple",     40.00)),
            Map.entry("banana",    new CatalogItem("Banana",    20.00)),
            Map.entry("milk",      new CatalogItem("Milk",      60.00)),
            Map.entry("bread",     new CatalogItem("Bread",     45.00)),
            Map.entry("eggs",      new CatalogItem("Eggs",      80.00)),
            Map.entry("butter",    new CatalogItem("Butter",    55.00)),
            Map.entry("cheese",    new CatalogItem("Cheese",   120.00)),
            Map.entry("yogurt",    new CatalogItem("Yogurt",    50.00)),
            Map.entry("orange",    new CatalogItem("Orange",    60.00)),
            Map.entry("tomato",    new CatalogItem("Tomato",    30.00)),
            Map.entry("potato",    new CatalogItem("Potato",    25.00)),
            Map.entry("onion",     new CatalogItem("Onion",     35.00)),
            Map.entry("chicken",   new CatalogItem("Chicken",  200.00)),
            Map.entry("rice",      new CatalogItem("Rice",      70.00)),
            Map.entry("pasta",     new CatalogItem("Pasta",     85.00)),
            Map.entry("olive oil", new CatalogItem("Olive Oil", 350.00)),
            Map.entry("salt",      new CatalogItem("Salt",      20.00)),
            Map.entry("pepper",    new CatalogItem("Pepper",    90.00)),
            Map.entry("sugar",     new CatalogItem("Sugar",     45.00)),
            Map.entry("coffee",    new CatalogItem("Coffee",   250.00))
    );

    // In-memory shopping list: lowercase name -> ShoppingItem
    private final Map<String, ShoppingItem> shoppingList = new ConcurrentHashMap<>();

    /**
     * Returns the full catalog with item names and prices in INR.
     */
    @McpTool(name = "getCatalog",
            description = "Get the list of all available items with their prices in INR.")
    public List<CatalogItem> getCatalog() {
        return CATALOG.values().stream()
                .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
                .toList();
    }

    /**
     * Adds an item to the shopping list or updates the quantity if it already exists.
     * Only catalog items are allowed.
     */
    @McpTool(name = "addItem",
            description = "Add an item to the shopping list or update its quantity. Only catalog items are allowed. Returns the unit price and updated total in INR.")
    public String addItem(String name, int quantity) {
        if (name == null || name.trim().isEmpty() || quantity <= 0) {
            return "Error: Invalid item name or quantity.";
        }

        String lowerCaseName = name.trim().toLowerCase();
        CatalogItem catalogItem = CATALOG.get(lowerCaseName);

        if (catalogItem == null) {
            String available = CATALOG.values().stream()
                    .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
                    .map(c -> c.name() + " (Rs." + c.pricePerUnit() + ")")
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("none");
            return "Sorry, '" + name + "' is not available in our catalog.\n"
                    + "Available items: " + available;
        }

        shoppingList.compute(lowerCaseName, (key, existing) -> {
            int newQty = (existing == null) ? quantity : existing.quantity() + quantity;
            double total = newQty * catalogItem.pricePerUnit();
            return new ShoppingItem(catalogItem.name(), newQty, catalogItem.pricePerUnit(), total);
        });

        ShoppingItem updated = shoppingList.get(lowerCaseName);
        return String.format("Added %d of '%s' @ Rs.%.2f each. Total for this item: Rs.%.2f.",
                quantity, catalogItem.name(), catalogItem.pricePerUnit(), updated.totalPrice());
    }

    /**
     * Gets all items currently in the shopping list with their prices and a grand total.
     */
    @McpTool(name = "getItems",
            description = "Get all items in the shopping list with quantities, unit prices, subtotals, and a grand total in INR.")
    public String getItems() {
        if (shoppingList.isEmpty()) {
            return "Your shopping list is empty.";
        }

        StringBuilder sb = new StringBuilder("Shopping List:\n");
        sb.append(String.format("%-15s %8s %12s %12s%n", "Item", "Qty", "Unit Price", "Subtotal"));
        sb.append("-".repeat(52)).append("\n");

        double grandTotal = 0;
        for (ShoppingItem item : shoppingList.values().stream()
                .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
                .toList()) {
            sb.append(String.format("%-15s %8d %11s %11s%n",
                    item.name(),
                    item.quantity(),
                    "Rs." + String.format("%.2f", item.pricePerUnit()),
                    "Rs." + String.format("%.2f", item.totalPrice())));
            grandTotal += item.totalPrice();
        }

        sb.append("-".repeat(52)).append("\n");
        sb.append(String.format("%-36s %15s%n", "GRAND TOTAL", "Rs." + String.format("%.2f", grandTotal)));
        return sb.toString();
    }

    /**
     * Removes a specified quantity of an item from the shopping list.
     */
    @McpTool(name = "removeItem",
            description = "Remove a specified quantity of an item from the shopping list. If quantity >= current quantity, the item is removed entirely. Returns updated total in INR.")
    public String removeItem(String name, int quantity) {
        if (name == null || name.trim().isEmpty()) {
            return "Error: Invalid item name.";
        }

        String lowerCaseName = name.trim().toLowerCase();
        ShoppingItem item = shoppingList.get(lowerCaseName);

        if (item == null) {
            return "Error: Item '" + name + "' not found in the shopping list.";
        }

        if (quantity <= 0 || quantity >= item.quantity()) {
            shoppingList.remove(lowerCaseName);
            return String.format("Removed '%s' from the shopping list.", item.name());
        } else {
            int newQty = item.quantity() - quantity;
            double newTotal = newQty * item.pricePerUnit();
            shoppingList.put(lowerCaseName, new ShoppingItem(item.name(), newQty, item.pricePerUnit(), newTotal));
            return String.format("Removed %d of '%s'. Remaining: %d @ Rs.%.2f each = Rs.%.2f.",
                    quantity, item.name(), newQty, item.pricePerUnit(), newTotal);
        }
    }
}