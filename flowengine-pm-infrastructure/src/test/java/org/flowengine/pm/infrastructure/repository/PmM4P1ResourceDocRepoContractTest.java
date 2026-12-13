package org.flowengine.pm.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.pm.mapper.PmCapacityMapper;
import org.flowengine.infrastructure.pm.mapper.PmDocDirMapper;
import org.flowengine.infrastructure.pm.mapper.PmDocVersionMapper;
import org.flowengine.infrastructure.pm.mapper.PmLeaveMapper;
import org.flowengine.infrastructure.pm.persistence.PmCapacityPO;
import org.flowengine.infrastructure.pm.persistence.PmDocDirPO;
import org.flowengine.infrastructure.pm.persistence.PmDocVersionPO;
import org.flowengine.infrastructure.pm.persistence.PmLeavePO;
import org.flowengine.pm.domain.model.entity.PmCapacity;
import org.flowengine.pm.domain.repository.impl.PmCapacityRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmDocDirRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmDocVersionRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmLeaveRepositoryImpl;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M4 pm P1 第三批适配器契约（Capacity/Leave/DocDir/DocVersion）：
 * 钉死请假可选条件拼装（等值/IN/区间/排序）、当日判重、子目录计数、
 * 目录结构更新的显式写 NULL 语义（移回根/清除只读角色）、版本链 version_no ASC。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PM P1 资源文档适配器契约")
@Tag("dev")
@Tag("local")
class PmM4P1ResourceDocRepoContractTest {

    @Mock
    private PmCapacityMapper capacityMapper;
    @Mock
    private PmLeaveMapper leaveMapper;
    @Mock
    private PmDocDirMapper docDirMapper;
    @Mock
    private PmDocVersionMapper docVersionMapper;

    @InjectMocks
    private PmCapacityRepositoryImpl capacityRepository;
    @InjectMocks
    private PmLeaveRepositoryImpl leaveRepository;
    @InjectMocks
    private PmDocDirRepositoryImpl docDirRepository;
    @InjectMocks
    private PmDocVersionRepositoryImpl docVersionRepository;

    @BeforeAll
    static void initTableInfo() {
        PmRepoTestSupport.initTableInfo(PmCapacityPO.class, PmLeavePO.class, PmDocDirPO.class, PmDocVersionPO.class);
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<LambdaQueryWrapper> queryCaptor() {
        return ArgumentCaptor.forClass(LambdaQueryWrapper.class);
    }

    @Test
    @DisplayName("capacity selectByUserId/selectByUserIds/selectAll：等值/IN/全量均追加 del_flag")
    @SuppressWarnings("unchecked")
    void capacity_三种查询() {
        when(capacityMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        capacityRepository.selectByUserId(2L);
        capacityRepository.selectByUserIds(List.of(2L, 3L));
        capacityRepository.selectAll();
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(capacityMapper, org.mockito.Mockito.times(3)).selectList(captor.capture());
        assertThat(captor.getAllValues().get(0).getSqlSegment()).contains("user_id =").contains("del_flag =");
        assertThat(captor.getAllValues().get(1).getSqlSegment()).contains("user_id IN").contains("del_flag =");
        assertThat(captor.getAllValues().get(2).getSqlSegment()).contains("del_flag =").doesNotContain("user_id");
    }

    @Test
    @DisplayName("capacity insert：雪花 ID 回写域实体")
    void capacity_insert回写ID() {
        when(capacityMapper.insert(any(PmCapacityPO.class))).thenAnswer(inv -> {
            PmCapacityPO po = inv.getArgument(0);
            po.setId(66L);
            return 1;
        });
        PmCapacity entity = new PmCapacity();
        entity.setUserId(2L);
        capacityRepository.insert(entity);
        assertThat(entity.getId()).isEqualTo(66L);
    }

    @Test
    @DisplayName("leave selectByCondition：全条件拼装 + leave_date ASC；null 条件不追加")
    @SuppressWarnings("unchecked")
    void leave_可选条件() {
        when(leaveMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        LocalDate from = LocalDate.of(2026, 2, 1);
        LocalDate to = LocalDate.of(2026, 2, 28);
        leaveRepository.selectByCondition(2L, Set.of(2L, 3L), from, to);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(leaveMapper).selectList(captor.capture());
        String segment = captor.getValue().getSqlSegment();
        assertThat(segment).contains("user_id =").contains("user_id IN")
                .contains("leave_date >=").contains("leave_date <=")
                .contains("ORDER BY leave_date ASC").contains("del_flag =");

        leaveRepository.selectByCondition(null, null, null, null);
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(leaveMapper, org.mockito.Mockito.times(2)).selectList(captor2.capture());
        assertThat(captor2.getAllValues().get(1).getSqlSegment())
                .doesNotContain("user_id").doesNotContain("leave_date >=").doesNotContain("leave_date <=")
                .contains("ORDER BY leave_date ASC");
    }

    @Test
    @DisplayName("leave selectByUserIdsAndDateRange：IN + 区间，无排序（负载归集口径）")
    @SuppressWarnings("unchecked")
    void leave_归集查询() {
        when(leaveMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        leaveRepository.selectByUserIdsAndDateRange(List.of(2L), LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28));
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(leaveMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("user_id IN").contains("leave_date >=").contains("leave_date <=")
                .doesNotContain("ORDER BY");
    }

    @Test
    @DisplayName("leave countByUserIdAndLeaveDate：当日判重双等值")
    @SuppressWarnings("unchecked")
    void leave_当日判重() {
        when(leaveMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        assertThat(leaveRepository.countByUserIdAndLeaveDate(2L, LocalDate.of(2026, 2, 1))).isEqualTo(1L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(leaveMapper).selectCount(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("user_id =").contains("leave_date =").contains("del_flag =");
    }

    @Test
    @DisplayName("docDir countByParentIds：parent_id IN + del_flag")
    @SuppressWarnings("unchecked")
    void docDir_子目录计数() {
        when(docDirMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(2L);
        assertThat(docDirRepository.countByParentIds(List.of(40L, 41L))).isEqualTo(2L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(docDirMapper).selectCount(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("parent_id IN").contains("del_flag =");
    }

    @Test
    @DisplayName("docDir updateStructure：parentId/readonlyRole 为 null 仍显式写 NULL（移回根/清除只读角色）")
    @SuppressWarnings("unchecked")
    void docDir_结构更新写NULL() {
        when(docDirMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(docDirRepository.updateStructure(40L, null, "改名", 3, null, "1")).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(docDirMapper).update(isNull(), captor.capture());
        String sqlSet = captor.getValue().getSqlSet();
        assertThat(sqlSet).contains("parent_id=").contains("name=").contains("sort_no=")
                .contains("readonly_role=").contains("update_by=").contains("update_time=");
        assertThat(captor.getValue().getParamNameValuePairs().values()).containsNull();
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
    }

    @Test
    @DisplayName("docVersion selectByDocumentIdOrderByVersionNo：version_no ASC；selectByDocumentIds：IN")
    @SuppressWarnings("unchecked")
    void docVersion_版本链查询() {
        when(docVersionMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        docVersionRepository.selectByDocumentIdOrderByVersionNo(50L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(docVersionMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("document_id =").contains("ORDER BY version_no ASC").contains("del_flag =");

        docVersionRepository.selectByDocumentIds(List.of(50L, 51L));
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(docVersionMapper, org.mockito.Mockito.times(2)).selectList(captor2.capture());
        assertThat(captor2.getAllValues().get(1).getSqlSegment()).contains("document_id IN").contains("del_flag =");
    }
}