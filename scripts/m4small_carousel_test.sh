#!/bin/bash
cd /d/dev/_wt_m4small || exit 1
export MAVEN_OPTS="--enable-native-access=ALL-UNNAMED"
MVN=/d/apache-maven-3.9.14/bin/mvn.cmd
while ! mkdir /d/dev/_mvn_lock 2>/dev/null; do sleep 30; done
"$MVN" -B -ntp -Djava.io.tmpdir=D:\tmp -pl flowengine-carousel-domain,flowengine-carousel-infrastructure,flowengine-carousel-application,flowengine-carousel-api clean test > /d/tmp/m4_carousel.log 2>&1
rc=$?
rmdir /d/dev/_mvn_lock
grep -aE "Tests run|BUILD|ERROR" /d/tmp/m4_carousel.log | tail -30
exit $rc
