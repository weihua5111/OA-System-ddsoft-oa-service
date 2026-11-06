package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CustomerOwnershipCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomerOwnership;
import org.flowengine.crm.domain.enums.CrmOwnershipActionEnum;
import org.flowengine.crm.domain.query.CustomerOwnershipQuery;
import org.flowengine.crm.domain.repository.FeCrmCustomerOwnershipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 客户归属变更流水应用服务。
 *
 * <p>20261103-chenweihua（BP-10）：只注入 Repository 端口（规范 R4），
 * 事务只放应用层（规范 R5）。
 *
 * <p><b>写流水失败不阻断主流程</b>：归属流水是「事后能查」的辅助记录，
 * 不是业务动作本身。写流水报错时只记日志，不回滚转移 ——
 * 转移成功但没有流水，比转移失败但有流水更可接受：
 * 前者能靠日志补记，后者会让用户以为没转成而重复操作。
 *
 * <p><b>列表不按登录人收敛</b>（20261106-chenweihua 审计 C-2 豁免档）：归属流水按 customer_id 取数，
 * 是客户详情页「归属变更」页签的数据源，可见性跟着客户走（客户列表已收敛）；
 * 表里同时有 operator_id（谁转的）与 owner_id（转到谁名下），
 * 任选一列收敛都会把「客户的历史归属链条」切成两截 —— 而这条链的价值恰恰在于完整。
 */
@Slf4j
@Service("crmCustomerOwnershipApplicationService")
@RequiredArgsConstructor
public class CustomerOwnershipApplicationService {

    private final FeCrmCustomerOwnershipRepository ownershipRepository;

    /** 分页上限：防止 pageSize 传成十万把整表拉进内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定 pageSize 时的默认条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 文本列长度上限：流水表的文本列都有长度上限，超长直接入库会报 value too long */
    private static final int MAX_TEXT_LENGTH = 500;

    /**
     * 分页查客户归属变更流水。
     *
     * @param pageNum  页码
     * @param pageSize 每页条数（服务端会压到上限）
     * @param query    查询条件
     * @return 归属流水分页
     */
    public PageResult<FeCrmCustomerOwnership> page(int pageNum, int pageSize, CustomerOwnershipQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return ownershipRepository.selectPage(num, size, query);
    }

    /**
     * 记录一条归属变更流水。
     *
     * <p>20261103-chenweihua（BP-10）：一次归属变更一条 ——
     * 归属记录页签的列是「目前归属 / 原来归属 / 客户类型 / …」，
     * 一行一次变更才填得满这十列；把「原来归属」和「目前归属」拆成两行，
     * 那一列就变成了「变更前 / 变更后」，读起来是另一张表。
     *
     * @param cmd 变更内容
     */
    @Transactional(rollbackFor = Exception.class)
    public void record(CustomerOwnershipCmd cmd) {
        if (cmd == null || cmd.getCustomerId() == null) {
            return;
        }
        try {
            fillOperator(cmd);
            FeCrmCustomerOwnership entity = new FeCrmCustomerOwnership();
            entity.setId(IdWorker.getId());
            entity.setCustomerId(cmd.getCustomerId());
            entity.setCustomerName(cmd.getCustomerName());
            entity.setCustomerType(cmd.getCustomerType());
            entity.setCustomerStatus(cmd.getCustomerStatus());
            entity.setIndustry(cmd.getIndustry());
            entity.setOwnerId(cmd.getOwnerId());
            entity.setOwnerName(cmd.getOwnerName());
            entity.setPreviousOwnerId(cmd.getPreviousOwnerId());
            entity.setPreviousOwnerName(cmd.getPreviousOwnerName());
            entity.setIsPublic(cmd.getIsPublic());
            entity.setProtectStart(cmd.getProtectStart());
            entity.setProtectEnd(cmd.getProtectEnd());
            entity.setActionType(cmd.getActionType() == null
                    ? CrmOwnershipActionEnum.CREATE.getCode() : cmd.getActionType());
            entity.setReason(truncate(cmd.getReason()));
            entity.setOperatorId(cmd.getOperatorId());
            entity.setOperatorName(cmd.getOperatorName());
            entity.setDeptId(cmd.getDeptId());
            entity.setOperateTime(cmd.getOperateTime() == null ? LocalDateTime.now() : cmd.getOperateTime());
            entity.setDelFlag("0");
            entity.setCreateTime(entity.getOperateTime());
            ownershipRepository.insert(entity);
        } catch (Exception e) {
            // 流水写不进去不能让主业务回滚：记录下来，靠日志补记
            log.warn("[CRM·客户归属] 写入失败: customerId={}, action={}, 原因={}",
                    cmd.getCustomerId(), cmd.getActionType(), e.getMessage());
        }
    }

    /**
     * 补齐操作人信息。
     *
     * <p>20261103-chenweihua（BP-10）：写流水的地方不止一处，
     * 每处都自己取一次登录人会写出三份口径；这里统一收口，
     * 调用方显式给了操作人时才用调用方的。
     *
     * <p>取登录人失败不能把业务动作带挂 —— 流水是辅助记录，没有它主流程照样成立。
     */
    private void fillOperator(CustomerOwnershipCmd cmd) {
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
            log.warn("[CRM·客户归属] 取当前登录人失败，操作人留空: {}", e.getMessage());
        }
    }

    /** 文本截断 */
    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        int max = value.length() > MAX_TEXT_LENGTH ? MAX_TEXT_LENGTH : value.length();
        return value.substring(0, max);
    }
}
