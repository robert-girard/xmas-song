# ESP32 firmware

The firmware advertises the Xmas Button BLE service and sends one-byte button commands using the notify-only protocol in [`../PROTOCOL.md`](../PROTOCOL.md).

## Requirements and one-time setup

- ESP-IDF 6.1.1 with the ESP32 target toolchain installed. Activate the ESP-IDF environment in the shell before using `idf.py`.
- The ESP-IDF Component Manager resolves dependencies from the checked-in `dependencies.lock`, including Espressif Button 4.2.3. No floating component version is used.
- The current `sdkconfig.defaults` enables active-low BOOT on GPIO0 for the verified KeeYees ESP32-D0WDQ6 revision 1.0. For another board, verify BOOT wiring and adjust or disable `CONFIG_XMAS_BUTTON_GPIO_VERIFIED` and the configured GPIO before building.

## Build

From the repository root in an activated ESP-IDF 6.1.1 shell:

```sh
cd firmware
idf.py set-target esp32  # first configuration, or when changing targets
idf.py build
```

The firmware image is `build/xmas_button.bin` relative to this directory. The project target and dependency versions are recorded in the generated project configuration and `dependencies.lock`.
