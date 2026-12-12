package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.crm.domain.entity.FeCrmBlessingConfig;
import org.flowengine.crm.infrastructure.mapper.FeCrmBlessingConfigMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmBlessingConfigPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmBlessingConfigRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：selectById / selectByKind 的软删过滤 + LIMIT 1、null 入参不查库、
 * insert 的 id 回填、update 影响行数透传、异常原样上抛。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmBlessingConfigRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmBlessingConfigRepositoryImplTest {

    @Mock
    private FeCrmBlessingConfigMapper mapper;

    @InjectMocks
    private FeCrmBlessingConfigRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmBlessingConfigPO.class);
    }

    @Test
    @DisplayName("selectById：id + del_flag='0' + LIMIT 1，PO 转领域不加工")
    @SuppressWarnings("unchecked")
    void selectById条件与映射() {
        FeCrmBlessingConfigPO po = new FeCrmBlessingConfigPO();
        po.setId(7L);
        po.setConfigKind("birthday");
        po.setDelFlag("0");
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po);

        FeCrmBlessingConfig domain = repository.selectById(7L);

        assertThat(domain.getId()).isEqualTo(7L);
        assertThat(domain.getConfigKind()).isEqualTo("birthday");
        assertThat(domain.getDelFlag()).isEqualTo("0");
        ArgumentCaptor<LambdaQueryWrapper<FeCrmBlessingConfigPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0");
    }

    @Test
    @DisplayName("selectById：id 为 null 直接返回 null，不触库；未命中返回 null")
    void selectById空参与未命中() {
        assertThat(repository.selectById(null)).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.selectById(1L)).isNull();
    }

    @Test
    @DisplayName("selectByKind：config_kind + del_flag='0' + LIMIT 1；null 入参不查库")
    @SuppressWarnings("unchecked")
    void selectByKind条件与空参() {
        assertThat(repository.selectByKind(null)).isNull();
        verifyNoInteractions(mapper);

        FeCrmBlessingConfigPO po = new FeCrmBlessingConfigPO();
        po.setId(3L);
        po.setConfigKind("holiday");
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po);

        assertThat(repository.selectByKind("holiday").getConfigKind()).isEqualTo("holiday");
        ArgumentCaptor<LambdaQueryWrapper<FeCrmBlessingConfigPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("config_kind =").contains("del_flag =").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("holiday", "0");
    }

    @Test
    @DisplayName("insert：转 PO 委托，Mapper 回填的 id 写回实体并返回")
    void insert回填id() {
        when(mapper.insert(any(FeCrmBlessingConfigPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmBlessingConfigPO.class).setId(99L);
            return 1;
        });
        FeCrmBlessingConfig entity = new FeCrmBlessingConfig();
        entity.setConfigKind("birthday");
        entity.setDelFlag("0");

        assertThat(repository.insert(entity)).isEqualTo(99L);
        assertThat(entity.getId()).isEqualTo(99L);
        ArgumentCaptor<FeCrmBlessingConfigPO> captor = ArgumentCaptor.forClass(FeCrmBlessingConfigPO.class);
        verify(mapper).insert(captor.capture());
        assertThat(captor.getValue().getConfigKind()).isEqualTo("birthday");
        assertThat(captor.getValue().getDelFlag()).isEqualTo("0");
    }

    @Test
    @DisplayName("update：updateById 影响行数原样透传，不吞异常")
    void update透传与异常() {
        when(mapper.updateById(any(FeCrmBlessingConfigPO.class))).thenReturn(2);
        FeCrmBlessingConfig entity = new FeCrmBlessingConfig();
        entity.setId(5L);
        assertThat(repository.update(entity)).isEqualTo(2);
        ArgumentCaptor<FeCrmBlessingConfigPO> captor = ArgumentCaptor.forClass(FeCrmBlessingConfigPO.class);
        verify(mapper).updateById(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(5L);

        when(mapper.updateById(any(FeCrmBlessingConfigPO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }
}