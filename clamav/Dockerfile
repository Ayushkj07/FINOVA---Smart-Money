FROM clamav/clamav:stable

# ClamAV official image includes clamd + freshclam automatic signature updates.
# Default clamd listens on TCP port 3310 for INSTREAM, PING, and VERSION commands.
EXPOSE 3310

HEALTHCHECK --interval=60s --timeout=10s --start-period=120s --retries=3 \
  CMD clamdcheck.sh || exit 1
