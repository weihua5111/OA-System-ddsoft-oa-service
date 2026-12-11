package org.flowengine.application.form.service;

import org.flowengine.application.form.dto.FormDesignContentSaveDTO;
import org.flowengine.application.form.dto.FormDesignGroupSaveDTO;
import org.flowengine.application.form.dto.FormDesignSaveDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.aggregate.FormDesignContent;
import org.flowengine.domain.model.form.aggregate.FormDesignGroup;
import org.flowengine.domain.model.form.aggregate.FormFieldVersion;
import org.flowengine.domain.model.form.repository.FormDesignContentRepository;
import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 表单设计应用服务纯规则的行为锁定（重构前先绿）。
 *
 * <p>锁住校验文案与抛出顺序、版本缺省与抬升口径、分类子链拼接、
 * 字段版本缺省、市场属性双路径写入。规则收进实体后本测试不改断言。
 *
 * <p>建表钩子协作者（formSchemaParser 等）保持 null：钩子体内部判空跳过，
 * 不影响本测试锁定的同步路径。
 */
@Tag("dev")
class FormDesignApplicationServiceRuleLockTest {

    private FormDesignRepository repository;
    private FormDesignContentRepository contentRepository;
    private FormDesignApplicationService service;

    @BeforeEach
    void setUp() {
        repository = mock(FormDesignRepository.class);
        contentRepository = mock(FormDesignContentRepository.class);
        service = new FormDesignApplicationService(repository, contentRepository);
        when(repository.save(any(FormDesign.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private FormDesignContentSaveDTO contentDto(Integer formId, Integer version, String content) {
        FormDesignContentSaveDTO dto = new FormDesignContentSaveDTO();
        dto.setFormId(formId);
        dto.setFormVersion(version);
        dto.setFormContent(content);
        return dto;
    }

    private FormDesign formWithVersion(Integer version) {
        FormDesign form = new FormDesign();
        form.setFormId(1);
        form.setFormVersion(version);
        return form;
    }

    // ==================== saveContent 校验与版本 ====================

    @Test
    void saveContent_formId为空_抛参数异常且文案逐字() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.saveContent(contentDto(null, 1, "{}"), "u1"));
        assertEquals("formId 不能为空", e.getMessage());
    }

    @Test
    void saveContent_内容为null_抛参数异常且文案逐字() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.saveContent(contentDto(1, 1, null), "u1"));
        assertEquals("formContent 不能为空", e.getMessage());
    }

