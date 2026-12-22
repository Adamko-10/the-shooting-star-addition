#!/usr/bin/env bash
# SA-03A Roche's music (2.0.0): a recut of Luna's theme (the approved previz's music plan, docs/2.0.0-PLAN.md), colder,
# more open and slower to decay, its drop on Roche's main impact.
#   bash art/make_roche_music.sh [source] [out file]   (default: the project folder's music/Luna full (rebuilt).flac)
# The source's drop is at 24.445 s (CLAUDE.md, 2026-11-05). The game starts this at RochePlan.HUM (tick 140), so the
# drop must land 840 ticks = 42.0 s in, at RochePlan.IMPACT (980). The track has only 24.445 s before its drop, so an
# intro comes first: the theme's opening line (its first 9.7775 s, the quiet part) at half speed, pitch kept, thinned
# to its high voices and washed in echo: the "cold first line, alone" while the ice world drifts in. It crossfades
# (2 s) into the whole track, which then starts 17.555 s in, so its build (from tick ~490) carries the break-up and its
# drop hits at 42.0 s. A hush 0.6 s before the drop (the previz's tick 968). Colder than Luna's: the warm mids down,
# the air up; more low end; a long echo tail after the drop (slower to decay).
#
# 2026-12-22 (Fable, 2.0.1): it was 8 dB too quiet (-26.3 LUFS; Luna's and Proxima's are at -18): each aecho turns the whole down
# (its first two numbers multiplied: -6.4 dB here), and nothing set the level again. Now it is brought to -18 LUFS after the
# cut (its first minute-third at about -22, so there is still a build), peaks held under -1 dBTP; and its fade-out runs from 48 to
# 50.5 s (was from 47). Nothing in the music itself is changed, so it is over before that: the theme's last bar has died away by
# 47.4 s, tick 1087, and the film's last seconds (its fade to black is 1100 to 1140) have only the soundtrack's wind.
# A source ending in .ogg is taken as 2.0.0's own roche_music.ogg (git show 184192d0:<its path>), for a PC without the .flac: the same
# cut, only the level and the fade are still to do (that fade is undone first; it is a straight line, so that is exact). The file
# shipped in 2.0.1 was made this way.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
SRC=${1:-"$HERE/../../music/Luna full (rebuilt).flac"}
OUT=${2:-"$HERE/../src/main/resources/assets/shooting_star_addition/sounds/roche_music.ogg"}
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
loudness() { ffmpeg -hide_banner -nostats -i "$1" -af ebur128 -f null - 2>&1 | awk '/^ *I:/{v=$2} END{print v}'; }
truepeak() { ffmpeg -hide_banner -nostats -i "$1" -af ebur128=peak=true -f null - 2>&1 | awk '/^ *Peak:/{v=$2} END{print v}'; }
case $SRC in
  *.ogg)
    # 2.0.0's fade (a line from 47 to 50.5 s) turned into the new one (48 to 50.5)
    ffmpeg -hide_banner -loglevel error -y -i "$SRC" -af "aformat=sample_fmts=fltp,asetnsamples=64,volume='if(lt(t,47),1,if(lt(t,48),3.5/(50.5-t),1.4))':eval=frame" \
      -ac 2 -ar 44100 -c:a pcm_f32le "$TMP/cut.wav" ;;
  *)
    ffmpeg -hide_banner -loglevel error -y -i "$SRC" -filter_complex "\
[0:a]atrim=0:9.7775,asetpts=PTS-STARTPTS,atempo=0.5,highpass=f=260,aecho=0.8:0.85:140|310:0.35|0.25,volume=4dB,afade=t=in:st=0:d=4[intro];\
[0:a]asetpts=PTS-STARTPTS[full];\
[intro][full]acrossfade=d=2:c1=tri:c2=tri[joined];\
[joined]equalizer=f=450:t=q:w=1:g=-3,equalizer=f=8000:t=q:w=1.5:g=3,bass=g=3:f=70,\
apad=pad_dur=4,aecho=0.8:0.6:190|430:0.28|0.18,volume=enable='between(t,41.4,41.98)':volume=0.03,afade=t=out:st=48:d=2.5[out]" \
      -map "[out]" -ac 2 -ar 44100 -c:a pcm_f32le "$TMP/cut.wav" ;;
esac
# to -18 LUFS: the gain set again from what comes out of the limiter
GAIN=$(awk -v i="$(loudness "$TMP/cut.wav")" 'BEGIN{printf "%.2f", -18 - i}')
for pass in 1 2 3 4; do
  ffmpeg -hide_banner -loglevel error -y -i "$TMP/cut.wav" -af "volume=${GAIN}dB,alimiter=limit=0.82:attack=3:release=120:level=0" \
    -map_metadata -1 -map_metadata:s:a -1 -c:a libvorbis -q:a 6 "$OUT"
  I=$(loudness "$OUT")
  awk -v i="$I" 'BEGIN{exit !(i > -18.15 && i < -17.85)}' && break
  GAIN=$(awk -v g="$GAIN" -v i="$I" 'BEGIN{printf "%.2f", g + (-18 - i)}')
done
echo "$OUT: $(ffprobe -v error -show_entries format=duration -of csv=p=0 "$OUT") s, $I LUFS, $(truepeak "$OUT") dBTP, gain $GAIN dB"
