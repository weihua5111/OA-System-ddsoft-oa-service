package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.config.JacksonConfig;
import org.flowengine.hr.application.payroll.cmd.HrSalaryStructureCmd;
import org.flowengine.hr.application.payroll.query.HrSalaryStructureQuery;
import org.flowengine.hr.application.payroll.service.impl.HrSalaryStructureApplicationServiceImpl;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfile;
import org.flowengine.hr.domain.payroll.entity.HrSalaryStructure;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryStructureRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T6 薪资结构服务回归门（T3 审查 Minor-1 六服务零单测闭环）。
 * 钉住：itemIds 缺省 '[]' 与非法 JSON 数组门；先读后改 null 字段不覆盖原值（整行 SET null 覆盖坑）；
 * revision 冲突文案；被定薪档案引用禁删（T5 守卫下沉）；纯 CRUD 不副作用写 changeLog；
 * page 出参形状——itemIds 经 JsonBlock 桥接嵌入数组、scope 描述文本原样、审计公共列 @JsonIgnore 不出参。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrSalaryStructureApplicationServiceImplTest {

    private static final Long STRUCTURE = 10L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrSalaryStructureRepository salaryStructureRepository;
    @Mock
    private HrSalaryProfileRepository salaryProfileRepository;

    @InjectMocks
    private HrSalaryStructureApplicationServiceImpl service;

    private HrSalaryStructureCmd cmd(String name, String scope, String itemIds) {
        HrSalaryStructureCmd cmd = new HrSalaryStructureCmd();
        cmd.setName(name);
        cmd.setScope(scope);
        cmd.setItemIds(itemIds);
        return cmd;
    }

    private HrSalaryStructure exist() {
        HrSalaryStructure exist = new HrSalaryStructure();
        exist.setId(STRUCTURE);
        exist.setName("标准薪资结构");
        exist.setScope("非销售序列");
        exist.setItemIds("[11,12]");
        exist.setRemark("原备注");
        exist.setRevision(3);
        return exist;
    }

    @Test
    void create_缺省itemIds_落空数组_trim与审计列兜底() {
        when(salaryStructureRepository.insert(any())).thenReturn(STRUCTURE);

        assertEquals(STRUCTURE, service.create(cmd("  标准薪资结构  ", " 非销售序列 ", null)));

        ArgumentCaptor<HrSalaryStructure> ec = ArgumentCaptor.forClass(HrSalaryStructure.class);
        verify(salaryStructureRepository).insert(ec.capture());
        assertEquals("标准薪资结构", ec.getValue().getName(), "name trim 落库");
        assertEquals("非销售序列", ec.getValue().getScope(), "scope trim 落库");
        assertEquals("[]", ec.getValue().getItemIds(), "itemIds 缺省 '[]'（DB DEFAULT 同口径）");
        assertEquals("0", ec.getValue().getDelFlag());
        assertEquals(0, ec.getValue().getRevision());
        assertEquals("system", ec.getValue().getCreateBy(), "无登录态审计兜底 system（HrAudit）");
    }

    @Test
    void create_itemIds非JSON数组_拒绝不落库() {
        assertEquals("薪资项清单须为 JSON 数组文本",
                assertThrows(ServiceException.class,
                        () -> service.create(cmd("标准", "非销售", "{\"a\":1}"))).getMessage());
        assertEquals("薪资项清单须为 JSON 数组文本",
                assertThrows(ServiceException.class,
                        () -> service.create(cmd("标准", "非销售", "11,12"))).getMessage());
        verify(salaryStructureRepository, never()).insert(any());
    }

    @Test
    void create_名称或范围空白_拒绝() {
        assertEquals("请填写结构名称",
                assertThrows(ServiceException.class, () -> service.create(cmd("  ", "非销售", null))).getMessage());
        assertEquals("请填写适用范围",
                assertThrows(ServiceException.class, () -> service.create(cmd("标准", " ", null))).getMessage());
        verify(salaryStructureRepository, never()).insert(any());
    }

    @Test
    void update_null字段不覆盖原值_先读后改防整行SET置空() {
        when(salaryStructureRepository.selectById(STRUCTURE)).thenReturn(exist());
        when(salaryStructureRepository.updateById(any())).thenReturn(1);
        HrSalaryStructureCmd cmd = new HrSalaryStructureCmd();
        cmd.setId(STRUCTURE);
        cmd.setRevision(3);
        cmd.setRemark("新备注");

        service.update(cmd);

        ArgumentCaptor<HrSalaryStructure> ec = ArgumentCaptor.forClass(HrSalaryStructure.class);
        verify(salaryStructureRepository).updateById(ec.capture());
        assertEquals("标准薪资结构", ec.getValue().getName(), "cmd 未携带 name 保留原值");
        assertEquals("非销售序列", ec.getValue().getScope(), "cmd 未携带 scope 保留原值");
        assertEquals("[11,12]", ec.getValue().getItemIds(), "cmd 未携带 itemIds 保留原值");
        assertEquals("新备注", ec.getValue().getRemark());
        assertEquals(3, ec.getValue().getRevision());
    }

    @Test
    void update_cmd无revision_回退先读值更新成功() {
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段——回退先读值作乐观锁基数，不再前置拒绝
        when(salaryStructureRepository.selectById(STRUCTURE)).thenReturn(exist());
        when(salaryStructureRepository.updateById(any())).thenReturn(1);
        HrSalaryStructureCmd cmd = new HrSalaryStructureCmd();
        cmd.setId(STRUCTURE);
        cmd.setRemark("新备注");

        service.update(cmd);

        ArgumentCaptor<HrSalaryStructure> ec = ArgumentCaptor.forClass(HrSalaryStructure.class);
        verify(salaryStructureRepository).updateById(ec.capture());
        assertEquals(3, ec.getValue().getRevision(), "cmd 无 revision 用先读值作乐观锁基数");
        assertEquals("新备注", ec.getValue().getRemark());
    }

    @Test
    void update_影响0行_版本冲突文案_无revision回退后仍冲突() {
        when(salaryStructureRepository.selectById(STRUCTURE)).thenReturn(exist());
        when(salaryStructureRepository.updateById(any())).thenReturn(0);
        HrSalaryStructureCmd cmd = new HrSalaryStructureCmd();
        cmd.setId(STRUCTURE);
        cmd.setRevision(3);
        assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());

        // B4-T4：回退先读值不削弱并发语义——WHERE revision 返 0 仍抛冲突
        cmd.setRevision(null);
        assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void remove_被定薪档案引用_禁删不触发逻辑删() {
        when(salaryProfileRepository.selectPage(eq(1), eq(1), any(HrSalaryProfile.class)))
                .thenReturn(PageResult.of(List.of(), 3L, 1, 1));
        when(salaryStructureRepository.selectById(STRUCTURE)).thenReturn(exist());

        assertEquals("薪资结构「标准薪资结构」被定薪档案引用（3 人），禁止删除",
                assertThrows(ServiceException.class, () -> service.remove(List.of(STRUCTURE))).getMessage());
        verify(salaryStructureRepository, never()).deleteByIds(anyList(), anyString());
    }

    @Test
    void remove_无引用_逻辑删记录操作人() {
        when(salaryProfileRepository.selectPage(eq(1), eq(1), any(HrSalaryProfile.class)))
                .thenReturn(PageResult.empty(1, 1));
        when(salaryStructureRepository.deleteByIds(List.of(STRUCTURE), "system")).thenReturn(1);

        service.remove(List.of(STRUCTURE));

        verify(salaryStructureRepository).deleteByIds(List.of(STRUCTURE), "system");
    }

    @Test
    void page_出参形状_itemIds嵌入数组_scope文本_审计列不出参() {
        // 服务出参即实体（无 VO 层），出参形状由实体注解钉住：JsonBlock 桥接 + @JsonIgnore 公共列
        HrSalaryStructure row = exist();
        row.setCreateBy("1001");
        when(salaryStructureRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.of(List.of(row), 1L, 1, 10));
        HrSalaryStructureQuery query = new HrSalaryStructureQuery();
        query.setName("标准");
        query.setScope("非销售");

        PageResult<HrSalaryStructure> page = service.page(0, 9999, query);

        ArgumentCaptor<HrSalaryStructure> cc = ArgumentCaptor.forClass(HrSalaryStructure.class);
        verify(salaryStructureRepository).selectPage(eq(1), eq(500), cc.capture());
        assertEquals("标准", cc.getValue().getName(), "查询条件透传");
        assertEquals("非销售", cc.getValue().getScope());

        JsonMapper.Builder builder = JsonMapper.builder();
        new JacksonConfig().jackson3JavaTimeCustomizer().customize(builder);
        JsonMapper mapper = builder.build();
        JsonNode node = mapper.readTree(mapper.writeValueAsString(page.getRows().get(0)));
        assertTrue(node.get("itemIds").isArray(), "itemIds JSON 整块出参必须是数组非字符串");
        assertEquals(11, node.get("itemIds").get(0).asInt());
        assertTrue(node.get("scope").isString(), "scope 为描述文本原样出参");
        assertEquals("非销售序列", node.get("scope").asText());
        assertFalse(node.has("createBy"), "审计公共列 @JsonIgnore 不出参");
        assertFalse(node.has("delFlag"));
    }

    @Test
    void detail_不存在_拒绝() {
        when(salaryStructureRepository.selectById(STRUCTURE)).thenReturn(null);
        assertEquals("薪资结构不存在或已删除",
                assertThrows(ServiceException.class, () -> service.detail(STRUCTURE)).getMessage());
        assertEquals("薪资结构 id 不能为空",
                assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
    }
}
