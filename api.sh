#!/bin/bash
MC=$(find ~/.gradle .gradle -name 'minecraft*merged*.jar' -size +5M | grep -v sources | head -1)
FA=$(find ~/.gradle .gradle -name 'fabric-*.jar' | grep -v sources | tr '\n' ':')
unzip -l "$MC" | awk '{print $4}' | sed 's/\.class//;s#/#.#g' > /tmp/mc.txt
while read -r c; do
  f=$(grep -E "(^|\.)${c//$/\\$}$" /tmp/mc.txt | grep -v 'com.mojang.blaze3d.*Debug' | head -2)
  for x in $f; do echo "@@ $x"; javap -private -cp "$MC" "$x" | grep -v 'Compiled from' | sed 's/java\.lang\.//g;s/java\.util\.//g;s/net\.minecraft\./~/g;s/public //;s/^  *//' ; done
done < classes.txt
echo "@@FABRIC"
for j in ${FA//:/ }; do unzip -l "$j" 2>/dev/null | awk -v j="$j" '{print $4, j}' | grep -E 'api/.*(ClientPreAttack|HudElement|LevelRender|WorldRender|PayloadType|ClientPlayNetworking|ServerPlayNetworking|KeyMapping|KeyBinding|ClientTickEvents|ParticleProvider|ParticleFactory|ModelLoading|FabricGameRule|GameRuleBuilder|FakePlayer).*class '; done | sort -u > /tmp/f.txt; cut -d' ' -f1 /tmp/f.txt
while read -r c j; do x=$(echo "${c%.class}" | tr / .); case "$x" in *impl*|*mixin*) continue;; esac; echo "@@ $x"; javap -cp "$j:$MC" "$x" | grep -v 'Compiled from' | sed 's/java\.lang\.//g;s/java\.util\.//g;s/net\.minecraft\./~/g;s/public //;s/^  *//'; done < /tmp/f.txt
echo "@@BYTECODE"
for m in "$MC2:renderPlayerArm"; do :; done
CL=$(find ~/.gradle .gradle -name 'minecraft*client*.jar' -size +5M | head -1); echo "client jar $CL merged $MC"
