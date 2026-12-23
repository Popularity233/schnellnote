package cn.benji.checklist

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="zh-rCN-w360dp-h800dp-xhdpi")
class WidgetTest {
    @Test fun measuredItemsShowFullQuantitiesOnWideAndNarrowHomesOnly() {
        val context:Context = RuntimeEnvironment.getApplication()
        val note = Note(title = "采购", groups = listOf(Group(items = listOf(
            Item("鸡胸肉", 400, 150, 150, "g"), Item("布料", Quantity(1500), unit = "m")
        ))))
        val draw = ChecklistWidget.Companion.javaClass.getDeclaredMethod("draw",
            Context::class.java, Integer.TYPE, Bundle::class.java, Note::class.java,
            java.lang.Boolean.TYPE, Integer.TYPE).apply { isAccessible = true }
        fun render(width: Int, category: Int): View {
            val options = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, width)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 200)
                putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, category)
            }
            val views = draw.invoke(ChecklistWidget.Companion, context, 42, options, note, true, 0) as RemoteViews
            return views.apply(context, FrameLayout(context))
        }
        for (width in listOf(188, 360)) {
            val root = render(width, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
            val rows = root.findViewById<LinearLayout>(R.id.widget_rows)
            assertEquals(2, rows.childCount)
            assertEquals("150/400 g", rows.getChildAt(0).findViewById<TextView>(R.id.widget_item_count).text.toString())
            assertEquals("0/1.5 m", rows.getChildAt(1).findViewById<TextView>(R.id.widget_item_count).text.toString())
        }
        val safe = render(360, AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD)
        assertEquals(0, safe.findViewById<LinearLayout>(R.id.widget_rows).childCount)
        assertEquals("0/2", safe.findViewById<TextView>(R.id.widget_count).text.toString())
    }

    @Test fun browseHomePagesAndHideDetailsElsewhere() {
        val context:Context=RuntimeEnvironment.getApplication()
        val demo=demoNote()
        val draw=ChecklistWidget.Companion.javaClass.getDeclaredMethod("draw",
            Context::class.java, Integer.TYPE,Bundle::class.java,Note::class.java,
            java.lang.Boolean.TYPE,Integer.TYPE).apply{isAccessible=true}
        fun render(category:Int,page:Int=0):View {
            val options=Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,110)
                if(category!=0)putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,category)
            }
            val views=draw.invoke(ChecklistWidget.Companion,context,42,options,demo,true,page) as RemoteViews
            return views.apply(context,FrameLayout(context))
        }
        val home=AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
        val first=render(home)
        assertEquals(demo.title,first.findViewById<TextView>(R.id.widget_title).text.toString())
        assertEquals("能量胶",first.findViewById<TextView>(R.id.widget_item_name).text.toString())
        assertEquals("4/6",first.findViewById<TextView>(R.id.widget_item_count).text.toString())
        assertEquals(View.VISIBLE,first.findViewById<View>(R.id.widget_next).visibility)
        val second=render(home,1)
        assertNotEquals("能量胶",second.findViewById<TextView>(R.id.widget_item_name).text.toString())
        for(other in listOf(AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD,0)) {
            val safe=render(other)
            assertEquals(0,safe.findViewById<LinearLayout>(R.id.widget_rows).childCount)
            assertEquals("清点进度",safe.findViewById<TextView>(R.id.widget_title).text.toString())
            assertEquals("3/6",safe.findViewById<TextView>(R.id.widget_count).text.toString())
        }
    }
}
