#!/usr/bin/env bash
# Démarre l'instance locale de MariaDB (espace utilisateur, sans sudo) si elle n'est pas déjà active.
# Utile quand le service système mariadb n'est pas disponible.
set -euo pipefail

DATA_DIR="${HOME}/.local/share/mariadb-data"
RUN_DIR="${HOME}/.local/share/mariadb-run"
SOCKET="${RUN_DIR}/mysql.sock"
PID_FILE="${RUN_DIR}/mysqld.pid"
LOG_FILE="${RUN_DIR}/error.log"

if mysql -h 127.0.0.1 -P 3306 -u root -e "SELECT 1" >/dev/null 2>&1; then
  echo "MariaDB est déjà démarré sur 127.0.0.1:3306."
  exit 0
fi

mkdir -p "$DATA_DIR" "$RUN_DIR"
if [ ! -d "$DATA_DIR/mysql" ]; then
  mariadb-install-db --datadir="$DATA_DIR" --auth-root-authentication-method=normal --skip-test-db
fi

nohup /usr/sbin/mariadbd \
  --datadir="$DATA_DIR" \
  --socket="$SOCKET" \
  --port=3306 \
  --bind-address=127.0.0.1 \
  --pid-file="$PID_FILE" \
  --log-error="$LOG_FILE" \
  > "${RUN_DIR}/stdout.log" 2>&1 &

for _ in $(seq 1 20); do
  if mysql -h 127.0.0.1 -P 3306 -u root -e "SELECT 1" >/dev/null 2>&1; then
    echo "MariaDB démarré sur 127.0.0.1:3306."
    exit 0
  fi
  sleep 0.5
done

echo "Échec du démarrage de MariaDB. Voir $LOG_FILE" >&2
exit 1
