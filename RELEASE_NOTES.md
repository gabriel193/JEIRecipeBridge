JEI Recipe Bridge para **Paper 26.3**, fork de [Mrbysco/JEIRecipeBridge](https://github.com/Mrbysco/JEIRecipeBridge) com o [PR #4](https://github.com/Mrbysco/JEIRecipeBridge/pull/4) de xiaoyueyoqwq e mais duas correções para clientes Fabric.

### Mudanças em relação à 3.0.0 do Modrinth
- Fabric: manda só os serializadores que o cliente aceita (`fabric:recipe_sync/supported_serializers`, PR #4).
- Fabric: anuncia `fabric:recipe_sync/supported_serializers` via `minecraft:register` na fase de configuração. O Paper só anuncia canais na fase PLAY, então sem isso o cliente nunca manda a lista.
- Fabric: `fabric:recipe_sync` sai logo antes do `ClientboundUpdateRecipesPacket`, e não no `PlayerJoinEvent`. O JEI liga ao receber esse pacote e não reinicia quando as receitas chegam depois. Também reenviado no `/minecraft:reload`.
- Mensagem de join desligada por padrão; texto configurável em `config.yml` (MiniMessage, em português).
- NeoForge: comportamento igual à 3.0.0 (não testado com cliente NeoForge).

### Testado
Paper 26.3 build 277 + BackPacks+ 2.1.0; cliente Fabric Loader 0.20.1, Fabric API 0.169.4+26.3, JEI 31.25.0.136.
- O cliente não mostra mais `This Paper server does not provide recipes to JEI` nem `Loaded ... vanilla recipes from the client recipe registry`.
- U no Couro mostra a receita do EndPack ("Receita por: Backpacksplus"), saída com cabeça de jogador e componentes.
- Sair e entrar de novo funciona; `/minecraft:reload` reenvia e o JEI recarrega.
- Cliente vanilla entra sem receber pacote e sem erro. Nenhuma exceção do plugin no console.

No console aparece uma linha por envio: `[JEIRecipeBridge] Sent Fabric recipe sync (N bytes, M serializers accepted) to ...`.
