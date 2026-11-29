#!/bin/sh
# Writes the runtime configuration read by index.html (/config.js) from environment variables.
set -eu

escape() { printf '%s' "$1" | sed 's/\\/\\\\/g; s/"/\\"/g'; }

cat > /usr/share/nginx/html/config.js <<EOF
window.__WASELFLOW_CONFIG__ = {
  oidcAuthority: "$(escape "${OIDC_AUTHORITY:-}")",
  oidcClientId: "$(escape "${OIDC_CLIENT_ID:-}")",
};
EOF
