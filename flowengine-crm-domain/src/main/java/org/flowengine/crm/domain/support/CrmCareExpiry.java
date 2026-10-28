package org.flowengine.crm.domain.support;

import java.time.LocalDate;

/**
 * 客户关怀过期判定。
 * 20261026-chenweihua：生日列存的是出生年月日，年份与「今年」不同，
 * 所以过期只能按月日比较 —— 生日落在本月且当前日期已过生日即算过期候选。
 * 按完整日期比较会把去年出生、本月过生日的联系人判成「还没到」，提醒就永远不会触发。
 *
 * <p><b>过期不写回库</b>：库里存的仍是未处理，过期是查询期算出来的。
 * 写成库状态就得依赖定时任务扫库，任务漏跑一次，这条关怀就永远停在未处理，
 * 界面上还会继续提醒已经过期的客户。
 *
 * <p>本类放在领域层：判定口径是业务规则，仓储实现（拼查询条件）与应用层（回填出参状态）
 * 都要用它，两边各写一遍必然出现「筛出来的和显示的对不上」。
 */
public final class CrmCareExpiry {

    private CrmCareExpiry() {
    }

    /**
     * 是否属于过期候选。
     * 20261026-chenweihua：只对生日类型生效 —— 节日的过期口径按固定日期推算，
     * 拿生日规则套到节日上会把还没到的节日提前判成过期。
     *
     * @param careType 关怀类型
     * @param birthday 生日，可为空
     * @param today    当前日期
     * @return 是过期候选返回 true
     */
    public static boolean isExpiredCandidate(String careType, LocalDate birthday, LocalDate today) {
        if (!"birthday".equals(careType) || birthday == null || today == null) {
            return false;
        }
        return birthday.getMonthValue() == today.getMonthValue()
                && birthday.getDayOfMonth() <= today.getDayOfMonth();
    }
}
