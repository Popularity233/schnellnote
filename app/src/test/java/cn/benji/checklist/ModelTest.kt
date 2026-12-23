package cn.benji.checklist

import org.junit.Assert.*
import org.junit.Test

class ModelTest {
    @Test fun checkingRestoresPriorAmount() {
        val a=Item("能量胶",6,4)
        assertEquals(6,a.toggle().amount)
        assertEquals(4,a.toggle().toggle().amount)
        assertFalse(a.toggle().change(5).done)
        assertEquals(5,a.change(5).change(6).toggle().amount)
    }
    @Test fun editsAndBounds() {
        val i=Item("内胎",6,4)
        assertEquals(0,i.change(-1).amount)
        assertEquals(6,i.change(100).amount)
        assertEquals(4,i.retarget(9).amount)
        assertEquals(3,i.retarget(3).amount)
        assertEquals(2,i.retarget(3).toggle().amount)
    }
    @Test fun resetRetainsLatestConfiguration() {
        val n=demoNote()
        val updated=n.copy(groups=n.groups.map { g->g.copy(items=g.items.map { it.retarget(9) }) })
        val next=updated.reset()
        assertEquals(4,updated.items.first().amount)
        assertEquals(0,next.done)
        assertEquals(updated.groups.map { it.name },next.groups.map { it.name })
        assertTrue(next.items.all { it.amount==0&&it.target==9&&it.previous==0 })
    }
    @Test fun archivesPreserveContentAndCreateCopies(){
        val n=demoNote().copy(title="骑行 • 补给 🚴")
        val h=Record(12,3423,n)
        val data=encodeArchive(listOf(Archive(n.reset(),listOf(h))))
        val a=decodeArchive(data).single()
        assertNotEquals(n.id,a.note.id)
        assertEquals(n.title,a.note.title)
        assertEquals(a.note.id,a.records.single().note.id)
        assertEquals(n.items,a.records.single().note.items)
        assertEquals(0,a.note.done)
        assertTrue(runCatching { decodeArchive(data.replace("sprint-checklist-v1","old")) }.isFailure)
    }
    @Test fun disabledTrackingKeepsPreferencesOnly(){
        val p=Prefs(tone=5,size=20,logSearch=false,logRecent=false)
        val x=LocalOptions(p,listOf("耳机"),listOf(12L))
        assertEquals(LocalOptions(p),LocalOptions.parse(x.row().payload))
    }
}
