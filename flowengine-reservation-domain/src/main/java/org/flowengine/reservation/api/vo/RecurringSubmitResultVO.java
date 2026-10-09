package org.flowengine.reservation.api.vo;

import java.io.Serializable;
import java.util.List;

/**
 * 周期预约提交结果（P3-4）。
 * 20261007 深审修复：文档要求「跳过冲突期次，返回成功列表 + 失败原因」，
 * 原实现只返回成功单号列表，被跳过的期次原因只进日志，用户无从知道哪几期没约上、为什么。
 *
 * @param parentOrderId 父单主键（字符串，防雪花精度丢失）；仅作分组容器，不占库存、不参与流转
 * @param childOrderIds 成功创建的子单主键列表
 * @param skipped       被跳过的期次及原因（skipConflict=false 整批失败时为空列表）
 */
public record RecurringSubmitResultVO(String parentOrderId, List<String> childOrderIds,
                                      List<Skipped> skipped) implements Serializable {

    /**
     * 被跳过的期次。
     *
     * @param date   期次日期（yyyy-MM-dd）
     * @param reason 跳过原因（如「时段库存不足」「重复预约」）
     */
    public record Skipped(String date, String reason) implements Serializable {
    }
}
