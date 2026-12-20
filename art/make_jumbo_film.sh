#!/usr/bin/env bash
# SA-03B JuMBO's sounds (2026-12-18, Fable, sounds part E; Adam: "it needs a complete overhaul of the sfx and same with
# jumbo, use that audio library that was used for proxima A solar flare"). A copy of art/make_proxima_film.sh (its
# helpers and its mix and cut unchanged), with JuMBO's own sources, layers and lengths. Three tracks are mixed:
#  - jumbo_film.ogg (54.0 s, time 0 = the cast): the cast's film, shot by shot on JumboPlan / JumboStoryboard's ticks
#    (ticks / 20 = seconds), played by client/jumbo/JumboFx through client/StrikeMusic.film;
#  - jumbo_pass_film.ogg (23.0 s, time 0 = L pressed): LET IT PASS's film on JumboPass's ticks (JumboState.sincePass()),
#    played by client/jumbo/JumboPush the same way;
#  - a world track (never shipped): JuMBO's land sounds that are not one moment of a film (the wind, a tornado, a fissure
#    tearing open, the sea, the quake's rumbles, the remote's crackle and hum...), laid out one after the other with gaps.
# Every world sound (mono, placed in the world, for everyone else and for no-film play) is cut from one of these mixes as
# SA-04A's cut() does: the films' moments from the films, the rest from the world track.
# The cast film's moments, in seconds: press 0.35, lift-off 1.5, the cut to orbit 3.0 (white punch), JuMBO's drone 7.0,
# the marble 7.5, title card SA-03B JuMBO 8.0 to 13.5, the brake shot 14.5 (Earth's spin slowing from 19.0), back on the
# land 25.0 (punch), the sky lurches 27.2, THE SUN STOPS 29.0 (card), the sea drawing back 29.3, the wall shot 30.0, the
# crest 30.5, the surge 33.2, the hush 33.75, the wall hits 34.45 (stopped frame to 35.15), torn up 35.55, THE SPLIT 36.1
# (card, the film's impact frames), the blasts 34.5 37.9 40.0 42.4, the land splitting 38.2, the flung moon's own shot
# FLUNG PAST 38.9-41.5 (closest 39.5), the overload 37.0-44.0, the remote at its limit 41.5, the wind-up 43.0, TIME LOCK
# 44.0 (the beam; card 44.3; orbit 44.2-47.2), frozen to the end 54.0 (fading to black from 52.0).
# 2026-12-18 (Fable, round 5, S2): the clock of round 5's CONTRACT (JumboStoryboard ORBIT_MARBLE 150, TITLE_IN/OUT 160/270,
# ORBIT_BRAKE 290, JumboPlan.BRAKE 380, the new shot 778-830): Adam, after CME 7, "the very intro shot of the earth to scale
# lasts a little too long", "remove and maybe replace the sfx that plays right when 'its tides grip the earth' shot", "if u
# have to extend the shot a bit to show the earth slowing down", "make the moon flinging past earth visible ... i do wanna see
# it" and "also both the sfx for the wind dotn fit in". The shot 3/4 border and the title's cues 1.5 s earlier, the shot 5
# border's 1.5 s earlier, the metal pass and drag gone and one soft deep swell (a real wave, slowed) under the cut instead, the
# brake's cues 3.0 s earlier, the flung moon's pass on its own shot; the wind a seamless loop of one real storm recording,
# the gusts four real swells, the "Synthesized Nature" whip gone from everything.
# LET IT PASS's film: frozen 0, the space thaw 1.5, card TIME LOCK RELEASED 1.9, the clock's ticks 1.95-4.1 (JumboPass.
# steps), the colour back from 2.2, the wind-up 5.0, the held breath 8.25, the push 9.35, the wave over the Earth 11.4,
# JuMBO sent 15.4, the day 18.4 (card THE DAY TURNS AGAIN 19.0), the hand 21.8 (card JuMBO ON ITS WAY 21.9), the end 23.0.
#
# Usage: bash art/make_jumbo_film.sh [out dir]   (default: the mod's sounds folder)
# Needs ffmpeg (with libvorbis) and awk. SONNISS=<the bundle's files folder> to point elsewhere. SOURCES=<file>: the layers
# as rows for art/sounds/sources.md; KEEP=<dir>: the three mixes kept as wav (for measuring).
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
LIB="${SONNISS:-$HERE/../../sound library/sonniss gdc 2026/files}"
OUT=${1:-"$HERE/../src/main/resources/assets/shooting_star_addition/sounds"}
mkdir -p "$OUT"
[ -d "$LIB" ] || { echo "no Sonniss bundle at $LIB (set SONNISS)" >&2; exit 1; }
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
SR=44100
LEN=54.0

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
# synth <name> <seconds> <expression of t>: a sound made here (aevalsrc), usable as a source by its path "$TMP/<name>.wav"
synth() { ff -f lavfi -i "aevalsrc='$3':s=$SR:d=$2" -c:a pcm_f32le "$TMP/$1.wav"; }

