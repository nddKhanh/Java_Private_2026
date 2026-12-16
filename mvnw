#!/bin/sh
# Downloads Maven once, then runs it.
MVN_VERSION=3.9.9
MVN_DIR="$(cd "$(dirname "$0")" && pwd)/.mvn"
MVN_URL="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/$MVN_VERSION/apache-maven-$MVN_VERSION-bin.tar.gz"
if [ ! -f "$MVN_DIR/apache-maven/bin/mvn" ]; then
  echo "Downloading Maven $MVN_VERSION..."
  rm -rf "$MVN_DIR/unpack" "$MVN_DIR/apache-maven"
  mkdir -p "$MVN_DIR/unpack"
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL --retry 3 -o "$MVN_DIR/maven.tar.gz" "$MVN_URL"
  else
    wget -q -O "$MVN_DIR/maven.tar.gz" "$MVN_URL"
  fi && tar -xzf "$MVN_DIR/maven.tar.gz" -C "$MVN_DIR/unpack" --strip-components 1 &&
    mv "$MVN_DIR/unpack" "$MVN_DIR/apache-maven" || {
      echo "Maven could not be downloaded. Check the Internet connection, then run again."
      exit 1
    }
  rm -f "$MVN_DIR/maven.tar.gz"
fi
exec sh "$MVN_DIR/apache-maven/bin/mvn" "$@"
