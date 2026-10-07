package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvPortal;
import org.flowengine.reservation.domain.repository.FeRsvPortalRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvPortalMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 门户配置仓储实现。
 * 20261007-chenweihua：与 avue 模块同一套约定——显式 del_flag 条件、显式逻辑删除，
 * 不依赖 @TableLogic 自动拦截（本项目手工创建 SqlSessionFactory，全局逻辑删除配置未必生效）。
 *
 * <p>类放在 domain.repository.impl 包而非 infrastructure 包下，与 avue 保持一致：
 * 「实现哪个端口」是领域层的知识，实现细节才是基础设施层的知识。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvPortalRepositoryImpl implements FeRsvPortalRepository {

    private final FeRsvPortalMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeRsvPortal selectByPortalKey(String portalKey) {
        if (StringUtils.isBlank(portalKey)) {
            return null;
        }
        return mapper.selectByPortalKey(portalKey.trim());
    }

    @Override
    public FeRsvPortal selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvPortal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPortal::getId, id)
                .eq(FeRsvPortal::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvPortal> listByBizForm(String bizForm) {
        LambdaQueryWrapper<FeRsvPortal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPortal::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(bizForm), FeRsvPortal::getBizForm, bizForm)
                .orderByDesc(FeRsvPortal::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<FeRsvPortal> selectPage(IPage<FeRsvPortal> page, String bizForm, String keyword) {
        LambdaQueryWrapper<FeRsvPortal> wrapper = new LambdaQueryWrapper<>();
        // 列表页不展示配色令牌、首页区块、文案表，这些 jsonb 字段体积远大于其余字段之和，
        // 全量返回既拖慢查询又白占带宽；需要详情时走 selectByPortalKey 单独取。
        wrapper.select(FeRsvPortal::getId, FeRsvPortal::getCode, FeRsvPortal::getName,
                FeRsvPortal::getBizForm, FeRsvPortal::getPortalKey, FeRsvPortal::getSiteName,
                FeRsvPortal::getBrandColor, FeRsvPortal::getThemeMode, FeRsvPortal::getStatus,
                FeRsvPortal::getParentId, FeRsvPortal::getCreateBy, FeRsvPortal::getCreateTime,
                FeRsvPortal::getUpdateBy, FeRsvPortal::getUpdateTime);
        wrapper.eq(FeRsvPortal::getDelFlag, NOT_DELETED);
        wrapper.eq(StringUtils.isNotBlank(bizForm), FeRsvPortal::getBizForm, bizForm);
        if (StringUtils.isNotBlank(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(FeRsvPortal::getName, kw).or().like(FeRsvPortal::getCode, kw)
                    .or().like(FeRsvPortal::getPortalKey, kw));
        }
        wrapper.orderByDesc(FeRsvPortal::getCreateTime);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public int insert(FeRsvPortal portal) {
        return mapper.insertWithJsonb(portal);
    }

    @Override
    public int update(FeRsvPortal portal) {
        return mapper.updateWithJsonb(portal);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvPortal> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvPortal::getId, id)
                .eq(FeRsvPortal::getDelFlag, NOT_DELETED)
                .set(FeRsvPortal::getDelFlag, DELETED)
                .set(FeRsvPortal::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean existsByPortalKey(String portalKey, Long excludePortalId) {
        if (StringUtils.isBlank(portalKey)) {
            return false;
        }
        LambdaQueryWrapper<FeRsvPortal> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvPortal::getId)
                .eq(FeRsvPortal::getPortalKey, portalKey.trim())
                .eq(FeRsvPortal::getDelFlag, NOT_DELETED);
        // 改门户标识时要把自身排除掉，否则查到自己必然判重，用户永远改不了标识
        wrapper.ne(excludePortalId != null, FeRsvPortal::getId, excludePortalId);
        wrapper.last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }

    @Override
    public boolean existsChild(Long parentId) {
        if (parentId == null) {
            return false;
        }
        LambdaQueryWrapper<FeRsvPortal> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvPortal::getId)
                .eq(FeRsvPortal::getParentId, parentId)
                .eq(FeRsvPortal::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }
}