# ---- The sources (paths in the bundle's files folder) -----------------------------------------------------------------
# SA-04A's (art/make_proxima_film.sh), the same files and the same cuts where they do the same job
BLASTOFF="344 Audio - Air Designed/AEROJet_Blast Off Clean_344 Audio_Air Designed.wav"
UFO="344 Audio - Air Designed/AEROJet_Unidentified Encounter_344 Audio_Air Designed.wav"
DROP_SLOW="344 Audio - Bass Drops & Downers Vol. 1/DSGNBass_Bass Drop & Downer Slow 10_344 Audio_Bass Drops & Downers.wav"
DROP_MED="344 Audio - Bass Drops & Downers Vol. 1/DSGNBass_Bass Drop & Downer Medium 04_344 Audio_Bass Drops & Downers.wav"
DROP_FAST="344 Audio - Bass Drops & Downers Vol. 1/DSGNBass_Bass Drop & Downer Fast 16_344 Audio_Bass Drops & Downers.wav"
JUMPDROP="344 Audio - Bass Drops & Downers Vol. 3/DSGNBass_Jump Start Drop 3_344 Audio_Bass Drops and Downers Vol 3.wav"
TONEDOWN="344 Audio - Bass Drops & Downers Vol. 3/DSGNBass_Tone Downer (Reverb)_344 Audio_Bass Drops and Downers Vol 3.wav"
WINDRUSH="344 Audio - Elemental Palette Designed Vol. 1/WINDDsgn_Wind, Rush, Whoosh, Long x5 01_344 Audio_Elemental Palette Designed Vol 1.wav"
METALPASS="344 Audio - Elemental Palette Designed Vol. 1/METLMisc_Metal, Slow Whoosh, Rattle, Pass By x4 01_344 Audio_Elemental Palette Designed Vol 1.wav"
STORM="344 Audio - Extreme Winds Vol. 1/WINDDsgn_EXT, Eye Of The Storm_344 Audio_Extreme Winds Vol 1.wav"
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
ELECHIT="Epic Stock Media - Elemental Mutation Whooshes and Impacts/ELECMisc_Impact Electric Tonal Deep Movement Motion Hiss Glitch 01_ESM_EMWI.wav"
FIREWHOOSH="Epic Stock Media - Elemental Mutation Whooshes and Impacts/FIREWhsh_Whoosh Fire Deep Growl Monster Saturated Crisp 03_ESM_EMWI.wav"
GLASSWHOOSH="Epic Stock Media - Elemental Mutation Whooshes and Impacts/GLASMvmt_Whoosh Glass Crystal Fragments Sharp Shards Dry 05_ESM_EMWI.wav"
REACTOR="Epic Stock Media - Strange Game Ambient Loops 3/DSGNSynth_Scifi Loop Ship Reactor Synth Layer Layered Saw Buzz_ESM_SGA3.wav"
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
# JuMBO's own (measured with envelope.js before cutting: where each one's hit or swell is, in the comments)
# (METALPASS above stays for LET IT PASS's film only: the cast film's metal pass by is gone, round 5)
# the giant's drone: a death whistle's drone, steady with slow swells, fundamental 54 Hz (19.3 s)
DEATHDRONE="InMotionAudio - The Death Whistle/CREAEthr_Aztec Death Whistle Drone_05_IMA_Death Whistle Samples.wav"
# a far moan: the second roar rises from 4.78 s, steady to ~11.9 s
HERBIVORE="344 Audio - Dinosaurs Vol. 2/ANMLRept_Large Herbivore Roar 01_344 Audio_Dinosaurs Vol 2.wav"
# the wind wall coming and the flung moon passing: a freight truck pass-by, rising to ~1.7 s, loudest 1.8-3.6 s, gone by 5.2 s
FREIGHT="SoundBits - Pass-By - Trains, Trucks & Cars 2/VEHFrght_Freight Truck Pass By 22_SNDBTS_PB-TTC2.wav"
# Earth's spin braking: a slow dark braam swelling to ~2.5 s, gone by 4 s
BRAAMSLOW="Cinematic Sound Design - Ultra Transitions & Impacts/Transition Braam Slow Dark Creepy.wav"
# the land splitting: ice cracking, its hit at 0.30 s (the cut starts 0.25), smaller cracks at 1.72 1.87 2.10 2.35 2.50
FISSURE="Alexander Kopeikin - 100 kHz Designed Ice/ice, surface cracking, fissure, fast, hard-003.wav"
# the time lock: an ice shatter, hit at 0.05 s
SHATTER="Epic Stock Media - Tower Defense Game/ICEBrk_Skill Freeze Whoosh Break Impact Layered Movement Shatter 03_ESM_TDG.wav"
# the land torn and grinding: an ice field cracking up, a dense crackle (onsets 12.10 13.58 14.33, 58.92 62.02)
ICEFIELD="Alexander Kopeikin - 100 kHz Designed Ice/ice, movement, ice drift, ice field cracking up, initial, wide-001.wav"
# the sea: waves on a pebble beach, a wave building from 73.0 s, loudest at 75.25 s
WAVES="Just Sound Effects - Rocky Coast of Norway/WATRWave_Medium Waves at Pebble Beach_JSE_RCoN_Stereo.wav"
# the frozen end: small bell and metal taps, a steady shimmer centred at 8 kHz (an octave down: 4 kHz)
SHIMMER="Epic Stock Media - Strange Game Ambient Loops 3/MAGShim_Shimmer Loop Small Bell Metal Taps_ESM_SGA3.wav"
# the clock's ticks as JuMBO's time comes back: a strong tick at 0.73 s (the cut starts 0.70)
CLOCK="344 Audio - Antique Clocks/CLOCKTick_You're Running Late _344 Audio_Antique Clocks.wav"
# (2026-12-18, round 5: METALBOX, the large metal box dragged under "its tides grip the Earth", is gone: Adam, "remove and
# maybe replace the sfx that plays right when 'its tides grip the earth' shot")
# a deep hum, mono, steady (266 s): the sub under space and under the frozen end
DEEPHUM="Jake Fielding - Fridge Hums Vol.2/MACHAppl_Deep Fridge Hum, Buzz, Electric Tone, Deep_Jake Fielding_Fridge Hums Pt2.wav"
# strain: dry ice on metal, a squeal from 0.05 s, 958 Hz (an octave or more down: a groan)
ICESQUEAL="Epic Stock Media - HD Game Materials/ICEFric_Dry Ice High Metal Squeal Groan Bright Squeak Dissonant Short 13_ESM_HDGM.wav"
# ice snapping: hits at 0.50 0.63 1.00 1.87
ICESNAP="Alexander Kopeikin - 100 kHz Designed Ice/ice, crack, ice block snapping-001.wav"
# (2026-12-18, round 5: WINDWHIP, a loop from the "Synthesized Nature" pack, is gone from everything: Adam's rule, real
# recordings only, and "both the sfx for the wind dotn fit in". Its places took GARDEN or CHIMNEY below.)
# The wind (round 5), measured band by band (momentary LUFS per window, whole / under 150 Hz / 150-1500 / 1.5-5 k / over
# 5 k) before cutting; nobody here can hear them, so the picks are by numbers and by the files' own tags:
# a real storm in a back garden (UK; tagged wind, gusts, trees, bushes, rain), 205 s. Mostly 150-1500 Hz; over 5 kHz it sits
# 20-25 dB under the whole (rain on its own lives up there), so any rain is far down; 40-70 s is the steadiest stretch
# (-37.5 to -32.9 LUFS a second, no thump: the bump at 121 s is a gust), the loop's; gusts swell at 121-124 and 151-153
GARDEN="InMotionAudio - Back Garden Storm/STORM_StormAmbience11_InMotionAudio_BackGardenStorm.wav"
# a real gale in a chimney (tagged wind, gusts, gale, interior), 115 s, nothing over 5 kHz: big slow swells (15.5 s, 25 s,
# 33 s, 92 s), up to 20 dB over its lulls: the gusts' howl, and a tornado's
CHIMNEY="InMotionAudio - Chimney Wind/WINDInt_ChimneyWind05_InMotionAudio_ChimneyWind.wav"
# a tree snapping (round 5, jumbo_treecrack): wooden stick impacts (dry, sharp clacks every ~0.65 s; one at 0.65 s)
STICK="344 Audio - Historical Weapons Vol. 2/WEAPBlnt_Spear And Stick Impact, Wooden MKH 2_344 Audio_Medieval Weapons Vol 2.wav"
# water slapping down: hit at 0.08 s
WATERHIT="344 Audio - Elemental Palette Designed Vol. 1/WATRMisc_Water, Liquid Impact, Bubble, Sci Fi, Hit 04_344 Audio_Elemental Palette Designed Vol 1.wav"
# the day back: a meadow, wind in the grass, birds far off
MEADOW="Just Sound Effects - Highlands of Norway/AMBSwmp_Meadow Pipits calling many Insects humming Wind blowing through Grass_JSE_HoN_Stereo.wav"

# synthesised, as few and as quiet as SA-04A's: the lock's ringing (its `ring`), the remote's scream at the end of a
# wind-up (its `scream`)
synth ring 2.6 "0.4*sin(2*PI*3150*t)*exp(-1.6*t)+0.2*sin(2*PI*4720*t)*exp(-2.4*t)"
synth scream 1.0 "0.45*sin(2*PI*300*(exp(2.08*t)-1)/2.08)+0.25*sin(PI*300*(exp(2.08*t)-1)/2.08)+0.1*(random(0)-0.5)"
RING="$TMP/ring.wav"
SCREAM="$TMP/scream.wav"

# ---- The mix (SA-04A's, made a function so that three tracks can be mixed) ------------------------------------------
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
      case $file in "$TMP"/*) file="(synthesised here: ${file##*/})" ;; esac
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

# the world's sounds, heard by everyone near (mono, placed in the world): cut from a finished mix ($SRC)
# cut <name> <from s> <length s> <LUFS> [filters]
cut() {
  ff -ss "$2" -t "$3" -i "$SRC" -af "aformat=channel_layouts=mono${5:+,$5}" -c:a pcm_f32le "$TMP/$1.wav"
  local g; g=$(awk -v t="$4" -v i="$(loudness "$TMP/$1.wav")" 'BEGIN{printf "%.2f", t - i}')
  vorbis "$TMP/$1.wav" "$OUT/$1.ogg" "volume=${g}dB,alimiter=limit=0.89:attack=3:release=80:level=0"
  printf '%-18s %6s LUFS  %5s dBTP  %ss\n' "$1" "$(loudness "$OUT/$1.ogg")" "$(truepeak "$OUT/$1.ogg")" "$3"
}

# ====================================================================================================================
# THE CAST'S FILM (jumbo_film.ogg, 54.0 s)
# ====================================================================================================================

