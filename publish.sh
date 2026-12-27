#!/data/data/com.termux/files/usr/bin/bash
set -Eeuo pipefail

REPO="glejehej7227/mazlauncher"
BRANCH="main"
TAG="v1.1"
APK="app/build/outputs/apk/release/app-release.apk"
TITLE="MazLauncher 1.1"

GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m'

ok()   { echo -e "${GREEN}[OK]${NC} $*"; }
warn() { echo -e "${YELLOW}[!]${NC} $*"; }
fail() { echo -e "${RED}[ERROR]${NC} $*"; exit 1; }

trap 'fail "Сбой на строке $LINENO. Публикация остановлена."' ERR

echo "======================================"
echo "       MAZLAUNCHER PUBLISHER 1.1"
echo "======================================"

cd "$(dirname "$0")"

# 1. Проверка инструментов
for cmd in git gradle gh; do
    command -v "$cmd" >/dev/null 2>&1 ||
        fail "Не найдена команда: $cmd"
done
ok "Инструменты найдены"

# 2. Проверка репозитория
git rev-parse --is-inside-work-tree >/dev/null ||
    fail "Это не Git-репозиторий"

REMOTE="$(git remote get-url origin)"
[[ "$REMOTE" == *"$REPO"* ]] ||
    fail "Неправильный GitHub remote: $REMOTE"

[[ "$(git branch --show-current)" == "$BRANCH" ]] ||
    fail "Переключись на ветку main"

ok "Репозиторий проверен"

# 3. Проверка авторизации
gh auth status >/dev/null ||
    fail "Сначала выполни gh auth login"
ok "GitHub авторизация работает"

# 4. Защита секретов
if git ls-files | grep -Ei '(^|/)(keystore\.properties|.*\.(jks|keystore))$'; then
    fail "Обнаружен отслеживаемый файл подписи!"
fi

# Проверка локальных секретов
if [[ ! -f keystore.properties ]]; then
    fail "Нет keystore.properties. Проверь конфигурацию подписи."
fi

ok "Файлы подписи проверены"

# 5. Проверка версии
grep -q 'versionCode = 2' app/build.gradle.kts ||
    fail "Неверный versionCode"

grep -q 'versionName = "1.1"' app/build.gradle.kts ||
    fail "Неверный versionName"

# 6. Проверка тегов
if git rev-parse "$TAG" >/dev/null 2>&1; then
    fail "Тег $TAG уже существует локально"
fi

if git ls-remote --exit-code --tags origin "refs/tags/$TAG" >/dev/null 2>&1; then
    fail "Тег $TAG уже существует на GitHub"
fi

ok "Версия 1.1 подтверждена"

# 7. Сборка APK
echo
echo "=== СБОРКА RELEASE APK ==="
gradle assembleRelease

[[ -s "$APK" ]] ||
    fail "APK не найден или пуст"

ok "APK собран: $APK"

# 8. Подготовка файлов
echo
echo "=== ПОДГОТОВКА GIT ==="

git add -A

# Убираем резервные копии из индекса
git reset -q -- '*.backup' '*.backup-*' '==="'

# Удаляем локальные секреты из индекса, если они случайно попали туда
git reset -q -- keystore.properties '*.jks' '*.keystore'

# Проверяем список
git diff --cached --check

echo
echo "Файлы для публикации:"
git diff --cached --name-status

# Проверяем, что секреты не попали в staged
if git diff --cached --name-only |
    grep -Ei '(^|/)(keystore\.properties|.*\.(jks|keystore))$'; then
    fail "В индекс попал секретный файл!"
fi

echo
read -r -p "Опубликовать эти изменения? (yes/no): " CONFIRM
[[ "$CONFIRM" == "yes" ]] ||
    fail "Пользователь отменил публикацию"

# 9. Коммит
if ! git diff --cached --quiet; then
    git commit -m "MazLauncher 1.1: weather and update checker"
else
    warn "Нет новых изменений для коммита"
fi

# 10. Проверка перед отправкой
if ! git merge-base --is-ancestor origin/main HEAD; then
    fail "Ветка main разошлась с origin/main. Нужна ручная проверка."
fi

# 11. Push исходников
echo
echo "=== ОТПРАВКА ИСХОДНИКОВ ==="
git push origin "$BRANCH"
ok "Исходники отправлены"

# 12. Создание тега
git tag -a "$TAG" -m "$TITLE"
git push origin "$TAG"
ok "Тег $TAG опубликован"

# 13. Публикация релиза
echo
echo "=== GITHUB RELEASE ==="

gh release create "$TAG" "$APK" \
    --repo "$REPO" \
    --title "$TITLE" \
    --notes "MazLauncher 1.1

Обновления:
- Погодный функционал с геолокацией.
- Проверка обновлений через GitHub Releases.
- Обновлённая система сборки Android.
- Gradle Wrapper.

versionCode: 2
versionName: 1.1"

ok "Релиз опубликован"

echo
echo "======================================"
echo "       ПУБЛИКАЦИЯ ЗАВЕРШЕНА"
echo "======================================"
echo "Репозиторий:"
echo "https://github.com/$REPO"
echo
echo "Релиз:"
echo "https://github.com/$REPO/releases/tag/$TAG"
echo
echo "APK: $APK"
