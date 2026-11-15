package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerChangeLog;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 伙伴变更流水构造工具（系统副作用留痕专用）。
 * 20261115-chenweihua：准入审核 / 黑名单列入 / 解禁等动作的副作用统一经此构造流水实体，
 * 再由各服务注入 {@code FePartnerChangeLogRepository.insert} 写入 ——
 * 绕过 changelog 应用服务的范围校验（副作用的合法性已由动作本身校验）。
 *
 * <p>审计口径与手工新增一致：create_by 存登录账号，operator 存展示名，createTime 置当前时刻。
 */
public final class PartnerChangeLogs {

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String FLAG_OFF = "0";

    private PartnerChangeLogs() {
    }

    /**
     * 构造一条变更流水（未落库）。
     *
     * @param reasonCode 状态流转原因码（N10），非状态流转传 null
     */
    public static FePartnerChangeLog of(Long partnerId, String changeType, String fieldName,
                                        String oldValue, String newValue, String reasonCode) {
        LocalDateTime now = LocalDateTime.now();
        FePartnerChangeLog entity = new FePartnerChangeLog();
        entity.setPartnerId(partnerId);
        entity.setChangeType(changeType);
        entity.setFieldName(fieldName);
        entity.setOldValue(oldValue);
        entity.setNewValue(newValue);
        entity.setOperator(PartnerAudit.nickName());
        entity.setCreateTime(now.format(DATETIME));
        entity.setReasonCode(reasonCode);
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return entity;
    }
}