TSS_LOADER=fabric
TSS_FILES="1.3.3:9098051 1.3.4:9104576 1.4.0:9129722 1.4.1:9132133 1.4.2:9143863 1.4.3:9170986 1.4.4:9231726 1.5.0:9377519 1.5.1:9400005 1.5.2:9438887 1.6.0:9676941 1.6.1:9857953"
# RimuLib (The Shooting Star 1.5.0+ needs it): its CurseForge file id
RIMULIB_FILE=9857943
TSS_OBF="1.4.0 1.4.1 1.4.2 1.4.3 1.4.4 1.5.0 1.5.1 1.5.2 1.6.0 1.6.1"
GRADLE_JAVA="$JAVA_HOME_25_X64"
BUILD_ARGS=""
source .github/ci/client-test.sh
# Builds against the newest Fabric API for Minecraft 1.21.1 (gradle.properties names one; this run uses the newest).
ci_prepare() {
  local meta newest
  meta=$(curl -fsSL --retry 4 --retry-delay 5 https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml) || { fail "fabric api versions"; return; }
  newest=$(printf '%s\n' "$meta" | grep -oE '<version>[^<]+\+1\.21\.1</version>' | sed -E 's#</?version>##g' | sort -V | tail -1)
  if [ -n "$newest" ]; then
    sed -i "s/^fabric_api_version=.*/fabric_api_version=$newest/" gradle.properties
    ok "fabric api $newest"
  else
    fail "no fabric api for 1.21.1 in the maven metadata"
  fi
}
ci_tests() {
  client_test halley prodClientTest -Dss05.clienttest.skill=halley -Dss05.clienttest.shots=0,100,250,300,330,345,400,500 -Dss05.clienttest.view=wide
  client_test moon prodClientTest -Dss05.clienttest.skill=moon -Dss05.clienttest.shots=20,70,140,215,290,320,340,370,430,480 -Dss05.clienttest.view=aerial -Dss05.clienttest.film=true -Dss05.clienttest.hud=true -Dss05.clienttest.final=aerial,rim,cheese,menu -Dss05.clienttest.time=6000
  client_test tuned prodClientTest -Dss05.clienttest.skill=moon -Dss05.clienttest.shots=150,324,342,380 -Dss05.clienttest.view=aerial -Dss05.clienttest.final=rim,skills -Dss05.clienttest.time=6000 -Dss05.clienttest.power=0.4 -Dss05.clienttest.speed=3 -Dss05.clienttest.damage=20
  # SA-04 Proxima's whole film on real land, a frame every half second of film time (film_<seconds>.png)
  # Aim at the surface at the mark. On random hills the caster's Y can put the mark underground or in the sky.
  local surface="execute positioned 150 0 0 positioned over motion_blocking_no_leaves run"
  client_test proxima prodClientTest -Dss05.clienttest.skill=other -Dss05.clienttest.world=normal -Dss05.clienttest.time=6000 -Dss05.clienttest.shots=0,900 -Dss05.clienttest.film=true -Dss05.clienttest.hud=true -Dss05.clienttest.filmlog=true "-Dss05.clienttest.command=$surface ssa strike proxima at ~ ~ ~"
  # SA-00 Stellar Convergence film (every default weapon), frames by film time: its panels must show the frozen shots
  client_test convergence prodClientTest -Dss05.clienttest.skill=other -Dss05.clienttest.world=normal -Dss05.clienttest.time=6000 -Dss05.clienttest.shots=0,900 -Dss05.clienttest.film=true -Dss05.clienttest.hud=true -Dss05.clienttest.filmlog=true "-Dss05.clienttest.command=$surface ssa strike stellar_convergence at ~ ~ ~"
  # SA-03A Roche's whole film (2.0.1) on deep flat land: space, the break-up, the rain, the crater
  client_test roche prodClientTest -Dss05.clienttest.skill=other -Dss05.clienttest.world=deep -Dss05.clienttest.time=6000 -Dss05.clienttest.shots=0,1200 -Dss05.clienttest.film=true -Dss05.clienttest.hud=true -Dss05.clienttest.filmlog=true "-Dss05.clienttest.command=ssa strike roche at 150 ~ 0"
}