# ---- 1. The press and the uplink (0-1.5): SA-04A's section 1 as it is ----------------------------------------------
L "$PINGDOWN" 0 0.8 -5 0.35 "highpass=f=300"
L "$READOUT" 0 1.5 -7 0.45 "highpass=f=500,afade=t=out:st=1.0:d=0.5"
L "$REACTOR" 5 2.0 -7 0.1 "lowpass=f=2400,afade=t=in:d=0.4,afade=t=out:st=1.3:d=0.7"
L "$BUZZ" 1 1.5 -17 0.2 "highpass=f=1500,afade=t=in:d=0.2,afade=t=out:st=1.0:d=0.5,$(pan -0.4)"

# ---- 2. Lift-off through the clouds (1.5-3.0), the white punch, the cut to orbit at 3.0: SA-04A's section 2, +0.05 s ----
L "$BLASTOFF" 4 1.38 2 1.62 "$(rise 1.38),highpass=f=40"
L "$STORM" 30 1.38 -1 1.62 "$(rise 1.38),highpass=f=250"
L "$WINDRUSH" 0 1.0 -6 2.0 "$(rate 0.85),$(up 1.0)"
L "$CUTSWEEP" 0 1.0 -5 2.0 "highpass=f=120"
L "$DEBRIS" 0.25 1.3 -4 2.93 "$(pan 0.2)"
L "$DROP_FAST" 0 2.0 -5 2.95
L "$FIREWHOOSH" 0.4 1.0 -11 2.9 "$(rate 0.6),lowpass=f=1200"

# ---- 3. Space (3.0-25.0): SA-04A's orbit bed made to last 22 s (the industrial drone twice, crossfaded; the ship's room;
# a deep hum under it); JuMBO's drone from 7.0 (a death whistle's drone two octaves down, cold and huge), a far moan under
# the title; the title card 8.0 (SA-04A's title hit: a trailer boom and a horn braam, a rush into it); the brake shot 14.5:
# "its tides grip the Earth" under one soft, deep swell (a pebble-beach wave slowed to 0.4 and lowpassed: the tide), then
# Earth's spin braking from 19.0 (a low metal scrape, a slow dark braam, a downer, strain, a long sub falling to the cut);
# the punch back down to the land at 25.0. 2026-12-18 (Fable, round 5, S2): the clock of round 5 (shot 3 ends at 7.5, not
# 9.0; shot 5 from 14.5, not 16.0; BRAKE 380, not 440), and the metal pair (METALPASS 15.85, METALBOX 16.0) gone -----------
L "$INDUSTRIAL" 4 12.6 -11 2.97 "$(rate 0.8),lowpass=f=700,afade=t=in:d=0.5,afade=t=out:st=13.0:d=2.0"
L "$INDUSTRIAL" 4 12.6 -11 15.6 "$(rate 0.8),lowpass=f=700,afade=t=in:d=2.0,afade=t=out:st=7.9:d=1.5"
L "$SHIPROOM" 12 22.2 -17 3.0 "lowpass=f=1200,afade=t=in:d=0.8,afade=t=out:st=20.8:d=1.2"
L "$DEEPHUM" 30 21.0 -15 4.0 "lowpass=f=300,afade=t=in:d=2.0,afade=t=out:st=19.5:d=1.5"
L "$ASTRAL" 0 2.6 -4 3.0 "afade=t=in:d=0.3,afade=t=out:st=1.6:d=0.5"
L "$SPELLBOUND" 0 2.1 -8 3.05 "afade=t=in:d=0.8,$(up 2.1)"
L "$AMRADIO" 20 2.0 -19 3.15 "highpass=f=400,lowpass=f=3200,afade=t=in:d=0.4,afade=t=out:st=1.2:d=0.8,$(pan 0.5)"
L "$DEATHDRONE" 0 7.4 -7 6.4 "$(rate 0.4),lowpass=f=600,afade=t=in:d=1.5,afade=t=out:st=17.0:d=1.5"
# (round 5: the shot 3/4 border and the title 1.5 s earlier: they were 11.0, 8.95, 7.83, 9.4, 9.46, 11.0)
L "$HERBIVORE" 4.8 2.4 -17 9.5 "$(rate 0.3),lowpass=f=500,afade=t=in:d=1.5,afade=t=out:st=6.0:d=2.0"
L "$SWEEPSLIDE" 0 0.5 -15 7.45 "$(rate 0.5)"
L "$WINDRUSH" 0 1.0 -8 6.33 "$(rate 0.6),$(up 1.67)"
L "$BOOM_C" 0.15 4.2 -1 7.9 "afade=t=out:st=2.4:d=1.8"
L "$BRAAM_B" 0 3.8 -6 7.96 "afade=t=out:st=2.2:d=1.6"
L "$METALBOW" 2 2.6 -16 9.5 "lowpass=f=3000,afade=t=in:d=0.4,afade=t=out:st=1.8:d=0.8,$(pan 0.4)"
# (round 5: the shot 5 border 1.5 s earlier, was 14.9)
L "$SWEEPSLIDE" 0 0.5 -16 13.4 "$(rate 0.45)"
# round 5, "its tides grip the Earth": the metal pass by (15.85) and the metal box drag (16.0-25.0) are gone; one soft, deep
# swell instead, a real wave on a pebble beach (its break at 75.25-75.75 s, 9 dB up in half a second) slowed to 0.4 and
# lowpassed twice at 280 Hz (-7 dB: at -10 the first render showed it only ~2 dB over the bed), so it rolls up over ~1.7 s from just before the cut (14.5), crests ~16.1 under the caption and
# ebbs away before the brake's braam (18.6)
L "$WAVES" 74.9 2.4 -7 14.3 "$(rate 0.4),lowpass=f=280,lowpass=f=280,afade=t=in:d=0.8:curve=qsin,afade=t=out:st=3.4:d=2.2"
# (round 5: the brake's cues 3.0 s earlier, BRAKE 380 - 8 ticks; they were 21.6, 21.9, 22.2, 23.0); the shot now runs 6 s of
# slowing to the cut at 25.0, so a slow sub drop, low and quiet, carries the spin winding down from 21.4 to the punch
L "$BRAAMSLOW" 0 4.5 -6 18.6 "$(rate 0.8),afade=t=out:st=3.0:d=0.4"
L "$METALSCRAPE" 0 2.4 -6 18.9 "$(rate 0.5),afade=t=out:st=2.6:d=0.5"
L "$TONEDOWN" 0.25 3.0 -8 19.2 "lowpass=f=400,afade=t=out:st=2.4:d=0.4"
L "$ICESQUEAL" 0 3.9 -16 20.0 "$(rate 0.5),lowpass=f=2500,afade=t=out:st=1.6:d=0.4"
L "$DROP_SLOW" 0 3.0 -11 21.4 "lowpass=f=250,afade=t=in:d=0.8,afade=t=out:st=2.4:d=0.6"
L "$CUTSWEEP" 0 1.0 -6 24.4 "highpass=f=100"
L "$DROP_FAST" 0 2.0 -5 24.95

# ---- 4. The land (25.0-29.0): wind low, the sky lurching at 27.2 (a rumble and a roar rising, the sky's groan), a
# backwards boom drawn into the stop ------------------------------------------------------------------------------------
L "$GUSTS" 60 4.0 -11 25.0 "afade=t=in:d=0.5,afade=t=out:st=3.6:d=0.4"
L "$STORM" 30 1.8 -6 27.2 "$(rate 0.7),$(rise 2.57),highpass=f=200,afade=t=out:st=1.7:d=0.07"
L "$RUMBLE" 0 1.8 -3 27.2 "$(rise 1.8)"
L "$METALSCRAPE" 1.0 1.2 -8 27.25 "$(rate 0.6)"
L "$BOOM_A" 0.25 0.6 -12 28.35 "areverse,$(up 0.6)"

