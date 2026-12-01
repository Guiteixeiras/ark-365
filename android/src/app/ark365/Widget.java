package app.ark365;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.RemoteViews;

import java.io.File;

/** Widget da tela inicial: o bichinho como ele estava na última vez que o app foi aberto. */
public class Widget extends AppWidgetProvider {
    static File imagem(Context c) {
        return new File(c.getFilesDir(), "widget.png");
    }

    static SharedPreferences pref(Context c) {
        return c.getSharedPreferences("widget", Context.MODE_PRIVATE);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        desenhar(c, m, ids);
    }

    static void atualizar(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        desenhar(c, m, m.getAppWidgetIds(new ComponentName(c, Widget.class)));
    }

    private static void desenhar(Context c, AppWidgetManager m, int[] ids) {
        if (ids == null || ids.length == 0) return;
        SharedPreferences p = pref(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        Bitmap b = null;
        File f = imagem(c);
        if (f.exists()) b = BitmapFactory.decodeFile(f.getPath());
        if (b != null) v.setImageViewBitmap(R.id.w_img, b);
        else v.setImageViewResource(R.id.w_img, R.drawable.frente);
        v.setTextViewText(R.id.w_nome, p.getString("nome", "Ark 365"));
        v.setTextViewText(R.id.w_frase, p.getString("frase", "Abre o app pra adotar um bichinho."));
        v.setOnClickPendingIntent(R.id.w_raiz, PendingIntent.getActivity(c, 3,
                new Intent(c, MainActivity.class).setAction("bichinho").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(ids, v);
    }
}
