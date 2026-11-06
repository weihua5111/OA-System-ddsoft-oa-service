package org.flowengine.workflow.domain.model.definition;

import org.flowengine.common.core.exception.ServiceException;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 流程「使用帮助（办事指南）」配置聚合根，对应表 fe_wf_hall_config。
 *
 * 依赖：无（纯数据载体，不依赖任何框架与基础设施类型）
 * 被依赖：FlowHallConfigRepository / FlowHallConfigApplicationService / FlowHallConfigRepositoryAdapter
 * 约束：一个 definitionId 在同一租户下只对应一条未删除记录，由数据库部分唯一索引兜底
 *
 * 20261104-chenweihua
 *
 * 为什么数组/对象型字段一律用 List<Map> 与 Map，而不是逐一定义值对象：
 * 这份配置后端只做「整体存取」，字段结构完全由前端 hall-config/config.ts 决定且仍在持续演进
 * （陆续加过 faqs、consultUser、materialHeaders、footerButtons，以及 footerButtons 内的功能开关）。
 * 若在后端建成强类型值对象，前端新增一个键会被 Jackson 当未知属性丢弃，
 * 保存后再读回来该键就静默消失了 —— 这是最难被发现的一类数据丢失。
 * 用 Map 原样透传则新增字段无需改后端，也不存在丢键问题。
 *
 * 各字段与 JSON 的对应关系见 fe_wf_hall_config 的 COMMENT ON COLUMN。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FlowHallConfig {

    /** 主键，雪花算法 */
    private Long id;

    /** 流程定义ID */
    private String definitionId;

    /** 事项标题 */
    private String title;

    /** 标签文案数组 */
    private List<String> tags;

    /** 头部键值项数组：key/label/value/color/required */
    private List<Map<String, Object>> metaFields;

    /** 综合评分，0-10 */
    private BigDecimal score;

    /** 评分旁说明文案 */
    private String scoreLabel;

    /** 锚点导航数组：key/label/blockTitle/enabled */
    private List<Map<String, Object>> tabs;

    /** 基本情况富文本 HTML；可含 span 内联字号/文字颜色样式（读侧由前端白名单清洗后渲染） */
    private String basicInfo;

    /** 办理流程步骤数组：id/index/name/desc */
    private List<Map<String, Object>> processSteps;

    /** 申请材料区块标题 */
    private String materialsTitle;

    /** 申请材料表头文案对象：index/name/type/copies/necessity/action */
    private Map<String, Object> materialHeaders;

    /** 申请材料行数组：id/name/type/copies/necessity/attachment */
    private List<Map<String, Object>> materials;

    /** 受理条件区块标题 */
    private String conditionsTitle;

    /** 是否同时显示办理条件与办理材料 */
    private Boolean conditionsEnabled;

    /** 受理条件条目数组：id/text */
    private List<Map<String, Object>> conditions;

    /** 收费区块标题 */
    private String feeTitle;

    /** 收费条目数组：id/text */
    private List<Map<String, Object>> fees;

    /** 设定依据区块标题 */
    private String basisTitle;

    /** 设定依据数组：id/name/linkType/attachment/url */
    private List<Map<String, Object>> basisRows;

    /** 办理地点区块标题 */
    private String locationTitle;

    /** 办理地点数组：id/text */
    private List<Map<String, Object>> locations;

    /** 常见问题数组：id/q/a */
    private List<Map<String, Object>> faqs;

    /**
     * 底部按钮配置对象：fav/share/consult/viewGuide/apply 每项含 label。
     * 另含两个功能开关：enabled（是否显示底部按钮，缺省 true）、helpEnabled（是否启用使用帮助引导）。
     * 两者随本 Map 整份透传，新增键无需改 DTO / PO / 建表。
     */
    private Map<String, Object> footerButtons;

    /** 咨询按钮绑定的用户ID，空串表示未绑定 */
    private String consultUserId;

    /** 咨询按钮绑定的用户姓名 */
    private String consultUserName;

    /** 删除标志：0-正常，1-已删除 */
    private Integer delFlag;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /**
     * 校验作为「一次配置保存」是否成立。
     *
     * 只校 definitionId：它是这份文档的唯一寻址键，缺了整条写入就没有落点，
     * 必须在进库前拦住。其余字段没有业务规则 —— 长度与类型由数据库列约束兜底，
     * 这里再写一遍只会变成两处需要同步维护的校验。
     */
    public void validateForSave() {
        if (definitionId == null || definitionId.isBlank()) {
            throw new ServiceException("流程定义ID不能为空");
        }
    }
}
