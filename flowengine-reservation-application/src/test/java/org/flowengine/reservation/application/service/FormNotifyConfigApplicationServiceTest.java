package org.flowengine.reservation.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvFormDef;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.entity.FeRsvServiceRule;
import org.flowengine.reservation.domain.repository.FeRsvFormDefRepository;
import org.flowengine.reservation.domain.repository.FeRsvNotifyTplRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 表单与通知配置测试。
 * 20261007-chenweihua：表单版本号是订单快照能否还原历史数据的唯一依据，
 * 「选项变化不升版本、结构变化才升」这条规则写错不会报错，
 * 只会让历史订单在管理员改过表单后对不上，因此必须有测试把它钉住。
 */
@Tag("dev")
@DisplayName("表单与通知配置")
class FormNotifyConfigApplicationServiceTest {

    /** 主键 -> 表单定义，替身仓储只服务本测试 */
    private final Map<Long, FeRsvFormDef> formStore = new LinkedHashMap<>();

    private final FeRsvFormDefRepository formRepository = new FeRsvFormDefRepository() {
        @Override
        public FeRsvFormDef selectByServiceAndType(Long serviceId, String formType) {
            return formStore.values().stream()
                    .filter(f -> serviceId.equals(f.getServiceId()) && formType.equals(f.getFormType()))
                    // 与实现一致：同一服务同类型取 version 最大那份
                    .max((a, b) -> Integer.compare(a.getVersion(), b.getVersion()))
                    .orElse(null);
        }

        @Override
        public List<FeRsvFormDef> listByServiceId(Long serviceId) {
            // 与实现一致：每种类型只返回 version 最大的当前版本
            return formStore.values().stream()
                    .filter(f -> serviceId.equals(f.getServiceId()))
                    .collect(java.util.stream.Collectors.groupingBy(FeRsvFormDef::getFormType,
                            java.util.stream.Collectors.toList()))
                    .values().stream()
                    .map(list -> list.stream()
                            .max((a, b) -> Integer.compare(a.getVersion(), b.getVersion()))
                            .orElseThrow())
                    .toList();
        }

        @Override
        public FeRsvFormDef selectVersion(Long serviceId, String formType, Integer version) {
            return formStore.values().stream()
                    .filter(f -> serviceId.equals(f.getServiceId())
                            && formType.equals(f.getFormType())
                            && version.equals(f.getVersion()))
                    .findFirst().orElse(null);
        }

        @Override
        public FeRsvFormDef selectById(Long id) {
            return formStore.get(id);
        }

        @Override
        public int insert(FeRsvFormDef formDef) {
            // 真实库由 MP 的 IdType.ASSIGN_ID 回填雪花主键，替身必须补上这一步：
            // 业务代码新增版本时会先 setId(null) 让 MP 重新赋值，
            // 替身若直接把 null 当 key 存入，会把在库记录整条覆盖掉，
            // 表现为「旧版本没保留」，那是替身的缺陷而非被测代码的行为
            if (formDef.getId() == null) {
                long nextId = formStore.keySet().stream()
                        .filter(java.util.Objects::nonNull)
                        .mapToLong(Long::longValue)
                        .max().orElse(0L) + 1;
                formDef.setId(nextId);
            }
            formStore.put(formDef.getId(), formDef);
            return 1;
        }

        @Override
        public int update(FeRsvFormDef formDef) {
            formStore.put(formDef.getId(), formDef);
            return 1;
        }

        @Override
        public int maxVersion(Long serviceId, String formType) {
            return selectByServiceAndType(serviceId, formType) == null
                    ? 0 : selectByServiceAndType(serviceId, formType).getVersion();
        }

        @Override
        public int deleteById(Long id) {
            return id != null && formStore.remove(id) != null ? 1 : 0;
        }

        /** 本类用例只测通知配置逻辑，分页检索不在覆盖面内，返回空页即可 */
        @Override
        public PageResult<FeRsvFormDef> selectPage(
                int pageNum, int pageSize,
                Long serviceId, String formType, String keyword) {
            return PageResult.empty(pageNum, pageSize);
        }
    };

