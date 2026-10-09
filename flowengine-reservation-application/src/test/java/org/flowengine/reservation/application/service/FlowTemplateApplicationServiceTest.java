package org.flowengine.reservation.application.service;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvFlowStep;
import org.flowengine.reservation.domain.entity.FeRsvFlowTemplate;
import org.flowengine.reservation.domain.repository.FeRsvFlowStepRepository;
import org.flowengine.reservation.domain.repository.FeRsvFlowTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 流程模板应用服务测试。
 * 20261007-chenweihua：覆盖「编码唯一、版本递增、步骤全量替换、删除级联、step_key/executor 白名单」。
 */
@Tag("dev")
@DisplayName("流程模板：编码唯一 / 步骤全量替换 / 白名单校验")
class FlowTemplateApplicationServiceTest {

    private FlowTemplateApplicationService service;
    private StubTemplateRepo templateRepo;
    private StubStepRepo stepRepo;

    @BeforeEach
    void setUp() {
        templateRepo = new StubTemplateRepo();
        stepRepo = new StubStepRepo();
        service = new FlowTemplateApplicationService(templateRepo, stepRepo);
    }

    private static FeRsvFlowStep step(int no, String key, String executor) {
        FeRsvFlowStep s = new FeRsvFlowStep();
        s.setStepNo(no);
        s.setStepKey(key);
        s.setExecutorType(executor);
        s.setEnabled("1");
        s.setAutoSkip("0");
        s.setTimeoutMinutes(30);
        s.setSort(no);
        return s;
    }

    @Test
    @DisplayName("新增：编码唯一时落库并递增填充步骤（templateId 回填）")
    void insertOk() {
        FeRsvFlowTemplate t = new FeRsvFlowTemplate();
        t.setName("标准流程");
        t.setCode("FLOW_STD");
        List<FeRsvFlowStep> steps = List.of(step(1, "accept", "admin"), step(2, "dispatch", "auto"));
        Long id = service.save(t, steps);
        assertNotNull(id);
        assertEquals(1, templateRepo.stored.size());
        assertEquals(1, templateRepo.stored.get(0).getVersion());
        assertEquals(2, stepRepo.steps.size());
        assertTrue(stepRepo.steps.stream().allMatch(s -> s.getTemplateId().equals(id)));
    }

    @Test
    @DisplayName("新增：编码重复被拒绝（不落库）")
    void insertDuplicateCodeRejected() {
        templateRepo.existingCode = "FLOW_DUP";
        FeRsvFlowTemplate t = new FeRsvFlowTemplate();
        t.setName("重复");
        t.setCode("FLOW_DUP");
        assertThrows(RuntimeException.class, () -> service.save(t, List.of()));
        assertTrue(templateRepo.stored.isEmpty());
    }

    @Test
    @DisplayName("修改：版本在原基础上递增一")
    void updateBumpsVersion() {
        FeRsvFlowTemplate existing = new FeRsvFlowTemplate();
        existing.setId(9L);
        existing.setName("旧");
        existing.setCode("FLOW_9");
        existing.setVersion(3);
        templateRepo.stored.add(existing);
        templateRepo.byId.put(9L, existing);

        FeRsvFlowTemplate patch = new FeRsvFlowTemplate();
        patch.setId(9L);
        patch.setName("新");
        patch.setCode("FLOW_9");
        service.save(patch, List.of(step(1, "review", "applicant")));

        assertEquals(4, templateRepo.stored.get(0).getVersion());
        assertEquals("新", templateRepo.stored.get(0).getName());
        // 步骤全量替换：旧的先删除再插新的
        assertEquals(1, stepRepo.steps.size());
    }

    @Test
    @DisplayName("修改：编码与他人重复被拒绝")
    void updateCodeConflictRejected() {
        FeRsvFlowTemplate existing = new FeRsvFlowTemplate();
        existing.setId(9L);
        existing.setName("旧");
        existing.setCode("FLOW_9");
        templateRepo.stored.add(existing);
        templateRepo.byId.put(9L, existing);

        FeRsvFlowTemplate other = new FeRsvFlowTemplate();
        other.setId(10L);
        other.setCode("FLOW_OTHER");
        templateRepo.byCode.put("FLOW_OTHER", other);

        FeRsvFlowTemplate patch = new FeRsvFlowTemplate();
        patch.setId(9L);
        patch.setName("新");
        patch.setCode("FLOW_OTHER");
        assertThrows(RuntimeException.class, () -> service.save(patch, List.of()));
    }

