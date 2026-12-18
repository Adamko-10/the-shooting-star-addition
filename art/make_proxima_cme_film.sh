#!/usr/bin/env bash
# SA-04B Proxima CME's film soundtracks (2026-12-18, Fable, sounds, part D1; Adam: "it needs a complete overhaul of the sfx ... use that
# audio library that was used for proxima A solar flare"). A copy of art/make_proxima_film.sh (SA-04A's): its helpers, its mix and its cut()
# as they are, only its layers, its length and a clock switch are new. One continuous stereo track for the caster's whole film, time 0 =
# the cast, laid out on src/main/java/dev/ss05/halley/ProximaCmeClock.java (ticks / 20 = seconds):
#   CLOCK=short  proxima_cme_film.ogg      (59.5 s, ProximaCmeClock.SHORT, FILM_END 1180)
#   CLOCK=long   proxima_cme_film_ext.ogg  (102.5 s, ProximaCmeClock.LONG, FILM_END 2040, "Extended cutscenes")
#   CLOCK=both   (the default) both, one after the other.
# What is on screen at every tick: RETURN/parts/C3-cme/round3/INTEGRATE-notes.md, changed by round4/CONTRACT.md (the projectile is a
# boiling ball of the star's plasma with a tail, caught and held by the gate, let go onto the land; the explosion a clean white blast with a
# thin shock wall and auroras, no smoke). So: no laser zaps for the shot but a heavy roaring fireball (fire whooshes pitched down, jet roar,
# a low drone); the gate catching it with a deep metal clang and a strained hum rising; the gate's shock wave a deep whump with the highs
# cut; the fall a growing roar with the doppler of something huge coming; the hush; SA-04A's impact (its section 12); then a clean, glassy,
# electric aftermath (thin shimmering tones, static), no burning forest. Every jolt and every snap of the windup has its hit on its tick
# (the clock's two arrays), every title card its hit (compat/tss/client/CmeTitle). Where SA-04A has the same moment its layers are
# reused, shifted to our seconds (the "= A §n" notes: the section of make_proxima_film.sh).
# The world sounds (mono, for everyone near and for no-film play; part D2 wires them) are cut from the short mix as SA-04A's are:
# proxima_cme_gate, _shock, _fall (and _fall_ext from the long mix), _impact, _wave, _after, _flash, _inhale; _windup_far (and
# _windup_far_ext) from a second mix of the windup's jolts and snaps alone, lowpassed: the land hears them far off, without the film's
# warp and title hits around them.
# 2026-12-18 (Fable, round 5, S1; Adam on CME 7: "theres a lack of sfx during and after the implosion and the very end of cme sfx are too
# much just like make them quieter and maybe swap them and also they last waaaaaaayyyyy too long"): the climax now runs on into the
# implosion, which pulls inward (a reversed noise-box hit, an inward magic rush, a reversed sub drop) to a hard cut at the point, the point
# keeps its short silent beat with a faint tail, the CME card hits harder, the ride is fuller; the film's aftermath is short, low and soft
# (a low wind and a quiet dark tone instead of static, coil hum, arcs and the hurricane vents) and done by PASS + 4 s; the world's
# proxima_cme_after is cut from its own clean stem (STEM=afteronly, never in the film), looped seamlessly; a far cut of the implosion,
# bounce and shot for the land (proxima_cme_bounce_far, _ext from the long mix). Measured in round5/S1-notes.md.
#
# Usage: CLOCK=short|long|both bash art/make_proxima_cme_film.sh [out dir]   (default: the mod's sounds folder)
# Needs ffmpeg (with libvorbis) and awk. SONNISS=<the bundle's files folder> to point elsewhere. SOURCES=<file> also writes the layer table
# (art/sounds/sources.md's columns) there.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
CLOCK=${CLOCK:-both}
if [ "$CLOCK" = both ]; then
  CLOCK=short bash "$0" "$@"
  CLOCK=long bash "$0" "$@"
  exit 0
fi
LIB="${SONNISS:-$HERE/../../sound library/sonniss gdc 2026/files}"
OUT=${1:-"$HERE/../src/main/resources/assets/shooting_star_addition/sounds"}
mkdir -p "$OUT"
[ -d "$LIB" ] || { echo "no Sonniss bundle at $LIB (set SONNISS)" >&2; exit 1; }
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
SR=44100
# 2026-12-18 (Fable, sounds): SA-04A's limiter (0.89) let the Vorbis files' true peak reach -0.6 dBTP (its own film too); 0.84 still let
# the long film reach -0.8 and the long fall -0.6 (measured): 0.80 holds every file under -1
LIMIT=0.80
# 2026-12-18 (Fable, sounds, review): ffmpeg copies the first input's tags into the output, so our mixes carried a library file's
# comment, encoded_by and date; every .ogg is encoded without them (only the encoder's own tag is left)
NOTAGS="-map_metadata -1 -map_metadata:s:a -1"

ff() { ffmpeg -hide_banner -loglevel error -y "$@"; }
loudness() { ffmpeg -hide_banner -nostats -i "$1" -af ebur128 -f null - 2>&1 | awk '/^ *I:/{v=$2} END{print v}'; }
# rate <k>: tape-style pitch and speed by k (0.5 = an octave down and twice as long)
rate() { awk -v k="$1" -v r=$SR 'BEGIN{printf "asetrate=%d,aresample=%d", r * k + 0.5, r}'; }
# pan <-1..1>: placed left or right, keeping its loudness
pan() { awk -v p="$1" 'BEGIN{l = sqrt((1 - p) / 2) * 1.414; r = sqrt((1 + p) / 2) * 1.414; printf "pan=stereo|c0=%.3f*c0+%.3f*c1|c1=%.3f*c0+%.3f*c1", l / 2, l / 2, r / 2, r / 2}'; }
# up <seconds>: a swell, from nothing to full over the layer's length (a curve: slow, then fast)
up() { echo "volume='pow(min(t/$1,1),2.2)':eval=frame"; }
# rise <seconds>: a quarter at first, rising to full
rise() { echo "volume='0.25+0.75*pow(min(t/$1,1),1.5)':eval=frame"; }

declare -A LEVELS
level() {
  local key="$1|$2|$3" out i p
  if [ -z "${LEVELS[$key]:-}" ]; then
    out=$(ffmpeg -hide_banner -nostats -ss "$2" -t "$3" -i "$1" -af "aformat=channel_layouts=mono,ebur128=peak=sample" -f null - 2>&1)
    i=$(awk '/^ *I:/{v=$2} END{print v}' <<< "$out")
    p=$(awk '/^ *Peak:/{v=$2} END{print v}' <<< "$out")
    LEVELS[$key]=$(awk -v i="$i" -v p="$p" 'BEGIN{ if (i == "" || i + 0 <= -69) i = p - 12; if (i < -60) i = -60; printf "%.2f", i }')
  fi
  LEVEL=${LEVELS[$key]}
}

# L <source> <from s> <length s> <gain dB> <at s> [filters]: one layer. The cut is levelled to -20 LUFS, faded in and
# out by a few ms, then the filters, the gain, and it starts <at> seconds into the film.
# 2026-12-18 (Fable, sounds): a layer made while STEM=windup is also in the second mix the world's windup_far is cut from.
LAYERS=()
STEM=
L() { LAYERS+=("$1~$2~$3~$4~$5~${6:-}~$STEM"); }
# synth <name> <seconds> <expression of t>: a sound made here (aevalsrc), usable as a source by its path "$TMP/<name>.wav"
synth() { ff -f lavfi -i "aevalsrc='$3':s=$SR:d=$2" -c:a pcm_f32le "$TMP/$1.wav"; }

# ---- 2026-12-18 (Fable, sounds): our own helpers -------------------------------------------------------------------------------
# m <expression>: arithmetic (seconds), three decimals
m() { awk "BEGIN{printf \"%.3f\", $*}"; }
# bed <source> <from s> <usable end s> <gain dB> <start s> <end s> <rate> [filters]: a long bed from start to end in the film, laid in
# pieces of at most 9 s, each crossfaded 1 s into the next (fading in over 0.6 s at the start, out over 0.6 s at the end); the source is
# read on from <from>, back to <from> again when it would pass <usable end>
bed() {
  local src=$1 from=$2 stop=$3 gain=$4 a=$5 b=$6 k=$7 f=${8:-} n len st pos i
  n=$(awk -v a="$a" -v b="$b" 'BEGIN{n = int((b - a - 1) / 8 + 0.999); if (n < 1) n = 1; print n}')
  len=$(awk -v a="$a" -v b="$b" -v n="$n" 'BEGIN{printf "%.3f", (b - a + (n - 1)) / n}')
  pos=$from
  for ((i = 0; i < n; i++)); do
    st=$(m "$a + $i * ($len - 1)")
    if awk -v p="$pos" -v l="$len" -v k="$k" -v s="$stop" 'BEGIN{exit !(p + l * k > s)}'; then pos=$from; fi
    local fin=1 fout=1
    [ "$i" = 0 ] && fin=0.6
    [ "$i" = $((n - 1)) ] && fout=0.6
    L "$src" "$pos" "$(m "$len * $k")" "$gain" "$st" \
      "$(rate "$k"),afade=t=in:d=$fin,afade=t=out:st=$(m "$len - $fout"):d=$fout${f:+,$f}"
    pos=$(m "$pos + ($len - 1) * $k")
  done
}

# ---- The clock (ProximaCmeClock.SHORT / LONG, ticks / 20) ----------------------------------------------------------------------
if [ "$CLOCK" = short ]; then
  NAME=proxima_cme_film
  T=(52 79 120 144 -200 -200 -200 -200 50 132 364 412 495 522 530 550 572 1000000 1000000 1000000 620 660 724 776 796 840 920 932 1000000 984 1080 1180)
  JT=(132 146 160 204 232 256 278 296 312 326 338 348 356)
  ST=(412 432 448 460 469 475.6 480.4 484 486.8 489 490.8 492.2)
elif [ "$CLOCK" = long ]; then
  NAME=proxima_cme_film_ext
  T=(60 87 128 152 260 330 416 464 540 608 820 910 1020 1052 1060 1080 1104 1164 1176 1204 1240 1300 1380 1432 1450 1520 1648 1660 1710 1790 1920 2040)
  JT=(608 640 668 692 714 732 748 762 774 784 794 802 810)
  ST=(910 938 960 976 988 997 1003 1007.6 1011 1013.6 1015.6 1017.2)
else
  echo "CLOCK=short, long or both" >&2; exit 1
fi
# the numbers above are copied from ProximaCmeClock.java: say so if it has changed since
JAVA="$HERE/../src/main/java/dev/ss05/halley/ProximaCmeClock.java"
if [ -f "$JAVA" ]; then
  want=$(tr -d '\r' < "$JAVA" | awk -v c="$( [ "$CLOCK" = short ] && echo SHORT || echo LONG )" '
    $0 ~ "ProximaCmeClock " c " = new" {on = 1} on {s = s $0} on && /\);/ {print s; exit}' | tr -d ' ' | grep -o '[0-9.NEVRPAST,{}-]*' | tr -d '\n')
  have=$(echo "${T[*]}|${JT[*]}|${ST[*]}" | tr ' ' ',')
  case $want in
    *"$(echo "${JT[*]}" | tr ' ' ',')"*"$(echo "${ST[*]}" | tr ' ' ',')"*) ;;
    *) echo "WARNING: ProximaCmeClock's $CLOCK jolts or snaps are not the ones in this recipe ($have)" >&2 ;;
  esac
