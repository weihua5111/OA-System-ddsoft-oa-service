package org.flowengine.admin.application.business.service;

import cn.hutool.core.util.IdUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.business.dto.QuestionKnowledgeSaveDTO;
import org.flowengine.admin.infrastructure.business.mapper.QuestionKnowledgeMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 问题管理-知识库栏目/分类读写服务
 * <p>
 * 20261104-chenweihua：新增，供问题管理页面（栏目管理/分类管理）读写，
 * 全部读写走 QuestionKnowledgeMapper 的显式 SQL，直接对应库中真实列，
 * 不再依赖 community 侧的 PO/XML（其 @TableName 带 qs_ 前缀、人权限表列名也对不上）。
 * <p>
 * 20261104-chenweihua：列表不返回分页对象，前端表格用本地分页，一次取全量；
 * 人权限统一整表取出后在内存按外键分组，栏目列表 2 次查询、分类列表 3 次查询，无 N+1。
 * <p>
 * 写操作异常一律向上抛出，由控制层转成 R.fail，事务整体回滚，不出现「人权限写失败但主表已保存」。
 *
 * @author ChenWeihua
 */
@Service
@RequiredArgsConstructor
public class QuestionKnowledgeService {

    /** 库内 varchar 外键列（column_id / module_id）的空值写法：NOT NULL 但不含数据时用空串 */
    private static final String EMPTY_ID = "";

    private final QuestionKnowledgeMapper questionKnowledgeMapper;

    /**
     * 20261104-chenweihua：新增，栏目列表（每条带 userList）
     */
    public List<Map<String, Object>> listColumns() {
        List<Map<String, Object>> columns = questionKnowledgeMapper.selectKnowledgeColumnList();
        if (columns.isEmpty()) {
            return columns;
        }
        Map<String, List<Map<String, Object>>> grouped =
                groupUsers(questionKnowledgeMapper.selectAllKnowledgeColumnUsers(), "columnId");
        for (Map<String, Object> column : columns) {
            column.put("userList", grouped.getOrDefault(String.valueOf(column.get("id")), Collections.emptyList()));
        }
        return columns;
    }

    /**
     * 20261104-chenweihua：新增，分类列表（每条带 userList 与 columnName）
     * columnName 在内存映射（分类的 column_id 是 varchar 且可能为空串，连表需要类型转换、易报错），
     * 所属栏目已删除时 columnName 为 null，前端列表该列显示为空。
     */
    public List<Map<String, Object>> listClasses() {
        List<Map<String, Object>> classes = questionKnowledgeMapper.selectKnowledgeClassList();
        if (classes.isEmpty()) {
            return classes;
        }
        Map<String, List<Map<String, Object>>> grouped =
                groupUsers(questionKnowledgeMapper.selectAllKnowledgeClassUsers(), "classId");
        Map<String, String> columnNames = columnNameMap();
        for (Map<String, Object> item : classes) {
            item.put("userList", grouped.getOrDefault(String.valueOf(item.get("id")), Collections.emptyList()));
            // column_id 库内是 varchar，转成数值后与栏目 id（数值）口径一致，便于前端下拉回填
            Long columnId = toLongOrNull(item.get("columnId"));
            item.put("columnId", columnId);
            item.put("columnName", columnId == null ? null : columnNames.get(String.valueOf(columnId)));
        }
        return classes;
    }

