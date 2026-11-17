package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.cmd.HrEmployeeProfileCmd;
import org.flowengine.hr.application.core.query.HrEmployeeQuery;
import org.flowengine.hr.application.core.service.EmployeeProjectionService;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.service.ISysUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 员工投影应用服务实现（花名册/档案）。
 * 20261117-chenweihua：读走只读 join 投影端口；写转发 ISysUserService，不直接 UPDATE sys_user。
 * updateUserProfile 对 phone/email/sex 是整列 SET（null 覆盖），必须先读后合并 —— 与 hr 仓储先读后改同纪律。
 * 每次写逐字段变更留痕（hr_change_log），phone/email 属敏感字段写入侧掩码。
 * 建账号/删账号属入职生效（T6）与系统管理域，B0 不提供 employee create/delete。
 */
@Service("employeeProjectionService")
@RequiredArgsConstructor
public class EmployeeProjectionServiceImpl implements EmployeeProjectionService {

    private final HrEmployeeProjectionRepository projectionRepository;
    private final ISysUserService sysUserService;
    private final HrChangeLogService changeLogService;

    private static final String ENTITY_EMPLOYEE = "employee";
    private static final String STATUS_NORMAL = "0";
    private static final String STATUS_DISABLED = "1";
    private static final String NOT_FOUND = "员工不存在或已删除";

    @Override
    public PageResult<HrEmployeeView> page(int pageNum, int pageSize, HrEmployeeQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        String keyword = null;
        Long deptId = null;
        String status = null;
        if (query != null) {
            keyword = query.getKeyword();
            deptId = query.getDeptId();
            status = query.getStatus();
        }
        return projectionRepository.selectEmployeePage(num, size, keyword, deptId, status);
    }

    @Override
    public HrEmployeeView detail(Long userId) {
        if (userId == null) {
            throw new ServiceException("员工 id 不能为空");
        }
        HrEmployeeView view = projectionRepository.selectEmployeeByUserId(userId);
        if (view == null) {
            throw new ServiceException(NOT_FOUND);
        }
        // 主岗位以投影 COALESCE(extension.primary_post_id, min(post_id)) 为准，其余为兼岗
        // （修复轮 R1：主岗不必是最小 post_id，按主岗 id 排除而非 subList(1..)）
        List<Long> postIds = projectionRepository.selectPostIdsByUserId(userId);
        Long primaryPostId = view.getPostId();
        view.setOtherPostIds(postIds.stream().filter(id -> !Objects.equals(id, primaryPostId)).toList());
        return view;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProfile(HrEmployeeProfileCmd cmd) {
        if (cmd == null || cmd.getUserId() == null) {
            throw new ServiceException("员工 id 不能为空");
        }
        if (cmd.getSex() != null && !List.of("0", "1", "2").contains(cmd.getSex())) {
            throw new ServiceException("性别非法，应为 0/1/2");
        }
        sysUserService.checkUserAllowed(cmd.getUserId());
        SysUserVo exist = sysUserService.selectUserById(cmd.getUserId());
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        // 先读后合并：updateUserProfile 对 phone/email/sex 整列 SET，cmd 未携带的字段保持原值
        String nickName = StringUtils.isNotBlank(cmd.getNickName()) ? cmd.getNickName().trim() : exist.getNickName();
        String phonenumber = cmd.getPhonenumber() != null ? cmd.getPhonenumber() : exist.getPhonenumber();
        String email = cmd.getEmail() != null ? cmd.getEmail() : exist.getEmail();
        String sex = cmd.getSex() != null ? cmd.getSex() : exist.getSex();
        String address = cmd.getAddress() != null ? cmd.getAddress() : exist.getAddress();

        SysUserBo bo = new SysUserBo();
        bo.setUserId(cmd.getUserId());
        bo.setNickName(nickName);
        bo.setPhonenumber(phonenumber);
        bo.setEmail(email);
        bo.setSex(sex);
        bo.setAddress(address);
        // 20261117-chenweihua：转发绕过 system Controller 层校验，服务侧补 phone/email 唯一性（空值跳过，
        // bo 带 userId 排除自身）；格式校验服务层无现成方法，留 T5 Controller 层 @Email/@Size 口径兜底
        if (StringUtils.isNotBlank(phonenumber) && !sysUserService.checkPhoneUnique(bo)) {
            throw new ServiceException("手机号码已存在");
        }
        if (StringUtils.isNotBlank(email) && !sysUserService.checkEmailUnique(bo)) {
            throw new ServiceException("邮箱已存在");
        }
        // 20261117-chenweihua：留痕先写、转发后执行——updateUserProfile 内部 primeUserCache 会在 HR 事务
        // 提交前预热 Redis，若留痕后置且失败回滚，缓存留幻影值；调序后转发失败整体回滚，缓存不会被预热
        appendIfChanged(cmd.getUserId(), exist.getNickName(), "nickName", exist.getNickName(), nickName, false);
        appendIfChanged(cmd.getUserId(), exist.getNickName(), "phonenumber", exist.getPhonenumber(), phonenumber, true);
        appendIfChanged(cmd.getUserId(), exist.getNickName(), "email", exist.getEmail(), email, true);
        appendIfChanged(cmd.getUserId(), exist.getNickName(), "sex", exist.getSex(), sex, false);
        appendIfChanged(cmd.getUserId(), exist.getNickName(), "address", exist.getAddress(), address, false);
        if (sysUserService.updateUserProfile(bo) == 0) {
            throw new ServiceException("员工资料更新失败，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long userId, String status) {
        if (userId == null) {
            throw new ServiceException("员工 id 不能为空");
        }
        if (!STATUS_NORMAL.equals(status) && !STATUS_DISABLED.equals(status)) {
            throw new ServiceException("账号状态非法，应为 0（正常）或 1（停用）");
        }
        sysUserService.checkUserAllowed(userId);
        SysUserVo exist = sysUserService.selectUserById(userId);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        if (Objects.equals(exist.getStatus(), status)) {
            // 幂等：状态未变化不写库不留痕
            return;
        }
        if (sysUserService.updateUserStatus(userId, status) == 0) {
            throw new ServiceException("员工状态更新失败，请刷新后重试");
        }
        appendIfChanged(userId, exist.getNickName(), "status", exist.getStatus(), status, false);
    }

    /** 逐字段留痕：值未变化不写；敏感字段（phone/email）写入侧掩码 */
    private void appendIfChanged(Long userId, String entityName, String field, String before, String after, boolean sensitive) {
        if (Objects.equals(before, after)) {
            return;
        }
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity(ENTITY_EMPLOYEE);
        log.setEntityId(userId);
        log.setEntityName(entityName);
        log.setField(field);
        log.setBefore(sensitive ? mask(before) : before);
        log.setAfter(sensitive ? mask(after) : after);
        changeLogService.append(log);
    }

    /** 掩码：保留首尾各 1/3，中间以 * 代替；空值原样返回 */
    private String mask(String value) {
        if (StringUtils.isBlank(value) || value.length() <= 2) {
            return value;
        }
        int keep = Math.max(1, value.length() / 3);
        return value.substring(0, keep) + "*".repeat(value.length() - 2 * keep) + value.substring(value.length() - keep);
    }
}