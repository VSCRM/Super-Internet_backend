#!/usr/bin/env bash
#
# push-image.sh — builds the backend Docker image and pushes it to GitHub Container Registry,
# so Render can run the ready image (no build on Render, no secrets inside the image).
#
# Run from the backend root (next to Dockerfile):
#   export GHCR_TOKEN=<GitHub token with write:packages>   # only needed once per shell
#   ./push-image.sh 1.0.0
#
# Render runs linux/amd64. Override only if needed:  PLATFORM=linux/arm64 ./push-image.sh 1.0.0

set -euo pipefail

VERSION="${1:?usage: ./push-image.sh <version>, for example 1.0.0}"
GHCR_USER="${GHCR_USER:-vscrm}"
IMAGE="ghcr.io/${GHCR_USER}/super-internet-backend:${VERSION}"
PLATFORM="${PLATFORM:-linux/amd64}"

command -v docker >/dev/null 2>&1 || { echo "ERROR: 'docker' is not installed." >&2; exit 1; }
[ -f Dockerfile ] || { echo "ERROR: run this from the backend root (Dockerfile not found)." >&2; exit 1; }
docker info >/dev/null 2>&1 || { echo "ERROR: the Docker daemon is not running." >&2; exit 1; }

if [ -n "${GHCR_TOKEN:-}" ]; then
  echo "${GHCR_TOKEN}" | docker login ghcr.io -u "${GHCR_USER}" --password-stdin
fi

echo "==> Building ${IMAGE} for ${PLATFORM}"
docker buildx build --platform "${PLATFORM}" -t "${IMAGE}" --load .

# Safety check: a real env file must never be baked into the image.
if docker run --rm --platform "${PLATFORM}" --entrypoint sh "${IMAGE}" -c 'test -f /app/.env || test -f /app/JWT.env' >/dev/null 2>&1; then
  echo "ERROR: an env file exists inside the image — it would leak your secrets." >&2
  exit 1
fi

echo "==> Pushing ${IMAGE}"
docker push "${IMAGE}"

echo
echo "Done. In Render: your service -> Settings -> Image -> set"
echo "  ${IMAGE}"
echo "then Manual Deploy. Environment variables stay as they are."
