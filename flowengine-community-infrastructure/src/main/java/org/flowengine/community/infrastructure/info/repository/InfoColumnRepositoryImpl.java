package org.flowengine.community.infrastructure.info.repository;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.info.aggregate.InfoClass;
import org.flowengine.community.domain.model.info.aggregate.InfoColumn;
import org.flowengine.community.domain.repository.info.InfoColumnRepository;
import org.flowengine.community.infrastructure.info.mapper.InfoAppClassifyMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoClassMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoColumnMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoSystemConfigMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoArticlePO;
import org.flowengine.community.infrastructure.info.persistence.InfoClassPO;
import org.flowengine.community.infrastructure.info.persistence.InfoColumnPO;
import org.flowengine.community.infrastructure.info.persistence.InfoSystemConfigPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 栏目/分类仓储实现。Wrapper 与 PO 访问原样迁入，行为与旧 InfoColumnServiceImpl 一致。
 */
@Repository
@RequiredArgsConstructor
public class InfoColumnRepositoryImpl implements InfoColumnRepository {

    private final InfoColumnMapper columnMapper;
    private final InfoClassMapper classMapper;
    private final InfoArticleMapper articleMapper;
    private final InfoSystemConfigMapper systemConfigMapper;
    private final InfoAppClassifyMapper appClassifyMapper;

    @Override
    public String findConfigValue(String configKey) {
        List<InfoSystemConfigPO> configs = systemConfigMapper.selectList(
                new LambdaQueryWrapper<InfoSystemConfigPO>().eq(InfoSystemConfigPO::getConfigKey, configKey));
        return configs.isEmpty() ? null : configs.get(0).getConfigValue();
    }

    @Override
    public List<Map<String, Object>> selectNamesByIds(List<Long> ids) {
        return appClassifyMapper.selectNamesByIds(ids);
    }

    @Override
    public void saveColumn(InfoColumn column) {
        columnMapper.insertOrUpdate(BeanUtil.copyProperties(column, InfoColumnPO.class));
    }

    @Override
    public void saveClass(InfoClass clazz) {
        classMapper.insertOrUpdate(BeanUtil.copyProperties(clazz, InfoClassPO.class));
    }

    @Override
    public long countClassesByColumnId(String columnId) {
        Long count = classMapper.selectCount(new LambdaQueryWrapper<InfoClassPO>()
                .eq(InfoClassPO::getColumnId, columnId));
        return count == null ? 0 : count;
    }

    @Override
    public long countArticlesByColumnId(String columnId) {
        Long count = articleMapper.selectCount(new LambdaQueryWrapper<InfoArticlePO>()
                .eq(InfoArticlePO::getColumnId, columnId));
        return count == null ? 0 : count;
    }

    @Override
    public long countArticlesByClassId(String classId) {
        Long count = articleMapper.selectCount(new LambdaQueryWrapper<InfoArticlePO>()
                .eq(InfoArticlePO::getClassId, classId));
        return count == null ? 0 : count;
    }

    @Override
    public void deleteColumn(Long id) {
        columnMapper.deleteById(id);
    }

    @Override
    public void deleteClass(Long id) {
        classMapper.deleteById(id);
    }

    @Override
    public List<InfoClass> listClassOptions() {
        return classMapper.selectList(new LambdaQueryWrapper<InfoClassPO>()
                        .orderByAsc(InfoClassPO::getSort))
                .stream().map(po -> BeanUtil.copyProperties(po, InfoClass.class)).toList();
    }

    @Override
    public long countPendingArticles() {
        Long count = articleMapper.selectCount(new LambdaQueryWrapper<InfoArticlePO>()
                .eq(InfoArticlePO::getAuditStatus, "0"));
        return count == null ? 0 : count;
    }
}
