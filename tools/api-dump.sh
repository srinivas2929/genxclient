#!/usr/bin/env bash
# Dumps API *signatures* (no code) of Minecraft and the mod-loader libraries so the
# mods can be type-checked offline, plus a call list (which methods each method calls,
# no logic) for the classes in tools/calls.txt, used to pick mixin injection points.
set -u
out=api-dump; mkdir -p "$out/sigs"
gradle -q :performance:dependencies --configuration compileClasspath "$@" > "$out/classpath-tree.txt" 2>&1 || true

MC=$(find ~/.gradle/caches -name 'minecraft-merged-deobf-*.jar' 2>/dev/null | grep -v sources | head -1)
LIBS=$(find ~/.gradle/caches/modules-2 -name '*.jar' 2>/dev/null | grep -v -- '-sources' | grep -E '/(fabric-loader|sponge-mixin|mixinextras-fabric|brigadier|authlib|datafixerupper|logging|blocklist|jtracy|patchy|text2speech)-[0-9]' | sort -u)
echo "$MC" > "$out/jars.txt"; echo "$LIBS" >> "$out/jars.txt"
CP=$(echo "$MC $LIBS" | tr ' \n' '::')

dump_jar() {   # $1 jar  $2 output name
  unzip -Z1 "$1" 2>/dev/null | grep '\.class$' | grep -v 'module-info\|package-info' | sed 's/\.class$//; s#/#.#g' | sort -u > "$out/sigs/$2.classes"
  xargs -a "$out/sigs/$2.classes" -n 300 javap -cp "$CP" -p -constants 2>/dev/null | gzip -9 > "$out/sigs/$2.txt.gz"
}
dump_jar "$MC" minecraft
for j in $LIBS; do n=$(basename "$j" .jar); dump_jar "$j" "$n"; done
cat "$out"/sigs/*.classes > "$out/all-classes.txt"

# call lists for injection-point lookups
: > "$out/calls.txt"
if [ -f tools/calls.txt ]; then
  grep -v '^\s*#' tools/calls.txt | grep . | while read -r c; do
    echo "######## $c" >> "$out/calls.txt"
    javap -cp "$CP" -c -p "$c" 2>&1 | awk '
      /^  [a-zA-Z].*\(.*\).*;$/ || /^  [a-zA-Z].*\(.*\) throws .*;$/ { print; next }
      /invoke|getfield|putfield|getstatic|putstatic|instanceof|checkcast| new / { sub(/^ +/, "    "); print }' >> "$out/calls.txt"
  done
fi
ls -la "$out" "$out/sigs"; wc -l "$out/all-classes.txt"
