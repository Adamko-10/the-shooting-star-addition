#!/usr/bin/env bash
# SA-03A Roche's sounds (2.0.1's polish, 2026-12-22, Fable; Adam: "significantly polish all aspects of roche"). A copy of
# art/make_jumbo_film.sh (its helpers and its mix unchanged) with Roche's own sources, layers and lengths:
#  - roche_film.ogg (57.0 s, stereo, time 0 = the cast): the caster's film, shot by shot on RochePlan's and RocheShots' ticks
#    (ticks / 20 = seconds), played by client/roche/RocheSounds through client/StrikeMusic.film. Not in it, on purpose: the
#    landings and the main hit. Where the pieces come down, how big they are and when changes with every strike, so those are
#    played live on top of it, and the main hit stays the very file it always was (roche_impact, art/sonniss_sounds.sh);
#  - the world's one-shots (mono), for the landings and for everyone who has no film. Several cuts of what is heard often.
#  - roche_wind.ogg, a quiet loop for after the hit.
# Real recordings only: the two spells that were in the old hum and ring are gone, and so are the five sounds borrowed from Luna
# in the sky (only the shock wave and the rubble under the main hit are still hers: that moment is not touched).
# The film's moments, in seconds: press 0.35, lift-off 2.25, the cut to orbit 3.7 (white punch), low over the ice 5.75, the rise
# 10.25, the title card 11.4-15.4, the Roche limit's line 16.0, its edge touches the line 17.6, the cracks light 18.0, the centre
# crosses 18.6 (LIMIT CROSSED), pulled long 19.5-28.5, the near shot 21.0, geysers 21.6, plates lifting 24.0-28.0, the breath 28.0,
# TORN APART 28.5, the ride with the debris 29.4, the ring 35.0 (card 36.2, closed 41.5), back on the land 40.5, the first far
# pieces 42.0, near ones from 42.6, the close shot 43.3, the rain 45.0, the main piece coming 47.0, the hush 48.4, the hit 49.0
# (live), frost 50.0 51.6 53.4, the last shot 51.0, fading to black 55.0-57.0.
#
# Usage: bash art/make_roche_film.sh [out dir]   (default: the mod's sounds folder)
# ONLY="film" or ONLY="<sound names, a base name takes its variants>": only those. SONNISS, SOURCES, KEEP: as make_jumbo_film.sh.
# Needs ffmpeg (with libvorbis) and awk. Where each source's hit is was measured first (nobody here can hear): in the comments.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
LIB="${SONNISS:-$HERE/../../sound library/sonniss gdc 2026/files}"
OURS="$HERE/../src/main/resources/assets/shooting_star_addition/sounds"
OUT=${1:-"$OURS"}
mkdir -p "$OUT"
[ -d "$LIB" ] || { echo "no Sonniss bundle at $LIB (set SONNISS)" >&2; exit 1; }
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
SR=44100
LEN=57.0

