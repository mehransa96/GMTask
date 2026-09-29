package com.example.util

/** Pure sizing rule for decoding picked photos, kept apart from Android for testing. */
object ImageSampling {
    /**
     * The largest power-of-two `inSampleSize` that still leaves the longer side at least
     * [maxDimension] pixels, so a 50 MP photo is decoded at a few MB instead of ~200 MB.
     */
    fun sampleSize(width: Int, height: Int, maxDimension: Int): Int {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= maxDimension) sample *= 2
        return sample
    }
}
