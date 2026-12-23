package com.example.domain.delivery

/**
 * Decides when a shared position has reached the venue. The rider must first have been clearly away from it,
 * so starting to share at the door, or a venue beside the restaurant, never closes an order by itself.
 */
class Arrival {
    private var wasAway = false

    fun isReached(distanceM: Float, accuracyM: Float): Boolean {
        if (distanceM - accuracyM > AWAY_M) wasAway = true
        return wasAway && distanceM <= REACHED_M && accuracyM <= REACHED_M
    }

    companion object {
        const val REACHED_M = 50f
        private const val AWAY_M = 100f
    }
}