fi
s() { awk -v t="$1" 'BEGIN{printf "%.3f", t / 20}'; }
LEAVE=$(s ${T[0]}); ORBIT_VIEW=$(s ${T[1]}); TRANSIT=$(s ${T[2]}); STAR=$(s ${T[3]}); CLIMB=$(s ${T[4]}); INSIDE=$(s ${T[5]})
IRIS=$(s ${T[6]}); OUT_=$(s ${T[7]}); RINGS=$(s ${T[8]}); JOLT0=$(s ${T[9]}); HOLD=$(s ${T[10]}); SNAP=$(s ${T[11]})
IMPLOSION=$(s ${T[12]}); POINT=$(s ${T[13]}); BOUNCE=$(s ${T[14]}); FIRE=$(s ${T[15]}); RIDE=$(s ${T[16]}); RELAY_SHOT=$(s ${T[17]})
RELAY_HIT=$(s ${T[18]}); LEAVE_RELAY=$(s ${T[19]}); GATE=$(s ${T[20]}); CATCH=$(s ${T[21]}); SHOCK=$(s ${T[22]})
GATE_FIRES=$(s ${T[23]}); FLASH=$(s ${T[24]}); PILLAR=$(s ${T[25]}); HUSH=$(s ${T[26]}); IMPACT=$(s ${T[27]}); ORBIT=$(s ${T[28]})
WAVE_SHOT=$(s ${T[29]}); AFTER=$(s ${T[30]}); FILM_END=$(s ${T[31]})
JOLTS=(); for j in "${JT[@]}"; do JOLTS+=("$(s "$j")"); done
SNAPS=(); for j in "${ST[@]}"; do SNAPS+=("$(s "$j")"); done
LEN=$(m "$FILM_END + 0.5")
# SA-04A's travelling (its LEAVE 1.6 to the arrival at 6.2) is ours to the tick, later by D (1.0 s short, 1.4 s long)
D=$(m "$LEAVE - 1.6")
# the gate's four clanks as its plates lock (ProximaCmeFx: GATE + 7, 10, 13, 16 ticks); the shock wall passing under the camera
# (SA-04A's 3.5 s after its impact; ours 0.9 s into the wave's shot, which in the short film is the same second)
PASS=$(m "$WAVE_SHOT + 0.9")
# the fall from the gate to the ground (4.0 s short, 6.4 s long), the gate's hold (3.2 / 4.0 s)
FALL=$(m "$HUSH - $PILLAR")
HELD=$(m "$SHOCK - $CATCH")
long() { [ "$CLOCK" = long ]; }

# ---- The sources (paths in the bundle's files folder) -----------------------------------------------------------------
# SA-04A's (make_proxima_film.sh), the same names
BLASTOFF="344 Audio - Air Designed/AEROJet_Blast Off Clean_344 Audio_Air Designed.wav"
UFO="344 Audio - Air Designed/AEROJet_Unidentified Encounter_344 Audio_Air Designed.wav"
DROP_SLOW="344 Audio - Bass Drops & Downers Vol. 1/DSGNBass_Bass Drop & Downer Slow 10_344 Audio_Bass Drops & Downers.wav"
DROP_MED="344 Audio - Bass Drops & Downers Vol. 1/DSGNBass_Bass Drop & Downer Medium 04_344 Audio_Bass Drops & Downers.wav"
DROP_FAST="344 Audio - Bass Drops & Downers Vol. 1/DSGNBass_Bass Drop & Downer Fast 16_344 Audio_Bass Drops & Downers.wav"
JUMPDROP="344 Audio - Bass Drops & Downers Vol. 3/DSGNBass_Jump Start Drop 3_344 Audio_Bass Drops and Downers Vol 3.wav"
RATTLEDOWN="344 Audio - Bass Drops & Downers Vol. 3/DSGNBass_Rattling Downer 3_344 Audio_Bass Drops and Downers Vol 3.wav"
TONEDOWN="344 Audio - Bass Drops & Downers Vol. 3/DSGNBass_Tone Downer (Reverb)_344 Audio_Bass Drops and Downers Vol 3.wav"
WINDRUSH="344 Audio - Elemental Palette Designed Vol. 1/WINDDsgn_Wind, Rush, Whoosh, Long x5 01_344 Audio_Elemental Palette Designed Vol 1.wav"
METALPASS="344 Audio - Elemental Palette Designed Vol. 1/METLMisc_Metal, Slow Whoosh, Rattle, Pass By x4 01_344 Audio_Elemental Palette Designed Vol 1.wav"
STORM="344 Audio - Extreme Winds Vol. 1/WINDDsgn_EXT, Eye Of The Storm_344 Audio_Extreme Winds Vol 1.wav"
CAULDRON="344 Audio - Haunting Ambiences Vol. 5/FIRECrkl_Fire Crackling, Popping, Witch's Cauldron_344 Audio_Haunting Ambiences Vol 5.wav"
ASTRAL="Alexander Kopeikin - Emotion and Magic/magic, energy flow, astral travel-015.wav"
SPELLBOUND="Alexander Kopeikin - Emotion and Magic/magic, drone, tension, spellbound, evanescence-002.wav"
CUTSWEEP="Cinematic Sound Design - Colossal Impacts/Impact Cut Sweep.wav"
DEBRIS="Cinematic Sound Design - Colossal Impacts/Woosh Debris.wav"
INDUSTRIAL="Cinematic Sound Design - Sci-Fi Drones/Dark Industrial Ambience.wav"
SHIPROOM="Cinematic Sound Design - Sci-Fi Drones/Roomtone Space Ship Interior Muted.wav"
PINGDOWN="Cinematic Sound Design - System & UI Feedback Elements/Interface Sci-Fi Ping Down.wav"
READOUT="Cinematic Sound Design - User Interface/Readout Thin Long.wav"
CHORD="Cinematic Sound Design - Ultra Transitions & Impacts/Impact Hit Rapid Chord Reverb.wav"
SWEEPSLIDE="Cinematic Sound Design - Ultra Transitions & Impacts/Woosh Sweep Slide Infographics Basic.wav"
LATCH="Epic Stock Media - HD Lock And Mechanism Sound Design Kit/MECHLtch_Click Deep Mechanism Latch Button Nearfield Thunk 02_ESM_HDLM.wav"
ELECHIT="Epic Stock Media - Elemental Mutation Whooshes and Impacts/ELECMisc_Impact Electric Tonal Deep Movement Motion Hiss Glitch 01_ESM_EMWI.wav"
FIREWHOOSH="Epic Stock Media - Elemental Mutation Whooshes and Impacts/FIREWhsh_Whoosh Fire Deep Growl Monster Saturated Crisp 03_ESM_EMWI.wav"
GLASSWHOOSH="Epic Stock Media - Elemental Mutation Whooshes and Impacts/GLASMvmt_Whoosh Glass Crystal Fragments Sharp Shards Dry 05_ESM_EMWI.wav"
SWELL="Epic Stock Media - Halloween Game - Haunted House and Horror Audio Scare Kit/UIAlert_Alert Designed Transition Swell Creature Strange Alien Layered 01_ESM_HALG.wav"
THUNDER="Epic Stock Media - Public Spaces - Storms Lakes Parks and Rural Nature Exteriors/STORM_Texas Rain Thunder Initial Crash Boom Storm 01 Clap Lightning_ESM_CPS.wav"
FACTORY="Epic Stock Media - Strange Game Ambient Loops 3/AMBRoom_Factory Loop Heavy Machinery Tonal Roomtone Dark Wind Vent_ESM_SGA3.wav"
REACTOR="Epic Stock Media - Strange Game Ambient Loops 3/DSGNSynth_Scifi Loop Ship Reactor Synth Layer Layered Saw Buzz_ESM_SGA3.wav"
FIRELOOP="Epic Stock Media - Synthesized Nature Loops and Sounds/FIREBurn_Loop Elements Fire Crackling Crunchy Flame Burn 03_ESM_SNLS.wav"
SERVO="Epic Stock Media - Tower Defense Game/ROBTMvmt_Tower Deploy Hitech Robot Motor Dark Thump Servo Whine 04_ESM_TDG.wav"
BOOM_A="Federico Soler - Effective Trailer Booms Vol. 2/EffectiveTrailer_Booms_Vol2_011.wav"
BOOM_B="Federico Soler - Effective Trailer Booms Vol. 2/EffectiveTrailer_Booms_Vol2_075.wav"
BOOM_C="Federico Soler - Effective Trailer Booms Vol. 2/EffectiveTrailer_Booms_Vol2_214.wav"
ARC="InMotionAudio - Arc/ELECArc_ArcDesign15_InMotionAudio_Arc.wav"
ARCUP="InMotionAudio - Arc/ELECArc_ArcPowerUpDesign04_InMotionAudio_Arc.wav"
BUZZ="InMotionAudio - Arc/ELECBuzz_Buzz27_InMotionAudio_Arc.wav"
FIREWORKS="Ivo Vicic - Fireworks FX/13 Fireworks_powerful explosions_multiples in a row_near.wav"
BRAAM_A="Jake Fielding - Cinematic Horn Braams/DSGNBram____Cinematic Horn Braam, Epic, Cinematic, Dark, Instrument, Huge-32.wav"
BRAAM_B="Jake Fielding - Cinematic Horn Braams/DSGNBram____Cinematic Horn Braam, Epic, Cinematic, Dark, Instrument, Huge-67.wav"
RUMBLE="Jake Fielding - Interior Wind Rain and Storms/THUN_Interior Thunder Rumble_JF_INT Storm_01.wav"
AMRADIO="Sonic Bat - Vintage Radio/SBvr_AM EQ Sweeping 002.wav"
METALTHUD="The Noisery - Moaning Metal/DSGNImpt_Metal Hit Thud Thump Low Ring Geofon 1_The Noisery_Moaning Metal.wav"
METALBOW="The Noisery - Moaning Metal/DSGNTonl_Designed Metal Bowed Screech Tonal Reverb 7_The Noisery_Moaning Metal.wav"
METALSCRAPE="The Noisery - Moaning Metal/DSGNTonl_Metal Scrape Low Tonal LFE 4_The Noisery_Moaning Metal.wav"
GUSTS="The Noisery - City Rain/WINDTonl_Wind Strong Gusts Hurricane Vents Rattle 06_The Noisery_City Rain.wav"
GORE="Epic Stock Media - Halloween Game - Haunted House and Horror Audio Scare Kit/GORESplt_Gore Designed Transient Heavy Impact Smash 01_ESM_HALG.wav"
DEEPHIT="Epic Stock Media - Elemental Mutation Whooshes and Impacts/WATRImpt_Impact Water Deep Submerge Bubble Drown Ship Hit 05_ESM_EMWI.wav"
ICECRUSH="Alexander Kopeikin - 100 kHz Designed Ice/ice, block of ice crushed, heavy-015.wav"
WOOD="344 Audio - Haunting Ambiences Vol. 3/WOODImpt_Wooden Hit, Dark, Heavy Hit, Vampire's Prison_344 Audio_Haunting Ambiences Vol 3.wav"
# the CME's own (each measured with envelope.js before it was cut: where its hit is, noted)
# a heavy blade striking a metal body, a long resonant ring (124 Hz); the strike is at 0.16 s, so cut from 0.14: the gate's and relay's clang
CLANG="David Dumais Audio - Melee Weapons Sound Effects Pack 2/METLImpt_METAL SWING HIT Weapon Swing To Metallic Body Impact And Resonant Tail 01_DDUMAIS_MWP2.wav"
# a whip's crack (at 0.20 s, then 0.28, and the loudest from 0.48): cut from 0.465, its loudest only: a field line snapping
# (2026-12-18, measured in the render: cut from 0.19 the 0.48 crack came 0.4 s after every snap's tick)
WHIP="David Dumais Audio - Melee Weapons Sound Effects Pack 2/WEAPWhip_WHIP Snap Crack 05_DDUMAIS_MWP2.wav"
# an ice block snapping (first tick at 0.50 s, its loud crack 0.60-0.66, more after): cut from 0.61 for 0.3 s (2026-12-18: from 0.495
# at half speed its loud crack came 0.27 s late)
ICESNAP="Alexander Kopeikin - 100 kHz Designed Ice/ice, crack, ice block snapping-001.wav"
# an ice shatter with a whoosh (its break at 0.05 s): the shock wall's glassy edge
ICEBREAK="Epic Stock Media - Tower Defense Game/ICEBrk_Skill Freeze Whoosh Break Impact Layered Movement Shatter 03_ESM_TDG.wav"
# dry ice squealing on metal (958 Hz, steady): the field straining in the hold
SQUEAL="Epic Stock Media - HD Game Materials/ICEFric_Dry Ice High Metal Squeal Groan Bright Squeak Dissonant Short 13_ESM_HDGM.wav"
# a deep fridge hum (48 Hz and its harmonics, 266 s, steady): the strained hum, the fireball's drone
DRONE="Jake Fielding - Fridge Hums Vol.2/MACHAppl_Deep Fridge Hum, Buzz, Electric Tone, Deep_Jake Fielding_Fridge Hums Pt2.wav"
# a large metal box dragged (geofon, 81 Hz, grinding with knocks): the rings turning like bearings
BOXDRAG="344 Audio - Extreme Winds Vol. 1/METLFric_Large Metal Box, Drag, Geofon_344 Audio_Extreme Winds Vol 1.wav"
# a crane's motors and squeaks (140 Hz): the rings' machinery
CRANE="Victor Ermakov - Industrial Ambiences - Ship Repair Factory/MACHInd_Crane Onboard Ride Squeaks Motors_CW.wav"
# strong wind rattling metal (steady): the gate rattling under its load
RATTLE="The Noisery - City Rain/WINDInt_Wind Strong Metal Rattle_The Noisery_City Rain.wav"
# a freight truck passing (rising to 1.8 s, loudest 1.8-3.5 s, falling): high coming, low going: the mass coming down
FREIGHT="SoundBits - Pass-By - Trains, Trucks & Cars 2/VEHFrght_Freight Truck Pass By 22_SNDBTS_PB-TTC2.wav"
# a shimmer of small bells and metal taps (7.6-9.5 kHz, steady, 44 s): the auroras
SHIMMER="Epic Stock Media - Strange Game Ambient Loops 3/MAGShim_Shimmer Loop Small Bell Metal Taps_ESM_SGA3.wav"
# a bright tonal spell swell (5.2 s, decaying from 1.8 s): the auroras' tones, pitched down
SPELL="Epic Stock Media - Fantasy Game 2 - Sound Kit for Enchanted Realms/MAGAngl_Magic Light Spell Enchantment Potion Effect Tonal Bright 03_ESM_FG2.wav"
# radio static, a powered-on ham set (steady, 1.5 kHz): the air's static after the blast
STATIC="Epic Stock Media - Fake Advertisements and Radio Sound Effects Audio Construction Kit/COMStatic_Radio Ham Loop Static Hum Active Powered On Garbled Noise 01_ESM_FA.wav"
# a lightbulb's hum through a coil pickup (6 kHz, crackling, steady): electric air
COIL="344 Audio - East Coast America Vol. 1/AMBSubn_Electricity Hum, Lightbulb,  Coil Pickup 01_344 Audio_East Coast America.wav"
# (2026-12-18, round 5: STATIC and COIL are no longer laid anywhere: Adam found the end "too much"; kept named for the history)
# 2026-12-18 (Fable, round 5, S1; MAP-B B4): the implosion's own, envelopes measured in place by the round 5 reader (nothing copied)
# a noise-box hit (its hit at 0.0, decaying 13 s): its first CAVE seconds reversed = a swell growing into a hit, the collapse
NOISEBOX="InMotionAudio - Sinister Textures 4/DSGNErie_NoiseBoxHit_36_InMotionAudio_SinisterTextures4.wav"
# an evil presence's onslaught (builds to its peak at about 11.6 s): the stretch up to its peak, forward, an inward rush
ONSLAUGHT="Alexander Kopeikin - Emotion and Magic/magic, action gesture, evil presence, onslaught-004.wav"
# a bass drop (2.6 s), reversed and lowpassed: a sub rising into the point
SUBDROP="344 Audio - Bass Drops & Downers Vol. 2/DSGNBass_Bass Drop & Downer Medium 15_344 Audio_Bass Drops & Downers Vol 2.wav"
# a swept, wobbling creature shadow (1.5 s, its peak at 0.5 s), slowed and dulled: the field shrinking into the point, the beat's faint tail
WOBBLE="Epic Stock Media - Anime Game/DSGNMisc_Misc Monster Tentacle Modulated Creature Shadow Abstract Swept Wobble Lfo 02_ESM_AG.wav"
# a bright crash shimmer (1 s), slowed: the CME card's sparkle
CRASHSHIM="Epic Stock Media - Anime Game/DSGNStngr_Power Up Bright Positive Successful Light Saturation Crash Shimmer 05_ESM_AG.wav"
# the end, softer: wind in a chimney (115 s; steady at -25..-32 LUFS short-term from 27 to 60 s, measured), lowpassed: a low soft wind
CHIMNEY="InMotionAudio - Chimney Wind/WINDInt_ChimneyWind05_InMotionAudio_ChimneyWind.wav"
# a dark spell ambience (180 s, 192 kHz; its energy 250 Hz-2 kHz, over 6 kHz -48 dB RMS, measured), slowed and lowpassed: a quiet dark tone
DARKTONE="344 Audio - Ghostly Presences Vol. 1/AMBDsgn_Evil Spell Ambience_344 Audio_Ghostly Presences.wav"

