# Segurança dos dados (Data safety) — respostas prontas

Formulário do Play Console → Conteúdo do app → Segurança dos dados.
Base: edição Play (sem SMS). "Coletar" na definição do Google é transmitir
para fora do aparelho; processamento só no aparelho não é coleta.

- **O app coleta ou compartilha algum dos tipos de dados exigidos?** Não.
  - Localização: acessada só no aparelho, no comando `location`, nunca
    transmitida pelo app → não é coleta.
  - Notificações/mensagens: conteúdo lido só no aparelho (histórico local),
    nunca transmitido → não é coleta. SMS nem é acessado na edição Play.
  - Comandos de rede (`curl`, `weather` etc.) são transferências iniciadas
    pelo usuário para endereços que ele digitou → fora do escopo de coleta,
    mas descritas na política de privacidade.
  - Sem SDKs de terceiros de analytics/ads/crash: nada a declarar por SDK.
- **Todos os dados do usuário são criptografados em trânsito?** Não se aplica
  (sem coleta); na edição Play o tráfego é só HTTPS.
- **Usuários podem solicitar exclusão de dados?** Não há conta nem dados no
  servidor; no aparelho, `privacy clear` apaga tudo. Se o formulário pedir
  método de exclusão, indicar exclusão no próprio app.
- **URL da política de privacidade:** https://capuchowesley.github.io/Meu-Launcher/
- **Conta de usuário:** o app não permite criar conta → seção de exclusão de
  conta não se aplica.

Se um dia entrar analytics, crash reporting ou qualquer SDK que transmita
dados, este formulário e a política precisam ser atualizados **antes** da
versão ir ao ar.