want() { [ -z "${ONLY:-}" ] && return 0; local n; for n in $ONLY; do case $1 in "$n"|"$n"_[0-9]) return 0 ;; esac; done; return 1; }
calc() { awk "BEGIN{printf \"%.3f\", $1}"; }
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
LAYERS=()
L() { LAYERS+=("$1~$2~$3~$4~$5~${6:-}"); }
# ---- The sources (paths in the bundle's files folder) -----------------------------------------------------------------
# as the other films use them
BLASTOFF="344 Audio - Air Designed/AEROJet_Blast Off Clean_344 Audio_Air Designed.wav"
DROP_SLOW="344 Audio - Bass Drops & Downers Vol. 1/DSGNBass_Bass Drop & Downer Slow 10_344 Audio_Bass Drops & Downers.wav"
DROP_FAST="344 Audio - Bass Drops & Downers Vol. 1/DSGNBass_Bass Drop & Downer Fast 16_344 Audio_Bass Drops & Downers.wav"
WINDRUSH="344 Audio - Elemental Palette Designed Vol. 1/WINDDsgn_Wind, Rush, Whoosh, Long x5 01_344 Audio_Elemental Palette Designed Vol 1.wav"
STORM="344 Audio - Extreme Winds Vol. 1/WINDDsgn_EXT, Eye Of The Storm_344 Audio_Extreme Winds Vol 1.wav"
ASTRAL="Alexander Kopeikin - Emotion and Magic/magic, energy flow, astral travel-015.wav"
CUTSWEEP="Cinematic Sound Design - Colossal Impacts/Impact Cut Sweep.wav"
DEBRIS="Cinematic Sound Design - Colossal Impacts/Woosh Debris.wav"
INDUSTRIAL="Cinematic Sound Design - Sci-Fi Drones/Dark Industrial Ambience.wav"
SHIPROOM="Cinematic Sound Design - Sci-Fi Drones/Roomtone Space Ship Interior Muted.wav"
PINGDOWN="Cinematic Sound Design - System & UI Feedback Elements/Interface Sci-Fi Ping Down.wav"
READOUT="Cinematic Sound Design - User Interface/Readout Thin Long.wav"
SWEEPSLIDE="Cinematic Sound Design - Ultra Transitions & Impacts/Woosh Sweep Slide Infographics Basic.wav"
FIREWHOOSH="Epic Stock Media - Elemental Mutation Whooshes and Impacts/FIREWhsh_Whoosh Fire Deep Growl Monster Saturated Crisp 03_ESM_EMWI.wav"
GLASSWHOOSH="Epic Stock Media - Elemental Mutation Whooshes and Impacts/GLASMvmt_Whoosh Glass Crystal Fragments Sharp Shards Dry 05_ESM_EMWI.wav"
REACTOR="Epic Stock Media - Strange Game Ambient Loops 3/DSGNSynth_Scifi Loop Ship Reactor Synth Layer Layered Saw Buzz_ESM_SGA3.wav"
BUZZ="InMotionAudio - Arc/ELECBuzz_Buzz27_InMotionAudio_Arc.wav"
AMRADIO="Sonic Bat - Vintage Radio/SBvr_AM EQ Sweeping 002.wav"
BRAAM_B="Jake Fielding - Cinematic Horn Braams/DSGNBram____Cinematic Horn Braam, Epic, Cinematic, Dark, Instrument, Huge-67.wav"
GUSTS="The Noisery - City Rain/WINDTonl_Wind Strong Gusts Hurricane Vents Rattle 06_The Noisery_City Rain.wav"
# trailer booms: the hit at 0.25 s, cut from 0.24
BOOM_A="Federico Soler - Effective Trailer Booms Vol. 2/EffectiveTrailer_Booms_Vol2_011.wav"
BOOM_B="Federico Soler - Effective Trailer Booms Vol. 2/EffectiveTrailer_Booms_Vol2_075.wav"
BOOM_C="Federico Soler - Effective Trailer Booms Vol. 2/EffectiveTrailer_Booms_Vol2_214.wav"
# interior thunder: rolls building from 2.5 s, bangs at 5.45 6.30 6.55 7.15 7.35 8.95 (calm 5.5-6.2)
RUMBLE="Jake Fielding - Interior Wind Rain and Storms/THUN_Interior Thunder Rumble_JF_INT Storm_01.wav"
# metal: a low thud (at 0.03), a bowed screech (loud 1.8-3.2), a long scrape (loud 1.2-2.6)
METALTHUD="The Noisery - Moaning Metal/DSGNImpt_Metal Hit Thud Thump Low Ring Geofon 1_The Noisery_Moaning Metal.wav"
METALBOW="The Noisery - Moaning Metal/DSGNTonl_Designed Metal Bowed Screech Tonal Reverb 7_The Noisery_Moaning Metal.wav"
METALSCRAPE="The Noisery - Moaning Metal/DSGNTonl_Metal Scrape Low Tonal LFE 4_The Noisery_Moaning Metal.wav"
# the ice: a block snapping (snaps at 0.60, 1.12-1.24, 1.87); a fissure (0.31, then dense to 1.4); a block crushed (0.33, its main
# crunch 0.8-1.4); an ice field cracking up (dense 19-42 s); a freeze shattering (from 0.18); dry ice squealing
ICESNAP="Alexander Kopeikin - 100 kHz Designed Ice/ice, crack, ice block snapping-001.wav"
FISSURE="Alexander Kopeikin - 100 kHz Designed Ice/ice, surface cracking, fissure, fast, hard-003.wav"
ICECRUSH="Alexander Kopeikin - 100 kHz Designed Ice/ice, block of ice crushed, heavy-015.wav"
ICEFIELD="Alexander Kopeikin - 100 kHz Designed Ice/ice, movement, ice drift, ice field cracking up, initial, wide-001.wav"
SHATTER="Epic Stock Media - Tower Defense Game/ICEBrk_Skill Freeze Whoosh Break Impact Layered Movement Shatter 03_ESM_TDG.wav"
ICESQUEAL="Epic Stock Media - HD Game Materials/ICEFric_Dry Ice High Metal Squeal Groan Bright Squeak Dissonant Short 13_ESM_HDGM.wav"
# explosions: near fireworks (2.64, 6.60, 9.10, 16.48: one clean blast each) and real far ones (108.76, 216.60, 267.20)
FIREWORKS="Ivo Vicic - Fireworks FX/13 Fireworks_powerful explosions_multiples in a row_near.wav"
DISTANT="Sonic Bat - Fireworks Ambience/SBfa_Distant Fireworks 005.wav"
# a thunder clap at 4.40 with its long tail
CLAP="Epic Stock Media - Public Spaces - Storms Lakes Parks and Rural Nature Exteriors/STORM_Texas Rain Thunder Initial Crash Boom Storm 01 Clap Lightning_ESM_CPS.wav"
# water put on a fire: the hiss at 2.33 and 3.25
FIREOUT="Ivo Vicic - Campfire - Bonfire FX/42 Campfire, Putting Out Fire, Water from Bottle, Variation, Close.wav"
# a truck passing (rising to 1.4 s, loud to 3.6 s)
FREIGHT="SoundBits - Pass-By - Trains, Trucks & Cars 2/VEHFrght_Freight Truck Pass By 22_SNDBTS_PB-TTC2.wav"
# water: a deep hit (0.03), a slap (0.14), a wave on pebbles (75.25)
DEEPHIT="Epic Stock Media - Elemental Mutation Whooshes and Impacts/WATRImpt_Impact Water Deep Submerge Bubble Drown Ship Hit 05_ESM_EMWI.wav"
WATERHIT="344 Audio - Elemental Palette Designed Vol. 1/WATRMisc_Water, Liquid Impact, Bubble, Sci Fi, Hit 04_344 Audio_Elemental Palette Designed Vol 1.wav"
WAVES="Just Sound Effects - Rocky Coast of Norway/WATRWave_Medium Waves at Pebble Beach_JSE_RCoN_Stereo.wav"
# steady: a deep hum, a death whistle's drone, small bells and metal taps
DEEPHUM="Jake Fielding - Fridge Hums Vol.2/MACHAppl_Deep Fridge Hum, Buzz, Electric Tone, Deep_Jake Fielding_Fridge Hums Pt2.wav"
DEATHDRONE="InMotionAudio - The Death Whistle/CREAEthr_Aztec Death Whistle Drone_05_IMA_Death Whistle Samples.wav"
SHIMMER="Epic Stock Media - Strange Game Ambient Loops 3/MAGShim_Shimmer Loop Small Bell Metal Taps_ESM_SGA3.wav"
# wind: a storm in a garden (steady 40-70 s), a gale in a chimney (steady 27-60 s)
GARDEN="InMotionAudio - Back Garden Storm/STORM_StormAmbience11_InMotionAudio_BackGardenStorm.wav"
CHIMNEY="InMotionAudio - Chimney Wind/WINDInt_ChimneyWind05_InMotionAudio_ChimneyWind.wav"

# ---- The mix (SA-04A's, as make_jumbo_film.sh has it) ------------------------------------------
# each distinct cut is one input, split to every layer that uses it; the graph goes through a file (Windows' command line
# is too short for it otherwise). mixdown <out wav> <length s>: LAYERS mixed, then emptied for the next track.
mixdown() {
  local outwav="$1" len="$2"
  local args=() graph="" layers="" labels="" n=0 m=0 spec file start dur gain at filt path key i u norm fadeout delay splits end
  local -A input uses
  for spec in "${LAYERS[@]}"; do
    IFS='~' read -r file start dur gain at filt <<< "$spec"
    case $file in /*|?:*) path=$file ;; *) path="$LIB/$file" ;; esac
    [ -f "$path" ] || { echo "no source $path" >&2; exit 1; }
    command -v cygpath >/dev/null && path=$(cygpath -w "$path")
    key="$path|$start|$dur"
    if [ -z "${input[$key]:-}" ]; then
      input[$key]=$m; uses[$m]=0; m=$((m + 1))
      args+=(-ss "$start" -t "$dur" -i "$path")
    fi
    i=${input[$key]}; u=${uses[$i]}; uses[$i]=$((u + 1))
    level "$path" "$start" "$dur"
    # SOURCES=<file>: every layer written as a row of art/sounds/sources.md's table (added 2026-12-18)
    if [ -n "${SOURCES:-}" ]; then
      case $file in "$OURS"/*) file="(ours: ${file##*/})" ;; esac
      printf '| %s | %s | %s | %s | %s | %s | %s |\n' "$TRACK" "$file" "$start" "$dur" "$gain" "$at" "${filt//|/\\|}" >> "$SOURCES"
    fi
    norm=$(awk -v l="$LEVEL" -v g="$gain" 'BEGIN{printf "%.2f", -20 - l + g}')
    fadeout=$(awk -v d="$dur" 'BEGIN{printf "%.3f", d - 0.012}')
    delay=$(awk -v a="$at" 'BEGIN{printf "%d", a * 1000 + 0.5}')
    layers+="[c${i}_$u]afade=t=in:d=0.004,afade=t=out:st=$fadeout:d=0.012${filt:+,$filt},volume=${norm}dB,aformat=channel_layouts=stereo,adelay=delays=$delay:all=1[l$n];"
    labels+="[l$n]"; n=$((n + 1))
  done
  for ((i = 0; i < m; i++)); do
    splits=""; for ((u = 0; u < uses[$i]; u++)); do splits+="[c${i}_$u]"; done
    graph+="[$i:a]aformat=sample_fmts=fltp:channel_layouts=stereo,aresample=$SR,asetpts=N/SR/TB,asplit=${uses[$i]}$splits;"
  done
  end=$(awk -v l="$len" -v r=$SR 'BEGIN{printf "%d", l * r}')
  graph+="$layers${labels}amix=inputs=$n:normalize=0:duration=longest,asetpts=N/SR/TB,highpass=f=25,"
  graph+="apad=whole_dur=$len,atrim=end_sample=$end[out]"
  printf '%s' "$graph" > "$TMP/graph.txt"
  ff "${args[@]}" -/filter_complex "$TMP/graph.txt" -map "[out]" -c:a pcm_f32le "$outwav"
  MIXED="$n layers, $m cuts"
  LAYERS=()
}

