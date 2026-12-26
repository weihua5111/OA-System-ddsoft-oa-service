package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.ControlTestCmd;
import org.flowengine.audit.application.dto.ControlTestDetail;
import org.flowengine.audit.application.dto.SampleExtractCmd;
import org.flowengine.audit.application.dto.SampleItem;
import org.flowengine.audit.application.dto.StepItem;
import org.flowengine.audit.application.dto.TestExecuteCmd;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.entity.ControlTest;
import org.flowengine.audit.domain.model.entity.TestSample;
import org.flowengine.audit.domain.model.entity.TestStep;
import org.flowengine.audit.domain.model.enums.TestConclusion;
import org.flowengine.audit.domain.model.enums.TestPlanStatus;
import org.flowengine.audit.domain.model.enums.TestType;
import org.flowengine.audit.domain.model.query.ControlTestQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.repository.ControlFeedbackRepository;
import org.flowengine.audit.domain.repository.ControlRepository;
import org.flowengine.audit.domain.repository.ControlTestRepository;
import org.flowengine.audit.domain.rule.TestSampleRule;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 控制测试应用服务：计划维护、样本抽取、执行提交、复核、结论回写控制有效性与缺陷候选清单。
 */
@Service
@RequiredArgsConstructor
public class ControlTestAppService {

    private final ControlTestRepository testRepository;

    private final ControlRepository controlRepository;

    private final ControlFeedbackRepository feedbackRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    // ==================== 计划 ====================

    public PageData<ControlTest> pagePlan(ControlTestQuery query) {
        return testRepository.pagePlan(query == null ? new ControlTestQuery() : query);
    }

    public ControlTestDetail planDetail(String id) {
        ControlTest test = requireTest(id);
        return new ControlTestDetail(test, testRepository.listSamples(id), testRepository.listSteps(id));
    }

    @Transactional
    public ControlTest createPlan(ControlTestCmd cmd, String operator) {
        if (cmd == null || !hasText(cmd.controlId())) {
            throw new ServiceException("AUD-TEST-400 受测控制不能为空", 400);
        }
        Control control = controlRepository.findById(cmd.controlId());
        if (control == null) {
            throw new ServiceException("AUD-TEST-404 控制不存在", 404);
        }
        TestSampleRule.assertTestType(cmd.testType());
        if (cmd.populationSize() != null && cmd.populationSize() > 0 && cmd.sampleSize() != null) {
            TestSampleRule.assertSampleSizeEnough(cmd.populationSize(), cmd.sampleSize(), control.getIsKey() == null ? 0 : control.getIsKey());
        }
        String code = codeGenerator.nextControlTest();
        if (testRepository.findByCode(code) != null) {
            throw new ServiceException("AUD-TEST-409 测试编号已存在：" + code, 409);
        }
        LocalDateTime now = LocalDateTime.now();
        ControlTest test = new ControlTest();
        test.setId(newId());
        test.setCode(code);
        test.setControlId(control.getId());
        test.setControlCode(control.getCode());
        test.setControlName(control.getName());
        test.setOrgName(control.getOrgName());
        test.setPeriodStart(cmd.periodStart());
        test.setPeriodEnd(cmd.periodEnd());
        test.setTestType(hasText(cmd.testType()) ? cmd.testType() : TestType.OPERATING.getCode());
        test.setMethod(hasText(cmd.method()) ? cmd.method().trim() : "RANDOM");
        test.setPopulationSize(cmd.populationSize() == null ? 0 : cmd.populationSize());
        test.setSampleSize(cmd.sampleSize() == null ? 0 : cmd.sampleSize());
        test.setConfidenceLevel(hasText(cmd.confidenceLevel()) ? cmd.confidenceLevel() : "95");
        test.setSeed(cmd.seed());
        test.setConclusion(TestConclusion.NA.getCode());
        test.setIsKeyControl(control.getIsKey() == null ? 0 : control.getIsKey());
        test.setDeficiencyCandidate(0);
        test.setTesterId(cmd.testerId());
        test.setTesterName(cmd.testerName());
        test.setStatus(TestPlanStatus.DRAFT.getCode());
        test.setDeviationCount(0);
        test.setRemark(cmd.remark());
        test.setCreatedBy(operator);
        test.setCreatedAt(now);
        test.setUpdatedBy(operator);
        test.setUpdatedAt(now);
        test.setVersion(1);
        testRepository.insert(test);
        opLogger.log("TEST", "PLAN_CREATE", test.getId(), code, "新建控制测试计划：" + control.getName(), null, operator);
        return test;
    }

