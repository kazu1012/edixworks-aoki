#!/bin/sh
# CSVの読み書きの確認を動かす。
cd "$(dirname "$0")"
javac -encoding UTF-8 -d out src/bihin/*.java test/bihin/*.java && java -cp out bihin.CsvStoreTest
