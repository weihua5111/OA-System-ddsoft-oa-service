package org.flowengine.workflow.domain.service;

import java.util.List;

/**
 * 抄送领域服务接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface CcDomainService {

    /**
     * 校验抄送前置条件
     *
     * @param instId   实例ID
     * @param userId   操作用户ID
     * @param ccUserIds 被抄送人ID列表
     * @return 校验结果
     */
    CcValidationResult validateCcPermission(String instId, String userId, List<String> ccUserIds);

    /**
     * 抄送结果
     */
    record CcValidationResult(
            boolean valid,
            String errorCode,
            String errorMessage,
            List<String> validCcUsers
    ) {
        public static CcValidationResult success(List<String> validCcUsers) {
            return new CcValidationResult(true, null, null, validCcUsers);
        }

        public static CcValidationResult failure(String errorCode, String errorMessage) {
            return new CcValidationResult(false, errorCode, errorMessage, List.of());
        }
    }

    /**
     * 校验是否允许抄送
     */
    boolean canCc(String instId);

    /**
     * 校验用户是否已被抄送
     */
    boolean isAlreadyCc(String instId, String ccUserId);

    /**
     * 校验用户是否在流程中（不能抄送自己）
     */
    boolean isUserInProcess(String instId, String userId);
}
