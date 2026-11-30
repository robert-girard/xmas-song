/*
 * Host SIL for the production firmware command queue. Including main.c here is
 * intentional: exercised static functions and data are the real implementation,
 * with only SDK calls replaced by the narrow shim.
 */
#include "sdk_shim.h"
#include "../../main/main.c"

#include <stdio.h>
#include <stdlib.h>

#define MOCK_QUEUE_CAPACITY 32
#define MOCK_NOTIFY_CAPACITY 32

struct mock_queue {
    command_item_t items[MOCK_QUEUE_CAPACITY];
    unsigned head;
    unsigned count;
};

static struct mock_queue queue_state;
static uint8_t notified_commands[MOCK_NOTIFY_CAPACITY];
static uint16_t notified_connections[MOCK_NOTIFY_CAPACITY];
static unsigned notification_count;
static unsigned event_enqueue_count;
struct ble_hs_cfg_type ble_hs_cfg;

static void fail(const char *message)
{
    fprintf(stderr, "FAIL: %s\n", message);
    exit(EXIT_FAILURE);
}

#define CHECK(condition, message) do { \
    if (!(condition)) fail(message); \
} while (0)

static void reset_observations(void)
{
    notification_count = 0;
    event_enqueue_count = 0;
}

static void subscribe(uint16_t conn_handle)
{
    struct ble_gap_event event = { .type = BLE_GAP_EVENT_SUBSCRIBE };
    event.subscribe.conn_handle = conn_handle;
    event.subscribe.attr_handle = command_value_handle;
    event.subscribe.cur_notify = 1;
    CHECK(gap_event(&event, NULL) == 0, "subscribe event should be accepted");
}

static void unsubscribe(uint16_t conn_handle)
{
    struct ble_gap_event event = { .type = BLE_GAP_EVENT_SUBSCRIBE };
    event.subscribe.conn_handle = conn_handle;
    event.subscribe.attr_handle = command_value_handle;
    event.subscribe.cur_notify = 0;
    CHECK(gap_event(&event, NULL) == 0, "unsubscribe event should be accepted");
}

static void test_fifo_delivers_each_command_once(void)
{
    clear_subscription();
    subscribe(7);
    reset_observations();

    button_event(NULL, (void *)(uintptr_t)COMMAND_PLAY_PAUSE);
    button_event(NULL, (void *)(uintptr_t)COMMAND_NEXT);
    button_event(NULL, (void *)(uintptr_t)COMMAND_STOP);
    CHECK(event_enqueue_count == 3, "each accepted gesture should schedule a host event");

    send_commands(NULL);
    CHECK(notification_count == 3, "FIFO should notify every accepted item exactly once");
    CHECK(notified_commands[0] == COMMAND_PLAY_PAUSE &&
          notified_commands[1] == COMMAND_NEXT &&
          notified_commands[2] == COMMAND_STOP, "notifications should preserve FIFO order");
    CHECK(notified_connections[0] == 7 && notified_connections[1] == 7 &&
          notified_connections[2] == 7, "notifications should target stamped connection");
    send_commands(NULL);
    CHECK(notification_count == 3, "draining an empty FIFO must not replay notifications");
}

static void test_unsubscribed_gestures_are_ignored(void)
{
    clear_subscription();
    reset_observations();

    enqueue_command(COMMAND_NEXT);
    send_commands(NULL);
    CHECK(notification_count == 0, "unsubscribed gesture must not notify");
    CHECK(event_enqueue_count == 0, "unsubscribed gesture must not schedule a host event");
}

static void test_stale_producer_is_rejected_when_conn_handle_is_reused(void)
{
    clear_subscription();
    subscribe(11);
    const uint32_t old_generation = subscription_generation;

    /* Model unsubscribe plus real GAP disconnect/connect dispatch reusing the
     * same numeric connection handle. */
    unsubscribe(11);
    struct ble_gap_event disconnected = { .type = BLE_GAP_EVENT_DISCONNECT };
    CHECK(gap_event(&disconnected, NULL) == 0, "disconnect event should be accepted");
    struct ble_gap_event connected = { .type = BLE_GAP_EVENT_CONNECT };
    connected.connect.status = 0;
    CHECK(gap_event(&connected, NULL) == 0, "successful reconnect should be accepted");
    subscribe(11);
    CHECK(subscription_generation != old_generation,
          "resubscription must advance the subscription generation");

    reset_observations();
    /* A producer captured before reset but published afterward is stale even
     * though its connection handle equals the newly subscribed handle. */
    const command_item_t stale = {
        .command = COMMAND_STOP,
        .conn_handle = 11,
        .generation = old_generation,
    };
    CHECK(xQueueSend(command_queue, &stale, 0) == pdTRUE,
          "injecting the delayed old-generation producer should fit in queue");
    button_event(NULL, (void *)(uintptr_t)COMMAND_NEXT);

    send_commands(NULL);
    CHECK(notification_count == 1,
          "old-generation item must be dropped while new-generation item survives");
    CHECK(notified_commands[0] == COMMAND_NEXT,
          "only the first valid command from the new generation should be sent");
    CHECK(notified_connections[0] == 11,
          "new-generation command should retain the reused connection handle");
}

static void test_long_press_hold_emits_stop_once_until_press_reset(void)
{
    command_item_t discarded;
    clear_subscription();
    subscribe(13);
    reset_observations();

    long_press_stop(NULL, NULL);
    long_press_stop(NULL, NULL);
    CHECK(xQueueReceive(command_queue, &discarded, 0) == pdTRUE,
          "first long hold should enqueue Stop");
    CHECK(xQueueReceive(command_queue, &discarded, 0) == 0,
          "repeated long hold should be latched");

    reset_long_press_stop(NULL, NULL);
    long_press_stop(NULL, NULL);
    send_commands(NULL);
    CHECK(notification_count == 1 && notified_commands[0] == COMMAND_STOP,
          "a new press should re-arm one Stop notification");
}

