package org.flowengine.hr.application.core.service.impl;

import cn.hutool.core.lang.Dict;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.service.TransferEffectService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrMasks;
import org.flowengine.hr.application.core.support.HrSalaries;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeExtensionRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrSalaryHistoryRepository;
import org.flowengine.hr.domain.core.repository.HrTransferRepository;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.service.ISysUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;

/**
 * 异动生效联动服务实现（前端 hr-effects.ts effectTransfer 同语义，单事务原子写入）。
 * 20261117-chenweihua：幂等短路最先 → 状态门 → 员工存在；after_data 快照 {deptId, postId, levelId, salary}
 * 逐字段「有值且变化才写才留痕」（前端 TRANSFER_FIELDS 同口径）：
 * deptId→sys_user.dept_id、postId→sys_user_post（新主岗+原兼岗，旧主岗剔除）+extension.primary_post_id、
 * levelId→extension.job_level_id、salary>0 且与最新定薪不同→hr_salary_history。
 * before_data 以生效时点真实快照重留痕（创建时快照可能已过期，changeLog 前值同基数）。
 *
 * <p>审批预留（需求 §9，Flowable 挂点）：审批接入后在此发起流程，审批回调驱动 effect；
 * B0 走「直接生效」路径，process_instance_id 恒空，不引 Flowable 依赖。
 * 薪资版本（定薪档案）：B2 薪酬域建表后在此写薪资版本（当前只写 hr_salary_history 沿革）。
 */
@Service("transferEffectService")
@RequiredArgsConstructor
public class TransferEffectServiceImpl implements TransferEffectService {

    private final HrTransferRepository transferRepository;
    private final HrEmployeeProjectionRepository projectionRepository;
    private final HrEmployeeExtensionRepository extensionRepository;
    private final HrSalaryHistoryRepository salaryHistoryRepository;
    private final HrChangeLogService changeLogService;
    private final ISysUserService sysUserService;

