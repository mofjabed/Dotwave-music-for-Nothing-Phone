package app.dotwave.music.ui

import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The bottom bar must work from every screen, including ones opened on top of a tab. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TabNavigationTest {
    private lateinit var nav: TestNavHostController
    private val tabs = listOf(Routes.HOME, Routes.EXPLORE, Routes.SEARCH, Routes.LIBRARY)
    private val pushed = listOf(Routes.SETTINGS, Routes.DOWNLOADS, Routes.SOURCES, Routes.EQ)

    @Before fun setUp() {
        nav = TestNavHostController(ApplicationProvider.getApplicationContext())
        nav.navigatorProvider.addNavigator(ComposeNavigator())
        nav.graph = nav.createGraph(startDestination = Routes.HOME) {
            (tabs + pushed).forEach { r -> composable(r) {} }
        }
    }

    private val route get() = nav.currentBackStackEntry?.destination?.route
    private val depth get() = nav.currentBackStack.value.count { it.destination.route != null }

    @Test fun everyTabWorksFromEveryPushedScreen() {
        for (start in tabs) for (screen in pushed) for (target in tabs) {
            navigateToTab(nav, start)
            nav.navigate(screen)
            assertEquals(screen, route)
            navigateToTab(nav, target)
            assertEquals("from $screen (opened on $start) to $target", target, route)
            assertEquals("back stack stays shallow", if (target == Routes.HOME) 1 else 2, depth)
        }
    }

    @Test fun seeAllThenTabs() {
        nav.navigate(Routes.DOWNLOADS) // Home → See all
        navigateToTab(nav, Routes.HOME)
        assertEquals(Routes.HOME, route)
        nav.navigate(Routes.DOWNLOADS)
        navigateToTab(nav, Routes.LIBRARY)
        assertEquals(Routes.LIBRARY, route)
        nav.popBackStack()
        assertEquals("back from a tab returns to Home", Routes.HOME, route)
    }
}
