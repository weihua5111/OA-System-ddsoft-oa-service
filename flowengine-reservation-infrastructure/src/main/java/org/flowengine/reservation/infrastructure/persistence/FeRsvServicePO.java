package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;
import lombok.experimental.Accessors;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20261009-chenweihua
 * FeRsvService 持久化对象（fe_rsv_service）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 *
 * <p>规范 §5.7：本表的 jsonb 列一律由字段上的
 * {@code @TableField(typeHandler = JsonbTypeHandler.class)} 承接，不写手写 XML、不做裸 SQL。
 * 该 handler 以 {@code setObject(i, v, Types.OTHER)} 绑定参数，PG 收到 unknown 才会隐式转 jsonb；
 * 若漏标注解，MyBatis 会走 setString，写库直接报
 * 「列的类型为 jsonb，但表达式的类型为 character varying」。<b>新增 jsonb 列时必须同步补注解。</b>
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_service")
public class FeRsvServicePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long sceneId;

    /** 父服务 ID，0 表示顶级服务（P2-6 服务树），语义见 FeRsvService#parentId */
    private Long parentId;

    /** 分类路径，形如 /1/12/，语义见 FeRsvService#categoryPath */
    private String categoryPath;

    private String code;

    private String name;

    private String subTitle;

    private String serviceType;

    private Long cover;

    private String summary;

    private String content;

    private String slotModel;

    private Integer durationMin;

    private Integer bufferMin;

    private Integer slotIntervalMin;

    private Integer capacity;

    private String placeType;

    private String address;

    private Long formApplyId;

    private Long formServiceId;

    private Long formReviewId;

    private String needAccept;

    private String needDispatch;

    private String needProviderConfirm;

    private String needApplicantConfirm;

    private String needServiceForm;

    private String needStart;

    private String needFinish;

    private String needResultConfirm;

    private String needReview;

    private String dispatchMode;

    private Long flowTemplateId;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String visibleScope;

    private String needApproval;

    private String bizForm;

    private Long portalId;

    private String dataScope;

    private String hostCanModify;

    private String refundRule;

    private BigDecimal payAmount;

    private String credentialType;

    private String status;

    private Integer version;

    private Integer sort;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}
