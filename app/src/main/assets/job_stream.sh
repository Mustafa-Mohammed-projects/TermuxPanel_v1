# يتطلب المتغيرات: id port tok kind off d
if exec 3<>"/dev/tcp/127.0.0.1/$port" 2>/dev/null; then
  printf '%s %s\n' "$tok" "$id" >&3
  for i in 1 2 3 4 5 6 7 8 9 10; do [ -f "$d/out.log" ] && break; sleep 0.2; done
  tail -c +"$off" -f -s 0.2 "$d/out.log" >&3 2>/dev/null &
  t=$!
  while kill -0 "$t" 2>/dev/null; do
    [ -f "$d/exit" ] && { sleep 0.6; break; }
    sleep 0.4
  done
  kill "$t" 2>/dev/null
  if [ -f "$d/exit" ]; then printf '\n@@TP_EXIT@@%s\n' "$(cat "$d/exit")" >&3 2>/dev/null; fi
  exec 3>&-
else
  echo "[panel] live socket unavailable, polling mode"
fi
# يُبقي مهمة Termux حيّة ما دامت الخدمة تعمل (يحافظ على إشعار Termux الأمامي)
if [ "$kind" = "service" ] && [ ! -f "$d/exit" ]; then
  k="$d/keeper"
  if [ -f "$k" ] && [ "$(cat "$k")" != "$$" ] && kill -0 "$(cat "$k")" 2>/dev/null; then exit 0; fi
  echo "$$" > "$k"
  while [ ! -f "$d/exit" ]; do sleep 5; done
fi
