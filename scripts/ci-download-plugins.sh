#!/bin/sh

# Downloads Gradle and the build plugins. The servers they come from fail now and
# then for a moment, which used to end whole jobs before anything was built.

set -eu

for attempt in 1 2 3 4 5; do
  if ./gradlew help --no-daemon --console=plain --no-configuration-cache; then
    exit 0
  fi
  echo "Attempt ${attempt} failed" >&2
  sleep 20
done
exit 1