# (2026-12-18, Fable, sounds, E: the hit measured 0.03 s late in the first render; its layers 0.03 s earlier)
# ---- 5. THE SUN STOPS (29.0, its card): one of the heaviest hits there are (SA-04A's impact, a metal thud two octaves
# down for the planet's spin stopping dead, a braam on the card) ------------------------------------------------------
L "$GORE" 0 1.8 2 28.92
L "$DEEPHIT" 0 2.17 1 28.94 "$(rate 0.5)"
L "$BOOM_C" 0.2 4.0 4 28.94 "afade=t=out:st=1.5:d=2.5"
L "$BOOM_A" 0.2 3.0 0 28.94 "afade=t=out:st=1.2:d=1.8"
L "$METALTHUD" 0 2.5 -2 28.97 "$(rate 0.6),afade=t=out:st=1.5:d=1.5"
L "$DROP_SLOW" 0 3.5 0 28.97 "afade=t=out:st=1.5:d=2.0"
L "$BRAAM_A" 0 3.6 -5 29.02 "afade=t=out:st=2.0:d=1.6"

# ---- 6. The sea drawn back (29.4, a wave backwards, two octaves down), the wall of wind coming (30.5-33.75): its roar
# rising high from the west (a freight truck coming on, rocket blast, storm, rumble, gusts, a dark horn under it), the sea
# breaking at 33.2; then cut dead for the hush ----------------------------------------------------------------------
L "$WAVES" 73.0 1.75 -12 29.4 "areverse,$(rate 0.5),lowpass=f=2500"
L "$STORM" 140 3.25 -3 30.5 "$(up 3.25),highpass=f=150,afade=t=out:st=3.2:d=0.05"
L "$BLASTOFF" 1.5 2.5 2 31.0 "$(rate 0.7),$(rise 2.75),lowpass=f=3000,afade=t=out:st=2.7:d=0.05"
L "$FREIGHT" 0 1.95 -1 30.5 "$(rate 0.6),$(up 3.25)"
L "$RUMBLE" 0 3.25 -2 30.5 "$(rise 3.25),afade=t=out:st=3.2:d=0.05"
L "$GUSTS" 20 3.25 -9 30.5 "$(rise 3.25),afade=t=out:st=3.2:d=0.05"
L "$BRAAM_A" 4 3.25 -7 30.5 "$(rise 3.25),lowpass=f=1800,afade=t=out:st=3.2:d=0.05"
L "$WAVES" 74.8 0.55 -4 33.2 "lowpass=f=3000"

# ---- 7. The hush (33.75-34.45: SA-04A's section 11, a low drone, the air drawn in) and the wall hitting (34.45: SA-04A's
# impact, section 12) -------------------------------------------------------------------------------------------------
L "$TONEDOWN" 1.0 0.7 -18 33.75 "lowpass=f=200"
L "$FIREWHOOSH" 0 0.65 -13 33.8 "areverse,$(up 0.65)"
L "$BOOM_A" 0.25 0.6 -14 33.85 "areverse,$(up 0.6)"
L "$GORE" 0 1.8 2 34.4
L "$DEEPHIT" 0 2.17 1 34.42 "$(rate 0.5)"
L "$BOOM_C" 0.2 7.0 4 34.42 "afade=t=out:st=3.5:d=3.5"
L "$BOOM_A" 0.2 5.0 0 34.42 "afade=t=out:st=2.5:d=2.5"
L "$DROP_SLOW" 0 6.0 0 34.45 "afade=t=out:st=4.0:d=2.0"
L "$ICECRUSH" 0 2.84 -3 34.47 "$(rate 0.6),lowpass=f=4000"
L "$BLASTOFF" 5 3.0 -4 34.55 "afade=t=in:d=0.05,afade=t=out:st=1.5:d=1.5"
L "$RUMBLE" 8 4.0 -6 34.55 "afade=t=out:st=2.5:d=1.5"
L "$DEBRIS" 0.1 2.0 -4 34.55

# ---- 8. The storm (34.6-44.0, cut dead at the lock): the wind roaring, trees torn (35.6-41.2), THE SPLIT (36.1, its
# card: a boom, the ice fissure an octave down, the ice field grinding), the blasts (37.9, 40.0, 42.4: a boom and a
# fissure crack each), the land splitting (38.2), the flung moon passing over on its own shot (38.9-41.5, closest 39.5), the remote at its limit
# (37-44: arcs crackling faster, its hum and power-up rising from 41.0), the wind-up (43.0: ice shattering backwards, the
# scream) ----------------------------------------------------------------------------------------------------------------
L "$STORM" 150 9.5 -13 34.6 "afade=t=in:d=0.3,afade=t=out:st=9.35:d=0.05"
L "$GUSTS" 30 9.4 -14 34.6 "afade=t=in:d=0.3,afade=t=out:st=9.35:d=0.05"
# (round 5: the "Synthesized Nature" whip here is gone; the real garden storm's gusty stretch in its place)
L "$GARDEN" 119.5 7.5 -16 36.5 "highpass=f=300,afade=t=in:d=0.5,afade=t=out:st=7.45:d=0.05"
L "$WOOD" 2.2 0.9 -8 35.6 "$(pan -0.5)"
L "$WOOD" 10.75 0.9 -7 36.6 "$(pan 0.4)"
L "$WOOD" 12.2 0.9 -6 37.3
L "$WOOD" 20.42 0.9 -9 38.6 "$(pan 0.5)"
L "$WOOD" 22.3 0.9 -11 39.0 "$(pan -0.4)"
L "$WOOD" 26.17 0.9 -13 41.2 "$(pan 0.3)"
L "$DEBRIS" 0 2.2 -9 35.55 "$(rate 0.8),$(pan -0.4)"
L "$BOOM_B" 0.15 3.0 1 36.05 "afade=t=out:st=1.5:d=1.5"
L "$FISSURE" 0.25 2.5 2 36.1 "$(rate 0.6),lowpass=f=5000,afade=t=out:st=3.0:d=1.1"
L "$ICEFIELD" 12.1 3.0 -9 36.12 "$(rate 0.5),afade=t=out:st=4.0:d=2.0"
L "$METALTHUD" 0 1.6 -6 36.1 "$(rate 0.5)"
L "$CHORD" 0 2.0 -12 36.1 "highpass=f=150,afade=t=out:st=0.6:d=0.3"
L "$BOOM_B" 0.15 2.5 0 37.85 "afade=t=out:st=1.2:d=1.3"
L "$FISSURE" 0.25 1.6 -3 37.9 "$(rate 0.7),lowpass=f=5000,afade=t=out:st=1.1:d=0.5"
L "$DEBRIS" 0.2 1.0 -10 37.95 "$(pan 0.4)"
L "$ICEFIELD" 30 3.3 -16 38.2 "$(rate 0.6),afade=t=in:d=0.5,afade=t=out:st=5.0:d=0.5"
L "$BOOM_B" 0.15 2.5 1 39.95 "afade=t=out:st=1.2:d=1.3"
L "$FISSURE" 0.25 1.6 -2 40.0 "$(rate 0.65),lowpass=f=5000,afade=t=out:st=1.1:d=0.5"
L "$DEBRIS" 0.2 1.0 -10 40.05 "$(pan -0.4)"
L "$BOOM_B" 0.15 2.5 2 42.35 "afade=t=out:st=1.2:d=1.3"
L "$FISSURE" 0.25 1.6 -1 42.4 "$(rate 0.6),lowpass=f=5000,afade=t=out:st=1.1:d=0.5"
L "$DEBRIS" 0.2 1.0 -10 42.45
# round 5: the flung moon on its own shot FLUNG PAST (778-830 = 38.9-41.5, closest 790 = 39.5): jumbo_fling's three layers
# (the world track's slot at 63.0, closest 2.0 s in) laid in at 37.5, out by 41.7; first render at -7/-9/-13 added only ~1 dB
# over the storm round 39-41 s (measured), so they are as loud as in jumbo_fling's own slot (-1/-5/-10); the low
# freight under the storm at 36.2 (-13 dB, the moon's stand-in before) is gone
L "$FREIGHT" 0.8 2.7 -1 37.5 "$(rate 0.6),lowpass=f=2500,$(pan 0.3),afade=t=out:st=3.7:d=0.5"
L "$WINDRUSH" 0 1.0 -5 37.83 "$(rate 0.6),$(up 1.67)"
L "$METALSCRAPE" 0 2.0 -10 39.5 "$(rate 0.5),lowpass=f=800,afade=t=out:st=1.7:d=0.5"
L "$ARC" 0 1.0 -15 37.4 "$(rate 0.8),$(pan -0.5)"
L "$ARC" 0 1.0 -14 38.4 "$(rate 0.9),$(pan 0.5)"
L "$ARC" 0 1.0 -13 39.2 "$(rate 1.0),$(pan -0.3)"
L "$ARC" 0 1.0 -12 39.9 "$(rate 1.1),$(pan 0.3)"
L "$ARC" 0 1.0 -12 40.6 "$(rate 0.9),$(pan -0.6)"
L "$ARC" 0 1.0 -11 41.2 "$(rate 1.2),$(pan 0.6)"
L "$ARC" 0 1.0 -10 41.7 "$(rate 1.0),$(pan -0.2)"
L "$ARC" 0 1.0 -10 42.1 "$(rate 1.3),$(pan 0.4)"
L "$ARC" 0 1.0 -9 42.6 "$(rate 1.1),$(pan -0.4)"
L "$ARC" 0 1.0 -8 42.95 "$(rate 1.2),$(pan 0.2)"
L "$ARC" 0 1.0 -8 43.25 "$(rate 1.0),$(pan -0.5)"
L "$ARC" 0 1.0 -7 43.5 "$(rate 1.3),$(pan 0.5)"
L "$ARC" 0 0.5 -7 43.7 "$(rate 1.1)"
L "$REACTOR" 15 3.0 -3 41.0 "$(rise 3.0),lowpass=f=3000,afade=t=out:st=2.95:d=0.05"
L "$ARCUP" 0 3.0 0 41.0 "$(rise 3.0),afade=t=out:st=2.95:d=0.05"
L "$BUZZ" 2 3.0 -6 41.0 "highpass=f=600,$(rise 3.0),afade=t=out:st=2.95:d=0.05"
L "$SHATTER" 0 1.0 -2 43.0 "areverse,$(up 1.0)"
L "$BOOM_A" 0.25 0.6 -5 43.4 "areverse,$(up 0.6)"
L "$GLASSWHOOSH" 0 1.0 -9 43.0 "areverse"
L "$SCREAM" 0 1.0 -2 43.0 "$(rise 1.0),lowpass=f=7000"

