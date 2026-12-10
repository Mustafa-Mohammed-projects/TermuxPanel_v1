package com.termuxpanel.app.data

/** تصنيفات الأوامر الجاهزة. */
enum class Cat(val ar: String, val en: String) {
    SYSTEM("النظام", "System"),
    PACKAGES("الحزم", "Packages"),
    NETWORK("الشبكة", "Network"),
    FILES("الملفات", "Files"),
    DEV("البرمجة", "Development"),
    TOOLS("أدوات", "Tools"),
    TERMUX("Termux", "Termux"),
}

/**
 * أمر جاهز. [editFirst] = الأمر يحتوي قيماً يجب تعديلها قبل التشغيل،
 * لذلك يُنصح بإدراجه في الطرفية بدل تشغيله مباشرة.
 */
data class Ready(
    val cat: Cat,
    val ar: String,
    val en: String,
    val cmd: String,
    val editFirst: Boolean = false,
) {
    fun title(lang: String) = if (lang == "ar") ar else en
}

object Catalog {
    val all: List<Ready> = listOf(
        // ───── النظام ─────
        Ready(Cat.SYSTEM, "معلومات النظام", "System info",
            "uname -a; echo; getprop ro.product.model; getprop ro.build.version.release"),
        Ready(Cat.SYSTEM, "الذاكرة", "Memory",
            "head -n 6 /proc/meminfo"),
        Ready(Cat.SYSTEM, "المساحة المتاحة", "Disk space",
            "df -h \$PREFIX \$HOME"),
        Ready(Cat.SYSTEM, "أكبر المجلدات في HOME", "Largest folders in HOME",
            "du -sh ~/* ~/.[!.]* 2>/dev/null | sort -rh | head -n 15"),
        Ready(Cat.SYSTEM, "أكثر العمليات (أول 20)", "Top processes (first 20)",
            "ps -ef | head -n 20"),
        Ready(Cat.SYSTEM, "مدة التشغيل", "Uptime", "uptime"),
        Ready(Cat.SYSTEM, "متغيرات البيئة", "Environment variables",
            "env | sort | head -n 40"),
        Ready(Cat.SYSTEM, "التاريخ والوقت", "Date and time", "date"),
        Ready(Cat.SYSTEM, "المستخدم الحالي", "Current user", "id; whoami"),
        Ready(Cat.SYSTEM, "إيقاف عملية بالاسم", "Kill a process by name",
            "pkill -f NAME", editFirst = true),

        // ───── الحزم ─────
        Ready(Cat.PACKAGES, "تحديث كل الحزم", "Update all packages",
            "pkg update -y && pkg upgrade -y"),
        Ready(Cat.PACKAGES, "عدد الحزم المثبّتة", "Installed package count",
            "dpkg-query -f '.\\n' -W | wc -l"),
        Ready(Cat.PACKAGES, "تنظيف ذاكرة الحزم", "Clean package cache",
            "apt clean && echo OK"),
        Ready(Cat.PACKAGES, "إزالة الحزم غير المستخدمة", "Remove unused packages",
            "apt autoremove -y"),
        Ready(Cat.PACKAGES, "إصلاح الحزم المكسورة", "Fix broken packages",
            "apt --fix-broken install -y"),
        Ready(Cat.PACKAGES, "مصادر الحزم", "Package sources",
            "cat \$PREFIX/etc/apt/sources.list"),
        Ready(Cat.PACKAGES, "تثبيت حزمة", "Install a package",
            "pkg install -y PACKAGE", editFirst = true),

        // ───── الشبكة ─────
        Ready(Cat.NETWORK, "عناوين الشبكة", "Network addresses",
            "ip -brief addr 2>/dev/null || ifconfig"),
        Ready(Cat.NETWORK, "عنوان IP العام", "Public IP",
            "curl -s https://api.ipify.org; echo"),
        Ready(Cat.NETWORK, "اختبار الاتصال (ping)", "Connectivity test (ping)",
            "ping -c 4 8.8.8.8"),
        Ready(Cat.NETWORK, "المنافذ المفتوحة", "Open ports",
            "ss -tuln 2>/dev/null || netstat -tuln"),
        Ready(Cat.NETWORK, "تثبيت أدوات الشبكة", "Install network tools",
            "pkg install -y nmap dnsutils net-tools curl wget"),
        Ready(Cat.NETWORK, "تشغيل خادم SSH (المنفذ 8022)", "Start SSH server (port 8022)",
            "pkg install -y openssh && sshd && echo \"sshd on 8022 — user: \$(whoami)\""),
        Ready(Cat.NETWORK, "إيقاف خادم SSH", "Stop SSH server",
            "pkill sshd && echo stopped"),
        Ready(Cat.NETWORK, "تنزيل ملف", "Download a file",
            "curl -L -O URL", editFirst = true),

        // ───── الملفات ─────
        Ready(Cat.FILES, "عرض تفصيلي", "Detailed listing", "ls -lah"),
        Ready(Cat.FILES, "أحدث الملفات", "Newest files", "ls -lt | head -n 15"),
        Ready(Cat.FILES, "حجم المجلد الحالي", "Current folder size", "du -sh ."),
        Ready(Cat.FILES, "شجرة المجلدات", "Folder tree",
            "pkg install -y tree && tree -L 2"),
        Ready(Cat.FILES, "بحث عن ملف بالاسم", "Find a file by name",
            "find . -iname '*NAME*'", editFirst = true),
        Ready(Cat.FILES, "بحث عن نص داخل الملفات", "Search text in files",
            "grep -rn \"TEXT\" .", editFirst = true),
        Ready(Cat.FILES, "ضغط مجلد", "Compress a folder",
            "tar -czf archive.tar.gz FOLDER", editFirst = true),
        Ready(Cat.FILES, "فك ضغط أرشيف", "Extract an archive",
            "tar -xzf archive.tar.gz", editFirst = true),
        Ready(Cat.FILES, "جعل سكربت قابلاً للتنفيذ", "Make a script executable",
            "chmod +x script.sh", editFirst = true),

        // ───── البرمجة ─────
        Ready(Cat.DEV, "تثبيت Python", "Install Python",
            "pkg install -y python && python --version"),
        Ready(Cat.DEV, "تحديث pip", "Upgrade pip",
            "pip install --upgrade pip"),
        Ready(Cat.DEV, "تثبيت Node.js", "Install Node.js",
            "pkg install -y nodejs && node -v && npm -v"),
        Ready(Cat.DEV, "تثبيت Git", "Install Git",
            "pkg install -y git && git --version"),
        Ready(Cat.DEV, "إعداد هوية Git", "Set Git identity",
            "git config --global user.name \"NAME\" && git config --global user.email \"me@example.com\"",
            editFirst = true),
        Ready(Cat.DEV, "تثبيت مترجم C/C++", "Install C/C++ toolchain",
            "pkg install -y clang make cmake"),
        Ready(Cat.DEV, "تثبيت Rust", "Install Rust", "pkg install -y rust"),
        Ready(Cat.DEV, "تثبيت Go", "Install Go", "pkg install -y golang"),
        Ready(Cat.DEV, "تثبيت Java 17", "Install Java 17", "pkg install -y openjdk-17"),
        Ready(Cat.DEV, "تثبيت المحررات nano و vim", "Install nano and vim",
            "pkg install -y nano vim"),

        // ───── أدوات ─────
        Ready(Cat.TOOLS, "معلومات الجهاز (fastfetch)", "Device info (fastfetch)",
            "pkg install -y fastfetch && fastfetch --pipe"),
        Ready(Cat.TOOLS, "تثبيت ffmpeg", "Install ffmpeg", "pkg install -y ffmpeg"),
        Ready(Cat.TOOLS, "تثبيت yt-dlp", "Install yt-dlp", "pkg install -y yt-dlp"),
        Ready(Cat.TOOLS, "ضغط وفك ضغط (zip/7z)", "Archive tools (zip/7z)",
            "pkg install -y zip unzip p7zip"),
        Ready(Cat.TOOLS, "تثبيت jq لمعالجة JSON", "Install jq for JSON",
            "pkg install -y jq"),
        Ready(Cat.TOOLS, "تثبيت Termux:API (أوامر termux-*)", "Install Termux:API (termux-* commands)",
            "pkg install -y termux-api"),

        // ───── Termux ─────
        Ready(Cat.TERMUX, "معلومات Termux", "Termux info",
            "termux-info | head -n 25"),
        Ready(Cat.TERMUX, "هل السماح للتطبيقات الخارجية مفعّل؟", "Is external-apps access enabled?",
            "grep allow-external-apps ~/.termux/termux.properties || echo 'not set'"),
        Ready(Cat.TERMUX, "مجلدات التخزين المشتركة", "Shared storage folders",
            "ls -la ~/storage 2>&1 || echo 'run termux-setup-storage inside Termux'"),
        Ready(Cat.TERMUX, "نسخة احتياطية إلى التخزين", "Backup to shared storage",
            "tar -zcf ~/storage/shared/termux-backup.tar.gz -C /data/data/com.termux/files ./home ./usr && echo done"),
        Ready(Cat.TERMUX, "تطبيق تغييرات termux.properties", "Reload termux.properties",
            "termux-reload-settings && echo OK"),
    )
}
