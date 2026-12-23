package cn.benji.checklist

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class Item(val name:String="", val target:Int=1, val amount:Int=0, val previous:Int=0) {
    val done get() = amount == target
    fun toggle(): Item = if (done) copy(amount=previous.coerceIn(0,target-1)) else copy(amount=target, previous=amount)
    fun change(value:Int): Item {
        val next = value.coerceIn(0,target)
        if (next==amount) return this
        return copy(amount=next, previous=if (next==target) amount else next)
    }
    fun retarget(value:Int):Item {
        val limit=value.coerceIn(1,999)
        val count=amount.coerceAtMost(limit)
        return copy(target=limit,amount=count,previous=if(count==limit && target!=limit) limit-1 else if(count==limit) previous.coerceIn(0,limit-1) else count)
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
        group.copy(items=group.items.map { it.copy(amount=0,previous=0) })
    })
}
data class Record(val id:Long,val time:Long,val note:Note)
data class Prefs(
    val mode:Int=0,val tone:Int=0,val primary:String="#147D87",val tint:String="#A7BCBA",
    val radius:Int=6,val size:Int=17,val font:Int=0,val labels:Boolean=false,val animate:Boolean=true,
    val sort:Int=0,val logSearch:Boolean=true,val logRecent:Boolean=true
)
fun dateText(time:Long):String=SimpleDateFormat("MM/dd",Locale.CHINA).format(Date(time))
fun dateTime(time:Long):String=SimpleDateFormat("yyyy/MM/dd HH:mm",Locale.CHINA).format(Date(time))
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
            JSONObject().put("name",it.name).put("target",it.target).put("amount",it.amount).put("previous",it.previous)
        })
    })
fun Note.json()=asObject().toString()

private fun fromObject(o:JSONObject):Note {
    val groups=o.getJSONArray("groups").list(1000) { g ->
        Group(g.getString("name"),g.getJSONArray("items").list(10000) { row ->
            Item(row.getString("name"),row.getInt("target"),row.getInt("amount"),row.getInt("previous"))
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
            require(it.name.isNotBlank() && it.name.length<=256 && it.target in 1..999 && it.amount in 0..it.target && it.previous in 0 until it.target)
        }
    }
    require(json().toByteArray().size < 800000)
    return this
}
data class Archive(val note:Note, val records:List<Record>)
fun encodeArchive(data:List<Archive>):String = JSONObject().put("format","sprint-checklist-v1")
    .put("notes",data.arr { group ->
        JSONObject().put("current",group.note.asObject()).put("history",group.records.arr { r ->
            JSONObject().put("time",r.time).put("note",r.note.asObject())
        })
    }).toString()
fun decodeArchive(text:String): List<Archive> {
    val obj=JSONObject(text)
    require(obj.getString("format")=="sprint-checklist-v1")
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
