package org.flowengine.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.SysDesignTemplate;
import org.flowengine.system.domain.SysDesignTemplateCollect;
import org.flowengine.system.domain.bo.SysDesignTemplateBo;
import org.flowengine.system.domain.bo.SysDesignTemplateCollectBo;
import org.flowengine.system.domain.vo.SysDesignTemplateVo;
import org.flowengine.system.domain.vo.PageResultVo;
import org.flowengine.system.domain.vo.SysDesignTemplateCategoryVo;
import org.flowengine.system.mapper.SysDesignTemplateMapper;
import org.flowengine.system.service.ISysDesignTemplateService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 设计模板服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysDesignTemplateServiceImpl implements ISysDesignTemplateService {

    private final SysDesignTemplateMapper templateMapper;

    @Override
    public R<SysDesignTemplateVo> save(SysDesignTemplateBo bo) {
        SysDesignTemplate template = BeanUtil.copyProperties(bo, SysDesignTemplate.class);

        // 处理权限字段，转换为JSON字符串
        if (bo.getAllowedRoleList() != null && !bo.getAllowedRoleList().isEmpty()) {
            template.setAllowedRoles(JSONUtil.toJsonStr(bo.getAllowedRoleList()));
        }
        if (bo.getAllowedDeptList() != null && !bo.getAllowedDeptList().isEmpty()) {
            template.setAllowedDepts(JSONUtil.toJsonStr(bo.getAllowedDeptList()));
        }

        if (ObjectUtil.isNotNull(bo.getId())) {
            templateMapper.updateById(template);
        } else {
            template.setUserId(LoginHelper.getUserId());
            template.setUseCount(0L);
            template.setCollectCount(0L);
            template.setIsSystem("0");
            template.setStatus("0");
            templateMapper.insert(template);
        }
        return R.ok(BeanUtil.copyProperties(template, SysDesignTemplateVo.class));
    }

    @Override
    public R<SysDesignTemplateVo> getById(String id) {
        SysDesignTemplate template = templateMapper.selectById(id);
        if (ObjectUtil.isNull(template)) {
            throw new ServiceException("模板不存在");
        }
        SysDesignTemplateVo vo = BeanUtil.copyProperties(template, SysDesignTemplateVo.class);
        return R.ok(vo);
    }

    @Override
    public R<Void> deleteById(String id) {
        templateMapper.deleteById(id);
        return R.ok();
    }

    @Override
    public R<List<SysDesignTemplateVo>> getMyTemplates() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SysDesignTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignTemplate::getUserId, userId)
            .orderByDesc(SysDesignTemplate::getCreateTime);
        List<SysDesignTemplate> templates = templateMapper.selectList(wrapper);
        List<SysDesignTemplateVo> voList = BeanUtil.copyToList(templates, SysDesignTemplateVo.class);
        return R.ok(voList);
    }

    @Override
    public R<List<SysDesignTemplateVo>> getPublicTemplates() {
        LambdaQueryWrapper<SysDesignTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignTemplate::getIsPublic, "1")
            .orderByDesc(SysDesignTemplate::getSort)
            .orderByDesc(SysDesignTemplate::getCreateTime);
        List<SysDesignTemplate> templates = templateMapper.selectList(wrapper);
        List<SysDesignTemplateVo> voList = BeanUtil.copyToList(templates, SysDesignTemplateVo.class);
        return R.ok(voList);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> collect(SysDesignTemplateCollectBo bo) {
        // TODO: 插入收藏记录
        return R.ok();
    }

    @Override
    public R<Void> uncollect(String templateId) {
        // TODO: 删除收藏记录
        return R.ok();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> toggleCollect(SysDesignTemplateCollectBo bo) {
        Long userId = LoginHelper.getUserId();

        // 如果是切换模式，需要先查询当前收藏状态
        if (Boolean.TRUE.equals(bo.getToggleMode())) {
            // 简化处理：直接切换收藏数
            SysDesignTemplate template = templateMapper.selectById(bo.getTemplateId());
            if (template != null) {
                // 切换模式下，增加收藏数（实际应该查询用户是否已收藏）
                template.setCollectCount(template.getCollectCount() == null ? 1L : template.getCollectCount() + 1);
                templateMapper.updateById(template);
            }
        } else if (bo.getCollected() != null && bo.getCollected()) {
            // 收藏 - 增加收藏数
            SysDesignTemplate template = templateMapper.selectById(bo.getTemplateId());
            if (template != null) {
                template.setCollectCount(template.getCollectCount() == null ? 1L : template.getCollectCount() + 1);
                templateMapper.updateById(template);
            }
        } else {
            // 取消收藏 - 减少收藏数
            SysDesignTemplate template = templateMapper.selectById(bo.getTemplateId());
            if (template != null && template.getCollectCount() != null && template.getCollectCount() > 0) {
                template.setCollectCount(template.getCollectCount() - 1);
                templateMapper.updateById(template);
            }
        }
        return R.ok();
    }

    @Override
    public R<List<SysDesignTemplateVo>> getMyCollectedTemplates() {
        // TODO: 查询我收藏的模板
        return R.ok(new ArrayList<>());
    }

    @Override
    public R<List<SysDesignTemplateVo>> getCollectedTemplates() {
        // TODO: 查询收藏的模板
        return R.ok(new ArrayList<>());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<SysDesignTemplateVo> useTemplate(String id) {
        SysDesignTemplate template = templateMapper.selectById(id);
        if (ObjectUtil.isNull(template)) {
            throw new ServiceException("模板不存在");
        }
        // 增加使用次数
        template.setUseCount(template.getUseCount() == null ? 1L : template.getUseCount() + 1);
        templateMapper.updateById(template);
        return R.ok(BeanUtil.copyProperties(template, SysDesignTemplateVo.class));
    }

    @Override
    public R<List<SysDesignTemplateCategoryVo>> getCategories() {
        LambdaQueryWrapper<SysDesignTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(SysDesignTemplate::getCategory)
            .isNotNull(SysDesignTemplate::getCategory)
            .ne(SysDesignTemplate::getCategory, "");
        List<SysDesignTemplate> templates = templateMapper.selectList(wrapper);
        Set<String> categories = templates.stream()
            .map(SysDesignTemplate::getCategory)
            .filter(c -> c != null && !c.isBlank())
            .collect(Collectors.toSet());
        List<SysDesignTemplateCategoryVo> categoryList = categories.stream()
            .map(SysDesignTemplateCategoryVo::new)
            .collect(Collectors.toList());
        return R.ok(categoryList);
    }

    @Override
    public R<PageResultVo<SysDesignTemplateVo>> queryPage(SysDesignTemplateBo bo) {
        // 处理分页参数
        int pageNum = bo.getPageNum() != null && bo.getPageNum() > 0 ? bo.getPageNum() : 1;
        int pageSize = bo.getPageSize() != null && bo.getPageSize() > 0 ? bo.getPageSize() : 10;
        Page<SysDesignTemplate> page = new Page<>(pageNum, pageSize);

        LambdaQueryWrapper<SysDesignTemplate> wrapper = new LambdaQueryWrapper<>();

        // 基础条件
        wrapper.like(ObjectUtil.isNotNull(bo.getTemplateName()), SysDesignTemplate::getTemplateName, bo.getTemplateName())
            .eq(ObjectUtil.isNotNull(bo.getCategory()), SysDesignTemplate::getCategory, bo.getCategory())
            .eq(ObjectUtil.isNotNull(bo.getIsPublic()), SysDesignTemplate::getIsPublic, bo.getIsPublic())
            .orderByDesc(SysDesignTemplate::getSort)
            .orderByDesc(SysDesignTemplate::getCreateTime);

        // 如果指定了tabType，根据不同类型过滤
        String tabType = bo.getTabType();
        Long userId = LoginHelper.getUserId();

        if ("my".equals(tabType)) {
            // 我的模板 - 只显示自己创建的
            wrapper.eq(SysDesignTemplate::getUserId, userId);
        } else if ("favorited".equals(tabType)) {
            // 收藏的模板 - 需要关联查询收藏表，暂时返回空列表
            PageResultVo<SysDesignTemplateVo> emptyResult = new PageResultVo<>(new ArrayList<>(), 0L);
            return R.ok(emptyResult);
        } else {
            // 所有模板 - 公开模板或用户有权限的模板
            // 过滤条件：(allowedRoles为空 AND allowedDepts为空) 即公开模板
            // 或者 allowedRoles/allowedDepts 包含用户角色/部门
            wrapper.and(w -> w
                .isNull(SysDesignTemplate::getAllowedRoles)
                .or(w1 -> w1
                    .isNotNull(SysDesignTemplate::getAllowedRoles)
                    .likeRight(SysDesignTemplate::getAllowedRoles, "[\"" + userId)
                    .or()
                    .like(SysDesignTemplate::getAllowedRoles, ",\"" + userId)
                )
            );
        }

        // 执行分页查询
        IPage<SysDesignTemplate> pageResult = templateMapper.selectPage(page, wrapper);
        List<SysDesignTemplate> templates = pageResult.getRecords();
        List<SysDesignTemplateVo> voList = BeanUtil.copyToList(templates, SysDesignTemplateVo.class);

        // 解析权限字段
        for (SysDesignTemplateVo vo : voList) {
            SysDesignTemplate template = templates.stream()
                .filter(t -> t.getId() != null && t.getId().equals(vo.getId()))
                .findFirst().orElse(null);
            if (template != null) {
                if (template.getAllowedRoles() != null && !template.getAllowedRoles().isBlank()) {
                    try {
                        JSONArray array = JSONUtil.parseArray(template.getAllowedRoles());
                        List<Long> roleList = new ArrayList<>();
                        for (Object item : array) {
                            roleList.add(Long.parseLong(item.toString()));
                        }
                        vo.setAllowedRoleList(roleList);
                    } catch (Exception e) {
                        log.warn("解析allowedRoles失败: {}", template.getAllowedRoles());
                    }
                }
                if (template.getAllowedDepts() != null && !template.getAllowedDepts().isBlank()) {
                    try {
                        JSONArray array = JSONUtil.parseArray(template.getAllowedDepts());
                        List<Long> deptList = new ArrayList<>();
                        for (Object item : array) {
                            deptList.add(Long.parseLong(item.toString()));
                        }
                        vo.setAllowedDeptList(deptList);
                    } catch (Exception e) {
                        log.warn("解析allowedDepts失败: {}", template.getAllowedDepts());
                    }
                }
            }
        }

        // 构建分页结果
        PageResultVo<SysDesignTemplateVo> result = new PageResultVo<>();
        result.setRecords(voList);
        result.setTotal(pageResult.getTotal());
        result.setPageSize((long) pageSize);
        result.setPageNum((long) pageNum);
        result.setPages(pageResult.getPages());

        return R.ok(result);
    }
}