# synthesised (SA-04A's, the same expressions): the warp's rising roar, stretched to our zoom out (it is SA-04A's length, 1.3 s); the
# lens's scream at the end of its charge; the ringing after the flash
synth warp 1.3 "(0.4*sin(2*PI*80*(exp(1.69*t)-1)/1.69)+0.3*(random(0)-0.5))*(t/1.3)"
synth scream 1.0 "0.45*sin(2*PI*300*(exp(2.08*t)-1)/2.08)+0.25*sin(PI*300*(exp(2.08*t)-1)/2.08)+0.1*(random(0)-0.5)"
synth ring 2.6 "0.4*sin(2*PI*3150*t)*exp(-1.6*t)+0.2*sin(2*PI*4720*t)*exp(-2.4*t)"
# 2026-12-18 (Fable, round 5, S1): the CME's own synthesised strain (a 110 Hz whine rising two octaves) is gone: the gate's strained whine
# is now a real recording, the dry ice squealing on metal (SQUEAL) slowed far down and rising over the hold (section 14)
WARP="$TMP/warp.wav"
SCREAM="$TMP/scream.wav"
RING="$TMP/ring.wav"

# ---- 1. The press and the uplink (0 to LEAVE) = A §1, its hum held on to the leaving ----------------------------------------
L "$PINGDOWN" 0 0.8 -5 0.35 "highpass=f=300"
L "$READOUT" 0 1.5 -7 0.45 "highpass=f=500,afade=t=out:st=1.0:d=0.5"
L "$REACTOR" 5 "$(m "$LEAVE + 0.1")" -7 0.1 "lowpass=f=2400,afade=t=in:d=0.4,afade=t=out:st=$(m "$LEAVE - 0.6"):d=0.7"
L "$BUZZ" 1 "$(m "$LEAVE - 0.4")" -17 0.2 "highpass=f=1500,afade=t=in:d=0.2,afade=t=out:st=$(m "$LEAVE - 1.1"):d=0.5,$(pan -0.4)"

# ---- 2. The pull up through the clouds, the white punch, the cut to orbit (LEAVE to ORBIT_VIEW) = A §2, later by D ------------
L "$BLASTOFF" 4 1.38 2 "$(m "1.57 + $D")" "$(rise 1.38),highpass=f=40"
L "$STORM" 30 1.38 -1 "$(m "1.57 + $D")" "$(rise 1.38),highpass=f=250"
L "$WINDRUSH" 0 1.0 -6 "$(m "1.95 + $D")" "$(rate 0.85),$(up 1.0)"
L "$CUTSWEEP" 0 1.0 -5 "$(m "1.95 + $D")" "highpass=f=120"
L "$DEBRIS" 0.25 1.3 -4 "$(m "2.88 + $D")" "$(pan 0.2)"
L "$DROP_FAST" 0 2.0 -5 "$(m "2.9 + $D")"
L "$FIREWHOOSH" 0.4 1.0 -11 "$(m "2.85 + $D")" "$(rate 0.6),lowpass=f=1200"

# ---- 3. Earth from orbit (ORBIT_VIEW to TRANSIT), the zoom out into the warp's roar, the white whoom at the arrival (STAR) = A §3,
# later by D; its space bed lasts here to the flash (below) ------------------------------------------------------------------
L "$ASTRAL" 0 2.6 -4 "$(m "2.95 + $D")" "afade=t=in:d=0.3,afade=t=out:st=1.6:d=0.5"
L "$SPELLBOUND" 0 2.1 -8 "$(m "3.0 + $D")" "afade=t=in:d=0.8,$(up 2.1)"
L "$AMRADIO" 20 2.0 -19 "$(m "3.1 + $D")" "highpass=f=400,lowpass=f=3200,afade=t=in:d=0.4,afade=t=out:st=1.2:d=0.8,$(pan 0.5)"
L "$WINDRUSH" 0 1.0 0 "$(m "4.9 + $D")" "$(rate 0.6),$(rise 1.6)"
L "$BLASTOFF" 2 1.25 2 "$(m "5.0 + $D")" "$(rise 1.25),highpass=f=120"
L "$UFO" 25 1.3 -3 "$(m "5.0 + $D")" "$(rise 1.3)"
L "$WARP" 0 1.3 0 "$(m "4.95 + $D")" "$(rise 1.3),highpass=f=60"
L "$CUTSWEEP" 0 1.0 0 "$(m "5.2 + $D")" "highpass=f=100"
L "$BOOM_A" 0.2 3.0 -2 "$(m "$STAR - 0.05")" "afade=t=out:st=1.5:d=1.5"
L "$GLASSWHOOSH" 1.0 1.5 -9 "$(m "$STAR - 0.1")" "highpass=f=1200"

# ---- 4. Proxima Centauri (STAR): out of the warp, the star's boiling roar (its bed below), the title card at STAR + 0.3 = A §4 -----
L "$FIREWHOOSH" 0 2.4 -8 "$(m "$STAR + 0.1")" "$(rate 0.5),lowpass=f=2500"
L "$BOOM_C" 0.15 4.2 -1 "$(m "$STAR + 0.2")" "afade=t=out:st=2.4:d=1.8"
L "$BRAAM_B" 0 3.8 -6 "$(m "$STAR + 0.26")" "afade=t=out:st=2.2:d=1.6"
L "$METALSCRAPE" 0 2.4 -10 "$(m "$STAR + 1.0")" "$(pan -0.3)"
L "$METALBOW" 2 2.6 -15 "$(m "$STAR + 1.5")" "lowpass=f=3000,afade=t=in:d=0.4,afade=t=out:st=1.8:d=0.8,$(pan 0.4)"

# ---- The beds. Space (A §3's two: the ship's room tone and the dark industrial drone, as long as the space film), from ORBIT_VIEW to
# the flash; the star's roar (A §4's cauldron and storm, slowed) from STAR to the gate. Both thin out in the hold before the snaps, and
# go out at the implosion's point: almost nothing there for 0.4 s ------------------------------------------------------------
bed "$SHIPROOM" 2 70 -17 "$(m "$ORBIT_VIEW - 0.03")" "$(m "$HOLD + 0.4")" 1 "lowpass=f=1200"
bed "$SHIPROOM" 40 70 -20 "$HOLD" "$(m "$SNAP + 0.3")" 1 "lowpass=f=900"
bed "$SHIPROOM" 20 70 -17 "$(m "$SNAP - 0.1")" "$POINT" 1 "lowpass=f=1200"
bed "$SHIPROOM" 50 70 -17 "$(m "$BOUNCE + 0.3")" "$(m "$FLASH + 0.2")" 1 "lowpass=f=1200"
bed "$INDUSTRIAL" 4 30 -11 "$(m "$ORBIT_VIEW - 0.03")" "$(m "$HOLD + 0.4")" 0.8 "lowpass=f=700"
bed "$INDUSTRIAL" 12 30 -11 "$(m "$SNAP - 0.1")" "$POINT" 0.8 "lowpass=f=700"
bed "$INDUSTRIAL" 8 30 -11 "$(m "$BOUNCE + 0.3")" "$(m "$FLASH + 0.2")" 0.8 "lowpass=f=700"
if long; then
  # the long film skims the surface, climbs, goes inside the sphere (its roar muffled through the wall), out through the iris
  bed "$CAULDRON" 30 175 -11 "$STAR" "$(m "$INSIDE + 0.5")" 0.45 "lowpass=f=1500"
  bed "$STORM" 90 175 -12 "$STAR" "$(m "$INSIDE + 0.5")" 0.6 "lowpass=f=900"
  bed "$CAULDRON" 60 175 -13 "$INSIDE" "$(m "$OUT_ + 0.5")" 0.45 "lowpass=f=400"
  bed "$STORM" 110 175 -13 "$INSIDE" "$(m "$OUT_ + 0.5")" 0.6 "lowpass=f=400"
  bed "$CAULDRON" 80 175 -12 "$OUT_" "$(m "$HOLD + 0.4")" 0.45 "lowpass=f=1500"
  bed "$STORM" 130 175 -13 "$OUT_" "$(m "$HOLD + 0.4")" 0.6 "lowpass=f=900"