    @Transactional
    public void updatePlan(String id, ControlTestCmd cmd, String operator) {
        ControlTest test = requireTest(id);
        if (!TestPlanStatus.DRAFT.getCode().equals(test.getStatus())) {
            throw new ServiceException("AUD-TEST-409 仅计划状态的测试可修改", 409);
        }
        if (cmd == null) {
            throw new ServiceException("AUD-TEST-400 入参不能为空", 400);
        }
        TestSampleRule.assertTestType(cmd.testType());
        test.setPeriodStart(cmd.periodStart());
        test.setPeriodEnd(cmd.periodEnd());
        test.setTestType(hasText(cmd.testType()) ? cmd.testType() : test.getTestType());
        test.setMethod(hasText(cmd.method()) ? cmd.method().trim() : test.getMethod());
        test.setPopulationSize(cmd.populationSize() == null ? test.getPopulationSize() : cmd.populationSize());
        test.setSampleSize(cmd.sampleSize() == null ? test.getSampleSize() : cmd.sampleSize());
        test.setConfidenceLevel(hasText(cmd.confidenceLevel()) ? cmd.confidenceLevel() : test.getConfidenceLevel());
        test.setSeed(cmd.seed());
        test.setTesterId(cmd.testerId());
        test.setTesterName(cmd.testerName());
        test.setRemark(cmd.remark());
        test.setUpdatedBy(operator);
        test.setUpdatedAt(LocalDateTime.now());
        testRepository.update(test);
        opLogger.log("TEST", "PLAN_UPDATE", id, test.getCode(), "修改控制测试计划：" + test.getControlName(), null, operator);
    }

    @Transactional
    public void deletePlan(String id, String operator) {
        ControlTest test = requireTest(id);
        if (!TestPlanStatus.DRAFT.getCode().equals(test.getStatus())) {
            throw new ServiceException("AUD-TEST-409 仅计划状态的测试可删除", 409);
        }
        testRepository.deleteSamplesByTest(id);
        testRepository.deleteStepsByTest(id);
        testRepository.softDelete(id);
        opLogger.log("TEST", "PLAN_DELETE", id, test.getCode(), "删除控制测试计划：" + test.getControlName(), null, operator);
    }

    // ==================== 执行 / 复核 ====================

