#!/bin/bash
cd /d/dev/_wt_m4small || exit 1
export MAVEN_OPTS="--enable-native-access=ALL-UNNAMED"
MVN=/d/apache-maven-3.9.14/bin/mvn.cmd
while ! mkdir /d/dev/_mvn_lock 2>/dev/null; do sleep 30; done
trap 'rmdir /d/dev/_mvn_lock 2>/dev/null' EXIT
MODS="flowengine-notice-domain,flowengine-notice-infrastructure,flowengine-notice-application,flowengine-notice-api,flowengine-carousel-domain,flowengine-carousel-infrastructure,flowengine-carousel-application,flowengine-carousel-api,flowengine-configuration-domain,flowengine-configuration-infrastructure,flowengine-configuration-application,flowengine-configuration-api,flowengine-monitor-domain,flowengine-monitor-infrastructure,flowengine-application-monitor,flowengine-monitor-api"
"$MVN" -B -ntp -Djava.io.tmpdir=D:\tmp -pl "$MODS" clean install -DskipTests 2>&1 | tail -25
"$MVN" -B -ntp -Djava.io.tmpdir=D:\tmp -pl flowengine-archtest test -Dtest=DomainFrameworkPurityRatchetTests -Dpurity.measure=true -Dpurity.detail=true 2>&1 | grep -E "\[M4\]|BUILD|ERROR" | head -60
