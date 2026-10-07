package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvServiceMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 服务定义仓储实现。
 * 20261007-chenweihua：与门户配置同一套约定——显式 del_flag 条件、显式逻辑删除，
 * 不依赖 @TableLogic 自动拦截（本项目手工创建 SqlSessionFactory，全局逻辑删除配置未必生效）。
 *
 * <p>类放在 domain.repository.impl 包而非 infrastructure 包下，与门户配置保持一致：
 * 「实现哪个端口」是领域层的知识，实现细节才是基础设施层的知识。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvServiceRepositoryImpl implements FeRsvServiceRepository {

    private final FeRsvServiceMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    /** 已发布：前台目录只展示这个状态的服务，草稿与下架不该出现在广场 */
    private static final String STATUS_PUBLISHED = "published";

    @Override
    public FeRsvService selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvService> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvService::getId, id)
                .eq(FeRsvService::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public FeRsvService selectByCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvService> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvService::getCode, code.trim())
                .eq(FeRsvService::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvService> listPublishedByScene(Long sceneId) {
        LambdaQueryWrapper<FeRsvService> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvService::getDelFlag, NOT_DELETED)
                .eq(FeRsvService::getStatus, STATUS_PUBLISHED)
                .eq(sceneId != null, FeRsvService::getSceneId, sceneId)
                .orderByAsc(FeRsvService::getSort);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvService> listByScene(Long sceneId) {
        LambdaQueryWrapper<FeRsvService> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvService::getDelFlag, NOT_DELETED)
                .eq(sceneId != null, FeRsvService::getSceneId, sceneId)
                .orderByAsc(FeRsvService::getSort);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvService> listPublished(Long sceneId, String bizForm, String keyword) {
        LambdaQueryWrapper<FeRsvService> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvService::getDelFlag, NOT_DELETED)
                .eq(FeRsvService::getStatus, STATUS_PUBLISHED)
                .eq(sceneId != null, FeRsvService::getSceneId, sceneId)
                .eq(StringUtils.hasText(bizForm), FeRsvService::getBizForm, bizForm)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(FeRsvService::getName, keyword)
                        .or().like(FeRsvService::getCode, keyword))
                // 排序带 id 次序：多个服务 sort 相同时必须有确定顺序，否则卡片墙会随刷新跳位
                .orderByAsc(FeRsvService::getSort)
                .orderByAsc(FeRsvService::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<FeRsvService> selectPage(IPage<FeRsvService> page, Long sceneId, String bizForm,
                                          String status, String keyword) {
        LambdaQueryWrapper<FeRsvService> wrapper = new LambdaQueryWrapper<>();
        // 列表页只展示名称/编码/状态/时间，不展示详情正文与可见范围：
        // content 是长文本、visibleScope 是 jsonb，两者体积远大于其余字段之和。
        wrapper.select(FeRsvService::getId, FeRsvService::getSceneId, FeRsvService::getCode,
                FeRsvService::getName, FeRsvService::getSubTitle, FeRsvService::getCover,
                FeRsvService::getServiceType, FeRsvService::getSlotModel, FeRsvService::getBizForm,
                FeRsvService::getPortalId, FeRsvService::getCredentialType, FeRsvService::getStatus,
                FeRsvService::getVersion, FeRsvService::getSort,
                FeRsvService::getCreateBy, FeRsvService::getCreateTime,
                FeRsvService::getUpdateBy, FeRsvService::getUpdateTime);
        wrapper.eq(FeRsvService::getDelFlag, NOT_DELETED);
        wrapper.eq(sceneId != null, FeRsvService::getSceneId, sceneId);
        wrapper.eq(StringUtils.isNotBlank(bizForm), FeRsvService::getBizForm, bizForm);
        wrapper.eq(StringUtils.isNotBlank(status), FeRsvService::getStatus, status);
        if (StringUtils.isNotBlank(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(FeRsvService::getName, kw).or().like(FeRsvService::getCode, kw));
        }
        wrapper.orderByAsc(FeRsvService::getSort).orderByDesc(FeRsvService::getCreateTime);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public int insert(FeRsvService service) {
        // jsonb 列由实体上的 JsonbTypeHandler 处理，此处走 MP 自动 insert
        return mapper.insert(service);
    }

    @Override
    public int update(FeRsvService service) {
        return mapper.updateById(service);
    }

    @Override
    public int bumpVersion(Long id, Integer version) {
        if (id == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeRsvService> wrapper = new LambdaUpdateWrapper<>();
        // 带 version 谓词：配置是发布后即对大量用户生效的共享资源，
        // 并发改配置时后写者会整体覆盖前者且无任何提示，用版本号兜住这类丢更新。
        wrapper.eq(FeRsvService::getId, id)
                .eq(FeRsvService::getDelFlag, NOT_DELETED)
                .eq(FeRsvService::getVersion, version)
                .set(FeRsvService::getVersion, version + 1)
                .set(FeRsvService::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvService> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvService::getId, id)
                .eq(FeRsvService::getDelFlag, NOT_DELETED)
                .set(FeRsvService::getDelFlag, DELETED)
                .set(FeRsvService::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        if (StringUtils.isBlank(code)) {
            return false;
        }
        LambdaQueryWrapper<FeRsvService> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvService::getId)
                .eq(FeRsvService::getCode, code.trim())
                .eq(FeRsvService::getDelFlag, NOT_DELETED);
        // 改编码时排除自身，否则查到自己必然判重，用户永远改不了编码
        wrapper.ne(excludeId != null, FeRsvService::getId, excludeId);
        wrapper.last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }
}
