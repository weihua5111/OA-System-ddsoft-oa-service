package org.flowengine.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.SysDesignPage;
import org.flowengine.system.domain.SysDesignPageVersion;
import org.flowengine.system.domain.bo.SysDesignPageBo;
import org.flowengine.system.domain.bo.SysDesignPageVersionBo;
import org.flowengine.system.domain.vo.SysDesignPageVo;
import org.flowengine.system.domain.vo.SysDesignPageVersionVo;
import org.flowengine.system.helper.DesignPageDeleteAuth;
import org.flowengine.system.mapper.SysDesignPageMapper;
import org.flowengine.system.mapper.SysDesignPageVersionMapper;
import org.flowengine.system.service.ISysDesignPageService;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import java.util.Date;
import java.util.List;

/**
 * 设计页面服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysDesignPageServiceImpl implements ISysDesignPageService {

    private final SysDesignPageMapper pageMapper;
    private final SysDesignPageVersionMapper versionMapper;

    @Override
    public R<SysDesignPageVo> save(SysDesignPageBo bo) {
        SysDesignPage page = BeanUtil.copyProperties(bo, SysDesignPage.class);
        if (ObjectUtil.isNotNull(bo.getId())) {
            // 20261001-audit: 归属校验 —— 仅创建人本人可更新已有页面（历史数据无创建人时放行，与 deleteById 同一致）
            Long userId = LoginHelper.getUserId();
            if (userId == null) {
                return R.fail("未登录或会话已过期");
            }
            SysDesignPage existing = pageMapper.selectById(bo.getId());
            if (ObjectUtil.isNull(existing) || (existing.getDelFlag() != null && !"0".equals(existing.getDelFlag()))) {
                return R.fail("页面不存在");
            }
            if (!DesignPageDeleteAuth.canDelete(existing, userId)) {
                return R.fail("仅创建人可修改该页面");
            }
            pageMapper.updateById(page);
        } else {
            page.setUserId(LoginHelper.getUserId());
            pageMapper.insert(page);
        }
        return R.ok(BeanUtil.copyProperties(page, SysDesignPageVo.class));
    }

    @Override
    public R<SysDesignPageVo> getById(String id) {
        SysDesignPage page = pageMapper.selectById(id);
        if (ObjectUtil.isNull(page)) {
            throw new ServiceException("页面不存在");
        }
        // 20261001-audit: 归属校验 —— 仅创建人可读（历史数据无创建人时放行），防止越权读取他人页面
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            throw new ServiceException("未登录或会话已过期");
        }
        if (!DesignPageDeleteAuth.canDelete(page, userId)) {
            throw new ServiceException("页面不存在");
        }
        return R.ok(BeanUtil.copyProperties(page, SysDesignPageVo.class));
    }

    @Override
    public R<Void> deleteById(String id) {
        // 2026-09-16 chenweihua：后端强制仅创建人可删（软删）；与 saveDesignData / 前端 designPageAuth 一致；以后可按角色扩展
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            return R.fail("未登录或会话已过期");
        }
        SysDesignPage page = pageMapper.selectById(id);
        if (ObjectUtil.isNull(page) || (page.getDelFlag() != null && !"0".equals(page.getDelFlag()))) {
            return R.fail("页面不存在");
        }
        if (!DesignPageDeleteAuth.canDelete(page, userId)) {
            return R.fail("仅创建人可删除该页面");
        }
        Date now = new Date();
        LambdaUpdateWrapper<SysDesignPage> up = new LambdaUpdateWrapper<>();
        up.eq(SysDesignPage::getId, id)
                .eq(SysDesignPage::getDelFlag, "0")
                .set(SysDesignPage::getDelFlag, "2")
                .set(SysDesignPage::getUpdateBy, userId)
                .set(SysDesignPage::getUpdateTime, now);
        pageMapper.update(null, up);
        return R.ok();
    }

    @Override
    public R<SysDesignPageVersionVo> saveVersion(SysDesignPageVersionBo bo) {
        SysDesignPageVersion version = BeanUtil.copyProperties(bo, SysDesignPageVersion.class);
        version.setCreateBy(LoginHelper.getUserId());
        versionMapper.insert(version);
        return R.ok(BeanUtil.copyProperties(version, SysDesignPageVersionVo.class));
    }

    @Override
    public List<SysDesignPageVersionVo> getVersionList(String pageId) {
        LambdaQueryWrapper<SysDesignPageVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignPageVersion::getPageId, pageId)
            .orderByDesc(SysDesignPageVersion::getCreateTime);
        List<SysDesignPageVersion> versions = versionMapper.selectList(wrapper);
        return BeanUtil.copyToList(versions, SysDesignPageVersionVo.class);
    }

    @Override
    public R<List<SysDesignPageVersionVo>> getVersionsByPageId(String pageId) {
        return R.ok(getVersionList(pageId));
    }

    @Override
    public R<Void> deleteVersion(String pageId, String versionId) {
        versionMapper.deleteById(versionId);
        return R.ok();
    }

    @Override
    public TableDataInfo<SysDesignPageVo> queryPageList(SysDesignPageBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<SysDesignPage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignPage::getUserId, LoginHelper.getUserId())
            .like(ObjectUtil.isNotNull(bo.getName()), SysDesignPage::getName, bo.getName())
            .orderByDesc(SysDesignPage::getCreateTime);
        Page<SysDesignPage> page = pageMapper.selectPage(pageQuery.build(), wrapper);
        List<SysDesignPageVo> voList = BeanUtil.copyToList(page.getRecords(), SysDesignPageVo.class);
        return new TableDataInfo<>(voList, page.getTotal());
    }

    @Override
    public List<SysDesignPageVo> getMyPages() {
        LambdaQueryWrapper<SysDesignPage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignPage::getUserId, LoginHelper.getUserId())
            .orderByDesc(SysDesignPage::getCreateTime);
        List<SysDesignPage> pages = pageMapper.selectList(wrapper);
        return BeanUtil.copyToList(pages, SysDesignPageVo.class);
    }
}