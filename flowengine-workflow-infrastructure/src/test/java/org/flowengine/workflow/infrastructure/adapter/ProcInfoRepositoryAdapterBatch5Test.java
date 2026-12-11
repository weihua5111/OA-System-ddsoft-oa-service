package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ProcInfoRepositoryAdapter} 第五批新增方法的委托契约测试
 * （ProcessDefinitionApplicationService 注入端口化）。
 *
 * <p>钉死薄委托：四条自定义 SQL 原样转发（不调错方法）、PO→领域逐字段转换、
 * 单查未命中返回 null（调用方按 null 抛业务异常）、列表 null 返回空列表。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProcInfoRepositoryAdapter 委托契约（第五批）")
@Tag("dev")
class ProcInfoRepositoryAdapterBatch5Test {

    @Mock
    private ProcInfoMapper procInfoMapper;

    @InjectMocks
    private ProcInfoRepositoryAdapter adapter;

    private static ProcInfoPO po() {
        ProcInfoPO po = new ProcInfoPO();
        po.setId(5L);
        po.setProcId("p1");
        po.setProcKey("k1");
        po.setName("流程A");
        po.setVersion(2);
        po.setDescription("描述");
        po.setStatus(1);
        po.setCateid(7L);
        return po;
    }

    @Test
    @DisplayName("findByCateid：selectByCateid 原样转交，PO→领域逐字段")
    void findByCateid薄委托与字段映射() {
        when(procInfoMapper.selectByCateid(7L)).thenReturn(List.of(po()));

        List<ProcInfo> list = adapter.findByCateid(7L);

        assertThat(list).hasSize(1);
        ProcInfo d = list.get(0);
        assertThat(d.getId()).isEqualTo(5L);
        assertThat(d.getProcId()).isEqualTo("p1");
        assertThat(d.getProcKey()).isEqualTo("k1");
        assertThat(d.getName()).isEqualTo("流程A");
        assertThat(d.getVersion()).isEqualTo(2);
        assertThat(d.getDescription()).isEqualTo("描述");
        assertThat(d.getStatus()).isEqualTo(1);
        assertThat(d.getCateid()).isEqualTo(7L);
        verify(procInfoMapper).selectByCateid(7L);
        verifyNoMoreInteractions(procInfoMapper);
    }

    @Test
    @DisplayName("findByCateid：Mapper 返回 null 时返回空列表")
    void findByCateid_null返回空列表() {
        when(procInfoMapper.selectByCateid(7L)).thenReturn(null);

        assertThat(adapter.findByCateid(7L)).isEmpty();
    }

    @Test
    @DisplayName("findByProcId：selectByProcId 原样转交，未命中返回 null")
    void findByProcId薄委托() {
        when(procInfoMapper.selectByProcId("p1")).thenReturn(po());

        assertThat(adapter.findByProcId("p1").getProcId()).isEqualTo("p1");
        verify(procInfoMapper).selectByProcId("p1");

        when(procInfoMapper.selectByProcId("missing")).thenReturn(null);
        assertThat(adapter.findByProcId("missing")).isNull();
    }

    @Test
    @DisplayName("findLatestByKey：selectLatestByKey 原样转交，未命中返回 null")
    void findLatestByKey薄委托() {
        when(procInfoMapper.selectLatestByKey("k1")).thenReturn(po());

        assertThat(adapter.findLatestByKey("k1").getProcKey()).isEqualTo("k1");
        verify(procInfoMapper).selectLatestByKey("k1");

        when(procInfoMapper.selectLatestByKey("missing")).thenReturn(null);
        assertThat(adapter.findLatestByKey("missing")).isNull();
    }

    @Test
    @DisplayName("findByKey：selectByKey 原样转交（无 del_flag 过滤口径由 Mapper 承载）")
    void findByKey薄委托() {
        when(procInfoMapper.selectByKey("k1")).thenReturn(List.of(po()));

        assertThat(adapter.findByKey("k1")).hasSize(1);
        verify(procInfoMapper).selectByKey("k1");
        verifyNoMoreInteractions(procInfoMapper);
    }

    @Test
    @DisplayName("findByKey：Mapper 返回 null 时返回空列表")
    void findByKey_null返回空列表() {
        when(procInfoMapper.selectByKey("k1")).thenReturn(null);

        assertThat(adapter.findByKey("k1")).isEmpty();
    }
}