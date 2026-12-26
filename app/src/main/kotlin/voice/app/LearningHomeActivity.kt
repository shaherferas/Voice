package voice.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.widget.*
import android.view.View
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import voice.core.common.rootGraphAs
import voice.core.data.repo.BookRepository
import java.time.Instant
import java.util.UUID

@ContributesTo(AppScope::class)
interface LearningHomeGraph { fun inject(activity: LearningHomeActivity) }

/** The existing Voice library/player stays intact. Only learning records are kept here. */
class LearningHomeActivity : Activity() {
    @Inject lateinit var books: BookRepository
    private val ui = CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private lateinit var list: LinearLayout
    private val vault by lazy { LearningVault(this,"intellectualhub","IntellectualHub") }
    private val store by lazy { getSharedPreferences("intellectual_learning_v1",MODE_PRIVATE) }
    private var library = JSONArray()
    private var page = "Today"
    private val palette = Color.rgb(19,32,49)
    private val muted = Color.rgb(91,104,121)
    override fun onCreate(state: Bundle?) {
        rootGraphAs<LearningHomeGraph>().inject(this)
        super.onCreate(state)
        LearningSync.start(applicationContext,books)
        render()
    }
    override fun onResume() { super.onResume(); reload() }
    override fun onDestroy() { ui.cancel(); super.onDestroy() }
    private fun reload() { ui.launch {
        runCatching { withContext(Dispatchers.IO) { LearningSync.audiobooks(books) } }.onSuccess { library=it }
        if(!isFinishing)render()
    } }
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun rounded(color:Int,r:Int=18)=GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat()}
    private fun text(value:String,size:Int=16,bold:Boolean=false,color:Int=palette)=TextView(this).apply{
        text=value;textSize=size.toFloat();setTextColor(color);if(bold)setTypeface(null,Typeface.BOLD);setPadding(0,dp(4),0,dp(4))
    }
    private fun button(label:String, action:()->Unit)=Button(this).apply{
        text=label;isAllCaps=false;setTextColor(Color.WHITE);background=rounded(Color.rgb(38,99,112),12)
        setPadding(dp(13),dp(10),dp(13),dp(10));setOnClickListener{action()}
        layoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)}
    }
    private fun createCard(title:String,subtitle:String,action:(()->Unit)?=null):LinearLayout {
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(14),dp(18),dp(14));background=rounded(Color.WHITE)
            layoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)}}
        box.addView(text(title,19,true));if(subtitle.isNotBlank())box.addView(text(subtitle,14,false,muted))
        if(action!=null)box.setOnClickListener{action()};return box
    }
    private fun card(title:String,subtitle:String,action:(()->Unit)?=null):LinearLayout =
        createCard(title,subtitle,action).also { list.addView(it) }
    private fun addCard(title:String,subtitle:String,action:(()->Unit)?=null) {
        list.addView(createCard(title,subtitle,action))
    }
    private fun records():MutableList<JSONObject> = LearningSync.local(this).let { a -> MutableList(a.length()){a.getJSONObject(it)} }
    private fun persist(rows:List<JSONObject>){
        store.edit().putString("records",JSONArray(rows).toString()).apply()
        render(); LearningSync.syncNow()
    }
    private fun openLibrary(){startActivity(Intent(this,MainActivity::class.java))}
    private fun openReader(){
        val launch=packageManager.getLaunchIntentForPackage("com.shaherferas.readerhub")
        if(launch==null)Toast.makeText(this,"Install ReaderHub first",Toast.LENGTH_LONG).show() else startActivity(launch)
    }
    private fun render(){
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(Color.rgb(239,244,247));setPadding(dp(16),dp(24),dp(16),dp(10))}
        root.addView(text("IntellectualHub",28,true));root.addView(text("Your personal learning space",14,false,muted))
        val tabs=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        for(name in listOf("Today","Courses","Review","Skills","Connect"))tabs.addView(TextView(this).apply{
            text=name;textSize=12f;gravity=android.view.Gravity.CENTER;setPadding(dp(2),dp(14),dp(2),dp(14));setTextColor(if(page==name)Color.WHITE else palette)
            if(page==name)background=rounded(Color.rgb(38,99,112),10)
            layoutParams=LinearLayout.LayoutParams(0,-2,1f);setOnClickListener{page=name;render()}
        })
        root.addView(tabs)
        list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(0,dp(4),0,dp(20))}
        root.addView(ScrollView(this).apply{addView(list)},LinearLayout.LayoutParams(-1,0,1f))
        val rows=records()
        when(page){
            "Today"->{
                val courses=rows.filter{it.optString("kind")=="course"}
                val minutes=rows.filter{it.optString("kind")=="study"}.sumOf{it.optInt("minutes")}
                card("Audiobooks", "${library.length()} books in your library · ${library.length().let { n -> (0 until n).count{ library.getJSONObject(it).optString("status")=="finished" } }} completed").addView(button("Open audiobook player"){openLibrary()})
                card("Reading","EPUB, PDF and your existing local books").addView(button("Open ReaderHub"){openReader()})
                card("Learning overview","${courses.size} courses · $minutes logged study minutes").addView(button("Log a study session"){edit("study")})
                addCard("Continue listening","Recent library progress")
                for(i in 0 until minOf(library.length(),5)){
                    val r=library.getJSONObject(i);addCard(r.optString("title"),"${r.optString("author")} · ${r.optInt("progress")}%"){openLibrary()}
                }
                list.addView(button("Manage courses"){page="Courses";render()})
            }
            "Courses"->{
                list.addView(button("Add course"){edit("course")})
                card("Coursera","Open the official course site; progress is tracked here manually.").addView(button("Open Coursera"){openUrl("https://www.coursera.org/learn/")})
                for(r in rows.filter{it.optString("kind")=="course"}) {
                    val box=card(r.optString("title"),"${r.optInt("progress")}% complete · ${r.optString("dueDate","No target date")}")
                    box.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=r.optInt("progress")})
                    if(r.optString("url").startsWith("https://"))box.addView(button("Open course"){openUrl(r.optString("url"))})
                    box.addView(button("Edit course"){edit("course",r)})
                }
            }
            "Review"->{
                list.addView(button("Add flashcard"){edit("flashcard")})
                for(r in rows.filter{it.optString("kind")=="flashcard"}) {
                    val box=card(r.optString("title"),"Tap to recall the answer")
                    box.addView(button("Reveal answer"){AlertDialog.Builder(this).setTitle(r.optString("title")).setMessage(r.optString("notes")).setPositiveButton("Known"){_,_-> r.put("status","known");r.put("updatedAt",Instant.now().toString());persist(rows)}.setNegativeButton("Review again"){_,_->r.put("status","review");r.put("updatedAt",Instant.now().toString());persist(rows)}.show()})
                    box.addView(button("Edit card"){edit("flashcard",r)})
                }
            }
            "Skills"->{
                list.addView(button("Add skill"){edit("skill")})
                list.addView(button("Log study session"){edit("study")})
                for(r in rows.filter{it.optString("kind") in setOf("skill","study")}){
                    addCard(r.optString("title"),if(r.optString("kind")=="study")"${r.optInt("minutes")} min · ${r.optString("notes")}" else "${r.optInt("progress")}% · ${r.optString("notes")}"){edit(r.optString("kind"),r)}
                }
            }
            else->{
                card("Obsidian & LifeHub",vault.status()).addView(button("Choose vault folder"){startActivityForResult(vault.picker(),9301)})
                list.addView(button("Sync now"){ui.launch{val result=withContext(Dispatchers.IO){runCatching{LearningSync.publish(applicationContext,books,true)}};Toast.makeText(this@LearningHomeActivity,result.exceptionOrNull()?.message?:vault.status(),Toast.LENGTH_LONG).show();render()}})
                if(vault.uri()!=null)list.addView(button("Disconnect vault"){vault.disconnect();render()})
                list.addView(button("Export learning backup"){startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"IntellectualHub-learning-backup.json"),9304)})
                list.addView(button("Import learning backup"){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE),9305)})
                addCard("Privacy","Only book metadata, progress and the learning records you enter are exported. No audio files or account credentials. Generated notes use a dedicated _LifeHub folder.")
            }
        }
        setContentView(root)
    }
    private fun openUrl(value:String){runCatching{val u=Uri.parse(value);require(u.scheme=="https");startActivity(Intent(Intent.ACTION_VIEW,u))}.onFailure{Toast.makeText(this,"Cannot open link",Toast.LENGTH_SHORT).show()}}
    private fun edit(kind:String, old:JSONObject?=null){
        val fields=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(10),dp(20),dp(10))}
        fun field(hint:String,key:String,number:Boolean=false)=EditText(this).apply{
            this.hint=hint;setText(old?.optString(key)?.takeUnless{it=="null"}?:"")
            if(number)inputType=InputType.TYPE_CLASS_NUMBER else inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            fields.addView(this)
        }
        val title=field(if(kind=="flashcard")"Question" else "Name","title")
        val notes=field(if(kind=="flashcard")"Answer" else "Notes","notes")
        val progress=if(kind in setOf("course","skill"))field("Progress (0–100)","progress",true) else null
        val minutes=if(kind=="study")field("Minutes","minutes",true) else null
        val url=if(kind=="course")field("HTTPS course link (optional)","url") else null
        val due=if(kind=="course")field("Target date YYYY-MM-DD (optional)","dueDate") else null
        val dialog=AlertDialog.Builder(this).setTitle(if(old==null)"New $kind" else "Edit $kind").setView(ScrollView(this).apply{addView(fields)})
            .setNegativeButton("Cancel",null).setPositiveButton("Save",null)
        if(old!=null)dialog.setNeutralButton("Delete"){_,_->AlertDialog.Builder(this).setMessage("Delete this record?").setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->persist(records().filter{it.optString("id")!=old.optString("id")})}.show()}
        val shown=dialog.create();shown.setOnShowListener{shown.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            val name=title.text.toString().trim();if(name.isBlank()){title.error="Required";return@setOnClickListener}
            val p=progress?.text?.toString()?.toIntOrNull();if(progress!=null && (p==null||p !in 0..100)){progress.error="Enter 0–100";return@setOnClickListener}
            val m=minutes?.text?.toString()?.toIntOrNull();if(minutes!=null&&(m==null||m !in 1..1440)){minutes.error="Enter 1–1440";return@setOnClickListener}
            val link=url?.text?.toString()?.trim().orEmpty();if(link.isNotEmpty()&&(Uri.parse(link).scheme!="https"||Uri.parse(link).host.isNullOrBlank())){url?.error="Use a valid HTTPS link";return@setOnClickListener}
            val date=due?.text?.toString()?.trim().orEmpty();if(date.isNotEmpty()&&runCatching{java.time.LocalDate.parse(date)}.isFailure){due?.error="Use YYYY-MM-DD";return@setOnClickListener}
            val r=JSONObject().put("id",old?.optString("id")?:UUID.randomUUID().toString()).put("kind",kind).put("title",name.take(200))
                .put("notes",notes.text.toString().take(2500)).put("updatedAt",Instant.now().toString())
                .put("status",if(p==100)"finished" else if(kind=="flashcard")old?.optString("status","review")?:"review" else "active")
            p?.let{r.put("progress",it)};m?.let{r.put("minutes",it)}
            if(link.isNotEmpty())r.put("url",link.take(1000));if(date.isNotEmpty())r.put("dueDate",date)
            val rows=records().filter{it.optString("id")!=r.optString("id")};persist(listOf(r)+rows);shown.dismiss()
        }};shown.show()
    }
    @Deprecated("Android activity result")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=RESULT_OK||data==null)return
        if(requestCode==9304){
            ui.launch{val result=withContext(Dispatchers.IO){runCatching{requireNotNull(contentResolver.openOutputStream(requireNotNull(data.data),"wt")).use{it.write(JSONObject().put("format","IntellectualHub.learning.backup").put("version",1).put("records",LearningSync.local(this@LearningHomeActivity)).toString().toByteArray())}}};Toast.makeText(this@LearningHomeActivity,if(result.isSuccess)"Learning backup exported" else "Backup export failed",Toast.LENGTH_LONG).show()}
            return
        }
        if(requestCode==9305){
            ui.launch{val result=withContext(Dispatchers.IO){runCatching{
                val bytes=requireNotNull(contentResolver.openInputStream(requireNotNull(data.data))).use{input->val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;if(n>0)out.write(buf,0,n);require(out.size()<=2_000_000)};out.toByteArray()}
                val json=JSONObject(bytes.toString(Charsets.UTF_8));require(json.optString("format")=="IntellectualHub.learning.backup"&&json.optInt("version")==1)
                val incoming=json.getJSONArray("records");require(incoming.length()<=10000)
                (0 until incoming.length()).map{incoming.getJSONObject(it)}.also{rows->require(rows.all{r->r.optString("id").matches(Regex("[a-zA-Z0-9_-]{1,80}"))&&r.optString("kind") in setOf("course","flashcard","skill","study")&&r.optString("title").isNotBlank()})}
            }};val rows=result.getOrNull();if(rows==null){Toast.makeText(this@LearningHomeActivity,"Invalid learning backup",Toast.LENGTH_LONG).show();return@launch};
                AlertDialog.Builder(this@LearningHomeActivity).setTitle("Import learning backup?").setMessage("Add ${rows.size} records from this backup. Existing record IDs remain unchanged.").setNegativeButton("Cancel",null).setPositiveButton("Merge"){_,_->val current=records();val ids=current.map{it.optString("id")}.toSet();persist(current+rows.filter{it.optString("id") !in ids}.distinctBy{it.optString("id")})}.show()
            };return
        }
        if(requestCode==9301){runCatching{vault.connect(data)}.onFailure{Toast.makeText(this,"Unable to grant vault access",Toast.LENGTH_LONG).show()};LearningSync.syncNow();render()}
    }
}
