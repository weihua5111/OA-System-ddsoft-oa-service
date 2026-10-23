package org.flowengine.oaproject.task.application.dto;

/**
 * 定时检查记录VO
 *
 * <p>20261023-chenweihua：日期统一在转换层格式化为字符串，
 * 避免 LocalDate 未注册全局序列化器时输出成数组。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskCheckRecordVO(
        Long id,
        Long checkItemId,
        Long taskId,
        Long subTaskId,
        /** 检查日期 yyyy-MM-dd */
        String checkDate,
        /** 检查结果说明 */
        String result,
        /** 本次检查是否通过 0否 1是 */
        Integer finished,
        Long checkBy,
        String checkByName,
        /** 记录创建时间 yyyy-MM-dd HH:mm:ss */
        String createTime
) {
}
