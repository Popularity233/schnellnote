package cn.benji.checklist

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,35],qualifiers="zh-rCN-w360dp-h800dp-xhdpi")
class UiTest {
    private val ui=createAndroidComposeRule<MainActivity>()
    @get:Rule val rules=org.junit.rules.RuleChain.outerRule(object:org.junit.rules.ExternalResource(){
        override fun before(){
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
            org.robolectric.util.ReflectionHelpers.setStaticField(Store::class.java,"single",null)
        }
    }).around(ui)
    private fun waitForTitle() {
        ui.waitUntil(15000) { ui.onAllNodesWithText("自行车比赛").fetchSemanticsNodes().isNotEmpty() }
    }
    private fun click(label:String){ui.onNodeWithText(label).performClick();ui.waitForIdle()}
    private fun icon(label:String){ui.onNodeWithContentDescription(label).performClick();ui.waitForIdle()}

    @Test fun countUndoResetAndReview(){
        waitForTitle()
        click("自行车比赛")
        ui.onNodeWithContentDescription("已办 4，目标 6").assertExists()
        click("能量胶")
        ui.onNodeWithContentDescription("已办 6，目标 6").assertExists()
        click("能量胶")
        ui.onNodeWithContentDescription("已办 4，目标 6").assertExists()
        icon("能量胶加一")
        ui.onNodeWithContentDescription("已办 5，目标 6").assertExists()
        click("保存本轮")
        ui.onNodeWithContentDescription("已办 5，目标 6").assertExists()
        icon("能量胶减一")
        click("重置进度")
        click("取消")
        ui.onNodeWithContentDescription("已办 4，目标 6").assertExists()
        click("重置进度")
        click("确认重置")
        ui.onNodeWithContentDescription("已办 0，目标 6").assertExists()
        click("使用历史")
        icon("查看记录")
        ui.onNodeWithContentDescription("已办 5，目标 6").assertExists()
    }
    @Test fun createSearchAndTheme(){
        waitForTitle()
        icon("新建便签")
        ui.onNodeWithContentDescription("便签题目").performTextInput("跑步")
        ui.onNodeWithContentDescription("物品名称").performTextInput("毛巾")
        click("保存")
        ui.onNodeWithText("毛巾").assertExists()
        click("毛巾")
        ui.onNodeWithContentDescription("已办 1，目标 1").assertExists()
        icon("返回")
        icon("搜索")
        ui.onNodeWithContentDescription("搜索便签").performTextInput("毛巾")
        click("搜索")
        ui.onNodeWithContentDescription("搜索便签").assertIsNotFocused()
        ui.onNodeWithText("共找到 1 处匹配").assertExists()
        ui.waitForIdle()
        icon("设置")
        ui.onNodeWithContentDescription("设置").assertIsSelected()
        click("暗色")
        ui.onNodeWithText("暗色").assertIsSelected()
        ui.onNodeWithText("宋体").performScrollTo().performClick()
        ui.onNode(hasText("宋体") and isSelected()).assertExists()
        click("偏好")
        ui.onNodeWithText("记录搜索历史").assertExists()
    }
    @Test fun launchesHomeAndOpensWidgetNote() {
        waitForTitle()
        val store=ui.runOnIdle { androidx.lifecycle.ViewModelProvider(ui.activity)[NotesModel::class.java] }
        val n=ui.runOnIdle { store.notes.single() }
        ui.runOnIdle { store.fromWidget(n.id) }
        ui.onNodeWithText("能量胶").assertExists()
        ui.runOnIdle {
            assertEquals(n.id,store.active)
            store.preferences(Prefs(mode=2,font=2,radius=25,size=21,tone=4))
        }
        ui.runOnIdle { store.resetProgress() }
        ui.onNodeWithContentDescription("已办 0，目标 6").assertExists()
        ui.runOnIdle {
            assertEquals(0,store.notes.single().done)
            assertTrue(store.records.isEmpty())
            store.close()
        }
        ui.runOnIdle { store.create() }
        ui.onNodeWithContentDescription("便签题目").assertExists()
    }

    @Test fun enterGramsSaveAndSearch(){
        waitForTitle()
        icon("新建便签")
        ui.onNodeWithContentDescription("便签题目").performTextInput("便当")
        ui.onNodeWithContentDescription("物品名称").performTextInput("鸡胸肉")
        ui.onNodeWithContentDescription("目标").performTextReplacement("400")
        icon("选择单位")
        click("g")
        click("保存")
        icon("已办 0 g，目标 400 g")
        ui.onNodeWithContentDescription("已办数量").performTextReplacement("150")
        click("确定")
        click("鸡胸肉")
        ui.onNodeWithContentDescription("已办 400 g，目标 400 g").assertExists()
        click("鸡胸肉")
        ui.onNodeWithContentDescription("已办 150 g，目标 400 g").assertExists()
        click("保存本轮")
        ui.onNodeWithContentDescription("已办 150 g，目标 400 g").assertExists()
        click("重置进度")
        click("确认重置")
        ui.onNodeWithContentDescription("已办 0 g，目标 400 g").assertExists()
        click("使用历史")
        icon("查看记录")
        ui.onNodeWithContentDescription("已办 150 g，目标 400 g").assertExists()
        icon("返回")
        icon("返回")
        icon("返回")
        icon("搜索")
        ui.onNodeWithContentDescription("搜索便签").performTextInput("鸡胸肉")
        ui.onNodeWithText("0/400 g").assertExists()
    }
    @Test fun decimalAndResetWithoutSnapshot(){
        waitForTitle()
        icon("新建便签")
        ui.onNodeWithContentDescription("便签题目").performTextInput("工具")
        ui.onNodeWithContentDescription("物品名称").performTextInput("布料")
        ui.onNodeWithContentDescription("目标").performTextReplacement("1.5m")
        click("保存")
        icon("布料加0.1 m")
        ui.onNodeWithContentDescription("已办 0.1 m，目标 1.5 m").assertExists()
        click("重置进度")
        click("确认重置")
        ui.onNodeWithContentDescription("已办 0 m，目标 1.5 m").assertExists()
        click("使用历史")
        ui.onNodeWithContentDescription("查看记录").assertDoesNotExist()
    }

    @Test fun editExistingKeepOldHistoryAndUseCustomUnits() {
        waitForTitle()
        click("自行车比赛")
        click("保存本轮")
        click("编辑")
        ui.onAllNodesWithContentDescription("选择单位")[0].performClick()
        val custom = ui.onNodeWithContentDescription("自定义单位")
        custom.performScrollTo().performTextInput("小袋")
        click("使用自定义单位")
        ui.onAllNodesWithContentDescription("目标")[0].performTextReplacement("12")
        click("保存")
        ui.onNodeWithContentDescription("已办 4 小袋，目标 12 小袋").assertExists()
        click("重置进度")
        click("确认重置")
        ui.onNodeWithContentDescription("已办 0 小袋，目标 12 小袋").assertExists()
        click("使用历史")
        icon("查看记录")
        ui.onNodeWithContentDescription("已办 4，目标 6").assertExists()
    }
}