else
  bed "$CAULDRON" 30 175 -11 "$STAR" "$(m "$HOLD + 0.4")" 0.45 "lowpass=f=1500"
  bed "$STORM" 90 175 -12 "$STAR" "$(m "$HOLD + 0.4")" 0.6 "lowpass=f=900"
fi
bed "$CAULDRON" 100 175 -19 "$HOLD" "$(m "$SNAP + 0.3")" 0.45 "lowpass=f=300"
# 2026-12-18 (Fable, round 5, S1): the star's roar runs on into the implosion, to the point (was IMPLOSION + 0.5: it left a hole), its
# last piece fading over its last 0.6 s
bed "$CAULDRON" 120 175 -11 "$(m "$SNAP - 0.1")" "$POINT" 0.45 "lowpass=f=1500"
bed "$STORM" 150 175 -12 "$(m "$SNAP - 0.1")" "$POINT" 0.6 "lowpass=f=900"

# ---- 5. Long only: low over the surface under the arches (STAR + 2.4 to CLIMB), up off it (CLIMB), inside (INSIDE), the iris and the
# DYSON SPHERE card (IRIS + 0.35) = A §5, later by IRIS + 0.35 - 8.95; out (OUT); the rings swing round like two huge bearings (RINGS) --
if long; then
  L "$FIREWHOOSH" 0 2.4 -9 "$(m "$STAR + 2.7")" "$(rate 0.5),lowpass=f=2500,$(pan -0.6)"
  L "$FIREWHOOSH" 0 2.4 -10 "$(m "$STAR + 3.8")" "$(rate 0.45),lowpass=f=2000,$(pan 0.6)"
  L "$FIREWHOOSH" 0 2.4 -9 "$(m "$STAR + 4.8")" "$(rate 0.55),lowpass=f=2500,$(pan -0.2)"
  L "$WINDRUSH" 0 1.0 -6 "$(m "$CLIMB - 0.3")" "$(rate 0.6),$(up 1.6)"
  L "$METALSCRAPE" 0 2.4 -10 "$(m "$CLIMB + 1.5")" "$(pan -0.3)"
  L "$METALBOW" 2 2.6 -15 "$(m "$CLIMB + 2.2")" "lowpass=f=3000,afade=t=in:d=0.4,afade=t=out:st=1.8:d=0.8,$(pan 0.4)"
  L "$FACTORY" 10 "$(m "$IRIS - $INSIDE + 0.4")" -15 "$(m "$INSIDE - 0.2")" "afade=t=in:d=1.0,afade=t=out:st=$(m "$IRIS - $INSIDE - 0.6"):d=1.0"
  L "$SERVO" 0 0.9 -14 "$(m "$INSIDE + 1.0")" "$(rate 0.5),$(pan -0.5)"
  L "$METALBOW" 4 2.6 -17 "$(m "$INSIDE + 1.8")" "lowpass=f=2000,afade=t=in:d=0.4,afade=t=out:st=1.8:d=0.8,$(pan 0.3)"
  L "$SERVO" 0 0.9 -14 "$(m "$INSIDE + 2.6")" "$(rate 0.45),$(pan 0.5)"
  I5=$(m "$IRIS + 0.35 - 8.95")
  L "$METALPASS" 0 1.2 -8 "$(m "8.35 + $I5")"
  L "$BRAAM_A" 0 3.6 -6 "$(m "8.85 + $I5")" "afade=t=out:st=2.0:d=1.6"
  L "$BOOM_B" 0.15 3.2 -6 "$(m "8.8 + $I5")" "afade=t=out:st=1.6:d=1.6"
  L "$FACTORY" 10 2.4 -13 "$(m "8.65 + $I5")" "afade=t=in:d=0.3,afade=t=out:st=1.6:d=0.8"
  L "$SERVO" 0 0.9 -8 "$(m "8.9 + $I5")" "$(rate 0.6),$(pan -0.5)"
  L "$SERVO" 0 0.9 -8 "$(m "9.3 + $I5")" "$(rate 0.55),$(pan 0.5)"
  L "$SERVO" 0 0.9 -8 "$(m "9.7 + $I5")" "$(rate 0.5),$(pan -0.3)"
  L "$SERVO" 0 0.9 -8 "$(m "10.1 + $I5")" "$(rate 0.45),$(pan 0.3)"
  L "$LATCH" 0 0.38 -3 "$(m "9.35 + $I5")" "$(rate 0.5),$(pan -0.5)"
  L "$LATCH" 0 0.38 -3 "$(m "9.75 + $I5")" "$(rate 0.5),$(pan 0.5)"
  L "$LATCH" 0 0.38 -3 "$(m "10.15 + $I5")" "$(rate 0.45),$(pan -0.3)"
  L "$METALTHUD" 0 2.0 -5 "$(m "10.52 + $I5")" "afade=t=out:st=1.2:d=0.8"
  L "$SWEEPSLIDE" 0 0.5 -15 "$(m "9.0 + $I5")" "$(rate 0.5)"
  L "$SWEEPSLIDE" 0 0.5 -15 "$(m "9.8 + $I5")" "$(rate 0.45)"
  L "$METALBOW" 6 2.6 -14 "$(m "$OUT_ + 0.6")" "lowpass=f=2500,afade=t=in:d=0.5,afade=t=out:st=1.8:d=0.8,$(pan -0.4)"
  # the rings: a grinding drag and a crane's motors, slowed, from RINGS to the first jolt; servos as they swing over the poles
  L "$BOXDRAG" 20 "$(m "($JOLT0 - $RINGS + 0.2) * 0.5")" -7 "$(m "$RINGS - 0.2")" "$(rate 0.5),afade=t=in:d=0.6,afade=t=out:st=$(m "$JOLT0 - $RINGS - 0.6"):d=0.6"
  L "$CRANE" 2 "$(m "($JOLT0 - $RINGS) * 0.6")" -13 "$RINGS" "$(rate 0.6),lowpass=f=2500,afade=t=in:d=0.8,afade=t=out:st=$(m "$JOLT0 - $RINGS - 0.8"):d=0.8"
  L "$SERVO" 0 0.9 -9 "$(m "$RINGS + 0.4")" "$(rate 0.45),$(pan -0.5)"
  L "$SERVO" 0 0.9 -9 "$(m "$RINGS + 1.4")" "$(rate 0.42),$(pan 0.5)"
  L "$BUZZ" 3 "$(m "$JOLT0 - $RINGS - 1.2")" -17 "$(m "$RINGS + 1.2")" "highpass=f=1500,$(rise "$(m "$JOLT0 - $RINGS - 1.2")"),afade=t=out:st=$(m "$JOLT0 - $RINGS - 1.5"):d=0.3"
fi

