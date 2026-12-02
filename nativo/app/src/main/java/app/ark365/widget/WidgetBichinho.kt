package app.ark365.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.RemoteViews
import app.ark365.MainActivity
import app.ark365.R
import java.io.File

/**
 * O bichinho na tela inicial. Mostra só o bichinho, o nome e a frase dele: nada do que foi escrito.
 * O app redesenha a imagem quando o bichinho muda; o widget só mostra a última.
 */
class WidgetBichinho : AppWidgetProvider() {
    override fun onUpdate(contexto: Context, gerenciador: AppWidgetManager, ids: IntArray) = mostrar(contexto, gerenciador, ids)

    companion object {
        private fun arquivo(c: Context) = File(c.filesDir, "widget.png")
        private fun pref(c: Context) = c.getSharedPreferences("widget", Context.MODE_PRIVATE)

        /** Guarda o bichinho de agora e atualiza os widgets que estiverem na tela. */
        fun atualizar(c: Context, imagem: Bitmap?, nome: String, frase: String) {
            val f = arquivo(c)
            if (imagem == null) f.delete() else File(c.filesDir, "widget.tmp").also { t ->
                t.outputStream().use { imagem.compress(Bitmap.CompressFormat.PNG, 100, it) }
                t.renameTo(f)
            }
            pref(c).edit().putString("nome", nome).putString("frase", frase).apply()
            val gerenciador = AppWidgetManager.getInstance(c)
            val ids = gerenciador.getAppWidgetIds(ComponentName(c, WidgetBichinho::class.java))
            if (ids.isNotEmpty()) mostrar(c, gerenciador, ids)
        }

        private fun mostrar(c: Context, gerenciador: AppWidgetManager, ids: IntArray) {
            val v = RemoteViews(c.packageName, R.layout.widget)
            val f = arquivo(c)
            if (f.isFile) BitmapFactory.decodeFile(f.path)?.let { v.setImageViewBitmap(R.id.w_img, it) } else v.setImageViewResource(R.id.w_img, R.drawable.frente)
            v.setTextViewText(R.id.w_nome, pref(c).getString("nome", null) ?: "Ark 365")
            v.setTextViewText(R.id.w_frase, pref(c).getString("frase", null) ?: "Abre o app pra adotar um bichinho.")
            val abrir = PendingIntent.getActivity(
                c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            v.setOnClickPendingIntent(R.id.w_raiz, abrir)
            gerenciador.updateAppWidget(ids, v)
        }
    }
}
