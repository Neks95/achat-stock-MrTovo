#!/usr/bin/env bash
# Initialise complètement la base achat_stock avec son schéma et ses données de test.
# Usage : bash sql/init_db.sh [host] [port] [user]
# Par défaut : host=127.0.0.1 port=3306 user=root (sans mot de passe)
set -euo pipefail

HOST="${1:-127.0.0.1}"
PORT="${2:-3306}"
USER="${3:-root}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

FILES=(
  00_init.sql
  base-2026-12-16-authentification.sql
  base-2026-12-16-da.sql
  base-2026-12-16-da-proforma.sql
  base-2026-12-16-da-priorite.sql
  base-2026-12-16-workflow.sql
  base-2026-12-16-bc.sql
  base-2026-12-16-bl.sql
  base-2026-12-16-br.sql
  base-2026-12-16-br-retour.sql
  base-2026-12-16-facture.sql
  base-2026-12-16-paiement.sql
  base-2026-12-16-audit.sql
  base-2026-12-17-evolution-achat.sql
  base-2026-12-17-notifications.sql
  base-2026-12-17-finance.sql
  base-2026-12-17-logins-departements.sql
)

for f in "${FILES[@]}"; do
  echo ">>> Exécution de $f"
  mysql -h "$HOST" -P "$PORT" -u "$USER" --default-character-set=utf8mb4 < "$SCRIPT_DIR/$f"
done

echo "Base achat_stock initialisée avec succès."