# (2026-12-18, Fable, sounds, E: the hit measured 0.06 s late in the first render; its layers 0.05 s earlier)
# ---- 9. TIME LOCK (44.0): the beam, a searing flash (SA-04A's flash boom), the ice shatter, the electric hit, the
# chord, a heavy clunk an octave down, the ringing; the card 44.3 ------------------------------------------------------
L "$BOOM_A" 0.2 3.0 2 43.92 "afade=t=out:st=1.0:d=2.0"
L "$SHATTER" 0 2.5 0 43.95
L "$ELECHIT" 0 1.8 -2 43.95
L "$CHORD" 0 2.0 -6 43.95 "highpass=f=150,afade=t=out:st=1.2:d=0.8"
L "$METALTHUD" 0 2.0 -3 43.97 "$(rate 0.5),afade=t=out:st=2.5:d=1.5"
L "$RING" 0 2.6 -17 44.0
L "$GLASSWHOOSH" 1.0 1.5 -10 44.2 "highpass=f=1500"

# ---- 10. Frozen (44.3-54.0): near silence, glassy: a thin tension drone, a shimmer of small bells an octave down, the
# deep hum, the ship's room, a far creak of ice; the cut back to the land at 47.2; out to black 52-54 -----------------
L "$SPELLBOUND" 10 10.0 -12 44.3 "afade=t=in:d=1.0,afade=t=out:st=7.7:d=2.0"
L "$SHIMMER" 5 9.7 -20 44.3 "$(rate 0.5),lowpass=f=6000,afade=t=in:d=1.5,afade=t=out:st=7.7:d=2.0"
L "$DEEPHUM" 100 9.7 -20 44.3 "lowpass=f=200,afade=t=in:d=1.0,afade=t=out:st=7.7:d=2.0"
L "$SHIPROOM" 30 9.7 -20 44.3 "lowpass=f=1000,afade=t=in:d=1.0,afade=t=out:st=7.7:d=2.0"
L "$ICESQUEAL" 0 3.9 -24 47.5 "$(rate 0.4),lowpass=f=1500,afade=t=out:st=4.5:d=2.0"
L "$SWEEPSLIDE" 0 0.5 -16 47.1 "$(rate 0.5)"

TRACK=jumbo_film; mixdown "$TMP/mix.wav" "$LEN"
finish "$TMP/mix.wav" "$TMP/film.wav"
vorbis "$TMP/film.wav" "$OUT/jumbo_film.ogg"
printf '%-18s %6s LUFS  %5s dBTP  %ss  (%s)\n' jumbo_film "$(loudness "$OUT/jumbo_film.ogg")" "$(truepeak "$OUT/jumbo_film.ogg")" "$LEN" "$MIXED"

# its moments for the world (the films' clocks at speed 1; the code plays each where the comment says)
SRC="$TMP/film.wav"
cut jumbo_brake 18.6 3.3 -16 "afade=t=in:d=0.3,afade=t=out:st=2.8:d=0.5"   # BRAKE 380 - 8 ticks (round 5; was 21.6, 440 - 8)
cut jumbo_lurch 27.2 1.75 -15 "afade=t=out:st=1.4:d=0.35"                  # LURCH 544
cut jumbo_stop 28.92 3.0 -11.5 "afade=t=out:st=2.0:d=1.0"                  # IMPACT 580 (the hit ~0.1 s in)
cut jumbo_wall 30.4 3.35 -15 "afade=t=in:d=0.3"                            # 81 ticks before the wall reaches the camera
cut jumbo_inhale 33.8 0.65 -17                                             # 13 ticks before it
cut jumbo_lock 43.92 5.0 -12.5 "afade=t=out:st=3.5:d=1.5"                 # LOCK 880 (the hit ~0.1 s in)
cp "$TMP/film.wav" "$TMP/cast.wav"

# ====================================================================================================================
# LET IT PASS'S FILM (jumbo_pass_film.ogg, 23.0 s)
# ====================================================================================================================
PLEN=23.0

# ---- 1. Still frozen (0-1.9), the space thaw 1.5, the card TIME LOCK RELEASED 1.9 (the chord, ice snapping) --------
L "$SPELLBOUND" 10 2.4 -12 0.0 "afade=t=in:d=0.3,afade=t=out:st=2.0:d=0.4"
L "$SHIMMER" 5 2.0 -20 0.0 "$(rate 0.5),lowpass=f=6000,afade=t=in:d=0.3,afade=t=out:st=3.5:d=0.5"
L "$DEEPHUM" 100 4.5 -20 0.0 "lowpass=f=200,afade=t=in:d=0.3,afade=t=out:st=4.0:d=0.5"
L "$SWEEPSLIDE" 0 0.5 -15 1.45 "$(rate 0.5)"
L "$CHORD" 0 2.0 -10 1.9 "highpass=f=150,afade=t=out:st=0.6:d=0.3"
L "$ICESNAP" 0.6 0.9 -5 1.87 "$(rate 0.6),lowpass=f=3000"

# ---- 2. Its time coming back: the clock's ticks on JumboPass.steps' ticks (39 46 52, then every tick from 58 to 82), the
# ice cracking and grinding as its colour returns (2.2-5.0) -------------------------------------------------------------
k=0
for s in 39 46 52 58 59 60 61 62 63 64 65 66 67 68 69 70 71 72 73 74 75 76 77 78 79 80 81 82; do
  at=$(awk -v s=$s 'BEGIN{printf "%.2f", s / 20}')
  g=$(awk -v k=$k 'BEGIN{printf "%.1f", -11 + k * 0.2}')
  L "$CLOCK" 0.70 0.25 "$g" "$at" "highpass=f=600"
  k=$((k + 1))
