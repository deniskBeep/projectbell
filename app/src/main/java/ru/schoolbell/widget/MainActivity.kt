package ru.schoolbell.widget

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("widget_style", MODE_PRIVATE) }
    private val schedulePrefs by lazy { getSharedPreferences("schedule_data", MODE_PRIVATE) }
    private lateinit var daySpinner: Spinner
    private lateinit var editor: LinearLayout
    private val days = listOf("Понедельник","Вторник","Среда","Четверг","Пятница","Суббота","Воскресенье")
    private val palette = intArrayOf(Color.TRANSPARENT, Color.rgb(39,44,55), Color.rgb(25,57,58), Color.rgb(48,39,66), Color.rgb(67,40,38), Color.rgb(31,48,70), Color.rgb(66,53,31), Color.rgb(48,50,56))
    private val bg = Color.rgb(12,13,16)
    private val card = Color.rgb(21,22,27)
    private val fieldBg = Color.rgb(27,29,35)
    private val accent = Color.rgb(190,193,204)
    private val primary = Color.WHITE
    private val muted = Color.rgb(163,166,176)
    data class Lesson(var start:String,var end:String,var subject:String,var note:String="",var color:Int=Color.TRANSPARENT)

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor=bg; window.navigationBarColor=bg
        val scroll=ScrollView(this).apply{setBackgroundColor(bg);clipToPadding=false}
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(22),dp(20),dp(36))}
        scroll.addView(root)
        val hero=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(20),dp(20),dp(20));background=shape(Color.rgb(21,22,27),22)}
        hero.addView(text("SCHOOL BELL  ·  11А",11f,accent,true))
        hero.addView(text("Твоё расписание",27f,primary,true).apply{setPadding(0,dp(7),0,dp(4))})
        hero.addView(text("Настрой уроки, перемены и внешний вид виджета",13f,muted,false))
        root.addView(hero,lp(-1,-2,0,18))
        root.addView(sectionTitle("РАСПИСАНИЕ"))
        daySpinner=Spinner(this).apply{
            background=shape(fieldBg,14);setPadding(dp(12),dp(5),dp(12),dp(5))
            adapter=object:ArrayAdapter<String>(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,days){
                override fun getView(position:Int,convertView:View?,parent:android.view.ViewGroup):View =
                    super.getView(position,convertView,parent).apply{(this as? TextView)?.setTextColor(primary);(this as? TextView)?.textSize=16f}
            }
        }
        root.addView(daySpinner,lp(-1,dp(52),0,12))
        editor=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(editor)
        daySpinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onNothingSelected(parent:AdapterView<*>?){}
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){renderDay(position)}
        }
        root.addView(actionButton("＋  Добавить урок",true){
            val list=loadDay(daySpinner.selectedItemPosition);list.add(Lesson("15:10","15:45","Новый урок"))
            saveDay(daySpinner.selectedItemPosition,list);renderDay(daySpinner.selectedItemPosition)
        },lp(-1,dp(52),10,26))
        root.addView(sectionTitle("ОФОРМЛЕНИЕ ВИДЖЕТА"))
        val styleCard=panel()
        styleCard.addView(text("Фон виджета",17f,primary,true))
        styleCard.addView(actionButton("Выбрать фотографию",true){
            val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type="image/*";addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)}
            startActivityForResult(intent,REQUEST_IMAGE)
        },lp(-1,dp(48),12,0))
        val opacityLabel=text("",13f,muted,false).apply{setPadding(0,dp(14),0,dp(2))};styleCard.addView(opacityLabel)
        styleCard.addView(SeekBar(this).apply{
            max=100;progress=prefs.getInt(KEY_OPACITY,100);progressTintList=android.content.res.ColorStateList.valueOf(accent);thumbTintList=android.content.res.ColorStateList.valueOf(accent)
            opacityLabel.text="Прозрачность фотографии: "+progress+"%"
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(s:SeekBar?,v:Int,from:Boolean){opacityLabel.text="Прозрачность фотографии: "+v+"%";if(from){prefs.edit().putInt(KEY_OPACITY,v).apply();refreshWidget()}}
                override fun onStartTrackingTouch(s:SeekBar?){}
                override fun onStopTrackingTouch(s:SeekBar?){}
            })
        })
        styleCard.addView(actionButton("Выбрать однотонный цвет",false){
            val colors=intArrayOf(Color.rgb(17,20,27),Color.rgb(19,31,43),Color.rgb(31,25,42),Color.rgb(18,37,34),Color.rgb(43,29,27),Color.BLACK)
            chooseColor("Цвет фона",colors,arrayOf("Графитовый","Синий","Фиолетовый","Зелёный","Коричневый","Чёрный")){c->prefs.edit().putInt(KEY_BG_COLOR,c).remove(KEY_IMAGE).apply();refreshWidget()}
        },lp(-1,dp(48),8,0))
        styleCard.addView(actionButton("Сбросить фон",false){
            prefs.edit().remove(KEY_IMAGE).putInt(KEY_BG_COLOR,Color.rgb(17,20,27)).apply();refreshWidget()
        },lp(-1,dp(48),8,0))
        root.addView(styleCard)
        root.addView(text("Изменения сохраняются автоматически и применяются к виджету.",12f,muted,false).apply{setPadding(dp(4),dp(14),dp(4),0)})
        setContentView(scroll);renderDay(0);refreshWidget()
    }

    private fun renderDay(day:Int){
        editor.removeAllViews()
        val lessons=loadDay(day)
        if(lessons.isEmpty()){val empty=panel();empty.addView(text("На этот день пока нет уроков",15f,muted,false));editor.addView(empty,lp(-1,-2,0,10))}
        for(i in lessons.indices){
            if(i>0)addBreakEditor(day,i-1)
            val item=lessons[i];val box=panel()
            val heading=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
            heading.addView(text("УРОК  "+String.format("%02d",i+1),12f,accent,true),LinearLayout.LayoutParams(0,-2,1f))
            heading.addView(text(item.start+" — "+item.end,12f,muted,false));box.addView(heading)
            val subject=field("Название предмета",item.subject);box.addView(subject,lp(-1,dp(50),10,0))
            val times=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
            val start=field("Начало",item.start);val end=field("Окончание",item.end)
            times.addView(start,LinearLayout.LayoutParams(0,dp(50),1f).apply{rightMargin=dp(6)})
            times.addView(end,LinearLayout.LayoutParams(0,dp(50),1f).apply{leftMargin=dp(6)})
            box.addView(times,lp(-1,-2,8,0))
            val note=field("Заметка (необязательно)",item.note);box.addView(note,lp(-1,dp(50),8,0))
            box.addView(actionButton("Цвет урока · "+colorName(item.color),false){
                choosePalette("Цвет урока"){c->item.color=c;saveCurrent(day,lessons);renderDay(day)}
            },lp(-1,dp(44),10,0))
            val buttons=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
            buttons.addView(actionButton("Удалить",false){lessons.removeAt(i);saveDay(day,lessons);renderDay(day)},LinearLayout.LayoutParams(0,dp(46),1f).apply{rightMargin=dp(5)})
            buttons.addView(actionButton("Сохранить",true){
                val s=start.text.toString().trim();val e=end.text.toString().trim()
                if(!validTime(s)||!validTime(e)||s>=e){Toast.makeText(this@MainActivity,"Проверь время: ЧЧ:ММ",Toast.LENGTH_LONG).show();return@actionButton}
                item.start=s;item.end=e;item.subject=subject.text.toString();item.note=note.text.toString()
                saveCurrent(day,lessons);Toast.makeText(this@MainActivity,"Урок сохранён ✓",Toast.LENGTH_SHORT).show();renderDay(day)
            },LinearLayout.LayoutParams(0,dp(46),1f).apply{leftMargin=dp(5)})
            box.addView(buttons,lp(-1,-2,8,0));editor.addView(box,lp(-1,-2,0,10))
        }
    }

    private fun addBreakEditor(day:Int,gap:Int){
        val box=panel()
        box.addView(text("☕  ПЕРЕМЕНА ПОСЛЕ УРОКА "+(gap+1),12f,Color.rgb(116,190,205),true))
        val note=field("Заметка к перемене",schedulePrefs.getString("break_note_"+day+"_"+gap,"")?:"")
        box.addView(note,lp(-1,dp(48),8,0))
        val key="break_color_"+day+"_"+gap;var color=schedulePrefs.getInt(key,Color.TRANSPARENT)
        box.addView(actionButton("Цвет перемены · "+colorName(color),false){
            choosePalette("Цвет перемены"){c->color=c;schedulePrefs.edit().putInt(key,c).apply();refreshWidget();renderDay(day)}
        },lp(-1,dp(42),8,0))
        box.addView(actionButton("Сохранить заметку",false){
            schedulePrefs.edit().putString("break_note_"+day+"_"+gap,note.text.toString()).apply();refreshWidget();Toast.makeText(this,"Сохранено ✓",Toast.LENGTH_SHORT).show()
        },lp(-1,dp(42),6,0))
        editor.addView(box,lp(-1,-2,0,10))
    }

    private fun panel()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(15),dp(14),dp(15),dp(14));background=shape(card,18)}
    private fun sectionTitle(s:String)=text(s,11f,muted,true).apply{letterSpacing=.12f;setPadding(dp(3),dp(8),0,dp(10))}
    private fun text(s:String,size:Float,color:Int,bold:Boolean)=TextView(this).apply{text=s;textSize=size;setTextColor(color);if(bold)setTypeface(typeface,Typeface.BOLD)}
    private fun field(h:String,v:String)=EditText(this).apply{hint=h;setText(v);textSize=14f;setTextColor(primary);setHintTextColor(Color.rgb(132,143,166));setSingleLine(true);setPadding(dp(12),0,dp(12),0);background=shape(fieldBg,11)}
    private fun actionButton(title:String,primaryButton:Boolean,onClick:()->Unit)=Button(this).apply{
        text=title;textSize=13f;isAllCaps=false;setTextColor(Color.WHITE);setTypeface(typeface,Typeface.BOLD)
        background=shape(if(primaryButton)Color.rgb(62,64,74) else Color.rgb(34,36,43),12)
        stateListAnimator=null;elevation=0f;setPadding(dp(10),0,dp(10),0);setOnClickListener{onClick()}
    }
    private fun shape(color:Int,radius:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(radius).toFloat();setStroke(dp(1),Color.rgb(43,45,53))}
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun lp(w:Int,h:Int,top:Int=0,bottom:Int=0)=LinearLayout.LayoutParams(w,h).apply{topMargin=dp(top);bottomMargin=dp(bottom)}
    private fun loadDay(day:Int):MutableList<Lesson>{
        val saved=schedulePrefs.getString("day_"+day,null)
        if(saved!=null)return try{val a=JSONArray(saved);MutableList(a.length()){i->val o=a.getJSONObject(i);Lesson(o.optString("start"),o.optString("end"),o.optString("subject"),o.optString("note"),o.optInt("color",Color.TRANSPARENT))}}catch(_:Exception){mutableListOf()}
        return SchoolWidgetProvider.defaultSlots(DayOfWeek.of(day+1)).map{Lesson(it.start,it.end,it.subject)}.toMutableList()
    }
    private fun saveCurrent(day:Int,list:List<Lesson>){saveDay(day,list);refreshWidget()}
    private fun saveDay(day:Int,list:List<Lesson>){
        val a=JSONArray();list.forEach{a.put(JSONObject().put("start",it.start).put("end",it.end).put("subject",it.subject).put("note",it.note).put("color",it.color))}
        schedulePrefs.edit().putString("day_"+day,a.toString()).apply();refreshWidget()
    }
    private fun validTime(s:String)=s.matches(Regex("([01]?[0-9]|2[0-3]):[0-5][0-9]"))
    private fun colorName(c:Int)=if(c==Color.TRANSPARENT)"По умолчанию" else String.format("#%06X",0xFFFFFF and c)
    private fun choosePalette(title:String,onPick:(Int)->Unit)=chooseColor(title,palette,arrayOf("По умолчанию","Графит","Бирюзовый","Фиолетовый","Терракотовый","Синий","Золотистый","Серый"),onPick)
    private fun chooseColor(title:String,colors:IntArray,names:Array<String>,onPick:(Int)->Unit){AlertDialog.Builder(this).setTitle(title).setItems(names){_,i->onPick(colors[i])}.show()}
    private fun refreshWidget(){sendBroadcast(Intent(this,SchoolWidgetProvider::class.java).setAction(SchoolWidgetProvider.ACTION_UPDATE))}
    @Deprecated("Compatibility with Android document picker")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==REQUEST_IMAGE&&resultCode==RESULT_OK){val uri:Uri=data?.data?:return
            try{contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}catch(_:SecurityException){}
            prefs.edit().putString(KEY_IMAGE,uri.toString()).apply();refreshWidget()
        }
    }
    companion object{
        private const val REQUEST_IMAGE=501
        const val KEY_IMAGE="background_image_uri"
        const val KEY_OPACITY="background_opacity"
        const val KEY_BG_COLOR="background_color"
    }
}