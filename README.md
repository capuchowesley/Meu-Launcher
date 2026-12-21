# Terminal Launcher

Launcher minimalista com aparência de terminal. Roda como **PWA** (instalável pelo navegador) e como **app Android** (APK e AAB gerados pelo GitHub Actions).

## O que tem no projeto

```
www/                    o app (HTML único), manifest e service worker
  index.html
  manifest.webmanifest
  sw.js
  icons/                ícones do PWA
android-native/         código Java do app Android (SMS, notificações)
android-res/            ícones Android (copiados para o projeto nativo no build)
branding/               splash, ícone 512 e gráfico de destaque para a Play Store
tools/apply_native.py   aplica o código nativo no projeto Android gerado
tools/make_icons.py     regenera todos os ícones (opcional)
capacitor.config.json   nome e ID do app Android
package.json
.github/workflows/
  pages.yml             publica o PWA no GitHub Pages
  android.yml           gera APK de teste, APK assinado e AAB assinado
```

A pasta `android/` não vai no repositório: o workflow cria o projeto nativo a cada build (`npx cap add android`).

## 1. Subir para o GitHub

```bash
git init
git add .
git commit -m "Terminal Launcher"
git branch -M main
git remote add origin https://github.com/SEU_USUARIO/SEU_REPO.git
git push -u origin main
```

## 2. PWA no GitHub Pages

1. No repositório: **Settings > Pages > Build and deployment > Source: GitHub Actions**.
2. Cada push em `main` que mexer em `www/` publica o app em `https://SEU_USUARIO.github.io/SEU_REPO/`.
3. No celular, abra o endereço e use **Adicionar à tela inicial** (Chrome: menu ⋮ > *Instalar app*; iPhone: Compartilhar > *Adicionar à Tela de Início*).

O PWA funciona offline depois do primeiro acesso. Se você mudar arquivos em `www/`, aumente o número de `CACHE` em `www/sw.js` (ex.: `tl-v2`) para o navegador renovar o cache.

## 3. APK e AAB

### Antes de começar: troque o ID do app

Em `capacitor.config.json`, troque `"appId": "dev.termlauncher.app"` por um ID seu, no formato `com.seusite.launcher`. O ID não pode mudar depois que o app entrar na Play Store, e a Play Store recusa IDs que começam com `com.example`.

### APK de teste (sem configurar nada)

1. Aba **Actions > Gerar APK e AAB (Android) > Run workflow**.
2. Ao terminar, baixe o arquivo em **Artifacts > terminal-launcher-android**.
3. `terminal-launcher-debug.apk` instala direto no celular (permita instalar de fontes desconhecidas).

### APK e AAB de release (assinados)

Crie uma chave de assinatura uma única vez:

```bash
keytool -genkeypair -v -keystore release.jks -alias launcher \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.jks      # no macOS: base64 -i release.jks
```

Guarde o `release.jks` e as senhas em lugar seguro, fora do repositório. Sem a chave você não consegue atualizar o app depois.

No repositório, em **Settings > Secrets and variables > Actions > New repository secret**, crie:

| Segredo | Valor |
| --- | --- |
| `KEYSTORE_BASE64` | saída do comando `base64` acima |
| `KEYSTORE_PASSWORD` | senha do keystore |
| `KEY_ALIAS` | `launcher` (ou o alias que você usou) |
| `KEY_PASSWORD` | senha da chave |

Rode o workflow de novo. Os artifacts passam a incluir:

- `terminal-launcher-release.apk`: instalação direta, fora da loja.
- `terminal-launcher-release.aab`: arquivo para enviar à Play Console.

Para publicar na página **Releases**, crie uma tag: `git tag v1.0.0 && git push origin v1.0.0`. O número da versão vem da tag, e o `versionCode` vem do número da execução.

### Play Store

- Envie o `.aab` na Play Console e deixe a **Play App Signing** ativada.
- `branding/play-icon-512.png` e `branding/play-feature-graphic-1024x500.png` servem para a ficha da loja.
- Contas pessoais novas passam por um período de teste fechado antes da publicação. Confira as regras atuais na Play Console.

## Build local (opcional)

Precisa de Node 24+ e Android Studio 2026.1.4 ou mais novo.

```bash
npm install
npx cap add android
python3 tools/apply_native.py        # código nativo (use --no-sms para a versão da Play Store)
cp -r android-res/. android/app/src/main/res/
npx cap sync android
npx cap open android        # abre no Android Studio
# ou, pela linha de comando:
cd android && ./gradlew assembleDebug bundleRelease
```

