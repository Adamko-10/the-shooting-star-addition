TSS_LOADER=forge
TSS_FILES="1.3.3:9098070 1.3.4:9104570 1.4.0:9127469 1.4.1:9132153 1.4.2:9143858 1.4.3:9171001 1.4.4:9231721 1.5.0:9377538 1.5.1:9400022 1.5.2:9438881 1.6.0:9676949 1.6.1:9857903 1.7.0:10625351"
# RimuLib (The Shooting Star 1.5.0+ needs it): its CurseForge file id
RIMULIB_FILE=10648160
TSS_OBF="1.4.0 1.4.1 1.4.2 1.4.3 1.4.4 1.5.0 1.5.1 1.5.2 1.6.0 1.6.1 1.7.0"
GRADLE_JAVA="$JAVA_HOME_21_X64"
BUILD_ARGS=""
source .github/ci/client-test.sh
# RimuLib 1.4.x packs its inner classes away: compiled against the last readable one
ci_prepare() {
  mkdir -p libs/compile
  if curl -fsSL --retry 4 --retry-delay 5 -o libs/compile/rimulib-1.3.1-forge.jar \
      https://www.cursemaven.com/curse/maven/rimulib-1753907/9857965/rimulib-1753907-9857965.jar; then ok "RimuLib 1.3.1"; else fail "download of RimuLib 1.3.1"; fi
}
source .github/ci/servertest.sh
ci_tests() {
  # No game run here (this branch has no production-style run): the harness as a real client loads it, to be played on a PC with the release jar
  # (put both, The Shooting Star and RimuLib into a normal Forge install, start it with the -Dss05.clienttest.* properties).
  if GR "$SECRET/harness.log" prodClientTestJars -PtssTest=1.7.0; then ok "harness jar"; cp build/prodtest/*clienttest*.jar "$OUT/jars/"; else fail "harness jar"
    grep -A3 -iE 'error:|What went wrong' "$SECRET/harness.log" | grep -v 'cyou/rimuru' | head -30 || true; fi
}
