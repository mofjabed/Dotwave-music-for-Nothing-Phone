package app.dotwave.music.playback

/**
 * Live loudness per frequency band, for the dot animation.
 *
 * The audio processor analyses sound a little before it reaches the speaker, so every
 * entry carries the time it will actually be heard. The UI reads the entry for "now",
 * which keeps the dots in sync with what you hear.
 */
object AudioLevels {
    const val BANDS = 12
    private const val SIZE = 256
    /** Time from handing audio to the AudioTrack until it leaves the speaker, roughly. */
    private const val OUTPUT_LATENCY_NS = 60_000_000L
    private const val STALE_NS = 160_000_000L

    private val times = LongArray(SIZE)
    private val levels = Array(SIZE) { FloatArray(BANDS) }
    private var head = 0
    private var count = 0
    private var nextNs = 0L
    private var pausedAt = 0L
    private val lock = Any()

    /** Called on the playback thread for each analysis hop of [hopNs] length. */
    fun push(bands: FloatArray, hopNs: Long) = synchronized(lock) {
        val now = System.nanoTime()
        // Fresh stream (start, seek, or a gap): the first sample plays almost right away.
        if (count == 0 || nextNs < now) nextNs = now + OUTPUT_LATENCY_NS
        times[head] = nextNs
        bands.copyInto(levels[head])
        head = (head + 1) % SIZE
        if (count < SIZE) count++
        nextNs += hopNs
    }

    /** Copies the levels being heard right now into [out]. Returns false when silent. */
    fun read(out: FloatArray): Boolean = synchronized(lock) {
        val now = System.nanoTime()
        var best = -1
        var bestT = Long.MIN_VALUE
        for (k in 0 until count) {
            val i = (head - 1 - k + SIZE) % SIZE
            val t = times[i]
            if (t <= now && t > bestT) { best = i; bestT = t; break }
        }
        if (best < 0 || now - bestT > STALE_NS) { out.fill(0f); return false }
        levels[best].copyInto(out)
        true
    }

    /** Seek or new song: drop what was queued. */
    fun clear() = synchronized(lock) { count = 0; head = 0 }

    /** Pause/resume: queued audio waits in the AudioTrack, so shift its timestamps. */
    fun setPlaying(playing: Boolean) = synchronized(lock) {
        val now = System.nanoTime()
        if (!playing) { if (pausedAt == 0L) pausedAt = now; return }
        if (pausedAt != 0L) {
            val d = now - pausedAt
            for (k in 0 until count) { val i = (head - 1 - k + SIZE) % SIZE; times[i] += d }
            nextNs += d
            pausedAt = 0L
        }
    }
}