## Como o app se comporta no Android

- **Ligações** (`call`) abrem o discador do aparelho. Quem liga é você.
- **SMS e notificações** têm recursos próprios no app, descritos na próxima seção.
- **Rede:** `ifconfig`, `ping`, `traceroute` e `nslookup` são simulados. Um app web não envia ICMP nem lê as interfaces reais.
- **Papel de parede:** a imagem vem da galeria que você escolhe e fica salva só neste app.
- **Fontes extras** (`font fira`, `font google ...`) vêm do Google Fonts e precisam de internet na primeira vez.

## SMS direto e notificações no app Android

Estes comandos só funcionam dentro do APK. No navegador e no PWA eles avisam que dependem do app.

| Comando | O que faz |
| --- | --- |
| `perms` | mostra o estado das 3 permissões; `perms sms`, `perms notif`, `perms access` e `perms app` pedem ou abrem cada uma |
| `sms nome texto` | envia o SMS direto, sem abrir o app de mensagens (`sms --app nome texto` abre o app) |
| `inbox 10` / `inbox 5 sent` | lê os últimos SMS recebidos ou enviados |
| `notify on` | liga o espelhamento: as notificações de todos os apps aparecem no terminal como `[16:10] notif WhatsApp: Ana — oi` |
| `notify log` / `notify clear` | mostra ou apaga o histórico |

Primeira vez:

1. `perms sms` abre o pedido do sistema (enviar, ler e receber SMS). SMS novos passam a aparecer no terminal como `[16:10] sms +5511...: texto` enquanto o app está aberto.
2. `notify on` pede a permissão de avisos e abre a tela **Acesso a notificações**. Ative "Terminal Launcher" na lista.
3. Em Android 13 ou mais novo, um APK instalado fora da loja pode ter essas opções bloqueadas. Use `perms app`, toque no menu ⋮ e escolha **Permitir configurações restritas**. Depois repita o passo 2.

Detalhes:

- O app guarda as últimas 100 notificações no aparelho, mesmo com o terminal fechado. Ao abrir, ele mostra as que chegaram nesse intervalo. `notify clear` apaga tudo.
- Notificações costumam trazer dados sensíveis (códigos, mensagens). Elas ficam só no aparelho, sem envio para a internet, mas qualquer pessoa com acesso ao launcher desbloqueado as vê.
- O SMS é entregue ao sistema para envio. O app não recebe confirmação de entrega, e o envio usa o chip padrão para SMS e pode gerar cobrança da operadora.
- `remind` agenda o lembrete dentro do app e só dispara com o app aberto.
- Cada app mostra seu nome no feed se tiver ícone de abrir. Os demais aparecem pelo nome do pacote.

### Play Store e SMS

A Play Store só aceita as permissões de SMS em apps que são o app de mensagens padrão (ou que tenham uma exceção aprovada). Um `.aab` com SMS provavelmente será recusado. Duas saídas:

- Distribua o **APK** (`terminal-launcher-release.apk`) fora da loja, com SMS.
- Para a loja, rode o workflow manualmente e **desmarque a opção "Incluir SMS"**. O AAB sai sem as permissões e sem o receptor de SMS (o acesso às notificações continua, mas a Play Console pode pedir uma declaração de uso). Nessa versão `sms` e `inbox` avisam que não têm permissão, e `sms --app` continua abrindo o app de mensagens.

## Se o build falhar

- **Versão do Capacitor:** o `package.json` usa `^9.0.0`. Se o `npm install` reclamar, ajuste para a versão que existir no npm.
- **JDK:** o workflow usa JDK 21. Se o Gradle pedir outro, mude `java-version` em `.github/workflows/android.yml`.
- **Código nativo:** os arquivos Java foram escritos para o Capacitor 9, mas não foram compilados antes da entrega. Se o Gradle apontar erro em `LauncherPlugin.java`, `NotificationService.java` ou `SmsReceiver.java`, o log do passo "Gerar APK de teste" mostra a linha. Envie esse trecho do log que eu corrijo.
- **Ícones:** se o Gradle acusar recurso duplicado ou ausente em `mipmap`, abra o projeto no Android Studio e use *File > New > Image Asset*, ou apague o passo "Aplicar ícones e splash" do workflow para ficar com o ícone padrão do Capacitor.
- **Avisos de versão das actions:** se o GitHub avisar que `actions/checkout`, `setup-node` etc. estão antigas, suba o número da versão (`@v4` para a mais recente).
