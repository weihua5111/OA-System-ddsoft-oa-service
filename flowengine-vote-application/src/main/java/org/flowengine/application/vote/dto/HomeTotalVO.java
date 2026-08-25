package org.flowengine.application.vote.dto;

import lombok.Data;

/**
 * 20260417-首页角标统计VO
 */
@Data
public class HomeTotalVO {

    /** 我发起的数量 */
    private Integer myCreate;

    /** 我要参与的数量 */
    private Integer notSubmit;

    /** 我已经参与的数量 */
    private Integer submitComplete;
}
