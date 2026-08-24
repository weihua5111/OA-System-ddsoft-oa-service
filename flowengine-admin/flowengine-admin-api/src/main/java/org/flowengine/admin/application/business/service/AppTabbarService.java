package org.flowengine.admin.application.business.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.AppTabbar;
import org.flowengine.admin.infrastructure.business.mapper.AppTabbarMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * App端TabBar配置 服务实现
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppTabbarService extends ServiceImpl<AppTabbarMapper, AppTabbar> {

    private final AppTabbarMapper appTabbarMapper;

    /**
     * 延迟注入自身代理，解决同类方法调用不走AOP代理问题
     */
    @Lazy
    @Resource
    private AppTabbarService self;

    /**
     * 查询已启用的TabBar列表
     */
    public List<AppTabbar> listEnabled() {
        return appTabbarMapper.selectEnabled();
    }

    /**
     * 按位置排序查询
     */
    public List<AppTabbar> listBySort() {
        return appTabbarMapper.selectBySort();
    }

    /**
     * 根据用户ID查询生效的TabBar配置
     */
    public List<AppTabbar> listByUserId(Long userId) {
        return appTabbarMapper.selectByUserId(userId);
    }

    /**
     * 根据类型查询
     */
    public List<AppTabbar> listByType(String type) {
        if (!StringUtils.hasText(type)) {
            return listBySort();
        }
        return appTabbarMapper.selectByType(type);
    }

    /**
     * 获取TabBar详情
     * 使用自定义查询条件，包含delFlag判断
     *
     * @param id TabBar ID
     * @return TabBar详情
     */
    @Cacheable(value = "appTabbar", key = "#id")
    public AppTabbar getById(Long id) {
        LambdaQueryWrapper<AppTabbar> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppTabbar::getId, id);
        wrapper.eq(AppTabbar::getDelFlag, 0);
        return appTabbarMapper.selectOne(wrapper);
    }

    /**
     * 清除TabBar缓存
     *
     * @param id TabBar ID
     */
    @CacheEvict(value = "appTabbar", key = "#id")
    public void clearCache(Long id) {
        // 缓存清除由注解处理
    }

    /**
     * 保存或更新TabBar配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveConfig(AppTabbar config) {
        if (config.getId() != null) {
            return updateById(config);
        }
        return save(config);
    }

    /**
     * 根据ID删除TabBar配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByConfigId(Long id) {
        return removeById(id);
    }

    /**
     * 批量删除TabBar配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByIds(List<Long> ids) {
        return removeByIds(ids);
    }

    /**
     * 验证TabBar名称唯一性
     */
    public boolean checkNameUnique(AppTabbar config) {
        LambdaQueryWrapper<AppTabbar> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppTabbar::getName, config.getName());
        if (config.getId() != null) {
            wrapper.ne(AppTabbar::getId, config.getId());
        }
        return count(wrapper) == 0;
    }

    /**
     * 获取标签页类型TabBar
     */
    public List<AppTabbar> listTabs() {
        return listByType(AppTabbar.TYPE_TAB);
    }

    /**
     * 获取链接类型TabBar
     */
    public List<AppTabbar> listLinks() {
        return listByType(AppTabbar.TYPE_LINK);
    }
}
