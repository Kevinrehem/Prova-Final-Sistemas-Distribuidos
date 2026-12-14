.PHONY: logs up down build reset stop1 stop2 stop3 start1 start2 start3

ifeq ($(OS),Windows_NT)
FILTER_CMD = findstr /R "\[ClusterState\] \[EleicaoService\] \[MQTT\] \[Sync\] \[PedidoService\] ERROR Exception"
else
FILTER_CMD = grep -E --line-buffered "\[ClusterState\]|\[EleicaoService\]|\[MQTT\]|\[Sync\]|\[PedidoService\]|ERROR|Exception"
endif

logs:
	docker compose logs -f --tail=20 node1 node2 node3 | $(FILTER_CMD)

up:
	docker compose up -d

build:
	docker compose up --build -d

down:
	docker compose down

destroy:
	docker compose down -v

reset:
	docker compose down -v && docker compose up --build -d

stop1:
	docker compose stop node1

stop2:
	docker compose stop node2

stop3:
	docker compose stop node3

start1:
	docker compose start node1

start2:
	docker compose start node2

start3:
	docker compose start node3