    private static final String DOC_APPROVED = "approved";
    private static final String DOC_EFFECTED = "effected";
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void effect(Long transferId) {
        if (transferId == null) {
            throw new ServiceException("异动单 id 不能为空");
        }
        HrTransfer doc = transferRepository.selectById(transferId);
        if (doc == null) {
            throw new ServiceException("异动单不存在或已删除");
        }
        if (DOC_EFFECTED.equals(doc.getApprovalStatus())) {
            return;
        }
        if (!DOC_APPROVED.equals(doc.getApprovalStatus())) {
            throw new ServiceException("仅已审批通过的异动单可生效");
        }
        Long userId = doc.getUserId();
        sysUserService.checkUserAllowed(userId);
        HrEmployeeView emp = projectionRepository.selectEmployeeByUserId(userId);
        if (emp == null) {
            throw new ServiceException("员工不存在");
        }
        Dict after = parseSnapshot(doc.getAfterData());
        Long nextDeptId = toLong(after.get("deptId"), "deptId");
        Long nextPostId = toLong(after.get("postId"), "postId");
        Long nextLevelId = toLong(after.get("levelId"), "levelId");
        BigDecimal nextSalary = toBigDecimal(after.get("salary"));

        BigDecimal latestSalary = HrSalaries.latestSalary(salaryHistoryRepository.selectByUserId(userId));
        String sourceDoc = String.valueOf(doc.getId());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();

        boolean deptChanged = nextDeptId != null && !nextDeptId.equals(emp.getDeptId());
        boolean postChanged = nextPostId != null && !nextPostId.equals(emp.getPostId());
        boolean levelChanged = nextLevelId != null && !nextLevelId.equals(emp.getLevelId());
        boolean salaryChanged = nextSalary != null && nextSalary.compareTo(BigDecimal.ZERO) > 0
                && nextSalary.compareTo(latestSalary) != 0;

        // 留痕先写（updateUser 预热缓存，后置失败回滚留幻影 —— T4 调序纪律）；逐字段前后值
        if (deptChanged) {
            appendLog(userId, emp.getNickName(), "deptId", str(emp.getDeptId()), str(nextDeptId), sourceDoc);
        }
        if (postChanged) {
            appendLog(userId, emp.getNickName(), "postId", str(emp.getPostId()), str(nextPostId), sourceDoc);
        }
        if (levelChanged) {
            appendLog(userId, emp.getNickName(), "levelId", str(emp.getLevelId()), str(nextLevelId), sourceDoc);
        }
        if (salaryChanged) {
            appendLog(userId, emp.getNickName(), "salary",
                    HrMasks.salary(latestSalary), HrMasks.salary(nextSalary), sourceDoc);
        }

        // 部门/主岗位：转发 ISysUserService.updateUser（不直接 UPDATE sys_user）。
        // 修复轮 R1（对齐前端 hr-effects.ts:107-121 emp.postId=next、otherPostIds 不变）：
        // postIds = 新主岗 + 全部原岗 − 当前主岗（旧主岗不保留为兼岗）；当前主岗取投影 COALESCE 口径。
        // updateUser clear=true 全量重插；roleIds 不携带 → insertUserRole 短路不清角色；
        // bo 其余列 null → NOT_NULL 策略不覆盖。
        if (deptChanged || postChanged) {
            SysUserBo bo = new SysUserBo();
            bo.setUserId(userId);
            if (deptChanged) {
                bo.setDeptId(nextDeptId);
            }
            if (postChanged) {
                LinkedHashSet<Long> postIds = new LinkedHashSet<>();
                postIds.add(nextPostId);
                Long currentPrimary = emp.getPostId();
                for (Long postId : projectionRepository.selectPostIdsByUserId(userId)) {
                    if (!Objects.equals(postId, currentPrimary)) {
                        postIds.add(postId);
                    }
                }
                bo.setPostIds(postIds.toArray(new Long[0]));
            }
            if (sysUserService.updateUser(bo) == 0) {
                throw new ServiceException("异动生效失败：更新部门/岗位未成功");
            }
        }
        // 主岗真源：extension.primary_post_id=新主岗（sys_user 无 post_id 列、sys_user_post 无主岗标志，
        // 投影 COALESCE 优先取本列 —— 否则新主岗 id>旧主岗 id 时读侧 min 口径主岗不变，台账失真）。
        // 存量用户无扩展行时回退建档（与调级同口径）。
        if (postChanged) {
            if (extensionRepository.updatePrimaryPost(userId, nextPostId, operator) == 0) {
                extensionRepository.insertHireInfo(userId, null, null, null, nextPostId, operator);
            }
        }
        // 职级：extension.job_level_id（存量用户无扩展行时回退建档）
        if (levelChanged) {
            if (extensionRepository.updateJobLevel(userId, nextLevelId, operator) == 0) {
                extensionRepository.insertHireInfo(userId, nextLevelId, null, null, null, operator);
            }
        }
        // 调薪：薪资沿革只增不改（生效日期空值兜底今天，前端 effectDate || today 同口径）
        if (salaryChanged) {
            HrSalaryHistory history = new HrSalaryHistory();
            history.setUserId(userId);
            history.setEffectDate(doc.getEffectDate() != null ? doc.getEffectDate() : LocalDate.now());
            history.setSalary(nextSalary);
            history.setSourceDoc(sourceDoc);
            history.setDelFlag(FLAG_OFF);
            history.setRevision(0);
            history.setCreateBy(operator);
            history.setCreateTime(now);
            history.setUpdateBy(operator);
            history.setUpdateTime(now);
            salaryHistoryRepository.append(history);
        }

        // 回写异动单：effected + before_data 生效时点真实快照留痕（after_data 原样保留）
        Map<String, Object> before = new LinkedHashMap<>();
        before.put("deptId", str(emp.getDeptId()));
        before.put("postId", str(emp.getPostId()));
        before.put("levelId", str(emp.getLevelId()));
        before.put("salary", latestSalary);
        doc.setBeforeData(JsonUtils.toJsonString(before));
        doc.setApprovalStatus(DOC_EFFECTED);
        doc.setUpdateBy(operator);
        doc.setUpdateTime(now);
        if (transferRepository.updateById(doc) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    /** 解析异动后快照 JSON；空/非法一律中文业务异常（零写入） */
    private Dict parseSnapshot(String json) {
        if (StringUtils.isBlank(json)) {
            throw new ServiceException("异动单缺少异动后快照，无法生效");
        }
        try {
            Dict dict = JsonUtils.parseMap(json);
            if (dict == null) {
                throw new ServiceException("异动后快照格式非法，应为 JSON 对象");
            }
            return dict;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("异动后快照格式非法，应为 JSON 对象");
        }
    }

    /** 快照 id 取值：前端契约是字符串雪花，兼容数字；空串/null → null（该字段不异动） */
    private Long toLong(Object value, String field) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        String raw = value.toString().trim();
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(raw);
        } catch (NumberFormatException e) {
            throw new ServiceException("异动后快照 " + field + " 格式非法：" + raw);
        }
    }

    /** 快照薪资取值：空串/null → null；非法数字中文业务异常 */
    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return null;
        }
        String raw = value.toString().trim();
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException e) {
            throw new ServiceException("异动后快照 salary 格式非法：" + raw);
        }
    }

    private void appendLog(Long userId, String entityName, String field, String before, String after, String sourceDoc) {
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity("employee");
        log.setEntityId(userId);
        log.setEntityName(entityName);
        log.setField(field);
        log.setBefore(before);
        log.setAfter(after);
        log.setSourceDoc(sourceDoc);
        changeLogService.append(log);
    }

    private String str(Object value) {
        return Objects.toString(value, "");
    }
}