done
L "$ICEFIELD" 13.5 2.0 -7 2.2 "$(rate 0.6),afade=t=in:d=0.3,afade=t=out:st=2.8:d=0.5"
L "$METALBOW" 2 2.6 -12 2.2 "$(rate 0.7),lowpass=f=3000,afade=t=in:d=0.4,afade=t=out:st=2.6:d=1.0"
L "$ICESNAP" 1.85 0.6 -6 2.6 "$(rate 0.5)"
L "$SHATTER" 0.05 1.2 -10 3.0 "$(rate 0.5),lowpass=f=3000,afade=t=out:st=1.8:d=0.6"

# ---- 3. The wind-up (5.0-8.25): SA-04A's lens charge (section 6: the reactor and power-up rising, a dark braam
# backwards, the throb quickening, arcs, the scream), the ground lifting -----------------------------------------------
L "$REACTOR" 15 3.25 1 5.0 "$(rise 3.25),lowpass=f=3000,afade=t=out:st=3.2:d=0.05"
L "$ARCUP" 0 3.25 3 5.0 "$(rise 3.25),afade=t=out:st=3.2:d=0.05"
L "$BUZZ" 2 3.2 -2 5.05 "highpass=f=600,$(rise 3.2)"
L "$SPELLBOUND" 0 3.25 -3 5.0 "$(rise 3.25)"
L "$BRAAM_A" 0 3.25 1 5.0 "areverse,$(rise 3.25),lowpass=f=2500"
L "$GLASSWHOOSH" 0 2.6 -9 5.6 "areverse"
L "$DEBRIS" 0 2.2 -12 6.0 "areverse,lowpass=f=3000"
L "$JUMPDROP" 0 0.4 -5 5.45 "lowpass=f=220,afade=t=out:st=0.25:d=0.15"
L "$JUMPDROP" 0 0.4 -4 6.05 "lowpass=f=220,afade=t=out:st=0.25:d=0.15"
L "$JUMPDROP" 0 0.4 -4 6.55 "lowpass=f=220,afade=t=out:st=0.25:d=0.15"
L "$JUMPDROP" 0 0.4 -3 6.95 "lowpass=f=220,afade=t=out:st=0.25:d=0.15"
L "$JUMPDROP" 0 0.4 -3 7.25 "lowpass=f=220,afade=t=out:st=0.25:d=0.15"
L "$JUMPDROP" 0 0.4 -2 7.48 "lowpass=f=220,afade=t=out:st=0.2:d=0.15"
L "$JUMPDROP" 0 0.4 -2 7.66 "lowpass=f=220,afade=t=out:st=0.15:d=0.1"
L "$JUMPDROP" 0 0.4 -1 7.8 "lowpass=f=220,afade=t=out:st=0.1:d=0.1"
L "$ARC" 0 1.0 -10 5.8 "$(rate 1.2),$(pan -0.6)"
L "$ARC" 0 1.0 -9 6.4 "$(rate 0.9),$(pan 0.6)"
L "$ARC" 0 1.0 -8 7.0 "$(rate 1.1),$(pan -0.3)"
L "$ARC" 0 0.8 -7 7.4 "$(rate 1.3),$(pan 0.4)"
L "$ARC" 0 0.5 -6 7.7 "$(rate 1.0)"
L "$SCREAM" 0 1.0 3 7.25 "$(rise 1.0),lowpass=f=7000"
L "$CUTSWEEP" 0 1.0 -3 7.25 "highpass=f=100"

# ---- 4. The held breath (8.25-9.35: SA-04A's hush) and the push (9.35: SA-04A's shot, section 7), the ring over the
# ground and the clouds blown out ---------------------------------------------------------------------------------------
L "$TONEDOWN" 1.0 1.1 -18 8.25 "lowpass=f=200"
L "$FIREWHOOSH" 0 0.65 -13 8.7 "areverse,$(up 0.65)"
L "$BOOM_A" 0.25 0.6 -14 8.75 "areverse,$(up 0.6)"
L "$BOOM_C" 0.2 3.0 5 9.35 "afade=t=out:st=1.5:d=1.5"
L "$ELECHIT" 0 2.0 0 9.33
L "$FIREWORKS" 9.05 1.2 -4 9.3 "lowpass=f=6000"
L "$JUMPDROP" 0 2.5 -3 9.35 "afade=t=out:st=1.5:d=1.0"
L "$BRAAM_B" 0 2.0 -6 9.35 "afade=t=out:st=1.0:d=1.0"
L "$FIREWHOOSH" 0 1.0 -3 9.35 "$(rate 1.4)"
L "$GLASSWHOOSH" 1.0 1.2 -8 9.32 "highpass=f=1500"
L "$DEBRIS" 0.2 1.0 -9 9.35 "$(pan -0.5)"
L "$DEBRIS" 0.2 1.0 -10 9.53 "$(pan 0.5)"
L "$BLASTOFF" 6 1.0 -2 9.35 "afade=t=out:st=0.9:d=0.1"
L "$BUZZ" 0 1.0 -7 9.35 "highpass=f=600,afade=t=out:st=0.9:d=0.1"
L "$ARCUP" 4 0.85 -8 9.5 "highpass=f=400,afade=t=out:st=0.75:d=0.1"
L "$UFO" 30 0.85 -9 9.5 "highpass=f=300,afade=t=out:st=0.75:d=0.1"
L "$STORM" 50 2.0 -6 9.6 "highpass=f=200,afade=t=in:d=0.1,afade=t=out:st=1.0:d=1.0"
L "$GUSTS" 20 2.5 -9 9.8 "afade=t=out:st=1.5:d=1.0"
L "$RUMBLE" 0 3.5 -6 10.85 "afade=t=in:d=0.3,afade=t=out:st=2.0:d=1.5"

# ---- 5. Space (10.9-18.4): the wave over the Earth (11.4, a sub drop deep down), JuMBO sent off (15.4: a rush and a
# horn's tail) ----------------------------------------------------------------------------------------------------------
L "$CUTSWEEP" 0 1.0 -6 10.9 "highpass=f=100"
L "$DROP_SLOW" 0 6.0 -3 11.4 "lowpass=f=400,afade=t=out:st=3.5:d=2.5"
L "$SHIPROOM" 12 7.2 -17 11.4 "lowpass=f=1200,afade=t=in:d=0.8,afade=t=out:st=6.4:d=0.8"
L "$INDUSTRIAL" 4 7.0 -13 11.4 "$(rate 0.8),lowpass=f=700,afade=t=in:d=0.5,afade=t=out:st=6.6:d=0.4"
L "$WINDRUSH" 0 1.0 -2 13.73 "$(rate 0.6),$(rise 1.67)"
L "$METALPASS" 0 1.2 -10 15.35 "$(rate 0.7)"
L "$BRAAM_A" 2 3.0 -8 15.4 "afade=t=out:st=1.5:d=1.5"

# ---- 6. The day turns again (18.4-23.0): wind and a meadow faintly back, a soft low hit on its card (19.0), the remote's
# ping as it is lowered (21.8) ------------------------------------------------------------------------------------------
L "$GUSTS" 60 4.8 -16 18.2 "afade=t=in:d=0.4,afade=t=out:st=3.6:d=1.0"
L "$MEADOW" 20 4.6 -20 18.4 "afade=t=in:d=1.5,afade=t=out:st=3.6:d=1.0"
L "$BOOM_B" 0.15 2.5 -10 19.0 "lowpass=f=800,afade=t=out:st=1.0:d=1.5"
L "$METALBOW" 2 2.6 -18 19.05 "lowpass=f=3000,afade=t=in:d=0.4,afade=t=out:st=1.8:d=0.8"
L "$PINGDOWN" 0 0.75 -6 21.8 "highpass=f=300"

