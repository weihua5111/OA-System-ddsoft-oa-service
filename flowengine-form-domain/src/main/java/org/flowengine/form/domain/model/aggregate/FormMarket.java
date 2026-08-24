package org.flowengine.form.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20260730-陈伟华-表单市场聚合根
 * <p>
 * 对应表：fe_form_market
 * <p>
 * 数据来源：
 *   1) 用户在 /formdesign "新建表单"时勾选【上架市场】，由后端 FormDesignApplicationService
 *      钩子同步写入；
 *   2) 用户也可直接调用 /formMarket/publish 手动上架表单。
 * <p>
 * 字段分组：
 *   - 基本：id / formId / formName / description / coverImage / preview
 *   - 分类：categoryId（内部分类） / marketGroup（市场分类编码，对应 fe_form_category.code）
 *   - 市场属性：shelvesMarket / recommend / boutique / selected / useMost / justIn
 *   - 定价：price / pricingTime / canTry
 *   - 扩展属性：industry / type / introduce
 *   - 状态：marketStatus / reviewStatus
 *   - 统计：viewCount / useCount / score / favoriteCount
 *   - 审计：createBy / createTime / updateBy / updateTime / tenantId / deptId
 *   - 删除：delFlag（逻辑删除）
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_form_market")
public class FormMarket implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 表单ID（关联 form_design.form_id，字符串形式） */
    private String formId;

    /** 表单名称 */
    private String formName;

    /** 表单简介（来自 form_design.description） */
    private String description;

    /** 封面图（来自 form_design.cover 的 ossId 或 URL） */
    private String coverImage;

    /** 预览图（来自 form_design.preview，逗号分隔） */
    private String preview;

    /** 表单介绍富文本（来自 form_design.introduce） */
    private String introduce;

    /** 表单内部分类 ID（来自 form_design.form_group） */
    private String formGroup;

    /** 市场分类编码（关联 fe_form_category.code，如 'recommend'/'boutique'/'selected'） */
    private String marketGroup;

    /** 内部分类 ID（兼容旧字段，指向 fe_form_category.id） */
    private String categoryId;

    /** 市场状态: pending-待审核, published-已发布, unpublished-已下架 */
    private String marketStatus;

    /** 审核状态: pending-待审核, approved-已通过, rejected-已拒绝 */
    private String reviewStatus;

    /** 审核意见 */
    private String reviewComment;

    /** 审核人 */
    private String reviewBy;

    /** 审核时间 */
    private LocalDateTime reviewTime;

    /** 上架市场标记: 0=否 1=是（与 marketStatus='published' 同步） */
    private String shelvesMarket;

    /** 推荐标记: 0=否 1=是 */
    private String recommend;

    /** 精品标记: 0=否 1=是 */
    private String boutique;

    /** 精选标记: 0=否 1=是 */
    private String selected;

    /** 使用最多标记: 0=否 1=是（仅用于筛选标签） */
    private String useMost;

    /** 最新上架标记: 0=否 1=是（仅用于筛选标签） */
    private String justIn;

    /** 价格（元），0 或 NULL 表示免费 */
    private BigDecimal price;

    /** 定价时间: 0-永久 1-每年 */
    private String pricingTime;

    /** 试用天数，0 或 NULL 表示不试用 */
    private Integer canTry;

    /** 行业（来自 form_design.industry） */
    private String industry;

    /** 标签/类型（来自 form_design.type） */
    private String type;

    /** 表单版本号（来自 form_design.form_version） */
    private Integer formVersion;

    /** 浏览次数 */
    private Integer viewCount;

    /** 使用次数 */
    private Integer useCount;

    /** 评分（0~5） */
    private BigDecimal score;

    /** 收藏次数 */
    private Integer favoriteCount;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 租户隔离 */
    private String tenantId;

    /** 创建部门 */
    private Long deptId;

    @TableLogic
    private Integer delFlag;
}