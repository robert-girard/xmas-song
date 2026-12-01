#include <stdbool.h>
#include <string.h>
#include <stdint.h>

#include "button_gpio.h"
#include "iot_button.h"
#include "esp_log.h"
#include "nvs_flash.h"
#include "nimble/nimble_port.h"
#include "nimble/nimble_port_freertos.h"
#include "host/ble_hs.h"
#include "host/ble_hs_id.h"
#include "host/util/util.h"
#include "host/ble_gap.h"
#include "host/ble_gatt.h"
#include "host/ble_uuid.h"
#include "services/gap/ble_svc_gap.h"
#include "services/gatt/ble_svc_gatt.h"
#include "freertos/FreeRTOS.h"
#include "freertos/queue.h"

static const char *TAG = "xmas_button";

#define COMMAND_PLAY_PAUSE 0x01
#define COMMAND_NEXT       0x02
#define COMMAND_STOP       0x04
#define COMMAND_QUEUE_LENGTH 16

typedef struct {
    uint8_t command;
    uint16_t conn_handle;
    uint32_t generation;
} command_item_t;

static const ble_uuid128_t service_uuid = BLE_UUID128_INIT(
    0x7c, 0xea, 0xe3, 0x40, 0xec, 0xa4, 0xd6, 0xba,
    0xf4, 0x42, 0x2b, 0xda, 0x80, 0x3b, 0xf9, 0x55);
static const ble_uuid128_t command_uuid = BLE_UUID128_INIT(
    0x5e, 0x33, 0x53, 0xc0, 0x66, 0xd0, 0xf4, 0x98,
    0x76, 0x41, 0xb7, 0x99, 0x57, 0xa5, 0x06, 0x22);

static uint16_t command_value_handle;
static uint16_t subscribed_conn = BLE_HS_CONN_HANDLE_NONE;
static bool notification_enabled;
static uint32_t subscription_generation;
static portMUX_TYPE subscription_mux = portMUX_INITIALIZER_UNLOCKED;
static uint8_t own_addr_type;
static struct ble_npl_event command_event;
static QueueHandle_t command_queue;
#if CONFIG_XMAS_BUTTON_GPIO_VERIFIED
static button_handle_t button_handle;
static bool long_press_stop_sent;
#endif

static int command_access(uint16_t conn_handle, uint16_t attr_handle,
                          struct ble_gatt_access_ctxt *ctxt, void *arg)
{
    (void)conn_handle;
    (void)attr_handle;
    (void)arg;
    if (ctxt->op == BLE_GATT_ACCESS_OP_READ_CHR) {
        return BLE_ATT_ERR_READ_NOT_PERMITTED;
    }
    if (ctxt->op == BLE_GATT_ACCESS_OP_WRITE_CHR) {
        return BLE_ATT_ERR_WRITE_NOT_PERMITTED;
    }
    return BLE_ATT_ERR_UNLIKELY;
}

static const struct ble_gatt_svc_def services[] = {
    {
        .type = BLE_GATT_SVC_TYPE_PRIMARY,
        .uuid = &service_uuid.u,
        .characteristics = (struct ble_gatt_chr_def[]) {
            {
                .uuid = &command_uuid.u,
                .access_cb = command_access,
                .val_handle = &command_value_handle,
                .flags = BLE_GATT_CHR_F_NOTIFY,
            },
            {0}
        },
    },
    {0}
};

static void gatt_register(struct ble_gatt_register_ctxt *ctxt, void *arg)
{
    (void)arg;
    if (ctxt->op == BLE_GATT_REGISTER_OP_CHR) {
        ESP_LOGI(TAG, "GATT characteristic registered");
    }
}

static void send_commands(struct ble_npl_event *event)
{
    (void)event;
    command_item_t item;
    while (xQueueReceive(command_queue, &item, 0) == pdTRUE) {
        bool current;
        portENTER_CRITICAL(&subscription_mux);
        current = notification_enabled &&
                  subscribed_conn == item.conn_handle &&
                  subscription_generation == item.generation &&
                  item.conn_handle != BLE_HS_CONN_HANDLE_NONE;
        portEXIT_CRITICAL(&subscription_mux);
        if (!current) continue;

        /* The final check and notify both run on the NimBLE host queue. */
        portENTER_CRITICAL(&subscription_mux);
        current = notification_enabled &&
                  subscribed_conn == item.conn_handle &&
                  subscription_generation == item.generation;
        portEXIT_CRITICAL(&subscription_mux);
        if (!current) continue;

        struct os_mbuf *om = ble_hs_mbuf_from_flat(&item.command, sizeof(item.command));
        if (om == NULL) {
            ESP_LOGE(TAG, "Unable to allocate command notification");
            continue;
        }
        const int rc = ble_gatts_notify_custom(item.conn_handle, command_value_handle, om);
        if (rc != 0) ESP_LOGW(TAG, "Notification failed: %d", rc);
    }
}

