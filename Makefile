# Tailwind CSS (standalone CLI — no Node needed). The built CSS is committed, so this is only needed when you change
# templates/classes.  `make css` once, or `make css-watch` while editing templates.
TAILWIND_VERSION ?= v4.3.3
UNAME_S := $(shell uname -s | tr A-Z a-z)
UNAME_M := $(shell uname -m)
ifeq ($(UNAME_S),darwin)
  TW_OS := macos
else
  TW_OS := linux
endif
ifeq ($(filter $(UNAME_M),arm64 aarch64),)
  TW_ARCH := x64
else
  TW_ARCH := arm64
endif
TW := .bin/tailwindcss
IN := src/main/tailwind/app.css
OUT := src/main/resources/static/css/app.css

.PHONY: css css-watch db run test clean-tw

$(TW):
	@mkdir -p .bin
	curl -sSL -o $(TW) https://github.com/tailwindlabs/tailwindcss/releases/download/$(TAILWIND_VERSION)/tailwindcss-$(TW_OS)-$(TW_ARCH)
	chmod +x $(TW)

css: $(TW)
	$(TW) -i $(IN) -o $(OUT) --minify

css-watch: $(TW)
	$(TW) -i $(IN) -o $(OUT) --watch

db:
	docker compose up -d postgres

run: db
	./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

test:
	./mvnw verify
