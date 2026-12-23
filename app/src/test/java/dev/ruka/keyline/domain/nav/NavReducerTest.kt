package dev.ruka.keyline.domain.nav

import dev.ruka.keyline.domain.input.KeyCommand
import org.junit.Assert.assertEquals
import org.junit.Test

class NavReducerTest {
    @Test
    fun typingFromHomeOpensSearch() {
        val outcome = reduce(NavState(), KeyCommand.Type("C"))
        assertEquals(Page.Apps, outcome.state.page)
        assertEquals("C", outcome.state.query)
        assertEquals(0, outcome.state.listSelection)
        assertEquals(Effect.None, outcome.effect)
    }

    @Test
    fun spaceOnHomeDoesNotStartSearch() {
        val outcome = reduce(NavState(pinSelection = 1), KeyCommand.Type(" "))
        assertEquals(Page.Home, outcome.state.page)
        assertEquals("", outcome.state.query)
        assertEquals(1, outcome.state.pinSelection)
    }

    @Test
    fun typingBuildsTheQueryAndResetsSelection() {
        val started = reduce(NavState(), KeyCommand.Type("C")).state
        val next = reduce(started.copy(listSelection = 3), KeyCommand.Type("h"))
        assertEquals("Ch", next.state.query)
        assertEquals(0, next.state.listSelection)
    }

    @Test
    fun spaceJoinsWordsInsideAQuery() {
        val outcome = reduce(NavState(page = Page.Apps, query = "play"), KeyCommand.Type(" "))
        assertEquals("play ", outcome.state.query)
    }

    @Test
    fun backspaceEditsThenLeaves() {
        val edited = reduce(NavState(page = Page.Apps, query = "ab"), KeyCommand.Backspace)
        assertEquals(Page.Apps, edited.state.page)
        assertEquals("a", edited.state.query)
        val left = reduce(NavState(page = Page.Apps, query = ""), KeyCommand.Backspace)
        assertEquals(Page.Home, left.state.page)
    }

    @Test
    fun backspaceRemovesAWholeCodePoint() {
        val outcome = reduce(NavState(page = Page.Apps, query = "a\uD83D\uDE00"), KeyCommand.Backspace)
        assertEquals("a", outcome.state.query)
    }

    @Test
    fun queryStopsAtTheLengthCap() {
        val query = "b".repeat(48)
        val outcome = reduce(NavState(page = Page.Apps, query = query), KeyCommand.Type("c"))
        assertEquals(query, outcome.state.query)
    }

    @Test
    fun arrowsClampAndEnterLaunchesTheHighlightedPin() {
        val down = reduce(NavState(pinSelection = 2), KeyCommand.Down, ctx(pins = 3))
        assertEquals(2, down.state.pinSelection)
        val up = reduce(NavState(pinSelection = 0), KeyCommand.Up, ctx(pins = 3))
        assertEquals(0, up.state.pinSelection)
        val launch = reduce(NavState(pinSelection = 2), KeyCommand.Confirm, ctx(pins = 4))
        assertEquals(Effect.LaunchPin(2), launch.effect)
        assertEquals(Page.Home, launch.state.page)
        val empty = reduce(NavState(), KeyCommand.Confirm, ctx(pins = 0))
        assertEquals(Effect.None, empty.effect)
    }

    @Test
    fun enterOnAResultLaunchesIt() {
        val outcome = reduce(
            NavState(page = Page.Apps, listSelection = 1),
            KeyCommand.Confirm,
            ctx(results = 3),
        )
        assertEquals(Effect.LaunchResult(1), outcome.effect)
    }

    @Test
    fun tabTogglesBetweenHomeAndTheFullList() {
        val opened = reduce(NavState(pinSelection = 1), KeyCommand.OpenList)
        assertEquals(Page.Apps, opened.state.page)
        assertEquals("", opened.state.query)
        val closed = reduce(opened.state.copy(query = "x"), KeyCommand.OpenList)
        assertEquals(Page.Home, closed.state.page)
        assertEquals("", closed.state.query)
        assertEquals(1, closed.state.pinSelection)
    }

