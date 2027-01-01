# Menyertakan build upstream hev-socks5-tunnel (submodule di third_party/).
# Menghasilkan libhev-socks5-tunnel.so beserta yaml, lwip, dan hev-task-system.
LOCAL_PATH := $(call my-dir)
include $(LOCAL_PATH)/../../../../third_party/hev-socks5-tunnel/Android.mk
