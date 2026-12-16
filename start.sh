#!/bin/sh
# Finds or downloads Node.js, then scripts/play.mjs prepares and starts everything else.
cd "$(dirname "$0")" || exit 1
NODE_VERSION=v22.24.0
NODE_CHECK='const [a,b]=process.versions.node.split(".").map(Number);process.exit(a>22||(a===22&&b>=18)?0:1)'

if [ ! -f scripts/play.mjs ]; then
  echo "scripts/play.mjs was not found. Extract the whole ZIP file first, then run start.sh again."
  exit 1
fi
if command -v npm >/dev/null 2>&1 && node -e "$NODE_CHECK" >/dev/null 2>&1; then
  exec node scripts/play.mjs "$@"
fi
if ! .tools/node/bin/node -e "$NODE_CHECK" >/dev/null 2>&1; then
  case "$(uname -s)-$(uname -m)" in
    Linux-x86_64) ARCH=x64; SUM=041b90ba23e6cdf953295aa9eb437e4eba1e161eb492d52b63c1860ae428a463 ;;
    Linux-aarch64) ARCH=arm64; SUM=c43161714546e5d65752727747aa2cec49248b03429bc26d406a8c1b097cee85 ;;
    *) echo "Install Node.js 22.18 or newer from https://nodejs.org/, then run start.sh again."; exit 1 ;;
  esac
  URL="https://nodejs.org/dist/$NODE_VERSION/node-$NODE_VERSION-linux-$ARCH.tar.gz"
  echo "Downloading Node.js $NODE_VERSION into the game folder, only once..."
  rm -rf .tools/node
  mkdir -p .tools/node
  if command -v curl >/dev/null 2>&1; then
    curl -fL --retry 3 -o .tools/node.tar.gz "$URL"
  else
    wget -O .tools/node.tar.gz "$URL"
  fi && echo "$SUM  .tools/node.tar.gz" | sha256sum -c - >/dev/null &&
    tar -xzf .tools/node.tar.gz -C .tools/node --strip-components 1 &&
    .tools/node/bin/node -e "$NODE_CHECK" || {
      echo "Node.js could not be installed. Check the Internet connection, then run start.sh again."
      exit 1
    }
  rm -f .tools/node.tar.gz
fi
exec .tools/node/bin/node scripts/play.mjs "$@"
