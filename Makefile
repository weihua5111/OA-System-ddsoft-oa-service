# 本机（Windows）python3 是 WindowsApps 占位程序，退出码 9009；CI（Linux）有真 python3。
# 这里按可用性挑解释器，等价入口见 scripts/ai-native/*.cmd（由 make_cmd_parity.py 对账）。
PYTHON ?= $(shell command -v python3 >/dev/null 2>&1 && echo python3 || (command -v py >/dev/null 2>&1 && echo py || echo python))

# 20261226-chenweihua：CI 与本地共用同一份 verify 任务清单（避免 workflow 与 Makefile 两套口径漂移）。
# 新增/下线 CI 校验任务只改这里；.github/workflows/ai-native-gates.yml 调 make verify-ci。
CI_VERIFY_TASKS ?= GS-03 GS-02 D10-09-01 \
	D1-03-01 D1-03-02 D1-03-03 \
	D2-01-01 D2-02-01 D2-03-01 D2-04-01 D2-05-01 D2-05-02 D2-06-01 D2-07-01 D2-08-01 D2-09-01 D2-10-01 D2-10-02 \
	D3-01-01 D3-01-02 D3-01-03 D3-02-01 D3-02-02 D3-03-01 D3-04-01 D3-05-01 D3-05-02 D3-06-01 D3-07-01 D3-08-01 D3-09-01 \
	D8-01-01 D8-02-01 D8-03-01 D8-04-01 D8-05-01 \
	D10-01-01 D10-02-01 D10-03-01 D10-04-01 D10-05-01 D10-06-01 D10-07-01 D10-08-01 D10-09-01

.PHONY: spec-lint status-check inventory coverage verify verify-ci new-feature ai-native-tests

spec-lint:
	$(PYTHON) scripts/ai-native/spec_lint.py

# 20261226-chenweihua：单一状态源漂移门禁（spec/tasks/status.json 必须与 evidence/registry 一致）。
status-check:
	$(PYTHON) scripts/ai-native/status_source.py --check

# 20261226-chenweihua：CI 一站式校验（spec 契约 + 状态源 + 逐任务 verify）；本地可直接 make verify-ci 复现流水线。
verify-ci: spec-lint status-check
	@set -e; for task in $(CI_VERIFY_TASKS); do \
		echo "==> verify $$task"; \
		$(PYTHON) scripts/ai-native/verify.py --task $$task; \
	done
	@echo "[verify-ci] all $(words $(CI_VERIFY_TASKS)) tasks passed"

inventory:
	$(PYTHON) scripts/ai-native/inventory.py

coverage:
	$(PYTHON) scripts/ai-native/coverage.py

verify:
	@test -n "$(TASK)" || (echo "TASK is required, e.g. make verify TASK=GS-03" && exit 1)
	$(PYTHON) scripts/ai-native/verify.py --task $(TASK)

new-feature:
	@test -n "$(ARGS)" || (echo "ARGS is required" && exit 1)
	$(PYTHON) scripts/ai-native/new_feature.py $(ARGS)

ai-native-tests:
	$(PYTHON) -m unittest discover -s scripts/ai-native/tests -p "test_*.py" -v