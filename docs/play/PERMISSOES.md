# Permissões — justificativa e declarações

Princípio: permissão mínima, pedida só no uso, com explicação antes.

## Edição Google Play (`--play`)

| Permissão/acesso | Para quê | Quando é pedido |
|---|---|---|
| Papel de tela inicial (HOME) | ser o launcher | comando `setup home` |
| Acesso a notificações (listener) | mostrar notificações no terminal e histórico local (função central de launcher: interface alternativa) | `setup access`, após explicação e confirmação no terminal |
| `POST_NOTIFICATIONS` | avisos do próprio app (ex.: timer) | `setup notif` |
| `ACCESS_FINE/COARSE_LOCATION` | comando `location` | só ao executar `location`, após explicação |
| `ACCESS_WIFI_STATE` / `ACCESS_NETWORK_STATE` | `wifiinfo`, `status`, `netstat` | normal (sem prompt) |
| `VIBRATE` | `vibrate`, timer | normal |
| `FLASHLIGHT` | `flash` | normal |
| `INTERNET` | comandos de rede digitados pelo usuário | normal |
| Modificar configurações do sistema (acesso especial) | `brightness` | só ao usar `brightness` |
| `<queries>` de apps lançáveis | listar/abrir apps instalados sem `QUERY_ALL_PACKAGES` | — |

Sem: SMS, contatos do sistema, acessibilidade, sobreposição de tela,
`QUERY_ALL_PACKAGES`, localização em segundo plano, armazenamento amplo.

### Texto sugerido se a revisão perguntar pelo listener de notificações
"O Terminal Launcher é um launcher (tela inicial) com interface de terminal.
O acesso a notificações é função central: permite exibir as notificações do
usuário na interface alternativa do launcher e manter um histórico local,
somente no aparelho, sem transmissão a servidores. O acesso é opcional,
explicado em tela antes da solicitação e revogável nos ajustes do Android."

## Edição completa (fora da Play)

Acrescenta `SEND_SMS`, `READ_SMS`, `RECEIVE_SMS` para os comandos `sms`,
`inbox` e `reply`. **Não envie esta edição para a Play**: a política de SMS
restringe essas permissões ao app padrão de SMS/telefone/assistente e a
exceções específicas nas quais um launcher não se enquadra.
