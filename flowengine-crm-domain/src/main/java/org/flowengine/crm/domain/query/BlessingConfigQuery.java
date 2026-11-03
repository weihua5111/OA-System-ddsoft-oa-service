package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 自动祝福配置查询条件（BP-07）。
 *
 * <p>20261102-chenweihua：配置表是「一档一条」的单例表（生日一条、节假日一条），
 * 所以这里唯一有意义的筛选条件就是 config_kind ——
 * 页面打开时按当前档位取自己那一条，取不到就说明还没保存过。
 */
@Data
@Accessors(chain = true)
public class BlessingConfigQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 配置类型：birthday 生日 / holiday 节假日 */
    private String configKind;
}
