package com.luxeretail.inventory.config;

import com.luxeretail.inventory.model.InventoryItem;
import com.luxeretail.inventory.repository.InventoryRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Idempotently seeds LuxeRetail flash-sale grocery products on startup.
 * Preserves existing stock and prices on redeployment while backfilling missing catalog metadata.
 */
@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner seedInventory(InventoryRepository repository) {
        return args -> {
            List<InventoryItem> catalog = List.of(
                    new InventoryItem(
                            "RICE-KEERI-01",
                            "Keeri Samba Rice (5kg)",
                            new BigDecimal("1300.00"),
                            50,
                            "Aromatic Sri Lankan short-grain Keeri Samba rice ideal for daily meals and festive dishes.",
                            "Grains & Rice",
                            "5 kg",
                            "/images/rice-keeri.svg"),
                    new InventoryItem(
                            "RICE-NADU-02",
                            "White Nadu Rice (5kg)",
                            new BigDecimal("1150.00"),
                            35,
                            "Clean, fluffy Sri Lankan White Nadu rice milled for everyday household cooking.",
                            "Grains & Rice",
                            "5 kg",
                            "/images/rice-nadu.svg"),
                    new InventoryItem(
                            "RICE-KEKULU-03",
                            "Red Kekulu Rice (5kg)",
                            new BigDecimal("1050.00"),
                            100,
                            "Wholesome unpolished Sri Lankan Red Kekulu rice rich in fiber and natural flavor.",
                            "Grains & Rice",
                            "5 kg",
                            "/images/rice-kekulu.svg"),
                    new InventoryItem(
                            "LENTIL-RED-01",
                            "Red Lentils",
                            new BigDecimal("450.00"),
                            100,
                            "Quick-cooking split Mysore red lentils packed fresh for rich Sri Lankan dhal curries.",
                            "Pulses & Lentils",
                            "1 kg",
                            "/images/red-lentils.svg"),
                    new InventoryItem(
                            "TEA-CEYLON-02",
                            "Ceylon Black Tea",
                            new BigDecimal("850.00"),
                            80,
                            "Single-origin high-grown Ceylon BOPF black tea with brisk aroma and deep amber brew.",
                            "Beverages",
                            "200 g",
                            "/images/ceylon-tea.svg"),
                    new InventoryItem(
                            "OIL-COCO-03",
                            "Coconut Oil",
                            new BigDecimal("1100.00"),
                            60,
                            "Pure cold-pressed Sri Lankan white coconut oil for frying, tempering, and baking.",
                            "Cooking Essentials",
                            "1 L",
                            "/images/coconut-oil.svg"),
                    new InventoryItem(
                            "SUGAR-WHT-04",
                            "White Sugar",
                            new BigDecimal("320.00"),
                            100,
                            "Fine-crystal refined white cane sugar sealed for everyday tea, coffee, and desserts.",
                            "Pantry Staples",
                            "1 kg",
                            "/images/white-sugar.svg"),
                    new InventoryItem(
                            "FLOUR-WHT-05",
                            "Wheat Flour",
                            new BigDecimal("280.00"),
                            90,
                            "All-purpose sifted wheat flour suited for rotis, hoppers, bread, and pastries.",
                            "Pantry Staples",
                            "1 kg",
                            "/images/wheat-flour.svg"),
                    new InventoryItem(
                            "MILK-PWD-06",
                            "Milk Powder",
                            new BigDecimal("1200.00"),
                            75,
                            "Creamy instant full-cream milk powder fortified with vitamins A and D.",
                            "Dairy",
                            "400 g",
                            "/images/milk-powder.svg"),
                    new InventoryItem(
                            "GRAM-GRN-07",
                            "Green Gram",
                            new BigDecimal("480.00"),
                            80,
                            "Whole green mung beans graded for nutritious curries, kiribath sides, and sprouts.",
                            "Pulses & Lentils",
                            "500 g",
                            "/images/green-gram.svg"),
                    new InventoryItem(
                            "CHICK-PEA-08",
                            "Chickpeas",
                            new BigDecimal("420.00"),
                            85,
                            "Plump golden chickpeas rich in plant protein for traditional boiled kadala and curries.",
                            "Pulses & Lentils",
                            "500 g",
                            "/images/chickpeas.svg")
            );

            for (InventoryItem seed : catalog) {
                repository.findById(seed.getProductId()).ifPresentOrElse(existing -> {
                    boolean changed = false;
                    if (isBlank(existing.getDescription())) {
                        existing.setDescription(seed.getDescription());
                        changed = true;
                    }
                    if (isBlank(existing.getCategory())) {
                        existing.setCategory(seed.getCategory());
                        changed = true;
                    }
                    if (isBlank(existing.getPackageSize())) {
                        existing.setPackageSize(seed.getPackageSize());
                        changed = true;
                    }
                    if (isBlank(existing.getImageUrl())) {
                        existing.setImageUrl(seed.getImageUrl());
                        changed = true;
                    }
                    if (changed) {
                        repository.save(existing);
                    }
                }, () -> repository.save(seed));
            }
        };
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
