#!/bin/bash
MC=$(find ~/.gradle .gradle -name 'minecraft*merged*.jar' -size +5M | grep -v sources | head -1)
unzip -l "$MC" | awk '{print $4}' | sed 's/\.class//;s#/#.#g' > /tmp/mc.txt
fmt() { grep -v 'Compiled from' | sed 's/java\.lang\.//g;s/java\.util\.//g;s/net\.minecraft\./~/g;s/public //;s/^  *//'; }
while read -r c; do
  x=$(grep -xF "net.minecraft.$c" /tmp/mc.txt)
  if [ -z "$x" ]; then echo "@@ MISSING $c :: $(grep -F ".${c##*.}" /tmp/mc.txt | grep -E "\.${c##*.}$" | head -3 | tr '\n' ' ')"; continue; fi
  echo "@@ $x"; javap -protected -cp "$MC" "$x" | fmt
done < classes.txt
echo "@@FABRIC"
for j in $(find ~/.gradle .gradle -name 'fabric-*.jar' | grep -v sources); do for c in $(unzip -l "$j" 2>/dev/null | awk '{print $4}' | grep -E 'api/(creativetab/v1/(CreativeModeTabEvents|FabricCreativeModeTab)|client/gametest/v1/(FabricClient|TestInput|context/|world/TestWorldB|screenshot/TestScreenshotO)|event/lifecycle/v1/Server(Tick|Life)|entity/event/v1/ServerPlayerEv|event/player/(PlayerBlockBreak|UseBlock)|object/builder/v1/entity/FabricDefaultA|client/rendering/v1/EntityRendererR|gametest/v1/).*class$' | grep -v 'package-info\|impl' | sort -u); do echo "@@F $c"; javap -protected -cp "$j:$MC" "$(echo ${c%.class} | tr / .)" 2>/dev/null | fmt; done; done | awk '/^@@F/{s=!seen[$0]++} s'
echo "@@DATA"
unzip -p "$MC" data/minecraft/advancement/story/mine_diamond.json; unzip -p "$MC" data/minecraft/recipe/lantern.json; unzip -p "$MC" data/minecraft/loot_table/blocks/amethyst_cluster.json | head -90; unzip -l "$MC" | grep -E 'data/minecraft/tags/item/(sword|repair|enchant)' | head -20; unzip -p "$MC" assets/minecraft/items/lantern.json; unzip -p "$MC" data/minecraft/tags/item/swords.json