# truepeak <file>: its true peak (dBTP, 4x oversampled by ebur128)
truepeak() { ffmpeg -hide_banner -nostats -i "$1" -af ebur128=peak=true -f null - 2>&1 | awk '/^ *Peak:/{v=$2} END{print v}'; }
# vorbis <in wav> <out ogg> [filters]: encoded as SA-04A's (Vorbis q5); added here (2026-12-18): the limiter holds the
# samples at 0.89 but the peaks between them and the encoder's own overshoot went over -1 dBTP (up to +0.1 in the first
# render), so the file is turned down by what it is over and encoded again, up to three times
vorbis() {
  local d=0 tp k
  for k in 1 2 3 4; do
    # 2026-12-18 (Fable, sounds, review): without the tags ffmpeg copies from the first input (a library file's comment, encoded_by,
    # date): only the encoder's own tag is left
    ff -i "$1" -af "${3:+$3,}volume=${d}dB" -ar $SR -map_metadata -1 -map_metadata:s:a -1 -c:a libvorbis -q:a 5 "$2"
    tp=$(truepeak "$2")
    awk -v t="$tp" 'BEGIN{exit !(t > -1.05)}' || return 0
    d=$(awk -v d="$d" -v t="$tp" 'BEGIN{printf "%.2f", d - (t + 1.15)}')
  done
}

# finish <mix wav> <film wav>: to its level (-16 LUFS over the film; its hits stand ~10 dB over its beds), peaks held
# under -1 dB. 2026-12-18 (Fable, sounds, E): SA-04A's single pass left JuMBO's films at -16.2/-16.7 after the limiter, and
# vorbis() then took another ~1 dB off for the true peak (-17.2/-17.6 shipped). So: the limiter's ceiling 0.84 (-1.5 dBFS,
# room for the peaks between samples and the encoder), and the gain set again from what came out of the limiter, up to
# three times, until the film measures -16 within 0.15. [limit]: another ceiling (2026-12-18, review: the pass film's wav
# came out at -0.1 dBTP with 0.84, so vorbis() turned it down 0.6 dB to -16.7 LUFS; it is finished at 0.80)
finish() {
  local gain i k lim=${3:-0.84}
  gain=$(awk -v i="$(loudness "$1")" 'BEGIN{printf "%.2f", -16 - i}')
  for k in 1 2 3; do
    ff -i "$1" -af "volume=${gain}dB,alimiter=limit=$lim:attack=3:release=80:level=0" -c:a pcm_f32le "$2"
    i=$(loudness "$2")
    awk -v i="$i" 'BEGIN{exit !(i > -16.15 && i < -15.85)}' && return 0
    gain=$(awk -v g="$gain" -v i="$i" 'BEGIN{printf "%.2f", g + (-16 - i)}')
  done
}

# cut <name> <from s> <length s> <LUFS> [filters]: one of the world's sounds (mono) out of $SRC. As make_jumbo_film.sh's, with a
# second and third gain pass for what the limiter took (as the CME's recipe), by up to 3 dB each
cut() {
  ff -ss "$2" -t "$3" -i "$SRC" -af "aformat=channel_layouts=mono${5:+,$5}" -c:a pcm_f32le "$TMP/$1.wav"
  local g i pass; g=$(awk -v t="$4" -v i="$(loudness "$TMP/$1.wav")" 'BEGIN{printf "%.2f", t - i}')
  for pass in 1 2 3; do
    ff -i "$TMP/$1.wav" -af "volume=${g}dB,alimiter=limit=0.84:attack=3:release=80:level=0" -c:a pcm_f32le "$TMP/$1.lim.wav"
    i=$(loudness "$TMP/$1.lim.wav")
    awk -v t="$4" -v i="$i" 'BEGIN{exit !(t - i > 0.3)}' || break
    g=$(awk -v g="$g" -v t="$4" -v i="$i" 'BEGIN{d = t - i; if (d > 3) d = 3; printf "%.2f", g + d}')
  done
  vorbis "$TMP/$1.lim.wav" "$OUT/$1.ogg"
  printf '%-18s %6s LUFS (aimed %s)  %5s dBTP  %ss\n' "$1" "$(loudness "$OUT/$1.ogg")" "$4" "$(truepeak "$OUT/$1.ogg")" "$3"
}
# one <name> <length s> <LUFS> [filters]: the layers laid since the last one, mixed into one of the world's sounds
one() {
  TRACK=$1; mixdown "$TMP/one.wav" "$2"
  SRC="$TMP/one.wav"
  cut "$1" 0 "$2" "$3" "${4:-}"
}

