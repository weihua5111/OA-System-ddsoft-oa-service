package org.flowengine.pm.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.pm.mapper.PmProgramMapper;
import org.flowengine.infrastructure.pm.mapper.PmProjectTypeMapper;
import org.flowengine.infrastructure.pm.mapper.PmRateMapper;
import org.flowengine.infrastructure.pm.mapper.PmTagMapper;
import org.flowengine.infrastructure.pm.mapper.PmViewConfigMapper;
import org.flowengine.infrastructure.pm.persistence.PmProgramPO;
import org.flowengine.infrastructure.pm.persistence.PmProjectTypePO;
import org.flowengine.infrastructure.pm.persistence.PmRatePO;
import org.flowengine.infrastructure.pm.persistence.PmTagPO;
import org.flowengine.infrastructure.pm.persistence.PmViewConfigPO;
import org.flowengine.pm.domain.model.entity.PmProgram;
import org.flowengine.pm.domain.model.entity.PmTag;
import org.flowengine.pm.domain.repository.impl.PmProgramRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmProjectTypeRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmRateRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmTagRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmViewConfigRepositoryImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * M4 pm P1 第一批适配器契约（Tag/ViewConfig/Program/ProjectType/Rate）：
 * 钉死 del_flag 显式过滤、patch 仅非 null 字段写库、乐观锁 version 条件与自增、
 * 分页口径（like/eq 可选 + sort_no ASC create_time DESC）、雪花 ID 回写域实体。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PM P1 项目元数据适配器契约")
@Tag("dev")
@Tag("local")
class PmM4P1ProjectMetaRepoContractTest {

    @Mock
    private PmTagMapper tagMapper;
    @Mock
    private PmViewConfigMapper viewConfigMapper;
    @Mock
    private PmProgramMapper programMapper;
    @Mock
    private PmProjectTypeMapper typeMapper;
    @Mock
    private PmRateMapper rateMapper;

    @InjectMocks
    private PmTagRepositoryImpl tagRepository;
    @InjectMocks
    private PmViewConfigRepositoryImpl viewConfigRepository;
    @InjectMocks
    private PmProgramRepositoryImpl programRepository;
    @InjectMocks
    private PmProjectTypeRepositoryImpl typeRepository;
    @InjectMocks
    private PmRateRepositoryImpl rateRepository;

