.DEFAULT_GOAL := up
.PHONY: up down build console client ps logs test test-integration

PROFILE ?= default
export SESSION_FILE ?= /app/sessions/$(PROFILE).json

compose = docker compose

up: .env application.properties
	$(compose) up -d --build --wait swagger socat
	$(compose) exec -T postgres sh -c 'psql -Xq -v ON_ERROR_STOP=1 -U "$$POSTGRES_USER" -d "$$POSTGRES_DB"' < seed.sql
	@address=$$($(compose) port swagger 80) && printf 'Swagger: http://%s/swagger\n' "$$address"

.env:
	@set -eu; umask 077; \
	temporary=$$(mktemp .env.XXXXXX); \
	trap 'rm -f "$$temporary"' EXIT; \
	password=$$(openssl rand -hex 24); \
	sed "s/^DB_PASSWORD=$$/DB_PASSWORD=$$password/" .env.example > "$$temporary"; \
	ln "$$temporary" .env 2>/dev/null || test -f .env

application.properties:
	cp -n application.properties.example application.properties

build:
	$(compose) build app migrate swagger client

test:
	docker compose --env-file /dev/null run --rm -T --build test

test-integration:
	@set -eu; \
	project=booking-coursework-it-$$$$; \
	export DB_NAME=booking_coursework_test DB_USER=booking DB_PASSWORD=integration-only; \
	compose() { docker compose --env-file /dev/null --profile test -p "$$project" "$$@"; }; \
	trap 'compose down --volumes --rmi local' EXIT; \
	compose build test; \
	for source in src/test/java/ru/coursework/booking/integration/*IT.java; do \
		suite=$${source##*/}; \
		suite=$${suite%.java}; \
		compose up -d --wait postgres; \
		compose run --rm -T -e DB_NAME -e DB_USER -e DB_PASSWORD test \
			mvn -B -ntp -o -Dtest="$$suite" test; \
		compose down --volumes; \
	done

console:
	$(compose) exec app java -jar /app/booking.jar --config /app/application.properties --console

client:
	$(compose) run --rm --no-deps --build client --session-file "$$SESSION_FILE"

down:
	$(compose) down

ps:
	$(compose) ps -a

logs:
	$(compose) logs app migrate postgres socat swagger
