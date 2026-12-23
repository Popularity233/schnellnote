package cn.benji.checklist

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// Decimal quantities are exact, including after repeated +/- operations and backup.
data class Quantity(val milli: Int) : Comparable<Quantity> {
    init { require(milli in 0..999_999_999) }
    override fun compareTo(other: Quantity) = milli.compareTo(other.milli)
    override fun toString(): String {
        val whole = milli / 1000
        val fraction = (milli % 1000).toString().padStart(3, '0').trimEnd('0')
        return if (fraction.isEmpty()) whole.toString() else "$whole.$fraction"
    }
    companion object {
        val ZERO = Quantity(0)
        private val pattern = Regex("""(?:[0-9]{1,6}(?:\.[0-9]{0,3})?|\.[0-9]{1,3})""")
        fun whole(n: Int) = Quantity(Math.multiplyExact(n, 1000))
        fun parse(raw: String): Quantity? {
            val number = raw.trim().replace('。', '.').replace('．', '.').replace(',', '.')
            if (!pattern.matches(number)) return null
            val integral = number.substringBefore('.').ifEmpty { "0" }.toInt()
            val fraction = number.substringAfter('.', "").padEnd(3, '0').toInt()
            return Quantity(integral * 1000 + fraction)
        }
    }
}

val unitGroups = listOf(
    "重量" to listOf("g", "kg", "mg", "斤", "两"),
    "容量" to listOf("ml", "L", "杯", "勺"),
    "长度" to listOf("m", "cm", "mm", "km"),
    "计数" to listOf("个", "件", "份", "包", "瓶", "盒", "袋", "片", "次")
)
fun validUnit(value: String): Boolean = value.length <= 8 && value == value.trim() &&
    value.none { it.isISOControl() || it.isWhitespace() } &&
    (value.isEmpty() || value.first().isLetter() || value.first() in "°%㎡㎥μ")

// Also accept a complete measurement pasted from a recipe, such as "400g".
private val pastedMeasurement = Regex("""([0-9.,。．]+)\s*([a-zA-Z\u3400-\u9fffμ°%㎡㎥][a-zA-Z\u3400-\u9fffμ°%㎡㎥²³/]{0,7})""")
fun splitMeasurement(text: String): Pair<String, String>? {
    val m = pastedMeasurement.matchEntire(text.trim()) ?: return null
    val value = Quantity.parse(m.groupValues[1]) ?: return null
    val raw = m.groupValues[2]
    val unit = unitGroups.flatMap { it.second }.firstOrNull { it.equals(raw, ignoreCase = true) } ?: raw
    if (!validUnit(unit)) return null
    return value.toString() to unit
}

data class Item(
    val name: String,
    val target: Quantity,
    val amount: Quantity = Quantity.ZERO,
    val previous: Quantity = Quantity.ZERO,
    val unit: String = ""
) {
    constructor(name: String = "", target: Int = 1, amount: Int = 0, previous: Int = 0, unit: String = "") :
        this(name, Quantity.whole(target), Quantity.whole(amount), Quantity.whole(previous), unit)

    val done get() = amount == target
    val amountText get() = amount.toString()
    val targetText get() = target.toString()
    val suffix get() = if (unit.isEmpty()) "" else " $unit"
    val progressText get() = "$amountText/$targetText$suffix"
    val spokenProgress get() = "已办 $amountText$suffix，目标 $targetText$suffix"
    private val increment get() = when {
        target.milli % 1000 == 0 -> 1000
        target.milli % 100 == 0 -> 100
        target.milli % 10 == 0 -> 10
        else -> 1
    }
    val stepText get() = Quantity(increment).toString()
    fun toggle(): Item = if (done) copy(amount = previous) else copy(amount = target, previous = amount)
    fun change(value: Quantity): Item {
        val next = value.coerceAtMost(target)
        if (next == amount) return this
        return copy(amount = next, previous = if (next == target) amount else next)
    }
    fun step(up: Boolean) = change(Quantity((amount.milli + if (up) increment else -increment).coerceIn(0, target.milli)))
    fun retarget(value: Quantity): Item {
        require(value > Quantity.ZERO)
        if (value == target) return this
        val count = amount.coerceAtMost(value)
        val adjusted = copy(target = value, amount = count)
        val undo = if (count == value) Quantity(value.milli - adjusted.increment) else count
        return adjusted.copy(previous = undo)
    }
}
data class Group(val name:String="清单",val items:List<Item> = emptyList())
data class Note(
    val id:Long=0, val title:String="", val description:String="",val icon:String="notes",
    val created:Long=System.currentTimeMillis(),val updated:Long=created,val groups:List<Group> = emptyList()
) {
    val items get()=groups.flatMap { it.items }
    val done get()=groups.sumOf { group -> group.items.count { it.done } }
    val total get()=groups.sumOf { it.items.size }
    val finished get()=total>0 && total==done
    fun reset(now:Long=System.currentTimeMillis())=copy(updated=now,groups=groups.map { group ->
        group.copy(items=group.items.map { it.copy(amount=Quantity.ZERO,previous=Quantity.ZERO) })
    })
}
data class Record(val id:Long,val time:Long,val note:Note)
data class Prefs(
    val mode:Int=0,val tone:Int=0,val primary:String="#147D87",val tint:String="#A7BCBA",
    val radius:Int=6,val size:Int=17,val font:Int=0,val labels:Boolean=false,val animate:Boolean=true,
    val sort:Int=0,val logSearch:Boolean=true,val logRecent:Boolean=true
)
fun dateText(time:Long):String=SimpleDateFormat("MM/dd",Locale.CHINA).format(Date(time))
fun dateTime(time:Long):String=SimpleDateFormat("yyyy/MM/dd HH:mm:ss",Locale.CHINA).format(Date(time))
fun newId(): Long = (UUID.randomUUID().mostSignificantBits and Long.MAX_VALUE).coerceAtLeast(1)
fun demoNote()=Note(newId(),"自行车比赛","千岛湖环湖赛，出发前核对骑行装备","bike",groups=listOf(
    Group("随身补给",listOf(Item("能量胶",6,4,4),Item("骑行水壶",2,2,1),Item("电解质片",3,1,1))),
    Group("骑行装备",listOf(Item("骑行头盔",1,1),Item("骑行手套",1,1),Item("备用内胎",2)))
))

