package cn.benji.checklist

import androidx.room.Room
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="zh-rCN-w360dp-h800dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class DeviceTest {
    @Test fun savingAndResettingAreIndependentAndFirstRunIsOneTime(){
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),Store::class.java)
            .allowMainThreadQueries().build()
        try{
            val dao=db.dao()
            dao.initial()
            val first=dao.notes().single()
            val item=first.items.first()
            assertEquals("4", item.amountText)
            val completed=first.copy(groups=first.groups.map{g->g.copy(items=g.items.map{it.change(it.target)})})
            dao.save(completed.asRow())
            assertTrue(dao.notes().single().finished)
            val r=Record(21L,100L,completed)
            dao.insert(r.asRow())
            assertTrue(dao.notes().single().finished)
            assertEquals(1,dao.records(first.id).size)
            dao.save(completed.reset().asRow())
            assertEquals(1,dao.records(first.id).size)
            assertEquals(0,dao.notes().single().done)
            assertEquals(completed,dao.records(first.id).single().note)
            val payload=encodeArchive(dao.archive())
            val restored=decodeArchive(payload)
            dao.merge(restored)
            assertEquals(2,dao.notes().size)
            val second=restored.single().note
            assertTrue(dao.records(second.id).single().note.finished)
            dao.remove(second.id,LocalOptions())
            dao.remove(first.id,LocalOptions())
            dao.initial()
            assertTrue(dao.notes().isEmpty())
            assertTrue(dao.records(first.id).isEmpty())
        } finally {db.close()}
    }
}
