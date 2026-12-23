package cn.benji.checklist

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyDataTest {
    // Literal v0.1.0 payloads: JSON numbers, no unit field. Do not generate these
    // with the current model, so future schema changes cannot silently alter the input.
    private val current = """{"id":73,"title":"自行车比赛","description":"千岛湖环湖赛","icon":"bike","created":1760313600000,"updated":1766188800000,"groups":[{"name":"随身补给","items":[{"name":"能量胶","target":6,"amount":4,"previous":4},{"name":"骑行水壶","target":2,"amount":2,"previous":1}]}]}"""
    private val previous = """{"id":73,"title":"自行车比赛","description":"长距离训练","icon":"bike","created":1760313600000,"updated":1763164800000,"groups":[{"name":"随身补给","items":[{"name":"能量胶","target":10,"amount":10,"previous":7}]}]}"""
    private val archive = """{"format":"sprint-checklist-v1","notes":[{"current":$current,"history":[{"time":1763251200000,"note":$previous}]}]}"""

    // Independent V1 test vector for the exact UTF-8 archive above. Generated with
    // Node crypto using the shipped SPRINT01 header and PBKDF2/AES-GCM parameters.
    private val encrypted = Base64.getMimeDecoder().decode("""
        U1BSSU5UMDFvfNk6trg1YLYwq77CuxAAeptEw/cFisL0k2VCsexg9ktIreLZUEaSWLU02TnePfm6XfvygDjz
        2krZmDmqXoCaVRF2j/SMdueLYCaSGXM2caEDTZggxieNlQXLw1NZIHQT7Pcc6ieL87g6qaBf0B3Z2u7CpOlP
        O4BdKw7n/TnmaSCFiPPG+hVprlskKGP+2DbvK+uOVY5RhXUW3keFjLsw1Lic/17ROeb8pDjjO9q+XH8HtyWW
        NBJ9gkryvxHxhVFVhFpjYE7M9E0grttMy4w1PHA9knxGaXvZAeIccJBE1G1MKjAg2iZ2KP9mM9sO5Y5k3SDp
        jeEmQQ41zx5iPcepDYEVMHcbLDh6k0SfMYbYaDqzuIQXRzS6M5hg8Sh581peaMd9HOYR/iMTI6EVfzUhy4qS
        s2sNnhIagjhf4C/pKV79IO38OPSLD4ihutz+qbAwRoG7bYHT+d/RuqFSVjxf2gEDZaXxYaqdSJGc2bxjl0OC
        UgwUFbV9HlSrAK4aqDyhr0w2NJ6WYK37Lwb11EFbYzOWuQx0xU+lcm82nmqUntwLzii2D8jqArsnuLWOccge
        PsM6oONsYR87XHSdZMT2Y/6sCOj8dTdQtkrl1Fse3s06KYAbyR3IRVJF2d0oqhaxwVls+1yb/j6zo7EZZjSp
        8f2T/rhP2vMgYE7h9i7zmMipg5o37vt0l6sPMIk/IFfy8EzKPr7ja7mZwiRHWgDkXhskbLr1xB/PN6nSGLVa
        wYhonRzy6VYmZplWaw3r1Kt0z+xibcNLUSoPzOQpEs0km4QsEyivlh2Lg7C5M87ThSdCl+DJ9Qe/pF5OySgx
        nuKeWFJrJmxDx8BSK7k2A9PFiFLQCr8C6h0AlO7aY4eS211LpXSrBap6iXc=
    """)

    @Test fun oldDatabaseRowsKeepCountsAndPriorValues() {
        val note = decodeNote(current)
        assertEquals(73L, note.id)
        assertEquals("自行车比赛", note.title)
        assertEquals("千岛湖环湖赛", note.description)
        assertEquals("随身补给", note.groups.single().name)
        assertEquals(1, note.done)
        assertEquals(2, note.total)
        assertTrue(note.items.all { it.unit == "" })
        val gel = note.items.first()
        assertEquals("能量胶", gel.name)
        assertEquals("4", gel.amountText)
        assertEquals("6", gel.targetText)
        assertEquals("4/6", gel.progressText)
        assertFalse(gel.done)
        assertEquals("6/6", gel.toggle().progressText)
        assertEquals("4/6", gel.toggle().toggle().progressText)
        assertEquals("1/2", note.items.last().toggle().progressText)
        val old = decodeNote(previous)
        assertTrue(old.finished)
        assertEquals("7/10", old.items.single().toggle().progressText)
        assertEquals("7/10", decodeNote(old.json()).items.single().toggle().progressText)
    }

    @Test fun resetKeepsLatestTargetsAndDoesNotMutateHistory() {
        val entry = decodeArchive(archive).single()
        val reset = entry.note.reset(1766275200000L)
        assertEquals(listOf("0/6", "0/2"), reset.items.map { it.progressText })
        assertEquals(0, reset.done)
        assertTrue(reset.items.all { it.unit == "" && it.toggle().toggle().amountText == "0" })
        assertEquals(listOf("4/6", "2/2"), entry.note.items.map { it.progressText })
        assertEquals("10/10", entry.records.single().note.items.single().progressText)
    }

    @Test fun encryptedV1ImportAndReexportKeepHistoryWithEachCopy() {
        val password = "Testv101".toCharArray()
        val plaintext = BackupCodec.decrypt(BackupCodec.read(encrypted.inputStream()), password)
        assertEquals(archive, plaintext)
        val first = decodeArchive(plaintext).single()
        assertNotEquals(73L, first.note.id)
        val file = BackupCodec.encrypt(encodeArchive(listOf(first)), password)
        val restored = decodeArchive(BackupCodec.decrypt(file, password)).single()
        assertNotEquals(first.note.id, restored.note.id)
        assertNotEquals(first.records.single().id, restored.records.single().id)
        for (copy in listOf(first, restored)) {
            val record = copy.records.single()
            assertEquals(copy.note.id, record.note.id)
            assertEquals(1763251200000L, record.time)
            assertEquals("千岛湖环湖赛", copy.note.description)
            assertEquals("长距离训练", record.note.description)
            assertEquals(listOf("4/6", "2/2"), copy.note.items.map { it.progressText })
            assertEquals("1/2", copy.note.items.last().toggle().progressText)
            assertEquals("10/10", record.note.items.single().progressText)
            assertEquals("7/10", record.note.items.single().toggle().progressText)
            assertTrue((copy.note.items + record.note.items).all { it.unit == "" })
        }
    }
}
