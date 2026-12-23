package cn.benji.checklist

import org.junit.Assert.*
import org.junit.Test

class ModelTest {
    @Test fun checkingRestoresPriorAmount() {
        val a=Item("能量胶",6,4)
        assertEquals("6",a.toggle().amountText)
        assertEquals("4",a.toggle().toggle().amountText)
        assertFalse(a.toggle().change(Quantity.whole(5)).done)
        assertEquals("5",a.change(Quantity.whole(5)).change(Quantity.whole(6)).toggle().amountText)
    }
    @Test fun editsAndBounds() {
        val i=Item("内胎",6,4)
        assertEquals("0",i.step(false).step(false).step(false).step(false).step(false).amountText)
        assertEquals("6",i.change(Quantity.whole(100)).amountText)
        assertEquals("4",i.retarget(Quantity.whole(9)).amountText)
        assertEquals("3",i.retarget(Quantity.whole(3)).amountText)
        assertEquals("2",i.retarget(Quantity.whole(3)).toggle().amountText)
    }
    @Test fun resetRetainsLatestConfiguration() {
        val n=demoNote()
        val updated=n.copy(groups=n.groups.map { g->g.copy(items=g.items.map { it.retarget(Quantity.whole(9)) }) })
        val next=updated.reset()
        assertEquals("4",updated.items.first().amountText)
        assertEquals(0,next.done)
        assertEquals(updated.groups.map { it.name },next.groups.map { it.name })
        assertTrue(next.items.all { it.amount==Quantity.ZERO && it.targetText=="9" && it.previous==Quantity.ZERO })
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
        assertTrue(runCatching { decodeArchive(data.replace("sprint-checklist-v2","old")) }.isFailure)
    }
    @Test fun disabledTrackingKeepsPreferencesOnly(){
        val p=Prefs(tone=5,size=20,logSearch=false,logRecent=false)
        val x=LocalOptions(p,listOf("耳机"),listOf(12L))
        assertEquals(LocalOptions(p),LocalOptions.parse(x.row().payload))
    }

    @Test fun exactAmountsAndUnitsSurviveHistoryAndBackup(){
        val meat = Item("鸡胸肉",400,150,150,"g")
        val liquid = Item("水",1500,750,750,"ml")
        val rope = Item("绳", Quantity(1500), Quantity(375), unit="m")
        val note = demoNote().copy(groups=listOf(Group("清点",listOf(meat,liquid,rope))))
        assertEquals("150/400 g", meat.progressText)
        assertEquals("150/400 g", meat.toggle().toggle().progressText)
        assertEquals("750/1500 ml", liquid.progressText)
        assertEquals("0.375/1.5 m", rope.progressText)
        assertEquals("0.475/1.5 m", rope.step(true).progressText)
        assertEquals("0.375/1.5 m", rope.step(true).step(false).progressText)
        val archive = Archive(note.reset(),listOf(Record(1,19,note)))
        val restored = decodeArchive(encodeArchive(listOf(archive))).single()
        assertEquals(note.groups,restored.records.single().note.groups)
        assertEquals(listOf("0/400 g","0/1500 ml","0/1.5 m"),restored.note.items.map { it.progressText })
        assertEquals(note,decodeNote(note.json()))
    }
    @Test fun decimalEntryAndPastedUnits(){
        listOf("0.0001","-1","1,2.3","1e4","1000000","...","").forEach { assertNull(Quantity.parse(it)) }
        assertEquals("1.5",Quantity.parse("1.500").toString())
        assertEquals("0.125",Quantity.parse(".125").toString())
        assertEquals("999999.999",Quantity.parse("999999.999").toString())
        assertEquals("400" to "g",splitMeasurement("400g"))
        assertEquals("1.5" to "m",splitMeasurement("1.50 m"))
        assertEquals("1500" to "ml",splitMeasurement("1500 mL"))
        assertEquals("0.25" to "kg",splitMeasurement("0.25kg"))
        assertNull(splitMeasurement("-100g"))
        assertFalse(validUnit("m\n"))
        assertTrue(validUnit("小盒"))
    }
}
