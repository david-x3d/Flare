package dev.flare.speedtest.domain

/**
 * How a test run is carried out. There is exactly one kind of test: it adapts to the link by itself
 * instead of asking the user to pick a size. Pure data, so tests can run tiny plans.
 *
 * Each transfer phase streams over parallel connections until the reading is stable, the time is up
 * or the data limit is reached, whichever comes first.
 */
data class TestPlan(
    val latencySamples: Int,
    /** Latency sampling stops early on very slow links, but never below [MIN_LATENCY_SAMPLES]. */
    val latencyBudgetMillis: Long,
    val downloadConnections: Int,
    val uploadConnections: Int,
    /** Added during the warm-up when the link turns out faster than [BOOST_ABOVE_MBPS]; few streams cannot fill a gigabit line. */
    val boostConnections: Int,
    /** Payload of a single request; connections keep requesting until the phase ends. */
    val downloadChunkBytes: Long,
    val uploadChunkBytes: Long,
    /** TCP needs a moment to reach full speed; readings from this period do not count. */
    val warmUpMillis: Long,
    /** A stable reading may end a phase after this long. */
    val minPhaseMillis: Long,
    /** Hard time limit per phase. */
    val maxPhaseMillis: Long,
    /** A phase ends once this many payload bytes have moved. */
    val maxDownloadBytes: Long,
    val maxUploadBytes: Long,
) {
    /** Upper bound of payload bytes in both directions, for the data-use hint. */
    val maxBytes: Long get() = maxDownloadBytes + maxUploadBytes

    /** Rounded-up worst case, for the duration hint. */
    val maxSeconds: Int get() = ((2 * maxPhaseMillis + latencyBudgetMillis) / 1_000).toInt()

    companion object {
        const val MIN_LATENCY_SAMPLES = 5
        const val BOOST_ABOVE_MBPS = 150.0
        private const val MB = 1_000_000L

        val Standard = TestPlan(
            latencySamples = 20,
            latencyBudgetMillis = 3_000,
            downloadConnections = 6,
            uploadConnections = 4,
            boostConnections = 4,
            downloadChunkBytes = 25 * MB,
            uploadChunkBytes = 25 * MB,
            warmUpMillis = 1_500,
            minPhaseMillis = 5_000,
            maxPhaseMillis = 10_000,
            maxDownloadBytes = 400 * MB,
            maxUploadBytes = 200 * MB,
        )

        /** Same measurement with a tight data limit, used on mobile networks. */
        val DataSaver = Standard.copy(
            downloadConnections = 4,
            uploadConnections = 3,
            boostConnections = 0,
            downloadChunkBytes = 10 * MB,
            uploadChunkBytes = 10 * MB,
            warmUpMillis = 1_000,
            minPhaseMillis = 3_000,
            maxPhaseMillis = 6_000,
            maxDownloadBytes = 50 * MB,
            maxUploadBytes = 25 * MB,
        )

        fun forNetwork(network: NetworkType, saveMobileData: Boolean): TestPlan =
            if (saveMobileData && network == NetworkType.CELLULAR) DataSaver else Standard
    }
}
