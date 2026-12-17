package io.github.kashish1809.geoimage.location

import kotlin.math.roundToInt

/** Why the stamp has no location, or only a rough one. */
sealed interface LocationIssue {
    data object NotAllowed : LocationIssue
    data object SwitchedOff : LocationIssue
    data object ApproximateOnly : LocationIssue
    data class Weak(val accuracyM: Int) : LocationIssue

    companion object {
        /** Above this the address can be of another street. */
        const val WEAK_ABOVE_M = 100f

        fun find(precise: Boolean, approximate: Boolean, switchedOn: Boolean, accuracyM: Float?): LocationIssue? = when {
            !precise && !approximate -> NotAllowed
            !switchedOn -> SwitchedOff
            !precise -> ApproximateOnly
            accuracyM != null && accuracyM > WEAK_ABOVE_M -> Weak(accuracyM.roundToInt())
            else -> null
        }
    }
}