#if CONFIG_XMAS_BUTTON_GPIO_VERIFIED
static void enqueue_command(uint8_t command)
{
    command_item_t item = { .command = command };
    portENTER_CRITICAL(&subscription_mux);
    const bool active = notification_enabled &&
                        subscribed_conn != BLE_HS_CONN_HANDLE_NONE;
    if (active) {
        item.conn_handle = subscribed_conn;
        item.generation = subscription_generation;
    }
    portEXIT_CRITICAL(&subscription_mux);
    if (active) {
        if (xQueueSend(command_queue, &item, 0) != pdTRUE) {
            ESP_LOGW(TAG, "Command queue full; dropping gesture 0x%02x", command);
            return;
        }
        ble_npl_eventq_put(nimble_port_get_dflt_eventq(), &command_event);
    }
}

static void button_event(void *button_arg, void *user_data)
{
    (void)button_arg;
    enqueue_command((uint8_t)(uintptr_t)user_data);
}

static void reset_long_press_stop(void *button_arg, void *user_data)
{
    (void)button_arg;
    (void)user_data;
    long_press_stop_sent = false;
}

static void long_press_stop(void *button_arg, void *user_data)
{
    (void)button_arg;
    (void)user_data;
    /* BUTTON_LONG_PRESS_HOLD repeats; send once per physical press. */
    if (long_press_stop_sent) return;
    long_press_stop_sent = true;
    enqueue_command(COMMAND_STOP);
}

#endif

static void clear_subscription(void)
{
    if (command_queue != NULL) xQueueReset(command_queue);
    portENTER_CRITICAL(&subscription_mux);
    subscribed_conn = BLE_HS_CONN_HANDLE_NONE;
    notification_enabled = false;
    ++subscription_generation;
    portEXIT_CRITICAL(&subscription_mux);
}

static int gap_event(struct ble_gap_event *event, void *arg)
{
    (void)arg;
    switch (event->type) {
    case BLE_GAP_EVENT_CONNECT:
        if (event->connect.status == 0) {
            clear_subscription();
            ESP_LOGI(TAG, "Connected");
        } else {
            clear_subscription();
            ble_gap_adv_start(own_addr_type, NULL, BLE_HS_FOREVER,
                              &(struct ble_gap_adv_params) {
                                  .conn_mode = BLE_GAP_CONN_MODE_UND,
                                  .disc_mode = BLE_GAP_DISC_MODE_GEN,
                              }, gap_event, NULL);
        }
        return 0;
    case BLE_GAP_EVENT_DISCONNECT:
        clear_subscription();
        ESP_LOGI(TAG, "Disconnected");
        ble_gap_adv_start(own_addr_type, NULL, BLE_HS_FOREVER,
                          &(struct ble_gap_adv_params) {
                              .conn_mode = BLE_GAP_CONN_MODE_UND,
                              .disc_mode = BLE_GAP_DISC_MODE_GEN,
                          }, gap_event, NULL);
        return 0;
    case BLE_GAP_EVENT_SUBSCRIBE:
        if (event->subscribe.attr_handle == command_value_handle) {
            /* Clear old-generation work before making a new subscription visible.
             * A gesture racing this reset is either stamped old and later rejected,
             * or stamped new after publication and remains queued for delivery. */
            if (command_queue != NULL) xQueueReset(command_queue);
            portENTER_CRITICAL(&subscription_mux);
            if (event->subscribe.cur_notify) {
                subscribed_conn = event->subscribe.conn_handle;
                notification_enabled = true;
                ++subscription_generation;
            } else if (subscribed_conn == event->subscribe.conn_handle) {
                notification_enabled = false;
                subscribed_conn = BLE_HS_CONN_HANDLE_NONE;
                ++subscription_generation;
            }
            portEXIT_CRITICAL(&subscription_mux);
        }
        return 0;
    default:
        return 0;
    }
}

