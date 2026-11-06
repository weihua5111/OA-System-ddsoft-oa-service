package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.BizChangeLogCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBizChangeLog;
import org.flowengine.crm.domain.enums.CrmChangeTypeEnum;
import org.flowengine.crm.domain.query.BizChangeLogQuery;
import org.flowengine.crm.domain.repository.FeCrmBizChangeLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;

/**
 * 业务变更流水应用服务。
 *
 * <p>20261030-chenweihua（BP-09）：只注入 Repository 端口（规范 R4），
 * 事务只放应用层（规范 R5）。
 *
 * <p><b>写流水失败不阻断主流程</b>：流水是「事后能查」的辅助记录，
 * 不是业务动作本身。写流水报错时只记日志，不回滚订单转移 ——
 * 转移成功但没有流水，比转移失败但有流水更可接受：
 * 前者能靠日志补记，后者会让用户以为没转成而重复操作。
 *
 * <p><b>列表不按登录人收敛</b>（20261106-chenweihua 审计 C-2 豁免档）：流水按 biz_type + biz_id 取数，
 * 是业务对象详情页的页签，可见性跟着业务对象走（对象列表已收敛）；
 * 表里的 operator_id 是「谁做的这次变更」，按它过滤等于把别人的操作历史对当事人藏起来。
 */
@Slf4j
@Service("crmBizChangeLogApplicationService")
@RequiredArgsConstructor
public class CrmBizChangeLogApplicationService {

    private final FeCrmBizChangeLogRepository changeLogRepository;

    /** 分页上限：防止 pageSize 传成十万把整表拉进内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定 pageSize 时的默认条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /**
     * 分页查业务变更流水。
     *
     * <p>20261102-chenweihua（BP-12）：线索 / 联系人详情的「操作日志」页签
     * 按 biz_type + biz_id + 时间区间取流水。
     *
     * @param pageNum  页码
     * @param pageSize 每页条数（服务端会压到上限）
     * @param query    查询条件
     * @return 流水分页
     */
    public PageResult<FeCrmBizChangeLog> page(int pageNum, int pageSize, BizChangeLogQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return changeLogRepository.selectPage(num, size, query);
    }

    /**
     * 记录一组资料变更：<b>一个字段一条流水</b>。
     *
     * <p>20261102-chenweihua（BP-12）：操作日志页签的列是
     * 「操作时间 / 操作人员 / 操作类型 / 字段名 / 旧字段值 / 新字段值 / 备注」——
     * 一行一个字段才填得满这七列；把多个字段挤进一行，字段名那一列就没法看。
     *
     * <p>值没变的字段不记：日志里混着「改成一样的值」会让真正的变更被淹没。
     *
     * @param bizType   业务对象类型
     * @param bizId     业务对象主键
     * @param bizName   业务对象名称
     * @param oldValues 变更前的值（键为字段名）
     * @param newValues 变更后的值（键为字段名）
     */
    public void recordFieldChanges(String bizType, Long bizId, String bizName,
                                   Map<String, String> oldValues, Map<String, String> newValues) {
        if (bizType == null || bizId == null || oldValues == null || newValues == null) {
            return;
        }
        for (Map.Entry<String, String> entry : newValues.entrySet()) {
            String field = entry.getKey();
            String newValue = entry.getValue();
            String oldValue = oldValues.get(field);
            if (Objects.equals(oldValue, newValue)) {
                continue;
            }
            BizChangeLogCmd cmd = new BizChangeLogCmd();
            cmd.setBizType(bizType);
            cmd.setBizId(bizId);
            cmd.setBizName(bizName);
            cmd.setChangeType(CrmChangeTypeEnum.FIELD_CHANGE.getCode());
            cmd.setChangeField(field);
            cmd.setOldValue(oldValue);
            cmd.setNewValue(newValue);
            record(cmd);
        }
    }

