.PHONY: build run test e2e compare
JAR = server/target/quiz-review.jar

build:
	cd web && npm ci --no-audit --no-fund && npm run build
	rm -rf server/src/main/resources/static
	cp -r web/dist server/src/main/resources/static
	cd server && mvn -B -q package -DskipTests

run: build # http://127.0.0.1:8070, sign in as ada / ada-demo or ben / ben-demo
	java -jar $(JAR)

test:
	cd server && mvn -B -q test

e2e: build
	cd e2e && npm ci --no-audit --no-fund && sh run.sh

compare: # 16 runs of Claude Code, about an hour; needs a signed-in `claude`. Finished runs are kept.
	python3 experiment/run.py --out $(or $(OUT),out/results)
