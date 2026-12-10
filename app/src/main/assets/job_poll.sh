# args: $1 id  $2 offset (1-based)
d="$HOME/.termuxpanel/jobs/$1"
if [ -f "$d/exit" ]; then echo "EXIT:$(cat "$d/exit")"; else echo "RUN"; fi
tail -c +"$2" "$d/out.log" 2>/dev/null | head -c 200000
