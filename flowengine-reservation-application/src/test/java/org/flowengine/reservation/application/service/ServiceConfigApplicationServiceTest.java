package org.flowengine.reservation.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.entity.FeRsvServiceRule;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 服务配置应用服务测试（P1-6b：service_type 白名单 fail-closed 校验）。
 * 20261007-chenweihua：见 ServiceTypeEnum 的注释——service_type 决定走哪套
 * 库存逻辑，非法值静默入库会让下单链路在运行时撞上未知分支，比配置期报错难查十倍。
 */
@Tag("dev")
@DisplayName("服务配置：service_type 白名单校验")
class ServiceConfigApplicationServiceTest {

    private ServiceConfigApplicationService service;
    private StubServiceRepository serviceRepo;
    private StubRuleRepository ruleRepo;

    @BeforeEach
    void setUp() {
        serviceRepo = new StubServiceRepository();
        ruleRepo = new StubRuleRepository();
        service = new ServiceConfigApplicationService(serviceRepo, ruleRepo);
    }

    @Test
    @DisplayName("新增：三个合法 service_type 均可通过并落库")
    void insertAcceptsAllValidTypes() {
        for (String type : new String[]{"person", "asset", "virtual"}) {
            FeRsvService s = new FeRsvService();
            s.setCode("SVC_" + type);
            s.setName("服务-" + type);
            s.setServiceType(type);
            Long id = service.insert(s);
            assertEquals(s.getId(), id);
            assertEquals(type, serviceRepo.stored.getServiceType());
        }
    }

    @Test
    @DisplayName("新增：显式传入非法 service_type 被拒绝，不落库")
    void insertRejectsInvalidType() {
        FeRsvService s = new FeRsvService();
        s.setCode("SVC_BAD");
        s.setName("坏服务");
        s.setServiceType("room");
        assertThrows(ServiceException.class, () -> service.insert(s));
        assertEquals(0, serviceRepo.storedCount);
    }

    @Test
    @DisplayName("新增：service_type 为空时回落 person 默认值（合法）")
    void insertDefaultsMissingTypeToPerson() {
        FeRsvService s = new FeRsvService();
        s.setCode("SVC_NULL");
        s.setName("无类型服务");
        s.setServiceType(null);
        service.insert(s);
        assertEquals("person", serviceRepo.stored.getServiceType());
    }

    @Test
    @DisplayName("修改：显式传入非法 service_type 被拒绝，不更新")
    void updateRejectsInvalidType() {
        FeRsvService base = new FeRsvService();
        base.setId(1L);
        base.setCode("SVC_1");
        base.setName("原服务");
        base.setServiceType("person");
        serviceRepo.stored = base;

        FeRsvService patch = new FeRsvService();
        patch.setId(1L);
        patch.setCode("SVC_1");
        patch.setServiceType("invalid_kind");
        assertThrows(ServiceException.class, () -> service.update(patch));
        assertEquals("person", serviceRepo.stored.getServiceType());
    }

    @Test
    @DisplayName("修改：未传 service_type（部分字段更新）不校验、不覆盖原值")
    void updateNullTypeKeepsOriginal() {
        FeRsvService base = new FeRsvService();
        base.setId(1L);
        base.setCode("SVC_1");
        base.setName("原服务");
        base.setServiceType("asset");
        serviceRepo.stored = base;

        FeRsvService patch = new FeRsvService();
        patch.setId(1L);
        patch.setCode("SVC_1");
        patch.setName("改名");
        service.update(patch);
        assertEquals("asset", serviceRepo.stored.getServiceType());
        assertEquals("改名", serviceRepo.stored.getName());
    }

    @Test
    @DisplayName("修改：合法 service_type 正常通过")
    void updateAcceptsValidType() {
        FeRsvService base = new FeRsvService();
        base.setId(1L);
        base.setCode("SVC_1");
        base.setName("原服务");
        base.setServiceType("person");
        serviceRepo.stored = base;

        FeRsvService patch = new FeRsvService();
        patch.setId(1L);
        patch.setCode("SVC_1");
        patch.setServiceType("virtual");
        service.update(patch);
        assertEquals("virtual", serviceRepo.stored.getServiceType());
    }

    // ===== 仓储替身 =====

    private static class StubServiceRepository implements FeRsvServiceRepository {
        private FeRsvService stored;
        private int storedCount = 0;

        @Override
        public FeRsvService selectById(Long id) {
            return stored;
        }

        @Override
        public FeRsvService selectByCode(String code) {
            return stored;
        }

        @Override
        public List<FeRsvService> listPublishedByScene(Long sceneId) {
            return List.of();
        }

        @Override
        public List<FeRsvService> listByScene(Long sceneId) {
            return List.of();
        }

        @Override
        public List<FeRsvService> listPublished(Long sceneId, String bizForm, String keyword) {
            return List.of();
        }

        @Override
        public List<FeRsvService> listByParentId(Long parentId) {
            return List.of();
        }

        @Override
        public List<FeRsvService> listByCategoryPrefix(String categoryPath) {
            return List.of();
        }

        @Override
        public boolean existsChild(Long parentId) {
            return false;
        }

        @Override
        public PageResult<FeRsvService> selectPage(int pageNum, int pageSize, Long sceneId, String bizForm,
                                              String status, String keyword) {
            throw new UnsupportedOperationException("本测试不涉及分页");
        }

        @Override
        public int insert(FeRsvService service) {
            stored = service;
            storedCount++;
            return 1;
        }

        @Override
        public int update(FeRsvService service) {
            // 模拟 MyBatis-Plus updateById 语义：仅覆盖非 null 字段，null 保留原值
            if (stored == null) {
                return 0;
            }
            if (service.getId() != null) {
                stored.setId(service.getId());
            }
            if (service.getCode() != null) {
                stored.setCode(service.getCode());
            }
            if (service.getName() != null) {
                stored.setName(service.getName());
            }
            if (service.getServiceType() != null) {
                stored.setServiceType(service.getServiceType());
            }
            if (service.getStatus() != null) {
                stored.setStatus(service.getStatus());
            }
            return 1;
        }

        @Override
        public int bumpVersion(Long id, Integer version) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            stored = null;
            return 1;
        }

        @Override
        public boolean existsByCode(String code, Long excludeId) {
            return false;
        }
    }

    private static class StubRuleRepository implements FeRsvServiceRuleRepository {
        private boolean hasRules = false;

        @Override
        public List<FeRsvServiceRule> listByServiceId(Long serviceId) {
            return List.of();
        }

        @Override
        public List<FeRsvServiceRule> listByResourceId(Long serviceId, Long resourceId) {
            return List.of();
        }

        @Override
        public FeRsvServiceRule resolveEffective(Long serviceId, Long resourceId) {
            return null;
        }

        @Override
        public FeRsvServiceRule selectById(Long id) {
            return null;
        }

        @Override
        public int insert(FeRsvServiceRule rule) {
            return 1;
        }

        @Override
        public int update(FeRsvServiceRule rule) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public boolean existsByServiceId(Long serviceId) {
            return hasRules;
        }
    }
}