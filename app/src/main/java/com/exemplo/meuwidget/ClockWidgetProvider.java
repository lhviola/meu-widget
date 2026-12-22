package com.exemplo.meuwidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.AlarmClock;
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
    // Dólar: a cada 5 minutos. Clima: a cada 30 minutos.
    // Com a tela apagada o widget não busca dados (economiza bateria).
    static final long INTERVALO_MS = 5 * 60 * 1000L;
    static final long CLIMA_INTERVALO_MS = 30 * 60 * 1000L;

    // Cidade usada até o usuário escolher outra no app.
    static final String CIDADE_PADRAO = "Mauá";
    static final String LATITUDE_PADRAO = "-23.6678";
    static final String LONGITUDE_PADRAO = "-46.4614";
    static final String URL_DOLAR = "https://economia.awesomeapi.com.br/last/USD-BRL";

    @Override
    public void onEnabled(Context context) {
        agendar(context);
    }

    @Override
    public void onDisabled(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pendingRefresh(context, false));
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
        final boolean forcar = intent.getBooleanExtra("forcar", false);
        if (ACTION_REFRESH.equals(acao) || AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(acao)) {
            final PendingResult resultado = goAsync();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (forcar || telaLigada(context)) {
                            buscarDados(context, forcar);
                        }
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

    private static boolean telaLigada(Context context) {
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    // ---------- Busca de dados ----------

    private static String urlClima(String latitude, String longitude) {
        return "https://api.open-meteo.com/v1/forecast?latitude=" + latitude
                + "&longitude=" + longitude
                + "&current=temperature_2m,weather_code"
                + "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1"
                + "&timezone=auto";
    }

    private static void buscarDados(Context context, boolean forcar) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = prefs.edit();
        long agora = System.currentTimeMillis();
        boolean climaVencido = forcar || !prefs.contains("temp") || !prefs.contains("maxima")
                || agora - prefs.getLong("clima_ts", 0L) > CLIMA_INTERVALO_MS - 5000L;
        if (climaVencido) {
            try {
                String latitude = prefs.getString("latitude", LATITUDE_PADRAO);
                String longitude = prefs.getString("longitude", LONGITUDE_PADRAO);
                JSONObject json = new JSONObject(baixar(urlClima(latitude, longitude)));
                JSONObject atual = json.getJSONObject("current");
                JSONObject dia = json.getJSONObject("daily");
                // Se a cidade mudou durante a busca, este resultado não vale mais.
                if (!latitude.equals(prefs.getString("latitude", LATITUDE_PADRAO))
                        || !longitude.equals(prefs.getString("longitude", LONGITUDE_PADRAO))) {
                    throw new IllegalStateException("cidade alterada");
                }
                ed.putFloat("temp", (float) atual.getDouble("temperature_2m"));
                ed.putInt("codigo", atual.getInt("weather_code"));
                ed.putFloat("maxima", (float) dia.getJSONArray("temperature_2m_max").getDouble(0));
                ed.putFloat("minima", (float) dia.getJSONArray("temperature_2m_min").getDouble(0));
                ed.putLong("clima_ts", agora);
            } catch (Exception ignorado) {
                // sem internet ou erro: mantém o valor anterior
            }
        }
        try {
            JSONObject usd = new JSONObject(baixar(URL_DOLAR)).getJSONObject("USDBRL");
            ed.putFloat("dolar", (float) Double.parseDouble(usd.getString("bid")));
            ed.putFloat("variacao", (float) Double.parseDouble(usd.getString("pctChange")));
            ed.putBoolean("tem_variacao", true);
        } catch (Exception ignorado) {
            // idem
        }
        ed.apply();
    }

    static String baixar(String endereco) throws Exception {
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

        String cidade = prefs.getString("cidade", CIDADE_PADRAO);
        String clima;
        if (prefs.contains("temp")) {
            int codigo = prefs.getInt("codigo", 0);
            // Temperatura primeiro: se o nome da cidade for longo, ela não é cortada.
            clima = String.format(br, "%s %.0f°C · %s · %s",
                    emoji(codigo), prefs.getFloat("temp", 0f), cidade, descricao(codigo));
        } else {
            clima = "--°C · " + cidade;
        }

        String minmax = "";
        if (prefs.contains("maxima")) {
            minmax = String.format(br, "máx %.0f° · mín %.0f°",
                    prefs.getFloat("maxima", 0f), prefs.getFloat("minima", 0f));
        }

        String dolar = "R$ --";
        String variacao = "";
        int corVariacao = 0xFFD5F7F5;
        if (prefs.contains("dolar")) {
            dolar = String.format(br, "R$ %.2f", prefs.getFloat("dolar", 0f));
            if (prefs.getBoolean("tem_variacao", false)) {
                float v = prefs.getFloat("variacao", 0f);
                if (v > 0) {
                    variacao = String.format(br, "▲ %.2f%% hoje", v);
                    corVariacao = 0xFFFFFFFF; // dólar subiu
                } else if (v < 0) {
                    variacao = String.format(br, "▼ %.2f%% hoje", Math.abs(v));
                    corVariacao = 0xFFFFFFFF; // dólar caiu
                } else {
                    variacao = "● estável hoje";
                }
            }
        }

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_clock);
        views.setTextViewText(R.id.clima_texto, clima);
        views.setTextViewText(R.id.clima_minmax, minmax);
        views.setTextViewText(R.id.dolar_valor, dolar);
        views.setTextViewText(R.id.dolar_var, variacao);
        views.setTextColor(R.id.dolar_var, corVariacao);
        // Tocar na metade direita atualiza na hora.
        views.setOnClickPendingIntent(R.id.area_direita, pendingRefresh(context, true));
        // Tocar no relógio abre os alarmes.
        views.setOnClickPendingIntent(R.id.area_esquerda, pendingAlarmes(context));

        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ClockWidgetProvider.class));
        for (int id : ids) {
            manager.updateAppWidget(id, views);
        }
    }

    private static String descricao(int codigo) {
        if (codigo == 0) return "Céu limpo";
        if (codigo <= 2) return "Parcialmente nublado";
        if (codigo == 3) return "Nublado";
        if (codigo == 45 || codigo == 48) return "Neblina";
        if (codigo >= 51 && codigo <= 57) return "Garoa";
        if (codigo >= 61 && codigo <= 67) return "Chuva";
        if (codigo >= 71 && codigo <= 77) return "Neve";
        if (codigo >= 80 && codigo <= 82) return "Pancadas de chuva";
        if (codigo >= 95) return "Tempestade";
        return "Tempo instável";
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

    private static PendingIntent pendingAlarmes(Context context) {
        Intent intent = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, 3, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    // forcar = true (toque do usuário): atualiza também o clima na hora.
    private static PendingIntent pendingRefresh(Context context, boolean forcar) {
        Intent intent = new Intent(context, ClockWidgetProvider.class);
        intent.setAction(ACTION_REFRESH);
        intent.putExtra("forcar", forcar);
        return PendingIntent.getBroadcast(context, forcar ? 2 : 1, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void agendar(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + INTERVALO_MS, pendingRefresh(context, false));
    }
}