TRACK=jumbo_pass_film; mixdown "$TMP/mix.wav" "$PLEN"
finish "$TMP/mix.wav" "$TMP/film.wav" 0.80
vorbis "$TMP/film.wav" "$OUT/jumbo_pass_film.ogg"
printf '%-18s %6s LUFS  %5s dBTP  %ss  (%s)\n' jumbo_pass_film "$(loudness "$OUT/jumbo_pass_film.ogg")" "$(truepeak "$OUT/jumbo_pass_film.ogg")" "$PLEN" "$MIXED"
SRC="$TMP/film.wav"
cut jumbo_thaw 2.2 2.0 -16 "afade=t=out:st=1.4:d=0.6"                      # JumboPass.THAW_FROM 44
cut jumbo_pass_windup 5.2 4.15 -15                                         # 104, ends on the push (187)
cut jumbo_push 9.35 5.0 -12 "afade=t=out:st=3.5:d=1.5"                    # PUSH 187
cp "$TMP/film.wav" "$TMP/pass.wav"

# ====================================================================================================================
# THE WORLD TRACK (not shipped): one slot a sound, with gaps; each cut below takes its slot
# ====================================================================================================================
WLEN=101.0

# drone (0-7.5): the giant coming, heard from the sky, played three times back to back (DRONE, +150, +300)
L "$DEATHDRONE" 2 3.0 -6 0.0 "$(rate 0.4),lowpass=f=600,afade=t=in:d=0.4,afade=t=out:st=7.1:d=0.4"
L "$DEEPHUM" 50 7.5 -12 0.0 "lowpass=f=300,afade=t=in:d=0.4,afade=t=out:st=7.1:d=0.4"
L "$INDUSTRIAL" 20 6.0 -14 0.0 "$(rate 0.8),lowpass=f=500,afade=t=in:d=0.4,afade=t=out:st=7.1:d=0.4"
# hit (10, 6.5 s): the wall reaching the camera, the film's 34.45 layers
L "$GORE" 0 1.8 2 9.95
L "$DEEPHIT" 0 2.17 1 9.97 "$(rate 0.5)"
L "$BOOM_C" 0.2 6.5 4 9.97 "afade=t=out:st=3.5:d=3.0"
L "$BOOM_A" 0.2 5.0 0 9.97 "afade=t=out:st=2.5:d=2.5"
L "$DROP_SLOW" 0 6.0 0 10.0 "afade=t=out:st=4.0:d=2.0"
L "$ICECRUSH" 0 2.84 -3 10.02 "$(rate 0.6),lowpass=f=4000"
L "$BLASTOFF" 5 3.0 -4 10.1 "afade=t=in:d=0.05,afade=t=out:st=1.5:d=1.5"
L "$RUMBLE" 8 4.0 -6 10.1 "afade=t=out:st=2.5:d=1.5"
L "$DEBRIS" 0.1 2.0 -4 10.1
L "$STORM" 150 4.0 -8 10.5 "afade=t=in:d=0.3,afade=t=out:st=2.5:d=1.5"
# jolt (18, 2.6 s): a blast, as the film's
L "$BOOM_B" 0.15 2.5 -2 17.95 "afade=t=out:st=1.2:d=1.3"
L "$FISSURE" 0.25 1.6 -4 18.0 "$(rate 0.65),lowpass=f=5000,afade=t=out:st=1.1:d=0.5"
L "$DEBRIS" 0.2 1.0 -9 18.05
L "$RUMBLE" 8 2.0 -8 18.05 "afade=t=out:st=1.0:d=1.0"
# split (22, 4.0 s): a fissure tearing open (the ice fissure an octave down, the ice field grinding, a thud, a rumble)
L "$FISSURE" 0.25 2.5 0 22.0 "$(rate 0.6),lowpass=f=5000,afade=t=out:st=3.0:d=1.1"
L "$ICEFIELD" 12.1 2.0 -6 22.02 "$(rate 0.5),afade=t=out:st=3.0:d=1.0"
L "$METALTHUD" 0 1.6 -6 22.0 "$(rate 0.5)"
L "$RUMBLE" 0 3.5 -6 22.1 "afade=t=out:st=2.5:d=1.0"
# crumble (27, 0.8 s): the ground bursting at a fissure's running tip
L "$FISSURE" 1.70 0.7 -2 27.0 "$(rate 0.5),lowpass=f=2500"
L "$ICECRUSH" 0 0.8 -6 27.0 "$(rate 0.5),lowpass=f=2000"
# quake (29, 3.0 s): the ground heaving
L "$RUMBLE" 8 3.0 -3 29.0 "afade=t=out:st=2.0:d=1.0"
L "$DROP_MED" 0 3.0 -4 29.0 "lowpass=f=300,afade=t=out:st=2.0:d=1.0"
L "$ICEFIELD" 58.9 1.5 -8 29.0 "$(rate 0.5),afade=t=out:st=2.5:d=0.5"
L "$METALSCRAPE" 0 1.5 -10 29.1 "$(rate 0.5)"
# rumble (33, 1.6 s): the quake's rumbles under the camera
L "$RUMBLE" 2 1.6 -2 33.0 "afade=t=in:d=0.2,afade=t=out:st=1.0:d=0.6"
L "$DROP_SLOW" 1.0 1.6 -10 33.0 "lowpass=f=150,afade=t=in:d=0.2,afade=t=out:st=1.0:d=0.6"
# 2026-12-18 (Fable, round 5, S2; Adam: "also both the sfx for the wind dotn fit in"): the wind is no longer cut from this
# track (it is one seamless loop of GARDEN, made by loop() below, played by client/jumbo/JumboWindLoop); its old slot (36)
# holds the first of the four gusts. Each gust is one real swell, nothing else on it (no designed whoosh, no city vents):
# gust_1 (36, 3.2 s): the chimney's gale swelling to its peak at 15.5 s and falling away
L "$CHIMNEY" 14.0 3.2 -3 36.0 "highpass=f=60,afade=t=in:d=0.6:curve=qsin,afade=t=out:st=2.4:d=0.8"
# twister (45, 2.5 s): a tornado's roar (round 5: the chimney's gale an octave and a bit down and the garden storm's gust, real
# recordings both, in place of the "Synthesized Nature" whip and the designed eye-of-the-storm)
L "$CHIMNEY" 32.5 1.5 -3 45.0 "$(rate 0.6),lowpass=f=1500,afade=t=in:d=0.3,afade=t=out:st=1.9:d=0.6"
L "$GARDEN" 121.0 2.5 -5 45.0 "highpass=f=150,afade=t=in:d=0.3,afade=t=out:st=1.9:d=0.6"
L "$RUMBLE" 4 2.5 -6 45.0 "afade=t=out:st=1.9:d=0.6"
# drawback (49, 3.0 s): the sea sucked out
L "$WAVES" 73.0 1.5 -2 49.0 "areverse,$(rate 0.5),lowpass=f=3000"
L "$WAVES" 140 3.0 -10 49.0 "lowpass=f=400"
L "$RUMBLE" 0 3.0 -10 49.0 "lowpass=f=200,afade=t=out:st=2.4:d=0.6"
# crest (53, 1.6 s): the crest's roar as it races in
L "$WAVES" 73.3 1.6 0 53.0 "$(rate 0.8),afade=t=in:d=0.2"
L "$WINDRUSH" 0 1.0 -10 53.0 "$(rate 0.7),highpass=f=300"
# sea (56, 3.5 s): the surge breaking on the shore
L "$DEEPHIT" 0 2.17 -2 55.98 "$(rate 0.6)"
L "$BOOM_B" 0.15 2.5 -4 55.98 "lowpass=f=800"
L "$WAVES" 74.5 2.0 0 56.05 "$(rate 0.7),afade=t=out:st=2.2:d=0.6"
L "$WATERHIT" 0.05 1.1 -6 56.0 "$(rate 0.5)"
# splash (61, 1.0 s): water slapping down while the flood is held
L "$WATERHIT" 0.05 1.1 -2 61.0 "$(rate 0.7)"
L "$WAVES" 75.2 0.9 -4 61.0
# fling (63, 4.0 s, closest at 2.0 s): the flung moon passing over
L "$FREIGHT" 0.8 2.7 -2 63.0 "$(rate 0.6),lowpass=f=2500"
L "$WINDRUSH" 0 1.0 -6 63.33 "$(rate 0.6),$(up 1.67)"
L "$METALSCRAPE" 0 2.0 -10 65.0 "$(rate 0.5),lowpass=f=800"
# crackle (68, 0.5 s): the remote at its limit
L "$ARC" 0 0.5 0 68.0 "$(rate 1.1),highpass=f=300"
# overload (70, 3.0 s): the remote's hum rising at its limit
L "$REACTOR" 15 3.0 -2 70.0 "$(rise 3.0),lowpass=f=3000"
L "$ARCUP" 0 3.0 0 70.0 "$(rise 3.0)"
L "$BUZZ" 2 3.0 -6 70.0 "highpass=f=600,$(rise 3.0)"
L "$ARC" 0 1.0 -10 70.8 "$(rate 0.9)"
L "$ARC" 0 1.0 -9 71.7 "$(rate 1.1)"
L "$ARC" 0 0.6 -8 72.4 "$(rate 1.2)"
# windup (74, 2.0 s, ends on the lock): the beam winding up
L "$REACTOR" 18 2.0 0 74.0 "$(rise 2.0),lowpass=f=3000"
L "$ARCUP" 3 2.0 2 74.0 "$(rise 2.0)"
L "$SHATTER" 0 1.0 -4 75.0 "areverse,$(up 1.0)"
L "$BOOM_A" 0.25 0.6 -6 75.4 "areverse,$(up 0.6)"
L "$SCREAM" 0 1.0 -3 75.0 "$(rise 1.0),lowpass=f=7000"
# tick (77, 0.3 s): a tick of the clock as JuMBO's time comes back
L "$CLOCK" 0.70 0.25 0 77.05 "highpass=f=600"
L "$ICESNAP" 0.6 0.2 -10 77.0 "$(rate 0.8),highpass=f=1000"
# wave_back (78, 5.0 s, it passes at 2.0 s): the wave come round the Earth, rolling over again
L "$GUSTS" 20 2.0 -6 78.0 "$(up 2.0)"
L "$RUMBLE" 0 2.0 -6 78.0 "$(rise 2.0)"
L "$BOOM_B" 0.15 3.0 -2 79.95 "lowpass=f=400,afade=t=out:st=1.5:d=1.5"
L "$DROP_SLOW" 0 3.0 -4 80.0 "lowpass=f=300,afade=t=out:st=2.0:d=1.0"
L "$STORM" 140 3.0 -8 80.0 "highpass=f=150,afade=t=out:st=1.5:d=1.5"
# round 5: gust_2 (84, 3.8 s): the chimney's second swell (rising from 22.5 s to its peak at 25.0 s)
L "$CHIMNEY" 22.4 3.8 -3 84.0 "highpass=f=60,afade=t=in:d=0.6:curve=qsin,afade=t=out:st=2.9:d=0.9"
# gust_3 (89, 4.2 s): the garden storm's big gust (up 5 dB at 121 s, held to 124, falling)
L "$GARDEN" 120.4 4.2 -3 89.0 "highpass=f=60,afade=t=in:d=0.6:curve=qsin,afade=t=out:st=3.3:d=0.9"
# gust_4 (94, 3.6 s): the garden storm's gust at 151-153 s
L "$GARDEN" 150.2 3.6 -3 94.0 "highpass=f=60,afade=t=in:d=0.6:curve=qsin,afade=t=out:st=2.8:d=0.8"
# treecrack (98.5, 1.6 s; round 5, played by world/JumboStrike as a tree is torn): a dry wooden clack a little down in pitch
# (the trunk snapping), a heavy wooden hit under it (its body), ice snapping 0.7x for the splinters running on (hits at
# 0.07, 0.26 and 0.79 s), a breath of debris (the crown going)
L "$STICK" 0.62 0.3 0 98.5 "$(rate 0.55)"
L "$WOOD" 12.2 0.9 -4 98.5
L "$ICESNAP" 0.45 0.7 -6 98.52 "$(rate 0.7),lowpass=f=5000"
L "$DEBRIS" 0.2 1.0 -14 98.6 "lowpass=f=3000"

