#!/bin/sh
# Starts the server with an empty database in memory, runs the browser tests, and stops it.
java -jar ../server/target/quiz-review.jar --server.port=8072 \
  --spring.datasource.url='jdbc:h2:mem:e2e;DB_CLOSE_DELAY=-1' > server.log 2>&1 &
server=$!
trap 'kill $server' EXIT
for _ in $(seq 60); do
  curl -sf http://127.0.0.1:8072/api/csrf > /dev/null && break
  kill -0 $server || { cat server.log; exit 1; }
  sleep 1
done
npx playwright test "$@"