# ---- What the film and the world share: one recipe for one thing. <at s> <dB> -----------------------------------------
# a single crack of the ice world, the snap on its first instant (the old one was cut from the file's start: its snap came a whole
# second late, so the last cracks before the break-up were heard after it), a thunder roll under it. crack <1..3> <at> <dB>
crack() {
  case $1 in
    1) L "$ICESNAP" 0.60 0.9 "$3" "$2" "$(rate 0.55),lowpass=f=2600" ;;
    2) L "$ICESNAP" 1.86 0.45 "$3" "$2" "$(rate 0.5),lowpass=f=2600"
       L "$FISSURE" 0.31 0.5 "$(calc "$3 - 5")" "$2" "$(rate 0.5),lowpass=f=2200" ;;
    3) L "$ICESNAP" 1.12 0.6 "$3" "$2" "$(rate 0.6),lowpass=f=2600" ;;
  esac
  L "$RUMBLE" 6.55 2.0 "$(calc "$3 - 10")" "$(calc "$2 + 0.1")" "$(rate 0.8),lowpass=f=450,afade=t=out:st=1.2:d=1.2"
}
# the ice world groaning under the pull, four different cuts. groan <1..4> <at> <dB> [pitch] [length s]
groan() {
  local k=${4:-1.0} len=${5:-5.0} end
  end="atrim=0:$len,afade=t=out:st=$(calc "$len * 0.7"):d=$(calc "$len * 0.3")"
  case $1 in
    1) L "$ICEFIELD" 33.9 2.6 "$3" "$2" "$(rate "$(calc "0.5 * $k")"),lowpass=f=1800,afade=t=in:d=0.5,$end"
       L "$METALBOW" 1.5 2.4 "$(calc "$3 - 8")" "$(calc "$2 + 0.2")" "$(rate "$(calc "0.5 * $k")"),lowpass=f=1200,afade=t=in:d=0.4,$end" ;;
    2) L "$ICEFIELD" 24.0 2.4 "$3" "$2" "$(rate "$(calc "0.45 * $k")"),lowpass=f=1600,afade=t=in:d=0.5,$end"
       L "$METALSCRAPE" 0.8 2.2 "$(calc "$3 - 4")" "$2" "$(rate "$(calc "0.5 * $k")"),lowpass=f=1000,afade=t=in:d=0.3,$end" ;;
    3) L "$METALSCRAPE" 1.0 2.0 "$3" "$2" "$(rate "$(calc "0.42 * $k")"),lowpass=f=1100,afade=t=in:d=0.4,$end"
       L "$ICESQUEAL" 0 2.0 "$(calc "$3 - 9")" "$(calc "$2 + 0.4")" "$(rate "$(calc "0.35 * $k")"),lowpass=f=900,afade=t=in:d=0.5,$end" ;;
    4) L "$METALBOW" 1.7 2.2 "$(calc "$3 - 3")" "$2" "$(rate "$(calc "0.42 * $k")"),lowpass=f=1100,afade=t=in:d=0.4,$end"
       L "$ICEFIELD" 53.0 2.4 "$3" "$2" "$(rate "$(calc "0.5 * $k")"),lowpass=f=1500,afade=t=in:d=0.5,$end" ;;
  esac
}
# the break-up: a hard crack on the instant, a deep blast, the ice field shattering outward after it. burst <at> <dB>
burst() {
  L "$ICESNAP" 0.60 1.0 "$(calc "$2 + 0")" "$1" "$(rate 0.45)"
  L "$FISSURE" 0.31 2.5 "$(calc "$2 + 0")" "$1" "$(rate 0.5),lowpass=f=6000"
  L "$BOOM_C" 0.24 4.5 "$(calc "$2 + 2")" "$1" "volume='exp(-0.7*t)':eval=frame,afade=t=out:st=2.5:d=2.0"
  L "$FIREWORKS" 9.09 0.95 "$(calc "$2 - 2")" "$1" "$(rate 0.4)"
  L "$SHATTER" 0.18 1.5 "$(calc "$2 - 6")" "$1" "$(rate 0.6)"
  L "$CLAP" 4.39 5.0 "$(calc "$2 - 4")" "$(calc "$1 + 0.1")" "lowpass=f=900,volume='exp(-0.3*t)':eval=frame"
  L "$ICEFIELD" 26.35 3.0 "$(calc "$2 - 5")" "$(calc "$1 + 0.15")" "$(rate 0.6),volume='exp(-0.5*t)':eval=frame,afade=t=out:st=2.5:d=2.5"
}
# the main piece coming down: 1.4 s, growing to its end, where the hush cuts it off. fall <at> <dB>
fall() {
  L "$FREIGHT" 0.4 0.98 "$2" "$1" "$(rate 0.7),$(up 1.4)"
  L "$FIREWHOOSH" 0 0.8 "$(calc "$2 - 3")" "$1" "$(rate 0.571),$(up 1.4)"
  L "$BLASTOFF" 3 1.12 "$(calc "$2 - 2")" "$1" "$(rate 0.8),lowpass=f=2500,$(up 1.4)"
  L "$RUMBLE" 5.5 0.74 "$(calc "$2 - 2")" "$1" "$(rate 0.53),lowpass=f=200,$(rise 1.4)"
}
# the breath in: 0.65 s, ending on what it leads to. breath <at> <dB>
breath() {
  L "$FIREWHOOSH" 0 0.65 "$2" "$1" "areverse,$(up 0.65)"
  L "$BOOM_A" 0.24 0.6 "$(calc "$2 - 1")" "$(calc "$1 + 0.05")" "areverse,$(up 0.6)"
}
# the roar rising into the break-up: 2.45 s, cut dead just before it. buildup <at> <dB>
buildup() {
  L "$RUMBLE" 5.5 2.45 "$2" "$1" "$(rise 2.45)"
  L "$STORM" 30 2.45 "$(calc "$2 - 5")" "$1" "highpass=f=200,$(up 2.45)"
  L "$ICEFIELD" 30 1.47 "$(calc "$2 - 2")" "$1" "$(rate 0.6),$(rise 2.45)"
  L "$BOOM_C" 0.24 1.6 "$(calc "$2 + 0")" "$(calc "$1 + 0.85")" "areverse,$(up 1.6)"
}

if want film; then
# ====================================================================================================================
# THE FILM (roche_film.ogg, 57.0 s)
# ====================================================================================================================

# ---- 1. The press and the uplink (0-2.25): SA-04A's section 1 (4 dB lower, as section 2: this film is quieter
# after it than that one), its hum held on to the leaving ------------------------
L "$PINGDOWN" 0 0.8 -9 0.35 "highpass=f=300"
L "$READOUT" 0 1.5 -11 0.45 "highpass=f=500,afade=t=out:st=1.0:d=0.5"
L "$REACTOR" 5 2.7 -11 0.1 "lowpass=f=2400,afade=t=in:d=0.4,afade=t=out:st=1.9:d=0.8"
L "$BUZZ" 1 2.2 -21 0.2 "highpass=f=1500,afade=t=in:d=0.2,afade=t=out:st=1.6:d=0.6,$(pan -0.4)"

# ---- 2. Lift-off through the clouds (2.25-3.7), the white punch, the cut to orbit at 3.7: SA-04A's section 2, 0.7 s later ----
L "$BLASTOFF" 4 1.38 -2 2.32 "$(rise 1.38),highpass=f=40"
L "$STORM" 30 1.38 -5 2.32 "$(rise 1.38),highpass=f=250"
L "$WINDRUSH" 0 1.0 -10 2.7 "$(rate 0.85),$(up 1.0)"
L "$CUTSWEEP" 0 1.0 -9 2.7 "highpass=f=120"
L "$DEBRIS" 0.25 1.3 -8 3.63 "$(pan 0.2)"
L "$DROP_FAST" 0 2.0 -9 3.65
L "$FIREWHOOSH" 0.4 1.0 -15 3.6 "$(rate 0.6),lowpass=f=1200"

