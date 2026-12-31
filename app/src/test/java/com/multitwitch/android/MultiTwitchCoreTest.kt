package com.multitwitch.android

import com.multitwitch.android.layout.GridLayoutCalculator
import com.multitwitch.android.model.ChannelParser
import com.multitwitch.android.model.StreamPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiTwitchCoreTest {

    @Test
    fun singleStreamFillsLandscape16by9() {
        val result = GridLayoutCalculator.calculate(
            streamCount = 1,
            containerWidth = 1920,
            containerHeight = 1080
        )
        assertEquals(1, result.columns)
        assertEquals(1, result.rows)
        assertEquals(1920, result.cellWidth)
        assertEquals(1080, result.cellHeight)
        assertEquals(0, result.rects[0].left)
        assertEquals(0, result.rects[0].top)
    }

    @Test
    fun twoStreamsInPortraitStackVertically() {
        val result = GridLayoutCalculator.calculate(
            streamCount = 2,
            containerWidth = 1080,
            containerHeight = 2000
        )
        assertEquals(1, result.columns)
        assertEquals(2, result.rows)
        assertEquals(1080, result.cellWidth)
        assertTrue(result.rects[1].top >= result.rects[0].top + result.rects[0].height)
    }

    @Test
    fun twoStreamsInLandscapeSitSideBySide() {
        val result = GridLayoutCalculator.calculate(
            streamCount = 2,
            containerWidth = 2400,
            containerHeight = 1080
        )
        assertEquals(2, result.columns)
        assertEquals(1, result.rows)
        assertEquals(1200, result.cellWidth)
        assertEquals(675, result.cellHeight)
    }

    @Test
    fun threeStreamsInLandscapeUsesTwoByTwoAndCentersLastRow() {
        val result = GridLayoutCalculator.calculate(
            streamCount = 3,
            containerWidth = 1920,
            containerHeight = 1080
        )
        assertEquals(2, result.columns)
        assertEquals(2, result.rows)
        assertEquals(3, result.rects.size)
        val expectedThirdLeft = (1920 - result.cellWidth) / 2
        assertEquals(expectedThirdLeft, result.rects[2].left)
    }

    @Test
    fun channelParserHandlesTwitchUrlsCommasAndDeduplicates() {
        assertEquals(
            listOf("shroud", "tarik", "tenz"),
            ChannelParser.parseInput("https://multitwitch.tv/Shroud/tarik/tenz")
        )
        assertEquals(
            listOf("shroud", "tarik"),
            ChannelParser.parseInput("shroud, tarik, SHROUD")
        )
        assertEquals(
            listOf("lirik", "summit1g"),
            ChannelParser.parseInput("https://www.twitch.tv/lirik @summit1g")
        )
    }

    @Test
    fun channelParserHandlesAllYouTubeFormatsAndMixedInput() {
        val watch = ChannelParser.parseSources("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42s")
        assertEquals(1, watch.size)
        assertEquals(StreamPlatform.YOUTUBE, watch[0].platform)
        assertEquals("dQw4w9WgXcQ", watch[0].sourceId)

        val shortUrl = ChannelParser.parseSources("Check this out https://youtu.be/jfKfPfyJRdk?si=xyz123")
        assertEquals(1, shortUrl.size)
        assertEquals(StreamPlatform.YOUTUBE, shortUrl[0].platform)
        assertEquals("jfKfPfyJRdk", shortUrl[0].sourceId)

        val liveUrl = ChannelParser.parseSources("https://www.youtube.com/live/4xDzrJKXOOY")
        assertEquals(1, liveUrl.size)
        assertEquals("4xDzrJKXOOY", liveUrl[0].sourceId)

        val shortsUrl = ChannelParser.parseSources("https://youtube.com/shorts/abcdefghijk")
        assertEquals(1, shortsUrl.size)
        assertEquals("abcdefghijk", shortsUrl[0].sourceId)

        val mixed = ChannelParser.parseSources("saltydolphin, yt:dQw4w9WgXcQ")
        assertEquals(2, mixed.size)
        assertEquals(StreamPlatform.TWITCH, mixed[0].platform)
        assertEquals("saltydolphin", mixed[0].sourceId)
        assertEquals(StreamPlatform.YOUTUBE, mixed[1].platform)
        assertEquals("dQw4w9WgXcQ", mixed[1].sourceId)
    }
}
