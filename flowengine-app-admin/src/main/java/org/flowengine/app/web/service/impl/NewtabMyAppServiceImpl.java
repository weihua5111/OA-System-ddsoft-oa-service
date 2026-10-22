package org.flowengine.app.web.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.app.web.domain.entity.NewtabApp;
import org.flowengine.app.web.domain.entity.NewtabMyApp;
import org.flowengine.app.web.domain.vo.NewtabMyAppVo;
import org.flowengine.app.web.mapper.NewtabAppMapper;
import org.flowengine.app.web.mapper.NewtabMyAppMapper;
import org.flowengine.app.web.service.INewtabMyAppService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 我的应用Service实现
 * 20260515-陈伟华-我的应用业务逻辑实现
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewtabMyAppServiceImpl extends ServiceImpl<NewtabMyAppMapper, NewtabMyApp>
        implements INewtabMyAppService {

    private final NewtabAppMapper appMapper;

    @Override
    public List<NewtabMyAppVo> listMyApps() {
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();

        // 20260515-陈伟华-查询我的应用列表，置顶的在前，然后按排序号升序
        LambdaQueryWrapper<NewtabMyApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabMyApp::getUserId, userId)
                .orderByDesc(NewtabMyApp::getIsTop)
                .orderByAsc(NewtabMyApp::getSortNo);

        List<NewtabMyApp> myApps = baseMapper.selectList(wrapper);
        if (CollUtil.isEmpty(myApps)) {
            return new ArrayList<>();
        }

        // 20260515-陈伟华-关联应用详细信息
        List<NewtabMyAppVo> result = new ArrayList<>();
        for (NewtabMyApp myApp : myApps) {
            NewtabApp app = appMapper.selectById(myApp.getAppId());
            if (app != null && app.getStatus() == 1) {
                NewtabMyAppVo vo = new NewtabMyAppVo();
                vo.setId(myApp.getId());
                vo.setAppId(app.getId());
                vo.setAppName(app.getName());
                vo.setAppUrl(app.getUrl());
                vo.setAppIcon(app.getIcon());
                vo.setSortNo(myApp.getSortNo());
                // 20261020-chenweihua-带上 isTop：排序用的是 is_top DESC，
                // 但 VO 里没有这个字段，客户端只能靠数组顺序反推置顶状态，
                // 中间插一条就全乱。表里本来就有这一列，只是转换时漏了。
                vo.setIsTop(myApp.getIsTop());
                result.add(vo);
            }
        }

        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean collect(Long appId) {
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();

        // 20260515-陈伟华-检查是否已收藏
        LambdaQueryWrapper<NewtabMyApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabMyApp::getUserId, userId)
                .eq(NewtabMyApp::getAppId, appId);

        Long count = baseMapper.selectCount(wrapper);
        if (count > 0) {
            log.warn("应用已收藏: userId={}, appId={}", userId, appId);
            return false;
        }

        // 20260515-陈伟华-获取当前最大排序号
        LambdaQueryWrapper<NewtabMyApp> maxSortWrapper = new LambdaQueryWrapper<>();
        maxSortWrapper.eq(NewtabMyApp::getUserId, userId)
                .orderByDesc(NewtabMyApp::getSortNo)
                .last("LIMIT 1");

        NewtabMyApp maxSortApp = baseMapper.selectOne(maxSortWrapper);
        int nextSortNo = maxSortApp != null ? maxSortApp.getSortNo() + 1 : 0;

        // 20260515-陈伟华-插入收藏记录
        NewtabMyApp entity = new NewtabMyApp();
        entity.setAppId(appId);
        entity.setUserId(userId);
        entity.setSortNo(nextSortNo);
        entity.setIsTop(0);

        return baseMapper.insert(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean uncollect(Long appId) {
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();

        // 20260515-陈伟华-删除收藏记录
        LambdaQueryWrapper<NewtabMyApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabMyApp::getUserId, userId)
                .eq(NewtabMyApp::getAppId, appId);

        return baseMapper.delete(wrapper) > 0;
    }

    @Override
    public boolean isCollected(Long appId) {
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();

        // 20260515-陈伟华-检查是否已收藏
        LambdaQueryWrapper<NewtabMyApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabMyApp::getUserId, userId)
                .eq(NewtabMyApp::getAppId, appId);

        return baseMapper.selectCount(wrapper) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setTop(Long appId) {
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();

        // 20260515-陈伟华-查询收藏记录
        LambdaQueryWrapper<NewtabMyApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabMyApp::getUserId, userId)
                .eq(NewtabMyApp::getAppId, appId);

        NewtabMyApp myApp = baseMapper.selectOne(wrapper);
        if (myApp == null) {
            log.warn("应用未收藏，无法置顶: userId={}, appId={}", userId, appId);
            return false;
        }

        // 20260515-陈伟华-设置置顶
        myApp.setIsTop(1);
        return baseMapper.updateById(myApp) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelTop(Long appId) {
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();

        // 20260515-陈伟华-查询收藏记录
        LambdaQueryWrapper<NewtabMyApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabMyApp::getUserId, userId)
                .eq(NewtabMyApp::getAppId, appId);

        NewtabMyApp myApp = baseMapper.selectOne(wrapper);
        if (myApp == null) {
            log.warn("应用未收藏，无法取消置顶: userId={}, appId={}", userId, appId);
            return false;
        }

        // 20260515-陈伟华-取消置顶
        myApp.setIsTop(0);
        return baseMapper.updateById(myApp) > 0;
    }
}
