package com.exemplo.meuwidget;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView texto = new TextView(this);
        texto.setText("Widget instalado!\n\nSegure o dedo em um espaço vazio da tela inicial, "
                + "toque em \"Widgets\" e procure por \"Meu Widget\".");
        texto.setTextSize(18f);
        texto.setGravity(Gravity.CENTER);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        texto.setPadding(pad, pad, pad, pad);
        setContentView(texto);
    }
}
