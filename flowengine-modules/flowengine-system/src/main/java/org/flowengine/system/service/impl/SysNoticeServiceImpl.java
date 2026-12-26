package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.MapstructUtils;
import org.flowengine.common.core.utils.ObjectUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysNotice;
import org.flowengine.system.domain.SysUser;
import org.flowengine.system.domain.bo.SysNoticeBo;
import org.flowengine.system.domain.vo.SysNoticeVo;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.mapper.SysNoticeMapper;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.service.ISysNoticeService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * 公告 服务层实现
 *
 */
@RequiredArgsConstructor
@Service
public class SysNoticeServiceImpl implements ISysNoticeService {

    private final SysNoticeMapper baseMapper;
    private final SysUserMapper userMapper;

    /**
     * 分页查询通知公告列表
     *
     * @param notice    查询条件
     * @param pageQuery 分页参数
     * @return 通知公告分页列表
     */
    @Override
    public TableDataInfo<SysNoticeVo> selectPageNoticeList(SysNoticeBo notice, PageQuery pageQuery) {
        LambdaQueryWrapper<SysNotice> lqw = buildQueryWrapper(notice);
        Page<SysNoticeVo> page = baseMapper.selectVoPage(pageQuery.build(), lqw);
        return TableDataInfo.build(page);
    }

    /**
     * 查询公告信息
     *
     * @param noticeId 公告ID
     * @return 公告信息
     */
    @Override
    public SysNoticeVo selectNoticeById(Long noticeId) {
        return baseMapper.selectVoById(noticeId);
    }

    /**
     * 查询公告列表
     *
     * @param notice 公告信息
     * @return 公告集合
     */
    @Override
    public List<SysNoticeVo> selectNoticeList(SysNoticeBo notice) {
        LambdaQueryWrapper<SysNotice> lqw = buildQueryWrapper(notice);
        return baseMapper.selectVoList(lqw);
    }

    private LambdaQueryWrapper<SysNotice> buildQueryWrapper(SysNoticeBo bo) {
        LambdaQueryWrapper<SysNotice> lqw = Wrappers.lambdaQuery();
        lqw.like(StringUtils.isNotBlank(bo.getNoticeTitle()), SysNotice::getNoticeTitle, bo.getNoticeTitle());
        lqw.eq(StringUtils.isNotBlank(bo.getNoticeType()), SysNotice::getNoticeType, bo.getNoticeType());
        if (StringUtils.isNotBlank(bo.getCreateByName())) {
            SysUserVo sysUser = userMapper.selectVoOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUserName, bo.getCreateByName()));
            lqw.eq(SysNotice::getCreateBy, ObjectUtils.notNullGetter(sysUser, SysUserVo::getUserId));
        }
        lqw.orderByAsc(SysNotice::getNoticeId);
        return lqw;
    }

    /**
     * 新增公告
     *
     * @param bo 公告信息
     * @return 结果
     */
    @Override
    public int insertNotice(SysNoticeBo bo) {
        SysNotice notice = MapstructUtils.convert(bo, SysNotice.class);
        // 2026-08-04：当前环境 SysNotice 实体的 MetaObjectHandler 自动填充未生效，
        // 在 Service 层手动赋值创建人/时间，确保落库与列表展示正常。
        LocalDateTime now = LocalDateTime.now();
        if (notice.getCreateTime() == null) {
            notice.setCreateTime(now);
        }
        notice.setUpdateTime(now);
        try {
            Long userId = LoginHelper.getUserId();
            if (notice.getCreateBy() == null) {
                notice.setCreateBy(userId);
            }
            notice.setUpdateBy(userId);
            if (notice.getCreateDept() == null) {
                notice.setCreateDept(LoginHelper.getDeptId());
            }
        } catch (Exception ignored) {
            // 未登录时使用占位，避免 401 阻断业务（与 MetaObjectHandler 兜底策略一致）
        }
        if (notice.getTenantId() == null) {
            notice.setTenantId(TenantHelper.getTenantId());
        }
        int rows = baseMapper.insert(notice);
        if (rows > 0 && bo != null) {
            // 回填生成主键，公告事件流据此关联 aggregate_id，避免事件成为孤儿记录。
            bo.setNoticeId(notice.getNoticeId());
        }
        return rows;
    }

    /**
     * 修改公告
     *
     * @param bo 公告信息
     * @return 结果
     */
    @Override
    public int updateNotice(SysNoticeBo bo) {
        SysNotice notice = MapstructUtils.convert(bo, SysNotice.class);
        try {
            notice.setUpdateBy(LoginHelper.getUserId());
        } catch (Exception ignored) {
            // 未登录时交给后续拦截器
        }
        notice.setUpdateTime(LocalDateTime.now());
        return baseMapper.updateById(notice);
    }

    /**
     * 删除公告对象
     *
     * @param noticeId 公告ID
     * @return 结果
     */
    @Override
    public int deleteNoticeById(Long noticeId) {
        return baseMapper.deleteById(noticeId);
    }

    /**
     * 批量删除公告信息
     *
     * @param noticeIds 需要删除的公告ID
     * @return 结果
     */
    @Override
    public int deleteNoticeByIds(Long[] noticeIds) {
        return baseMapper.deleteByIds(Arrays.asList(noticeIds));
    }
}