    @Test
    fun menuOpensSettingsAndBackReturnsHome() {
        val toSettings = reduce(NavState(page = Page.Apps, query = "c", listSelection = 2), KeyCommand.Menu)
        assertEquals(Page.Settings, toSettings.state.page)
        assertEquals(Effect.None, toSettings.effect)
        val back = reduce(toSettings.state, KeyCommand.Back)
        assertEquals(Page.Home, back.state.page)
        assertEquals("", back.state.query)
    }

    @Test
    fun rightOpensActionsAndBackReturns() {
        val opened = reduce(NavState(pinSelection = 1), KeyCommand.Right, ctx(pins = 3))
        assertEquals(Page.Actions, opened.state.page)
        assertEquals(Page.Home, opened.state.actionOrigin)
        assertEquals(0, opened.state.actionSelection)
        assertEquals(Effect.ShowActions, opened.effect)
        assertEquals(1, opened.state.pinSelection)
        val back = reduce(opened.state.copy(query = "ma", actionOrigin = Page.Apps), KeyCommand.Back)
        assertEquals(Page.Apps, back.state.page)
        assertEquals("ma", back.state.query)
        assertEquals(Effect.None, back.effect)
    }

    @Test
    fun rightDoesNothingWhenThereIsNoRow() {
        val outcome = reduce(NavState(page = Page.Apps), KeyCommand.Right, ctx(results = 0))
        assertEquals(Page.Apps, outcome.state.page)
        assertEquals(Effect.None, outcome.effect)
    }

    @Test
    fun actionConfirmRunsTheRowAndReturns() {
        val state = NavState(page = Page.Actions, actionOrigin = Page.Apps, query = "ch", actionSelection = 0)
        val pin = reduce(state, KeyCommand.Confirm)
        assertEquals(Page.Apps, pin.state.page)
        assertEquals("ch", pin.state.query)
        assertEquals(Effect.TogglePin, pin.effect)
        val uninstall = reduce(state.copy(actionSelection = ActionRows.UNINSTALL), KeyCommand.Confirm)
        assertEquals(Effect.Uninstall, uninstall.effect)
        assertEquals(Page.Apps, uninstall.state.page)
    }

    @Test
    fun homeAndGridCountsStepDownAsWellAsUp() {
        val homeDown = reduce(NavState(page = Page.Settings, settingsRow = SettingsRows.HOME_COUNT), KeyCommand.Left)
        val homeUp = reduce(NavState(page = Page.Settings, settingsRow = SettingsRows.HOME_COUNT), KeyCommand.Right)
        assertEquals(Effect.CycleHomeCount(-1), homeDown.effect)
        assertEquals(Effect.CycleHomeCount(1), homeUp.effect)
        val gridDown = reduce(NavState(page = Page.Settings, settingsRow = SettingsRows.GRID_COUNT), KeyCommand.Left)
        val gridUp = reduce(NavState(page = Page.Settings, settingsRow = SettingsRows.GRID_COUNT), KeyCommand.Right)
        assertEquals(Effect.CycleGridCount(-1), gridDown.effect)
        assertEquals(Effect.CycleGridCount(1), gridUp.effect)
    }

    @Test
    fun settingsChangesValuesAndOpensHiddenApps() {
        val accent = reduce(NavState(page = Page.Settings, settingsRow = SettingsRows.ACCENT), KeyCommand.Right)
        assertEquals(Effect.CycleAccent(1), accent.effect)
        val font = reduce(NavState(page = Page.Settings, settingsRow = SettingsRows.FONT), KeyCommand.Left)
        assertEquals(Effect.CycleFont(-1), font.effect)
        val hidden = reduce(NavState(page = Page.Settings, settingsRow = SettingsRows.HIDDEN), KeyCommand.Confirm)
        assertEquals(Page.Hidden, hidden.state.page)
        assertEquals(Effect.None, hidden.effect)
        val typed = reduce(NavState(page = Page.Settings, settingsRow = 1), KeyCommand.Type("a"))
        assertEquals(1, typed.state.settingsRow)
        assertEquals(Page.Settings, typed.state.page)
    }