    /** 服务替身：始终返回一个存在的服务，让用例聚焦表单逻辑本身 */
    private final FeRsvServiceRepository serviceRepository = new FeRsvServiceRepository() {
        @Override
        public FeRsvService selectById(Long id) {
            FeRsvService service = new FeRsvService();
            service.setId(id);
            service.setCode("svc-" + id);
            return service;
        }

        @Override
        public FeRsvService selectByCode(String code) {
            return null;
        }

        @Override
        public List<FeRsvService> listPublishedByScene(Long sceneId) {
            return List.of();
        }

        @Override
        public List<FeRsvService> listPublished(Long sceneId, String bizForm, String keyword) {
            return List.of();
        }

        @Override
        public List<FeRsvService> listByScene(Long sceneId) {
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
        public PageResult<FeRsvService> selectPage(
                int pageNum, int pageSize,
                Long sceneId, String bizForm, String status, String keyword) {
            throw new UnsupportedOperationException("本测试不涉及分页");
        }

        @Override
        public int insert(FeRsvService service) {
            return 1;
        }

        @Override
        public int update(FeRsvService service) {
            return 1;
        }

        @Override
        public int bumpVersion(Long id, Integer version) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public boolean existsByCode(String code, Long excludeId) {
            return false;
        }
    };

    private FormNotifyConfigApplicationService service() {
        return new FormNotifyConfigApplicationService(formRepository, new NoopNotifyTplRepository(),
                serviceRepository);
    }

    @Test
    @DisplayName("首次保存表单从版本 1 起")
    void firstSaveStartsAtVersionOne() {
        FeRsvFormDef form = new FeRsvFormDef();
        form.setId(1L);
        form.setServiceId(100L);
        form.setFormType("apply");
        form.setFormName("申请表单");
        form.setFormContent("{\"fields\":[{\"prop\":\"name\"}]}");

        service().saveForm(form);

        assertEquals(1, form.getVersion(), "首次创建的表单版本必须是 1，否则订单快照指向不存在的版本");
        assertEquals("0", form.getDelFlag(), "未显式指定时逻辑删除标记应补 0");
        assertEquals("0", form.getStatus(), "未显式指定时状态应补启用");
    }

    @Test
    @DisplayName("表单结构变化时新增版本且保留旧版本")
    void contentChangeCreatesNewVersionKeepingOld() {
        FeRsvFormDef first = new FeRsvFormDef();
        first.setId(1L);
        first.setServiceId(100L);
        first.setFormType("apply");
        first.setFormName("申请表单");
        first.setFormContent("{\"fields\":[{\"prop\":\"name\"}]}");
        service().saveForm(first);

        FeRsvFormDef second = new FeRsvFormDef();
        second.setServiceId(100L);
        second.setFormType("apply");
        second.setFormName("申请表单");
        second.setFormContent("{\"fields\":[{\"prop\":\"name\"},{\"prop\":\"idCard\"}]}");
        service().saveForm(second);

        assertEquals(2, second.getVersion(), "结构变了必须升版本，否则历史订单渲染不出当时的字段");
        assertEquals(2, formStore.size(),
                "旧版本必须保留：原地覆盖会让引用该版本的历史订单失去还原依据");
    }

    @Test
    @DisplayName("仅选项变化不升版本")
    void optionOnlyChangeKeepsVersion() {
        FeRsvFormDef first = new FeRsvFormDef();
        first.setId(1L);
        first.setServiceId(100L);
        first.setFormType("apply");
        first.setFormName("申请表单");
        first.setFormContent("{\"fields\":[]}");
        first.setFormOption("{\"reason\":[\"A\",\"B\"]}");
        service().saveForm(first);

        FeRsvFormDef second = new FeRsvFormDef();
        second.setServiceId(100L);
        second.setFormType("apply");
        second.setFormName("申请表单");
        second.setFormContent("{\"fields\":[]}");
        second.setFormOption("{\"reason\":[\"A\",\"B\",\"C\"]}");
        service().saveForm(second);

        assertEquals(1, second.getVersion(),
                "只改下拉选项不该升版本：升了会让所有历史订单指向一个从未被下单用过的表单版本");
    }

    @Test
    @DisplayName("表单内容为空时拒绝保存")
    void emptyContentRejected() {
        FeRsvFormDef form = new FeRsvFormDef();
        form.setId(1L);
        form.setServiceId(100L);
        form.setFormType("apply");
        form.setFormName("申请表单");
        form.setFormContent("  ");

        ServiceException e = assertThrows(ServiceException.class,
                () -> service().saveForm(form));
        assertTrue(e.getMessage().contains("表单内容"), "报错要指向具体字段，实际：" + e.getMessage());
    }

    @Test
    @DisplayName("表单类型为空时拒绝保存")
    void emptyTypeRejected() {
        FeRsvFormDef form = new FeRsvFormDef();
        form.setId(1L);
        form.setServiceId(100L);
        form.setFormType(null);
        form.setFormName("申请表单");
        form.setFormContent("{}");

        assertThrows(ServiceException.class, () -> service().saveForm(form));
    }

    @Test
    @DisplayName("按版本取回的表单与保存时一致")
    void selectVersionReturnsSnapshot() {
        FeRsvFormDef first = new FeRsvFormDef();
        first.setId(1L);
        first.setServiceId(100L);
        first.setFormType("apply");
        first.setFormName("申请表单");
        first.setFormContent("v1");
        service().saveForm(first);

        FeRsvFormDef second = new FeRsvFormDef();
        second.setServiceId(100L);
        second.setFormType("apply");
        second.setFormName("申请表单");
        second.setFormContent("v2");
        service().saveForm(second);

        FeRsvFormDef v1 = service().getFormVersion(100L, "apply", 1);
        assertNotNull(v1, "历史订单按版本取表单，取不到就等于历史数据不可还原");
        assertEquals("v1", v1.getFormContent(), "版本 1 必须是最初那份内容，而不是被后续修改覆盖");
    }

    @Test
    @DisplayName("删除后再取返回 null 而非抛错")
    void removedFormReturnsNull() {
        FeRsvFormDef form = new FeRsvFormDef();
        form.setId(1L);
        form.setServiceId(100L);
        form.setFormType("apply");
        form.setFormName("申请表单");
        form.setFormContent("{}");
        service().saveForm(form);

        service().deleteForm(1L);
        assertEquals(null, service().getForm(100L, "apply"));
    }

    /** 通知模板仓储替身：本测试只覆盖表单逻辑，通知部分全部返回空 */
    private static final class NoopNotifyTplRepository implements FeRsvNotifyTplRepository {
        @Override
        public List<org.flowengine.reservation.domain.entity.FeRsvNotifyTpl> listEnabledByEvent(
                Long serviceId, String eventKey) {
            return List.of();
        }

        @Override
        public List<org.flowengine.reservation.domain.entity.FeRsvNotifyTpl> listByServiceId(Long serviceId) {
            return List.of();
        }

        @Override
        public org.flowengine.reservation.domain.entity.FeRsvNotifyTpl selectById(Long id) {
            return null;
        }

        @Override
        public int insert(org.flowengine.reservation.domain.entity.FeRsvNotifyTpl tpl) {
            return 1;
        }

        @Override
        public int update(org.flowengine.reservation.domain.entity.FeRsvNotifyTpl tpl) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public boolean existsByEvent(Long serviceId, String eventKey, String channel, Long excludeId) {
            return false;
        }
    }
}