    @Test
    void saveContent_内容为空串_抛参数异常且文案逐字() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.saveContent(contentDto(1, 1, ""), "u1"));
        assertEquals("formContent 不能为空", e.getMessage());
    }

    @Test
    void saveContent_formId与内容同时为空_先报formId() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.saveContent(contentDto(null, 1, null), "u1"));
        assertEquals("formId 不能为空", e.getMessage());
    }

    @Test
    void saveContent_版本为空_默认落版本1() {
        when(contentRepository.countByFormIdAndVersion(anyInt(), anyInt())).thenReturn(0);
        when(repository.findById(1)).thenReturn(Optional.empty());

        Integer version = service.saveContent(contentDto(1, null, "{}"), "u1");

        assertEquals(1, version);
        ArgumentCaptor<FormDesignContent> captor = ArgumentCaptor.forClass(FormDesignContent.class);
        verify(contentRepository).save(captor.capture());
        assertEquals(1, captor.getValue().getFormVersion());
        assertEquals("u1", captor.getValue().getCreateBy());
    }

    @Test
    void saveContent_已有同版本_先删后存() {
        when(contentRepository.countByFormIdAndVersion(1, 2)).thenReturn(1);
        when(repository.findById(1)).thenReturn(Optional.empty());

        service.saveContent(contentDto(1, 2, "{}"), "u1");

        InOrder order = inOrder(contentRepository);
        order.verify(contentRepository).deleteByFormIdAndVersion(1, 2);
        order.verify(contentRepository).save(any(FormDesignContent.class));
    }

    @Test
    void saveContent_表单版本为null_抬升到新版本() {
        when(contentRepository.countByFormIdAndVersion(anyInt(), anyInt())).thenReturn(0);
        FormDesign form = formWithVersion(null);
        when(repository.findById(1)).thenReturn(Optional.of(form));

        service.saveContent(contentDto(1, 3, "{}"), "u1");

        assertEquals(3, form.getFormVersion());
        assertEquals("u1", form.getUpdateBy());
    }

    @Test
    void saveContent_新版本更大_抬升() {
        when(contentRepository.countByFormIdAndVersion(anyInt(), anyInt())).thenReturn(0);
        FormDesign form = formWithVersion(2);
        when(repository.findById(1)).thenReturn(Optional.of(form));

        service.saveContent(contentDto(1, 3, "{}"), "u1");

        assertEquals(3, form.getFormVersion());
    }

    @Test
    void saveContent_新版本更小_不回落() {
        when(contentRepository.countByFormIdAndVersion(anyInt(), anyInt())).thenReturn(0);
        FormDesign form = formWithVersion(5);
        when(repository.findById(1)).thenReturn(Optional.of(form));

        service.saveContent(contentDto(1, 2, "{}"), "u1");

        assertEquals(5, form.getFormVersion());
    }

    @Test
    void saveContent_版本相同_保持不变() {
        when(contentRepository.countByFormIdAndVersion(anyInt(), anyInt())).thenReturn(0);
        FormDesign form = formWithVersion(3);
        when(repository.findById(1)).thenReturn(Optional.of(form));

        service.saveContent(contentDto(1, 3, "{}"), "u1");

        assertEquals(3, form.getFormVersion());
    }

    @Test
    void saveContent_表单不存在_跳过版本同步不报错() {
        when(contentRepository.countByFormIdAndVersion(anyInt(), anyInt())).thenReturn(0);
        when(repository.findById(1)).thenReturn(Optional.empty());

        Integer version = service.saveContent(contentDto(1, 2, "{}"), "u1");

        assertEquals(2, version);
        verify(repository, never()).save(any(FormDesign.class));
    }

    // ==================== getContent 版本路由 ====================

    @Test
    void getContent_版本为null_走最新内容查询() {
        when(contentRepository.findByFormId(1)).thenReturn(Optional.empty());

        service.getContent(1, null);

        verify(contentRepository).findByFormId(1);
        verify(contentRepository, never()).findByFormIdAndVersion(anyInt(), anyInt());
    }

    @Test
    void getContent_版本为0_走最新内容查询() {
        when(contentRepository.findByFormId(1)).thenReturn(Optional.empty());

        service.getContent(1, 0);

        verify(contentRepository).findByFormId(1);
        verify(contentRepository, never()).findByFormIdAndVersion(anyInt(), anyInt());
    }

    @Test
    void getContent_版本为负_走最新内容查询() {
        when(contentRepository.findByFormId(1)).thenReturn(Optional.empty());

        service.getContent(1, -1);

        verify(contentRepository).findByFormId(1);
        verify(contentRepository, never()).findByFormIdAndVersion(anyInt(), anyInt());
    }

    @Test
    void getContent_版本为正_走指定版本查询() {
        FormDesignContent content = FormDesignContent.create(1, 2, "{}");
        when(contentRepository.findByFormIdAndVersion(1, 2)).thenReturn(Optional.of(content));

        String result = service.getContent(1, 2);

        assertEquals("{}", result);
        verify(contentRepository, never()).findByFormId(anyInt());
    }

    // ==================== publish 校验顺序与文案 ====================

    @Test
    void publish_表单不存在_抛参数异常文案逐字() {
        when(repository.findById(1)).thenReturn(Optional.empty());

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.publish(1, "u1", "张三"));
        assertEquals("表单不存在", e.getMessage());
    }

    @Test
    void publish_已发布状态_拒绝且文案逐字() {
        FormDesign form = formWithVersion(1);
        form.setStatus(1);
        when(repository.findById(1)).thenReturn(Optional.of(form));

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.publish(1, "u1", "张三"));
        assertEquals("当前状态[已发布]不允许发布", e.getMessage());
    }

    @Test
    void publish_已禁用状态_拒绝且文案逐字() {
        FormDesign form = formWithVersion(1);
        form.setStatus(2);
        when(repository.findById(1)).thenReturn(Optional.of(form));

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.publish(1, "u1", "张三"));
        assertEquals("当前状态[已禁用]不允许发布", e.getMessage());
    }

    @Test
    void publish_已删除状态_拒绝且文案逐字() {
        FormDesign form = formWithVersion(1);
        form.setStatus(3);
        when(repository.findById(1)).thenReturn(Optional.of(form));

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.publish(1, "u1", "张三"));
        assertEquals("当前状态[已删除]不允许发布", e.getMessage());
    }

    @Test
    void publish_状态为null_按草稿放行进入内容校验() {
        FormDesign form = formWithVersion(1);
        form.setStatus(null);
        when(repository.findById(1)).thenReturn(Optional.of(form));
        when(repository.countContentByFormId(1)).thenReturn(0);

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.publish(1, "u1", "张三"));
        assertEquals("表单内容为空，无法发布", e.getMessage());
    }

    @Test
    void publish_状态拒绝先于内容计数() {
        FormDesign form = formWithVersion(1);
        form.setStatus(1);
        when(repository.findById(1)).thenReturn(Optional.of(form));

        assertThrows(IllegalStateException.class, () -> service.publish(1, "u1", "张三"));

        verify(repository, never()).countContentByFormId(anyInt());
    }

    @Test
    void publish_内容计数为0_抛内容为空文案逐字() {
        FormDesign form = formWithVersion(1);
        form.setStatus(0);
        when(repository.findById(1)).thenReturn(Optional.of(form));
        when(repository.countContentByFormId(1)).thenReturn(0);

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.publish(1, "u1", "张三"));
        assertEquals("表单内容为空，无法发布", e.getMessage());
    }

    @Test
    void publish_内容全空白_抛JSON内容为空文案逐字() {
        FormDesign form = formWithVersion(1);
        form.setStatus(0);
        when(repository.findById(1)).thenReturn(Optional.of(form));
        when(repository.countContentByFormId(1)).thenReturn(1);
        when(repository.findContentByFormId(1)).thenReturn(Optional.of(FormDesignContent.create(1, 1, "   ")));

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.publish(1, "u1", "张三"));
        assertEquals("表单 JSON 内容为空，无法发布", e.getMessage());
    }

    @Test
    void publish_内容为null_抛JSON内容为空文案逐字() {
        FormDesign form = formWithVersion(1);
        form.setStatus(0);
        when(repository.findById(1)).thenReturn(Optional.of(form));
        when(repository.countContentByFormId(1)).thenReturn(1);
        when(repository.findContentByFormId(1)).thenReturn(Optional.of(FormDesignContent.create(1, 1, null)));

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.publish(1, "u1", "张三"));
        assertEquals("表单 JSON 内容为空，无法发布", e.getMessage());
    }

    @Test
    void publish_草稿有内容_置已发布并记录发布人() {
        FormDesign form = formWithVersion(1);
        form.setStatus(0);
        when(repository.findById(1)).thenReturn(Optional.of(form));
        when(repository.countContentByFormId(1)).thenReturn(1);
        when(repository.findContentByFormId(1)).thenReturn(Optional.of(FormDesignContent.create(1, 1, "{\"rule\":[]}")));

        service.publish(1, "u1", "张三");

        assertEquals(1, form.getStatus());
        assertEquals("u1", form.getPublishBy());
        assertEquals("张三", form.getPublishByName());
        assertNotNull(form.getPublishTime());
        verify(repository).save(form);
    }

    // ==================== undeploy ====================

    @Test
    void undeploy_表单不存在_抛参数异常文案逐字() {
        when(repository.findById(1)).thenReturn(Optional.empty());

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.undeploy(1));
        assertEquals("表单不存在", e.getMessage());
    }

    @Test
    void undeploy_草稿状态_拒绝且文案逐字() {
        FormDesign form = formWithVersion(1);
        form.setStatus(0);
        when(repository.findById(1)).thenReturn(Optional.of(form));

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> service.undeploy(1));
        assertEquals("当前状态[草稿]不允许下线", e.getMessage());
    }

    @Test
    void undeploy_已发布_置已禁用() {
        FormDesign form = formWithVersion(1);
        form.setStatus(1);
        when(repository.findById(1)).thenReturn(Optional.of(form));

        service.undeploy(1);

        assertEquals(2, form.getStatus());
        verify(repository).save(form);
    }

    @Test
    void undeploy_已禁用_允许重复下线() {
        FormDesign form = formWithVersion(1);
        form.setStatus(2);
        when(repository.findById(1)).thenReturn(Optional.of(form));

        service.undeploy(1);

        assertEquals(2, form.getStatus());
    }

    // ==================== saveGroup ====================

    @Test
    void saveGroup_更新时名称排序为null也覆写() {
        FormDesignGroup existing = FormDesignGroup.create("旧名", 9, "0");
        existing.setId("g1");
        when(repository.findGroupById("g1")).thenReturn(Optional.of(existing));

        FormDesignGroupSaveDTO dto = new FormDesignGroupSaveDTO();
        dto.setId("g1");
        dto.setName(null);
        dto.setSortNo(null);

        boolean result = service.saveGroup(dto, "u1", "张三");

        assertTrue(result);
        assertNull(existing.getName());
        assertNull(existing.getSortNo());
        assertEquals("u1", existing.getUpdateUserId());
        assertEquals("张三", existing.getUpdateUserName());
        assertNotNull(existing.getUpdateTime());
    }

    @Test
    void saveGroup_更新目标不存在_返回false() {
        when(repository.findGroupById("g1")).thenReturn(Optional.empty());

        FormDesignGroupSaveDTO dto = new FormDesignGroupSaveDTO();
        dto.setId("g1");

        assertFalse(service.saveGroup(dto, "u1", "张三"));
        verify(repository, never()).saveGroup(any());
    }

    @Test
    void saveGroup_新增_缺省delFlag0并记录创建人() {
        FormDesignGroupSaveDTO dto = new FormDesignGroupSaveDTO();
        dto.setName("新分类");
        dto.setSortNo(3);
        dto.setParentId("0");

        assertTrue(service.saveGroup(dto, "u1", "张三"));

        ArgumentCaptor<FormDesignGroup> captor = ArgumentCaptor.forClass(FormDesignGroup.class);
        verify(repository).saveGroup(captor.capture());
        FormDesignGroup saved = captor.getValue();
        assertEquals("新分类", saved.getName());
        assertEquals(3, saved.getSortNo());
        assertEquals("0", saved.getParentId());
        assertEquals(0, saved.getDelFlag());
        assertEquals("u1", saved.getCreateUserId());
        assertEquals("张三", saved.getCreateUserName());
    }

    // ==================== deleteGroup 子链拼接 ====================

    @Test
    void deleteGroup_子分类链按parentIds拼接自身id() {
        FormDesignGroup group = FormDesignGroup.create("分类", 1, "1");
        group.setId("2");
        group.setParentIds("0,1");
        when(repository.findGroupById("2")).thenReturn(Optional.of(group));

        service.deleteGroup("2");

        verify(repository).deleteChildren("0,1-2");
        verify(repository).deleteGroup("2");
    }

    @Test
    void deleteGroup_parentIds为null_拼出null字面量() {
        FormDesignGroup group = FormDesignGroup.create("分类", 1, "0");
        group.setId("2");
        group.setParentIds(null);
        when(repository.findGroupById("2")).thenReturn(Optional.of(group));

        service.deleteGroup("2");

        // 存量语义：字符串拼接把 null 拼成 "null" 字面量，逐字锁住不修
        verify(repository).deleteChildren("null-2");
    }

    // ==================== saveFieldVersion 缺省 ====================

    @Test
    void saveFieldVersion_缺省delFlag0与创建时间() {
        when(repository.saveFieldVersion(any(FormFieldVersion.class))).thenAnswer(inv -> inv.getArgument(0));

        FormFieldVersion saved = service.saveFieldVersion("f1", "prop", 2, "{}", "u1", "张三");

        assertEquals("f1", saved.getFormId());
        assertEquals("prop", saved.getFieldProp());
        assertEquals(2, saved.getVersionNo());
        assertEquals("{}", saved.getFieldContent());
        assertEquals("u1", saved.getCreateBy());
        assertEquals("张三", saved.getCreateByName());
        assertEquals(0, saved.getDelFlag());
        assertNotNull(saved.getCreateTime());
    }

    // ==================== saveForm 市场属性双路径 ====================

    private FormDesignSaveDTO marketDto() {
        FormDesignSaveDTO dto = new FormDesignSaveDTO();
        dto.setFormName("表单");
        dto.setRecommend("r");
        dto.setBoutique("b");
        dto.setSelected("s");
        dto.setUseMost("m");
        dto.setJustIn("j");
        return dto;
    }

    @Test
    void saveForm_新增_五个市场属性全部写入() {
        FormDesignSaveDTO dto = marketDto();

        service.saveForm(dto, "u1", "张三");

        ArgumentCaptor<FormDesign> captor = ArgumentCaptor.forClass(FormDesign.class);
        verify(repository).save(captor.capture());
        FormDesign saved = captor.getValue();
        assertEquals("r", saved.getRecommend());
        assertEquals("b", saved.getBoutique());
        assertEquals("s", saved.getSelected());
        assertEquals("m", saved.getUseMost());
        assertEquals("j", saved.getJustIn());
        assertEquals("u1", saved.getCreateBy());
        assertEquals("张三", saved.getCreateUserName());
    }

    @Test
    void saveForm_更新_五个市场属性全部写入() {
        FormDesign existing = formWithVersion(1);
        when(repository.findById(1)).thenReturn(Optional.of(existing));
        FormDesignSaveDTO dto = marketDto();
        dto.setFormId(1);

        service.saveForm(dto, "u1", "张三");

        assertEquals("r", existing.getRecommend());
        assertEquals("b", existing.getBoutique());
        assertEquals("s", existing.getSelected());
        assertEquals("m", existing.getUseMost());
        assertEquals("j", existing.getJustIn());
        assertEquals("u1", existing.getUpdateBy());
        assertNotNull(existing.getUpdateTime());
    }

    @Test
    void saveForm_更新目标不存在_抛表单不存在() {
        when(repository.findById(1)).thenReturn(Optional.empty());
        FormDesignSaveDTO dto = marketDto();
        dto.setFormId(1);

        ServiceException e = assertThrows(ServiceException.class, () -> service.saveForm(dto, "u1", "张三"));
        assertEquals("表单不存在", e.getMessage());
    }
}