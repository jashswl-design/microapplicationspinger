TAG ?= 1.0
NET := microapp-net

.PHONY: all build up test tomcat-check status menu clean

all: build up test

build:
	@echo "=== Building 5 Micro Application Images + Status Dashboard (Tag: $(TAG)) ==="
	@for i in 1 2 3 4 5; do \
		echo "--- Building Dockerfile.service$$i -> micro-app-service$$i:$(TAG) ---"; \
		docker build -f Dockerfile.service$$i -t micro-app-service$$i:$(TAG) . || exit 1; \
	done
	@echo "--- Building Dockerfile.status -> micro-app-status:$(TAG) ---"
	docker build -f Dockerfile.status -t micro-app-status:$(TAG) .

up:
	chmod 755 scripts/deploy.sh scripts/ping_menu.sh
	./scripts/deploy.sh $(TAG)

test:
	@echo "=== Running BVT / Sanity Tests with curl (Ports 9090-9095) ==="
	@for i in 1 2 3 4 5; do \
		PORT=$$((9090 + i)); \
		curl -sf "http://localhost:$$PORT/health" || exit 1; \
	done
	@echo "=== Testing Service 1 -> Service 2 over $(NET) ==="
	@curl -sf "http://localhost:9091/ping?target=2"
	@curl -sf "http://localhost:9092/messages" | grep -q "Service 1 Pinged you" && \
		echo "BVT PASSED: Service 2 confirmed 'Service 1 Pinged you'"
	@echo "=== Testing Service 1 -> Random ==="
	@curl -sf "http://localhost:9091/ping?target=random"
	@echo "=== Checking Port 9090 Status Dashboard ==="
	@curl -sf "http://localhost:9090/status-text"

tomcat-check:
	docker exec service1 ls -lrt /usr/local/tomcat/webapps/
	docker logs service2 | tail -10

status:
	docker ps --filter "network=$(NET)"
	docker network inspect $(NET) --format '{{range .Containers}}{{.Name}} -> {{.IPv4Address}}{{"\n"}}{{end}}'

menu:
	./scripts/ping_menu.sh

clean:
	-docker rm -f service1 service2 service3 service4 service5 status-monitor
	-docker network rm $(NET)