    /**
     * 补齐操作人信息。
     *
     * <p>20261102-chenweihua（BP-12）：写流水的地方不止一处（资料变更 / 跟进 / 转移），
     * 每处都自己取一次登录人会写出三份口径；这里统一收口，
     * 调用方显式给了操作人时才用调用方的。
     *
     * <p>取登录人失败不能把业务动作带挂 —— 流水是辅助记录，没有它主流程照样成立。
     */
    private void fillOperator(BizChangeLogCmd cmd) {
        try {
            if (cmd.getOperatorId() == null) {
                cmd.setOperatorId(LoginHelper.getUserId());
            }
            if (StringUtils.isBlank(cmd.getOperatorName())) {
                String nickname = LoginHelper.getNickName();
                cmd.setOperatorName(StringUtils.isBlank(nickname) ? LoginHelper.getUsername() : nickname);
            }
            if (cmd.getDeptId() == null) {
                cmd.setDeptId(LoginHelper.getDeptId());
            }
        } catch (Exception e) {
            log.warn("[CRM·变更流水] 取当前登录人失败，操作人留空: {}", e.getMessage());
        }
    }

    /**
     * 记录一条变更流水。
     *
     * @param cmd 变更内容
     */
    @Transactional(rollbackFor = Exception.class)
    public void record(BizChangeLogCmd cmd) {
        if (cmd == null || cmd.getBizId() == null) {
            return;
        }
        try {
            // 20261102-chenweihua（BP-12）：操作人必须**先**补齐再组装 log ——
            // 组装完再补 cmd 就晚了，log 里的 operator_id / operator_name 会一直是 null
            // （页面上的「操作人员」列空着，看起来像没人改过）。
            fillOperator(cmd);
            FeCrmBizChangeLog log = new FeCrmBizChangeLog();
            log.setId(IdWorker.getId());
            log.setBizType(cmd.getBizType());
            log.setBizId(cmd.getBizId());
            log.setBizName(cmd.getBizName());
            log.setChangeType(cmd.getChangeType() == null ? CrmChangeTypeEnum.OTHER.getCode() : cmd.getChangeType());
            log.setChangeField(cmd.getChangeField());
            log.setOldValue(truncate(cmd.getOldValue()));
            log.setNewValue(truncate(cmd.getNewValue()));
            log.setReason(truncate(cmd.getReason()));
            log.setOperatorId(cmd.getOperatorId());
            log.setOperatorName(cmd.getOperatorName());
            log.setDeptId(cmd.getDeptId());
            log.setDelFlag("0");
            log.setCreateTime(cmd.getChangeTime() == null ? LocalDateTime.now() : cmd.getChangeTime());
            changeLogRepository.insert(log);
        } catch (Exception e) {
            // 流水写不进去不能让主业务回滚：记录下来，靠日志补记
            log.warn("[CRM·变更流水] 写入失败: bizType={}, bizId={}, 原因={}",
                    cmd.getBizType(), cmd.getBizId(), e.getMessage());
        }
    }

    /**
     * 记录一次「转移」。
     *
     * @param cmd 变更内容（changeType 留空时按转移写）
     */
    public void recordTransfer(BizChangeLogCmd cmd) {
        if (cmd == null) {
            return;
        }
        if (cmd.getChangeType() == null) {
            cmd.setChangeType(CrmChangeTypeEnum.TRANSFER.getCode());
        }
        if (cmd.getChangeField() == null) {
            cmd.setChangeField("ownerName");
        }
        record(cmd);
    }

    /**
     * 记录一次「归属变更」。
     *
     * @param cmd 变更内容（changeType 留空时按归属变更写）
     */
    public void recordOwnerChange(BizChangeLogCmd cmd) {
        if (cmd == null) {
            return;
        }
        if (cmd.getChangeType() == null) {
            cmd.setChangeType(CrmChangeTypeEnum.OWNER_CHANGE.getCode());
        }
        if (cmd.getChangeField() == null) {
            cmd.setChangeField("ownerName");
        }
        record(cmd);
    }

    /**
     * 文本截断。
     * 20261030-chenweihua：流水表的三个文本列都有长度上限，
     * 超长直接入库会报「value too long」把主流程带挂 —— 截断比炸掉划算。
     */
    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        int max = value.length() > 1000 ? 1000 : value.length();
        return value.substring(0, max);
    }
}