private fun <T> List<T>.arr(encode:(T)->Any) = JSONArray().also { a->forEach { a.put(encode(it)) } }
private fun <T> JSONArray.list(max:Int,read:(JSONObject)->T):List<T> {
    require(length()<=max)
    return List(length()) { read(getJSONObject(it)) }
}
private fun Note.asObject()=JSONObject()
    .put("id",id).put("title",title).put("description",description).put("icon",icon)
    .put("created",created).put("updated",updated).put("groups",groups.arr { g ->
        JSONObject().put("name",g.name).put("items",g.items.arr { it ->
            JSONObject().put("name",it.name).put("target",it.targetText).put("amount",it.amountText)
                .put("previous",it.previous.toString()).put("unit",it.unit)
        })
    })
fun Note.json()=asObject().toString()

private fun fromObject(o:JSONObject):Note {
    val groups=o.getJSONArray("groups").list(1000) { g ->
        Group(g.getString("name"),g.getJSONArray("items").list(10000) { row ->
            fun quantity(key: String) = requireNotNull(Quantity.parse(row.get(key).toString()))
            Item(row.getString("name"),quantity("target"),quantity("amount"),quantity("previous"),
                if(row.has("unit")) row.getString("unit") else "")
        })
    }
    return Note(o.getLong("id"),o.getString("title"),o.getString("description"),o.getString("icon"),
        o.getLong("created"),o.getLong("updated"),groups)
}
fun decodeNote(text:String)=fromObject(JSONObject(text))
fun Note.checked():Note {
    require(title.isNotBlank() && title.length<=128 && description.length<=1024 && icon.length<=50)
    require(created>0 && updated>0 && groups.size in 1..1000 && total in 1..10000)
    groups.forEach { group->
        require(group.name.length<=128 && group.items.isNotEmpty())
        group.items.forEach {
            require(it.name.isNotBlank() && it.name.length<=256 && validUnit(it.unit) &&
                it.target > Quantity.ZERO && it.amount <= it.target && it.previous < it.target)
        }
    }
    require(json().toByteArray().size < 800000)
    return this
}
data class Archive(val note:Note, val records:List<Record>)
fun encodeArchive(data:List<Archive>):String = JSONObject().put("format","sprint-checklist-v2")
    .put("notes",data.arr { group ->
        JSONObject().put("current",group.note.asObject()).put("history",group.records.arr { r ->
            JSONObject().put("time",r.time).put("note",r.note.asObject())
        })
    }).toString()
fun decodeArchive(text:String): List<Archive> {
    val obj=JSONObject(text)
    require(obj.getString("format") in setOf("sprint-checklist-v1", "sprint-checklist-v2"))
    return obj.getJSONArray("notes").list(5000) { entry ->
        val id=newId()
        val note=fromObject(entry.getJSONObject("current")).checked().copy(id=id)
        val records=entry.getJSONArray("history").list(10000) { h ->
            val time=h.getLong("time")
            require(time>0)
            Record(newId(),time,fromObject(h.getJSONObject("note")).checked().copy(id=id))
        }
        Archive(note,records)
    }.also { require(it.isNotEmpty()) }
}
