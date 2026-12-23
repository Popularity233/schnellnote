package cn.benji.checklist

import android.content.Context
import androidx.room.*
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName="notes")
data class SavedNote(@PrimaryKey val id:Long, val changed:Long, val payload:String)
@Entity(tableName="rounds",indices=[Index("owner")])
data class SavedRound(@PrimaryKey val id:Long, val owner:Long,val time:Long, val payload:String)
@Entity(tableName="state")
data class Setting(@PrimaryKey val name:String,val payload:String)

@Dao
abstract class ChecklistDao {
    @Query("SELECT * FROM notes ORDER BY changed DESC") abstract fun rows():List<SavedNote>
    fun notes()=rows().map { decodeNote(it.payload) }
    @Query("SELECT * FROM rounds WHERE owner=:key ORDER BY time DESC") abstract fun byNote(key:Long):List<SavedRound>
    fun records(key:Long)=byNote(key).map { Record(it.id,it.time,decodeNote(it.payload)) }
    @Insert(onConflict=OnConflictStrategy.REPLACE) abstract fun save(n:SavedNote)
    @Insert abstract fun add(n:SavedNote)
    @Insert abstract fun insert(r:SavedRound)
    @Query("DELETE FROM notes WHERE id=:key") abstract fun removeNote(key:Long)
    @Query("DELETE FROM rounds WHERE owner=:key") abstract fun removeRecords(key:Long)
    @Query("SELECT payload FROM state WHERE name=:name") abstract fun setting(name:String):String?
    @Insert(onConflict=OnConflictStrategy.REPLACE) abstract fun put(v:Setting)

    @Transaction
    open fun initial() {
        if(setting("initialized")==null){
            if(rows().isEmpty())save(demoNote().asRow())
            put(Setting("initialized","yes"))
        }
    }
    @Transaction
    open fun restart(snapshot:Record,next:Note) {
        insert(snapshot.asRow())
        save(next.asRow())
    }
    @Transaction
    open fun remove(key:Long,state:LocalOptions){
        removeRecords(key);removeNote(key);put(state.row())
    }
    @Transaction
    open fun merge(data:List<Archive>) {
        for(entry in data) {
            add(entry.note.asRow())
            entry.records.forEach { insert(it.asRow()) }
        }
    }
    @Transaction
    open fun archive()=notes().map { Archive(it,records(it.id)) }
}
fun Note.asRow()=SavedNote(id,updated,json())
fun Record.asRow()=SavedRound(id,note.id,time,note.json())

@Database(entities=[SavedNote::class,SavedRound::class,Setting::class],version=1)
abstract class Store : RoomDatabase() {
    abstract fun dao(): ChecklistDao
    companion object {
        @Volatile private var single:Store?=null
        fun db(context: Context):Store=single?:synchronized(this){
            single?:Room.databaseBuilder(context.applicationContext,Store::class.java,"checklists.db")
                .build().also { single=it }
        }
    }
}

data class LocalOptions(val prefs:Prefs=Prefs(),val searches:List<String> = emptyList(),val recent:List<Long> = emptyList()) {
    fun row():Setting=with(prefs){
        Setting("options",JSONObject().put("mode",mode).put("tone",tone).put("primary",primary).put("tint",tint)
            .put("radius",radius).put("size",size).put("font",font).put("labels",labels).put("animate",animate)
            .put("sort",sort).put("logSearch",logSearch).put("logRecent",logRecent)
            .put("searches",JSONArray(if(logSearch) searches else emptyList<String>()))
            .put("recent",JSONArray(if(logRecent) recent else emptyList<Long>())).toString())
    }
    fun change(p:Prefs)=LocalOptions(p, if(p.logSearch)searches else emptyList(),if(p.logRecent)recent else emptyList())
    companion object {
        fun parse(text:String?):LocalOptions {
            if(text==null)return LocalOptions()
            val j=JSONObject(text)
            val p=Prefs(j.optInt("mode"),j.optInt("tone"),j.optString("primary","#147D87"),j.optString("tint","#A7BCBA"),
                j.optInt("radius",6),j.optInt("size",17),j.optInt("font"),j.optBoolean("labels"),j.optBoolean("animate",true),
                j.optInt("sort"),j.optBoolean("logSearch",true),j.optBoolean("logRecent",true))
            val words=j.optJSONArray("searches")?:JSONArray()
            val ids=j.optJSONArray("recent")?:JSONArray()
            return LocalOptions(p,List(words.length()){words.getString(it)},List(ids.length()){ids.getLong(it)}).change(p)
        }
    }
}