static void advertise(void)
{
    struct ble_hs_adv_fields adv = {0};
    struct ble_hs_adv_fields rsp = {0};
    adv.flags = BLE_HS_ADV_F_DISC_GEN | BLE_HS_ADV_F_BREDR_UNSUP;
    adv.uuids128 = (ble_uuid128_t *)&service_uuid;
    adv.num_uuids128 = 1;
    adv.uuids128_is_complete = 1;
    rsp.name = (uint8_t *)"Xmas Button";
    rsp.name_len = strlen("Xmas Button");
    rsp.name_is_complete = 1;
    int rc = ble_gap_adv_set_fields(&adv);
    if (rc == 0) rc = ble_gap_adv_rsp_set_fields(&rsp);
    if (rc != 0) {
        ESP_LOGE(TAG, "Advertising fields failed: %d", rc);
        return;
    }
    const struct ble_gap_adv_params params = {
        .conn_mode = BLE_GAP_CONN_MODE_UND,
        .disc_mode = BLE_GAP_DISC_MODE_GEN,
    };
    rc = ble_gap_adv_start(own_addr_type, NULL, BLE_HS_FOREVER,
                           &params, gap_event, NULL);
    if (rc != 0) ESP_LOGE(TAG, "Advertising start failed: %d", rc);
}

static void on_sync(void)
{
    int rc = ble_hs_util_ensure_addr(0);
    if (rc == 0) rc = ble_hs_id_infer_auto(0, &own_addr_type);
    if (rc != 0) {
        ESP_LOGE(TAG, "BLE address setup failed: %d", rc);
        return;
    }
    advertise();
}

static void nimble_host_task(void *arg)
{
    (void)arg;
    nimble_port_run();
    nimble_port_freertos_deinit();
}

static void init_button(void)
{
#if CONFIG_XMAS_BUTTON_GPIO_VERIFIED
    const button_config_t button_config = {0};
    const button_gpio_config_t gpio_config = {
        .gpio_num = CONFIG_XMAS_BUTTON_GPIO,
        .active_level = 0,
        .enable_power_save = false,
    };
    ESP_ERROR_CHECK(iot_button_new_gpio_device(&button_config, &gpio_config,
                                               &button_handle));
    ESP_ERROR_CHECK(iot_button_register_cb(button_handle, BUTTON_SINGLE_CLICK,
                                            NULL, button_event, (void *)(uintptr_t)COMMAND_PLAY_PAUSE));
    ESP_ERROR_CHECK(iot_button_register_cb(button_handle, BUTTON_DOUBLE_CLICK,
                                            NULL, button_event, (void *)(uintptr_t)COMMAND_NEXT));
    ESP_ERROR_CHECK(iot_button_register_cb(button_handle, BUTTON_PRESS_DOWN,
                                            NULL, reset_long_press_stop, NULL));
    ESP_ERROR_CHECK(iot_button_register_cb(button_handle, BUTTON_LONG_PRESS_HOLD,
                                            NULL, long_press_stop, NULL));
#else
    ESP_LOGW(TAG, "Button GPIO disabled pending verified board wiring");
#endif
}

void app_main(void)
{
    esp_err_t err = nvs_flash_init();
    if (err == ESP_ERR_NVS_NO_FREE_PAGES || err == ESP_ERR_NVS_NEW_VERSION_FOUND) {
        ESP_ERROR_CHECK(nvs_flash_erase());
        err = nvs_flash_init();
    }
    ESP_ERROR_CHECK(err);
    ESP_ERROR_CHECK(nimble_port_init());
    ble_svc_gap_init();
    ble_svc_gatt_init();
    ble_svc_gap_device_name_set("Xmas Button");
    ble_hs_cfg.sync_cb = on_sync;
    ble_hs_cfg.gatts_register_cb = gatt_register;
    command_queue = xQueueCreate(COMMAND_QUEUE_LENGTH, sizeof(command_item_t));
    ESP_ERROR_CHECK(command_queue == NULL ? ESP_ERR_NO_MEM : ESP_OK);
    ble_npl_event_init(&command_event, send_commands, NULL);
    ESP_ERROR_CHECK(ble_gatts_count_cfg(services));
    ESP_ERROR_CHECK(ble_gatts_add_svcs(services));
    init_button();
    nimble_port_freertos_init(nimble_host_task);
}
