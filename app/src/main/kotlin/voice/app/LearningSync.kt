package voice.app

import android.content.Context
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import voice.core.data.repo.BookRepository

internal object LearningSync {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val mutex=kotlinx.coroutines.sync.Mutex()
    private var app:Context?=null
    private var repo:BookRepository?=null
    private var lastSignature:String?=null
    @Synchronized fun start(context:Context,books:BookRepository) {
        if(app!=null)return
        app=context.applicationContext;repo=books
        scope.launch { while(isActive){publishSafely(context,books);delay(30000)} }
    }
    fun syncNow(){val c=app?:return;val r=repo?:return;scope.launch{publishSafely(c,r)}}
    private suspend fun publishSafely(c:Context,books:BookRepository) {
        try {
            publish(c,books)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The vault writer records its failure status; retry on the next sync.
            android.util.Log.w("LearningSync","Vault sync deferred")
        }
    }
    fun local(c:Context):JSONArray=runCatching{JSONArray(c.getSharedPreferences("intellectual_learning_v1",Context.MODE_PRIVATE).getString("records","[]"))}.getOrDefault(JSONArray())
    suspend fun audiobooks(books:BookRepository):JSONArray {
        val result=JSONArray()
        books.all().filter{it.content.isActive&&!it.custom.hidden}.sortedByDescending{it.content.lastPlayedAt}.forEach { b ->
            val duration=b.duration
            val percent=if(b.content.status.name=="FINISHED")100 else if(duration>0)(100.0*b.position/duration).toInt().coerceIn(0,100) else 0
            result.put(JSONObject().put("id",LearningVault.digest(b.id.value).take(32)).put("kind","audiobook").put("title",b.name.take(200))
                .put("author",b.author?.take(200).orEmpty()).put("progress",percent).put("durationMinutes",duration/60000)
                .put("positionMinutes",b.position/60000).put("status",when(b.content.status.name){"FINISHED"->"finished";"CURRENT"->"active";else->"unread"})
                .put("updatedAt",b.content.lastPlayedAt.toString()))
        }
        return result
    }
    suspend fun publish(c:Context,books:BookRepository,force:Boolean=false) {
        val v=LearningVault(c,"intellectualhub","IntellectualHub");if(v.uri()==null)return
        mutex.lock()
        try {
            val a=audiobooks(books);val l=local(c)
            val items=(0 until a.length()).map{a.getJSONObject(it)}+(0 until l.length()).map{l.getJSONObject(it)}
            val sorted=items.sortedWith(compareBy<JSONObject>{it.optString("kind")=="audiobook"}.thenByDescending{it.optString("updatedAt")})
            val rows=JSONArray(sorted.take(2000));val signature=LearningVault.digest(rows.toString()+"|"+items.size+"|"+v.uri()+"|"+v.projectSignature())
            if(force||signature!=lastSignature){v.publish(rows,items.size);lastSignature=signature}
        }finally{mutex.unlock()}
    }
}
