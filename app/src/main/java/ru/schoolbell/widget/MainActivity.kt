package ru.schoolbell.widget
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
class MainActivity : Activity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
  setContentView(TextView(this).apply { text = "Школьный таймер · 11А\n\nДобавь виджет на главный экран: зажми пустое место → Виджеты → Школьный таймер."; textSize=18f; setPadding(32,48,32,32) })
  sendBroadcast(Intent(this, SchoolWidgetProvider::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE))
 }
}