# ---- 6. The windup: thirteen jolts, a ratchet the size of a moon, one step each (JOLT0 to HOLD), a power bed rising under them (A §6's
# reactor and drone); each jolt: a metal thud, the clang slowed far down, a deep latch, a sub thump, and the field groaning after it.
# In the short film the first two come before the camera is at the star (in the warp, at the arrival): heard muffled, from afar ---
L "$REACTOR" 15 "$(m "$HOLD - $JOLT0 + 0.1")" -8 "$JOLT0" "$(rise "$(m "$HOLD - $JOLT0")"),lowpass=f=3000,afade=t=out:st=$(m "$HOLD - $JOLT0 - 0.2"):d=0.3"
L "$SPELLBOUND" 5 "$(m "$HOLD - $JOLT0 + 0.1")" -7 "$JOLT0" "$(rise "$(m "$HOLD - $JOLT0")"),afade=t=out:st=$(m "$HOLD - $JOLT0 - 0.2"):d=0.3"
STEM=windup
for ((i = 0; i < ${#JOLTS[@]}; i++)); do
  J=${JOLTS[$i]}
  k=$(m "$i / 12")
  g=$(m "-5 + 4 * $k")
  far=""
  if awk -v j="$J" -v s="$STAR" 'BEGIN{exit !(j < s + 1.0)}'; then far=",lowpass=f=500"; g=$(m "$g - 7"); fi
  p=$(m "($i % 2 == 0 ? -0.35 : 0.35)")
  L "$METALTHUD" 0 1.4 "$g" "$(m "$J - 0.03")" "afade=t=out:st=0.8:d=0.6$far"
  L "$CLANG" 0.16 1.2 "$(m "$g - 4")" "$(m "$J - 0.03")" "$(rate "$(m "0.32 + 0.18 * $k")"),lowpass=f=2500,afade=t=out:st=$(m "1.2 / (0.32 + 0.18 * $k) - 0.8"):d=0.8,$(pan "$p")$far"
  L "$LATCH" 0 0.38 "$(m "$g - 1")" "$(m "$J - 0.02")" "$(rate "$(m "0.45 + 0.25 * $k")")$far"
  L "$JUMPDROP" 0.05 0.6 "$(m "$g - 2")" "$J" "lowpass=f=220,afade=t=out:st=0.35:d=0.25"
  [ -z "$far" ] && L "$METALBOW" "$(m "2 + $i * 0.9")" 1.4 "$(m "$g - 13")" "$(m "$J + 0.12")" "lowpass=f=2500,afade=t=in:d=0.2,afade=t=out:st=0.8:d=0.6,$(pan "$(m "0 - ($p)")")"
done
STEM=

# ---- 7. The hold (HOLD to SNAP): thin: a wire-thin whine, the field squealing, the beds down to a breath -----------------------
L "$BUZZ" 1 "$(m "$SNAP - $HOLD")" -13 "$HOLD" "highpass=f=1500,afade=t=in:d=0.4,$(rise "$(m "$SNAP - $HOLD")")"
L "$METALBOW" 2 "$(m "$SNAP - $HOLD")" -13 "$HOLD" "lowpass=f=3000,afade=t=in:d=0.6,afade=t=out:st=$(m "$SNAP - $HOLD - 0.3"):d=0.3,$(pan 0.3)"
L "$SQUEAL" 0.3 1.6 -17 "$(m "$HOLD + 0.5")" "$(rate 0.5),afade=t=in:d=0.5,afade=t=out:st=2.4:d=0.8,$(pan -0.5)"
L "$SQUEAL" 1.5 1.2 -16 "$(m "$SNAP - 1.4")" "$(rate 0.55),afade=t=in:d=0.4,afade=t=out:st=1.6:d=0.5,$(pan 0.5)"

# ---- 8. The lines snap (SNAP to IMPLOSION): twelve whip cracks with a falling twang, coming faster and higher; under them A §6's climax
# (the braam backwards, the power-up, the scream) and from the fourth a tearing roar --------------------------------------------
STEM=windup
for ((i = 0; i < ${#SNAPS[@]}; i++)); do
  S=${SNAPS[$i]}
  k=$(m "$i / 11")
  # 2026-12-18 (Fable, sounds): rising 6 dB over the twelve (was 4): the last ones were lost in the climax rising under them
  g=$(m "-2 + 6 * $k")
  p=$(m "($i % 2 == 0 ? -0.5 : 0.5) * (1 - 0.6 * $k)")
  L "$WHIP" 0.465 0.4 "$g" "$(m "$S - 0.01")" "$(rate "$(m "0.75 + 0.25 * $k")"),afade=t=out:st=0.25:d=0.25,$(pan "$p")"
  L "$ICESNAP" 0.61 0.3 "$(m "$g - 2")" "$(m "$S - 0.03")" "$(rate 0.6),lowpass=f=4000,$(pan "$(m "0 - ($p)")")"
  L "$CLANG" 0.16 0.8 "$(m "$g - 9")" "$S" "$(rate "$(m "0.9 - 0.3 * $k")"),highpass=f=300,afade=t=out:st=0.5:d=0.4"
  L "$JUMPDROP" 0.05 0.4 "$(m "$g - 3")" "$S" "lowpass=f=220,afade=t=out:st=0.25:d=0.15"
  L "$ARC" 0 1.0 "$(m "-14 + 4 * $k")" "$S" "$(rate "$(m "0.8 + 0.5 * $k")"),$(pan "$p")"
done
STEM=
WIND=$(m "$IMPLOSION - $SNAP")
L "$BRAAM_A" 0 "$WIND" -3 "$SNAP" "areverse,$(rise "$WIND"),lowpass=f=2500"
L "$ARCUP" 0 "$WIND" -5 "$SNAP" "$(rise "$WIND")"   # 2026-12-18: -2 dB, so the last snaps stand over it
L "$REACTOR" 15 "$WIND" -5 "$SNAP" "$(rise "$WIND"),lowpass=f=3000"
L "$SCREAM" 0 1.0 0 "$(m "$IMPLOSION - 1.0")" "$(rise 1.0),lowpass=f=7000"
TEAR=$(m "$IMPLOSION - ${SNAPS[3]}")
L "$METALSCRAPE" 0 "$TEAR" -7 "${SNAPS[3]}" "$(up "$TEAR")"
L "$BLASTOFF" 1.5 "$(m "$TEAR * 0.7")" -5 "${SNAPS[3]}" "$(rate 0.7),$(up "$TEAR"),lowpass=f=2500"

# ---- 9. The implosion (IMPLOSION to POINT): everything drawn in, a backwards swell cut dead on the point = A §11; then almost nothing
# for 0.4 s (POINT to BOUNCE) ------------------------------------------------------------------------------------------------
CAVE=$(m "$POINT - $IMPLOSION")
# 2026-12-18 (Fable, round 5, S1; MAP-B A1-A2): the implosion grows out of the climax instead of starting from silence (it measured 10-15 dB
# under the last snap): the climax's power-up and reactor go on into it, pitched down as they are drawn in; the three backward swells
# start at a quarter (rise, was up from nothing); and a deep inward pull under them: a noise-box hit reversed into the point, an evil
# presence's onslaught up to its peak, a sub drop reversed. All cut dead on the point
L "$REACTOR" "$(m "15 + $WIND")" "$(m "$CAVE * 0.8")" -5 "$IMPLOSION" "$(rate 0.8),lowpass=f=2000"
L "$ARCUP" "$WIND" "$(m "$CAVE * 0.7")" -8 "$IMPLOSION" "$(rate 0.7),lowpass=f=3000"
L "$FIREWHOOSH" 0 "$CAVE" -1 "$IMPLOSION" "areverse,$(rise "$CAVE")"
L "$BOOM_A" 0.25 "$CAVE" -2 "$IMPLOSION" "areverse,$(rise "$CAVE")"
L "$GLASSWHOOSH" 0 "$CAVE" -6 "$IMPLOSION" "areverse,$(rise "$CAVE"),highpass=f=800"
L "$TONEDOWN" 1.0 "$CAVE" -12 "$IMPLOSION" "lowpass=f=200"
L "$NOISEBOX" 0 "$CAVE" -3 "$IMPLOSION" "areverse,$(rise "$CAVE")"
L "$ONSLAUGHT" "$(m "11.6 - $CAVE")" "$CAVE" -6 "$IMPLOSION" "$(rise "$CAVE")"
SUB=$(awk -v c="$CAVE" 'BEGIN{printf "%.3f", c < 2.6 ? c : 2.6}')
L "$SUBDROP" 0 "$SUB" -4 "$(m "$POINT - $SUB")" "areverse,lowpass=f=200"
# the point: the short silent beat is kept (SA-04A's), with a faint tail of the field shrinking into it, and the drone under it louder
# (-16, was -24: it measured -46 dB, a dead hole after the pull)
L "$WOBBLE" 0.3 0.3 -14 "$POINT" "$(rate 0.5),lowpass=f=900,afade=t=out:st=0.3:d=0.3"
L "$DRONE" 20 0.45 -16 "$POINT" "lowpass=f=120,afade=t=in:d=0.1,afade=t=out:st=0.25:d=0.2"

# ---- 10. The bounce (BOUNCE) and the CORONAL MASS EJECTION card (BOUNCE + 0.05) = A §6's title hit; the point going out to the lens,
# the scream and the backwards boom into the shot = A §6's end, later by FIRE - 14.5 ----------------------------------------------
# 2026-12-18 (Fable, round 5, S1; MAP-B A3): the card's hit 3 dB up on each (it sat 8-10 dB under the snaps and the shot) and a crash
# shimmer slowed on it
L "$CHORD" 0 2.0 -2 "$BOUNCE" "highpass=f=150,afade=t=out:st=0.9:d=0.6"
L "$ELECHIT" 0 1.0 0 "$BOUNCE" "lowpass=f=5000,afade=t=out:st=0.5:d=0.5"
L "$BOOM_A" 0.2 2.0 0 "$(m "$BOUNCE - 0.05")" "afade=t=out:st=0.6:d=0.4"
L "$CRASHSHIM" 0 1.0 -8 "$BOUNCE" "$(rate 0.6),lowpass=f=6000,afade=t=out:st=1.1:d=0.5"
L "$GLASSWHOOSH" 1.0 1.0 -9 "$(m "$BOUNCE - 0.03")" "highpass=f=1200"
L "$DROP_FAST" 0 1.0 -6 "$BOUNCE" "afade=t=out:st=0.6:d=0.4"
F6=$(m "$FIRE - 14.5")
L "$SCREAM" 0 1.0 1 "$(m "13.5 + $F6")" "$(rise 1.0),lowpass=f=7000"
L "$BOOM_A" 0.25 0.6 -6 "$(m "13.9 + $F6")" "areverse,$(up 0.6)"
L "$FIREWHOOSH" 0 0.65 -8 "$(m "13.85 + $F6")" "areverse,$(up 0.65)"
L "$CUTSWEEP" 0 1.0 -3 "$(m "13.5 + $F6")" "highpass=f=100"
L "$JUMPDROP" 0.05 0.4 -4 "$(m "$FIRE - 0.7")" "lowpass=f=220,afade=t=out:st=0.25:d=0.15"
L "$JUMPDROP" 0.05 0.4 -3 "$(m "$FIRE - 0.45")" "lowpass=f=220,afade=t=out:st=0.2:d=0.15"
L "$JUMPDROP" 0.05 0.4 -2 "$(m "$FIRE - 0.25")" "lowpass=f=220,afade=t=out:st=0.12:d=0.1"

# ---- 11. The shot (FIRE): A §7's blast, without its electric zaps and with its fire pitched down: the mass tearing out of the lens, CME 4's
# heavy discharge for a second, the tiles thrown, the rings off the lens; then the mass pulling away, slowly, roaring --------------
L "$BOOM_C" 0.2 3.0 5 "$(m "$FIRE - 0.03")" "afade=t=out:st=1.5:d=1.5"
L "$GORE" 0 1.2 -2 "$(m "$FIRE - 0.05")" "lowpass=f=3000"
L "$FIREWORKS" 9.05 1.2 -5 "$(m "$FIRE - 0.05")" "lowpass=f=4000"
L "$JUMPDROP" 0 2.5 -3 "$FIRE" "afade=t=out:st=1.5:d=1.0"
L "$BRAAM_B" 0 2.0 -6 "$FIRE" "afade=t=out:st=1.0:d=1.0"
L "$ELECHIT" 0 2.0 -4 "$(m "$FIRE - 0.02")" "lowpass=f=2500"
L "$FIREWHOOSH" 0 2.4 -1 "$FIRE" "$(rate 0.6),lowpass=f=4000"
L "$BLASTOFF" 5 1.4 0 "$FIRE" "$(rate 0.7),afade=t=out:st=1.4:d=0.6"
L "$STORM" 50 1.2 -7 "$FIRE" "highpass=f=200,afade=t=out:st=0.6:d=0.6"
L "$DEBRIS" 0.2 1.0 -8 "$FIRE" "$(pan -0.5)"
L "$DEBRIS" 0.2 1.0 -9 "$(m "$FIRE + 0.18")" "$(pan 0.5)"
L "$METALPASS" 0 1.2 -9 "$(m "$FIRE + 0.05")" "$(rate 0.9),$(pan 0.4)"
L "$FIREWHOOSH" 0 1.1 -6 "$(m "$FIRE + 0.6")" "$(rate 0.5),lowpass=f=2500,$(up 1.0),$(pan -0.3)"

# ---- 12. The ride (RIDE to GATE; long: to the relay, and on from it): beside the fireball: a jet's roar pitched down, the boiling, the
# sparks crackling, a deep drone, its tail streaming past the camera ---------------------------------------------------------
# ride <from s> <to s>: the roar between two seconds
# 2026-12-18 (Fable, round 5, S1; MAP-B A4): fuller (BLASTOFF -4 -> +1, UFO -10 -> -7, CAULDRON -9 -> -6, DRONE -8 -> -5): from two
# seconds after the shot it sank to -20..-22 dB (render 1 with 3 dB: still -18.5..-18.9 in the last second before the gate)
ride() {
  local a=$1 b=$2 d; d=$(m "$2 - $1")
  L "$BLASTOFF" 2 "$(m "$d * 0.6")" 1 "$a" "$(rate 0.6),lowpass=f=2500,afade=t=in:d=0.5,afade=t=out:st=$(m "$d - 0.4"):d=0.4"
  L "$UFO" 30 "$(m "$d * 0.7")" -7 "$a" "$(rate 0.7),lowpass=f=1500,afade=t=in:d=0.5,afade=t=out:st=$(m "$d - 0.4"):d=0.4"
  L "$CAULDRON" 140 "$(m "$d * 0.6")" -6 "$a" "$(rate 0.6),lowpass=f=2000,afade=t=in:d=0.5,afade=t=out:st=$(m "$d - 0.4"):d=0.4"
  L "$FIRELOOP" 2 "$d" -13 "$a" "highpass=f=800,afade=t=in:d=0.5,afade=t=out:st=$(m "$d - 0.4"):d=0.4"
  L "$DRONE" 60 "$d" -5 "$a" "lowpass=f=250,afade=t=in:d=0.5,afade=t=out:st=$(m "$d - 0.4"):d=0.4"
  L "$FIREWHOOSH" 0 2.4 -8 "$(m "$a + 0.3")" "$(rate 0.5),lowpass=f=3000,$(pan -0.6)"
  awk -v d="$d" 'BEGIN{exit !(d > 2.2)}' && L "$FIREWHOOSH" 0 2.4 -9 "$(m "$a + 1.5")" "$(rate 0.45),lowpass=f=3000,$(pan 0.5)"
  return 0
}
if long; then
  ARRIVE=$(m "58.52")   # ProximaCmeCosmos: the mass reaches the relay at tick 1170.3, held to RELAY_HIT + 0.4 s, then thrown on
  ride "$(m "$RIDE - 0.4")" "$(m "$ARRIVE + 0.1")"
  L "$WINDRUSH" 0.3 0.75 -5 "$(m "$ARRIVE - 0.75")" "$(up 0.75),highpass=f=300"
  L "$CLANG" 0.16 2.0 -1 "$ARRIVE" "$(rate 0.45),lowpass=f=3000,afade=t=out:st=3.4:d=1.0"
  L "$METALTHUD" 0 1.6 -3 "$ARRIVE" "afade=t=out:st=0.8:d=0.8"
  L "$DROP_MED" 0 2.0 -5 "$ARRIVE" "afade=t=out:st=1.2:d=0.8"
  L "$REACTOR" 15 "$(m "$RELAY_HIT + 0.4 - $ARRIVE")" -6 "$ARRIVE" "$(rise "$(m "$RELAY_HIT + 0.4 - $ARRIVE")"),lowpass=f=3000"
  L "$BOOM_B" 0.15 3.0 -3 "$(m "$RELAY_HIT - 0.1")" "afade=t=out:st=1.2:d=1.4"
  L "$ELECHIT" 0 1.5 -4 "$RELAY_HIT" "lowpass=f=4000"
  L "$GLASSWHOOSH" 1.0 1.2 -10 "$RELAY_HIT" "highpass=f=1500"
  L "$FIREWHOOSH" 0 2.4 -2 "$(m "$RELAY_HIT + 0.4")" "$(rate 0.6),lowpass=f=4000"
  L "$BLASTOFF" 5 1.4 -2 "$(m "$RELAY_HIT + 0.4")" "$(rate 0.7),afade=t=out:st=1.4:d=0.6"
  L "$DEBRIS" 0.2 1.0 -9 "$(m "$RELAY_HIT + 0.45")" "$(pan 0.4)"
  ride "$(m "$RELAY_HIT + 0.6")" "$(m "$GATE + 0.1")"
else
  ride "$(m "$RIDE - 0.4")" "$(m "$GATE + 0.1")"
fi
L "$CUTSWEEP" 0 1.0 -4 "$(m "$GATE - 1.0")" "highpass=f=100"

# ---- 13. Earth and the gate (GATE): out of the white, the gate's plates coming and unfolding, four clanks as they lock = A §8's start;
# the mass coming in over the last 1.5 s, growing to a roar, plunging into the gate (CATCH) --------------------------------------
L "$UFO" 10 2.2 -10 "$GATE" "lowpass=f=3000,afade=t=in:d=0.15,afade=t=out:st=1.4:d=0.8"
L "$WINDRUSH" 0.3 0.75 -7 "$GATE" "$(up 0.75),highpass=f=300"
L "$SERVO" 0 0.9 -10 "$(m "$GATE + 0.3")" "$(rate 0.7),$(pan -0.4)"
L "$SERVO" 0 0.9 -10 "$(m "$GATE + 0.5")" "$(rate 0.65),$(pan 0.4)"
for c in 0.35 0.5 0.65 0.8; do
  L "$LATCH" 0 0.38 -2 "$(m "$GATE + $c - 0.01")" "$(rate 0.6),$(pan "$(m "$c * 2 - 1.15")")"
  L "$METALTHUD" 0 0.6 -6 "$(m "$GATE + $c - 0.02")" "lowpass=f=1500,afade=t=out:st=0.3:d=0.3"
done
# 2026-12-18 (Fable, round 5, S1): from a quarter (rise, was up from nothing: the mass coming in measured -27 dB), 6 dB up; and under the
# whole gate shot after its white cut the mass's roar coming nearer (the ride's jet roar and deep hum, rising to the catch): render 1
# still had -21..-26 dB here (long: 3 s from the gate to the catch, -23/-24)
GR=$(m "$CATCH - $GATE - 0.4")
# (render 2 with the roar at -3/-6 and the approach at -1: still -22..-25 dB a second after the gate's cut; render 3: +6/+5, +3)
L "$BLASTOFF" 2 "$(m "$GR * 0.6")" 3 "$(m "$GATE + 0.4")" "$(rate 0.6),lowpass=f=2500,afade=t=in:d=0.4,$(rise "$GR")"
L "$DRONE" 60 "$GR" -1 "$(m "$GATE + 0.4")" "lowpass=f=250,afade=t=in:d=0.4,$(rise "$GR")"
L "$FIREWHOOSH" 0 1.5 2 "$(m "$CATCH - 1.5")" "areverse,$(rise 1.5)"
L "$BLASTOFF" 3 1.05 2 "$(m "$CATCH - 1.5")" "$(rate 0.7),$(rise 1.5),lowpass=f=3000"
L "$WINDRUSH" 0.3 0.75 -5 "$(m "$CATCH - 0.75")" "$(up 0.75),highpass=f=300"

# ---- 14. The catch (CATCH): a deep metal clang, A §8's catch (thud, downer, thunder) and its hold to SHOCK: a strained hum rising
# (a deep hum, A §6's reactor, metal bowing, the gate rattling, the ball boiling, a thin whine) --------------------------------
L "$CLANG" 0.16 2.6 0 "$CATCH" "$(rate 0.4),lowpass=f=2500,afade=t=out:st=$(m "$HELD - 0.3"):d=0.6"
L "$CLANG" 0.16 2.0 -6 "$CATCH" "$(rate 0.62),lowpass=f=4000,$(pan 0.4)"
L "$METALTHUD" 0 1.6 -3 "$CATCH" "afade=t=out:st=0.8:d=0.8"
L "$DROP_MED" 0 2.0 -4 "$CATCH" "afade=t=out:st=1.2:d=0.8"
L "$THUNDER" 5.8 1.6 -8 "$(m "$CATCH - 0.03")" "lowpass=f=3000"
L "$BOOM_B" 0.15 3.0 -4 "$(m "$CATCH - 0.1")" "lowpass=f=2000,afade=t=out:st=1.2:d=1.4"
L "$DRONE" 40 "$HELD" -5 "$CATCH" "afade=t=in:d=0.3,$(rise "$HELD")"
L "$REACTOR" 20 "$HELD" -7 "$CATCH" "$(rise "$HELD"),lowpass=f=2000"
L "$METALBOW" 8 "$HELD" -10 "$(m "$CATCH + 0.2")" "afade=t=in:d=0.6,$(rise "$HELD")"
L "$RATTLE" 30 "$HELD" -12 "$CATCH" "afade=t=in:d=0.4,$(rise "$HELD")"
L "$CAULDRON" 40 "$(m "$HELD * 0.45")" -10 "$CATCH" "$(rate 0.45),lowpass=f=1500,$(rise "$HELD")"
L "$SQUEAL" 0.3 "$(m "$HELD * 0.35")" -16 "$CATCH" "$(rate 0.35),lowpass=f=2500,afade=t=in:d=0.8,$(rise "$HELD")"

# ---- 15. The gate's shock wave (SHOCK): a deep whump with every high cut, then the gate venting, lower, till it lets go ------------
L "$BOOM_B" 0.15 3.0 2 "$(m "$SHOCK - 0.1")" "lowpass=f=400,afade=t=out:st=1.4:d=1.6"
L "$BOOM_C" 0.2 3.0 0 "$(m "$SHOCK - 0.05")" "lowpass=f=300,afade=t=out:st=1.4:d=1.6"
L "$DROP_SLOW" 0 3.0 -2 "$SHOCK" "lowpass=f=300,afade=t=out:st=1.8:d=1.2"
L "$DEEPHIT" 0 1.5 -3 "$(m "$SHOCK - 0.03")" "$(rate 0.5),lowpass=f=300"
L "$RUMBLE" 8 3.0 -4 "$SHOCK" "lowpass=f=400,afade=t=out:st=1.8:d=1.2"
VENT=$(m "$GATE_FIRES - $SHOCK - 0.6")
L "$DRONE" 80 "$VENT" -9 "$(m "$SHOCK + 0.6")" "afade=t=in:d=0.6,afade=t=out:st=$(m "$VENT - 0.2"):d=0.2"
L "$STORM" 140 "$VENT" -12 "$(m "$SHOCK + 0.6")" "lowpass=f=600,afade=t=in:d=0.8"
L "$RATTLE" 40 "$VENT" -15 "$(m "$SHOCK + 0.6")" "afade=t=in:d=0.8"

# ---- 16. The gate lets it go (GATE_FIRES) = A §8's landing, without its landing: it falls toward Earth; the dive into the white (FLASH)
L "$BOOM_B" 0.15 3.0 -3 "$(m "$GATE_FIRES - 0.1")" "afade=t=out:st=1.2:d=1.4"
L "$FIREWORKS" 4.15 1.2 -9 "$(m "$GATE_FIRES - 0.05")" "lowpass=f=2500"
L "$DROP_FAST" 0 2.0 -6 "$GATE_FIRES"
L "$CLANG" 0.16 1.6 -7 "$GATE_FIRES" "$(rate 0.5),lowpass=f=3000"
L "$FIREWHOOSH" 0 2.4 -3 "$GATE_FIRES" "$(rate 0.6),lowpass=f=4000"
L "$STORM" 50 1.0 -8 "$(m "$FLASH - 1.0")" "highpass=f=200,$(up 1.0)"
L "$CUTSWEEP" 0 1.0 -4 "$(m "$FLASH - 1.0")" "highpass=f=100"

# ---- 17. The flash (FLASH) and its card (FLASH + 0.25) = A §9, without the land burning: the ball's roar overhead instead -------
L "$BOOM_A" 0.2 3.0 3 "$(m "$FLASH - 0.05")" "afade=t=out:st=1.0:d=2.0"
L "$SWELL" 0 2.2 -5 "$FLASH" "highpass=f=500,afade=t=out:st=1.0:d=1.2"
L "$RING" 0 2.6 -17 "$(m "$FLASH + 0.05")"
# 2026-12-18 (Fable, sounds, review): the card shows at FLASH + 5 ticks (CmeTitle): its braam on that second (was + 0.15) and the
# CORONAL MASS EJECTION card's chord hit with it, so the card has a hit of its own over the flash (the long film had none: 1.4 dB)
L "$BRAAM_A" 0 2.6 -8 "$(m "$FLASH + 0.25")" "afade=t=out:st=1.2:d=1.4"
L "$CHORD" 0 1.6 -6 "$(m "$FLASH + 0.25")" "highpass=f=150,afade=t=out:st=0.8:d=0.6"
OVER=$(m "$PILLAR - $FLASH")
L "$CAULDRON" 60 "$(m "$OVER * 0.45")" -14 "$(m "$FLASH + 0.2")" "$(rate 0.45),lowpass=f=1500,afade=t=in:d=0.6"
L "$DRONE" 100 "$OVER" -11 "$(m "$FLASH + 0.3")" "afade=t=in:d=0.8,$(rise "$OVER")"
L "$METALBOW" 10 "$OVER" -15 "$(m "$FLASH + 0.6")" "afade=t=in:d=0.6,$(rise "$OVER")"
L "$GUSTS" 20 "$OVER" -16 "$(m "$FLASH + 0.5")" "afade=t=in:d=0.8"

# ---- 18. The fall (PILLAR to HUSH): the gate lets it go overhead (a boom, a clang), and it comes down: A §10's roar, rises made the fall's
# length, a truck's pass slowed far down for the doppler of something huge coming, the plasma crackling; cut dead for the hush ----
L "$BOOM_B" 0.15 3.5 -3 "$(m "$PILLAR - 0.1")" "afade=t=out:st=1.5:d=2.0"
L "$CLANG" 0.16 1.6 -7 "$PILLAR" "$(rate 0.45),lowpass=f=2500"
L "$BLASTOFF" 1.5 "$(m "$FALL * 0.7")" 4 "$PILLAR" "$(rate 0.7),$(rise "$FALL"),lowpass=f=3000"
if awk -v f="$FALL" 'BEGIN{exit !(f <= 5.6)}'; then
  L "$TONEDOWN" 0.25 "$FALL" 0 "$PILLAR" "areverse"
  L "$RATTLEDOWN" 0 "$FALL" -4 "$PILLAR" "areverse"
else
  L "$TONEDOWN" 0.25 5.6 0 "$PILLAR" "areverse,$(rate "$(m "5.6 / $FALL")")"
  L "$RATTLEDOWN" 0 5.58 -4 "$PILLAR" "areverse,$(rate "$(m "5.58 / $FALL")")"
fi
L "$BRAAM_A" 4 "$FALL" -5 "$PILLAR" "$(rise "$FALL"),lowpass=f=1800"
L "$RUMBLE" 0 "$(m "$FALL - 0.2")" -3 "$(m "$PILLAR + 0.2")" "$(rise "$(m "$FALL - 0.2")")"
L "$GUSTS" 20 "$FALL" -9 "$PILLAR" "$(rise "$FALL")"
L "$FREIGHT" 0 3.0 -4 "$PILLAR" "$(rate "$(m "3.0 / $FALL")"),$(up "$FALL"),lowpass=f=2500"
L "$FIRELOOP" 4 "$FALL" -14 "$PILLAR" "highpass=f=600,$(up "$FALL")"
L "$FIREWHOOSH" 0 2.4 -6 "$(m "$HUSH - 1.6")" "$(rate 0.5),lowpass=f=2500,afade=t=out:st=1.55:d=0.05"
L "$DEBRIS" 0.1 1.6 -8 "$(m "$PILLAR + $FALL * 0.57")"
L "$CUTSWEEP" 0 1.0 -6 "$(m "$HUSH - 1.05")" "highpass=f=100"

# ---- 19. The hush (HUSH to IMPACT, 0.6 s): near silence, a low drone, the air drawn in, ending on the impact = A §11 ---------------
L "$TONEDOWN" 1.0 0.6 -18 "$HUSH" "lowpass=f=200"
L "$FIREWHOOSH" 0 0.65 -13 "$(m "$HUSH - 0.05")" "areverse,$(up 0.65)"
L "$BOOM_A" 0.25 0.6 -14 "$HUSH" "areverse,$(up 0.6)"

# ---- 20. The impact (IMPACT) = A §12's hit, word for word (the long film cuts to orbit 2.5 s after it: its tails are let go there) ---
TAIL=7.0; long && TAIL=$(m "$ORBIT - $IMPACT + 0.6")
cap() { awk -v l="$1" -v t="$TAIL" 'BEGIN{printf "%.2f", l < t ? l : t}'; }
L "$GORE" 0 1.8 2 "$(m "$IMPACT - 0.05")"
L "$DEEPHIT" 0 2.17 1 "$(m "$IMPACT - 0.03")" "$(rate 0.5)"
if long; then
  L "$BOOM_C" 0.2 "$TAIL" 4 "$(m "$IMPACT - 0.03")" "afade=t=out:st=$(m "$TAIL - 1.2"):d=1.2"
  L "$BOOM_A" 0.2 "$TAIL" 0 "$(m "$IMPACT - 0.03")" "afade=t=out:st=$(m "$TAIL - 1.2"):d=1.2"
  L "$DROP_SLOW" 0 "$TAIL" 0 "$IMPACT" "afade=t=out:st=$(m "$TAIL - 1.2"):d=1.2"
else
  L "$BOOM_C" 0.2 7.0 4 "$(m "$IMPACT - 0.03")" "afade=t=out:st=3.5:d=3.5"
  L "$BOOM_A" 0.2 5.0 0 "$(m "$IMPACT - 0.03")" "afade=t=out:st=2.5:d=2.5"
  L "$DROP_SLOW" 0 6.0 0 "$IMPACT" "afade=t=out:st=4.0:d=2.0"
fi
L "$ICECRUSH" 0 2.84 -3 "$(m "$IMPACT + 0.02")" "$(rate 0.6),lowpass=f=4000"
L "$BLASTOFF" 5 "$(cap 3.0)" -4 "$(m "$IMPACT + 0.1")" "afade=t=in:d=0.05,afade=t=out:st=$(m "$(cap 3.0) - 1.2"):d=1.2"
L "$RUMBLE" 8 "$(cap 4.0)" -6 "$(m "$IMPACT + 0.1")" "afade=t=out:st=$(m "$(cap 4.0) - 1.2"):d=1.2"
L "$DEBRIS" 0.1 2.0 -4 "$(m "$IMPACT + 0.1")"

# ---- 21. Long only: the impact seen from orbit (ORBIT to WAVE_SHOT): felt more than heard: a sub drop, the space bed, a far rumble, the
# first auroras faint -------------------------------------------------------------------------------------------------------
if long; then
  OS=$(m "$WAVE_SHOT - $ORBIT + 0.3")
  L "$DROP_SLOW" 0 6.0 -4 "$ORBIT" "lowpass=f=120,afade=t=out:st=3.0:d=1.5"
  L "$SHIPROOM" 60 "$OS" -17 "$(m "$ORBIT - 0.1")" "lowpass=f=1200,afade=t=in:d=0.3,afade=t=out:st=$(m "$OS - 0.5"):d=0.5"
  L "$DRONE" 120 "$OS" -10 "$(m "$ORBIT - 0.1")" "lowpass=f=150,afade=t=in:d=0.3,afade=t=out:st=$(m "$OS - 0.5"):d=0.5"
  L "$RUMBLE" 0 "$OS" -11 "$ORBIT" "lowpass=f=300,afade=t=in:d=0.4,afade=t=out:st=$(m "$OS - 0.6"):d=0.6"
  L "$SHIMMER" 2 "$(m "$OS - 1.0")" -21 "$(m "$ORBIT + 1.2")" "$(rate 0.5),afade=t=in:d=1.5,afade=t=out:st=$(m "($OS - 1.0) / 0.5 - 2.5"):d=1.0"
  L "$ARC" 0 1.0 -20 "$(m "$ORBIT + 1.6")" "$(rate 0.6),$(pan -0.5)"
  L "$ARC" 0 1.0 -21 "$(m "$ORBIT + 2.9")" "$(rate 0.55),$(pan 0.5)"
  L "$CUTSWEEP" 0 1.0 -6 "$(m "$WAVE_SHOT - 1.0")" "highpass=f=100"
fi

# ---- 22. The shock wall rolling out over the land, passing under the camera at PASS = A §12's wave, later by PASS - 29.0 (its trees
# bursting a little quieter, no fire), with a glassy edge: the wall is thin and bright ----------------------------------------------
W=$(m "$PASS - 29.0")
L "$RUMBLE" 0 6.0 -5 "$(m "27.1 + $W")" "afade=t=in:d=0.5,afade=t=out:st=4.5:d=1.5"
L "$STORM" 140 2.6 -5 "$(m "26.5 + $W")" "$(up 2.6)"
L "$BOOM_B" 0.15 4.0 -2 "$(m "$PASS - 0.1")" "afade=t=out:st=2.0:d=2.0"
L "$DEBRIS" 0 2.2 -2 "$(m "28.9 + $W")"
L "$DEBRIS" 0 2.2 -5 "$(m "29.2 + $W")" "$(rate 0.8),$(pan -0.4)"
L "$FIREWORKS" 4.15 1.2 -6 "$(m "29.05 + $W")" "lowpass=f=5000"
# 2026-12-18 (Fable, round 5, S1): the wall's gust is the chimney's swell (from 17 s, measured -26 LUFS short-term), not the hurricane
# vents' rattle
L "$CHIMNEY" 17 3.5 -6 "$(m "29.1 + $W")" "lowpass=f=1500,afade=t=out:st=2.0:d=1.5"
L "$GLASSWHOOSH" 1.0 1.5 -8 "$(m "$PASS - 0.1")" "highpass=f=1500"
L "$ICEBREAK" 0 2.0 -9 "$(m "$PASS - 0.05")" "$(rate 0.6),lowpass=f=6000"
L "$WOOD" 2.2 0.9 -11 "$(m "27.8 + $W")" "$(pan -0.5)"
L "$WOOD" 10.75 0.9 -10 "$(m "28.4 + $W")" "$(pan 0.4)"
L "$WOOD" 12.2 0.9 -8 "$(m "28.95 + $W")"
L "$WOOD" 20.42 0.9 -12 "$(m "30.2 + $W")" "$(pan 0.5)"
L "$WOOD" 22.3 0.9 -14 "$(m "30.8 + $W")" "$(pan -0.4)"
L "$WOOD" 26.17 0.9 -16 "$(m "31.5 + $W")" "$(pan 0.3)"

# ---- 23. Afterwards (from PASS + 1 to the end): clean, glassy, electric: the auroras as thin shimmering tones (a bell shimmer and a spell's
# tone, slowed), strongest a second or two after the wall and fading; static crackling in the air, a coil's hum; the wind back; far
# rumbles. No fire --------------------------------------------------------------------------------------------------------------
# 2026-12-18 (Fable, round 5, S1; MAP-B B1-B2, Adam: "too much ... quieter and maybe swap them ... last waaaay too long"): short, low and
# soft. It ends by PASS + 4 s (was the file's end: 8.6 s short, 11.3 s long), and the film's sound goes quiet there (the picture runs on
# to FILM_END). The static, the coil's hum, the three arcs and the hurricane vents are gone; a low soft wind (a chimney's, lowpassed) and a
# quiet dark tone (a spell ambience slowed and dulled) instead; the aurora's bell shimmer kept as a thin trace, slowed (8 dB lower), one
# spell tone slowed far down; the far rumble and the deep hum stay
A0=$(m "$PASS + 0.8")
AE=$(m "$PASS + 4.0")
AL=$(m "$AE - $A0")
L "$SHIMMER" 6 "$(m "$AL * 0.5")" -18 "$A0" "$(rate 0.5),lowpass=f=5000,afade=t=in:d=1.0,afade=t=out:st=$(m "$AL - 1.8"):d=1.8"
L "$SPELL" 0 2.0 -13 "$(m "$A0 + 0.2")" "$(rate 0.42),lowpass=f=3000,afade=t=in:d=0.6,afade=t=out:st=2.4:d=2.2,$(pan -0.3)"
L "$CHIMNEY" 40 "$AL" -11 "$A0" "lowpass=f=800,afade=t=in:d=1.0,afade=t=out:st=$(m "$AL - 2.0"):d=2.0"
L "$DARKTONE" 30 "$(m "$AL * 0.7")" -15 "$A0" "$(rate 0.7),lowpass=f=900,afade=t=in:d=1.0,afade=t=out:st=$(m "$AL - 2.0"):d=2.0"
L "$RUMBLE" 8 3.0 -10 "$(m "$A0 + 0.4")" "lowpass=f=400,afade=t=out:st=1.4:d=1.6"
L "$DRONE" 140 "$AL" -14 "$A0" "lowpass=f=200,afade=t=in:d=1.0,afade=t=out:st=$(m "$AL - 2.0"):d=2.0"

# The world's aftermath bed (proxima_cme_after, short clock only): its own clean stem, never in the film (STEM=afteronly), so no boom,
# rumble, wood or spell hit of the wall's is in it. The same soft wind and dark tone, the bell trace and the deep hum, laid from 0 for
# AFTER_LOOP + AFTER_XF seconds; below, its last AFTER_XF seconds are crossfaded over its first ones, so it loops without a seam or a dip
AFTER_LOOP=24
AFTER_XF=4
if [ "$CLOCK" = short ]; then
  STEM=afteronly
  AS=$(m "$AFTER_LOOP + $AFTER_XF")
  L "$CHIMNEY" 30 "$AS" -11 0 "lowpass=f=800"
  L "$DARKTONE" 60 "$(m "$AS * 0.7")" -15 0 "$(rate 0.7),lowpass=f=900"
  L "$SHIMMER" 8 "$(m "$AS * 0.5")" -22 0 "$(rate 0.5),lowpass=f=5000"
  L "$DRONE" 150 "$AS" -16 0 "lowpass=f=200"
  STEM=
fi

# ---- The mix ----------------------------------------------------------------------------------------------------------
# each distinct cut is one input, split to every layer that uses it; the graph goes through a file (Windows' command line
# is too short for it otherwise)
# 2026-12-18 (Fable, sounds): the same as SA-04A's, as a function: mixdown <out wav> [stem]: with a stem, only that stem's layers
mixdown() {
local mixout=$1 only=${2:-}
args=(); graph=""; layers=""; labels=""; n=0; m=0
local -A input uses
for spec in "${LAYERS[@]}"; do
  IFS='~' read -r file start dur gain at filt tag <<< "$spec"
  [ -n "$only" ] && [ "$tag" != "$only" ] && continue
  # 2026-12-18 (Fable, round 5, S1): a stem's own layers (afteronly) are never in the film
  [ -z "$only" ] && [ "$tag" = afteronly ] && continue
  case $file in /*|?:*) path=$file ;; *) path="$LIB/$file" ;; esac
  [ -f "$path" ] || { echo "no source $path" >&2; exit 1; }
  # 2026-12-18 (Fable, sounds): the short (8.3) name where Windows has one: the long film's ~230 cuts with their full paths passed
  # Windows' 32k command line ("Argument list too long"); the files and the mix are the same
  command -v cygpath >/dev/null && path=$(cygpath -d "$path" 2>/dev/null || cygpath -w "$path")
  key="$path|$start|$dur"
  if [ -z "${input[$key]:-}" ]; then
    input[$key]=$m; uses[$m]=0; m=$((m + 1))
    args+=(-ss "$start" -t "$dur" -i "$path")
  fi
  i=${input[$key]}; u=${uses[$i]}; uses[$i]=$((u + 1))
  level "$path" "$start" "$dur"
  norm=$(awk -v l="$LEVEL" -v g="$gain" 'BEGIN{printf "%.2f", -20 - l + g}')
  fadeout=$(awk -v d="$dur" 'BEGIN{printf "%.3f", d - 0.012}')
  delay=$(awk -v a="$at" 'BEGIN{printf "%d", a * 1000 + 0.5}')
  layers+="[c${i}_$u]afade=t=in:d=0.004,afade=t=out:st=$fadeout:d=0.012${filt:+,$filt},volume=${norm}dB,aformat=channel_layouts=stereo,adelay=delays=$delay:all=1[l$n];"
  labels+="[l$n]"; n=$((n + 1))
  { [ -z "$only" ] || [ "$only" = afteronly ]; } && [ -n "${SOURCES:-}" ] && printf '| %s | %s | %s | %s | %s | %s | %s |\n' "$NAME" "$file" "$start" "$dur" "$gain" "$at" \
    "$(sed 's/|/\\|/g' <<< "$filt")" >> "$SOURCES"
done
for ((i = 0; i < m; i++)); do
  splits=""; for ((u = 0; u < uses[$i]; u++)); do splits+="[c${i}_$u]"; done
  graph+="[$i:a]aformat=sample_fmts=fltp:channel_layouts=stereo,aresample=$SR,asetpts=N/SR/TB,asplit=${uses[$i]}$splits;"
done
end=$(awk -v l="$LEN" -v r=$SR 'BEGIN{printf "%d", l * r}')
graph+="$layers${labels}amix=inputs=$n:normalize=0:duration=longest,asetpts=N/SR/TB,highpass=f=25,"
graph+="apad=whole_dur=$LEN,atrim=end_sample=$end[out]"
printf '%s' "$graph" > "$TMP/graph.txt"
ff "${args[@]}" -/filter_complex "$TMP/graph.txt" -map "[out]" -c:a pcm_f32le "$mixout"
}
[ -n "${SOURCES:-}" ] && : > "$SOURCES"
mixdown "$TMP/mix.wav"
mixdown "$TMP/windup.wav" windup
[ "$CLOCK" = short ] && mixdown "$TMP/afterstem.wav" afteronly

# to its level (-16 LUFS over the film; its hits stand ~10 dB over its beds), peaks held under -1 dB
gain=$(awk -v i="$(loudness "$TMP/mix.wav")" 'BEGIN{printf "%.2f", -16 - i}')
ff -i "$TMP/mix.wav" -af "volume=${gain}dB,alimiter=limit=$LIMIT:attack=3:release=80:level=0" -c:a pcm_f32le "$TMP/film.wav"
# 2026-12-18 (Fable, sounds): a second pass, as in cut() below: what the limiter took (0.3-0.5 dB) is given back once
gain=$(awk -v g="$gain" -v i="$(loudness "$TMP/film.wav")" 'BEGIN{printf "%.2f", g - 16 - i}')
ff -i "$TMP/mix.wav" -af "volume=${gain}dB,alimiter=limit=$LIMIT:attack=3:release=80:level=0" -c:a pcm_f32le "$TMP/film.wav"
ff -i "$TMP/film.wav" -ar $SR $NOTAGS -c:a libvorbis -q:a 5 "$OUT/$NAME.ogg"
printf '%-24s %6s LUFS  %ss  (%d layers, %d cuts)\n' "$NAME" "$(loudness "$OUT/$NAME.ogg")" "$LEN" "${#LAYERS[@]}" "${#LEVELS[@]}"
# the windup's stem, at the film's gain (so it is as loud against the rest as in the film)
ff -i "$TMP/windup.wav" -af "volume=${gain}dB,alimiter=limit=$LIMIT:attack=3:release=80:level=0" -c:a pcm_f32le "$TMP/windup_film.wav"

# the land's world sounds, heard by everyone near (mono, placed in the world): cut from the film's land part
# cut <name> <from s> <length s> <LUFS> [filters]
# 2026-12-18 (Fable, sounds): CUTFROM=<wav> cuts from another file than the film (the windup's stem)
cut() {
  ff -ss "$2" -t "$3" -i "${CUTFROM:-$TMP/film.wav}" -af "aformat=channel_layouts=mono${5:+,$5}" -c:a pcm_f32le "$TMP/$1.wav"
  local g; g=$(awk -v t="$4" -v i="$(loudness "$TMP/$1.wav")" 'BEGIN{printf "%.2f", t - i}')
  # 2026-12-18 (Fable, sounds): a second pass: the limiter takes back up to ~1.5 dB from the loud ones (the impact came out at -13.7 for
  # -12.5); measured after it, the shortfall is added once more
  ff -i "$TMP/$1.wav" -af "volume=${g}dB,alimiter=limit=$LIMIT:attack=3:release=80:level=0" -c:a pcm_f32le "$TMP/$1_try.wav"
  g=$(awk -v g="$g" -v t="$4" -v i="$(loudness "$TMP/$1_try.wav")" 'BEGIN{printf "%.2f", g + t - i}')
  ff -i "$TMP/$1.wav" -af "volume=${g}dB,alimiter=limit=$LIMIT:attack=3:release=80:level=0" -ar $SR $NOTAGS -c:a libvorbis -q:a 5 "$OUT/$1.ogg"
  # 2026-12-18 (Fable, sounds): the encoder can still overshoot on a hard hit (the impact came to -0.96 dBTP): measured 4x oversampled,
  # anything over -1.1 is encoded again that much quieter after the limiter
  local tp; tp=$(ffmpeg -hide_banner -nostats -i "$OUT/$1.ogg" -af "aresample=176400,astats=measure_overall=Peak_level:measure_perchannel=none" \
    -f null - 2>&1 | awk '/Peak level dB/{v=$NF} END{print v}')
  if awk -v p="$tp" 'BEGIN{exit !(p > -1.1)}'; then
    ff -i "$TMP/$1.wav" -af "volume=${g}dB,alimiter=limit=$LIMIT:attack=3:release=80:level=0,volume=$(m "-1.1 - $tp")dB" -ar $SR \
      $NOTAGS -c:a libvorbis -q:a 5 "$OUT/$1.ogg"
  fi
  printf '%-24s %6s LUFS  %ss\n' "$1" "$(loudness "$OUT/$1.ogg")" "$3"
}
WINDUP_LEN=$(m "$IMPLOSION + 0.4 - $JOLT0 + 0.1")
# 2026-12-18 (Fable, round 5, S1; MAP-B A5): the land heard nothing from the windup's end to the gate (7.8 s short, 13.5 s long): a far cut
# of the climax, the implosion, the bounce and the shot, from the film's mix, dull; ProximaCmeFx plays it at IMPLOSION - 4 ticks (the cut
# starts 0.2 s before the implosion) from the red star's way, next to the windup's
BOUNCE_FROM=$(m "$IMPLOSION - 0.2")
BOUNCE_LEN=$(m "$FIRE + 3.0 - $BOUNCE_FROM")
bounce_far() {
  cut "$1" "$BOUNCE_FROM" "$BOUNCE_LEN" -20 "lowpass=f=800,afade=t=in:d=0.1,afade=t=out:st=$(m "$BOUNCE_LEN - 0.8"):d=0.8"
}
if [ "$CLOCK" = short ]; then
  cut proxima_cme_gate "$(m "$CATCH - 0.05")" "$(m "$HELD + 0.05")" -15 "afade=t=out:st=$(m "$HELD - 0.2"):d=0.25"
  cut proxima_cme_shock "$(m "$SHOCK - 0.1")" 2.5 -14 "afade=t=out:st=1.9:d=0.6"
  cut proxima_cme_flash "$(m "$FLASH - 0.05")" 2.6 -14 "afade=t=out:st=2.0:d=0.6"
  cut proxima_cme_fall "$(m "$PILLAR - 0.05")" "$(m "$FALL + 0.05")" -15
  # 2026-12-18 (Fable, sounds): 0.6 s, ending on the impact's first layer (0.65 took in 50 ms of the impact itself)
  cut proxima_cme_inhale "$(m "$HUSH - 0.05")" 0.6 -17 "afade=t=out:st=0.57:d=0.03"
  cut proxima_cme_impact "$(m "$IMPACT - 0.05")" 7.0 -12.5 "afade=t=out:st=5.4:d=1.6"
  cut proxima_cme_wave "$(m "$PASS - 0.5")" 3.5 -15 "afade=t=in:d=0.15,afade=t=out:st=2.9:d=0.6"
  # 2026-12-18 (Fable, round 5, S1): the bed from its clean stem (was the film's last 8 s at -18 LUFS: the wall's boom and rumble opened
  # every loop, and 1 s fades made a dip): the stem's last AFTER_XF seconds faded out over its first ones faded in (equal power), then
  # the rest, so the file's end runs on into its start; -24 LUFS
  printf '%s' "[0:a]asplit=3[h][t][r];[h]atrim=0:$AFTER_XF,asetpts=PTS-STARTPTS,afade=t=in:d=$AFTER_XF:curve=qsin[hi];[t]atrim=$AFTER_LOOP:$(m "$AFTER_LOOP + $AFTER_XF"),asetpts=PTS-STARTPTS,afade=t=out:d=$AFTER_XF:curve=qsin[to];[hi][to]amix=inputs=2:normalize=0[x];[r]atrim=$AFTER_XF:$AFTER_LOOP,asetpts=PTS-STARTPTS[rest];[x][rest]concat=n=2:v=0:a=1[out]" > "$TMP/loop.txt"
  ff -i "$TMP/afterstem.wav" -/filter_complex "$TMP/loop.txt" -map "[out]" -c:a pcm_f32le "$TMP/afterloop.wav"
  CUTFROM="$TMP/afterloop.wav" cut proxima_cme_after 0 "$AFTER_LOOP" -24
  CUTFROM="$TMP/windup_film.wav" cut proxima_cme_windup_far "$(m "$JOLT0 - 0.1")" "$WINDUP_LEN" -20 "lowpass=f=800,afade=t=out:st=$(m "$WINDUP_LEN - 0.4"):d=0.4"
  bounce_far proxima_cme_bounce_far
else
  bounce_far proxima_cme_bounce_far_ext
  cut proxima_cme_fall_ext "$(m "$PILLAR - 0.05")" "$(m "$FALL + 0.05")" -15
  CUTFROM="$TMP/windup_film.wav" cut proxima_cme_windup_far_ext "$(m "$JOLT0 - 0.1")" "$WINDUP_LEN" -20 "lowpass=f=800,afade=t=out:st=$(m "$WINDUP_LEN - 0.4"):d=0.4"
fi
