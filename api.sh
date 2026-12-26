#!/bin/bash
MC=$(find ~/.gradle .gradle -name 'minecraft*merged*.jar' -size +5M | grep -v sources | head -1)
FA=$(find ~/.gradle .gradle -name 'fabric-*.jar' | grep -v sources | tr '\n' ':')
unzip -l "$MC" | awk '{print $4}' | sed 's/\.class//;s#/#.#g' > /tmp/mc.txt
while read -r c; do
  f=$(grep -E "(^|\.)${c//$/\\$}$" /tmp/mc.txt | grep -v 'com.mojang.blaze3d.*Debug' | head -2)
  for x in $f; do echo "@@ $x"; javap -protected -cp "$MC" "$x" | grep -v 'Compiled from' | sed 's/java\.lang\.//g;s/java\.util\.//g;s/net\.minecraft\./~/g;s/public //;s/^  *//' ; done
done < classes.txt
echo "@@FABRIC"
for j in ${FA//:/ }; do unzip -l "$j" 2>/dev/null | awk '{print $4}' | grep -E 'api/.*(CreativeModeTab|ItemGroup|ServerTick|ServerLifecycle|CommandRegistration|gametest|PlayerEvents|PlayerBlockBreak|ServerPlayConnection|EntityAttribute|DefaultAttribute|EntityRenderer).*class$'; done | sort -u
