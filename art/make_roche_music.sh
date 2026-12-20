#!/usr/bin/env bash
# SA-03A Roche's music (2.0.0): a recut of Luna's theme (the approved previz's music plan, docs/2.0.0-PLAN.md), colder,
# more open and slower to decay, its drop on Roche's main impact.
#   bash art/make_roche_music.sh [source]   (default: the project folder's music/Luna full (rebuilt).flac)
# The source's drop is at 24.445 s (CLAUDE.md, 2026-11-05). The game starts this at RochePlan.HUM (tick 140), so the
# drop must land 840 ticks = 42.0 s in, at RochePlan.IMPACT (980). The track has only 24.445 s before its drop, so an
# intro comes first: the theme's opening line (its first 9.7775 s, the quiet part) at half speed, pitch kept, thinned
# to its high voices and washed in echo: the "cold first line, alone" while the ice world drifts in. It crossfades
# (2 s) into the whole track, which then starts 17.555 s in, so its build (from tick ~490) carries the break-up and its
# drop hits at 42.0 s. A hush 0.6 s before the drop (the previz's tick 968). Colder than Luna's: the warm mids down,
# the air up; more low end; a long echo tail after the drop (slower to decay).
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
SRC=${1:-"$HERE/../../music/Luna full (rebuilt).flac"}
OUT="$HERE/../src/main/resources/assets/shooting_star_addition/sounds/roche_music.ogg"
ffmpeg -hide_banner -loglevel error -y -i "$SRC" -filter_complex "\
[0:a]atrim=0:9.7775,asetpts=PTS-STARTPTS,atempo=0.5,highpass=f=260,aecho=0.8:0.85:140|310:0.35|0.25,volume=4dB,afade=t=in:st=0:d=4[intro];\
[0:a]asetpts=PTS-STARTPTS[full];\
[intro][full]acrossfade=d=2:c1=tri:c2=tri[joined];\
[joined]equalizer=f=450:t=q:w=1:g=-3,equalizer=f=8000:t=q:w=1.5:g=3,bass=g=3:f=70,\
apad=pad_dur=4,aecho=0.8:0.6:190|430:0.28|0.18,volume=enable='between(t,41.4,41.98)':volume=0.03,afade=t=out:st=47:d=3.5,alimiter=limit=0.95:level=disabled[out]" \
  -map "[out]" -ac 2 -ar 44100 -c:a libvorbis -q:a 6 "$OUT"
echo "$OUT: $(ffprobe -v error -show_entries format=duration -of csv=p=0 "$OUT") s"
