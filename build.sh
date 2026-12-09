#!/usr/bin/env bash
# Overclocked Launcher — one-command debug build for this VM.
#
#   ./build.sh [gradle-task...]        (default task: assembleDebug)
#
# Sets up everything the sandboxed network requires (see TOOLCHAIN.md):
#   * JDK 17 from ~/workspace/tools/jdk-17
#   * Egress forward proxy on 127.0.0.1:18080 (started if not already running)
#   * TLS 1.2 + IPv4 + egress-CA truststore for every JVM in the build
#   * The Gradle init script that points the daemon at the forwarder
#
# The forward proxy is left running after the build so later builds are fast;
# stop it with:  pkill -f egress-forward-proxy.py
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TOOLS_DIR="$HOME/workspace/tools"
FORWARD_PORT="${FORWARD_PORT:-18080}"

export JAVA_HOME="$TOOLS_DIR/jdk-17"
export PATH="$JAVA_HOME/bin:$PATH"
# TLS 1.2 + IPv4 for every JVM in the build, AND the egress-CA truststore:
# the Gradle wrapper JVM downloads the distribution itself and does not see
# GRADLE_OPTS, so the truststore has to live in JAVA_TOOL_OPTIONS too
# (added 2026-11-30 after the CA rotated and the wrapper download failed
# with PKIX "signature check failed").
export JAVA_TOOL_OPTIONS="-Djdk.tls.client.protocols=TLSv1.2 -Djava.net.preferIPv4Stack=true -Djavax.net.ssl.trustStore=$TOOLS_DIR/egress-ca.jks -Djavax.net.ssl.trustStorePassword=changeit"
export LOCAL_FORWARD_PROXY="127.0.0.1:$FORWARD_PORT"

# Start the egress forward proxy if it isn't already listening.
if ! curl -s -x "http://127.0.0.1:$FORWARD_PORT" -o /dev/null --max-time 5 \
        https://repo.maven.apache.org/maven2/ 2>/dev/null; then
    echo "Starting egress forward proxy on 127.0.0.1:$FORWARD_PORT ..."
    nohup python3 "$TOOLS_DIR/egress-forward-proxy.py" "$FORWARD_PORT" \
        > "$PROJECT_DIR/.forward-proxy.log" 2>&1 &
    for _ in $(seq 1 15); do
        if curl -s -x "http://127.0.0.1:$FORWARD_PORT" -o /dev/null --max-time 5 \
                https://repo.maven.apache.org/maven2/ 2>/dev/null; then
            break
        fi
        sleep 1
    done
fi

cd "$PROJECT_DIR"
GRADLE_OPTS="-Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=$FORWARD_PORT \
-Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=$FORWARD_PORT \
-Djavax.net.ssl.trustStore=$TOOLS_DIR/egress-ca.jks \
-Djavax.net.ssl.trustStorePassword=changeit" \
    ./gradlew --no-daemon -I "$TOOLS_DIR/gradle-proxy.init.gradle.kts" "${@:-assembleDebug}"
