#!/bin/sh

# Usage: ci-sign-release.sh UNSIGNED.apk SIGNED.apk NOTES.md
#
# Android installs a new version over an old one only when both are signed with the same
# key. The owner has that key and gives GitHub a copy in two secrets, see
# docs/RELEASING.md. Without them this version gets a key of its own, and its notes say
# what that means.

set -eu

unsigned="$1"
signed="$2"
notes="$3"

folder="$(mktemp -d)"
trap 'rm -rf "${folder}"' EXIT
keystore="${folder}/key.p12"

cat >> "${notes}" <<EOF

**To install Kiroku,** download \`$(basename "${signed}")\` below and open it on your phone. It needs Android 7 or newer.
EOF

if [ -n "${SIGNING_KEY:-}" ] && [ -z "${SIGNING_PASSWORD:-}" ]; then
  message="The secret SIGNING_KEY is there, but SIGNING_PASSWORD is missing. See docs/RELEASING.md."
  if [ "${GITHUB_REF:-}" = "refs/heads/main" ]; then
    echo "::error::${message}"
    exit 1
  fi
  # Nothing is published from here, so all the rest can be checked in the meantime.
  echo "::warning::${message}"
  SIGNING_KEY=""
fi

if [ -n "${SIGNING_KEY:-}" ]; then
  echo "Signing with the key of the owner"
  printf '%s' "${SIGNING_KEY}" | base64 --decode --ignore-garbage > "${keystore}"
else
  echo "GitHub has no key of the owner, so this version gets its own"
  SIGNING_PASSWORD="$(openssl rand -hex 24)"
  export SIGNING_PASSWORD
  keytool -genkeypair -storetype PKCS12 -keystore "${keystore}" -storepass:env SIGNING_PASSWORD \
    -alias kiroku -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Kiroku"
  cat >> "${notes}" <<EOF

**The next version** will not install over this one, because this one is signed with a key of its own. You will have to uninstall it first, which deletes the series you follow in it.
EOF
fi

tools="$(printf '%s\n' "${ANDROID_HOME}"/build-tools/* | sort -V | tail -n 1)"
"${tools}/apksigner" sign --ks "${keystore}" --ks-pass env:SIGNING_PASSWORD --out "${signed}" "${unsigned}"
"${tools}/apksigner" verify --verbose --print-certs "${signed}"
