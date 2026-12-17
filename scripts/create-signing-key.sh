#!/usr/bin/env bash
# Creates GeoImage's signing key and stores it as two secrets in the GitHub repo.
# Run it once, on your own computer. Needs keytool (from any JDK) and the GitHub CLI, logged in.
set -euo pipefail

REPO="${REPO:-kashish1809/GeoImage}"
FOLDER="${KEY_FOLDER:-$HOME/geoimage-signing}"
KEY="$FOLDER/geoimage-release.jks"

command -v keytool >/dev/null || { echo "keytool is missing. Install a JDK, for example: sudo pacman -S jdk17-openjdk"; exit 1; }
command -v gh >/dev/null || { echo "The GitHub CLI is missing. Install it, for example: sudo pacman -S github-cli"; exit 1; }
gh auth status >/dev/null 2>&1 || { echo "Log in to GitHub first: gh auth login"; exit 1; }

if [ -e "$KEY" ]; then
  echo "Using the key that is already in $KEY"
  read -rsp "Its password: " SIGNING_PASSWORD; echo
else
  echo "Choose a password for the signing key (at least 6 characters)."
  read -rsp "Password: " SIGNING_PASSWORD; echo
  read -rsp "Same password again: " AGAIN; echo
  [ "$SIGNING_PASSWORD" = "$AGAIN" ] || { echo "The passwords don't match. Nothing was created."; exit 1; }
  [ "${#SIGNING_PASSWORD}" -ge 6 ] || { echo "The password is too short. Nothing was created."; exit 1; }
fi
export SIGNING_PASSWORD

if [ ! -e "$KEY" ]; then
  mkdir -p "$FOLDER"
  chmod 700 "$FOLDER"
  keytool -genkeypair -keystore "$KEY" -storetype PKCS12 -alias geoimage \
    -keyalg RSA -keysize 4096 -validity 10950 -dname "CN=GeoImage" -storepass:env SIGNING_PASSWORD
  chmod 600 "$KEY"
fi
keytool -list -keystore "$KEY" -alias geoimage -storepass:env SIGNING_PASSWORD >/dev/null || { echo "That password doesn't open the key."; exit 1; }

base64 < "$KEY" | gh secret set SIGNING_KEYSTORE --repo "$REPO"
printf '%s' "$SIGNING_PASSWORD" | gh secret set SIGNING_PASSWORD --repo "$REPO"

echo
echo "Done. The key is in $KEY"
echo "Back up that file and its password somewhere safe. If you lose either one, updates can't"
echo "install over the app people already have."
echo
read -rp "Publish v1.0 on GitHub now? [y/N] " ANSWER
if [ "$ANSWER" = y ] || [ "$ANSWER" = Y ]; then
  gh workflow run release.yml --repo "$REPO" -f version=v1.0
  echo "Started. It takes about 10 minutes: https://github.com/$REPO/actions"
fi
