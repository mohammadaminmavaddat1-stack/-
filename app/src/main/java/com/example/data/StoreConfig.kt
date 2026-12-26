package com.example.data

/**
 * Central release configuration for store compliance (Cafe Bazaar & Myket).
 *
 * When [STORE_COMPLIANT_MODE] is true:
 * - Off-store direct bank card-to-card numbers and real-money brokerage claims are hidden
 *   from regular users.
 * - The internal server flow is presented strictly as an educational trading simulator
 *   with a transparent [SIMULATOR_COMMISSION_PERCENT] fee breakdown.
 * - The verified app owner retains preview/management access in owner-only sections.
 */
object StoreConfig {
    const val STORE_COMPLIANT_MODE: Boolean = true
    const val SIMULATOR_COMMISSION_PERCENT: Double = 0.5
}