# ---- 3. Space (3.7-28.4): the family's orbit bed (the ship's room, the industrial drone, the deep hum), a cold drone for the ice
# world from 5.0 (the death whistle's, slowed: JuMBO's voice, higher and thinner), all of it 5 dB up from 16 to 28 and gone for
# the breath. Over the ice: groans far below and small snaps -----------------------------------------------------------
L "$ASTRAL" 0 2.6 -6 3.7 "afade=t=in:d=0.3,afade=t=out:st=1.6:d=0.5"
L "$AMRADIO" 20 2.0 -19 3.85 "highpass=f=400,lowpass=f=3200,afade=t=in:d=0.4,afade=t=out:st=1.2:d=0.8,$(pan 0.5)"
BED="volume='pow(10,0.25*min(max((t-12.3)/12,0),1))':eval=frame"
L "$SHIPROOM" 12 24.7 -15 3.7 "lowpass=f=1200,$BED,afade=t=in:d=0.8,afade=t=out:st=24.0:d=0.6"
L "$DEEPHUM" 30 24.7 -13 3.7 "lowpass=f=300,$BED,afade=t=in:d=2.0,afade=t=out:st=24.0:d=0.6"
L "$INDUSTRIAL" 4 12.6 -11 3.7 "$(rate 0.8),lowpass=f=700,afade=t=in:d=0.5,afade=t=out:st=13.0:d=2.5"
L "$INDUSTRIAL" 4 10.0 -8 16.0 "$(rate 0.8),lowpass=f=700,afade=t=in:d=2.5,afade=t=out:st=11.7:d=0.6"
L "$DEATHDRONE" 0 9.0 -10 5.0 "$(rate 0.55),lowpass=f=800,afade=t=in:d=2.0,afade=t=out:st=14.0:d=2.0"
L "$SWEEPSLIDE" 0 0.5 -16 5.5 "$(rate 0.45)"
L "$ICEFIELD" 34.0 1.8 -9 6.4 "$(rate 0.4),lowpass=f=900,afade=t=in:d=1.0,afade=t=out:st=3.0:d=1.5,$(pan -0.3)"
L "$ICESNAP" 1.86 0.4 -14 7.6 "$(rate 0.6),lowpass=f=3000,$(pan 0.6)"
L "$ICEFIELD" 53.0 1.6 -10 8.6 "$(rate 0.4),lowpass=f=900,afade=t=in:d=0.8,afade=t=out:st=2.6:d=1.4,$(pan 0.4)"
L "$ICESNAP" 0.60 0.3 -15 9.4 "$(rate 0.7),lowpass=f=3000,$(pan -0.6)"
# up off the ice (10.25) into the title (11.4: SA-04A's title hit, colder: the boom, ice snapping, the horn lower)
L "$WINDRUSH" 0 1.0 -7 9.75 "$(rate 0.6),$(up 1.67)"
L "$CUTSWEEP" 0 1.0 -12 10.4 "highpass=f=120"
L "$BOOM_C" 0.24 4.2 -1 11.4 "afade=t=out:st=2.4:d=1.8"
L "$ICESNAP" 0.60 0.8 -5 11.4 "$(rate 0.45),lowpass=f=4000"
L "$BRAAM_B" 0 3.8 -7 11.44 "$(rate 0.9),afade=t=out:st=2.4:d=1.6"
L "$ICESQUEAL" 0 2.0 -15 13.0 "$(rate 0.35),lowpass=f=900,afade=t=in:d=0.8,afade=t=out:st=3.5:d=2.0,$(pan 0.4)"
L "$SWEEPSLIDE" 0 0.5 -16 15.3 "$(rate 0.45)"
# the limit's line (16.0), its edge touching it (17.6: a strain and a snap), the cracks lighting (18.0), its centre across it
# (18.6, the caption: a deep crack and a boom)
L "$PINGDOWN" 0 0.8 -13 16.1 "$(rate 0.6),highpass=f=200"
L "$ICESQUEAL" 0 1.2 -12 17.1 "$(rate 0.5),lowpass=f=2000,$(up 1.2),afade=t=out:st=2.0:d=0.4"
L "$ICESNAP" 0.60 0.3 -8 17.6 "$(rate 0.7),lowpass=f=3500,$(pan -0.3)"
L "$ICESNAP" 1.86 0.4 -7 18.02 "$(rate 0.65),lowpass=f=3500,$(pan 0.4)"
L "$ICESNAP" 1.12 0.4 -7 18.28 "$(rate 0.6),lowpass=f=3500,$(pan -0.2)"
crack 1 18.6 -7
L "$BOOM_B" 0.24 3.0 -7 18.6 "lowpass=f=900,afade=t=out:st=1.2:d=1.8"
L "$DROP_SLOW" 0 3.0 -11 18.6 "lowpass=f=300,afade=t=out:st=1.8:d=1.2"

# ---- 4. Pulled long (19.5-28.5): a groan every 1.8 s, each higher than the last; the shot 21.0; the geysers from 21.6 (steam, far
# to Earth's side); from 24.0 the plates coming loose: cracks closing in from half a second apart to an eighth, left and right; the
# roar rising from 25.55, all of it stopped at 28.0 (the breath, RochePlan.UNRAVEL - 10): only the air drawn in, then nothing for the last
# twentieth. Kept 6 dB and more under the break-up, or that would not be one ------------------------------------------------
groan 1 19.5 -9 0.85 3.0
groan 3 21.3 -9 0.95 3.0
groan 2 23.1 -9 1.0 3.0
groan 4 24.8 -9 1.1 2.6
groan 3 26.4 -9 1.3 1.6
L "$SWEEPSLIDE" 0 0.5 -16 20.8 "$(rate 0.45)"
for at in 21.6 23.5 25.4; do
  L "$FIREOUT" 2.30 1.55 -9 "$at" "$(rate 0.6),highpass=f=700,lowpass=f=4000,afade=t=in:d=0.5,afade=t=out:st=1.8:d=0.75,$(pan 0.5)"
done
k=0
for at in 24.0 24.5 24.96 25.38 25.76 26.1 26.4 26.67 26.91 27.12 27.3 27.46 27.6 27.73 27.85; do
  # three snaps in turn, faster and higher as they close in, from side to side
  case $((k % 3)) in 0) from=0.60 ;; 1) from=1.86 ;; *) from=1.12 ;; esac
  L "$ICESNAP" $from "$([ $k -gt 11 ] && echo 0.12 || echo 0.35)" "$(calc "-16 + $k * 0.45")" "$at" "$(rate "$(calc "0.5 + $k * 0.018")"),lowpass=f=4000,$(pan "$(calc "($k % 2 ? 1 : -1) * 0.5")")"
  k=$((k + 1))