    @Transactional
    public ControlTest execute(String id, TestExecuteCmd cmd, String operator) {
        ControlTest test = requireTest(id);
        if (TestPlanStatus.REVIEWED.getCode().equals(test.getStatus())) {
            throw new ServiceException("AUD-TEST-409 已复核的测试不可再次执行", 409);
        }
        if (cmd == null) {
            throw new ServiceException("AUD-TEST-400 执行入参不能为空", 400);
        }
        TestSampleRule.assertConclusion(cmd.conclusion());
        int key = test.getIsKeyControl() == null ? 0 : test.getIsKeyControl();
        TestSampleRule.assertSampleSizeEnough(test.getPopulationSize() == null ? 0 : test.getPopulationSize(),
                test.getSampleSize() == null ? 0 : test.getSampleSize(), key);

        // 以本次提交替换样本与步骤结果
        testRepository.deleteSamplesByTest(id);
        testRepository.deleteStepsByTest(id);
        int deviation = 0;
        List<SampleItem> samples = cmd.samples() == null ? List.of() : cmd.samples();
        List<TestSample> savedSamples = new ArrayList<>();
        for (SampleItem item : samples) {
            TestSampleRule.assertResult(item.result());
            TestSample sample = new TestSample();
            sample.setId(newId());
            sample.setTestId(id);
            sample.setSampleNo(item.sampleNo());
            sample.setSampleDesc(item.sampleDesc());
            sample.setEvidenceId(item.evidenceId());
            sample.setResult(item.result());
            sample.setExceptionNote(item.exceptionNote());
            sample.setSampledAt(LocalDateTime.now());
            sample.setCreatedBy(operator);
            sample.setCreatedAt(LocalDateTime.now());
            sample.setVersion(1);
            testRepository.insertSample(sample);
            savedSamples.add(sample);
            if ("DEVIATION".equals(item.result())) {
                deviation++;
            }
        }
        List<StepItem> steps = cmd.steps() == null ? List.of() : cmd.steps();
        for (StepItem item : steps) {
            TestSampleRule.assertResult(item.result());
            TestStep step = new TestStep();
            step.setId(newId());
            step.setTestId(id);
            step.setStepNo(item.stepNo() == null ? 1 : item.stepNo());
            step.setProcedure(item.procedure());
            step.setExpectedResult(item.expectedResult());
            step.setActualResult(item.actualResult());
            step.setResult(item.result());
            step.setCreatedBy(operator);
            step.setCreatedAt(LocalDateTime.now());
            step.setVersion(1);
            testRepository.insertStep(step);
        }

        test.setConclusion(cmd.conclusion());
        test.setConclusionNote(cmd.conclusionNote());
        test.setDeviationCount(cmd.deviationCount() != null ? cmd.deviationCount() : deviation);
        boolean invalidKey = TestConclusion.INEFFECTIVE.getCode().equals(cmd.conclusion()) && key == 1;
        test.setDeficiencyCandidate(invalidKey ? 1 : 0);
        test.setStatus(TestPlanStatus.SUBMITTED.getCode());
        test.setUpdatedBy(operator);
        test.setUpdatedAt(LocalDateTime.now());
        testRepository.update(test);

        feedbackControl(test);
        opLogger.log("TEST", "EXECUTE", id, test.getCode(),
                "提交控制测试结论：" + test.getConclusion() + "（偏差 " + test.getDeviationCount() + "）", null, operator);
        return test;
    }

    @Transactional
    public ControlTest review(String id, boolean approved, String comment, String operator) {
        ControlTest test = requireTest(id);
        if (!TestPlanStatus.SUBMITTED.getCode().equals(test.getStatus())) {
            throw new ServiceException("AUD-TEST-409 仅已提交的测试可复核", 409);
        }
        LocalDateTime now = LocalDateTime.now();
        if (approved) {
            test.setStatus(TestPlanStatus.REVIEWED.getCode());
        } else {
            test.setStatus(TestPlanStatus.EXECUTING.getCode());
        }
        test.setReviewerId(operator);
        test.setReviewerName(operator);
        test.setConclusionNote(comment);
        test.setUpdatedBy(operator);
        test.setUpdatedAt(now);
        testRepository.update(test);
        if (approved) {
            feedbackControl(test);
        }
        opLogger.log("TEST", "REVIEW", id, test.getCode(), approved ? "复核通过" : "退回执行",
                Map.of("comment", comment), operator);
        return test;
    }

    // ==================== 样本 ====================

    public List<TestSample> sampleList(String testId) {
        return testRepository.listSamples(testId);
    }

