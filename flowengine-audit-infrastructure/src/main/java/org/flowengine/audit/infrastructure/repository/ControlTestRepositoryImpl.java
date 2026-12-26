package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.ControlTest;
import org.flowengine.audit.domain.model.entity.TestSample;
import org.flowengine.audit.domain.model.entity.TestStep;
import org.flowengine.audit.domain.model.query.ControlTestQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.repository.ControlTestRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditControlTestDO;
import org.flowengine.audit.infrastructure.dataobject.AuditTestSampleDO;
import org.flowengine.audit.infrastructure.dataobject.AuditTestStepDO;
import org.flowengine.audit.infrastructure.mapper.AuditControlTestMapper;
import org.flowengine.audit.infrastructure.mapper.AuditTestSampleMapper;
import org.flowengine.audit.infrastructure.mapper.AuditTestStepMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 控制测试聚合仓储实现。 */
@Repository("controlTestRepositoryImpl")
@RequiredArgsConstructor
public class ControlTestRepositoryImpl implements ControlTestRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditControlTestMapper testMapper;
    private final AuditTestSampleMapper sampleMapper;
    private final AuditTestStepMapper stepMapper;

    @Override
    public PageData<ControlTest> pagePlan(ControlTestQuery query) {
        LambdaQueryWrapper<AuditControlTestDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditControlTestDO::getIsDeleted, 0);
        if (hasText(query.getControlId())) {
            qw.eq(AuditControlTestDO::getControlId, query.getControlId());
        }
        if (hasText(query.getTestType())) {
            qw.eq(AuditControlTestDO::getTestType, query.getTestType());
        }
        if (hasText(query.getConclusion())) {
            qw.eq(AuditControlTestDO::getConclusion, query.getConclusion());
        }
        if (hasText(query.getStatus())) {
            qw.eq(AuditControlTestDO::getStatus, query.getStatus());
        }
        if (query.getIsKeyControl() != null) {
            qw.eq(AuditControlTestDO::getIsKeyControl, query.getIsKeyControl());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditControlTestDO::getCode, kw).or().like(AuditControlTestDO::getControlName, kw)
                    .or().like(AuditControlTestDO::getControlCode, kw));
        }
        qw.orderByDesc(AuditControlTestDO::getCreatedAt).orderByAsc(AuditControlTestDO::getCode);
        Page<AuditControlTestDO> page = testMapper.selectPage(
                new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())), qw);
        List<ControlTest> rows = page.getRecords().stream().map(ControlTestRepositoryImpl::toTest).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public ControlTest findById(String id) {
        AuditControlTestDO row = testMapper.selectOne(Wrappers.<AuditControlTestDO>lambdaQuery()
                .eq(AuditControlTestDO::getId, id).eq(AuditControlTestDO::getIsDeleted, 0));
        return row == null ? null : toTest(row);
    }

    @Override
    public ControlTest findByCode(String code) {
        AuditControlTestDO row = testMapper.selectOne(Wrappers.<AuditControlTestDO>lambdaQuery()
                .eq(AuditControlTestDO::getCode, code).eq(AuditControlTestDO::getIsDeleted, 0));
        return row == null ? null : toTest(row);
    }

    @Override
    public void insert(ControlTest test) {
        AuditControlTestDO row = new AuditControlTestDO();
        BeanUtils.copyProperties(test, row);
        row.setIsDeleted(0);
        testMapper.insert(row);
    }

    @Override
    public void update(ControlTest test) {
        AuditControlTestDO row = new AuditControlTestDO();
        BeanUtils.copyProperties(test, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((test.getVersion() == null ? 1 : test.getVersion()) + 1);
        testMapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        testMapper.update(null, Wrappers.<AuditControlTestDO>lambdaUpdate()
                .set(AuditControlTestDO::getIsDeleted, 1).set(AuditControlTestDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditControlTestDO::getId, id).eq(AuditControlTestDO::getIsDeleted, 0));
    }

    @Override
    public List<ControlTest> listByControl(String controlId) {
        return testMapper.selectList(Wrappers.<AuditControlTestDO>lambdaQuery()
                .eq(AuditControlTestDO::getControlId, controlId)
                .eq(AuditControlTestDO::getIsDeleted, 0)
                .orderByDesc(AuditControlTestDO::getCreatedAt))
                .stream().map(ControlTestRepositoryImpl::toTest).toList();
    }

    @Override
    public List<ControlTest> listDeficiencyCandidates() {
        return testMapper.selectList(Wrappers.<AuditControlTestDO>lambdaQuery()
                .eq(AuditControlTestDO::getIsDeleted, 0)
                .eq(AuditControlTestDO::getDeficiencyCandidate, 1)
                .isNull(AuditControlTestDO::getDeficiencyId)
                .orderByDesc(AuditControlTestDO::getCreatedAt))
                .stream().map(ControlTestRepositoryImpl::toTest).toList();
    }

    // ==================== 样本 ====================

    @Override
    public List<TestSample> listSamples(String testId) {
        return sampleMapper.selectList(Wrappers.<AuditTestSampleDO>lambdaQuery()
                .eq(AuditTestSampleDO::getTestId, testId)
                .eq(AuditTestSampleDO::getIsDeleted, 0)
                .orderByAsc(AuditTestSampleDO::getSampleNo))
                .stream().map(ControlTestRepositoryImpl::toSample).toList();
    }

    @Override
    public TestSample findSampleById(String id) {
        AuditTestSampleDO row = sampleMapper.selectOne(Wrappers.<AuditTestSampleDO>lambdaQuery()
                .eq(AuditTestSampleDO::getId, id).eq(AuditTestSampleDO::getIsDeleted, 0));
        return row == null ? null : toSample(row);
    }

    @Override
    public void insertSample(TestSample sample) {
        AuditTestSampleDO row = new AuditTestSampleDO();
        BeanUtils.copyProperties(sample, row);
        row.setIsDeleted(0);
        sampleMapper.insert(row);
    }

    @Override
    public void updateSample(TestSample sample) {
        AuditTestSampleDO row = new AuditTestSampleDO();
        BeanUtils.copyProperties(sample, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((sample.getVersion() == null ? 1 : sample.getVersion()) + 1);
        sampleMapper.updateById(row);
    }

    @Override
    public void softDeleteSample(String id) {
        sampleMapper.update(null, Wrappers.<AuditTestSampleDO>lambdaUpdate()
                .set(AuditTestSampleDO::getIsDeleted, 1).set(AuditTestSampleDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditTestSampleDO::getId, id).eq(AuditTestSampleDO::getIsDeleted, 0));
    }

    @Override
    public void deleteSamplesByTest(String testId) {
        sampleMapper.update(null, Wrappers.<AuditTestSampleDO>lambdaUpdate()
                .set(AuditTestSampleDO::getIsDeleted, 1).set(AuditTestSampleDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditTestSampleDO::getTestId, testId).eq(AuditTestSampleDO::getIsDeleted, 0));
    }

    // ==================== 步骤 ====================

    @Override
    public List<TestStep> listSteps(String testId) {
        return stepMapper.selectList(Wrappers.<AuditTestStepDO>lambdaQuery()
                .eq(AuditTestStepDO::getTestId, testId)
                .eq(AuditTestStepDO::getIsDeleted, 0)
                .orderByAsc(AuditTestStepDO::getStepNo))
                .stream().map(ControlTestRepositoryImpl::toStep).toList();
    }

    @Override
    public void insertStep(TestStep step) {
        AuditTestStepDO row = new AuditTestStepDO();
        BeanUtils.copyProperties(step, row);
        row.setIsDeleted(0);
        stepMapper.insert(row);
    }

    @Override
    public void updateStep(TestStep step) {
        AuditTestStepDO row = new AuditTestStepDO();
        BeanUtils.copyProperties(step, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((step.getVersion() == null ? 1 : step.getVersion()) + 1);
        stepMapper.updateById(row);
    }

    @Override
    public void deleteStepsByTest(String testId) {
        stepMapper.update(null, Wrappers.<AuditTestStepDO>lambdaUpdate()
                .set(AuditTestStepDO::getIsDeleted, 1).set(AuditTestStepDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditTestStepDO::getTestId, testId).eq(AuditTestStepDO::getIsDeleted, 0));
    }

    // ==================== 转换 ====================

    private static int pageNum(Integer value) {
        return value == null || value < 1 ? 1 : value;
    }

    private static int pageSize(Integer value) {
        if (value == null || value < 1) {
            return 20;
        }
        return Math.min(value, MAX_PAGE_SIZE);
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static ControlTest toTest(AuditControlTestDO row) {
        ControlTest entity = new ControlTest();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static TestSample toSample(AuditTestSampleDO row) {
        TestSample entity = new TestSample();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static TestStep toStep(AuditTestStepDO row) {
        TestStep entity = new TestStep();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}
