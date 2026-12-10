id="$1"
d="$HOME/.termuxpanel/jobs/$id"
kt() { for c in $(pgrep -P "$1" 2>/dev/null); do kt "$c" "$2"; done; kill -"$2" "$1" 2>/dev/null; }
touch "$d/stopped"
p=$(cat "$d/pid" 2>/dev/null)
[ -n "$p" ] || exit 0
kt "$p" TERM
for i in 1 2 3 4 5 6; do kill -0 "$p" 2>/dev/null || exit 0; sleep 0.5; done
kt "$p" KILL
