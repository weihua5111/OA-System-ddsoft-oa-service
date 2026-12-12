package org.flowengine.crm.attendance.infrastructure.repository;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import org.flowengine.crm.attendance.domain.entity.OutsideCheckInRecord;
import org.flowengine.crm.attendance.infrastructure.mapper.OutsideCheckInRecordMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.OutsideCheckInRecordPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link OutsideCheckInRecordRepositoryImpl} 适配器契约锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>重点锁 fastjson2 附件 JSON 口径（外勤照片/附件），#30 裁决后更新为对称新行为：
 * null↔null、空列表↔"[]"（旧 quirk「写空列表落 null」已修）；
 * 读侧 null 与历史空串仍保持 null；非法 JSON 抛 JSONException 原样上抛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
@DisplayName("OutsideCheckInRecordRepositoryImpl 适配器契约与附件 JSON 口径锁定")
class OutsideCheckInRecordRepositoryImplTest {

    @Mock
    private OutsideCheckInRecordMapper outsideMapper;

    @InjectMocks
    private OutsideCheckInRecordRepositoryImpl repository;

    private static OutsideCheckInRecordPO fullPo() {
        OutsideCheckInRecordPO po = new OutsideCheckInRecordPO();
        po.setId(1L);
        po.setUserId(7L);
        po.setUserName("张三");
        po.setDeptId(9L);
        po.setDeptName("研发部");
        po.setCheckType("1");
        po.setCheckTypeName("出差");
        po.setCheckDate("2026-12-01");
        po.setCheckTime("09:00:00");
        po.setLocationName("客户现场");
        po.setAddress("园区路 1 号");
        po.setLongitude(120.1);
        po.setLatitude(30.2);
        po.setRemark("备注");
        po.setAttachments("[\"a.png\",\"b.png\"]");
        po.setCreateBy("admin");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setUpdateBy("admin2");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 2, 9, 0));
        po.setDelFlag("0");
        return po;
    }

    private static void assertMapped(OutsideCheckInRecord entity, OutsideCheckInRecordPO po) {
        assertThat(entity.getId()).isEqualTo(po.getId());
        assertThat(entity.getUserId()).isEqualTo(po.getUserId());
        assertThat(entity.getUserName()).isEqualTo(po.getUserName());
        assertThat(entity.getDeptId()).isEqualTo(po.getDeptId());
        assertThat(entity.getDeptName()).isEqualTo(po.getDeptName());
        assertThat(entity.getCheckType()).isEqualTo(po.getCheckType());
        assertThat(entity.getCheckTypeName()).isEqualTo(po.getCheckTypeName());
        assertThat(entity.getCheckDate()).isEqualTo(po.getCheckDate());
        assertThat(entity.getCheckTime()).isEqualTo(po.getCheckTime());
        assertThat(entity.getLocationName()).isEqualTo(po.getLocationName());
        assertThat(entity.getAddress()).isEqualTo(po.getAddress());
        assertThat(entity.getLongitude()).isEqualTo(po.getLongitude());
        assertThat(entity.getLatitude()).isEqualTo(po.getLatitude());
        assertThat(entity.getRemark()).isEqualTo(po.getRemark());
        assertThat(entity.getCreateBy()).isEqualTo(po.getCreateBy());
        assertThat(entity.getCreateTime()).isEqualTo(po.getCreateTime());
        assertThat(entity.getUpdateBy()).isEqualTo(po.getUpdateBy());
        assertThat(entity.getUpdateTime()).isEqualTo(po.getUpdateTime());
        assertThat(entity.getDelFlag()).isEqualTo(po.getDelFlag());
    }

    @Test
    @DisplayName("findById：20 字段全量映射，附件 JSON 解析为 URL 列表；无记录返回 null")
    void findById全字段映射含附件() {
        OutsideCheckInRecordPO po = fullPo();
        when(outsideMapper.selectById(1L)).thenReturn(po);
        OutsideCheckInRecord entity = repository.findById(1L);
        assertMapped(entity, po);
        assertThat(entity.getAttachments()).containsExactly("a.png", "b.png");

        when(outsideMapper.selectById(2L)).thenReturn(null);
        assertThat(repository.findById(2L)).isNull();
    }

    @Test
    @DisplayName("附件读口径：null 与空串都不解析，实体 attachments 保持 null")
    void 附件null与空串保持null() {
        OutsideCheckInRecordPO po = fullPo();
        po.setAttachments(null);
        when(outsideMapper.selectById(1L)).thenReturn(po);
        assertThat(repository.findById(1L).getAttachments()).isNull();

        po.setAttachments("");
        assertThat(repository.findById(1L).getAttachments()).isNull();
    }

    @Test
    @DisplayName("#30 对称口径：读 \"[]\" 解析为空列表（非 null），与写侧空列表落 \"[]\" 对称")
    void 附件空数组字符串读为空列表() {
        OutsideCheckInRecordPO po = fullPo();
        po.setAttachments("[]");
        when(outsideMapper.selectById(1L)).thenReturn(po);
        assertThat(repository.findById(1L).getAttachments()).isNotNull().isEmpty();
    }

    @Test
    @DisplayName("附件读口径：数组里的 null 元素原样保留，不做过滤")
    void 附件null元素保留() {
        OutsideCheckInRecordPO po = fullPo();
        po.setAttachments("[\"a.png\",null]");
        when(outsideMapper.selectById(1L)).thenReturn(po);
        assertThat(repository.findById(1L).getAttachments()).containsExactly("a.png", null);
    }

    @Test
    @DisplayName("附件读口径：非法 JSON 抛 fastjson2 JSONException 原样上抛，不吞不回落")
    void 附件非法JSON抛JSONException() {
        OutsideCheckInRecordPO po = fullPo();
        po.setAttachments("not-json");
        when(outsideMapper.selectById(1L)).thenReturn(po);
        assertThatThrownBy(() -> repository.findById(1L)).isInstanceOf(JSONException.class);
    }

    @Test
    @DisplayName("save：附件列表序列化为 JSON 字符串落列，其余字段全量转 PO，回填 id")
    void save序列化附件并回填id() {
        when(outsideMapper.insert(any(OutsideCheckInRecordPO.class))).thenAnswer(inv -> {
            OutsideCheckInRecordPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        OutsideCheckInRecord entity = new OutsideCheckInRecord();
        entity.setUserId(7L);
        entity.setUserName("张三");
        entity.setCheckType("1");
        entity.setCheckDate("2026-12-01");
        entity.setCheckTime("09:00:00");
        entity.setAttachments(List.of("a.png", "b.png"));
        repository.save(entity);
        assertThat(entity.getId()).isEqualTo(99L);
        ArgumentCaptor<OutsideCheckInRecordPO> captor = ArgumentCaptor.forClass(OutsideCheckInRecordPO.class);
        verify(outsideMapper).insert(captor.capture());
        OutsideCheckInRecordPO po = captor.getValue();
        assertThat(po.getAttachments()).isEqualTo("[\"a.png\",\"b.png\"]");
        assertThat(JSON.parseArray(po.getAttachments(), String.class)).containsExactly("a.png", "b.png");
        assertThat(po.getUserId()).isEqualTo(7L);
        assertThat(po.getUserName()).isEqualTo("张三");
        assertThat(po.getCheckType()).isEqualTo("1");
        assertThat(po.getCheckDate()).isEqualTo("2026-12-01");
        assertThat(po.getCheckTime()).isEqualTo("09:00:00");
    }

    @Test
    @DisplayName("#30 修复后：save 时附件 null 落 null 列，空列表落 \"[]\"（读回即空列表，往返对称）")
    void save空附件null与空列表对称() {
        when(outsideMapper.insert(any(OutsideCheckInRecordPO.class))).thenReturn(1);
        OutsideCheckInRecord entity = new OutsideCheckInRecord();
        entity.setAttachments(null);
        repository.save(entity);
        entity.setAttachments(new ArrayList<>());
        repository.save(entity);
        ArgumentCaptor<OutsideCheckInRecordPO> captor = ArgumentCaptor.forClass(OutsideCheckInRecordPO.class);
        verify(outsideMapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        assertThat(captor.getAllValues().get(0).getAttachments()).isNull();
        assertThat(captor.getAllValues().get(1).getAttachments()).isEqualTo("[]");
        // 往返对称："[]" 读回即空列表
        assertThat(JSON.parseArray(captor.getAllValues().get(1).getAttachments(), String.class)).isEmpty();
    }

    @Test
    @DisplayName("findByUserId / findByUserIdAndDateRange：透传 mapper 并逐条解析附件")
    void 列表查询透传() {
        OutsideCheckInRecordPO po = fullPo();
        when(outsideMapper.findByUserId(7L)).thenReturn(List.of(po));
        List<OutsideCheckInRecord> byUser = repository.findByUserId(7L);
        assertThat(byUser).hasSize(1);
        assertMapped(byUser.get(0), po);
        assertThat(byUser.get(0).getAttachments()).containsExactly("a.png", "b.png");

        when(outsideMapper.findByUserIdAndDateRange(7L, "2026-12-01", "2026-12-31"))
                .thenReturn(List.of(po));
        assertThat(repository.findByUserIdAndDateRange(7L, "2026-12-01", "2026-12-31")).hasSize(1);
    }

    @Test
    @DisplayName("现状口径：findAll 传 null Wrapper（逻辑删除过滤完全依赖 @TableLogic）")
    void findAll传nullWrapper() {
        when(outsideMapper.selectList(isNull())).thenReturn(List.of(fullPo()));
        assertThat(repository.findAll()).hasSize(1);
        verify(outsideMapper).selectList(isNull());
    }

    @Test
    @DisplayName("update / deleteById：透传；mapper 异常原样上抛")
    void updateDelete透传与异常上抛() {
        when(outsideMapper.updateById(any(OutsideCheckInRecordPO.class))).thenReturn(1);
        OutsideCheckInRecord entity = new OutsideCheckInRecord();
        entity.setId(1L);
        entity.setAttachments(Arrays.asList("a.png"));
        repository.update(entity);
        verify(outsideMapper).updateById(any(OutsideCheckInRecordPO.class));

        when(outsideMapper.deleteById(1L)).thenReturn(1);
        repository.deleteById(1L);
        verify(outsideMapper).deleteById(1L);

        IllegalStateException boom = new IllegalStateException("db down");
        when(outsideMapper.selectById(1L)).thenThrow(boom);
        assertThatThrownBy(() -> repository.findById(1L)).isSameAs(boom);
    }
}