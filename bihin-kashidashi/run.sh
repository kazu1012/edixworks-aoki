#!/bin/sh
# コンパイルして起動する。止めるときは Ctrl + C。
cd "$(dirname "$0")"
javac -encoding UTF-8 -d out src/bihin/*.java && java -cp out bihin.Main "$@"
