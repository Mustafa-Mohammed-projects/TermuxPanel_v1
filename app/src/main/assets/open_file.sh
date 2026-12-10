f="$1"
[ -f "$f" ] || { echo "@@ERR@@"; exit 0; }
sz=$(wc -c < "$f")
if [ "$sz" -gt 200000 ]; then echo "@@BIG@@$sz"; exit 0; fi
if [ "$sz" -eq 0 ] || grep -qI . "$f"; then cat -- "$f"; else echo "@@BINARY@@"; fi