    @Test
    fun updateRowsToggleTheCheckAndStartAManualCheck() {
        val toggle = reduce(NavState(page = Page.Settings, settingsRow = SettingsRows.AUTO_UPDATE), KeyCommand.Confirm)
        assertEquals(Effect.ToggleAutoUpdate, toggle.effect)
        val check = reduce(NavState(page = Page.Settings, settingsRow = SettingsRows.CHECK_UPDATE), KeyCommand.Confirm)
        assertEquals(Effect.CheckForUpdate, check.effect)
        assertEquals(Page.Settings, check.state.page)
    }

    @Test
    fun hiddenEnterRestoresAndBackReturnsToThatRow() {
        val restore = reduce(NavState(page = Page.Hidden, hiddenSelection = 1), KeyCommand.Confirm, ctx(hidden = 3))
        assertEquals(Effect.Unhide(1), restore.effect)
        assertEquals(Page.Hidden, restore.state.page)
        val back = reduce(NavState(page = Page.Hidden), KeyCommand.Back)
        assertEquals(Page.Settings, back.state.page)
        assertEquals(SettingsRows.HIDDEN, back.state.settingsRow)
    }

    @Test
    fun upFromTheFirstAppFocusesTheLastEventAndEnterOpensIt() {
        val focused = reduce(NavState(pinSelection = 0), KeyCommand.Up, ctx(events = 2))
        assertEquals(1, focused.state.eventFocus)
        val opened = reduce(focused.state, KeyCommand.Confirm, ctx(events = 2))
        assertEquals(Effect.OpenEvent(1), opened.effect)
        val backToApps = reduce(focused.state, KeyCommand.Down, ctx(events = 2, pins = 3))
        assertEquals(-1, backToApps.state.eventFocus)
        assertEquals(0, backToApps.state.pinSelection)
    }

    @Test
    fun lettersOnHomeStillSearchWhenWidgetsExist() {
        val outcome = reduce(NavState(widgetSelection = 1), KeyCommand.Type("m"), ctx())
        assertEquals(Page.Apps, outcome.state.page)
        assertEquals("m", outcome.state.query)
    }

    @Test
    fun ctrlEOpensWidgetEditAndArrowsReorder() {
        val opened = reduce(NavState(), KeyCommand.EditWidgets, ctx(widgets = 2))
        assertEquals(Page.Widgets, opened.state.page)
        val moved = reduce(opened.state.copy(widgetSelection = 0), KeyCommand.Right, ctx(widgets = 2))
        assertEquals(Effect.MoveWidget(0, 1), moved.effect)
        assertEquals(1, moved.state.widgetSelection)
        val removed = reduce(moved.state, KeyCommand.Backspace, ctx(widgets = 2))
        assertEquals(Effect.RemoveWidget(1), removed.effect)
        val added = reduce(opened.state, KeyCommand.Insert, ctx(widgets = 2))
        assertEquals(Effect.AddWidget(1), added.effect)
        val closed = reduce(opened.state, KeyCommand.EditWidgets, ctx(widgets = 2))
        assertEquals(Page.Home, closed.state.page)
    }

    @Test
    fun typingInsideWidgetEditDoesNotStartSearch() {
        val editing = NavState(page = Page.Widgets, widgetSelection = 0)
        val outcome = reduce(editing, KeyCommand.Type("a"), ctx(widgets = 1))
        assertEquals(Page.Widgets, outcome.state.page)
        assertEquals("", outcome.state.query)
    }

    @Test
    fun widgetEditKeysAreK_J_R_X_S_AAndPanelKeys() {
        val editing = NavState(page = Page.Widgets, widgetSelection = 1)
        val c = ctx(widgets = 3)
        assertEquals(Effect.MoveWidget(1, -1), reduce(editing, KeyCommand.Type("k"), c).effect)
        assertEquals(0, reduce(editing, KeyCommand.Type("k"), c).state.widgetSelection)
        assertEquals(Effect.MoveWidget(1, -1), reduce(editing, KeyCommand.Type("u"), c).effect)
        assertEquals(Effect.MoveWidget(1, 1), reduce(editing, KeyCommand.Type("J"), c).effect)
        assertEquals(Effect.MoveWidget(1, 1), reduce(editing, KeyCommand.Type("d"), c).effect)
        assertEquals(Effect.ReplaceWidget(1), reduce(editing, KeyCommand.Type("r"), c).effect)
        assertEquals(Effect.RemoveWidget(1), reduce(editing, KeyCommand.Type("x"), c).effect)
        assertEquals(Effect.ResizeWidget(1), reduce(editing, KeyCommand.Type("s"), c).effect)
        assertEquals(Effect.AddWidget(2), reduce(editing, KeyCommand.Type("a"), c).effect)
        assertEquals(Effect.AddWidget(0), reduce(editing, KeyCommand.Type("t"), c).effect)
        assertEquals(Effect.AddWidget(-1), reduce(editing, KeyCommand.Type("b"), c).effect)
        assertEquals(HomePanel.Feed, reduce(editing, KeyCommand.Type("1"), c).state.panel)
        assertEquals(HomePanel.Apps, reduce(editing, KeyCommand.PanelNext, c).state.panel)
    }

