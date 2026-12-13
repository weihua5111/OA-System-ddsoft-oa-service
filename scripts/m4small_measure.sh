#!/bin/bash
cd /d/dev/_wt_m4small || exit 1
export MAVEN_OPTS="--enable-native-access=ALL-UNNAMED"
MVN=/d/apache-maven-3.9.14/bin/mvn.cmd
while ! mkdir /d/dev/_mvn_lock 2>/dev/null; do sleep 30; done
"$MVN" -B -ntp -Djava.io.tmpdir=D:\tmp -pl flowengine-archtest test -Dtest=DomainFrameworkPurityRatchetTests -Dpurity.measure=true -Dpurity.detail=true > /d/tmp/m4small_measure.log 2>&1
rmdir /d/dev/_mvn_lock
grep -aE "\[M4\]|BUILD" /d/tmp/m4small_measure.log
