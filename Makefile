PYTHON ?= python3

.PHONY: spec-lint inventory coverage verify new-feature ai-native-tests

spec-lint:
	$(PYTHON) scripts/ai-native/spec_lint.py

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