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
# whole packages the client UI and input code touch (signatures only, no code)
grep -E '^(net\.minecraft\.client\.gui(\.components|\.screens|\.screens\.multiplayer|\.components\.events)?\.[A-Z][A-Za-z0-9$]*|com\.mojang\.blaze3d\.platform\.[A-Z][A-Za-z0-9$]*|net\.minecraft\.client\.input\.[A-Z][A-Za-z0-9$]*|net\.minecraft\.client\.(KeyMapping|MouseHandler|KeyboardHandler|ToggleKeyMapping|Screenshot|DeltaTracker|Camera)|net\.minecraft\.util\.Util(\$OS)?|net\.minecraft\.client\.CameraType|net\.minecraft\.client\.multiplayer\.ServerData\$[A-Za-z]+|net\.minecraft\.client\.multiplayer\.(ClientPacketListener|PlayerInfo)|net\.minecraft\.world\.entity\.player\.Inventory|net\.minecraft\.network\.protocol\.status\.ServerStatus\$Players|net\.minecraft\.core\.Holder|net\.minecraft\.client\.renderer\.texture\.[A-Za-z]+|net\.minecraft\.world\.effect\.MobEffect|net\.minecraft\.world\.entity\.EntityTypes|net\.minecraft\.client\.renderer\.(RenderPipelines|LevelRenderer)|net\.minecraft\.client\.gui\.render\.[A-Za-z0-9.$]+)$' "$out/all-classes.txt" | grep -vE '\$[0-9]+$' > "$out/wide.txt"
: > "$out/wide-signatures.txt"
xargs -a "$out/wide.txt" -n 40 javap -cp "$CP" -p >> "$out/wide-signatures.txt" 2>&1
grep -c . "$out/all-classes.txt"; grep '### MISSING' "$out/signatures.txt" || true
