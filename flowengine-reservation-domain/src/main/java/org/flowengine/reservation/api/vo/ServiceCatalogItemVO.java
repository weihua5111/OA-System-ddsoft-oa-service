package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 服务目录项出参。
 * 20261007-chenweihua：P2-29，A4 首页/广场的卡片墙数据源。
 *
 * <p><b>与 {@code FeRsvService} 实体的差别是「刻意不带上业务配置」</b>：
 * 目录页要渲染的是卡片（名称、封面、一句话介绍、时长、价格），
 * 九项环节开关、改约规则、派单策略这些都属于详情页乃至 runtime-config 的事。
 * 直接返回实体会让广场接口把整套配置随每张卡片一起下发——
 * 20 张卡片就是 20 份重复配置，流量翻倍且前端还得分辨哪些要显示。
 *
 * <p>手册未冻结本 VO 的字段（P2-29 只签了服务方法签名），
 * 故字段取「卡片渲染确实需要」的最小集；后续若A4 要加字段，在此追加即可。
 */
@Data
@Schema(description = "服务目录项：广场与首页卡片")
public class ServiceCatalogItemVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "服务ID（雪花ID字符串）")
    private String serviceId;

    @Schema(description = "服务编码，前端埋点与深链用")
    private String code;

    @Schema(description = "服务名称")
    private String name;

    @Schema(description = "副标题")
    private String subTitle;

    @Schema(description = "封面图 OSS 标识")
    private Long cover;

    @Schema(description = "一句话介绍")
    private String summary;

    @Schema(description = "业务形态", allowableValues = {"booking", "signup", "workorder", "repair", "onsite"})
    private String bizForm;

    @Schema(description = "所属场景，前端据此分组")
    private Long sceneId;

    @Schema(description = "服务类型：person/asset/virtual")
    private String serviceType;

    @Schema(description = "时段模型（库内口径 fixed_session/rolling/date_only）")
    private String slotModel;

    @Schema(description = "时长（分钟）")
    private Integer durationMin;

    @Schema(description = "地点类型")
    private String placeType;

    @Schema(description = "地址")
    private String address;

    @Schema(description = "价格；0 表示免费")
    private BigDecimal payAmount;

    @Schema(description = "是否需要缴费，卡片上要显示「免费」标签")
    private Boolean needPay;
}