    @Test
    fun widgetEditKeysDoNothingOnAnEmptyPanelExceptAdd() {
        val editing = NavState(page = Page.Widgets)
        val c = ctx(widgets = 0)
        assertEquals(Effect.None, reduce(editing, KeyCommand.Type("r"), c).effect)
        assertEquals(Effect.None, reduce(editing, KeyCommand.Type("x"), c).effect)
        assertEquals(Effect.None, reduce(editing, KeyCommand.Type("k"), c).effect)
        assertEquals(Effect.AddWidget(0), reduce(editing, KeyCommand.Type("a"), c).effect)
        assertEquals(Effect.AddWidget(0), reduce(editing, KeyCommand.Insert, c).effect)
    }

    @Test
    fun movingAtTheEndsKeepsTheSelection() {
        val top = reduce(NavState(page = Page.Widgets, widgetSelection = 0), KeyCommand.Type("k"), ctx(widgets = 3))
        assertEquals(0, top.state.widgetSelection)
        val bottom = reduce(NavState(page = Page.Widgets, widgetSelection = 2), KeyCommand.Type("j"), ctx(widgets = 3))
        assertEquals(2, bottom.state.widgetSelection)
    }

    @Test
    fun pickerArrowsChooseThePositionAndBracketsTheDeck() {
        val picker = NavState(page = Page.WidgetPicker, pickerInsert = -1)
        val c = ctx(widgets = 3)
        val up = reduce(picker, KeyCommand.Left, c).state
        assertEquals(2, up.pickerInsert)
        assertEquals(0, reduce(up.copy(pickerInsert = 0), KeyCommand.Left, c).state.pickerInsert)
        assertEquals(3, reduce(up, KeyCommand.Right, c).state.pickerInsert)
        assertEquals(3, reduce(up.copy(pickerInsert = 3), KeyCommand.Right, c).state.pickerInsert)
        val panel = reduce(picker.copy(pickerInsert = 1), KeyCommand.PanelNext, c).state
        assertEquals(HomePanel.Apps, panel.panel)
        assertEquals(-1, panel.pickerInsert)
        assertEquals(3, NavReducer.insertPosition(-1, 3))
        assertEquals(1, NavReducer.insertPosition(1, 3))
        assertEquals(3, NavReducer.insertPosition(9, 3))
    }

    @Test
    fun whileReplacingThePositionAndPanelStayPut() {
        val picker = NavState(page = Page.WidgetPicker, pickerReplace = 1)
        val c = ctx(widgets = 3)
        assertEquals(picker, reduce(picker, KeyCommand.Left, c).state)
        assertEquals(picker, reduce(picker, KeyCommand.PanelNext, c).state)
        val cancelled = reduce(picker, KeyCommand.Back, c).state
        assertEquals(Page.Widgets, cancelled.page)
        assertEquals(-1, cancelled.pickerReplace)
    }

    @Test
    fun backOnHomeStaysHome() {
        val state = NavState(pinSelection = 1)
        val outcome = reduce(state, KeyCommand.Back)
        assertEquals(state, outcome.state)
        assertEquals(Effect.None, outcome.effect)
        assertEquals(state, reduce(state, KeyCommand.Unhandled).state)
    }

