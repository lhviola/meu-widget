package com.exemplo.meuwidget;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;

public class MainActivity extends Activity {

    private EditText campo;
    private TextView atual;
    private TextView aviso;
    private LinearLayout resultados;
    private int ultimaBusca;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout tela = new LinearLayout(this);
        tela.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        tela.setPadding(pad, pad, pad, pad);

        atual = texto(tela, 20f);
        mostrarCidadeAtual();

        campo = new EditText(this);
        campo.setHint("Nome da cidade");
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        campo.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        campo.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int acao, KeyEvent evento) {
                buscar();
                return true;
            }
        });
        tela.addView(campo);

        Button botao = new Button(this);
        botao.setText("Buscar cidade");
        botao.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                buscar();
            }
        });
        tela.addView(botao);

        aviso = texto(tela, 16f);

        resultados = new LinearLayout(this);
        resultados.setOrientation(LinearLayout.VERTICAL);
        tela.addView(resultados);

        texto(tela, 14f).setText("\nPara colocar o widget: segure o dedo em um espaço vazio da tela "
                + "inicial, toque em \"Widgets\" e procure por \"Meu Widget\".");

        ScrollView rolagem = new ScrollView(this);
        rolagem.addView(tela);
        setContentView(rolagem);
    }

    private TextView texto(LinearLayout pai, float tamanho) {
        TextView t = new TextView(this);
        t.setTextSize(tamanho);
        pai.addView(t);
        return t;
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(ClockWidgetProvider.PREFS, Context.MODE_PRIVATE);
    }

    private void mostrarCidadeAtual() {
        atual.setText("Cidade atual: "
                + prefs().getString("cidade", ClockWidgetProvider.CIDADE_PADRAO));
    }

    private void buscar() {
        final String nome = campo.getText().toString().trim();
        if (nome.length() < 2) {
            aviso.setText("Digite pelo menos 2 letras.");
            return;
        }
        final int busca = ++ultimaBusca;
        aviso.setText("Buscando...");
        resultados.removeAllViews();
        new Thread(new Runnable() {
            @Override
            public void run() {
                JSONArray achadas = null;
                try {
                    String url = "https://geocoding-api.open-meteo.com/v1/search?name="
                            + URLEncoder.encode(nome, "UTF-8") + "&count=10&language=pt&format=json";
                    JSONObject json = new JSONObject(ClockWidgetProvider.baixar(url));
                    achadas = json.optJSONArray("results");
                    if (achadas == null) {
                        achadas = new JSONArray();
                    }
                } catch (Exception erro) {
                    // achadas continua null: falha na busca
                }
                final JSONArray lista = achadas;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (busca == ultimaBusca) {
                            mostrarResultados(lista);
                        }
                    }
                });
            }
        }).start();
    }

    private void mostrarResultados(JSONArray lista) {
        if (lista == null) {
            aviso.setText("Não foi possível buscar. Verifique a internet e tente de novo.");
            return;
        }
        if (lista.length() == 0) {
            aviso.setText("Nenhuma cidade encontrada.");
            return;
        }
        aviso.setText("Toque na cidade desejada:");
        for (int i = 0; i < lista.length(); i++) {
            final JSONObject cidade = lista.optJSONObject(i);
            if (cidade == null) {
                continue;
            }
            StringBuilder rotulo = new StringBuilder(cidade.optString("name"));
            for (String parte : new String[] {"admin1", "country"}) {
                if (cidade.optString(parte).length() > 0) {
                    rotulo.append(", ").append(cidade.optString(parte));
                }
            }
            Button botao = new Button(this);
            botao.setAllCaps(false);
            botao.setText(rotulo.toString());
            botao.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    escolher(cidade);
                }
            });
            resultados.addView(botao);
        }
    }

    private void escolher(JSONObject cidade) {
        // Apaga o clima da cidade anterior para não aparecer com o nome novo.
        prefs().edit()
                .putString("cidade", cidade.optString("name"))
                .putString("latitude", cidade.optString("latitude"))
                .putString("longitude", cidade.optString("longitude"))
                .remove("temp").remove("codigo").remove("maxima").remove("minima")
                .remove("clima_ts")
                .apply();
        Intent atualizar = new Intent(this, ClockWidgetProvider.class);
        atualizar.setAction(ClockWidgetProvider.ACTION_REFRESH);
        atualizar.putExtra("forcar", true);
        sendBroadcast(atualizar);

        resultados.removeAllViews();
        campo.setText("");
        aviso.setText("Cidade salva. O widget está sendo atualizado.");
        mostrarCidadeAtual();
    }
}
