#!/bin/zsh
set -e
PKG=io.github.endruch.bodylog
RCV=$PKG/com.gymlog.app.admin.AdminReceiver
FILES=/sdcard/Android/data/$PKG/files
ADB=${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}

q() { python3 -I -c 'import shlex,sys;print(shlex.quote(sys.argv[1]),end="")' "$1"; }

bcast() {
  local cmd="am broadcast -n $RCV"
  for a in "$@"; do cmd+=" $(q "$a")"; done
  $ADB shell "$cmd" >/dev/null
  $ADB shell cat $FILES/admin_result.json; echo
}

square() {
  python3 -I - "$1" "$2" <<'PY'
import sys
from PIL import Image, ImageChops
im = Image.open(sys.argv[1]).convert("RGBA")
bb = im.getbbox()
if bb is None or bb == (0, 0) + im.size:
    bg = Image.new("RGBA", im.size, (255, 255, 255, 255))
    bb = ImageChops.difference(im, bg).convert("L").point(lambda v: 255 if v > 12 else 0).getbbox()
im = im.crop(bb) if bb else im
w, h = im.size; side = int(max(w, h) * 1.08)
sq = Image.new("RGBA", (side, side), (0, 0, 0, 0))
sq.paste(im, ((side - w) // 2, (side - h) // 2), im)
sq.resize((512, 512), Image.LANCZOS).save(sys.argv[2], quality=85, method=6)
PY
}

push_image() {
  local tmp=$(mktemp -t gymlog).webp
  square "$2" "$tmp"
  bcast --es cmd refresh >/dev/null
  $ADB shell "rm -f $FILES/images/$1.*"
  $ADB push "$tmp" "$FILES/images/$1.webp" >/dev/null 2>&1
  rm -f "$tmp"
  bcast --es cmd refresh >/dev/null
}

case "$1" in
  list)   bcast --es cmd list ;;
  add)
    out=$(bcast --es cmd add --es name "$2" --es desc "${3:-}" --es cat "${5:-calisthenics}")
    echo "$out"
    if [[ -n "$4" ]]; then
      id=$(echo "$out" | python3 -I -c 'import sys,json;print(json.load(sys.stdin)["id"])')
      push_image "$id" "$4" && echo "image -> $id.webp"
    fi ;;
  update) bcast --es cmd update --el id "$2" --es name "$3" --es desc "$4" ;;
  image)  push_image "$2" "$3" && echo "image -> $2.webp" ;;
  delete) bcast --es cmd delete --el id "$2"; $ADB shell "rm -f $FILES/images/$2.*" ;;
  session) bcast --es cmd add_session --es json "$(cat "$2")" ;;
  sessions) bcast --es cmd list_sessions ;;
  delete-session) bcast --es cmd delete_session --el id "$2" ;;
  workout) bcast --es cmd add_workout --es json "$(cat "$2")" ;;
  schedule) bcast --es cmd schedule --es json "$(cat "$2")" ;;
  workouts) bcast --es cmd list_workouts ;;
  report) if [[ -n "$2" ]]; then bcast --es cmd report --es from "$2"; else bcast --es cmd report; fi ;;
  unschedule-from) bcast --es cmd unschedule_from --es date "$2" ;;
  *) sed -n '2,16p' "$0"; exit 1 ;;
esac
