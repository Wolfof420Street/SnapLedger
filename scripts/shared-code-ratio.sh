#!/usr/bin/env bash
set -euo pipefail

# Definition of Shared Code Ratio:
#   - Counts non-blank, non-comment Kotlin lines (*.kt) across production source sets only.
#   - Excludes blank lines, single-line comments (//...), and block/KDoc/license comments (/* ... */).
#   - Excludes ALL test source sets (commonTest, jvmTest, androidHostTest, androidDeviceTest, iosTest, test).
#   - Excludes generated code (build/, generated/, composeResources/).
#   - Shared LOC = :core commonMain + :app:shared commonMain.
#   - Platform Client LOC = :core (androidMain, jvmMain, iosMain) + :app:shared (androidMain, jvmMain, iosMain)
#                           + :app:androidApp main + :app:desktopApp main.
#   - Server-side JVM LOC (:server + :sync-host) is reported separately as "not client code, not counted".

count_kt_loc() {
    local total=0
    for dir in "$@"; do
        if [ -d "$dir" ]; then
            local count
            count=$(find "$dir" -type f -name "*.kt" -exec awk '
                BEGIN { in_block = 0; loc = 0 }
                {
                    line = $0
                    gsub(/^[ \t]+|[ \t]+$/, "", line)
                    if (in_block) {
                        if (line ~ /\*\//) {
                            sub(/.*\*\//, "", line)
                            gsub(/^[ \t]+|[ \t]+$/, "", line)
                            in_block = 0
                            if (line != "" && line !~ /^\/\//) loc++
                        }
                        next
                    }
                    if (line == "" || line ~ /^\/\//) next
                    if (line ~ /^\/\*/) {
                        if (line !~ /\*\//) {
                            in_block = 1
                        }
                        next
                    }
                    loc++
                }
                END { print loc + 0 }
            ' {} + | awk '{sum += $1} END {print sum + 0}')
            total=$((total + count))
        fi
    done
    echo "$total"
}

CORE_COMMON=$(count_kt_loc "core/src/commonMain/kotlin")
SHARED_COMMON=$(count_kt_loc "app/shared/src/commonMain/kotlin")
SHARED_LOC=$((CORE_COMMON + SHARED_COMMON))

CORE_PLATFORM=$(count_kt_loc "core/src/androidMain/kotlin" "core/src/jvmMain/kotlin" "core/src/iosMain/kotlin")
SHARED_ANDROID=$(count_kt_loc "app/shared/src/androidMain/kotlin")
SHARED_JVM=$(count_kt_loc "app/shared/src/jvmMain/kotlin")
SHARED_IOS=$(count_kt_loc "app/shared/src/iosMain/kotlin")
ANDROID_APP=$(count_kt_loc "app/androidApp/src/main/kotlin")
DESKTOP_APP=$(count_kt_loc "app/desktopApp/src/main/kotlin")
PLATFORM_LOC=$((CORE_PLATFORM + SHARED_ANDROID + SHARED_JVM + SHARED_IOS + ANDROID_APP + DESKTOP_APP))

TOTAL_CLIENT_LOC=$((SHARED_LOC + PLATFORM_LOC))

SERVER_LOC=$(count_kt_loc "server/src/main/kotlin")
SYNC_HOST_LOC=$(count_kt_loc "sync-host/src/main/kotlin")
TOTAL_SERVER_LOC=$((SERVER_LOC + SYNC_HOST_LOC))

if [ "$TOTAL_CLIENT_LOC" -eq 0 ]; then
    PERCENT="0.00"
else
    PERCENT=$(awk "BEGIN {printf \"%.2f\", ($SHARED_LOC * 100.0) / $TOTAL_CLIENT_LOC}")
fi

echo "=== SnapLedger KMP Shared Code Ratio (Production Code Only) ==="
echo "Shared commonMain:"
echo "  :core commonMain:        $CORE_COMMON"
echo "  :app:shared commonMain:  $SHARED_COMMON"
echo "  Total shared LOC:        $SHARED_LOC"
echo ""
echo "Platform-specific client:"
echo "  :core platformMain:      $CORE_PLATFORM"
echo "  :app:shared androidMain: $SHARED_ANDROID"
echo "  :app:shared jvmMain:     $SHARED_JVM"
echo "  :app:shared iosMain:     $SHARED_IOS"
echo "  :app:androidApp main:    $ANDROID_APP"
echo "  :app:desktopApp main:    $DESKTOP_APP"
echo "  Total platform LOC:      $PLATFORM_LOC"
echo ""
echo "Total client Kotlin LOC:   $TOTAL_CLIENT_LOC"
echo "Shared client percentage:  ${PERCENT}%"
echo ""
echo "Server-side JVM LOC (not client code, not counted):"
echo "  :server main:            $SERVER_LOC"
echo "  :sync-host main:         $SYNC_HOST_LOC"
echo "  Total server-side LOC:   $TOTAL_SERVER_LOC"
