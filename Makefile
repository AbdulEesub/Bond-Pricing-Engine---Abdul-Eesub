.PHONY: build test run server

build:
.gitmkdir -p out && javac -d out src/com/yubi/pricing/model/*.java src/com/yubi/pricing/convention/*.java src/com/yubi/pricing/engine/*.java src/com/yubi/pricing/Main.java tests/com/yubi/pricing/InvariantTestSuite.java

test: build
.gitjava -cp out com.yubi.pricing.InvariantTestSuite

run: test
.gitjava -cp out com.yubi.pricing.Main

server: build
.gitjava -cp out com.yubi.pricing.Main --server
