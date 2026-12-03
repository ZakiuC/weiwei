PYTHON ?= python3
SERIAL ?= 127.0.0.1:5555
APK ?= output/weiwei-api102-test1.apk

.PHONY: prepare build test verify install clean

prepare:
	$(PYTHON) tools/prepare_build.py

build:
	$(PYTHON) migration/build.py

test:
	$(PYTHON) migration/test.py

verify:
	$(PYTHON) migration/verify_apk.py

install:
	adb -s $(SERIAL) install -r -d $(APK)

clean:
	rm -rf migration/build
	rm -f output/*.apk output/build-result.json output/static-verification.json
