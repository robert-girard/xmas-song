#!/usr/bin/env bash
set -euo pipefail

script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
tmp_dir="$(mktemp -d)"
trap 'rm -rf "$tmp_dir"' EXIT

# Generate empty include placeholders outside the repository. sdk_shim.h is
# force-included, so real SDK include names resolve without checking in fake SDK
# headers alongside the test.
while IFS= read -r header; do
  [[ -z "$header" ]] && continue
  mkdir -p "$tmp_dir/include/$(dirname -- "$header")"
  : > "$tmp_dir/include/$header"
done <<'HEADERS'
button_gpio.h
iot_button.h
esp_log.h
nvs_flash.h
nimble/nimble_port.h
nimble/nimble_port_freertos.h
host/ble_hs.h
host/ble_hs_id.h
host/util/util.h
host/ble_gap.h
host/ble_gatt.h
host/ble_uuid.h
services/gap/ble_svc_gap.h
services/gatt/ble_svc_gatt.h
freertos/FreeRTOS.h
freertos/queue.h
HEADERS

ulimit -t 20
ulimit -v 262144
timeout 25s cc \
  -std=c11 -Wall -Wextra -Werror -Wno-unused-parameter \
  -include "$script_dir/sdk_shim.h" \
  -I "$tmp_dir/include" \
  "$script_dir/main_host_sil.c" \
  -o "$tmp_dir/firmware-host-sil"
timeout 3s "$tmp_dir/firmware-host-sil"
