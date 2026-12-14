package org.flowengine.superform.application;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.superform.domain.model.entity.SuperFormConfig;
import org.flowengine.superform.domain.repository.SuperFormConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超级表单配置应用服务（DDD Application 层）
 * <p>
 * 编排领域对象与仓储，提供 CRUD 业务能力。职责单一：仅负责配置管理的数据流转，
 * 不含跨域逻辑（主表表单 / 选择表格的名称展示交给前端用各自数据源反查）。
 *
 * 新增超级表单配置应用服务。
 */
@RequiredArgsConstructor
@Service
public class SuperFormConfigApplicationService {

    private final SuperFormConfigRepository superFormConfigRepository;

    /** 分页查询配置列表 */
    public IPage<SuperFormConfig> selectPage(Integer pageNum, Integer pageSize, String configName, String status) {
        // M4 super-form 批：端口纯化后此处按原口径重建 IPage（TableDataInfo 只取 rows/total，契约不变）
        PageResult<SuperFormConfig> pr = superFormConfigRepository.selectPage(pageNum, pageSize, configName, status);
        Page<SuperFormConfig> page = new Page<>(pageNum, pageSize);
        page.setTotal(pr.getTotal());
        page.setRecords(pr.getRows());
        return page;
    }

    /** 根据ID查询配置详情 */
    public SuperFormConfig selectById(Long id) {
        SuperFormConfig config = superFormConfigRepository.selectById(id);
        if (config == null) {
            throw new ServiceException("超级表单配置不存在或已被删除");
        }
        return config;
    }

    /** 新增配置 */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(SuperFormConfig entity) {
        validateConfig(entity);
        // 使用 getUserIdStr() 避免 String.valueOf(null) 产生 "null" 字符串
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        if (StringUtils.isBlank(entity.getStatus())) {
            entity.setStatus("0");
        }
        // 标题栏显示与评论默认开启（浏览器批注要求默认开）
        if (StringUtils.isBlank(entity.getShowTitle())) {
            entity.setShowTitle("1");
        }
        if (StringUtils.isBlank(entity.getCommentEnabled())) {
            entity.setCommentEnabled("1");
        }
        superFormConfigRepository.insert(entity);
        return entity.getId();
    }

    /**
     * 修改配置（增量更新：仅覆盖传入的非 null 字段，保留数据库原有值）
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(SuperFormConfig entity) {
        if (entity.getId() == null) {
            throw new ServiceException("配置ID不能为空");
        }
        // 从数据库加载完整记录，避免前端仅传部分字段导致其他字段被覆盖为 null
        SuperFormConfig existing = superFormConfigRepository.selectById(entity.getId());
        if (existing == null) {
            throw new ServiceException("超级表单配置不存在或已被删除");
        }
        // 仅覆盖前端传入了值的字段，保留原有字段
        if (StringUtils.isNotBlank(entity.getConfigName())) {
            existing.setConfigName(entity.getConfigName());
        }
        if (entity.getMainFormId() != null) {
            existing.setMainFormId(entity.getMainFormId());
        }
        if (StringUtils.isNotBlank(entity.getTitleField())) {
            existing.setTitleField(entity.getTitleField());
        }
        if (entity.getCollapseField() != null) {
            existing.setCollapseField(entity.getCollapseField());
        }
        if (entity.getSearchField() != null) {
            existing.setSearchField(entity.getSearchField());
        }
        if (entity.getListField() != null) {
            existing.setListField(entity.getListField());
        }
        if (entity.getTableId() != null) {
            existing.setTableId(entity.getTableId());
        }
        if (entity.getBindBusiness() != null) {
            existing.setBindBusiness(entity.getBindBusiness());
        }
        // 协作相关的开关与名单都允许「清空」，
        //   所以按 null 判断而不是 isNotBlank —— 否则把评论标签清空后保存不掉。
        if (entity.getShowTitle() != null) {
            existing.setShowTitle(entity.getShowTitle());
        }
        if (entity.getCommentEnabled() != null) {
            existing.setCommentEnabled(entity.getCommentEnabled());
        }
        if (entity.getCommentTags() != null) {
            existing.setCommentTags(entity.getCommentTags());
        }
        if (entity.getDefaultCollaborator() != null) {
            existing.setDefaultCollaborator(entity.getDefaultCollaborator());
        }
        if (entity.getDefaultOwner() != null) {
            existing.setDefaultOwner(entity.getDefaultOwner());
        }
        if (StringUtils.isNotBlank(entity.getStatus())) {
            existing.setStatus(entity.getStatus());
        }
        validateConfig(existing);
        existing.setUpdateBy(LoginHelper.getUserIdStr());
        existing.setUpdateTime(LocalDateTime.now());
        superFormConfigRepository.updateById(existing);
    }

    /** 批量删除配置（逻辑删除） */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的配置");
        }
        superFormConfigRepository.deleteByIds(ids);
    }

    /** 校验配置参数 */
    private void validateConfig(SuperFormConfig entity) {
        if (StringUtils.isBlank(entity.getConfigName())) {
            throw new ServiceException("配置名称不能为空");
        }
        if (entity.getMainFormId() == null) {
            throw new ServiceException("主表表单不能为空");
        }
        if (StringUtils.isBlank(entity.getTableId())) {
            throw new ServiceException("选择表格不能为空");
        }
    }
}
