# $1 = base64 chunk, $2 = target path, $3 = w|a (write/append), $4 = 1 if last chunk
tmp="$2.tp.part"
if [ "$3" = "w" ]; then printf '%s' "$1" > "$tmp"; else printf '%s' "$1" >> "$tmp"; fi || exit 1
if [ "$4" = "1" ]; then
  base64 -d "$tmp" > "$2" && rm -f "$tmp" && echo saved
fi
