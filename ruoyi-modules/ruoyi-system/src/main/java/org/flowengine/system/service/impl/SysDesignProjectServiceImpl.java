package org.flowengine.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.SysDesignPage;
import org.flowengine.system.domain.SysDesignProject;
import org.flowengine.system.domain.bo.SysDesignProjectBo;
import org.flowengine.system.domain.vo.SysDesignProjectVo;
import org.flowengine.system.mapper.SysDesignPageMapper;
import org.flowengine.system.mapper.SysDesignProjectMapper;
import org.flowengine.system.service.ISysDesignProjectService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

/**
 * AI 设计项目服务实现
 * <p>
 * 项目归属以 userId（创建人）为准，采用软删除（del_flag='2'），查询均过滤 del_flag='0'。
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysDesignProjectServiceImpl implements ISysDesignProjectService {

    /** 软删除标志 */
    private static final String DELETED = "2";

    private final SysDesignProjectMapper projectMapper;
    private final SysDesignPageMapper pageMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<SysDesignProjectVo> create(SysDesignProjectBo bo) {
        Long userId = currentUserId();
        if (userId == null) {
            return R.fail("未登录或会话已过期");
        }
        SysDesignProject project = BeanUtil.copyProperties(bo, SysDesignProject.class);
        // id 置空，交给 MyBatis-Plus 生成雪花 ID（与其它 design 表一致）
        project.setId(null);
        project.setUserId(userId);
        project.setStatus(StrUtil.isBlank(project.getStatus()) ? "0" : project.getStatus());
        project.setDelFlag("0");
        // 显式补齐创建时间：BaseEntity 自动填充未覆盖该自定义实体，否则 create_time 会存空
        project.setCreateTime(new Date());
        projectMapper.insert(project);
        return R.ok(BeanUtil.copyProperties(project, SysDesignProjectVo.class));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<SysDesignProjectVo> update(SysDesignProjectBo bo) {
        if (ObjectUtil.isNull(bo.getId())) {
            return R.fail("项目ID不能为空");
        }
        Long userId = currentUserId();
        if (userId == null) {
            return R.fail("未登录或会话已过期");
        }
        // 越权校验：仅允许操作本人名下未删除的项目
        SysDesignProject exist = selectOwned(bo.getId(), userId);
        if (exist == null) {
            return R.fail("项目不存在、已删除或无权操作");
        }
        SysDesignProject project = BeanUtil.copyProperties(bo, SysDesignProject.class);
        // 防止越权篡改归属人：userId 以登录态为准，忽略请求体传入值
        project.setUserId(userId);
        project.setUpdateTime(new Date());
        projectMapper.updateById(project);
        SysDesignProject latest = projectMapper.selectById(bo.getId());
        return R.ok(BeanUtil.copyProperties(latest, SysDesignProjectVo.class));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> delete(String id) {
        Long userId = currentUserId();
        if (userId == null) {
            return R.fail("未登录或会话已过期");
        }
        SysDesignProject exist = selectOwned(id, userId);
        if (exist == null) {
            return R.fail("项目不存在、已删除或无权操作");
        }
        LambdaUpdateWrapper<SysDesignProject> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SysDesignProject::getId, id)
            .set(SysDesignProject::getDelFlag, DELETED);
        projectMapper.update(null, wrapper);
        // 级联清理：软删除该项目下的所有页面（按 project_id 精确清理，避免残留孤儿数据）
        // 与 saveDesignData 的软删除语义一致：del_flag '0'=正常 '2'=删除
        LambdaUpdateWrapper<SysDesignPage> pageWrapper = new LambdaUpdateWrapper<>();
        pageWrapper.eq(SysDesignPage::getProjectId, id)
            .eq(SysDesignPage::getDelFlag, "0")
            .set(SysDesignPage::getDelFlag, DELETED);
        pageMapper.update(null, pageWrapper);
        return R.ok();
    }

    @Override
    public R<SysDesignProjectVo> getById(String id) {
        Long userId = currentUserId();
        if (userId == null) {
            return R.fail("未登录或会话已过期");
        }
        SysDesignProject project = selectOwned(id, userId);
        if (project == null) {
            return R.fail("项目不存在、已删除或无权操作");
        }
        return R.ok(BeanUtil.copyProperties(project, SysDesignProjectVo.class));
    }

    @Override
    public R<List<SysDesignProjectVo>> list() {
        Long userId = currentUserId();
        if (userId == null) {
            return R.fail("未登录或会话已过期");
        }
        LambdaQueryWrapper<SysDesignProject> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignProject::getUserId, userId)
            .eq(SysDesignProject::getDelFlag, "0")
            .orderByDesc(SysDesignProject::getCreateTime);
        List<SysDesignProject> list = projectMapper.selectList(wrapper);
        return R.ok(BeanUtil.copyToList(list, SysDesignProjectVo.class));
    }

    /**
     * 获取当前登录用户主键，未登录返回 null。
     * <p>
     * 注意：不能使用 {@code LoginHelper.getUserId()} —— 本项目 PasswordAuthStrategy 登录时
     * 不写 Sa-Token session 的 extra，该方法会返回 null，导致 {@code user_id} 存空、
     * 列表永远查不到。必须走 {@code getLoginUser().getUserId()}（Redis 优先通道），
     * 与 DesignSystemController 保持一致。
     */
    private Long currentUserId() {
        var loginUser = LoginHelper.getLoginUser();
        return loginUser == null ? null : loginUser.getUserId();
    }

    /**
     * 查询当前用户名下、未删除的项目；不存在或无权访问时返回 null。
     */
    private SysDesignProject selectOwned(String id, Long userId) {
        SysDesignProject project = projectMapper.selectById(id);
        if (project == null || DELETED.equals(project.getDelFlag())
            || !ObjectUtil.equals(project.getUserId(), userId)) {
            return null;
        }
        return project;
    }
}