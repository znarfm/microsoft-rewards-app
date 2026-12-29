package com.znarfm.bing

import com.znarfm.bing.data.PreferencesRepository
import com.znarfm.bing.data.WordGenerator
import com.znarfm.bing.ui.SearchViewModel
import com.znarfm.bing.ui.theme.AppThemeMode
import com.znarfm.bing.ui.theme.isDarkTheme
import com.znarfm.bing.ui.theme.resolveWindowBackgroundArgb
import com.znarfm.bing.utils.InputValidators
import com.znarfm.bing.utils.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RewardsUnitTest {

    @Test
    fun `FlutterSharedPreferences keys preserve exact backward compatibility`() {
        assertEquals("FlutterSharedPreferences", PreferencesRepository.PREFS_FILE_NAME)
        assertEquals("flutter.loggedIn", PreferencesRepository.KEY_LOGGED_IN)
        assertEquals("flutter.search_count", PreferencesRepository.KEY_SEARCH_COUNT)
        assertEquals("flutter.search_delay", PreferencesRepository.KEY_SEARCH_DELAY)
        assertEquals("flutter.theme_mode", PreferencesRepository.KEY_THEME_MODE)
        assertEquals("flutter.amoled_screen_off", PreferencesRepository.KEY_AMOLED_SCREEN_OFF)
        assertEquals("flutter.webview_dark_mode", PreferencesRepository.KEY_WEBVIEW_DARK_MODE)
        assertEquals("flutter.dim_screen_during_search", PreferencesRepository.KEY_DIM_SCREEN_DURING_SEARCH)
        assertEquals("flutter.proximity_screen_off", PreferencesRepository.KEY_PROXIMITY_SCREEN_OFF)
        assertEquals("flutter.completion_streak", PreferencesRepository.KEY_COMPLETION_STREAK)
        assertEquals("flutter.best_streak", PreferencesRepository.KEY_BEST_STREAK)
        assertEquals("flutter.auto_check_updates", PreferencesRepository.KEY_AUTO_CHECK_UPDATES)
        assertTrue(PreferencesRepository.DEFAULT_AUTO_CHECK_UPDATES)
        assertTrue(PreferencesRepository.DEFAULT_WEBVIEW_DARK_MODE)
        assertFalse(PreferencesRepository.DEFAULT_DIM_SCREEN_DURING_SEARCH)
        assertFalse(PreferencesRepository.DEFAULT_PROXIMITY_SCREEN_OFF)
    }

    @Test
    fun `streak increments on consecutive days and updates best streak`() {
        val r1 = PreferencesRepository.computeStreakAfterCompletion(
            currentStreak = 0,
            bestStreak = 0,
            lastCompletedDate = null,
            todayStr = "2026-04-10",
            yesterdayStr = "2026-04-09"
        )
        assertEquals(1, r1.newStreak)
        assertEquals(1, r1.newBestStreak)
        assertEquals("2026-04-10", r1.lastCompletedDate)

        // Same day completion is idempotent
        val rSame = PreferencesRepository.computeStreakAfterCompletion(
            currentStreak = r1.newStreak,
            bestStreak = r1.newBestStreak,
            lastCompletedDate = r1.lastCompletedDate,
            todayStr = "2026-04-10",
            yesterdayStr = "2026-04-09"
        )
        assertEquals(1, rSame.newStreak)
        assertEquals(1, rSame.newBestStreak)

        // Next day increments streak
        val r2 = PreferencesRepository.computeStreakAfterCompletion(
            currentStreak = r1.newStreak,
            bestStreak = r1.newBestStreak,
            lastCompletedDate = r1.lastCompletedDate,
            todayStr = "2026-04-11",
            yesterdayStr = "2026-04-10"
        )
        assertEquals(2, r2.newStreak)
        assertEquals(2, r2.newBestStreak)
    }

    @Test
    fun `streak resets when day is missed`() {
        val lost = PreferencesRepository.computeLostStreak(
            currentStreak = 5,
            lastCompletedDate = "2026-04-01",
            todayStr = "2026-04-03",
            yesterdayStr = "2026-04-02"
        )
        assertEquals(5, lost)

        val notLost = PreferencesRepository.computeLostStreak(
            currentStreak = 5,
            lastCompletedDate = "2026-04-02",
            todayStr = "2026-04-03",
            yesterdayStr = "2026-04-02"
        )
        assertEquals(0, notLost)
    }

    @Test
    fun `WordGenerator generates non-empty realistic search query`() {
        val query = WordGenerator.randomSentence(5)
        assertTrue(query.isNotBlank())
        assertEquals(query.trim(), query)
        assertTrue(!query.contains("  "))
        assertEquals(query.lowercase(), query)
        val words = query.split(" ")
        assertTrue(words.size in 2..7)
    }

    @Test
    fun `WordGenerator returns empty string for non-positive wordCount`() {
        assertEquals("", WordGenerator.randomSentence(0))
        assertEquals("", WordGenerator.randomSentence(-1))
    }

    @Test
    fun `WordGenerator achieves high uniqueness across 100 generations`() {
        val seed = 42L
        val rng = kotlin.random.Random(seed)
        val queries = (1..100).map { WordGenerator.randomSentence(5, rng) }
        val uniqueQueries = queries.toSet()

        queries.forEach { query ->
            assertTrue(query.isNotBlank())
            assertEquals(query.trim(), query)
            assertTrue(!query.contains("  "))
        }

        assertTrue(
            "Expected at least 85 unique queries out of 100, got ${uniqueQueries.size}",
            uniqueQueries.size >= 85
        )
    }

    @Test
    fun `WordGenerator distinctQueries returns count unique queries`() {
        val queries = WordGenerator.distinctQueries(60, kotlin.random.Random(7))
        assertEquals(60, queries.size)
        assertEquals(60, queries.toSet().size)
    }

    @Test
    fun `hasBingAuthCookie detects non-empty _U cookie only`() {
        assertTrue(SearchViewModel.hasBingAuthCookie("MUID=abc; _U=token123; SRCHD=AF"))
        assertTrue(!SearchViewModel.hasBingAuthCookie("MUID=abc; _U=; SRCHD=AF"))
        assertTrue(!SearchViewModel.hasBingAuthCookie("MUID=abc; X_U=token"))
        assertTrue(!SearchViewModel.hasBingAuthCookie(null))
        assertTrue(!SearchViewModel.hasBingAuthCookie(""))
    }

    @Test
    fun `computeWaitMs jitters symmetrically within 30 percent and floors at 1s`() {
        val rng = kotlin.random.Random(1)
        val waits = (1..500).map { SearchViewModel.computeWaitMs(15.0, rng) }
        assertTrue(waits.all { it in 10_500L..19_500L })
        assertTrue(waits.any { it < 15_000L } && waits.any { it > 15_000L })
        assertTrue((1..100).all { SearchViewModel.computeWaitMs(0.0, rng) >= 1_000L })
    }

    @Test
    fun `InputValidators enforces search count and delay limits`() {
        assertNull(InputValidators.validateSearchCount("22"))
        assertNull(InputValidators.validateSearchCount("30"))
        assertNull(InputValidators.validateSearchCount("50"))
        assertNotNull(InputValidators.validateSearchCount("0"))
        assertNotNull(InputValidators.validateSearchCount("51"))
        assertNotNull(InputValidators.validateSearchCount("abc"))

        assertNull(InputValidators.validateDelay("0.5"))
        assertNull(InputValidators.validateDelay("10"))
        assertNull(InputValidators.validateDelay("15"))
        assertNull(InputValidators.validateDelay("300"))
        assertNotNull(InputValidators.validateDelay("0.2"))
        assertNotNull(InputValidators.validateDelay("0.4"))
        assertNotNull(InputValidators.validateDelay("301"))
        assertNotNull(InputValidators.validateDelay("NaN"))
        assertNotNull(InputValidators.validateDelay("Infinity"))
        assertNotNull(InputValidators.validateDelay("-Infinity"))
        assertNotNull(InputValidators.validateDelay("xyz"))
    }

    @Test
    fun `SearchState InProgress computes accurate progress fraction and percent`() {
        val state0 = com.znarfm.bing.ui.SearchState.InProgress(current = 0, total = 20)
        assertEquals(0f, state0.fraction, 0.001f)
        assertEquals(0, state0.percent)

        val stateHalf = com.znarfm.bing.ui.SearchState.InProgress(current = 10, total = 20)
        assertEquals(0.5f, stateHalf.fraction, 0.001f)
        assertEquals(50, stateHalf.percent)

        val stateFull = com.znarfm.bing.ui.SearchState.InProgress(current = 20, total = 20)
        assertEquals(1.0f, stateFull.fraction, 0.001f)
        assertEquals(100, stateFull.percent)
    }

    @Test
    fun `DailyReminderWorker shouldSendReminder verifies smart reminder conditions`() {
        // Disabled reminder never sends
        org.junit.Assert.assertFalse(
            com.znarfm.bing.notifications.DailyReminderWorker.shouldSendReminder(
                sendDailyReminder = false,
                isCompletedToday = false
            )
        )
        org.junit.Assert.assertFalse(
            com.znarfm.bing.notifications.DailyReminderWorker.shouldSendReminder(
                sendDailyReminder = false,
                isCompletedToday = true
            )
        )
        // Enabled reminder skips if already completed today
        org.junit.Assert.assertFalse(
            com.znarfm.bing.notifications.DailyReminderWorker.shouldSendReminder(
                sendDailyReminder = true,
                isCompletedToday = true
            )
        )
        // Enabled reminder sends if not completed today
        assertTrue(
            com.znarfm.bing.notifications.DailyReminderWorker.shouldSendReminder(
                sendDailyReminder = true,
                isCompletedToday = false
            )
        )
    }

    @Test
    fun `DailyReminderWorker computeInitialDelayMillis handles later today and next day rollover`() {
        val baseCalendar = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.APRIL, 10, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }

        // Target 14:30 same day -> exactly 4.5 hours = 16,200,000 ms
        val delaySameDay = com.znarfm.bing.notifications.DailyReminderWorker.computeInitialDelayMillis(
            hour = 14,
            minute = 30,
            now = baseCalendar
        )
        assertEquals(16_200_000L, delaySameDay)

        // Target 08:15 next day -> 22 hours + 15 min = 80,100,000 ms
        val delayNextDay = com.znarfm.bing.notifications.DailyReminderWorker.computeInitialDelayMillis(
            hour = 8,
            minute = 15,
            now = baseCalendar
        )
        assertEquals(80_100_000L, delayNextDay)
    }

    @Test
    fun `SearchForegroundService and DailyReminderWorker constants match expectations`() {
        assertEquals(
            "com.znarfm.bing.FGS_START_OR_UPDATE",
            com.znarfm.bing.notifications.SearchForegroundService.ACTION_START_OR_UPDATE
        )
        assertEquals(
            "com.znarfm.bing.FGS_STOP",
            com.znarfm.bing.notifications.SearchForegroundService.ACTION_STOP
        )
        assertEquals(
            "daily_rewards_reminder",
            com.znarfm.bing.notifications.DailyReminderWorker.WORK_NAME
        )
    }

    @Test
    fun `SearchViewModel has 1-arg Application constructor for ViewModelProvider`() {
        val constructor = com.znarfm.bing.ui.SearchViewModel::class.java
            .getConstructor(android.app.Application::class.java)
        assertNotNull(constructor)
    }

    @Test
    fun `AppThemeMode maps storage keys accurately`() {
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageKey("system"))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromStorageKey("light"))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromStorageKey("dark"))
        assertEquals(AppThemeMode.AMOLED, AppThemeMode.fromStorageKey("amoled"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageKey(null))
    }

    @Test
    fun `buildSearchUrl includes form=QBLH, qs=n, and sp=-1 params`() {
        val url = SearchViewModel.buildSearchUrl("test%20query")
        assertEquals(
            "https://www.bing.com/search?q=test%20query&qs=n&form=QBLH&sp=-1&pq=",
            url
        )
        assertTrue(url.contains("form=QBLH"))
        assertTrue(url.contains("qs=n"))
        assertTrue(url.contains("sp=-1"))
    }

    @Test
    fun `sanitizeUserAgent strips wv token and Version prefix`() {
        val webViewUa = "Mozilla/5.0 (Linux; Android 14; Pixel 7 Build/UQ1A) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Version/4.0 Chrome/120.0.6099.230 Mobile Safari/537.36; wv"
        val cleaned = SearchViewModel.sanitizeUserAgent(webViewUa)
        assertEquals(
            "Mozilla/5.0 (Linux; Android 14; Pixel 7 Build/UQ1A) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.6099.230 Mobile Safari/537.36",
            cleaned
        )
        assertTrue(!cleaned.contains("; wv"))
        assertTrue(!cleaned.contains("Version/4.0"))
    }

    @Test
    fun `UpdateChecker isNewerVersion compares semantic versions accurately`() {
        assertTrue(UpdateChecker.isNewerVersion("2.4.0", "v2.5.0"))
        assertFalse(UpdateChecker.isNewerVersion("2.4.0", "v2.4.0"))
        assertFalse(UpdateChecker.isNewerVersion("2.4.0", "v2.3.2"))
        assertTrue(UpdateChecker.isNewerVersion("2.4.0", "v2.4.1-beta"))
        assertFalse(UpdateChecker.isNewerVersion("2.4", "v2.4.0"))
    }

    @Test
    fun `UpdateChecker selectBestApkAsset prefers matching device ABI then universal`() {
        val assets = listOf(
            "app-release.aab" to "https://github.com/.../app-release.aab",
            "microsoft-rewards-automator-arm64-v8a.apk" to "https://github.com/.../arm64-v8a.apk",
            "microsoft-rewards-automator-armeabi-v7a.apk" to "https://github.com/.../armeabi-v7a.apk",
            "microsoft-rewards-automator-universal.apk" to "https://github.com/.../universal.apk",
            "microsoft-rewards-automator-x86_64.apk" to "https://github.com/.../x86_64.apk"
        )

        // Matching device ABI prefers arm64-v8a
        val matchAbi = UpdateChecker.selectBestApkAsset(assets, listOf("arm64-v8a", "armeabi-v7a"))
        assertNotNull(matchAbi)
        assertEquals("microsoft-rewards-automator-arm64-v8a.apk", matchAbi!!.first)
        assertEquals("https://github.com/.../arm64-v8a.apk", matchAbi.second)

        // Fallback to universal when ABI is mips (unmatched), ignoring .aab
        val fallbackUniversal = UpdateChecker.selectBestApkAsset(assets, listOf("mips"))
        assertNotNull(fallbackUniversal)
        assertEquals("microsoft-rewards-automator-universal.apk", fallbackUniversal!!.first)
        assertEquals("https://github.com/.../universal.apk", fallbackUniversal.second)
    }

    @Test
    fun `UpdateChecker parseLatestReleaseJson extracts tag notes and best APK asset`() {
        val jsonPayload = """
            {
              "tag_name": "v2.5.0",
              "html_url": "https://github.com/znarfm/microsoft-rewards-app/releases/tag/v2.5.0",
              "body": "## What's Changed\r\n- Bug fixes and improvements\r\n- Faster search delays",
              "assets": [
                {
                  "name": "microsoft-rewards-automator.aab",
                  "browser_download_url": "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.5.0/microsoft-rewards-automator.aab"
                },
                {
                  "name": "microsoft-rewards-automator-arm64-v8a.apk",
                  "browser_download_url": "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.5.0/microsoft-rewards-automator-arm64-v8a.apk"
                },
                {
                  "name": "microsoft-rewards-automator-universal.apk",
                  "browser_download_url": "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.5.0/microsoft-rewards-automator-universal.apk"
                }
              ]
            }
        """.trimIndent()

        val release = UpdateChecker.parseLatestReleaseJson(
            jsonStr = jsonPayload,
            currentVersion = "2.4.0",
            supportedAbis = listOf("arm64-v8a")
        )

        assertNotNull(release)
        assertEquals("v2.5.0", release!!.tagName)
        assertEquals("2.5.0", release.versionName)
        assertEquals("https://github.com/znarfm/microsoft-rewards-app/releases/tag/v2.5.0", release.htmlUrl)
        assertEquals(
            "- Bug fixes and improvements\n- Faster search delays",
            release.releaseNotes
        )
        assertEquals(1, release.changelogEntries.size)
        assertEquals("v2.5.0", release.changelogEntries[0].tagName)
        assertEquals("microsoft-rewards-automator-arm64-v8a.apk", release.assetName)
        assertEquals(
            "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.5.0/microsoft-rewards-automator-arm64-v8a.apk",
            release.downloadUrl
        )

        assertNull(UpdateChecker.parseLatestReleaseJson(jsonPayload, "2.5.0", listOf("arm64-v8a")))
        assertNull(UpdateChecker.parseLatestReleaseJson(jsonPayload, "2.6.0", listOf("arm64-v8a")))
    }

    @Test
    fun `UpdateChecker isTrustedHttpsUrl accepts only valid https GitHub URLs`() {
        assertTrue(
            UpdateChecker.isTrustedHttpsUrl(
                "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.5.0/app.apk"
            )
        )
        assertTrue(
            UpdateChecker.isTrustedHttpsUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/app.apk"
            )
        )
        assertFalse(UpdateChecker.isTrustedHttpsUrl("https://evil.com/app.apk"))
        assertFalse(UpdateChecker.isTrustedHttpsUrl("https://notgithub.com/app.apk"))
        assertFalse(UpdateChecker.isTrustedHttpsUrl("https://github.com.evil.com/app.apk"))
        assertFalse(UpdateChecker.isTrustedHttpsUrl("http://github.com/app.apk"))
        assertFalse(UpdateChecker.isTrustedHttpsUrl("javascript:alert(1)"))
        assertFalse(UpdateChecker.isTrustedHttpsUrl(""))
    }

    @Test
    fun `UpdateChecker parseLatestReleaseJson ignores keys embedded inside string values`() {
        val jsonWithSpoofedBody = """
            {
              "body": "Notes mentioning \"tag_name\": \"v99.0.0\" and \"assets\": []",
              "tag_name": "v2.5.0",
              "html_url": "https://github.com/znarfm/microsoft-rewards-app/releases/tag/v2.5.0",
              "assets": [
                {
                  "name": "microsoft-rewards-automator-universal.apk",
                  "browser_download_url": "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.5.0/microsoft-rewards-automator-universal.apk"
                }
              ]
            }
        """.trimIndent()

        val release = UpdateChecker.parseLatestReleaseJson(
            jsonStr = jsonWithSpoofedBody,
            currentVersion = "2.4.0",
            supportedAbis = listOf("arm64-v8a")
        )
        assertNotNull(release)
        assertEquals("v2.5.0", release!!.tagName)
        assertEquals("microsoft-rewards-automator-universal.apk", release.assetName)
    }

    @Test
    fun `shouldWaitAfterSearch skips cooldown on last search item`() {
        assertFalse(SearchViewModel.shouldWaitAfterSearch(index = 0, totalCount = 1))
        assertTrue(SearchViewModel.shouldWaitAfterSearch(index = 0, totalCount = 3))
        assertTrue(SearchViewModel.shouldWaitAfterSearch(index = 1, totalCount = 3))
        assertFalse(SearchViewModel.shouldWaitAfterSearch(index = 2, totalCount = 3))
        assertFalse(SearchViewModel.shouldWaitAfterSearch(index = -1, totalCount = 3))
        assertFalse(SearchViewModel.shouldWaitAfterSearch(index = 0, totalCount = 0))
    }

    @Test
    fun `shouldShowProgressNotification returns true only when backgrounded and searching`() {
        assertFalse(SearchViewModel.shouldShowProgressNotification(isInForeground = true, isSearching = true))
        assertFalse(SearchViewModel.shouldShowProgressNotification(isInForeground = true, isSearching = false))
        assertFalse(SearchViewModel.shouldShowProgressNotification(isInForeground = false, isSearching = false))
        assertTrue(SearchViewModel.shouldShowProgressNotification(isInForeground = false, isSearching = true))
    }

    @Test
    fun `computeWindowBrightness dims only when searching and enabled`() {
        assertEquals(0.01f, SearchViewModel.computeWindowBrightness(isSearching = true, dimScreen = true), 0.0001f)
        assertEquals(-1f, SearchViewModel.computeWindowBrightness(isSearching = false, dimScreen = true), 0.0001f)
        assertEquals(-1f, SearchViewModel.computeWindowBrightness(isSearching = true, dimScreen = false), 0.0001f)
        assertEquals(-1f, SearchViewModel.computeWindowBrightness(isSearching = false, dimScreen = false), 0.0001f)
    }

    @Test
    fun `shouldReleaseProximityOnStop releases only when screen stays interactive`() {
        assertTrue(SearchViewModel.shouldReleaseProximityOnStop(isInteractive = true))
        assertFalse(SearchViewModel.shouldReleaseProximityOnStop(isInteractive = false))
    }

    @Test
    fun `UpdateChecker resolveRedirectUrl resolves relative and absolute locations`() {
        val base = "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.5.0/app.apk"
        assertEquals(
            "https://github.com/other/path/app.apk",
            UpdateChecker.resolveRedirectUrl(base, "/other/path/app.apk")
        )
        assertEquals(
            "https://objects.githubusercontent.com/asset.apk",
            UpdateChecker.resolveRedirectUrl(base, "//objects.githubusercontent.com/asset.apk")
        )
        assertEquals(
            "https://objects.githubusercontent.com/asset.apk",
            UpdateChecker.resolveRedirectUrl(base, "https://objects.githubusercontent.com/asset.apk")
        )
        assertNull(UpdateChecker.resolveRedirectUrl(base, ""))
        assertNull(UpdateChecker.resolveRedirectUrl("not-a-url", "/path"))
    }

    @Test
    fun `isDarkTheme resolves system, light, dark, and amoled modes`() {
        assertFalse(isDarkTheme(AppThemeMode.SYSTEM, systemDark = false))
        assertTrue(isDarkTheme(AppThemeMode.SYSTEM, systemDark = true))
        assertFalse(isDarkTheme(AppThemeMode.LIGHT, systemDark = true))
        assertTrue(isDarkTheme(AppThemeMode.DARK, systemDark = false))
        assertTrue(isDarkTheme(AppThemeMode.AMOLED, systemDark = false))
    }

    @Test
    fun `resolveWindowBackgroundArgb returns matching surface per theme`() {
        assertEquals(0xFFF8F9FF.toInt(), resolveWindowBackgroundArgb(AppThemeMode.LIGHT, systemDark = true))
        assertEquals(0xFFF8F9FF.toInt(), resolveWindowBackgroundArgb(AppThemeMode.SYSTEM, systemDark = false))
        assertEquals(0xFF111318.toInt(), resolveWindowBackgroundArgb(AppThemeMode.DARK, systemDark = false))
        assertEquals(0xFF111318.toInt(), resolveWindowBackgroundArgb(AppThemeMode.SYSTEM, systemDark = true))
        assertEquals(0xFF000000.toInt(), resolveWindowBackgroundArgb(AppThemeMode.AMOLED, systemDark = false))
    }

    @Test
    fun `UpdateChecker parseLatestReleaseJson returns null on deeply nested JSON without StackOverflowError`() {
        val depth = 5000
        val deepArray = "[".repeat(depth) + "]".repeat(depth)
        val assetUrl =
            "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.5.0/app.apk"
        val payload =
            """{"extra":$deepArray,"tag_name":"v2.5.0","assets":[{"name":"app.apk","browser_download_url":"$assetUrl"}]}"""

        assertNull(
            UpdateChecker.parseLatestReleaseJson(
                jsonStr = payload,
                currentVersion = "2.4.0",
                supportedAbis = listOf("arm64-v8a")
            )
        )
    }

    @Test
    fun `WebViewPullToRefresh computePullFraction handles bounds and invalid inputs`() {
        val ptr = com.znarfm.bing.utils.WebViewPullToRefresh
        assertEquals(0f, ptr.computePullFraction(dragDyPx = 0f, thresholdPx = 100f), 0.001f)
        assertEquals(0f, ptr.computePullFraction(dragDyPx = -20f, thresholdPx = 100f), 0.001f)
        assertEquals(0f, ptr.computePullFraction(dragDyPx = 50f, thresholdPx = 0f), 0.001f)
        assertEquals(0.5f, ptr.computePullFraction(dragDyPx = 50f, thresholdPx = 100f), 0.001f)
        assertEquals(1f, ptr.computePullFraction(dragDyPx = 100f, thresholdPx = 100f), 0.001f)
        assertEquals(1.5f, ptr.computePullFraction(dragDyPx = 250f, thresholdPx = 100f), 0.001f)
    }

    @Test
    fun `WebViewPullToRefresh guards block pull and refresh when disabled scrolled or multitouch`() {
        val ptr = com.znarfm.bing.utils.WebViewPullToRefresh
        assertTrue(ptr.canStartPull(scrollY = 0, isEnabled = true, pointerCount = 1))
        assertTrue(ptr.canStartPull(scrollY = 0, isEnabled = true, pointerCount = 1, canScrollUp = false))
        assertFalse(ptr.canStartPull(scrollY = 0, isEnabled = true, pointerCount = 1, canScrollUp = true))
        assertFalse(ptr.canStartPull(scrollY = 1, isEnabled = true, pointerCount = 1))
        assertFalse(ptr.canStartPull(scrollY = 0, isEnabled = false, pointerCount = 1))
        assertFalse(ptr.canStartPull(scrollY = 0, isEnabled = true, pointerCount = 2))

        assertTrue(ptr.shouldTriggerRefresh(pullFraction = 1f, isEnabled = true))
        assertTrue(ptr.shouldTriggerRefresh(pullFraction = 1.3f, isEnabled = true))
        assertFalse(ptr.shouldTriggerRefresh(pullFraction = 0.99f, isEnabled = true))
        assertFalse(ptr.shouldTriggerRefresh(pullFraction = 1.2f, isEnabled = false))
    }

    @Test
    fun `WebViewPullToRefresh isTopOverscroll requires touch upward drag at top`() {
        val ptr = com.znarfm.bing.utils.WebViewPullToRefresh
        assertTrue(ptr.isTopOverscroll(isTouchEvent = true, deltaX = 0, deltaY = -12, scrollY = 0))
        assertTrue(ptr.isTopOverscroll(isTouchEvent = true, deltaX = 5, deltaY = -12, scrollY = 0))
        assertFalse(ptr.isTopOverscroll(isTouchEvent = false, deltaX = 0, deltaY = -12, scrollY = 0))
        assertFalse(ptr.isTopOverscroll(isTouchEvent = true, deltaX = 0, deltaY = 12, scrollY = 0))
        assertFalse(ptr.isTopOverscroll(isTouchEvent = true, deltaX = 0, deltaY = 0, scrollY = 0))
        assertFalse(ptr.isTopOverscroll(isTouchEvent = true, deltaX = 0, deltaY = -12, scrollY = 1))
        assertFalse(ptr.isTopOverscroll(isTouchEvent = true, deltaX = 20, deltaY = -12, scrollY = 0))
    }

    @Test
    fun `WebViewPullToRefresh shouldEngagePull requires overscroll and vertical drag`() {
        val ptr = com.znarfm.bing.utils.WebViewPullToRefresh
        assertTrue(
            ptr.shouldEngagePull(
                canPullFromTop = true,
                hasTopOverscroll = true,
                canScrollUp = false,
                scrollY = 0,
                dy = 40f,
                dx = 5f,
                touchSlop = 16f
            )
        )
        assertFalse(
            ptr.shouldEngagePull(
                canPullFromTop = true,
                hasTopOverscroll = false,
                canScrollUp = false,
                scrollY = 0,
                dy = 40f,
                dx = 5f,
                touchSlop = 16f
            )
        )
        assertFalse(
            ptr.shouldEngagePull(
                canPullFromTop = false,
                hasTopOverscroll = true,
                canScrollUp = false,
                scrollY = 0,
                dy = 40f,
                dx = 5f,
                touchSlop = 16f
            )
        )
        assertFalse(
            ptr.shouldEngagePull(
                canPullFromTop = true,
                hasTopOverscroll = true,
                canScrollUp = true,
                scrollY = 0,
                dy = 40f,
                dx = 5f,
                touchSlop = 16f
            )
        )
        assertFalse(
            ptr.shouldEngagePull(
                canPullFromTop = true,
                hasTopOverscroll = true,
                canScrollUp = false,
                scrollY = 10,
                dy = 40f,
                dx = 5f,
                touchSlop = 16f
            )
        )
        assertFalse(
            ptr.shouldEngagePull(
                canPullFromTop = true,
                hasTopOverscroll = true,
                canScrollUp = false,
                scrollY = 0,
                dy = 16f,
                dx = 5f,
                touchSlop = 16f
            )
        )
        assertFalse(
            ptr.shouldEngagePull(
                canPullFromTop = true,
                hasTopOverscroll = true,
                canScrollUp = false,
                scrollY = 0,
                dy = 40f,
                dx = 30f,
                touchSlop = 16f
            )
        )
    }

    @Test
    fun `shouldUseWebViewDarkMode respects toggle and theme mode`() {
        assertFalse(com.znarfm.bing.utils.shouldUseWebViewDarkMode(false, AppThemeMode.DARK, systemDark = true))
        assertFalse(com.znarfm.bing.utils.shouldUseWebViewDarkMode(false, AppThemeMode.AMOLED, systemDark = true))
        assertFalse(com.znarfm.bing.utils.shouldUseWebViewDarkMode(true, AppThemeMode.LIGHT, systemDark = true))
        assertFalse(com.znarfm.bing.utils.shouldUseWebViewDarkMode(true, AppThemeMode.SYSTEM, systemDark = false))
        assertTrue(com.znarfm.bing.utils.shouldUseWebViewDarkMode(true, AppThemeMode.SYSTEM, systemDark = true))
        assertTrue(com.znarfm.bing.utils.shouldUseWebViewDarkMode(true, AppThemeMode.DARK, systemDark = false))
        assertTrue(com.znarfm.bing.utils.shouldUseWebViewDarkMode(true, AppThemeMode.AMOLED, systemDark = false))
    }

    @Test
    fun `resolveWebViewBackgroundArgb returns light dark or amoled background`() {
        assertEquals(0xFFFFFFFF.toInt(), com.znarfm.bing.utils.resolveWebViewBackgroundArgb(false, AppThemeMode.AMOLED))
        assertEquals(0xFFFFFFFF.toInt(), com.znarfm.bing.utils.resolveWebViewBackgroundArgb(false, AppThemeMode.DARK))
        assertEquals(0xFF111318.toInt(), com.znarfm.bing.utils.resolveWebViewBackgroundArgb(true, AppThemeMode.DARK))
        assertEquals(0xFF111318.toInt(), com.znarfm.bing.utils.resolveWebViewBackgroundArgb(true, AppThemeMode.SYSTEM))
        assertEquals(0xFF000000.toInt(), com.znarfm.bing.utils.resolveWebViewBackgroundArgb(true, AppThemeMode.AMOLED))
    }

    @Test
    fun `UpdateChecker cleanupReleaseNotes strips autogenerated noise and shortens PR links`() {
        val raw = """
            ## What's Changed
            * fix: pin progress bar by @znarfm in https://github.com/znarfm/microsoft-rewards-app/pull/24
            * feat: dark mode in https://github.com/znarfm/microsoft-rewards-app/pull/27
            - regular bullet note


            **Full Changelog**: https://github.com/znarfm/microsoft-rewards-app/compare/v2.6.3...v2.7.0
        """.trimIndent()

        val cleaned = UpdateChecker.cleanupReleaseNotes(raw)
        assertEquals(
            """
            * fix: pin progress bar ([#24](https://github.com/znarfm/microsoft-rewards-app/pull/24))
            * feat: dark mode ([#27](https://github.com/znarfm/microsoft-rewards-app/pull/27))
            - regular bullet note
            """.trimIndent(),
            cleaned
        )
        assertEquals("", UpdateChecker.cleanupReleaseNotes("   \r\n  "))
    }

    @Test
    fun `UpdateChecker parseReleasesListJson aggregates newer stable releases newest-first`() {
        val listJson = """
            [
              {
                "tag_name": "v2.8.0-beta.1",
                "draft": false,
                "prerelease": true,
                "html_url": "https://github.com/znarfm/microsoft-rewards-app/releases/tag/v2.8.0-beta.1",
                "body": "* beta change",
                "assets": [{"name": "app-universal.apk", "browser_download_url": "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.8.0-beta.1/app-universal.apk"}]
              },
              {
                "tag_name": "v2.7.2",
                "draft": true,
                "prerelease": false,
                "html_url": "https://github.com/znarfm/microsoft-rewards-app/releases/tag/v2.7.2",
                "body": "* draft change",
                "assets": [{"name": "app-universal.apk", "browser_download_url": "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.7.2/app-universal.apk"}]
              },
              {
                "tag_name": "v2.7.0",
                "draft": false,
                "prerelease": false,
                "html_url": "https://github.com/znarfm/microsoft-rewards-app/releases/tag/v2.7.0",
                "body": "## What's Changed\r\n* feat: dark mode by @znarfm in https://github.com/znarfm/microsoft-rewards-app/pull/27",
                "assets": [{"name": "app-arm64-v8a.apk", "browser_download_url": "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.7.0/app-arm64-v8a.apk"}]
              },
              {
                "tag_name": "v2.7.1",
                "draft": false,
                "prerelease": false,
                "html_url": "https://github.com/znarfm/microsoft-rewards-app/releases/tag/v2.7.1",
                "body": "## What's Changed\n* fix: pull to refresh by @znarfm in https://github.com/znarfm/microsoft-rewards-app/pull/29\n\n**Full Changelog**: https://github.com/znarfm/microsoft-rewards-app/compare/v2.7.0...v2.7.1",
                "assets": [{"name": "app-arm64-v8a.apk", "browser_download_url": "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.7.1/app-arm64-v8a.apk"}]
              },
              {
                "tag_name": "v2.6.3",
                "draft": false,
                "prerelease": false,
                "html_url": "https://github.com/znarfm/microsoft-rewards-app/releases/tag/v2.6.3",
                "body": "* older release",
                "assets": [{"name": "app-universal.apk", "browser_download_url": "https://github.com/znarfm/microsoft-rewards-app/releases/download/v2.6.3/app-universal.apk"}]
              }
            ]
        """.trimIndent()

        val release = UpdateChecker.parseReleasesListJson(listJson, "2.6.3", listOf("arm64-v8a"))
        assertNotNull(release)
        assertEquals("v2.7.1", release!!.tagName)
        assertEquals("app-arm64-v8a.apk", release.assetName)
        assertEquals(2, release.changelogEntries.size)
        assertEquals("v2.7.1", release.changelogEntries[0].tagName)
        assertEquals(
            "* fix: pull to refresh ([#29](https://github.com/znarfm/microsoft-rewards-app/pull/29))",
            release.changelogEntries[0].body
        )
        assertEquals("v2.7.0", release.changelogEntries[1].tagName)
        assertEquals(
            "* feat: dark mode ([#27](https://github.com/znarfm/microsoft-rewards-app/pull/27))",
            release.changelogEntries[1].body
        )

        assertNull(UpdateChecker.parseReleasesListJson(listJson, "2.7.1", listOf("arm64-v8a")))
        assertNull(UpdateChecker.parseReleasesListJson(listJson, "2.8.0", listOf("arm64-v8a")))
    }

    @Test
    fun `MarkdownParser parses headings bullets paragraphs and inline styles safely`() {
        val blocks = com.znarfm.bing.ui.components.MarkdownParser.parseBlocks(
            """
            ## Highlights
            - Fixed **scroll** and *swipe* in `WebView`
            * See [#29](https://github.com/znarfm/microsoft-rewards-app/pull/29)

            Visit https://github.com/znarfm/microsoft-rewards-app.
            """.trimIndent()
        )
        assertEquals(4, blocks.size)
        assertEquals(com.znarfm.bing.ui.components.MarkdownBlock.Heading(2, "Highlights"), blocks[0])
        assertEquals(com.znarfm.bing.ui.components.MarkdownBlock.BulletItem("Fixed **scroll** and *swipe* in `WebView`"), blocks[1])
        assertEquals(com.znarfm.bing.ui.components.MarkdownBlock.BulletItem("See [#29](https://github.com/znarfm/microsoft-rewards-app/pull/29)"), blocks[2])
        assertEquals(com.znarfm.bing.ui.components.MarkdownBlock.Paragraph("Visit https://github.com/znarfm/microsoft-rewards-app."), blocks[3])

        val inlines = com.znarfm.bing.ui.components.MarkdownParser.parseInlines(
            "Fixed **scroll**, *swipe*, `WebView`, [#29](https://github.com/znarfm/microsoft-rewards-app/pull/29), [bad](javascript:alert(1)), https://example.com."
        )
        assertTrue(inlines.contains(com.znarfm.bing.ui.components.MarkdownInlineSpan.Bold("scroll")))
        assertTrue(inlines.contains(com.znarfm.bing.ui.components.MarkdownInlineSpan.Italic("swipe")))
        assertTrue(inlines.contains(com.znarfm.bing.ui.components.MarkdownInlineSpan.Code("WebView")))
        assertTrue(
            inlines.contains(
                com.znarfm.bing.ui.components.MarkdownInlineSpan.Link(
                    "#29",
                    "https://github.com/znarfm/microsoft-rewards-app/pull/29"
                )
            )
        )
        assertFalse(inlines.any { it is com.znarfm.bing.ui.components.MarkdownInlineSpan.Link && it.label == "bad" })
        assertTrue(
            inlines.contains(
                com.znarfm.bing.ui.components.MarkdownInlineSpan.Link(
                    "https://example.com",
                    "https://example.com"
                )
            )
        )
    }
}
