# Shared Notes app, staged from the reviewed HyperOS 4 APK.
# Manifest's mandatory micloud-sdk reference is removed from the rebuilt APK.
# Refresh the previous 3.2.2.8 cache once. Reject other integrity failures below.
_piano_notes_record := vendor/xiaomi/piano-xiaomi-notes/staged-inputs.json
_piano_notes_old := $(shell grep -q '81510beeda9b87c3120c8835dbaa3faf9fed780aec90b9317904ba897f114e8f' $(_piano_notes_record) 2>/dev/null && echo yes)
ifeq ($(if $(_piano_notes_old),,$(wildcard vendor/xiaomi/piano-xiaomi-notes/Android.bp)),)
_piano_notes_staged := $(shell python3 vendor/xiaomi/piano-xiaomi-notes/stage-originals.py --from-parts >&2 && echo yes)
ifneq ($(_piano_notes_staged),yes)
$(error Staging Xiaomi Notes from vendor/xiaomi/piano-xiaomi-notes/parts failed)
endif
endif
_piano_notes_ok := $(shell python3 vendor/xiaomi/piano-xiaomi-notes/stage-originals.py --check >/dev/null 2>&1 && echo verified)
ifneq ($(_piano_notes_ok),verified)
$(error Xiaomi Notes staged APK failed manifest/integrity verification)
endif
PRODUCT_SOONG_NAMESPACES += vendor/xiaomi/piano-xiaomi-notes
PRODUCT_PACKAGES += MIUINotes
