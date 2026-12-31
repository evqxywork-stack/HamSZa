#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JAVA_HOME:?Set JAVA_HOME to JDK 17}"
export PATH="$JAVA_HOME/bin:$PATH"
mkdir -p build/core
mapfile -t sources < <(find src/main/java/dev/modguard -name '*.java' ! -name MainActivity.java | sort)
javac --release 8 -encoding UTF-8 -d build/core "${sources[@]}" tests/*.java
java -cp build/core dev.modguard.ScannerTest "$@"
java -cp build/core dev.modguard.DetectionPackTest
java -cp build/core dev.modguard.LogTimelineTest
java -cp build/core dev.modguard.IntegrityTest
java -cp build/core dev.modguard.EvidenceReportTest
java -cp build/core dev.modguard.CapabilitiesTest
java -cp build/core dev.modguard.BytecodeAnalysisTest
java -cp build/core dev.modguard.ConfigScannerTest
java -cp build/core dev.modguard.FolderSnapshotTest
java -cp build/core dev.modguard.CoverageAuditTest
java -cp build/core dev.modguard.GameIntegrityTest
java -cp build/core dev.modguard.CaseStoreTest
java -cp build/core dev.modguard.ResultPresentationTest
java -cp build/core dev.modguard.ParserSafetyTest
java -cp build/core dev.modguard.EvidenceCorrelationTest
java -cp build/core dev.modguard.ReportSizeTest
java -cp build/core dev.modguard.BrandTest
java -cp build/core dev.modguard.ScanOrderTest