done
L "$METALTHUD" 0.03 1.2 -12 24.0 "$(rate 0.5),lowpass=f=600"
L "$METALTHUD" 0.03 1.2 -12 25.76 "$(rate 0.5),lowpass=f=600"
L "$METALTHUD" 0.03 0.45 -12 27.12 "$(rate 0.55),lowpass=f=600"
buildup 25.55 -8
breath 27.8 -8

# ---- 5. TORN APART (28.5): the biggest sound of the film before the land; the tearing roar under it, the ice sliding away; then the
# ride with the debris (29.4-35.0): chunks passing close, left and right, thinning ---------------------------------------
burst 28.5 5
L "$DEBRIS" 0.36 1.4 -4 28.52 "$(rate 0.8),$(pan -0.6)"
L "$DEBRIS" 0.36 1.4 -5 28.66 "$(rate 0.7),$(pan 0.6)"
L "$DROP_SLOW" 0 4.5 -5 28.5 "lowpass=f=250,afade=t=out:st=2.5:d=2.0"
L "$OURS/roche_tear.ogg" 0 8.0 -6 28.55 "afade=t=out:st=5.0:d=3.0"
L "$ICEFIELD" 27.0 3.6 -11 29.4 "$(rate 0.6),afade=t=in:d=0.4,afade=t=out:st=3.0:d=3.0,$(pan -0.3)"
L "$ICEFIELD" 60.0 3.6 -12 30.0 "$(rate 0.75),afade=t=in:d=0.4,afade=t=out:st=2.6:d=2.2,$(pan 0.4)"
L "$FREIGHT" 0.6 2.4 -11 30.2 "$(rate 0.9),lowpass=f=1800,afade=t=out:st=1.9:d=0.7,$(pan -0.6)"
L "$WINDRUSH" 0 1.0 -9 31.7 "$(rate 0.7),lowpass=f=2500,$(pan 0.7)"
L "$FREIGHT" 0.6 2.0 -10 32.3 "$(rate 0.7),lowpass=f=1400,afade=t=out:st=2.0:d=0.8,$(pan 0.6)"
L "$WINDRUSH" 0 1.0 -11 34.0 "$(rate 0.55),lowpass=f=2000,$(pan -0.6)"
L "$ICESNAP" 0.60 0.3 -13 31.0 "$(rate 0.9),highpass=f=400,$(pan 0.5)"
L "$ICESNAP" 1.86 0.3 -14 32.9 "$(rate 1.0),highpass=f=400,$(pan -0.5)"
L "$SHIPROOM" 12 11.6 -13 29.2 "lowpass=f=1200,afade=t=in:d=1.0,afade=t=out:st=10.9:d=0.7"
L "$DEEPHUM" 90 11.6 -11 29.2 "lowpass=f=300,afade=t=in:d=1.0,afade=t=out:st=10.9:d=0.7"

# ---- 6. The ring (35.0-40.5): the roar thinned to small bells and metal taps, an octave down and as they are, a breath of glass,
# ice ticking all round; A NEW RING (36.2) a soft low hit ----------------------------------------------------------------
L "$SHIMMER" 5 3.6 -10 34.0 "$(rate 0.5),lowpass=f=6000,afade=t=in:d=2.0,afade=t=out:st=5.8:d=1.4"
L "$SHIMMER" 20 7.4 -14 34.6 "lowpass=f=9000,afade=t=in:d=2.0,afade=t=out:st=5.6:d=1.8"
L "$GLASSWHOOSH" 0 1.4 -12 35.0 "$(rate 0.5),afade=t=in:d=0.4,$(pan -0.3)"
L "$GLASSWHOOSH" 0 1.4 -14 38.0 "$(rate 0.45),afade=t=in:d=0.4,$(pan 0.4)"
L "$BOOM_B" 0.24 3.0 -10 36.2 "lowpass=f=600,afade=t=out:st=1.0:d=2.0"
L "$BRAAM_B" 0 3.0 -13 36.25 "$(rate 0.8),lowpass=f=1200,afade=t=in:d=0.2,afade=t=out:st=1.8:d=1.8"
k=0
for at in 35.4 36.0 36.9 37.4 38.1 38.5 39.2 39.6 40.0; do
  case $((k % 3)) in 0) from=1.86 ;; 1) from=0.60 ;; *) from=1.12 ;; esac
  L "$ICESNAP" $from 0.12 -14 "$at" "$(rate 1.5),highpass=f=1500,$(pan "$(calc "0.8 * sin($k * 1.4)")")"
  k=$((k + 1))
done

# ---- 7. Back on the land (40.5-48.4): open air (the garden storm, low), the ring's last chime as it closes (41.5), the first far
# pieces (42.0), then the barrage: far explosions and thunder, dull, 10 dB up to the hush, under the landings that are played live;
# the main piece coming from 47.0. All of it cut off at 48.4 ------------------------------------------------------------
L "$CUTSWEEP" 0 1.0 -9 39.5 "highpass=f=100"
L "$DROP_FAST" 0 2.0 -10 40.45
L "$GARDEN" 44 8.0 -9 40.4 "highpass=f=120,afade=t=in:d=0.4,afade=t=out:st=7.8:d=0.2"
L "$SHIMMER" 30 1.2 -16 41.3 "$(rate 0.5),lowpass=f=6000,afade=t=in:d=0.4,afade=t=out:st=1.0:d=1.4"
L "$DISTANT" 108.75 1.4 -8 42.0 "$(rate 0.6),lowpass=f=600,$(pan -0.5)"
L "$DISTANT" 267.19 1.2 -7 42.45 "$(rate 0.6),lowpass=f=600,$(pan 0.5)"
BARRAGE="volume='pow(10,0.5*(min(t/5.8,1)-1))':eval=frame"
L "$RUMBLE" 2.5 5.8 -5 42.6 "lowpass=f=500,$BARRAGE,afade=t=in:d=0.4,afade=t=out:st=5.7:d=0.1"
L "$DISTANT" 280 3.48 -5 42.6 "$(rate 0.6),lowpass=f=500,$BARRAGE,afade=t=out:st=5.7:d=0.1"
L "$DISTANT" 214 4.06 -6 42.6 "$(rate 0.7),lowpass=f=600,$BARRAGE,afade=t=out:st=5.7:d=0.1,$(pan 0.5)"
L "$DISTANT" 151 4.06 -6 42.6 "$(rate 0.7),lowpass=f=600,$BARRAGE,afade=t=out:st=5.7:d=0.1,$(pan -0.5)"
L "$SWEEPSLIDE" 0 0.5 -13 43.05 "$(rate 0.6)"
L "$SWEEPSLIDE" 0 0.5 -13 44.75 "$(rate 0.6)"
fall 47.0 -5

# ---- 8. The hush (48.4-49.0): only the breath in. The hit (49.0) is played live: under it here nothing but width: rubble to
# both sides and a long low roll ----------------------------------------------------------------------------------------
breath 48.35 -11
L "$DEBRIS" 0.36 1.4 -9 49.1 "$(rate 0.7),$(pan -0.8)"
L "$DEBRIS" 0.36 1.4 -9 49.25 "$(rate 0.6),$(pan 0.8)"
L "$RUMBLE" 6.0 6.0 -7 49.1 "lowpass=f=400,afade=t=out:st=2.0:d=4.0"

