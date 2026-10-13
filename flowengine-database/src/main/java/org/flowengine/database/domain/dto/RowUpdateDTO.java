package org.flowengine.database.domain.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261013-chenweihua: 数据行编辑请求体（B2 行内编辑）。
 *
 * <p><b>🔴 为什么用 {@code Map<String,Object>} 而不是 {@code JsonNode}</b>：
 * Spring Boot 4 的 {@code @RequestBody} 走 Jackson 3（{@code tools.jackson}），
 * 而 Jackson 2 的 {@code com.fasterxml.jackson.databind.JsonNode} 不在其模型里。
 * DTO 里一旦声明 Jackson 2 的 JsonNode，反序列化会抛
 * {@code InvalidDefinitionException} —— 该接口 <b>100% 失败</b>，
 * 而且报错信息完全指不到真正原因，极难排查。
 * {@code Map<String,Object>} 两代Jackson 都能处理，是唯一安全选择。</p>
 *
 * <p>⚠️ 值里可能混有嵌套 JSONB（本身是 JSON 字符串）与 {@code null}，
 * 因此统一用 Object 承载，由 Service 层按列的真实类型逐个转换。</p>
 *
 * @author chenweihua
 */
@Data
public class RowUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键列值，{@code {id: 123}} 形态。
     *
     * <p>必须<b>与被更新的列不相交</b> —— 改主键会让所有历史引用的语义失效。</p>
     */
    private Map<String, Object> pkColumns = new LinkedHashMap<>();

    /** 要更新的列值 {@code {col1: val1}} */
    private Map<String, Object> row = new LinkedHashMap<>();

    /**
     * 🔴 F6.5：危险操作二次确认（删行时必须为 true）。
     *
     * <p>删行不可逆，前端弹窗可被绕过，服务端必须再卡一道。</p>
     */
    private Boolean confirm;

    /**
     * 🔴 乐观锁：调用方读到的行版本，用于并发冲突检测。
     *
     * <p>两个人同时打开同一行编辑时，后保存者会把先保存者的改动覆盖掉，
     * 且没有任何提示。带上 {@code expectedRow} 后可以做「值是否仍等于我读到的值」
     * 的检测，冲突时明确报错而不是静默覆盖。</p>
     */
    private Map<String, Object> expectedRow;

    /**
     * 批量更新时的行列表。
     *
     * <p>⚠️ 批量语义是<b>全成功或全回滚</b>，不是「部分成功」——
     * 部分成功是最危险的失败形态：用户看到「第 1、3 行成功」，
     * 以为整批都存了，实际上第 2 行被静默跳过，数据处于中间态。</p>
     */
    private List<RowUpdateDTO> updates = new ArrayList<>();
}