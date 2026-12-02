package app.ark365

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import app.ark365.widget.WidgetBichinho

/**
 * O widget do bichinho. O nome `app.ark365.Widget` é o mesmo do app antigo: quando este app
 * instala por cima dele, o widget que já está na tela continua funcionando.
 */
class Widget : AppWidgetProvider() {
    override fun onUpdate(contexto: Context, gerenciador: AppWidgetManager, ids: IntArray) = WidgetBichinho.mostrar(contexto, gerenciador, ids)
}
