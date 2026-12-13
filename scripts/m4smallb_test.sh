#!/bin/bash
# m4smallb takeover: per-domain clean test with machine-lock queuing (throwaway, not committed)
cd /d/dev/_wt_m4small || exit 1
export MAVEN_OPTS="--enable-native-access=ALL-UNNAMED"
MVN=/d/apache-maven-3.9.14/bin/mvn.cmd
mkdir -p /d/tmp
run_domain() {
  local tag=$1 mods=$2
  while ! mkdir /d/dev/_mvn_lock 2>/dev/null; do sleep 30; done
  "$MVN" -B -ntp -Djava.io.tmpdir=D:\\tmp -pl "$mods" clean test > /d/tmp/m4b_$tag.log 2>&1
  local rc=$?
  rmdir /d/dev/_mvn_lock 2>/dev/null
  echo "RESULT $tag rc=$rc"
  grep -aE "Tests run:.*(Failures: [1-9]|Errors: [1-9])|BUILD|ERROR" /d/tmp/m4b_$tag.log | head -15
  grep -acE "^\[INFO\] Tests run" /d/tmp/m4b_$tag.log >/dev/null && grep -aE "Tests run: [0-9]+, Failures: 0, Errors: 0" /d/tmp/m4b_$tag.log | tail -4
}
run_domain notice "flowengine-notice-domain,flowengine-notice-infrastructure,flowengine-notice-application,flowengine-notice-api"
run_domain carousel "flowengine-carousel-domain,flowengine-carousel-infrastructure,flowengine-carousel-application,flowengine-carousel-api"
run_domain configuration "flowengine-configuration-domain,flowengine-configuration-infrastructure,flowengine-configuration-application,flowengine-configuration-api"
run_domain monitor "flowengine-monitor-domain,flowengine-monitor-infrastructure,flowengine-application-monitor,flowengine-monitor-api"
echo ALL_DONE
