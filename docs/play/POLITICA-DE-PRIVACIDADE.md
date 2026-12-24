# Política de Privacidade — Terminal Launcher

**Última atualização:** [PREENCHER: data]
**Desenvolvedor:** [PREENCHER: seu nome ou nome do desenvolvedor]
**Contato:** [PREENCHER: e-mail de contato]

O Terminal Launcher é um iniciador (launcher) Android com aparência de
terminal. Esta política explica, de forma direta, quais dados o aplicativo
acessa e o que acontece com eles.

## Resumo

- O aplicativo **não tem conta de usuário, não tem servidor próprio, não exibe
  anúncios, não usa analytics nem rastreadores** de terceiros.
- **Nenhum dado pessoal é coletado ou compartilhado** pelo desenvolvedor.
- Tudo o que o aplicativo guarda (temas, atalhos, contatos que você cadastra,
  notas, apelidos e históricos) fica **somente no seu aparelho**, fora de
  backup automático, e pode ser apagado a qualquer momento com o comando
  `privacy clear` ou desinstalando o aplicativo.

## Dados acessados no aparelho (somente com a sua permissão)

- **Notificações de outros aplicativos** (opcional): se você liberar o
  "Acesso a notificações" nos ajustes do Android, o aplicativo lê o título e o
  texto das notificações para exibi-las no terminal e mantém um histórico
  local das últimas 100. Esse conteúdo pode incluir mensagens e códigos
  recebidos por outros aplicativos. Ele **nunca sai do aparelho**.
- **SMS** (somente na edição completa distribuída fora da Google Play): se
  você conceder a permissão, o aplicativo envia, lê e recebe SMS para os
  comandos `sms`, `inbox` e `reply`, guardando localmente os últimos 50 SMS
  recebidos. Na edição da Google Play o aplicativo **não** acessa SMS: o
  comando `sms` apenas abre o seu aplicativo de mensagens com o texto pronto.
- **Localização** (opcional): usada apenas quando você executa o comando
  `location`, para mostrar as coordenadas na tela. A posição não é enviada a
  nenhum servidor pelo aplicativo.
- **Lista de aplicativos instalados**: usada para você abrir aplicativos por
  comando e para as sugestões enquanto digita. Fica em cache local.
- **Estado do aparelho** (bateria, Wi-Fi, rede, volume, brilho, lanterna):
  lido ou ajustado somente quando você executa o comando correspondente.

Antes do primeiro uso de notificações, SMS (edição completa) ou localização, o
aplicativo mostra uma explicação na tela e pede a sua confirmação. Você pode
revogar qualquer acesso a qualquer momento nos ajustes do Android.

## Rede

O aplicativo só acessa a rede quando **você** executa um comando de rede
(ex.: `curl`, `whois`, `weather`, `rss`, `speedtest`). Nesses casos, a
requisição vai diretamente do seu aparelho para o endereço que você digitou
(ou, no `weather`, para o serviço de previsão Open-Meteo com o nome da cidade
que você informou). O desenvolvedor não recebe nem registra essas requisições.

## Compartilhamento

Nenhum dado é vendido, alugado ou compartilhado com terceiros. Quando você usa
comandos como `share`, `call` ou `sms` (edição Play), o conteúdo é entregue ao
aplicativo que você escolher no próprio aparelho, por ação sua.

## Retenção e exclusão

Os dados locais permanecem no aparelho até você apagá-los com
`privacy clear`, limpar os dados do aplicativo nos ajustes do Android ou
desinstalá-lo. Como não há conta nem servidor, não há dados seus em poder do
desenvolvedor para excluir.

## Crianças

O aplicativo não é direcionado a crianças e não coleta dados de ninguém,
incluindo crianças.

## Alterações

Se esta política mudar, a nova versão será publicada nesta mesma página com a
data de atualização. Mudanças relevantes de acesso a dados também serão
avisadas dentro do aplicativo antes de entrarem em vigor.

## Contato

Dúvidas sobre privacidade: [PREENCHER: e-mail de contato]
