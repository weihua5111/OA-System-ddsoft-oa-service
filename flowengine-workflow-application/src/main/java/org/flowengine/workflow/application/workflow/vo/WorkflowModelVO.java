package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 流程模型VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class WorkflowModelVO {

    // 【修复20250622】强制Long类型序列化为字符串，避免JavaScript精度丢失
    // JavaScript Number 最大安全整数为 2^53-1，约 9×10^15
    // 此ID约 2×10^18，超出精度范围，必须转为字符串
    private String id;

    private String modelId;
    private String modelKey;
    private String name;
    private String category;
    private String modelType;
    private String description;
    private String modelContent;
    private String diagramData;
    private Integer version;
    private String status;
    private Long createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;

    // 新增字段 - 业务信息
    private String introduce;      // 业务简介
    private String cover;         // 封面图
    private String preview;      // 预览图
    private String createImage;  // 图标
    private BigDecimal pricing;  // 定价
    private String pricingTime;  // 定价时间 0-永久 1-每年
    private Integer canTry;      // 试用天数
    private Integer externalUse; // 外部使用 0-否 1-是

    // 新增字段 - 分类标签
    private String marketGroup;  // 市场分类
    private String industry;     // 行业
    private String type;         // 标签

    // 新增字段 - 市场配置
    private String shelvesMarket; // 上架市场
    private String recommend;     // 小编推荐
    private String boutique;      // 精品表单
    private String selectedMark;  // 行业精选
    private String useMost;      // 使用最多
    private String justIn;        // 最新上架

    // 新增字段 - 管理部门
    private String dept;         // 管理部门
    private String deptName;     // 管理部门名称(逗号分隔)
    private String catename;     // 分类名称(兼容前端)
    private String creatorName;  // 创建人名称(兼容前端)
    private String creatime;     // 创建时间字符串(兼容前端)
}
