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
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_service")
public class FeRsvServicePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long sceneId;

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
