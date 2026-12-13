package com.wonkglorg.minecraft.shop.shop.transaction;

import com.wonkglorg.minecraft.shop.TestBase;
import static com.wonkglorg.minecraft.shop.util.ShopLogger.DEBUG;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.logging.Level;

/**
 * A lightweight, repeatable timing test for transaction validation.
 *
 * Run separately from the normal unit-test suite, for example:
 *   ./gradlew test --tests '*TransactionPerformanceTest' --info
 *
 * This is a diagnostic micro-benchmark, not a substitute for JMH or an
 * in-server profiler. It deliberately times canFulfill(), not inventory setup.
 */
@Tag("performance")
class TransactionPerformanceTest extends TestBase {

    private static final int WARMUP_ITERATIONS = 5_000;
    private static final int MEASURED_ITERATIONS = 25_000;

    @Test
    void benchmarkPlainItemTransactionValidation() {
        var buyer = createTransactionParty();
        var seller = createTransactionParty();

        buyer.addItem(createCurrencyStack(1), 32);
        seller.addItem(new ItemStack(Material.STONE), 32);

        var transaction = new ItemTransaction(
                buyer, seller, 1, 1.0,
                new ItemStack(Material.STONE), createCurrencyStack(1));

        benchmark("ItemTransaction / normal inventory", transaction);
    }

    @Test
    void benchmarkShulkerEnabledItemTransactionValidation() {
        var buyer = createShulkerParty();
        var seller = createShulkerParty();

        buyer.getInventory().setItem(0, createShulker(createCurrencyStack(32)));
        seller.getInventory().setItem(0, createShulker(new ItemStack(Material.STONE, 32)));

        var transaction = new ItemTransaction(
                buyer, seller, 1, 1.0,
                new ItemStack(Material.STONE), createCurrencyStack(1));

        benchmark("ItemTransaction / shulker contents", transaction);
    }

    @Test
    void benchmarkCurrencyConversionTransactionValidation() {
        var buyer = createShulkerParty();
        var seller = createShulkerParty();
        
        buyer.getInventory().setItem(0, createShulker(new ItemStack(Material.DIAMOND_BLOCK, 8)));
        seller.getInventory().setItem(0, createShulker(new ItemStack(Material.STONE, 32)));

        var transaction = new ItemCurrencyTransaction(
                buyer, seller, 1, 9.0,
                new ItemStack(Material.STONE), createCurrencyStack(1),
                itemConfigMock.getCurrencyDenominations());

        try {
            setAllowCondenseCurrencyTrades(true);
            assertSame(TransactionResult.OK, transaction.canFulfill());
            benchmark("ItemCurrencyTransaction / condensed currency", transaction);
        } finally {
            setAllowCondenseCurrencyTrades(false);
        }
    }

    private static void benchmark(String name, Transaction transaction) {
        logger.setLevel(Level.WARNING);
        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            assertSame(TransactionResult.OK, transaction.canFulfill());
        }
        
        int successfulChecks = 0;
        long start = System.nanoTime();
        for (int i = 0; i < MEASURED_ITERATIONS; i++) {
            TransactionResult result = transaction.canFulfill();
            if (result == TransactionResult.OK) {
                successfulChecks++;
            }
        }
        long elapsed = System.nanoTime() - start;

        if (successfulChecks != MEASURED_ITERATIONS) {
            throw new AssertionError("Expected every validation to succeed; succeeded "
                    + successfulChecks + " / " + MEASURED_ITERATIONS);
        }

        double nanosPerOperation = (double) elapsed / MEASURED_ITERATIONS;
        System.out.printf(
                "[TRANSACTION-PERF] %s: %d ops, %.2f ms total, %.2f us/op%n",
                name,
                MEASURED_ITERATIONS,
                elapsed / 1_000_000.0,
                nanosPerOperation / 1_000.0);
        logger.setLevel(DEBUG);
    }
}
