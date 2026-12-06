#!/usr/bin/env bash
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"
ENV_FILE="$SCRIPT_DIR/.sonar.env"

PROJECT_KEY="Cicloud_Movil"
SONAR_URL="${SONAR_HOST_URL:-http://localhost:9000}"

if [ ! -f "$ENV_FILE" ]; then
  echo "Error: No se encontró $ENV_FILE con SONAR_TOKEN."
  exit 1
fi

source "$ENV_FILE"

if [ -z "$SONAR_TOKEN" ]; then
  echo "Error: La variable SONAR_TOKEN está vacía en $ENV_FILE."
  exit 1
fi

echo "==> Ejecutando pruebas con cobertura (KMP)..."
(cd "$PROJECT_ROOT" && ./gradlew :composeApp:testDebugUnitTest :composeApp:jacocoTestReport)

echo "==> Iniciando análisis de SonarQube para $PROJECT_KEY (Kotlin Multiplatform)..."
docker run --rm \
  --network="host" \
  -e SONAR_HOST_URL="$SONAR_URL" \
  -e SONAR_TOKEN="$SONAR_TOKEN" \
  -v "$PROJECT_ROOT:/usr/src:z" \
  sonarsource/sonar-scanner-cli \
  -Dproject.settings=/usr/src/.sonar/sonar-project.properties

echo "==> Listo. Revisa el reporte en: $SONAR_URL/dashboard?id=$PROJECT_KEY"
