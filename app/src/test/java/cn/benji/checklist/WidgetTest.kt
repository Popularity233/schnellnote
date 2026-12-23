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
