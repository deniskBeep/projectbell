package ru.schoolbell.widget
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
class SchoolWidgetProvider : AppWidgetProvider() {
 override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){ ids.forEach{ updateOne(c,m,it) } }
 override fun onReceive(c:Context,i:Intent){ super.onReceive(c,i); if(i.action==ACTION_UPDATE){ val m=AppWidgetManager.getInstance(c); m.getAppWidgetIds(android.content.ComponentName(c,SchoolWidgetProvider::class.java)).forEach{updateOne(c,m,it)} } }
 companion object {
  const val ACTION_UPDATE="ru.schoolbell.widget.UPDATE"
  data class Slot(val start:String,val end:String,val subject:String)
  val subjects=mapOf(
   DayOfWeek.MONDAY to listOf("Разговор о важном","Иностранный язык / Информатика","Информатика / Иностранный язык","ОБЗР","Математика","География"),
   DayOfWeek.TUESDAY to listOf("Геометрия","Геометрия","Обществознание","Обществознание","Иностранный язык / Информатика","Информатика / Иностранный язык","Физкультура","Физкультура"),
   DayOfWeek.WEDNESDAY to listOf("Алгебра","Алгебра","Русский язык","Русский язык","История","История","Физика","Физика"),
   DayOfWeek.THURSDAY to listOf("Информатика","Литература","Геометрия","Иностранный язык / Информатика","Информатика / Иностранный язык","Решение геометрических задач"),
   DayOfWeek.FRIDAY to listOf("Классный час","Информатика","Алгебра","Алгебра","Биология","Химия","Литература","Литература"))
  fun slots(d:DayOfWeek):List<Slot>{
   val t=if(d==DayOfWeek.MONDAY||d==DayOfWeek.WEDNESDAY||d==DayOfWeek.FRIDAY) listOf("08:30-09:00","09:20-09:55","10:15-10:50","11:10-11:45","12:00-12:35","12:50-13:25","13:40-14:15","14:25-15:00") else listOf("08:30-09:05","09:25-10:00","10:20-10:55","11:15-11:50","12:05-12:40","12:55-13:30","13:45-14:20","14:30-15:05")
   return t.mapIndexed{i,s-> val p=s.split("-"); Slot(p[0],p[1],subjects[d]?.getOrNull(i)?: "Урок ${i+1}")}.take(subjects[d]?.size?:0)
  }
  fun updateOne(c:Context,m:AppWidgetManager,id:Int){
   val now=LocalDateTime.now(); val ls=slots(now.dayOfWeek); val v=RemoteViews(c.packageName,R.layout.widget_school)
   val style=c.getSharedPreferences("widget_style",Context.MODE_PRIVATE)
   val imageUri=style.getString(MainActivity.KEY_IMAGE,null)
   if(imageUri!=null){
    v.setImageViewUri(R.id.background_image,android.net.Uri.parse(imageUri))
    v.setViewVisibility(R.id.background_image,android.view.View.VISIBLE)
    v.setFloat(R.id.background_image,"setAlpha",style.getInt(MainActivity.KEY_OPACITY,100).coerceIn(0,100)/100f)
   } else {
    v.setViewVisibility(R.id.background_image,android.view.View.GONE)
   }
   val dn=listOf("","Понедельник","Вторник","Среда","Четверг","Пятница","Суббота","Воскресенье")[now.dayOfWeek.value]
   v.setTextViewText(R.id.day_label,"$dn · 11А")
   val cur=ls.firstOrNull{now.toLocalTime()>=LocalTime.parse(it.start)&&now.toLocalTime()<LocalTime.parse(it.end)}
   val nxt=ls.firstOrNull{LocalTime.parse(it.start)>now.toLocalTime()}
   val end=when {cur!=null->LocalTime.parse(cur.end);nxt!=null->LocalTime.parse(nxt.start);else->null}
   if(end!=null){
    val target=now.toLocalDate().atTime(end); val ms=ChronoUnit.MILLIS.between(now,target).coerceAtLeast(0)
    v.setTextViewText(R.id.status_label,if(cur!=null) "${ls.indexOf(cur)+1}-й урок · ${cur.subject}" else "Перемена")
    v.setTextViewText(R.id.detail_label,if(cur!=null)"До конца урока" else "До начала ${ls.indexOf(nxt)+1}-го урока")
    v.setChronometer(R.id.countdown,SystemClock.elapsedRealtime()+ms,"%s",true); v.setChronometerCountDown(R.id.countdown,true)
    v.setTextViewText(R.id.next_label,if(cur!=null) "Следующее: ${nxt?.subject?: "конец занятий"}" else "Далее: ${nxt?.subject}")
    val alarm=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi=PendingIntent.getBroadcast(c,741,Intent(c,SchoolWidgetProvider::class.java).setAction(ACTION_UPDATE),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()+1500,pi)
   } else {
    v.setTextViewText(R.id.status_label,if(ls.isEmpty())"Сегодня нет уроков" else "Уроки закончились")
    // Stop the previous countdown instead of leaving the old Chronometer running below zero.
    v.setChronometer(R.id.countdown,SystemClock.elapsedRealtime(),"%s",false)
    v.setChronometerCountDown(R.id.countdown,false)
    v.setTextViewText(R.id.countdown,"00:00")
    v.setTextViewText(R.id.detail_label,"Хорошего дня!")
    v.setTextViewText(R.id.next_label,"Следующее занятие — по расписанию")
    // Re-check at the start of the next school day, including after weekends.
    var nextDay=now.toLocalDate().plusDays(1)
    while(nextDay.dayOfWeek==DayOfWeek.SATURDAY || nextDay.dayOfWeek==DayOfWeek.SUNDAY) nextDay=nextDay.plusDays(1)
    val alarm=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi=PendingIntent.getBroadcast(c,741,Intent(c,SchoolWidgetProvider::class.java).setAction(ACTION_UPDATE),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,nextDay.atTime(8,25).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),pi)
   }
   m.updateAppWidget(id,v)
  }
 }
}
