package org.flowengine.asset.application.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * F0 八项的操作型入参集中定义。为什么不用 Map：record 明确字段契约，
 * 编译期即可发现字段漂移，避免 Controller 里散落的 get()/类型强转。
 */

/** F0-1 凭据状态切换。 */
public final class F0OperationDTOs {

    private F0OperationDTOs() {
    }

    public record StatusDTO(String status) {}

    /** F0-1 API Key 新建入参。 */
    public record ApiKeyRow(String keyName, String scopes, String expireAt, String remark) {}

    /** F0-1 Webhook 手动推送入参。 */
    public record WebhookResultDTO(String eventType, String payload) {}

    /** F0-1 Webhook 订阅新建。 */
    public record WebhookSaveDTO(String subName, String eventTypes, String endpointUrl, String secret, String remark) {}

    /** F0-1 集成配置新建。 */
    public record IntegrationSaveDTO(String configCode, String configName, String integrationType,
                                     String endpointUrl, String authConfig, String remark) {}

    /** F0-1 API Key 创建结果，明文密钥仅此一次返回。 */
    public record ApiKeyCreatedVO(String id, String accessKey, String secretPlain) {}

    /** F0-2 折旧预览/过账入参。 */
    public record DepreciationPostDTO(String period, List<DepLineDTO> lines) {}
    public record DepLineDTO(String assetId, String method, String originalValue, String salvageRate,
                             String usefulLife, String usedMonths, String periodUnits, String totalUnits) {}

    /** F0-2 凭证推送入参。 */
    public record VoucherPushDTO(String period, String voucherNo) {}

    /** F0-4 点检计划新建。 */
    public record InspectionPlanDTO(String name, String assetIds, Integer cycleValue, String cycleUnit,
                                    String assigneeId, String assigneeName, String sopCode, String sopVersion,
                                    String nextDue, String remark) {}

    /** F0-4 点检任务生成入参。 */
    public record GenTaskDTO(String planId) {}

    /** F0-4 异常转工单。 */
    public record AbnormalToWoDTO(String recordId, String woNo, String remark) {}

    /** F0-5 检定记录新建。 */
    public record VerifyLogDTO(String deviceId, String certNo, String certType, String certFileId,
                               String issueDate, String expireDate, String verifyOrg, String verifyResult,
                               String remark) {}

    /** F0-5 证书上传（附件ID）。 */
    public record CertificateDTO(String certFileId) {}

    /** F0-6 采购订单新建。 */
    public record PurchaseOrderDTO(String orderNo, String supplierId, String supplierName, String contractNo,
                                   String orderDate, String expectedDate, String remark,
                                   List<PurchaseItemDTO> items) {}
    public record PurchaseItemDTO(String assetName, String categoryId, String spec, String model,
                                  String quantity, String unit, String unitPrice, String remark) {}

    /** F0-6 验收入参：按明细行指定验收数量，逐行建卡。 */
    public record AcceptDTO(List<AcceptLineDTO> lines, String remark) {}
    public record AcceptLineDTO(String itemId, String quantity, String locationId, String ownerUserId,
                                String deptId, String useStatus) {}

    /** F0-7 从工单转知识。 */
    public record FromWoDTO(String woNo, String faultCode, String title, String faultDesc, String category,
                            String cause, String solution, String spareParts, String laborMinutes, String score) {}

    /** F0-8 盘点子任务新建。 */
    public record InventoryTaskDTO(String taskNo, String planNo, String planName, String ownerId, String ownerName,
                                   String scopeText, String assetIds, String method, String dueDate, String remark) {}

    /** F0-8 差异确认回写入参。 */
    public record DiffConfirmDTO(String taskId, String assetId, String diffType, String toLocationId,
                                 String toStatus, String toOwnerUserId, String remark) {}
}
