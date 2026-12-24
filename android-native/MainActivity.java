package __PACKAGE__;

import android.content.Intent;
import android.os.Bundle;

import com.getcapacitor.BridgeActivity;

/**
 * Atividade principal e tela inicial (HOME) do aparelho.
 * O intent-filter MAIN + LAUNCHER + HOME + DEFAULT e o launchMode singleTask
 * são aplicados no AndroidManifest.xml por tools/apply_native.py.
 */
public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(LauncherPlugin.class);
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        // Botão Início com o launcher já aberto: reaproveita a mesma tela,
        // sem empilhar outra cópia do terminal.
        super.onNewIntent(intent);
        setIntent(intent);
    }
}
