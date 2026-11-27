package org.flowengine.hr.application.core.support;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.springframework.stereotype.Component;

/**
 * 工号生成器（需求 §11 确认：入职年份 + 4 位流水，如 20260001，可手工改）。
 * 20261117-chenweihua：与前端 demo/logic.ts nextEmployeeNo 同口径 ——
 * 取当年（前缀开头且长度 8）最大流水 +1；非数字后缀忽略（解析失败回退 0 起步）。
 * 唯一校验查存在则递增重试（库无 employee_no 唯一索引 —— 存量可能重复，需求已确认服务层收敛）。
 *
 * <p>并发口径：必须在生效事务内调用；synchronized 收敛单实例内并发取号。
 * 跨实例/跨未提交事务的极端竞态仍可能撞号（无唯一索引兜底），残留风险已在 b0-t6 报告注明，
 * 撞号时入职生效的工号冲突前置校验会拒绝后到者，不产生重复工号档案。
 */
@Component
@RequiredArgsConstructor
public class HrEmployeeNoGenerator {

    private final HrEmployeeProjectionRepository projectionRepository;

    /** 4 位流水上限 */
    private static final int MAX_SEQ = 9999;
    /** 递增重试上限（防脏数据导致死循环） */
    private static final int MAX_RETRY = 10000;

    /**
     * 生成当年下一个可用工号。
     * @param year 入职年份（取拟入职日期年份，与前端 effectOnboarding 同口径）
     */
    public synchronized String nextEmployeeNo(int year) {
        String prefix = String.valueOf(year);
        int seq = parseSeq(projectionRepository.selectMaxEmployeeNoByPrefix(prefix));
        for (int i = 0; i < MAX_RETRY; i++) {
            seq++;
            if (seq > MAX_SEQ) {
                throw new ServiceException(year + " 年工号流水已用尽（上限 9999），请手工指定工号");
            }
            String candidate = prefix + String.format("%04d", seq);
            if (!projectionRepository.existsEmployeeNo(candidate)) {
                return candidate;
            }
        }
        throw new ServiceException("工号生成失败（连续冲突超过重试上限），请手工指定工号");
    }

    /** 解析最大值后 4 位流水；空值/非数字后缀回退 0（前端 Number() NaN 忽略同口径） */
    private int parseSeq(String maxNo) {
        if (maxNo == null || maxNo.length() != 8) {
            return 0;
        }
        try {
            return Integer.parseInt(maxNo.substring(4));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}