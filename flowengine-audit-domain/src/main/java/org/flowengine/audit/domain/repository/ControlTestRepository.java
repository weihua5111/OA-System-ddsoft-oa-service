package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.ControlTest;
import org.flowengine.audit.domain.model.entity.TestSample;
import org.flowengine.audit.domain.model.entity.TestStep;
import org.flowengine.audit.domain.model.query.ControlTestQuery;
import org.flowengine.audit.domain.model.query.PageData;

import java.util.List;

/**
 * 控制测试聚合仓储端口（测试计划 / 样本 / 步骤）。
 */
public interface ControlTestRepository {

    PageData<ControlTest> pagePlan(ControlTestQuery query);

    ControlTest findById(String id);

    ControlTest findByCode(String code);

    void insert(ControlTest test);

    void update(ControlTest test);

    void softDelete(String id);

    List<ControlTest> listByControl(String controlId);

    List<ControlTest> listDeficiencyCandidates();

    // ---- 样本 ----
    List<TestSample> listSamples(String testId);

    TestSample findSampleById(String id);

    void insertSample(TestSample sample);

    void updateSample(TestSample sample);

    void softDeleteSample(String id);

    void deleteSamplesByTest(String testId);

    // ---- 步骤 ----
    List<TestStep> listSteps(String testId);

    void insertStep(TestStep step);

    void updateStep(TestStep step);

    void deleteStepsByTest(String testId);
}
