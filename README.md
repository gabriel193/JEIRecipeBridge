[![](http://cf.way2muchnoise.eu/versions/1427559.svg)](https://www.curseforge.com/minecraft/bukkit-plugins/jei-recipe-bridge)

# JEI Recipe Bridge #

> **Fork** de [Mrbysco/JEIRecipeBridge](https://github.com/Mrbysco/JEIRecipeBridge) para Paper **26.3**,
> com a correção da sincronização do Fabric do
> [PR #4](https://github.com/Mrbysco/JEIRecipeBridge/pull/4) de
> [xiaoyueyoqwq](https://github.com/xiaoyueyoqwq). Todo o crédito do plugin é dos autores originais.
>
> Diferenças em relação à 3.0.0 do Modrinth:
> - Fabric: o servidor lê `fabric:recipe_sync/supported_serializers` na fase de configuração e
>   manda em `fabric:recipe_sync` só os serializadores que o cliente aceita (PR #4).
> - Fabric: o Paper só anuncia canais de plugin (`minecraft:register`) na fase PLAY, então o
>   cliente nunca mandava `supported_serializers`. O plugin agora anuncia esse canal na
>   configuração.
> - Fabric: o JEI só usa receitas que chegam antes do `ClientboundUpdateRecipesPacket` (não
>   reinicia depois). O `fabric:recipe_sync` agora sai logo antes desse pacote (handler Netty),
>   e não no `PlayerJoinEvent`; isso cobre também o `/minecraft:reload`.
> - NeoForge: sem mudança de comportamento (`neoforge:recipe_content` no join).
> - `hidden-recipes` no `config.yml`: receitas que não vão para o JEI (Fabric e NeoForge), por
>   chave exata ou prefixo com `*`. Padrão: `backpacksplus:upgrade_used_*`. O servidor não muda.
> - Mensagem de join desligada por padrão; configurável em `config.yml` (MiniMessage).
> - Versões `3.0.0-minedokers.N`, jars nos [Releases](https://github.com/gabriel193/JEIRecipeBridge/releases).

## About ##
This plugin sends server recipes to connecting clients in a format expected by Fabric / NeoForge clients, allowing JEI to display them.

Since Minecraft 1.21.2+, recipes are stored on the server only, which prevents JEI from showing recipes when playing on vanilla-based servers.

## License ##
* JEI Recipe Bridge licensed under the MIT license
  - (c) 2026 Mrbysco
  - [![License](https://img.shields.io/badge/License-MIT-red.svg?style=flat)](http://opensource.org/licenses/MIT)

## Downloads ##
Downloads will be available on [Curseforge](https://www.curseforge.com/minecraft/bukkit-plugins/jei-recipe-bridge)