    @Transactional
    public TestSample saveSample(String testId, SampleItem item, String operator) {
        requireTest(testId);
        if (item == null) {
            throw new ServiceException("AUD-TEST-400 样本入参不能为空", 400);
        }
        TestSampleRule.assertResult(item.result());
        TestSample sample = new TestSample();
        sample.setId(newId());
        sample.setTestId(testId);
        sample.setSampleNo(item.sampleNo());
        sample.setSampleDesc(item.sampleDesc());
        sample.setEvidenceId(item.evidenceId());
        sample.setResult(item.result());
        sample.setExceptionNote(item.exceptionNote());
        sample.setSampledAt(LocalDateTime.now());
        sample.setCreatedBy(operator);
        sample.setCreatedAt(LocalDateTime.now());
        sample.setVersion(1);
        testRepository.insertSample(sample);
        opLogger.log("TEST", "SAMPLE_SAVE", sample.getId(), sample.getSampleNo(), "保存测试样本", null, operator);
        return sample;
    }

    @Transactional
    public void deleteSample(String sampleId, String operator) {
        TestSample sample = testRepository.findSampleById(sampleId);
        if (sample == null) {
            throw new ServiceException("AUD-TEST-404 样本不存在", 404);
        }
        testRepository.softDeleteSample(sampleId);
        opLogger.log("TEST", "SAMPLE_DELETE", sampleId, sample.getSampleNo(), "删除测试样本", null, operator);
    }

    /** 样本抽取预览：按总体 / 方法 / 样本量 / 种子确定性抽取，同种子同结果；不落库。 */
    public Map<String, Object> extractSample(SampleExtractCmd cmd) {
        if (cmd == null || cmd.populationSize() == null || cmd.sampleSize() == null) {
            throw new ServiceException("AUD-TEST-400 总体条数与样本量不能为空", 400);
        }
        int key = cmd.isKeyControl() == null ? 0 : cmd.isKeyControl();
        TestSampleRule.assertSampleSizeEnough(cmd.populationSize(), cmd.sampleSize(), key);
        String seed = hasText(cmd.seed()) ? cmd.seed().trim() : "SEED-0";
        List<Integer> indices = TestSampleRule.selectIndices(cmd.populationSize(), cmd.sampleSize(), seed);
        List<String> sampleNos = indices.stream().map(i -> "S-" + String.format("%03d", i + 1)).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("populationSize", cmd.populationSize());
        result.put("sampleSize", cmd.sampleSize());
        result.put("method", cmd.method());
        result.put("seed", seed);
        result.put("indices", indices);
        result.put("sampleNos", sampleNos);
        return result;
    }

    public List<ControlTest> deficiencyCandidates() {
        return testRepository.listDeficiencyCandidates();
    }

    /** 显式触发结论回写控制有效性（result/feedback 接口）。 */
    @Transactional
    public void feedback(String testId, String operator) {
        ControlTest test = requireTest(testId);
        feedbackControl(test);
        opLogger.log("TEST", "FEEDBACK", testId, test.getCode(), "回写控制有效性：" + test.getConclusion(), null, operator);
    }

    // ==================== 内部辅助 ====================

    private void feedbackControl(ControlTest test) {
        Control control = controlRepository.findById(test.getControlId());
        if (control == null) {
            return;
        }
        String effectiveness = mapEffectiveness(test.getConclusion());
        if (effectiveness == null) {
            return;
        }
        boolean designAxis = TestType.DESIGN.getCode().equals(test.getTestType())
                || TestType.WALKTHROUGH.getCode().equals(test.getTestType());
        if (designAxis) {
            feedbackRepository.writeDesignEffectiveness(control.getId(), effectiveness);
        } else {
            feedbackRepository.writeOperatingEffectiveness(control.getId(), effectiveness);
        }
        feedbackRepository.setNextTestAt(control.getId(), test.getNextTestAt());
    }

    private static String mapEffectiveness(String conclusion) {
        if (TestConclusion.NA.getCode().equals(conclusion)) {
            return null;
        }
        return conclusion;
    }

    private ControlTest requireTest(String id) {
        ControlTest test = testRepository.findById(id);
        if (test == null) {
            throw new ServiceException("AUD-TEST-404 控制测试不存在", 404);
        }
        return test;
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