    /**
     * 20261104-chenweihua：新增，保存栏目（id 为空新增，否则更新），users 非 null 时整体覆盖人权限
     *
     * @param operator 当前登录用户名，写入 create_by / update_by
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveColumn(QuestionKnowledgeSaveDTO dto, String operator) {
        LocalDateTime now = LocalDateTime.now();
        Integer sort = dto.getSort() == null ? 0 : dto.getSort();
        Long columnId = dto.getId();
        if (columnId == null) {
            columnId = IdUtil.getSnowflakeNextId();
            requireOneRow(questionKnowledgeMapper.insertColumn(columnId, dto.getModuleId(), dto.getName(),
                    sort, nullToEmpty(dto.getManagerAuth()), operator, now), "新增栏目失败");
        } else {
            requireOneRow(questionKnowledgeMapper.updateColumn(columnId, dto.getModuleId(), dto.getName(),
                    sort, nullToEmpty(dto.getManagerAuth()), operator, now), "栏目不存在或已删除");
        }
        if (dto.getUsers() != null) {
            replaceUsers(String.valueOf(columnId), dto.getUsers(), true);
        }
    }

    /**
     * 20261104-chenweihua：新增，保存分类（id 为空新增，否则更新），users 非 null 时整体覆盖人权限
     * columnId、moduleId 均非必填，空值以空串落库（两列在库里是 NOT NULL varchar）
     *
     * @param operator 当前登录用户名，写入 create_by / update_by
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveClass(QuestionKnowledgeSaveDTO dto, String operator) {
        LocalDateTime now = LocalDateTime.now();
        Integer sort = dto.getSort() == null ? 0 : dto.getSort();
        String moduleId = nullToEmpty(dto.getModuleId());
        String columnId = dto.getColumnId() == null ? EMPTY_ID : String.valueOf(dto.getColumnId());
        Long classId = dto.getId();
        if (classId == null) {
            classId = IdUtil.getSnowflakeNextId();
            requireOneRow(questionKnowledgeMapper.insertClass(classId, moduleId, columnId, dto.getName(),
                    sort, nullToEmpty(dto.getManagerAuth()), operator, now), "新增分类失败");
        } else {
            requireOneRow(questionKnowledgeMapper.updateClass(classId, moduleId, columnId, dto.getName(),
                    sort, nullToEmpty(dto.getManagerAuth()), operator, now), "分类不存在或已删除");
        }
        if (dto.getUsers() != null) {
            replaceUsers(String.valueOf(classId), dto.getUsers(), false);
        }
    }

    /**
     * 20261104-chenweihua：新增，软删除栏目并清掉其全部人权限
     *
     * @return 是否确实删除了栏目
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteColumn(Long id, String operator) {
        if (questionKnowledgeMapper.softDeleteColumn(id, operator, LocalDateTime.now()) != 1) {
            return false;
        }
        questionKnowledgeMapper.deleteColumnUsers(String.valueOf(id));
        return true;
    }

    /**
     * 20261104-chenweihua：新增，软删除分类并清掉其全部人权限
     *
     * @return 是否确实删除了分类
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteClass(Long id, String operator) {
        if (questionKnowledgeMapper.softDeleteClass(id, operator, LocalDateTime.now()) != 1) {
            return false;
        }
        questionKnowledgeMapper.deleteClassUsers(String.valueOf(id));
        return true;
    }

    /**
     * 20261104-chenweihua：整体覆盖人权限：先物理删除该栏目/分类下的全部行，再逐条插入新行，
     * 空列表即只删不插。人数为个位数，逐条插入足够，且比批量 SQL 更贴合该表真实列。
     *
     * @param refId    栏目ID或分类ID（库内为 varchar 外键值）
     * @param forColumn true=栏目人权限，false=分类人权限
     */
    private void replaceUsers(String refId, List<QuestionKnowledgeSaveDTO.UserItem> users, boolean forColumn) {
        if (forColumn) {
            questionKnowledgeMapper.deleteColumnUsers(refId);
        } else {
            questionKnowledgeMapper.deleteClassUsers(refId);
        }
        for (QuestionKnowledgeSaveDTO.UserItem user : users) {
            String userId = nullToEmpty(user.getUserId());
            String userType = user.getType() == null ? null : String.valueOf(user.getType());
            if (forColumn) {
                requireOneRow(questionKnowledgeMapper.insertColumnUser(IdUtil.getSnowflakeNextId(), refId,
                        userId, user.getUserName(), userType), "保存栏目人员失败");
            } else {
                requireOneRow(questionKnowledgeMapper.insertClassUser(IdUtil.getSnowflakeNextId(), refId,
                        userId, user.getUserName(), userType), "保存分类人员失败");
            }
        }
    }

    /** 栏目 id → 名称，用于分类列表回填 columnName（只取未删除栏目，与服务层的删除口径一致） */
    private Map<String, String> columnNameMap() {
        Map<String, String> names = new HashMap<>();
        for (Map<String, Object> column : questionKnowledgeMapper.selectKnowledgeColumnList()) {
            names.put(String.valueOf(column.get("id")), (String) column.get("name"));
        }
        return names;
    }

    /**
     * 20261104-chenweihua：人权限行按外键列分组，整理成前端需要的
     * {userId, userName, type, user:{id,name}} 结构；type 由库内 varchar 转数值，空串/非数值给 null
     */
    private static Map<String, List<Map<String, Object>>> groupUsers(List<Map<String, Object>> rows, String refKey) {
        Map<String, List<Map<String, Object>>> grouped = new HashMap<>();
        for (Map<String, Object> row : rows) {
            Object userId = row.get("userId");
            Object userName = row.get("userName");
            Map<String, Object> user = new HashMap<>(4);
            user.put("userId", userId);
            user.put("userName", userName);
            user.put("type", toIntegerOrNull(row.get("userType")));
            Map<String, Object> ref = new HashMap<>(2);
            ref.put("id", userId);
            ref.put("name", userName);
            user.put("user", ref);
            grouped.computeIfAbsent(String.valueOf(row.get(refKey)), k -> new ArrayList<>()).add(user);
        }
        return grouped;
    }

    /** varchar 外键值转 Long：空串、null 或非数值返回 null */
    private static Long toLongOrNull(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** user_type 转 Integer：空串、null 或非数值返回 null */
    private static Integer toIntegerOrNull(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.valueOf(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** null 转空串，用于 NOT NULL 的 varchar 列 */
    private static String nullToEmpty(String value) {
        return value == null ? EMPTY_ID : value;
    }

    /** 写库受影响行数必须为 1，否则抛出异常触发事务回滚 */
    private static void requireOneRow(int affected, String message) {
        if (affected != 1) {
            throw new IllegalStateException(message);
        }
    }
}
