.PHONY: build test test-integration run console client up down logs

build:
	docker compose build app

test:
	docker compose run --rm -T --build test

test-integration:
	@set -eu; \
	project=booking-coursework-it-$$$$; \
	export DB_NAME=booking_coursework_test DB_USER=booking DB_PASSWORD=integration-only; \
	compose() { docker compose --env-file /dev/null --profile test -p "$$project" "$$@"; }; \
	trap 'compose down --volumes --rmi local' EXIT; \
	for source in src/test/java/ru/coursework/booking/integration/*IT.java; do \
		suite=$${source##*/}; \
		suite=$${suite%.java}; \
		compose up -d --wait postgres; \
		compose run --rm -T --build -e DB_NAME -e DB_USER -e DB_PASSWORD test \
			mvn -B -ntp -o -Dtest="$$suite" test; \
		compose down --volumes --rmi local; \
	done

run:
	docker compose run --rm -T --service-ports --build app

console:
	docker compose stop app
	docker compose run --rm --service-ports --build app --config /app/application.properties --console

client:
	docker compose run --rm --no-deps --build client

up:
	docker compose up -d --build --wait app socat

down:
	docker compose down

logs:
	docker compose logs app postgres socat
