#!/usr/bin/env bash
# Dumps the real signatures of every Minecraft/LWJGL class the mods import, so
# API renames in new Minecraft versions can be fixed in one pass.
set -u
out=api-dump; mkdir -p "$out"
gradle -q :performance:dependencies --configuration compileClasspath "$@" > "$out/classpath-tree.txt" 2>&1 || true
CP=$(find ~/.gradle/caches -path '*fabric-loom*' -name 'minecraft-*.jar' 2>/dev/null | grep -v sources | tr '\n' ':')
CP="$CP$(find ~/.gradle/caches/modules-2 -name 'lwjgl-glfw-*.jar' -o -name 'lwjgl-3*.jar' 2>/dev/null | grep -v natives | tr '\n' ':')"
echo "$CP" | tr ':' '\n' > "$out/jars.txt"
for j in $(echo "$CP" | tr ':' ' '); do unzip -Z1 "$j" 2>/dev/null; done | grep '\.class$' | sed 's/\.class$//; s#/#.#g' | sort -u > "$out/all-classes.txt"
grep -rhoE '^import (net\.minecraft|com\.mojang|org\.lwjgl)[A-Za-z0-9_.]+' client/src performance/src | sed 's/^import //' | sort -u > "$out/imports.txt"
: > "$out/signatures.txt"
while read -r c; do
  if grep -qx "$c" "$out/all-classes.txt"; then
    javap -cp "$CP" -p "$c" >> "$out/signatures.txt" 2>&1
  else
    simple=${c##*.}
    echo "### MISSING $c  -> candidates: $(grep -E "\.${simple}\$|\.${simple}[A-Z]?[a-z]*\$" "$out/all-classes.txt" | head -5 | tr '\n' ' ')" >> "$out/signatures.txt"
  fi
done < "$out/imports.txt"
# extra classes the code relies on indirectly
for c in net.minecraft.world.entity.EntityTypes net.minecraft.client.gui.screens.multiplayer.ServerSelectionList; do
  grep -qx "$c" "$out/all-classes.txt" && javap -cp "$CP" -p "$c" >> "$out/signatures.txt" 2>&1
done
grep -c . "$out/all-classes.txt"; grep '### MISSING' "$out/signatures.txt" || true
