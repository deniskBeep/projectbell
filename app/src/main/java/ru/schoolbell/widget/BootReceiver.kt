package ru.schoolbell.widget
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
class BootReceiver : BroadcastReceiver() {
 override fun onReceive(context: Context, intent: Intent) {
  if (intent.action == Intent.ACTION_BOOT_COMPLETED) context.sendBroadcast(Intent(context, SchoolWidgetProvider::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE))
 }
}