TRACK="world track"; mixdown "$TMP/mix.wav" "$WLEN"
finish "$TMP/mix.wav" "$TMP/world.wav"
echo "world track: $MIXED"
SRC="$TMP/world.wav"
cut jumbo_drone 0.0 7.5 -19 "afade=t=in:d=0.3,afade=t=out:st=7.2:d=0.3"
cut jumbo_hit 9.95 6.5 -12 "afade=t=out:st=5.0:d=1.5"
cut jumbo_jolt 17.95 2.6 -14 "afade=t=out:st=2.0:d=0.6"
cut jumbo_split 21.97 4.0 -14 "afade=t=out:st=3.2:d=0.8"
cut jumbo_crumble 26.98 0.8 -17 "afade=t=out:st=0.5:d=0.3"
cut jumbo_quake 28.98 3.0 -15 "afade=t=out:st=2.3:d=0.7"
cut jumbo_rumble 33.0 1.6 -18 "afade=t=in:d=0.1,afade=t=out:st=1.0:d=0.6"
cut jumbo_gust_1 36.0 3.2 -17 "afade=t=out:st=2.6:d=0.6"
cut jumbo_twister 45.0 2.5 -17 "afade=t=in:d=0.2,afade=t=out:st=1.9:d=0.6"
cut jumbo_drawback 49.0 3.0 -16 "afade=t=in:d=0.2,afade=t=out:st=2.4:d=0.6"
cut jumbo_crest 53.0 1.6 -16 "afade=t=in:d=0.1,afade=t=out:st=1.1:d=0.5"
cut jumbo_sea 55.98 3.5 -13.5 "afade=t=out:st=2.7:d=0.8"
cut jumbo_splash 61.0 1.0 -17 "afade=t=out:st=0.6:d=0.4"
cut jumbo_fling 63.0 4.0 -15 "afade=t=in:d=0.3,afade=t=out:st=3.3:d=0.7"
cut jumbo_crackle 68.0 0.5 -18 "afade=t=out:st=0.35:d=0.15"
cut jumbo_overload 70.0 3.0 -17 "afade=t=in:d=0.3,afade=t=out:st=2.6:d=0.4"
cut jumbo_windup 74.0 2.0 -16 "afade=t=in:d=0.2"
cut jumbo_tick 77.0 0.5 -18 "afade=t=out:st=0.35:d=0.15"
cut jumbo_wave_back 78.0 5.0 -14 "afade=t=out:st=4.2:d=0.8"
cut jumbo_gust_2 84.0 3.8 -17 "afade=t=out:st=3.1:d=0.7"
cut jumbo_gust_3 89.0 4.2 -17 "afade=t=out:st=3.5:d=0.7"
cut jumbo_gust_4 94.0 3.6 -17 "afade=t=out:st=2.9:d=0.7"
cut jumbo_treecrack 98.48 1.6 -15 "afade=t=out:st=1.1:d=0.5"

# THE WIND (round 5): one seamless loop of one real recording, straight from the library (not from a mix: nothing else is on
# it), stereo, streamed (sounds.json "stream": true), played with the camera by client/jumbo/JumboWindLoop, its volume
# following the wind. loop <name> <source> <from s> <length s> <crossfade s> <LUFS> [filters]: <length> + <crossfade> seconds
# are read; the last <crossfade> seconds are laid over the first ones (equal power: the two are unrelated noise), so the end
# runs on into the start with nothing to hear at the seam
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
# jumbo_wind (30 s, -20 LUFS: a bed under the gusts and the land's hits; the old 4.5 s cut was -18 heard from 14 blocks away):
# the garden storm's steadiest stretch, 40-70 s, its end crossfaded over 3 s into its start; under 40 Hz (handling, mic
# bumps) and the top over ~4.5 kHz (a gentle one-pole slope: whatever patter of rain is left up there) taken down
loop jumbo_wind "$GARDEN" 40.0 30.0 3.0 -20 "highpass=f=40,lowpass=f=4500:p=1"
# KEEP=<dir>: the three mixes as wav too, for measuring
if [ -n "${KEEP:-}" ]; then mkdir -p "$KEEP"; cp "$TMP/cast.wav" "$TMP/pass.wav" "$TMP/world.wav" "$KEEP/"; fi
