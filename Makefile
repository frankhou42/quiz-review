.PHONY: test

test:
	cd server && mvn -B -q test
