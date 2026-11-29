#!/bin/sh
# Topics used by WaselFlow (keep in sync with docs/MANUAL_SETUP.md). Safe to run repeatedly.
set -eu

BOOTSTRAP="${KAFKA_ADMIN_BOOTSTRAP:-kafka:9092}"
PARTITIONS="${KAFKA_TOPIC_PARTITIONS:-3}"
REPLICATION="${KAFKA_TOPIC_REPLICATION:-1}"

for topic in \
  waselflow.core.customers.v1 \
  waselflow.core.orders.v1
do
  /opt/kafka/bin/kafka-topics.sh --bootstrap-server "$BOOTSTRAP" --create --if-not-exists \
    --topic "$topic" --partitions "$PARTITIONS" --replication-factor "$REPLICATION" \
    --config retention.ms=604800000
  echo "topic ready: $topic"
done
