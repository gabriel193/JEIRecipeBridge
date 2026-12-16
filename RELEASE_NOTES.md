JEI Recipe Bridge para **Paper 26.3**, fork de [Mrbysco/JEIRecipeBridge](https://github.com/Mrbysco/JEIRecipeBridge).

### Novo nesta versão
- `hidden-recipes` no `config.yml`: lista de receitas que não são enviadas ao JEI (Fabric e NeoForge). Aceita `namespace:caminho` (exato) ou `namespace:prefixo*`. Só muda o que vai para o cliente: o RecipeManager do servidor continua igual.
- Padrão: `backpacksplus:upgrade_used_*`. Esconde as melhorias do BackPacks+ que aceitam mochila já usada e apareciam no JEI como "ouro/diamante + cabeça de jogador". O padrão vale mesmo com um `config.yml` antigo sem a chave.
- No console, ao ligar: `Hiding N recipe pattern(s) from JEI: [...]`.

### Testado (Paper 26.3 build 277 + BackPacks+ 2.1.0, Fabric API 0.169.4+26.3, JEI 31.25.0.136)
- Sync com o filtro: 146.911 bytes (antes 148.920), com os mesmos 22 serializadores.
- U na mochila: só uma receita por melhoria (Advanced com ouro, Mega com diamante), sem a variante duplicada.
- No jogo, melhorar uma Basic com 10 terras dentro gera uma Advanced com as 10 terras (a receita `upgrade_used_` continua no servidor).
- Cliente vanilla entra sem pacote e sem erro; nenhuma exceção do plugin.

Observação: o protocolo vanilla só manda o tipo do item dos ingredientes, então o meio das melhorias aparece no JEI como "Cabeça de Jogador" mesmo na receita com a mochila exata.

Mudanças anteriores (3.0.0-minedokers.1): correção da sincronização Fabric no Paper (anúncio do canal na configuração e envio antes do `ClientboundUpdateRecipesPacket`), mensagem de join configurável e desligada.
