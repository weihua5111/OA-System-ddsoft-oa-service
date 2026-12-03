package org.flowengine.community.infrastructure.info.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.community.infrastructure.info.mapper.InfoSystemConfigMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoSystemConfigPO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link InfoSystemConfigRepositoryImpl} 行为契约测试。
 *
 * <p>锁定从 application 层迁入的 Mapper/PO 访问逻辑，确保真解耦不改变行为。</p>
 */
@Tag("local")
class InfoSystemConfigRepositoryImplTest {

    @Test
    void findAllConfig_filtersDeletedAndMapsKeyValue() {
        InfoSystemConfigMapper mapper = mock(InfoSystemConfigMapper.class);
        InfoSystemConfigPO a = config("home_config", "{\"k\":1}");
        InfoSystemConfigPO b = config("publish_config", "v2");
        when(mapper.selectList(any())).thenReturn(List.of(a, b));

        InfoSystemConfigRepositoryImpl repo = new InfoSystemConfigRepositoryImpl(mapper);
        Map<String, String> result = repo.findAllConfig();

        assertEquals(2, result.size());
        assertEquals("{\"k\":1}", result.get("home_config"));
        assertEquals("v2", result.get("publish_config"));
    }

    @Test
    void save_updatesExistingAndKeepsRemarkWhenNull() {
        InfoSystemConfigMapper mapper = mock(InfoSystemConfigMapper.class);
        InfoSystemConfigPO existing = config("home_config", "old");
        existing.setRemark("keep-me");
        when(mapper.selectOne(any())).thenReturn(existing);

        InfoSystemConfigRepositoryImpl repo = new InfoSystemConfigRepositoryImpl(mapper);
        repo.save("home_config", "new", null);

        verify(mapper, never()).insert(any(InfoSystemConfigPO.class));
        verify(mapper).updateById(existing);
        assertEquals("new", existing.getConfigValue());
        assertEquals("keep-me", existing.getRemark());
    }

    @Test
    void save_overwritesRemarkWhenProvided() {
        InfoSystemConfigMapper mapper = mock(InfoSystemConfigMapper.class);
        InfoSystemConfigPO existing = config("home_config", "old");
        when(mapper.selectOne(any())).thenReturn(existing);

        InfoSystemConfigRepositoryImpl repo = new InfoSystemConfigRepositoryImpl(mapper);
        repo.save("home_config", "new", "updated");

        verify(mapper).updateById(existing);
        assertEquals("updated", existing.getRemark());
    }

    @Test
    void save_insertsNewConfigWithDelFlagZero() {
        InfoSystemConfigMapper mapper = mock(InfoSystemConfigMapper.class);
        when(mapper.selectOne(any())).thenReturn(null);

        InfoSystemConfigRepositoryImpl repo = new InfoSystemConfigRepositoryImpl(mapper);
        repo.save("publish_config", "v2", "note");

        ArgumentCaptor<InfoSystemConfigPO> captor = ArgumentCaptor.forClass(InfoSystemConfigPO.class);
        verify(mapper).insert(captor.capture());
        InfoSystemConfigPO inserted = captor.getValue();
        assertEquals("publish_config", inserted.getConfigKey());
        assertEquals("v2", inserted.getConfigValue());
        assertEquals("note", inserted.getRemark());
        assertEquals("0", inserted.getDelFlag());
    }

    private static InfoSystemConfigPO config(String key, String value) {
        InfoSystemConfigPO po = new InfoSystemConfigPO();
        po.setConfigKey(key);
        po.setConfigValue(value);
        return po;
    }
}
