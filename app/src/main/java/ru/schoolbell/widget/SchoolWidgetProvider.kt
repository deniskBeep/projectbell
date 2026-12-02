package ru.schoolbell.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
import android.widget.RemoteViews
import org.json.JSONArray
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class SchoolWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){ ids.forEach{updateOne(c,m,it)} }
    override fun onReceive(c:Context,i:Intent){
        super.onReceive(c,i)
        if(i.action==ACTION_UPDATE){
            val m=AppWidgetManager.getInstance(c)
            m.getAppWidgetIds(android.content.ComponentName(c,SchoolWidgetProvider::class.java)).forEach{updateOne(c,m,it)}
        }
    }

    companion object {
        const val ACTION_UPDATE="ru.schoolbell.widget.UPDATE"
        data class Slot(val start:String,val end:String,val subject:String,val note:String="",val color:Int=Color.TRANSPARENT)

        private val subjects=mapOf(
            DayOfWeek.MONDAY to listOf("Разговор о важном","Иностранный язык / Информатика","Информатика / Иностранный язык","ОБЗР","Математика","География"),
            DayOfWeek.TUESDAY to listOf("Геометрия","Геометрия","Обществознание","Обществознание","Иностранный язык / Информатика","Информатика / Иностранный язык","Физкультура","Физкультура"),
            DayOfWeek.WEDNESDAY to listOf("Алгебра","Алгебра","Русский язык","Русский язык","История","История","Физика","Физика"),
            DayOfWeek.THURSDAY to listOf("Информатика","Литература","Геометрия","Иностранный язык / Информатика","Информатика / Иностранный язык","Решение геометрических задач"),
            DayOfWeek.FRIDAY to listOf("Классный час","Информатика","Алгебра","Алгебра","Биология","Химия","Литература","Литература")
        )
        fun defaultSlots(d:DayOfWeek):List<Slot>{
            val times=if(d==DayOfWeek.MONDAY||d==DayOfWeek.WEDNESDAY||d==DayOfWeek.FRIDAY)
                listOf("08:30-09:00","09:20-09:55","10:15-10:50","11:10-11:45","12:00-12:35","12:50-13:25","13:40-14:15","14:25-15:00")
            else listOf("08:30-09:05","09:25-10:00","10:20-10:55","11:15-11:50","12:05-12:40","12:55-13:30","13:45-14:20","14:30-15:05")
            return times.mapIndexed{i,s->val p=s.split("-");Slot(p[0],p[1],subjects[d]?.getOrNull(i)?: "Урок ${i+1}")}.take(subjects[d]?.size?:0)
        }
        private fun slots(c:Context,d:DayOfWeek):List<Slot>{
            val saved=c.getSharedPreferences("schedule_data",Context.MODE_PRIVATE).getString("day_${d.value-1}",null)?:return defaultSlots(d)
            return try{
                val a=JSONArray(saved)
                (0 until a.length()).map{i->val o=a.getJSONObject(i);Slot(o.getString("start"),o.getString("end"),o.optString("subject","Урок ${i+1}"),o.optString("note"),o.optInt("color",Color.TRANSPARENT))}
                    .filter{validTime(it.start)&&validTime(it.end)&&it.start<it.end}
                    .sortedBy{it.start}
            }catch(_:Exception){defaultSlots(d)}
        }
        private fun validTime(s:String)=try{LocalTime.parse(s);true}catch(_:Exception){false}

        fun updateOne(c:Context,m:AppWidgetManager,id:Int){
            val now=LocalDateTime.now()
            val ls=slots(c,now.dayOfWeek)
            val v=RemoteViews(c.packageName,R.layout.widget_school)
            val style=c.getSharedPreferences("widget_style",Context.MODE_PRIVATE)
            val imageUri=style.getString(MainActivity.KEY_IMAGE,null)
            val bg=style.getInt(MainActivity.KEY_BG_COLOR,Color.rgb(17,20,27))
            v.setInt(R.id.widget_root,"setBackgroundColor",bg)
            if(imageUri!=null){
                v.setImageViewUri(R.id.background_image,android.net.Uri.parse(imageUri))
                v.setViewVisibility(R.id.background_image,android.view.View.VISIBLE)
                v.setFloat(R.id.background_image,"setAlpha",style.getInt(MainActivity.KEY_OPACITY,100).coerceIn(0,100)/100f)
            }else v.setViewVisibility(R.id.background_image,android.view.View.GONE)

            val dn=listOf("","Понедельник","Вторник","Среда","Четверг","Пятница","Суббота","Воскресенье")[now.dayOfWeek.value]
            v.setTextViewText(R.id.day_label,"$dn · 11А")
            val current=ls.indexOfFirst{now.toLocalTime()>=LocalTime.parse(it.start)&&now.toLocalTime()<LocalTime.parse(it.end)}
            val next=ls.indexOfFirst{LocalTime.parse(it.start)>now.toLocalTime()}.takeIf{it>=0}
            val cur=ls.getOrNull(current)
            val nxt=next?.let{ls[it]}
            val end=when{cur!=null->LocalTime.parse(cur.end);nxt!=null->LocalTime.parse(nxt.start);else->null}
            var eventColor=Color.TRANSPARENT
            var eventNote=""
            if(cur!=null){eventColor=cur.color;eventNote=cur.note}
            else if(nxt!=null&&next!=null&&next>0){
                val gap=next-1
                val sp=c.getSharedPreferences("schedule_data",Context.MODE_PRIVATE)
                eventColor=sp.getInt("break_color_${now.dayOfWeek.value-1}_$gap",Color.TRANSPARENT)
                eventNote=sp.getString("break_note_${now.dayOfWeek.value-1}_$gap","")?:""
            }
            if(eventColor!=Color.TRANSPARENT) v.setInt(R.id.widget_root,"setBackgroundColor",eventColor)
            v.setTextViewText(R.id.note_label,eventNote)
            v.setViewVisibility(R.id.note_label,if(eventNote.isBlank())android.view.View.GONE else android.view.View.VISIBLE)

            if(end!=null){
                val target=now.toLocalDate().atTime(end)
                val ms=ChronoUnit.MILLIS.between(now,target).coerceAtLeast(0)
                v.setTextViewText(R.id.status_label,if(cur!=null)"${current+1}-й урок · ${cur.subject}" else "Перемена")
                v.setTextViewText(R.id.detail_label,if(cur!=null)"До конца урока" else "До начала ${(next?:0)+1}-го урока")
                v.setChronometer(R.id.countdown,SystemClock.elapsedRealtime()+ms,"%s",true)
                v.setChronometerCountDown(R.id.countdown,true)
                v.setTextViewText(R.id.next_label,if(cur!=null)"Следующее: ${nxt?.subject?: "конец занятий"}" else "Далее: ${nxt?.subject}")
                val alarm=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val pi=PendingIntent.getBroadcast(c,741,Intent(c,SchoolWidgetProvider::class.java).setAction(ACTION_UPDATE),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()+1500,pi)
            }else{
                v.setTextViewText(R.id.status_label,if(ls.isEmpty())"Сегодня нет уроков" else "Уроки закончились")
                v.setChronometer(R.id.countdown,SystemClock.elapsedRealtime(),"%s",false)
                v.setChronometerCountDown(R.id.countdown,false)
                v.setTextViewText(R.id.countdown,"00:00")
                v.setTextViewText(R.id.detail_label,"Хорошего дня!")
                v.setTextViewText(R.id.next_label,"Следующее занятие — по расписанию")
                var day=now.toLocalDate().plusDays(1)
                while(day.dayOfWeek==DayOfWeek.SATURDAY||day.dayOfWeek==DayOfWeek.SUNDAY)day=day.plusDays(1)
                val alarm=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val pi=PendingIntent.getBroadcast(c,741,Intent(c,SchoolWidgetProvider::class.java).setAction(ACTION_UPDATE),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,day.atTime(8,25).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),pi)
            }
            m.updateAppWidget(id,v)
        }
    }
}