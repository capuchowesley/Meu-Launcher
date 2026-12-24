# Checklist de publicação na Google Play

## 1. Conta e decisões
- [ ] Conta de desenvolvedor no Play Console (taxa única de US$ 25) e
      verificação de identidade concluída.
- [ ] Se a conta pessoal foi criada depois de 13/11/2023: teste fechado com
      **pelo menos 12 testadores por 14 dias seguidos** antes da produção.
- [x] `appId` definitivo definido: `com.wpcapucho.terminallauncher` (não muda depois de publicar).
- [x] Nome do desenvolvedor e e-mail de contato definidos (WESLEY CAPUCHO, meuidwp@duck.com).

## 2. Política de privacidade
- [x] Preencher os campos em `privacy-policy.html`.
- [x] Publicar em URL pública estável: https://capuchowesley.github.io/Meu-Launcher/
- [ ] Linkar no Play Console e conferir que abre sem login.

## 3. Build de release (edição Play)
- [ ] `npx cap sync android`
- [ ] `python3 tools/apply_native.py --play` (sem SMS, só HTTPS, sem backup)
- [ ] Conferir no manifesto final: **nenhuma** permissão de SMS.
- [ ] `versionCode` maior que o anterior; `targetSdk` no nível exigido
      (Android 16/API 36 ou superior para novos apps e atualizações).
- [ ] Gerar **AAB** assinado (`bundleRelease`), não APK, para a Play.

## 4. Assinatura (upload key)
- [ ] Gerar sua chave: `keytool -genkeypair -v -keystore upload-keystore.jks
      -keyalg RSA -keysize 2048 -validity 10000 -alias upload`
- [ ] Guardar a chave e as senhas em local seguro com backup (perder a chave
      complica futuras atualizações; a Play pode redefinir a upload key, mas
      dá trabalho).
- [ ] **Nunca** subir `.jks`/senhas para o GitHub (já estão no `.gitignore`).
- [ ] Ativar a assinatura gerenciada pela Play (Play App Signing).

## 5. Play Console — conteúdo do app
- [ ] Política de privacidade (URL).
- [ ] Segurança dos dados conforme `SEGURANCA-DOS-DADOS.md`.
- [ ] Classificação de conteúdo (questionário IARC): sem conteúdo sensível.
- [ ] Público-alvo e conteúdo: não direcionado a crianças.
- [ ] Anúncios: não contém anúncios. Compras no app: nenhuma.
- [ ] Acesso ao app: sem login; se pedirem instruções de revisão, indicar
      `tutorial` e `help`, e que notificações/localização são opcionais.
- [ ] Declarações de permissão: nenhuma de SMS (edição Play). Se perguntarem
      do listener de notificações, usar o texto de `PERMISSOES.md`.

## 6. Ficha da loja
- [ ] Textos de `FICHA-DA-LOJA.md`, ícone 512×512, destaque 1024×500,
      capturas de tela reais do app.
- [ ] Nada de prometer SMS direto na ficha da edição Play.

## 7. Teste antes de enviar
- [ ] Instalar o AAB/APK Play em aparelho limpo: `setup`, `tutorial`,
      `help`, abrir apps, `theme preto`, `privacy`, `sms` abrindo o app de
      mensagens, `location` com explicação prévia.
- [ ] Confirmar que negar permissões não quebra o app.

## 8. Envio e depois
- [ ] Enviar para revisão (teste fechado → produção, conforme a conta).
- [ ] Responder à revisão com fatos e, se pedirem, vídeo do fluxo.
- [ ] A cada atualização: subir `versionCode`, revisar política/Data safety
      se algo de dados mudar, e manter as duas edições separadas.
