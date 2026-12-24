# Segurança

## No aplicativo
- Dados locais na área privada do app; `allowBackup=false` (históricos e
  configurações fora de backup automático).
- Edição Play sem permissões de SMS e com tráfego somente HTTPS.
- Permissões mínimas, pedidas no uso, com explicação prévia e confirmação
  para acessos sensíveis (notificações, SMS na edição completa, localização).
- Históricos limitados (100 notificações, 50 SMS recebidos) e apagáveis com
  `privacy clear`.
- Sem SDKs de terceiros além do Capacitor; sem analytics/ads/crash reporting.
- Comandos de rede só executam o que o usuário digita; respostas são exibidas
  como texto, sem execução de código remoto.

## No processo
- Chave de assinatura fora do repositório, com backup seguro; senhas nunca em
  código ou chat.
- Release sempre a partir do código-fonte versionado; conferir o manifesto do
  artefato final (permissões) antes de enviar.
- Atualizar Capacitor/Android quando saírem correções de segurança e manter o
  `targetSdk` no nível exigido pela Play.
- Se um dia entrar qualquer coleta de dados, atualizar política de
  privacidade e Data safety antes da release.
