package ru.schoolbell.widget

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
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
    private val palette = intArrayOf(Color.TRANSPARENT, Color.rgb(45,55,72), Color.rgb(31,78,75), Color.rgb(75,48,93), Color.rgb(95,55,45), Color.rgb(45,70,105), Color.rgb(105,75,35), Color.rgb(70,70,70))

    data class Lesson(var start:String,var end:String,var subject:String,var note:String="",var color:Int=Color.TRANSPARENT)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(28,32,28,40) }
        scroll.addView(root)
        root.addView(label("Школьный таймер · настройки",24f))
        root.addView(label("Расписание и оформление виджета",15f))
        daySpinner = Spinner(this)
        daySpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, days)
        root.addView(daySpinner)
        editor = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        root.addView(editor)
        daySpinner.onItemSelectedListener = object: AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent:AdapterView<*>?) {}
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long) { renderDay(position) }
        }
        root.addView(Button(this).apply { text="Добавить урок"; setOnClickListener {
            val list=loadDay(daySpinner.selectedItemPosition)
            list.add(Lesson("15:10","15:45","Новый урок"))
            saveDay(daySpinner.selectedItemPosition,list); renderDay(daySpinner.selectedItemPosition)
        }})
        root.addView(label("Фон виджета",20f))
        root.addView(Button(this).apply { text="Выбрать фотографию из галереи"; setOnClickListener {
            val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="image/*"; addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) }
            startActivityForResult(intent,REQUEST_IMAGE)
        }})
        val opacityText=label("",14f); root.addView(opacityText)
        root.addView(SeekBar(this).apply {
            max=100; progress=prefs.getInt(KEY_OPACITY,100)
            opacityText.text="Прозрачность фотографии: $progress%"
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s:SeekBar?,v:Int,from:Boolean){ opacityText.text="Прозрачность фотографии: $v%"; if(from){prefs.edit().putInt(KEY_OPACITY,v).apply();refreshWidget()} }
                override fun onStartTrackingTouch(s:SeekBar?) {}
                override fun onStopTrackingTouch(s:SeekBar?) {}
            })
        })
        root.addView(Button(this).apply { text="Цветной фон вместо фотографии"; setOnClickListener {
            val colors=intArrayOf(Color.rgb(23,25,35),Color.rgb(24,45,65),Color.rgb(38,28,50),Color.rgb(25,55,48),Color.rgb(65,40,35),Color.BLACK)
            val names=arrayOf("Тёмный","Синий","Фиолетовый","Зелёный","Коричневый","Чёрный")
            chooseColor("Цвет фона",colors,names){ color -> prefs.edit().putInt(KEY_BG_COLOR,color).remove(KEY_IMAGE).apply();refreshWidget() }
        }})
        root.addView(Button(this).apply { text="Убрать фотографию"; setOnClickListener { prefs.edit().remove(KEY_IMAGE).apply();refreshWidget() }})
        root.addView(label("Настройки сохраняются автоматически. Цвет урока и заметка задаются в его карточке; цвет и заметка перемены — между карточками.",13f))
        setContentView(scroll)
        renderDay(0)
        refreshWidget()
    }

    private fun renderDay(day:Int) {
        editor.removeAllViews()
        val lessons=loadDay(day)
        for(i in lessons.indices) {
            if(i>0) addBreakEditor(day,i-1)
            val item=lessons[i]
            val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(16,12,16,12); setBackgroundColor(0xFFECECF2.toInt()) }
            card.addView(label("Урок ${i+1}",17f))
            val subject=field("Предмет",item.subject); card.addView(subject)
            val times=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
            val start=field("Начало ЧЧ:ММ",item.start); val end=field("Конец ЧЧ:ММ",item.end)
            times.addView(start,LinearLayout.LayoutParams(0,-2,1f)); times.addView(end,LinearLayout.LayoutParams(0,-2,1f)); card.addView(times)
            val note=field("Заметка к уроку",item.note); card.addView(note)
            card.addView(Button(this).apply { text="Цвет урока: ${colorName(item.color)}"; setOnClickListener {
                choosePalette("Цвет урока"){ color -> item.color=color; text="Цвет урока: ${colorName(color)}"; saveCurrent(day,lessons) }
            }})
            card.addView(Button(this).apply { text="Удалить урок"; setOnClickListener { lessons.removeAt(i); saveDay(day,lessons); renderDay(day) }})
            card.addView(Button(this).apply { text="Сохранить урок"; setOnClickListener {
                val s=start.text.toString().trim(); val e=end.text.toString().trim()
                if(!validTime(s)||!validTime(e)||s>=e){Toast.makeText(this@MainActivity,"Проверь время в формате ЧЧ:ММ",Toast.LENGTH_LONG).show();return@setOnClickListener}
                item.start=s;item.end=e;item.subject=subject.text.toString();item.note=note.text.toString()
                saveCurrent(day,lessons);Toast.makeText(this@MainActivity,"Урок сохранён",Toast.LENGTH_SHORT).show()
            }})
            editor.addView(card)
        }
    }

    private fun addBreakEditor(day:Int,gap:Int) {
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(12,8,12,8); setBackgroundColor(0xFFE0E7F2.toInt()) }
        box.addView(label("Перемена после урока ${gap+1}",15f))
        val note=field("Заметка к перемене",schedulePrefs.getString("break_note_${day}_$gap","")?: "")
        box.addView(note)
        val key="break_color_${day}_$gap"
        var color=schedulePrefs.getInt(key,Color.TRANSPARENT)
        box.addView(Button(this).apply { text="Цвет перемены: ${colorName(color)}"; setOnClickListener {
            choosePalette("Цвет перемены"){ c->color=c;text="Цвет перемены: ${colorName(c)}";schedulePrefs.edit().putInt(key,c).apply();refreshWidget() }
        }})
        box.addView(Button(this).apply { text="Сохранить заметку перемены"; setOnClickListener { schedulePrefs.edit().putString("break_note_${day}_$gap",note.text.toString()).apply();refreshWidget();Toast.makeText(this@MainActivity,"Сохранено",Toast.LENGTH_SHORT).show() }})
        editor.addView(box)
    }

    private fun loadDay(day:Int):MutableList<Lesson> {
        val saved=schedulePrefs.getString("day_$day",null)
        if(saved!=null) return try { val a=JSONArray(saved); MutableList(a.length()){i->val o=a.getJSONObject(i);Lesson(o.optString("start"),o.optString("end"),o.optString("subject"),o.optString("note"),o.optInt("color",Color.TRANSPARENT))} } catch(_:Exception){ mutableListOf() }
        val dow=DayOfWeek.of(day+1)
        return SchoolWidgetProvider.defaultSlots(dow).map { Lesson(it.start,it.end,it.subject) }.toMutableList()
    }
    private fun saveCurrent(day:Int,list:List<Lesson>){saveDay(day,list);refreshWidget()}
    private fun saveDay(day:Int,list:List<Lesson>){
        val a=JSONArray()
        list.forEach{a.put(JSONObject().put("start",it.start).put("end",it.end).put("subject",it.subject).put("note",it.note).put("color",it.color))}
        schedulePrefs.edit().putString("day_$day",a.toString()).apply();refreshWidget()
    }
    private fun field(hintText:String,value:String)=EditText(this).apply{hint=hintText;setText(value);textSize=15f}
    private fun label(t:String,size:Float)=TextView(this).apply{text=t;textSize=size;setTextColor(Color.DKGRAY);setPadding(0,12,0,8)}
    private fun validTime(s:String)=s.matches(Regex("([01]?[0-9]|2[0-3]):[0-5][0-9]"))
    private fun colorName(c:Int)=if(c==Color.TRANSPARENT)"По умолчанию" else String.format("#%06X",0xFFFFFF and c)
    private fun choosePalette(title:String,onPick:(Int)->Unit){
        val names=arrayOf("По умолчанию","Графит","Бирюзовый","Фиолетовый","Терракотовый","Синий","Золотистый","Серый")
        chooseColor(title,palette,names,onPick)
    }
    private fun chooseColor(title:String,colors:IntArray,names:Array<String>,onPick:(Int)->Unit){
        AlertDialog.Builder(this).setTitle(title).setItems(names){_,which->onPick(colors[which])}.show()
    }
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
