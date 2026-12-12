package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InstInfoRepositoryAdapter} 第九批新增方法委托契约测试。
 *
 * <p>钉死 findOneByBusinessKey 走 {@code selectByBusinessKey} 自定义 SQL
 * （与 findByBusinessKey 的 MP selectOne + LIMIT 1 刻意不同口径），
 * 不加空参守卫（null/空白也下发 SQL，与迁移前直连一致）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstInfoRepositoryAdapter 委托契约（第九批）")
@Tag("dev")
class InstInfoRepositoryAdapterBatch9Test {

    @Mock
    private InstInfoMapper instInfoMapper;

    @InjectMocks
    private InstInfoRepositoryAdapter adapter;

    @Test
    @DisplayName("findOneByBusinessKey：selectByBusinessKey 原样转交（不走 selectOne），字段映射消费侧齐平")
    void findOneByBusinessKey薄委托() {
        InstInfoPO po = new InstInfoPO();
        po.setInstId("i1");
        po.setProcId("p1");
        po.setName("实例");
        po.setStatus(2);
        po.setBusinessKey("bk");
        when(instInfoMapper.selectByBusinessKey("bk")).thenReturn(po);

        Optional<InstInfo> r = adapter.findOneByBusinessKey("bk");

        assertThat(r).isPresent();
        assertThat(r.get().getInstId()).isEqualTo("i1");
        assertThat(r.get().getProcId()).isEqualTo("p1");
        assertThat(r.get().getName()).isEqualTo("实例");
        assertThat(r.get().getStatus()).isEqualTo(2);
        assertThat(r.get().getBusinessKey()).isEqualTo("bk");
        verify(instInfoMapper).selectByBusinessKey("bk");
        verifyNoMoreInteractions(instInfoMapper);
    }

    @Test
    @DisplayName("findOneByBusinessKey：未命中返回空；null 入参也下发 SQL（无守卫，与直连一致）")
    void findOneByBusinessKey_null语义() {
        when(instInfoMapper.selectByBusinessKey("none")).thenReturn(null);
        assertThat(adapter.findOneByBusinessKey("none")).isEmpty();

        when(instInfoMapper.selectByBusinessKey(null)).thenReturn(null);
        assertThat(adapter.findOneByBusinessKey(null)).isEmpty();
        verify(instInfoMapper).selectByBusinessKey(null);
    }
}