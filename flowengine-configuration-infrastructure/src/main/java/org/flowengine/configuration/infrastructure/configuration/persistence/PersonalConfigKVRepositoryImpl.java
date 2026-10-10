package org.flowengine.configuration.infrastructure.configuration.persistence;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.configuration.domain.model.configuration.repository.PersonalConfigKVRepository;
import org.flowengine.configuration.infrastructure.configuration.mapper.PersonalConfigKVMapper;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 个人设置-系统配置 KV 仓储实现。
 * 20261010-chenweihua：纯粹的适配器——把 {@link PersonalConfigKVMapper} 的访问
 * 收拢到 infrastructure 一侧，让应用层不再穿透。SQL 与 upsert 语义完全沿用 Mapper，
 * 本类不做任何业务判断。
 *
 * @author ChenWeihua
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class PersonalConfigKVRepositoryImpl implements PersonalConfigKVRepository {

    private final PersonalConfigKVMapper personalConfigKVMapper;

    @Override
    public String findValue(String configKey) {
        return personalConfigKVMapper.selectValue(configKey);
    }

    @Override
    public Map<String, String> findValues(List<String> keys) {
        Map<String, String> result = new HashMap<>();
        if (keys == null || keys.isEmpty()) {
            return result;
        }
        List<Map<String, String>> rows = personalConfigKVMapper.selectBatch(keys);
        if (rows != null) {
            for (Map<String, String> row : rows) {
                if (row != null) {
                    result.put(row.get("configKey"), row.get("configValue"));
                }
            }
        }
        return result;
    }

    @Override
    public int upsert(Long id, String configKey, String configValue, String description, String operator) {
        return personalConfigKVMapper.upsert(id, configKey, configValue, description, operator);
    }
}
