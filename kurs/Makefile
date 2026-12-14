.DEFAULT_GOAL := up
.PHONY: up down build console client ps logs 

COMPOSE = docker compose

PROFILE ?= default
export SESSION_FILE ?= /app/sessions/$(PROFILE).json

up: .env application.properties
	$(COMPOSE) up --detach --build --wait swagger socat
	@swagger_address=$$($(COMPOSE) port swagger 80) && \
		printf 'Swagger: http://%s/swagger\n' "$$swagger_address"

down:
	$(COMPOSE) down

console:
	$(COMPOSE) exec app java -jar /app/booking.jar --config /app/application.properties --console

client:
	$(COMPOSE) run --rm --no-deps --build client --session-file "$$SESSION_FILE"

ps:
	$(COMPOSE) ps -a

logs:
	$(COMPOSE) logs app migrate postgres socat swagger

build:
	$(COMPOSE) build app migrate swagger client

.env:
	@set -eu; \
	umask 077; \
	temporary_env=$$(mktemp .env.XXXXXX); \
	trap 'rm -f "$$temporary_env"' EXIT; \
	password=$$(openssl rand -hex 24); \
	sed "s/^DB_PASSWORD=$$/DB_PASSWORD=$$password/" .env.example > "$$temporary_env"; \
	ln "$$temporary_env" .env 2>/dev/null || test -f .env

application.properties:
	cp -n application.properties.example application.properties
