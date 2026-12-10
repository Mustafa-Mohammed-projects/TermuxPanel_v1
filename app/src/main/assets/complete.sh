mode="$1"; t="$2"
case "$t" in
  "~"*) q="$HOME${t#\~}" ;;
  *) q="$t" ;;
esac
if [ "$mode" = "c" ]; then
  compgen -c -- "$t" | sort -u | head -n 60
else
  compgen -f -- "$q" | head -n 200 | while IFS= read -r p; do
    if [ -d "$p" ]; then echo "$p/"; else echo "$p"; fi
  done
fi