# ---- 9. After (50.0-57.0): the three runs of frost, each wider and softer; steam; a cold wind; all of it out with the picture
# (Adam of the CME's end: "too much", "too long": so it is low, and it is over with the film) ----------------------------
L "$OURS/roche_frost.ogg" 0 3.2 -8 50.0
L "$OURS/roche_frost.ogg" 0 3.2 -11 51.6 "$(rate 0.9),$(pan -0.5)"
L "$OURS/roche_frost.ogg" 0 3.2 -11 51.66 "$(rate 0.87),$(pan 0.5)"
L "$OURS/roche_frost.ogg" 0 3.2 -14 53.4 "$(rate 0.8),$(pan 0.8)"
L "$OURS/roche_frost.ogg" 0 3.2 -14 53.48 "$(rate 0.77),$(pan -0.8)"
L "$OURS/roche_steam.ogg" 0 3.5 -13 49.9
L "$CHIMNEY" 29 7.0 -14 50.0 "highpass=f=120,lowpass=f=2500,afade=t=in:d=1.5,afade=t=out:st=4.5:d=2.4"
L "$SWEEPSLIDE" 0 0.5 -17 50.8 "$(rate 0.5)"

TRACK=roche_film; mixdown "$TMP/mix.wav" "$LEN"
finish "$TMP/mix.wav" "$TMP/film.wav"
vorbis "$TMP/film.wav" "$OUT/roche_film.ogg"
printf '%-18s %6s LUFS  %5s dBTP  %ss  (%s)\n' roche_film "$(loudness "$OUT/roche_film.ogg")" "$(truepeak "$OUT/roche_film.ogg")" "$LEN" "$MIXED"
if [ -n "${KEEP:-}" ]; then mkdir -p "$KEEP"; cp "$TMP/film.wav" "$KEEP/roche_film.wav"; fi
fi

# ====================================================================================================================
# THE LANDINGS (mono): one sound a landing, its rubble and its steam mixed in (each landing started up to six before)
# ====================================================================================================================
# a piece: a blast, ice crushed, the ice field breaking, a thud, then the hiss. <n> <blast from> <its length> <ice field from>
hit() {
  want "roche_hit_$1" || return 0
  L "$FIREWORKS" "$2" "$3" 0 0 "$(rate 0.6),lowpass=f=1800"
  L "$ICECRUSH" 1.26 1.2 -3 0 "$(rate 0.8)"
  L "$ICEFIELD" "$4" 0.8 -5 0 "$(rate 0.9)"
  L "$METALTHUD" 0.03 1.4 -6 0 "$(rate 0.7),lowpass=f=700"
  L "$DEBRIS" 0.36 1.2 -12 0.05 "$(rate 0.9)"
  L "$FIREOUT" 2.30 1.6 -12 0.3 "highpass=f=1500,afade=t=in:d=0.2"
  one "roche_hit_$1" 2.6 -13 "highpass=f=35,volume='exp(-0.5*t)':eval=frame,afade=t=out:st=1.8:d=0.8"
}
hit 1 2.632 1.3 23.50
hit 2 6.592 1.3 26.37
hit 3 9.092 0.95 28.06
hit 4 16.472 0.55 29.66
# a heavy piece: a trailer boom, a fissure (without its second crack at 1.73: it would sound like another landing), a deeper crunch,
# rubble, thunder. <n> <boom> <the fissure's rate> <how fast the boom dies: two of the three hold for seconds>
heavy() {
  want "roche_hit_heavy_$1" || return 0
  L "$2" 0.24 4.5 0 0 "volume='exp(-$4*t)':eval=frame,afade=t=out:st=2.5:d=2.0"
  L "$FISSURE" 0.31 1.35 -2 0 "$(rate "$3"),lowpass=f=5000"
  L "$ICECRUSH" 1.26 1.6 -3 0 "$(rate 0.55)"
  L "$DEBRIS" 0.36 1.5 -7 0.05 "$(rate 0.7)"
  L "$RUMBLE" 6.0 4.8 -7 0.1 "lowpass=f=500"
  L "$FIREOUT" 2.30 2.2 -14 0.6 "$(rate 0.8),highpass=f=1500,afade=t=in:d=0.3"
  one "roche_hit_heavy_$1" 5.0 -11.5 "highpass=f=30,volume='exp(-0.5*t)':eval=frame,afade=t=out:st=3.5:d=1.5"
}
heavy 1 "$BOOM_A" 0.6 0.7
heavy 2 "$BOOM_B" 0.52 0.0
heavy 3 "$BOOM_C" 0.68 0.8
# far off: real far explosions, dull, a roll of thunder under them (levelled as the near ones: the code sets how far they sound)
far() {
  want "roche_hit_far_$1" || return 0
  L "$DISTANT" "$2" "$3" 0 0 "$(rate 0.7),lowpass=f=600"
  L "$RUMBLE" "$4" 2.8 -8 0.05 "lowpass=f=300,afade=t=in:d=0.1"
  one "roche_hit_far_$1" 3.0 -15 "highpass=f=35,volume='exp(-0.4*t)':eval=frame,afade=t=out:st=2.0:d=1.0"
}
far 1 108.75 2.0 6.0
far 2 216.59 0.95 6.8
far 3 267.19 1.8 7.4
# in water: the slap, the deep hit under it, a wave thrown up and falling back, the hiss
splash() {
  want "roche_splash_$1" || return 0
  L "$WATERHIT" 0.13 1.0 0 0 "$(rate "$2")"
  L "$DEEPHIT" 0.03 1.8 -2 0 "$(rate 0.6)"
  L "$FIREWORKS" 6.592 1.0 -7 0 "$(rate 0.5),lowpass=f=700"
  L "$WAVES" "$3" 2.0 -1 0.05 "$(rate 0.7),afade=t=out:st=1.8:d=1.0"
  L "$FIREOUT" 2.30 2.2 -6 0.2 "$(rate 0.8),highpass=f=900,afade=t=in:d=0.2"
  one "roche_splash_$1" 3.0 -14 "highpass=f=35,volume='exp(-0.35*t)':eval=frame,afade=t=out:st=2.0:d=1.0"
}
splash 1 0.5 75.2
splash 2 0.42 75.6
# a burning piece coming down: 1.25 s, growing to its landing, where it ends (started 24 ticks before it)
if want roche_whistle_1; then
  L "$FIREWHOOSH" 0 0.85 0 0 "$(rate 0.68),$(up 1.25)"
  L "$WINDRUSH" 0 1.0 -3 0 "$(rate 0.8),highpass=f=600,$(up 1.25)"
  one roche_whistle_1 1.25 -15 "afade=t=out:st=1.2:d=0.05"
