/* Minimal declarations for compiling the real firmware translation unit on host. */
#ifndef XMAS_BUTTON_HOST_SDK_SHIM_H
#define XMAS_BUTTON_HOST_SDK_SHIM_H

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

#define CONFIG_XMAS_BUTTON_GPIO_VERIFIED 1
#define CONFIG_XMAS_BUTTON_GPIO 0

typedef int esp_err_t;
#define ESP_OK 0
#define ESP_ERR_NVS_NO_FREE_PAGES 1
#define ESP_ERR_NVS_NEW_VERSION_FOUND 2
#define ESP_ERR_NO_MEM 3
#define ESP_ERROR_CHECK(expression) ((void)(expression))
#define ESP_LOGI(tag, ...) ((void)(tag))
#define ESP_LOGW(tag, ...) ((void)(tag))
#define ESP_LOGE(tag, ...) ((void)(tag))

typedef void *button_handle_t;
typedef struct { int unused; } button_config_t;
typedef struct {
    int gpio_num;
    int active_level;
    bool enable_power_save;
} button_gpio_config_t;
typedef enum {
    BUTTON_SINGLE_CLICK,
    BUTTON_DOUBLE_CLICK,
    BUTTON_PRESS_DOWN,
    BUTTON_LONG_PRESS_HOLD,
} button_event_t;
typedef void (*button_cb_t)(void *, void *);
esp_err_t iot_button_new_gpio_device(const button_config_t *,
                                     const button_gpio_config_t *,
                                     button_handle_t *);
esp_err_t iot_button_register_cb(button_handle_t, button_event_t, const void *,
                                 button_cb_t, void *);

esp_err_t nvs_flash_init(void);
esp_err_t nvs_flash_erase(void);

typedef struct { uint8_t u[16]; } ble_uuid128_t;
#define BLE_UUID128_INIT(...) { .u = { __VA_ARGS__ } }
#define BLE_HS_CONN_HANDLE_NONE UINT16_MAX
#define BLE_HS_FOREVER INT32_MAX
#define BLE_HS_ADV_F_DISC_GEN 0x01
#define BLE_HS_ADV_F_BREDR_UNSUP 0x02
#define BLE_GATT_ACCESS_OP_READ_CHR 1
#define BLE_GATT_ACCESS_OP_WRITE_CHR 2
#define BLE_ATT_ERR_READ_NOT_PERMITTED 0x02
#define BLE_ATT_ERR_WRITE_NOT_PERMITTED 0x03
#define BLE_ATT_ERR_UNLIKELY 0x0e
#define BLE_GATT_SVC_TYPE_PRIMARY 1
#define BLE_GATT_CHR_F_NOTIFY 0x10
#define BLE_GATT_REGISTER_OP_CHR 1
#define BLE_GAP_EVENT_CONNECT 1
#define BLE_GAP_EVENT_DISCONNECT 2
#define BLE_GAP_EVENT_SUBSCRIBE 3
#define BLE_GAP_CONN_MODE_UND 1
#define BLE_GAP_DISC_MODE_GEN 1

struct ble_gatt_access_ctxt { int op; };
struct ble_gatt_chr_def {
    const void *uuid;
    int (*access_cb)(uint16_t, uint16_t, struct ble_gatt_access_ctxt *, void *);
    uint16_t *val_handle;
    uint16_t flags;
};
struct ble_gatt_svc_def {
    int type;
    const void *uuid;
    struct ble_gatt_chr_def *characteristics;
};
struct ble_gatt_register_ctxt { int op; };
struct ble_npl_event { void (*fn)(struct ble_npl_event *); };
struct os_mbuf { uint8_t byte; };
struct ble_gap_adv_params { int conn_mode; int disc_mode; };
struct ble_hs_adv_fields {
    uint8_t flags;
    ble_uuid128_t *uuids128;
    uint8_t num_uuids128;
    uint8_t uuids128_is_complete;
    uint8_t *name;
    uint8_t name_len;
    uint8_t name_is_complete;
};
struct ble_gap_event {
    int type;
    union {
        struct { int status; } connect;
        struct {
            uint16_t conn_handle;
            uint16_t attr_handle;
            uint8_t cur_notify;
        } subscribe;
    };
};
struct ble_hs_cfg_type {
    void (*sync_cb)(void);
    void (*gatts_register_cb)(struct ble_gatt_register_ctxt *, void *);
};
extern struct ble_hs_cfg_type ble_hs_cfg;

int ble_npl_eventq_put(void *, struct ble_npl_event *);
void *nimble_port_get_dflt_eventq(void);
void ble_npl_event_init(struct ble_npl_event *,
                        void (*)(struct ble_npl_event *), void *);
int ble_hs_util_ensure_addr(int);
int ble_hs_id_infer_auto(int, uint8_t *);
int ble_gap_adv_set_fields(const struct ble_hs_adv_fields *);
int ble_gap_adv_rsp_set_fields(const struct ble_hs_adv_fields *);
int ble_gap_adv_start(uint8_t, const void *, int32_t,
                      const struct ble_gap_adv_params *,
                      int (*)(struct ble_gap_event *, void *), void *);
struct os_mbuf *ble_hs_mbuf_from_flat(const void *, uint16_t);
int ble_gatts_notify_custom(uint16_t, uint16_t, struct os_mbuf *);
int ble_gatts_count_cfg(const struct ble_gatt_svc_def *);
int ble_gatts_add_svcs(const struct ble_gatt_svc_def *);
int ble_svc_gap_init(void);
int ble_svc_gatt_init(void);
int ble_svc_gap_device_name_set(const char *);
int nimble_port_init(void);
void nimble_port_run(void);
void nimble_port_freertos_deinit(void);
void nimble_port_freertos_init(void (*)(void *));

struct mock_queue;
typedef struct mock_queue *QueueHandle_t;
typedef int BaseType_t;
#define pdTRUE 1
typedef int portMUX_TYPE;
#define portMUX_INITIALIZER_UNLOCKED 0
#define portENTER_CRITICAL(mux) ((void)(mux))
#define portEXIT_CRITICAL(mux) ((void)(mux))
QueueHandle_t xQueueCreate(unsigned, unsigned);
BaseType_t xQueueReceive(QueueHandle_t, void *, unsigned);
BaseType_t xQueueSend(QueueHandle_t, const void *, unsigned);
BaseType_t xQueueReset(QueueHandle_t);

#endif
