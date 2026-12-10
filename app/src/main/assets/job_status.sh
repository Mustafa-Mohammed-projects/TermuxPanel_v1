J="$HOME/.termuxpanel/jobs"
[ -d "$J" ] || exit 0
for d in "$J"/*/; do
  [ -d "$d" ] || continue
  id=$(basename "$d"); pid=$(cat "$d/pid" 2>/dev/null); ex=$(cat "$d/exit" 2>/dev/null)
  alive=0; rss=0; ticks=0
  if [ -n "$pid" ] && [ -z "$ex" ] && kill -0 "$pid" 2>/dev/null; then
    alive=1; pids="$pid"; q="$pid"
    while [ -n "$(echo $q)" ]; do
      n=""; for p in $q; do n="$n $(pgrep -P "$p" 2>/dev/null)"; done
      pids="$pids $n"; q="$n"
    done
    for p in $pids; do
      r=$(awk '/VmRSS/{print $2}' "/proc/$p/status" 2>/dev/null); rss=$((rss + ${r:-0}))
      t=$(awk '{print $14+$15}' "/proc/$p/stat" 2>/dev/null); ticks=$((ticks + ${t:-0}))
    done
  fi
  size=$(wc -c < "$d/out.log" 2>/dev/null); size=${size:-0}
  kind=$(cat "$d/kind" 2>/dev/null); port=$(cat "$d/port" 2>/dev/null); st=$(cat "$d/start" 2>/dev/null)
  open="-"
  if [ -n "$port" ] && [ "$alive" = "1" ]; then
    if (exec 4<>"/dev/tcp/127.0.0.1/$port") 2>/dev/null; then open=1; else open=0; fi
  fi
  cmd=$(base64 -w0 < "$d/cmd" 2>/dev/null); wd=$(base64 -w0 < "$d/wd" 2>/dev/null); nm=$(base64 -w0 < "$d/name" 2>/dev/null)
  auto=0; [ -f "$d/autorestart" ] && auto=1
  echo "JOB|$id|$alive|${ex:--}|${st:-0}|$rss|$ticks|$size|${kind:--}|${port:--}|$open|$auto|$cmd|$wd|$nm"
done
exit 0
