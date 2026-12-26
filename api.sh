#!/bin/bash
CO=$(find ~/.gradle .gradle -name 'minecraft-common*.jar' -size +3M | grep -v sources | head -1); CJ=$(find ~/.gradle .gradle -name 'minecraft-client*.jar' -size +3M | grep -v sources | head -1); MC="$CO:$CJ"; echo "jars $MC"
FA=$(find ~/.gradle .gradle -name 'fabric-*.jar' | grep -v sources | tr '\n' ':')
(unzip -l "$CO"; unzip -l "$CJ") | awk '{print $4}' | sed 's/\.class//;s#/#.#g' > /tmp/mc.txt
while read -r c; do
  f=$(grep -E "(^|\.)${c//$/\\$}$" /tmp/mc.txt | grep -v 'com.mojang.blaze3d.*Debug' | head -2)
  for x in $f; do echo "@@ $x"; javap -private -cp "$MC" "$x" | grep -v 'Compiled from' | sed 's/java\.lang\.//g;s/java\.util\.//g;s/net\.minecraft\./~/g;s/public //;s/^  *//' ; done
done < classes.txt
echo "@@FABRIC"
for j in ${FA//:/ }; do unzip -l "$j" 2>/dev/null | awk -v j="$j" '{print $4, j}' | grep -E 'api/.*(ClientPreAttack|HudElement|LevelRender|WorldRender|PayloadType|ClientPlayNetworking|ServerPlayNetworking|KeyMapping|KeyBinding|ClientTickEvents|ParticleProvider|ParticleFactory|ModelLoading|FabricGameRule|GameRuleBuilder|FakePlayer).*class '; done | sort -u > /tmp/f.txt; cut -d' ' -f1 /tmp/f.txt
while read -r c j; do x=$(echo "${c%.class}" | tr / .); case "$x" in *impl*|*mixin*) continue;; esac; echo "@@ $x"; javap -cp "$j:$MC" "$x" | grep -v 'Compiled from' | sed 's/java\.lang\.//g;s/java\.util\.//g;s/net\.minecraft\./~/g;s/public //;s/^  *//'; done < /tmp/f.txt
echo "@@STATES"; grep -iE "FirstPerson|InHand" /tmp/mc.txt
for c in $(grep -E "FirstPerson" /tmp/mc.txt); do echo "@@ $c"; javap -private -cp "$MC" "$c" | sed 's/net\.minecraft\./~/g;s/java\.lang\.//g'; done
echo "@@BYTECODE"
bc(){ javap -p -c -cp "$MC" "$1" | sed 's/net\/minecraft\//~/g;s/  *[0-9]*: /  /' | grep -vE "^ *(dup|pop|return|aload|fload|iload|astore|fstore)" | cut -c1-210; }
bc net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer | head -900
echo "@@FP"; bc net.minecraft.client.player.FirstPersonHandsAndItems | head -500
echo "@@CAM"; bc net.minecraft.client.Camera | awk '/calculateFov|tickFov|calculateHudFov/{p=1} p; /^$/{p=0}' | head -200
echo "@@MC"; bc net.minecraft.client.Minecraft | awk '/void handleKeybinds|void continueAttack/{p=1} p; /^$/{p=0}' | head -300
echo "@@GR"; bc net.minecraft.client.renderer.GameRenderer | awk '/void renderItemInHand/{p=1} p; /^$/{p=0}' | head -120
echo "@@POSE"; bc net.minecraft.client.renderer.entity.player.AvatarRenderer | awk '/ getArmPose/{p=1} p; /^$/{p=0}' | head -120