/* Narrow SDK/RTOS mocks. Queue and notification semantics are sufficient to
 * observe production ordering and generation checks; this is not a radio test. */
QueueHandle_t xQueueCreate(unsigned length, unsigned item_size)
{
    CHECK(length <= MOCK_QUEUE_CAPACITY, "queue request exceeds host capacity");
    CHECK(item_size == sizeof(command_item_t), "firmware queue item shape changed");
    queue_state = (struct mock_queue){0};
    return &queue_state;
}

BaseType_t xQueueReceive(QueueHandle_t handle, void *item, unsigned wait)
{
    (void)wait;
    CHECK(handle == &queue_state, "unexpected queue handle");
    if (queue_state.count == 0) return 0;
    *(command_item_t *)item = queue_state.items[queue_state.head];
    queue_state.head = (queue_state.head + 1) % MOCK_QUEUE_CAPACITY;
    --queue_state.count;
    return pdTRUE;
}

BaseType_t xQueueSend(QueueHandle_t handle, const void *item, unsigned wait)
{
    (void)wait;
    CHECK(handle == &queue_state, "unexpected queue handle");
    if (queue_state.count == MOCK_QUEUE_CAPACITY) return 0;
    const unsigned tail = (queue_state.head + queue_state.count) % MOCK_QUEUE_CAPACITY;
    queue_state.items[tail] = *(const command_item_t *)item;
    ++queue_state.count;
    return pdTRUE;
}

BaseType_t xQueueReset(QueueHandle_t handle)
{
    CHECK(handle == &queue_state, "unexpected queue handle");
    queue_state.head = 0;
    queue_state.count = 0;
    return pdTRUE;
}

int ble_npl_eventq_put(void *eventq, struct ble_npl_event *event)
{
    (void)eventq;
    (void)event;
    ++event_enqueue_count;
    return 0;
}

void *nimble_port_get_dflt_eventq(void) { return NULL; }

void ble_npl_event_init(struct ble_npl_event *event,
                        void (*fn)(struct ble_npl_event *), void *arg)
{
    (void)arg;
    event->fn = fn;
}

struct os_mbuf *ble_hs_mbuf_from_flat(const void *data, uint16_t length)
{
    if (length != 1) return NULL;
    struct os_mbuf *mbuf = malloc(sizeof(*mbuf));
    if (mbuf != NULL) mbuf->byte = *(const uint8_t *)data;
    return mbuf;
}

int ble_gatts_notify_custom(uint16_t conn_handle, uint16_t attr_handle,
                            struct os_mbuf *mbuf)
{
    CHECK(attr_handle == command_value_handle, "notification used wrong characteristic");
    CHECK(notification_count < MOCK_NOTIFY_CAPACITY, "notification capture overflow");
    notified_connections[notification_count] = conn_handle;
    notified_commands[notification_count] = mbuf->byte;
    ++notification_count;
    free(mbuf);
    return 0;
}

/* Unused SDK entry points are stubs so the untouched production app_main and
 * advertising setup still compile as part of this real translation unit. */
esp_err_t iot_button_new_gpio_device(const button_config_t *a,
                                     const button_gpio_config_t *b,
                                     button_handle_t *c)
{ (void)a; (void)b; (void)c; return ESP_OK; }
esp_err_t iot_button_register_cb(button_handle_t a, button_event_t b,
                                 const void *c, button_cb_t d, void *e)
{ (void)a; (void)b; (void)c; (void)d; (void)e; return ESP_OK; }
esp_err_t nvs_flash_init(void) { return ESP_OK; }
esp_err_t nvs_flash_erase(void) { return ESP_OK; }
int ble_hs_util_ensure_addr(int a) { (void)a; return 0; }
int ble_hs_id_infer_auto(int a, uint8_t *b) { (void)a; *b = 0; return 0; }
int ble_gap_adv_set_fields(const struct ble_hs_adv_fields *a) { (void)a; return 0; }
int ble_gap_adv_rsp_set_fields(const struct ble_hs_adv_fields *a) { (void)a; return 0; }
int ble_gap_adv_start(uint8_t a, const void *b, int32_t c,
                     const struct ble_gap_adv_params *d,
                     int (*e)(struct ble_gap_event *, void *), void *f)
{ (void)a; (void)b; (void)c; (void)d; (void)e; (void)f; return 0; }
int ble_gatts_count_cfg(const struct ble_gatt_svc_def *a) { (void)a; return 0; }
int ble_gatts_add_svcs(const struct ble_gatt_svc_def *a) { (void)a; return 0; }
int ble_svc_gap_init(void) { return 0; }
int ble_svc_gatt_init(void) { return 0; }
int ble_svc_gap_device_name_set(const char *a) { (void)a; return 0; }
int nimble_port_init(void) { return 0; }
void nimble_port_run(void) {}
void nimble_port_freertos_deinit(void) {}
void nimble_port_freertos_init(void (*a)(void *)) { (void)a; }

int main(void)
{
    command_queue = xQueueCreate(COMMAND_QUEUE_LENGTH, sizeof(command_item_t));
    ble_npl_event_init(&command_event, send_commands, NULL);
    test_fifo_delivers_each_command_once();
    test_unsubscribed_gestures_are_ignored();
    test_stale_producer_is_rejected_when_conn_handle_is_reused();
    test_long_press_hold_emits_stop_once_until_press_reset();
    puts("Firmware host SIL passed: FIFO, subscription gating, stale generation, and Stop latch");
    return EXIT_SUCCESS;
}