    @BeforeAll
    static void initTableInfo() {
        PmRepoTestSupport.initTableInfo(PmTagPO.class, PmViewConfigPO.class, PmProgramPO.class,
                PmProjectTypePO.class, PmRatePO.class);
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<LambdaQueryWrapper> queryCaptor() {
        return ArgumentCaptor.forClass(LambdaQueryWrapper.class);
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<LambdaUpdateWrapper> updateCaptor() {
        return ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
    }

    @Test
    @DisplayName("tag selectById：id + del_flag='0'，PO→域转换不丢字段")
    @SuppressWarnings("unchecked")
    void tag_selectById条件与转换() {
        PmTagPO po = new PmTagPO().setId(7L).setName("标签").setDelFlag("0");
        when(tagMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po);
        PmTag entity = tagRepository.selectById(7L);
        assertThat(entity.getId()).isEqualTo(7L);
        assertThat(entity.getName()).isEqualTo("标签");
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(tagMapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0");
    }

    @Test
    @DisplayName("tag selectByIds：空清单不触库")
    void tag_selectByIds空参() {
        assertThat(tagRepository.selectByIds(null)).isEmpty();
        assertThat(tagRepository.selectByIds(List.of())).isEmpty();
        verifyNoInteractions(tagMapper);
    }

    @Test
    @DisplayName("tag insert：MP 在 PO 侧生成的雪花 ID 必须回写域实体")
    void tag_insert回写ID() {
        when(tagMapper.insert(any(PmTagPO.class))).thenAnswer(inv -> {
            PmTagPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        PmTag entity = new PmTag();
        entity.setName("新标签");
        entity.setProjectId(100L);
        assertThat(tagRepository.insert(entity)).isEqualTo(1);
        assertThat(entity.getId()).isEqualTo(99L);
        ArgumentCaptor<PmTagPO> captor = ArgumentCaptor.forClass(PmTagPO.class);
        verify(tagMapper).insert(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("新标签");
        assertThat(captor.getValue().getProjectId()).isEqualTo(100L);
    }

    @Test
    @DisplayName("tag updateById：null patch 字段不写库，update_by/update_time 恒写")
    @SuppressWarnings("unchecked")
    void tag_updateById空值语义() {
        when(tagMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        PmTag patch = new PmTag();
        patch.setId(7L);
        patch.setUpdateBy("1");
        tagRepository.updateById(patch);
        ArgumentCaptor<LambdaUpdateWrapper> captor = updateCaptor();
        verify(tagMapper).update(isNull(), captor.capture());
        String sqlSet = captor.getValue().getSqlSet();
        assertThat(sqlSet).contains("update_by=").contains("update_time=");
        assertThat(sqlSet).doesNotContain("name=").doesNotContain("project_id=").doesNotContain("color=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
    }

    @Test
    @DisplayName("tag deleteByIds：逻辑删除 del_flag='1' + update_time，条件 id IN + del_flag='0'")
    @SuppressWarnings("unchecked")
    void tag_deleteByIds逻辑删() {
        when(tagMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(2);
        assertThat(tagRepository.deleteByIds(List.of(1L, 2L))).isEqualTo(2);
        ArgumentCaptor<LambdaUpdateWrapper> captor = updateCaptor();
        verify(tagMapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id IN").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("1", "0");
    }

    @Test
    @DisplayName("viewConfig updateById：6 个业务字段非 null 全部写库")
    @SuppressWarnings("unchecked")
    void viewConfig_updateById全字段() {
        when(viewConfigMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        org.flowengine.pm.domain.model.entity.PmViewConfig patch =
                new org.flowengine.pm.domain.model.entity.PmViewConfig();
        patch.setId(3L);
        patch.setProjectId(100L);
        patch.setUserId(2L);
        patch.setViewType("gantt");
        patch.setName("视图");
        patch.setScope("personal");
        patch.setConfigJson("{}");
        viewConfigRepository.updateById(patch);
        ArgumentCaptor<LambdaUpdateWrapper> captor = updateCaptor();
        verify(viewConfigMapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet())
                .contains("project_id=").contains("user_id=").contains("view_type=")
                .contains("name=").contains("scope=").contains("config_json=");
    }

    @Test
    @DisplayName("program selectPage：like/eq 可选 + sort_no ASC create_time DESC + 分页口径透传")
    @SuppressWarnings("unchecked")
    void program_selectPage全条件() {
        when(programMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenAnswer(inv -> {
            Page<PmProgramPO> page = inv.getArgument(0);
            page.setRecords(List.of(new PmProgramPO().setId(9L).setName("项目集")));
            page.setTotal(6L);
            return page;
        });
        PageResult<PmProgram> result = programRepository.selectPage(2, 10, "节", "active");
        assertThat(result.getTotal()).isEqualTo(6L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);
        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getRows().get(0).getName()).isEqualTo("项目集");
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(programMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("name LIKE").contains("status =")
                .contains("ORDER BY sort_no ASC,create_time DESC").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("%节%", "active", "0");
    }

    @Test
    @DisplayName("program selectPage：空白 name/status 不追加条件")
    @SuppressWarnings("unchecked")
    void program_selectPage空白过滤() {
        when(programMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenAnswer(inv -> inv.getArgument(0));
        programRepository.selectPage(1, 10, " ", null);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(programMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).doesNotContain("name LIKE").doesNotContain("status =");
    }

    @Test
    @DisplayName("program updateWithVersion：带版本追加 version 等值，sqlSet 恒含 version+1；无版本不追加")
    @SuppressWarnings("unchecked")
    void program_updateWithVersion乐观锁() {
        when(programMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        PmProgram patch = new PmProgram();
        patch.setId(9L);
        patch.setName("改名");
        programRepository.updateWithVersion(patch, 3);
        ArgumentCaptor<LambdaUpdateWrapper> captor = updateCaptor();
        verify(programMapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("version =");
        assertThat(captor.getValue().getSqlSet()).contains("version = version + 1").contains("name=");

        programRepository.updateWithVersion(patch, null);
        ArgumentCaptor<LambdaUpdateWrapper> captor2 = updateCaptor();
        verify(programMapper, org.mockito.Mockito.times(2)).update(isNull(), captor2.capture());
        assertThat(captor2.getAllValues().get(1).getSqlSegment()).doesNotContain("version =");
    }

    @Test
    @DisplayName("program countByProgramCode：program_code + del_flag 等值")
    @SuppressWarnings("unchecked")
    void program_countByProgramCode() {
        when(programMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        assertThat(programRepository.countByProgramCode("PRO-1")).isEqualTo(1L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(programMapper).selectCount(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("program_code =").contains("del_flag =");
    }

    @Test
    @DisplayName("projectType selectSummaryList：9 列投影不带 config_json，is_builtin DESC + create_time ASC")
    @SuppressWarnings("unchecked")
    void projectType_selectSummaryList投影() {
        when(typeMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        typeRepository.selectSummaryList("软件", "0");
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(typeMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSelect())
                .contains("id").contains("type_code").contains("name").contains("icon")
                .contains("description").contains("version").contains("status")
                .contains("is_builtin").contains("create_time")
                .doesNotContain("config_json");
        assertThat(captor.getValue().getSqlSegment())
                .contains("name LIKE").contains("status =")
                .contains("ORDER BY is_builtin DESC,create_time ASC");
    }

    @Test
    @DisplayName("rate selectAllOrderByEffectiveFromDesc：effective_from DESC + create_time DESC")
    @SuppressWarnings("unchecked")
    void rate_列表排序() {
        when(rateMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        rateRepository.selectAllOrderByEffectiveFromDesc();
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(rateMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("ORDER BY effective_from DESC,create_time DESC").contains("del_flag =");
    }
}