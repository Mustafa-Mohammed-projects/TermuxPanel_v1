# args: $1 id  $2 workdir  $3 command  $4 port  $5 token  $6 kind  $7 service-port  $8 autorestart(0/1)  $9 name  ${10} offset
id="$1"; wd="$2"; cmd="$3"; port="$4"; tok="$5"; kind="$6"; sport="$7"; auto="$8"; name="$9"
d="$HOME/.termuxpanel/jobs/$id"
mkdir -p "$d"
rm -f "$d/exit" "$d/stopped" "$d/pid"
printf '%s' "$cmd" > "$d/cmd"; printf '%s' "$wd" > "$d/wd"; printf '%s' "$kind" > "$d/kind"
printf '%s' "$name" > "$d/name"; date +%s > "$d/start"
if [ -n "$sport" ]; then printf '%s' "$sport" > "$d/port"; else rm -f "$d/port"; fi
if [ "$auto" = "1" ]; then : > "$d/autorestart"; else rm -f "$d/autorestart"; fi
[ "$kind" = "service" ] && { termux-wake-lock >/dev/null 2>&1; echo "[panel] started $(date)" >> "$d/out.log"; } || : > "$d/out.log"
nohup bash -c '
  d="$1"; wd="$2"; cmd="$3"
  cd "$wd" 2>/dev/null || cd "$HOME"
  while :; do
    bash -c "$cmd" </dev/null >>"$d/out.log" 2>&1 &
    c=$!; echo "$c" > "$d/pid"
    wait "$c"; rc=$?
    if [ -f "$d/autorestart" ] && [ ! -f "$d/stopped" ]; then
      echo "[panel] exited ($rc), restarting in 3s..." >> "$d/out.log"; sleep 3
    else
      break
    fi
  done
  echo "$rc" > "$d/exit"
' _ "$d" "$wd" "$cmd" >/dev/null 2>&1 &
off="${10:-1}"
