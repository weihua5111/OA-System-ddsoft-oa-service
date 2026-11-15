#!/usr/bin/env bash
set -e
cd /d/dev/oa-service
export MAVEN_OPTS="--enable-native-access=ALL-UNNAMED -Dfile.encoding=UTF-8"
MVN="D:/apache-maven-3.9.14/bin/mvn.cmd"
for pid in $(jps -l 2>/dev/null | grep "flowengine-server.jar" | awk '{print $1}'); do taskkill //F //PID $pid 2>/dev/null || true; done
sleep 2
"$MVN" -f flowengine-exam/pom.xml install "-Dmaven.test.skip=true" -q
echo "EXAM_BUILD_OK"
"$MVN" -o -pl flowengine-server package "-Dmaven.test.skip=true" "-Dmaven.javadoc.skip=true" -q
echo "SERVER_PACKAGE_OK"
nohup java -jar flowengine-server/target/flowengine-server.jar > server-run.log 2>&1 &
echo "SERVER_STARTING"
for i in $(seq 1 40); do
  if grep -q "启动耗时" server-run.log 2>/dev/null; then break; fi
  sleep 3
done
grep "启动耗时" server-run.log | tail -1
node exam-integration.mjs