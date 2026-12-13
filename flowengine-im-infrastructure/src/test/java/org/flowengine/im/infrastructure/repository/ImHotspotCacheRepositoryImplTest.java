package org.flowengine.im.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.flowengine.im.domain.model.row.ImHotspotCache;
import org.flowengine.infrastructure.im.mapper.ImHotspotCacheMapper;
import org.flowengine.infrastructure.im.po.ImHotspotCachePO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ImHotspotCacheRepository 端口适配器契约测试（第二十三波 im9e 批次3 收口）。
 *
 * <p>锁定口径：selectByFullKey 复刻改造前 ImHotspotCacheService.loadFromDatabase 的
 * QueryWrapper 条件序列（cache_key=fullKey、cache_type、del_flag=0，eq 顺序与字面量
 * 一致）后调用 mapper.selectOne 同一入口；其余方法逐字委托并原样返回；行接口零拷贝，
 * 返回对象与 Mapper 出参为同一实例。</p>
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
class ImHotspotCacheRepositoryImplTest {

    @Mock
    private ImHotspotCacheMapper mapper;

    @InjectMocks
    private ImHotspotCacheRepositoryImpl repository;

    private ImHotspotCachePO samplePo() {
        ImHotspotCachePO po = new ImHotspotCachePO();
        po.setHotspotId("h-1");
        po.setCacheKey("im:hotspot:reply:k1");
        po.setCacheValue("v1");
        po.setCacheType("reply");
        po.setHitCount(3L);
        return po;
    }

    @Test
    void create返回可映射的PO实例() {
        assertTrue(repository.create() instanceof ImHotspotCachePO);
    }

    @Test
    void selectByFullKey复刻原三条件QueryWrapper并同实例返回() {
        ImHotspotCachePO po = samplePo();
        when(mapper.selectOne(any(QueryWrapper.class))).thenReturn(po);

        ImHotspotCache row = repository.selectByFullKey("reply", "im:hotspot:reply:k1");

        assertSame(po, row, "行接口零拷贝：返回 Mapper 的同一实例");
        ArgumentCaptor<QueryWrapper<ImHotspotCachePO>> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        QueryWrapper<ImHotspotCachePO> wrapper = captor.getValue();
        String sql = wrapper.getSqlSegment();
        int keyIdx = sql.indexOf("cache_key");
        int typeIdx = sql.indexOf("cache_type");
        int delIdx = sql.indexOf("del_flag");
        assertTrue(keyIdx >= 0 && typeIdx > keyIdx && delIdx > typeIdx,
                "eq 条件顺序必须与原 loadFromDatabase 一致: " + sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue("im:hotspot:reply:k1"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("reply"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(0));
    }

    @Test
    void selectByFullKey未命中返回null与原口径一致() {
        when(mapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

        assertEquals(null, repository.selectByFullKey("tip", "im:hotspot:tip:missing"));
    }

    @Test
    void delete_按全键逐字委托并回传影响行数() {
        when(mapper.delete("im:hotspot:welcome:k9")).thenReturn(1);

        assertEquals(1, repository.deleteByFullKey("im:hotspot:welcome:k9"));
        verify(mapper).delete("im:hotspot:welcome:k9");
    }

    @Test
    void incrementHitCount逐字委托() {
        when(mapper.incrementHitCount("k")).thenReturn(4);

        assertEquals(4, repository.incrementHitCount("k"));
    }

    @Test
    void refreshHotspotTTL逐字委托() {
        when(mapper.refreshHotspotTTL("k")).thenReturn(1);

        assertEquals(1, repository.refreshHotspotTTL("k"));
    }

    @Test
    void insert强转同实例委托保留主键回填() {
        ImHotspotCachePO po = new ImHotspotCachePO();
        when(mapper.insert(po)).thenAnswer(inv -> {
            inv.getArgument(0, ImHotspotCachePO.class).setId(11L);
            return 1;
        });

        assertEquals(1, repository.insert(po));
        assertEquals(11L, po.getId(), "MyBatis-Plus 主键回填语义由同一实例保留");
    }

    @Test
    void selectHotspotsByType同实例列表透传() {
        ImHotspotCachePO po = samplePo();
        when(mapper.selectHotspotsByType("reply", 20)).thenReturn(List.of(po));

        List<ImHotspotCache> rows = repository.selectHotspotsByType("reply", 20);

        assertSame(po, rows.get(0));
    }

    @Test
    void selectExpiringSoon同实例列表透传() {
        ImHotspotCachePO po = samplePo();
        when(mapper.selectExpiringSoon(5)).thenReturn(List.of(po));

        List<ImHotspotCache> rows = repository.selectExpiringSoon(5);

        assertSame(po, rows.get(0));
        verify(mapper).selectExpiringSoon(5);
    }
}
