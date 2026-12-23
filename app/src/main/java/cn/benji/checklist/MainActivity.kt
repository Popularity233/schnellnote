package cn.benji.checklist

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.util.concurrent.Executors

// A single FIFO writer keeps rapid taps, a reset, and the next edit in user order.
// Jobs use the application context so an Activity closing does not drop pending saves.
private val disk=Executors.newSingleThreadExecutor().asCoroutineDispatcher()
private val writer=CoroutineScope(SupervisorJob()+disk)
private val main=Dispatchers.Main.immediate

class NotesModel(app:Application,private val handle:SavedStateHandle):AndroidViewModel(app) {
    private val dao get()=Store.db(getApplication()).dao()
    var loaded by mutableStateOf(false);private set
    var problem by mutableStateOf(false);private set
    var notes by mutableStateOf(emptyList<Note>());private set
    var options by mutableStateOf(LocalOptions());private set
    var records by mutableStateOf(emptyList<Record>());private set
    var active by mutableStateOf(handle.get<Long>("active"));private set
    val groupIndex get()=handle.get<Int>("group")?:-1
    val itemIndex get()=handle.get<Int>("item")?:-1
    private var request:Long?=null
    private var epoch=0
    private var widgetJob:Job?=null
    init { load() }
    private fun select(id:Long?,g:Int=-1,i:Int=-1){
        active=id;handle["active"]=id;handle["group"]=g;handle["item"]=i
    }
    fun load(){
        val stamp=++epoch
        loaded=false;problem=false
        viewModelScope.launch{
            try{
                val (all,prefs)=withContext(disk){
                    dao.initial()
                    dao.notes() to LocalOptions.parse(dao.setting("options"))
                }
                if(stamp!=epoch)return@launch
                notes=all;options=prefs
                val target=request?:active
                when{
                    target==null||target==0L->select(target)
                    all.any { it.id==target }->if(request!=null) open(target,-1,-1) else readHistory(target)
                    else->select(null)
                }
                request=null;loaded=true
            } catch(e:Exception){if(e !is CancellationException)problem=true}
        }
    }
    fun fromWidget(id:Long){
        if(id<=0)return
        if(!loaded)request=id else if(notes.any { it.id==id }) open(id,-1,-1)
    }
    private fun readHistory(id:Long) {
        records=emptyList()
        val stamp=epoch
        viewModelScope.launch {
            try{
                val all=withContext(disk){dao.records(id)}
                if(stamp==epoch && active==id)records=(records+all).distinctBy { it.id }.sortedByDescending { it.time }
            }catch(e:Exception){ if(e !is CancellationException)problem=true }
        }
    }
    fun open(id:Long,group:Int,item:Int){
        select(id,group,item);readHistory(id)
        if(options.prefs.logRecent) update(options.copy(recent=(listOf(id)+options.recent).distinct().take(8)))
    }
    fun create(){select(0L);records=emptyList()}
    fun close(){select(null);records=emptyList()}
    private fun refreshWidgets(){
        widgetJob?.cancel()
        widgetJob=writer.launch{ delay(240);runCatching { ChecklistWidget.refresh(getApplication()) } }
    }
    private fun persist(widget:Boolean=false,operation:ChecklistDao.()->Unit){
        val stamp=epoch
        writer.launch {
            try{
                dao.operation()
                if(widget)refreshWidgets()
            }catch(e:Exception){withContext(main){ if(stamp==epoch) problem=true }}
        }
    }
    fun update(change:LocalOptions){
        val fixed=change.change(change.prefs)
        if(fixed==options)return
        options=fixed
        persist { put(fixed.row()) }
    }
    fun preferences(p:Prefs)=update(options.change(p))
    fun save(note:Note) {
        val now=System.currentTimeMillis()
        val isNew=note.id==0L
        val data=note.copy(id=if(isNew)newId() else note.id,updated=now,created=if(isNew)now else note.created)
        notes=listOf(data)+notes.filterNot { it.id==data.id }
        if(isNew){select(data.id);records=emptyList()}
        persist(true){save(data.asRow())}
        if(isNew&&options.prefs.logRecent)update(options.copy(recent=(listOf(data.id)+options.recent).distinct().take(8)))
    }
    // A snapshot is independent of the autosaved working copy.
    fun saveRound() {
        val note = notes.firstOrNull { it.id == active } ?: return
        val record = Record(newId(), System.currentTimeMillis(), note)
        records = listOf(record) + records
        persist { insert(record.asRow()) }
    }
    fun resetProgress() {
        val note = notes.firstOrNull { it.id == active } ?: return
        save(note.reset())
    }
    fun delete(){
        val key=active?:return
        val newOptions=options.copy(recent=options.recent-key)
        options=newOptions;notes=notes.filterNot { it.id==key };close()
        persist(true) { remove(key,newOptions) }
    }
    suspend fun export():String=withContext(disk){
        val data=dao.archive()
        require(data.isNotEmpty()) { "没有可备份的便签" }
        encodeArchive(data)
    }
    suspend fun restore(text:String) {
        val data=withContext(Dispatchers.Default){decodeArchive(text)}
        withContext(NonCancellable+disk){
            dao.merge(data)
            withContext(main){notes=data.map { it.note }+notes}
            refreshWidgets()
        }
    }
}

class MainActivity:ComponentActivity(){
    private val model:NotesModel by viewModels()
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if(savedInstanceState==null)model.fromWidget(intent.getLongExtra("noteId",0))
        setContent{
            ChecklistTheme(model.options.prefs) {
                val s=LocalStyle.current
                val view=LocalView.current
                SideEffect {
                    WindowCompat.getInsetsController(window,view).apply {
                        isAppearanceLightStatusBars=!s.dark
                        isAppearanceLightNavigationBars=!s.dark
                    }
                }
                Surface(Modifier.fillMaxSize(),color=s.bg,contentColor=s.ink){
                    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()){
                        AppContent(model)
                    }
                }
            }
        }
    }
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        setIntent(intent)
        model.fromWidget(intent.getLongExtra("noteId",0))
    }
}
@Composable
internal fun AppContent(model:NotesModel) {
    val pages=rememberSaveableStateHolder()
    val options=model.options
    val prefs=options.prefs
    val s=LocalStyle.current
    if(model.problem) AlertDialog(
        onDismissRequest={},title={Text("无法读写便签")},
        text={Text("请检查手机剩余空间。重新读取会放弃未保存的更改。")},
        confirmButton={TextButton(onClick=model::load){Text("重新读取")}})
    if(!model.loaded){
        Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator()}
        return
    }
    val active=model.active
    if(active==null)pages.SaveableStateProvider("home"){
        BackupHost(model::export,model::restore){export,restore->
            HomeUi(model.notes,prefs,options.searches,options.recent,model::preferences,
                {model.update(model.options.copy(searches=it.take(12)))},
                {model.update(model.options.copy(recent=it.take(8)))},
                model::open,model::create,export,restore)
        }
    }else key(active){
        val blank=remember { Note() }
        val note=if(active==0L)blank else model.notes.firstOrNull { it.id==active }
        if(note!=null) NoteUi(note,model.records,model.groupIndex,model.itemIndex,prefs.animate,
            model::save,model::save,model::saveRound,model::resetProgress,model::delete,model::close,
            {model.preferences(prefs.copy(mode=if(s.dark)1 else 2))})
    }
}