    @Test
    fun storiesPanelArrowsMoveTheStoryFocusAndEnterOpensIt() {
        val feed = NavState(panel = HomePanel.Feed)
        val ctx = ctx().copy(storyCount = 3)
        val down = reduce(feed, KeyCommand.Down, ctx)
        assertEquals(1, down.state.feedFocus)
        assertEquals(0, down.state.pinSelection)
        val last = reduce(down.state.copy(feedFocus = 2), KeyCommand.Down, ctx)
        assertEquals(2, last.state.feedFocus)
        assertEquals(0, reduce(feed, KeyCommand.Up, ctx).state.feedFocus)
        assertEquals(Effect.OpenStory(1), reduce(down.state, KeyCommand.Confirm, ctx).effect)
    }

    @Test
    fun storiesPanelEnterDoesNothingWithoutStoriesAndNeverLaunchesAPin() {
        val outcome = reduce(NavState(panel = HomePanel.Feed), KeyCommand.Confirm, ctx(pins = 3).copy(storyCount = 0))
        assertEquals(Effect.None, outcome.effect)
        val withStories = reduce(NavState(panel = HomePanel.Feed), KeyCommand.Confirm, ctx(pins = 3).copy(storyCount = 2))
        assertEquals(Effect.OpenStory(0), withStories.effect)
    }

    @Test
    fun appsPanelArrowsWalkTheGridAndEnterLaunchesTheTile() {
        val apps = NavState(panel = HomePanel.Apps)
        val ctx = ctx().copy(gridCount = 10)
        val right = reduce(apps, KeyCommand.Right, ctx).state
        assertEquals(1, right.gridFocus)
        val down = reduce(right, KeyCommand.Down, ctx).state
        assertEquals(5, down.gridFocus)
        assertEquals(4, reduce(down, KeyCommand.Left, ctx).state.gridFocus)
        assertEquals(1, reduce(down, KeyCommand.Up, ctx).state.gridFocus)
        assertEquals(Effect.LaunchGrid(5), reduce(down, KeyCommand.Confirm, ctx).effect)
        assertEquals(Page.Home, right.page)
    }

    @Test
    fun appsPanelStopsAtTheEdgesAndDropsToAShortLastRow() {
        val ctx = ctx().copy(gridCount = 10)
        assertEquals(0, reduce(NavState(panel = HomePanel.Apps), KeyCommand.Left, ctx).state.gridFocus)
        assertEquals(0, reduce(NavState(panel = HomePanel.Apps), KeyCommand.Up, ctx).state.gridFocus)
        assertEquals(9, reduce(NavState(panel = HomePanel.Apps, gridFocus = 9), KeyCommand.Right, ctx).state.gridFocus)
        // Tile 7 has no tile below it, but the last row is shorter, so Down lands on the final tile.
        assertEquals(9, reduce(NavState(panel = HomePanel.Apps, gridFocus = 7), KeyCommand.Down, ctx).state.gridFocus)
        assertEquals(9, reduce(NavState(panel = HomePanel.Apps, gridFocus = 9), KeyCommand.Down, ctx).state.gridFocus)
    }

    @Test
    fun centrePanelKeepsItsPinKeys() {
        val ctx = ctx(pins = 3).copy(storyCount = 5, gridCount = 5)
        assertEquals(1, reduce(NavState(), KeyCommand.Down, ctx).state.pinSelection)
        assertEquals(Effect.LaunchPin(0), reduce(NavState(), KeyCommand.Confirm, ctx).effect)
        assertEquals(Effect.ShowActions, reduce(NavState(), KeyCommand.Right, ctx).effect)
    }

    @Test
    fun typingFromTheStoriesOrAppsPanelStillStartsSearch() {
        listOf(HomePanel.Feed, HomePanel.Apps).forEach { panel ->
            val outcome = reduce(NavState(panel = panel), KeyCommand.Type("r"), ctx().copy(storyCount = 3, gridCount = 3))
            assertEquals(Page.Apps, outcome.state.page)
            assertEquals("r", outcome.state.query)
        }
    }

    private fun reduce(
        state: NavState,
        command: KeyCommand,
        context: NavContext = ctx(),
    ) = NavReducer.reduce(state, command, context)

    private fun ctx(pins: Int = 3, results: Int = 5, hidden: Int = 2, widgets: Int = 0, events: Int = 0) = NavContext(
        pinCount = pins,
        resultCount = results,
        hiddenCount = hidden,
        widgetCount = widgets,
        eventCount = events,
    )
}
