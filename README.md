# Terminal Launcher

Launcher Android minimalista com aparência de terminal. Só roda como **app Android** (APK e AAB gerados pelo GitHub Actions) — sem versão de navegador/PWA.

## O que tem no projeto

```
www/                    o app (HTML único, embutido no APK)
  index.html
  icons/                ícones
android-native/         código Java do app Android (tela inicial, SMS, notificações)
android-res/            ícones Android (copiados para o projeto nativo no build)
branding/               splash, ícone 512 e gráfico de destaque para a Play Store
tools/apply_native.py   aplica o código nativo no projeto Android gerado
tools/make_icons.py     regenera todos os ícones (opcional)
capacitor.config.json   nome e ID do app Android
package.json
.github/workflows/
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

## 2. APK e AAB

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
- **Rede:** `ifconfig`, `ping`, `traceroute` e `nslookup` são simulados. O terminal não envia ICMP nem lê as interfaces reais.
- **Papel de parede:** a imagem vem da galeria que você escolhe e fica salva só neste app.
- **Fontes extras** (`font fira`, `font google ...`) vêm do Google Fonts e precisam de internet na primeira vez.

## Comandos

São quase 100 comandos (`help` lista, `help <comando>` detalha, `tutorial` passeia):

- **Launcher:** `apps`, `app <nome>`, digitar o nome do app, `pin`/`unpin`, `uninstall`, `shortcut`, `refresh`, `alias` (apelidos seus), sugestões ao digitar.
- **Aparelho:** `battery`/`bbman`, `sysinfo`, `status`, `flash`, `vibrate`, `volume`, `brightness`, `bluetooth`, `wifi`/`wifiinfo`, `location`, `keyboard`, `music`.
- **Rede de verdade:** `myip`, `curl`, `htmlextract`/`xt`, `rss`, `whois`, `tcping`, `portscan`, `lanscan`, `arp`, `netstat`, `speedtest`, `weather`. (`ping`, `traceroute`, `ifconfig`, `nslookup` seguem simulados.)
- **Utilidades:** `note`/`notes`, `timer`, `remind`, `regex`, `share`, `reply`, `search` e buscas `g`/`ddg`/`yt`/`w`/`maps`.
- **Sistema:** `about`, `changelog`, `tutorial`, `shell`, `shellrc`, `username`, `pwd`, `ctrlc`, `exit`, `restart`, `rate`, `donate`, `devutils`, `diag`.
- **Visual:** 20 temas (`theme`), `color`, `font`, `fontsize`, `wallpaper`.

## Iniciador padrão, notificações e SMS no app Android

O terminal só existe dentro do APK, com a ponte Android (`Capacitor.Plugins.Launcher`) sempre presente.

O app se declara como tela inicial no manifesto (`MAIN` + `LAUNCHER` + `HOME` + `DEFAULT`, aplicado por `tools/apply_native.py`), então o Android oferece o Terminal Launcher na lista de iniciadores. Nenhuma liberação pode ser concedida pelo app sozinho: cada uma exige a sua confirmação numa tela do sistema. O comando `setup` mostra a lista do que falta e abre a tela certa de cada passo, conferindo o resultado quando você volta.

| Comando | O que faz |
| --- | --- |
| `setup` | lista de configuração: iniciador padrão, acesso às notificações, SMS e avisos, com o próximo passo |
| `setup home` | abre a janela do sistema para definir o Terminal Launcher como app inicial padrão |
| `setup access` | abre direto a página do app em **Acesso a notificações** |
| `setup sms` / `setup notif` | pede as permissões de SMS / de avisos |
| `setup next` | abre o primeiro passo que ainda falta |
| `perms` | mostra o estado das permissões; `perms home`, `perms sms`, `perms notif`, `perms access` e `perms app` pedem ou abrem cada uma |
| `apps [busca]` | lista os apps instalados no celular, com botão para abrir |
| `app <nome>` | abre um app instalado pelo nome (ex.: `app whatsapp`); digitar só o nome do app também abre |
| `sms nome texto` | envia o SMS direto, sem abrir o app de mensagens (`sms --app nome texto` abre o app) |
| `inbox 10` / `inbox 5 sent` | lê os últimos SMS recebidos ou enviados |
| `notify on` | liga o espelhamento: as notificações de todos os apps aparecem no terminal como `[16:10] notif WhatsApp: Ana — oi` |
| `notify log` / `notify clear` | mostra ou apaga o histórico |

Primeira vez (ao abrir, o terminal avisa o que falta; digite `setup`):

1. `setup home` — confirme o Terminal Launcher como app inicial padrão. O botão Início passa a abrir o terminal.
2. `setup access` — ative "Terminal Launcher" em **Acesso a notificações** e confirme o aviso do sistema. Depois, `notify on` liga o espelhamento no terminal.
3. `setup sms` — aceite enviar, ler e receber SMS. SMS novos aparecem no terminal como `[16:10] sms +5511...: texto`.
4. `setup notif` — permita os avisos do próprio app (lembretes).
5. Em Android 13 ou mais novo, um APK instalado fora da loja pode ter o acesso às notificações e o SMS bloqueados ("configuração restrita"). Use `setup app`, toque no menu ⋮ e escolha **Permitir configurações restritas**. Depois repita os passos 2 e 3.

Detalhes:

- **Sugestões ao digitar:** enquanto você digita, uma fileira acima do prompt sugere comandos, atalhos e apps instalados, afunilando a cada letra (ex.: `w` → WhatsApp, whoami…; `wh` → WhatsApp, whoami). Toque numa sugestão para abrir o app ou completar o comando. A lista de apps vem do Android (apps com ícone na tela inicial), sem permissão extra, e fica em cache para as sugestões funcionarem já na abertura.

- O app guarda as últimas 100 notificações e os últimos 50 SMS recebidos no aparelho, mesmo com o terminal fechado. Ao abrir, ele mostra os que chegaram nesse intervalo. `notify clear` apaga o histórico de notificações.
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
- **Código nativo:** os arquivos Java são para o Capacitor 9. Se o Gradle apontar erro em `LauncherPlugin.java`, `NotificationService.java` ou `SmsReceiver.java`, o log do passo "Gerar APK de teste" mostra a linha.
- **Ícones:** se o Gradle acusar recurso duplicado ou ausente em `mipmap`, abra o projeto no Android Studio e use *File > New > Image Asset*, ou apague o passo "Aplicar ícones e splash" do workflow para ficar com o ícone padrão do Capacitor.
- **Avisos de versão das actions:** se o GitHub avisar que `actions/checkout`, `setup-node` etc. estão antigas, suba o número da versão (`@v4` para a mais recente).
