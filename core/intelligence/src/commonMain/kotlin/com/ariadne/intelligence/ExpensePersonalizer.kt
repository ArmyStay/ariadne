package com.ariadne.intelligence

import com.ariadne.model.MerchantMemory
import com.ariadne.store.SenseCorrection
import com.ariadne.store.Store

/**
 * Manages local user corrections without model retraining.
 *
 * Stored entirely within local database table `sense_correction`. Never transmits data.
 * Applies only to new suggestions — an expense already carrying an explicit user-chosen
 * category is never overridden.
 */
public class ExpensePersonalizer(
    private val store: Store,
    private val nowMillis: () -> Long = { 0L },
) {

    public suspend fun findCorrection(merchant: String?): SenseCorrection? {
        val key = MerchantMemory.key(merchant) ?: return null
        return store.getCorrection(key)
    }

    public suspend fun recordCorrection(merchant: String, correctedCategory: String) {
        val key = MerchantMemory.key(merchant) ?: return
        store.saveCorrection(key, correctedCategory, nowMillis())
    }

    public suspend fun deleteCorrection(merchant: String) {
        val key = MerchantMemory.key(merchant) ?: return
        store.deleteCorrection(key)
    }

    public suspend fun allCorrections(): List<SenseCorrection> {
        return store.allCorrections()
    }
}
