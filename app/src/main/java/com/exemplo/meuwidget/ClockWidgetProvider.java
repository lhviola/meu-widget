package com.exemplo.meuwidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

public class ClockWidgetProvider extends AppWidgetProvider {

    static final String ACTION_REFRESH = "com.exemplo.meuwidget.REFRESH";
    static final String PREFS = "dados";
    static final long INTERVALO_MS = 5 * 60 * 1000L;

    // Mauá - SP
    static final String URL_CLIMA =
            "https://api.open-meteo.com/v1/forecast?latitude=-23.6678&longitude=-46.4614"
                    + "&current=temperature_2m,weather_code&timezone=America%2FSao_Paulo";
    static final String URL_DOLAR = "https://economia.awesomeapi.com.br/last/USD-BRL";

    @Override
    public void onEnabled(Context context) {
        agendar(context);
    }

    @Override
    public void onDisabled(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pendingRefresh(context));
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        // Mostra na hora o que já está guardado; a busca na internet vem em seguida.
        desenhar(context);
    }

    @Override
    public void onReceive(final Context context, Intent intent) {
        super.onReceive(context, intent);
        String acao = intent.getAction();
        if (ACTION_REFRESH.equals(acao) || AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(acao)) {
            final PendingResult resultado = goAsync();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        buscarDados(context);
                        desenhar(context);
                    } catch (Exception ignorado) {
                        // mantém os últimos dados guardados
                    } finally {
                        agendar(context);
                        resultado.finish();
                    }
                }
            }).start();
        }
    }

    // ---------- Busca de dados ----------

    private static void buscarDados(Context context) {
        SharedPreferences.Editor ed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        try {
            JSONObject atual = new JSONObject(baixar(URL_CLIMA)).getJSONObject("current");
            ed.putFloat("temp", (float) atual.getDouble("temperature_2m"));
            ed.putInt("codigo", atual.getInt("weather_code"));
        } catch (Exception ignorado) {
            // sem internet ou erro: mantém o valor anterior
        }
        try {
            JSONObject usd = new JSONObject(baixar(URL_DOLAR)).getJSONObject("USDBRL");
            ed.putFloat("dolar", (float) Double.parseDouble(usd.getString("bid")));
        } catch (Exception ignorado) {
            // idem
        }
        ed.apply();
    }

    private static String baixar(String endereco) throws Exception {
        HttpURLConnection conexao = (HttpURLConnection) new URL(endereco).openConnection();
        conexao.setConnectTimeout(10000);
        conexao.setReadTimeout(10000);
        conexao.setRequestProperty("User-Agent", "MeuWidget/1.0");
        try {
            InputStream in = conexao.getInputStream();
            BufferedReader leitor = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String linha;
            while ((linha = leitor.readLine()) != null) {
                sb.append(linha);
            }
            return sb.toString();
        } finally {
            conexao.disconnect();
        }
    }

    // ---------- Desenho do widget ----------

    private static void desenhar(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Locale br = new Locale("pt", "BR");

        String clima;
        if (prefs.contains("temp")) {
            clima = String.format(br, "Mauá %s %.0f°C",
                    emoji(prefs.getInt("codigo", 0)), prefs.getFloat("temp", 0f));
        } else {
            clima = "Mauá --°C";
        }

        String dolar;
        if (prefs.contains("dolar")) {
            dolar = String.format(br, "US$ 1 = R$ %.2f", prefs.getFloat("dolar", 0f));
        } else {
            dolar = "US$ 1 = R$ --";
        }

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_clock);
        views.setTextViewText(R.id.clima_texto, clima);
        views.setTextViewText(R.id.dolar_texto, dolar);
        // Tocar na metade direita atualiza na hora.
        views.setOnClickPendingIntent(R.id.area_direita, pendingRefresh(context));

        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ClockWidgetProvider.class));
        for (int id : ids) {
            manager.updateAppWidget(id, views);
        }
    }

    private static String emoji(int codigo) {
        if (codigo == 0) return "☀️";
        if (codigo <= 2) return "🌤️";
        if (codigo == 3) return "☁️";
        if (codigo == 45 || codigo == 48) return "🌫️";
        if (codigo >= 51 && codigo <= 57) return "🌦️";
        if (codigo >= 61 && codigo <= 67) return "🌧️";
        if (codigo >= 71 && codigo <= 77) return "❄️";
        if (codigo >= 80 && codigo <= 82) return "🌧️";
        if (codigo >= 95) return "⛈️";
        return "🌡️";
    }

    // ---------- Agendamento ----------

    private static PendingIntent pendingRefresh(Context context) {
        Intent intent = new Intent(context, ClockWidgetProvider.class);
        intent.setAction(ACTION_REFRESH);
        return PendingIntent.getBroadcast(context, 1, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void agendar(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + INTERVALO_MS, pendingRefresh(context));
    }
}
