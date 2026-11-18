package com.junkfood.seal.util

/** Original creator credits remain local; the inherited credential-based request is disabled. */
object SponsorUtil {
    fun getSponsors(): Result<SponsorData> = Result.failure(
        IllegalStateException("The online upstream sponsor list is unavailable."),
    )
}
