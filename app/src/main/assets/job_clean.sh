# args: $1 id (يحذف مجلد المهمة)؛ بدون وسيط: ينظّف مهام الطرفية المنتهية الأقدم من يوم
J="$HOME/.termuxpanel/jobs"
if [ -n "$1" ]; then rm -rf "${J:?}/$1"; exit 0; fi
for d in "$J"/t-*/; do
  [ -f "$d/exit" ] && [ -n "$(find "$d" -maxdepth 0 -mmin +1440 2>/dev/null)" ] && rm -rf "$d"
done
exit 0
