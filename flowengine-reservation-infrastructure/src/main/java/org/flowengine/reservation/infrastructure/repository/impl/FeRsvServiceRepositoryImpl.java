package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvServiceMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvServiceConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServicePO;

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
    /** 顶级服务的 parent_id，与 DDL 的 DEFAULT 0 对齐（P2-6） */
    private static final Long ROOT_PARENT_ID = 0L;

    @Override
    public FeRsvService selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvServicePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServicePO::getId, id)
                .eq(FeRsvServicePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvServiceConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeRsvService selectByCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvServicePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServicePO::getCode, code.trim())
                .eq(FeRsvServicePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvServiceConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvService> listPublishedByScene(Long sceneId) {
        LambdaQueryWrapper<FeRsvServicePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServicePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvServicePO::getStatus, STATUS_PUBLISHED)
                .eq(sceneId != null, FeRsvServicePO::getSceneId, sceneId)
                .orderByAsc(FeRsvServicePO::getSort);
        return mapper.selectList(wrapper).stream().map(FeRsvServiceConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvService> listByScene(Long sceneId) {
        LambdaQueryWrapper<FeRsvServicePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServicePO::getDelFlag, NOT_DELETED)
                .eq(sceneId != null, FeRsvServicePO::getSceneId, sceneId)
                .orderByAsc(FeRsvServicePO::getSort);
        return mapper.selectList(wrapper).stream().map(FeRsvServiceConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvService> listPublished(Long sceneId, String bizForm, String keyword) {
        LambdaQueryWrapper<FeRsvServicePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServicePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvServicePO::getStatus, STATUS_PUBLISHED)
                .eq(sceneId != null, FeRsvServicePO::getSceneId, sceneId)
                .eq(StringUtils.hasText(bizForm), FeRsvServicePO::getBizForm, bizForm)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(FeRsvServicePO::getName, keyword)
                        .or().like(FeRsvServicePO::getCode, keyword))
                // 排序带 id 次序：多个服务 sort 相同时必须有确定顺序，否则卡片墙会随刷新跳位
                .orderByAsc(FeRsvServicePO::getSort)
                .orderByAsc(FeRsvServicePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvServiceConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvService> listByParentId(Long parentId) {
        LambdaQueryWrapper<FeRsvServicePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServicePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvServicePO::getParentId, parentId == null ? ROOT_PARENT_ID : parentId)
                .orderByAsc(FeRsvServicePO::getSort)
                .orderByAsc(FeRsvServicePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvServiceConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvService> listByCategoryPrefix(String categoryPath) {
        if (StringUtils.isBlank(categoryPath)) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvServicePO> wrapper = new LambdaQueryWrapper<>();
        // 右模糊匹配前缀，走 idx_rsv_service_category（varchar_pattern_ops）
        wrapper.likeRight(FeRsvServicePO::getCategoryPath, categoryPath)
                .eq(FeRsvServicePO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeRsvServicePO::getCategoryPath);
        return mapper.selectList(wrapper).stream().map(FeRsvServiceConverter::toDomain).toList();
    }

    @Override
    public boolean existsChild(Long parentId) {
        if (parentId == null) {
            return false;
        }
        LambdaQueryWrapper<FeRsvServicePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServicePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvServicePO::getParentId, parentId)
                .last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }

    @Override
    public PageResult<FeRsvService> selectPage(int pageNum, int pageSize, Long sceneId, String bizForm,
                                          String status, String keyword) {
        LambdaQueryWrapper<FeRsvServicePO> wrapper = new LambdaQueryWrapper<>();
        // 列表页只展示名称/编码/状态/时间，不展示详情正文与可见范围：
        // content 是长文本、visibleScope 是 jsonb，两者体积远大于其余字段之和。
        wrapper.select(FeRsvServicePO::getId, FeRsvServicePO::getSceneId, FeRsvServicePO::getCode,
                FeRsvServicePO::getName, FeRsvServicePO::getSubTitle, FeRsvServicePO::getCover,
                FeRsvServicePO::getServiceType, FeRsvServicePO::getSlotModel, FeRsvServicePO::getBizForm,
                FeRsvServicePO::getPortalId, FeRsvServicePO::getCredentialType, FeRsvServicePO::getStatus,
                FeRsvServicePO::getVersion, FeRsvServicePO::getSort,
                FeRsvServicePO::getParentId, FeRsvServicePO::getCategoryPath,
                FeRsvServicePO::getCreateBy, FeRsvServicePO::getCreateTime,
                FeRsvServicePO::getUpdateBy, FeRsvServicePO::getUpdateTime);
        wrapper.eq(FeRsvServicePO::getDelFlag, NOT_DELETED);
        wrapper.eq(sceneId != null, FeRsvServicePO::getSceneId, sceneId);
        wrapper.eq(StringUtils.isNotBlank(bizForm), FeRsvServicePO::getBizForm, bizForm);
        wrapper.eq(StringUtils.isNotBlank(status), FeRsvServicePO::getStatus, status);
        if (StringUtils.isNotBlank(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(FeRsvServicePO::getName, kw).or().like(FeRsvServicePO::getCode, kw));
        }
        wrapper.orderByAsc(FeRsvServicePO::getSort).orderByDesc(FeRsvServicePO::getCreateTime);
        Page<FeRsvServicePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvServiceConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public int insert(FeRsvService service) {
        // jsonb 列由实体上的 JsonbTypeHandler 处理，此处走 MP 自动 insert
        FeRsvServicePO _po = FeRsvServiceConverter.toPO(service);
        int rows = mapper.insert(_po);
        // 20261009-audit：主键必须回填。ASSIGN_ID 生成在 PO 上，而 toPO 造的是新对象，
        // 不回填则调用方拿到的实体 id 恒为 null——新建服务返回的 id 是空，
        // 且 category_path 依赖 id 拼接，这里不回填路径就永远算不出来。
        service.setId(_po.getId());
        return rows;
    }

    @Override
    public int update(FeRsvService service) {
        return mapper.updateById(FeRsvServiceConverter.toPO(service));
    }

    @Override
    public int bumpVersion(Long id, Integer version) {
        if (id == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeRsvServicePO> wrapper = new LambdaUpdateWrapper<>();
        // 带 version 谓词：配置是发布后即对大量用户生效的共享资源，
        // 并发改配置时后写者会整体覆盖前者且无任何提示，用版本号兜住这类丢更新。
        wrapper.eq(FeRsvServicePO::getId, id)
                .eq(FeRsvServicePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvServicePO::getVersion, version)
                .set(FeRsvServicePO::getVersion, version + 1)
                .set(FeRsvServicePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvServiceConverter.toPO(null), wrapper);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvServicePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvServicePO::getId, id)
                .eq(FeRsvServicePO::getDelFlag, NOT_DELETED)
                .set(FeRsvServicePO::getDelFlag, DELETED)
                .set(FeRsvServicePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvServiceConverter.toPO(null), wrapper);
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        if (StringUtils.isBlank(code)) {
            return false;
        }
        LambdaQueryWrapper<FeRsvServicePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvServicePO::getId)
                .eq(FeRsvServicePO::getCode, code.trim())
                .eq(FeRsvServicePO::getDelFlag, NOT_DELETED);
        // 改编码时排除自身，否则查到自己必然判重，用户永远改不了编码
        wrapper.ne(excludeId != null, FeRsvServicePO::getId, excludeId);
        wrapper.last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }
}
