#!/usr/bin/env bash
# Pushes the current feature branch, merges it into main and pushes main.
# Never deletes the branch, never opens a pull request. Run ONLY after QA passed.
# Usage: scripts/ship.sh
set -e
cd "$(dirname "$0")/.."
BRANCH="$(git rev-parse --abbrev-ref HEAD)"
case "$BRANCH" in feature/*) ;; *) echo "Not on a feature/* branch ($BRANCH). Stopping."; exit 1;; esac
[ -z "$(git status --porcelain)" ] || { echo "Uncommitted changes. Stopping."; exit 1; }
git push -u origin "$BRANCH"
git checkout main
git merge --no-ff "$BRANCH" -m "Merge $BRANCH"
git push origin main
echo "SHIPPED: $BRANCH merged into main and pushed (branch kept)"