fi
if want roche_whistle_2; then
  L "$FREIGHT" 0.5 1.5 0 0 "$(rate 1.2),highpass=f=500,$(up 1.25)"
  L "$FIREWHOOSH" 0 0.75 -4 0 "$(rate 0.6),$(up 1.25)"
  one roche_whistle_2 1.25 -15 "afade=t=out:st=1.2:d=0.05"
fi
if want roche_whistle_3; then
  L "$BLASTOFF" 3 1.25 0 0 "highpass=f=700,$(up 1.25)"
  L "$WINDRUSH" 0 1.0 -2 0 "$(rate 0.8),highpass=f=400,$(up 1.25)"
  L "$GLASSWHOOSH" 0 1.25 -10 0 "$(up 1.25)"
  one roche_whistle_3 1.25 -15 "afade=t=out:st=1.2:d=0.05"
fi
# the main hit from far off: today's own hit (untouched), its highs gone
if want roche_impact_far; then
  L "$OURS/roche_impact.ogg" 0 8.0 0 0 "lowpass=f=500,lowpass=f=900"
  one roche_impact_far 8.0 -14 "afade=t=out:st=5.5:d=2.5"
fi

# ====================================================================================================================
# THE SKY (mono), for everyone without the film
# ====================================================================================================================
if want roche_hum; then   # HUM and three times more, each laid over the end of the last: the ice world, far off, more felt than heard
  L "$DEEPHUM" 30 7.0 0 0 "lowpass=f=400"
  L "$SHIPROOM" 12 7.0 -4 0 "lowpass=f=500"
  L "$DEATHDRONE" 0 3.6 -8 0 "$(rate 0.5),lowpass=f=700"
  one roche_hum 7.0 -19 "afade=t=in:d=1.5:curve=qsin,afade=t=out:st=5.5:d=1.5:curve=qsin"
fi
for n in 1 2 3 4; do if want "roche_groan_$n"; then   # pulled long
  groan "$n" 0 0
  one "roche_groan_$n" 5.0 -16 "afade=t=in:d=0.3,afade=t=out:st=3.8:d=1.2"
fi; done
for n in 1 2 3; do if want "roche_crack_$n"; then   # one crack, on its instant
  crack "$n" 0 0
  one "roche_crack_$n" 2.6 -15 "afade=t=out:st=1.6:d=1.0"
fi; done
if want roche_rumble; then   # under the stretch, 5 s
  L "$RUMBLE" 4.5 5.0 0 0 "lowpass=f=700"
  L "$ICEFIELD" 40 2.5 -6 0 "$(rate 0.5),lowpass=f=600"
  L "$DROP_SLOW" 1.0 4.5 -10 0 "lowpass=f=150"
  one roche_rumble 5.0 -17 "afade=t=in:d=0.8,afade=t=out:st=3.5:d=1.5"
fi
if want roche_buildup; then   # UNRAVEL - 60, to the breath before it: the roar into the break-up
  buildup 0 0
  one roche_buildup 2.45 -15 "afade=t=in:d=0.2,afade=t=out:st=2.4:d=0.05"
fi
if want roche_inhale; then   # 13 ticks before the break-up and before the hit
  breath 0 0
  one roche_inhale 0.65 -17
fi
if want roche_burst; then   # UNRAVEL: just under the main hit
  burst 0 0
  one roche_burst 6.0 -12 "highpass=f=28,volume='exp(-0.3*t)':eval=frame,afade=t=out:st=4.0:d=2.0"
fi
if want roche_ring; then   # the ring closing: small bells and metal taps, glass, ice ticking
  L "$SHIMMER" 5 3.0 0 0 "$(rate 0.5),lowpass=f=6000"
  L "$SHIMMER" 20 6.0 -5 0 "lowpass=f=9000"
  L "$GLASSWHOOSH" 0 1.4 -9 0.4 "$(rate 0.5)"
  L "$ICESNAP" 1.86 0.12 -11 1.8 "$(rate 1.5),highpass=f=1500"
  L "$ICESNAP" 0.60 0.12 -13 3.4 "$(rate 1.7),highpass=f=1500"
  one roche_ring 6.0 -18 "afade=t=in:d=1.0,afade=t=out:st=4.2:d=1.8"
fi
if want roche_fall; then   # IMPACT - 40: the main piece coming, to the hush
  fall 0 0
  one roche_fall 1.4 -14 "afade=t=out:st=1.37:d=0.03"
fi
if want roche_shard; then   # a Ring Shard, now and then: a tick of ice, a trace of a bell
  L "$ICESNAP" 1.86 0.15 0 0 "$(rate 1.6),highpass=f=1200"
  L "$SHIMMER" 12 0.8 -7 0 "$(rate 0.8),highpass=f=1500,afade=t=in:d=0.02,volume='exp(-4*t)':eval=frame"
  one roche_shard 0.9 -20 "afade=t=out:st=0.4:d=0.5"
fi

# ---- after the hit: a cold wind, one real recording in a seamless loop (JuMBO's loop()), stereo, streamed ----------------
loop() {
  local path="$LIB/$2"
  command -v cygpath >/dev/null && path=$(cygpath -w "$path")
  ff -ss "$3" -t "$(awk -v l="$4" -v x="$5" 'BEGIN{print l + x}')" -i "$path" \
    -filter_complex "[0:a]aformat=sample_fmts=fltp:channel_layouts=stereo,aresample=$SR${7:+,$7},asplit=3[a][b][c];[a]atrim=0:$5,asetpts=PTS-STARTPTS,afade=t=in:d=$5:curve=qsin[h];[b]atrim=$4,asetpts=PTS-STARTPTS,afade=t=out:st=0:d=$5:curve=qsin[t];[h][t]amix=inputs=2:normalize=0[x];[c]atrim=$5:$4,asetpts=PTS-STARTPTS[body];[x][body]concat=n=2:v=0:a=1[out]" \
    -map "[out]" -c:a pcm_f32le "$TMP/$1.wav"
  local g; g=$(awk -v t="$6" -v i="$(loudness "$TMP/$1.wav")" 'BEGIN{printf "%.2f", t - i}')
  vorbis "$TMP/$1.wav" "$OUT/$1.ogg" "volume=${g}dB,alimiter=limit=0.89:attack=3:release=80:level=0"
  printf '%-18s %6s LUFS  %5s dBTP  %ss (loop)\n' "$1" "$(loudness "$OUT/$1.ogg")" "$(truepeak "$OUT/$1.ogg")" "$4"
  if [ -n "${SOURCES:-}" ]; then
    printf '| %s | %s | %s | %s | %s | %s | %s |\n' "$1 (loop)" "$2" "$3" "$4 + $5 crossfaded" "to $6 LUFS" "-" "${7//|/\\|}" >> "$SOURCES"
  fi
}

if want roche_wind; then
  loop roche_wind "$CHIMNEY" 28.0 28.0 4.0 -26 "highpass=f=120,lowpass=f=2500"
fi
