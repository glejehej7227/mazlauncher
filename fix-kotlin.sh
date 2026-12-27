#!/data/data/com.termux/files/usr/bin/bash

set -e

FILE="app/build.gradle.kts"

echo "=== MazLauncher: исправление Kotlin ==="

if [ ! -f "$FILE" ]; then
    echo "Ошибка: $FILE не найден"
    exit 1
fi

cp "$FILE" "$FILE.backup"

python - <<'PY'
from pathlib import Path
import re

p = Path("app/build.gradle.kts")
s = p.read_text()

s = re.sub(
    r'^\s*id\(["\']org\.jetbrains\.kotlin\.android["\']\)\s*\n',
    '',
    s,
    flags=re.M
)

s = re.sub(
    r'^\s*kotlin\(["\']android["\']\)\s*\n',
    '',
    s,
    flags=re.M
)

p.write_text(s)
print("Конфликтующий Kotlin-плагин удалён.")
PY

echo "=== Остановка Gradle ==="
gradle --stop || true

echo "=== Сборка MazLauncher ==="
gradle assembleDebug

echo "=== ГОТОВО ==="
echo "APK: app/build/outputs/apk/debug/app-debug.apk"
