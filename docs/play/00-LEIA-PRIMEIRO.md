# Terminal Launcher na Google Play — pacote de publicação

Este pacote deixa o app pronto para publicar seguindo as políticas da Play.
A decisão mais importante já está tomada e implementada:

## Duas edições (por causa da política de SMS)

A política de SMS da Play só permite `READ_SMS`/`RECEIVE_SMS`/`SEND_SMS` para o
app padrão de SMS/telefone/assistente ou exceções bem específicas (backup,
antispam, automação de dispositivo etc.). Um launcher **não** se enquadra, e
tentar declarar mesmo assim costuma terminar em rejeição. Por isso:

| Edição | Como gerar | SMS |
|---|---|---|
| **Completa** (GitHub/direto) | `python3 tools/apply_native.py` | enviar, ler e receber direto no terminal |
| **Google Play** | `python3 tools/apply_native.py --play` | sem permissões de SMS; `sms` abre o app de mensagens com o texto pronto; `inbox` não existe |

Na edição Play também: `allowBackup=false` e tráfego só `https`
(`usesCleartextTraffic=false`).

## O que tem neste pacote

- `POLITICA-DE-PRIVACIDADE.md` e `privacy-policy.html` — política pronta para
  hospedar (GitHub Pages) e linkar no Play Console e dentro do app.
- `SEGURANCA-DOS-DADOS.md` — respostas prontas do formulário Data safety.
- `PERMISSOES.md` — justificativa de cada permissão e textos das declarações.
- `FICHA-DA-LOJA.md` — título, descrições PT/EN, categoria e textos da ficha.
- `CHECKLIST-DE-PUBLICACAO.md` — passo a passo: conta, testes, assinatura,
  AAB, capturas e envio para revisão.
- `SEGURANCA.md` — práticas de segurança do app e do processo de release.

## Antes de publicar, você precisa decidir/preencher

1. **Nome de pacote definitivo** (`appId` em `capacitor.config.json`): hoje é
   `com.wpcapucho.terminallauncher`. Depois de publicado **não dá para trocar**. Se o app
   é seu, considere algo como `io.github.SEUUSUARIO.terminallauncher`.
2. **Seu nome (ou nome do desenvolvedor) e e-mail de contato** na política de
   privacidade e na ficha (campos já preenchidos: WESLEY CAPUCHO, meuidwp@duck.com).
3. **URL pública da política de privacidade** (sugestão: GitHub Pages do
   repositório, arquivo `privacy-policy.html` deste pacote).
4. **Chave de assinatura (upload key)** — gere a sua e guarde backup; passo a
   passo no checklist. Nunca suba a chave para o GitHub.