    @Test
    @DisplayName("删除：逻辑删模板 + 级联物理删步骤")
    void deleteCascadesSteps() {
        templateRepo.byId.put(9L, templateWithId(9L));
        stepRepo.steps.add(step(1, "accept", "admin"));
        service.delete(9L);
        assertTrue(templateRepo.deletedIds.contains(9L));
        assertEquals(9L, stepRepo.deletedTemplateId);
    }

    @Test
    @DisplayName("step_key 白名单：非法值被拒绝")
    void invalidStepKeyRejected() {
        FeRsvFlowTemplate t = new FeRsvFlowTemplate();
        t.setName("坏步骤");
        t.setCode("FLOW_BAD");
        List<FeRsvFlowStep> steps = List.of(step(1, "nonsense_key", "admin"));
        assertThrows(RuntimeException.class, () -> service.save(t, steps));
    }

    @Test
    @DisplayName("executor_type 白名单：非法值被拒绝")
    void invalidExecutorRejected() {
        FeRsvFlowTemplate t = new FeRsvFlowTemplate();
        t.setName("坏执行人");
        t.setCode("FLOW_BAD2");
        List<FeRsvFlowStep> steps = List.of(step(1, "accept", "robot"));
        assertThrows(RuntimeException.class, () -> service.save(t, steps));
    }

    private static FeRsvFlowTemplate templateWithId(Long id) {
        FeRsvFlowTemplate t = new FeRsvFlowTemplate();
        t.setId(id);
        t.setName("n");
        t.setCode("C" + id);
        t.setDelFlag("0");
        return t;
    }

    // ===== 仓储替身 =====

    private static class StubTemplateRepo implements FeRsvFlowTemplateRepository {
        private final List<FeRsvFlowTemplate> stored = new ArrayList<>();
        private final java.util.Map<Long, FeRsvFlowTemplate> byId = new java.util.HashMap<>();
        private final java.util.Map<String, FeRsvFlowTemplate> byCode = new java.util.HashMap<>();
        private final List<Long> deletedIds = new ArrayList<>();
        private String existingCode;

        @Override
        public FeRsvFlowTemplate selectById(Long id) {
            return byId.get(id);
        }

        @Override
        public FeRsvFlowTemplate selectByCode(String code) {
            if (existingCode != null && existingCode.equals(code)) {
                FeRsvFlowTemplate t = new FeRsvFlowTemplate();
                t.setId(888L);
                t.setCode(code);
                return t;
            }
            return byCode.get(code);
        }

        @Override
        public PageResult<FeRsvFlowTemplate> selectPage(int pageNum, int pageSize, String status, String keyword) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Long insert(FeRsvFlowTemplate template) {
            if (template.getId() == null) {
                template.setId(100L + stored.size());
            }
            stored.add(template);
            byId.put(template.getId(), template);
            byCode.put(template.getCode(), template);
            return template.getId();
        }

        @Override
        public int update(FeRsvFlowTemplate template) {
            // 模拟 MP updateById：把非 null 字段合并回原对象
            FeRsvFlowTemplate target = byId.get(template.getId());
            if (target == null) {
                return 0;
            }
            if (template.getName() != null) {
                target.setName(template.getName());
            }
            if (template.getCode() != null) {
                target.setCode(template.getCode());
            }
            if (template.getVersion() != null) {
                target.setVersion(template.getVersion());
            }
            if (template.getStatus() != null) {
                target.setStatus(template.getStatus());
            }
            byId.put(template.getId(), target);
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            deletedIds.add(id);
            return 1;
        }
    }

    private static class StubStepRepo implements FeRsvFlowStepRepository {
        private final List<FeRsvFlowStep> steps = new ArrayList<>();
        private Long deletedTemplateId;

        @Override
        public List<FeRsvFlowStep> listByTemplateId(Long templateId) {
            return steps;
        }

        @Override
        public int insert(FeRsvFlowStep step) {
            steps.add(step);
            return 1;
        }

        @Override
        public int deleteByTemplateId(Long templateId) {
            deletedTemplateId = templateId;
            steps.clear();
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }
    }
}