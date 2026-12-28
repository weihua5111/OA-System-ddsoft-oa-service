package org.flowengine.im.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.row.ImGroupQuickApp;
import org.flowengine.im.domain.repository.ImGroupQuickAppRepository;
import org.flowengine.infrastructure.im.mapper.ImGroupQuickAppMapper;
import org.flowengine.infrastructure.im.po.ImGroupQuickAppPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 群组快速应用仓储端口适配器（第二十波 im9 R6-9）。
 *
 * <p>逐字委托 {@link ImGroupQuickAppMapper} 的同一批方法，无附加逻辑：
 * 行结构接口由 {@link ImGroupQuickAppPO} 直接实现（第十四批行接口同口径，
 * 不做字段拷贝），因此返回对象与改造前是同一实例，读写语义与 SQL 逐字不变。</p>
 */
@Repository
@RequiredArgsConstructor
public class ImGroupQuickAppRepositoryImpl implements ImGroupQuickAppRepository {

    private final ImGroupQuickAppMapper mapper;

    @Override
    public ImGroupQuickApp create() {
        return new ImGroupQuickAppPO();
    }

    @Override
    public List<ImGroupQuickApp> selectEnabledByGroupId(String groupId) {
        return mapper.selectEnabledByGroupId(groupId).stream()
                .map(app -> (ImGroupQuickApp) app)
                .collect(Collectors.toList());
    }

    @Override
    public int checkAppExists(String groupId, String appName) {
        return mapper.checkAppExists(groupId, appName);
    }

    @Override
    public int insert(ImGroupQuickApp app) {
        return mapper.insert((ImGroupQuickAppPO) app);
    }

    @Override
    public ImGroupQuickApp selectById(String quickAppId) {
        return mapper.selectById(quickAppId);
    }

    @Override
    public int updateById(ImGroupQuickApp app) {
        return mapper.updateById((ImGroupQuickAppPO) app);
    }

    @Override
    public int deleteById(String quickAppId) {
        return mapper.deleteById(quickAppId);
    }

    @Override
    public List<ImGroupQuickApp> selectBatchIds(List<String> ids) {
        List<ImGroupQuickAppPO> apps = mapper.selectBatchIds(ids);
        if (apps == null) {
            return null;
        }
        return apps.stream()
                .map(app -> (ImGroupQuickApp) app)
                .collect(Collectors.toList());
    }
}
